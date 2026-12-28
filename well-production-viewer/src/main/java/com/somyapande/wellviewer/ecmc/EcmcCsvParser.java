package com.somyapande.wellviewer.ecmc;

import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;
import com.somyapande.wellviewer.model.WellStatus;
import com.somyapande.wellviewer.repository.DataAccessException;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Stream-parses one ECMC yearly production CSV into wells and daily rates.
 * <p>
 * How one file becomes {@link Well} and {@link ProductionRecord} values:
 * <ol>
 *   <li>Parse with Apache Commons CSV so a quoted comma stays inside the field
 *       and padding such as {@code "DSND  "} is trimmed.</li>
 *   <li>Read literal {@code NULL} and blanks on the volume and day columns as zero.</li>
 *   <li>Build the API id {@code 05-county-sequence-sidetrack}.</li>
 *   <li>For rows that share a well and a calendar month, sum oil, gas, and water,
 *       keep {@code max(DaysProduced)}, and collect each distinct formation.</li>
 *   <li>Divide those monthly totals by the day count. Zero days become a zero rate.</li>
 *   <li>Keep the latest month's name, operator, and status. The completion date
 *       stays null because this report does not have one.</li>
 * </ol>
 * A malformed row fails the whole file ({@link DataAccessException}), same policy as
 * {@code CsvProductionRepository}. Rows are not skipped.
 * <p>
 * The parser reads the file record by record. It keeps one bucket per well and one
 * bucket per well-month, not a second copy of every raw line.
 */
public final class EcmcCsvParser {

    private static final Logger log = LoggerFactory.getLogger(EcmcCsvParser.class);

    /**
     * Header names this loader requires. Extra ECMC columns (sales, pressures, inventory)
     * are ignored. Matching is case-insensitive.
     */
    private static final List<String> REQUIRED_HEADERS = List.of(
            "ReportMonth",
            "ReportYear",
            "DaysProduced",
            "OpName",
            "ApiCountyCode",
            "ApiSequenceNumber",
            "ApiSidetrack",
            "Well",
            "WellStatus",
            "FormationCode",
            "OilProduced",
            "GasProduced",
            "WaterProduced");

    /**
     * {@code setTrim} removes padding inside quotes ({@code "DSND  "} &rarr; {@code DSND}).
     * {@code setIgnoreSurroundingSpaces} removes padding around the commas themselves.
     * The first record is the header.
     */
    private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreHeaderCase(true)
            .setIgnoreEmptyLines(true)
            .setIgnoreSurroundingSpaces(true)
            .setTrim(true)
            .get();

    /**
     * Reads UTF-8 CSV from {@code in} and closes it.
     */
    public EcmcParseResult parse(InputStream in) {
        Objects.requireNonNull(in, "in");
        try (Reader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return parse(reader);
        } catch (IOException e) {
            throw new DataAccessException("Failed to read ECMC production CSV", e);
        }
    }

    /**
     * Reads CSV from {@code reader} and closes it.
     */
    public EcmcParseResult parse(Reader reader) {
        Objects.requireNonNull(reader, "reader");
        try (CSVParser parser = CSVParser.parse(skipByteOrderMark(reader), FORMAT)) {
            requireHeaders(parser);

            Map<String, WellAccumulator> wells = new LinkedHashMap<>();
            Map<MonthKey, MonthAccumulator> months = new LinkedHashMap<>();
            Set<String> warnedStatusCodes = new HashSet<>();

            for (CSVRecord record : parser) {
                ingest(record, wells, months, warnedStatusCodes);
            }
            return toResult(wells, months);
        } catch (DataAccessException e) {
            throw e;
        } catch (IOException e) {
            throw new DataAccessException("Failed to read ECMC production CSV", e);
        } catch (IllegalArgumentException | DateTimeException e) {
            throw new DataAccessException("Failed to parse ECMC production CSV: " + e.getMessage(), e);
        }
    }

    private static void ingest(
            CSVRecord record,
            Map<String, WellAccumulator> wells,
            Map<MonthKey, MonthAccumulator> months,
            Set<String> warnedStatusCodes) {
        int year = requiredInt(record, "ReportYear");
        int month = requiredInt(record, "ReportMonth");
        if (month < 1 || month > 12) {
            throw bad(record, "ReportMonth must be 1-12 but was " + month);
        }
        try {
            LocalDate.of(year, month, 1);
        } catch (DateTimeException e) {
            throw bad(record, "ReportYear/ReportMonth is not a calendar month: " + year + "-" + month, e);
        }

        // Step 3 — API id. Each piece is trimmed inside EcmcWellId; 05 is Colorado.
        String county = text(record, "ApiCountyCode");
        String wellId;
        try {
            wellId = EcmcWellId.format(county, text(record, "ApiSequenceNumber"), text(record, "ApiSidetrack"));
        } catch (IllegalArgumentException e) {
            throw bad(record, e.getMessage(), e);
        }

        String name = text(record, "Well");
        if (name.isEmpty()) {
            throw bad(record, "Well name is blank");
        }
        String operator = text(record, "OpName");
        String formation = text(record, "FormationCode");
        String statusCode = text(record, "WellStatus");
        warnIfUnknownStatus(record, statusCode, warnedStatusCodes);
        WellStatus status = EcmcStatusMapper.toWellStatus(statusCode);

        // Step 2 — NULL / blank volumes and days become zero. Negative volumes fail the file.
        double oil = readVolume(record, "OilProduced");
        double gas = readVolume(record, "GasProduced");
        double water = readVolume(record, "WaterProduced");
        int days = readDays(record, "DaysProduced");

        // Step 6 — latest (year, month) supplies name, operator, and status.
        // A later row in that same month replaces those three. Formations accumulate.
        wells.computeIfAbsent(wellId, WellAccumulator::new)
                .observe(year, month, name, operator, county, status, formation);

        // Step 4 — one bucket per well-month, summed across formation rows.
        months.computeIfAbsent(new MonthKey(wellId, year, month), key -> new MonthAccumulator())
                .add(oil, gas, water, days);
    }

    private static void warnIfUnknownStatus(CSVRecord record, String statusCode, Set<String> warnedStatusCodes) {
        if (statusCode.isEmpty() || "NULL".equalsIgnoreCase(statusCode) || EcmcStatusMapper.isKnownCode(statusCode)) {
            return;
        }
        String key = statusCode.toUpperCase(Locale.ROOT);
        if (warnedStatusCodes.add(key)) {
            log.warn("Unrecognized ECMC WellStatus '{}' at record {}; using {}",
                    statusCode, record.getRecordNumber(), EcmcStatusMapper.UNKNOWN_FALLBACK);
        }
    }

    private static EcmcParseResult toResult(
            Map<String, WellAccumulator> wells,
            Map<MonthKey, MonthAccumulator> months) {
        List<Well> wellList = wells.values().stream()
                .map(WellAccumulator::toWell)
                .sorted(Comparator.comparing(Well::getId))
                .toList();

        List<ProductionRecord> records = new ArrayList<>(months.size());
        for (Map.Entry<MonthKey, MonthAccumulator> entry : months.entrySet()) {
            MonthKey key = entry.getKey();
            MonthAccumulator month = entry.getValue();
            // Step 5 — one rate for the aggregated month. Zero days stay at 0.0.
            records.add(new ProductionRecord(
                    key.wellId(),
                    LocalDate.of(key.year(), key.month(), 1),
                    EcmcValues.dailyRate(month.oil, month.days),
                    EcmcValues.dailyRate(month.gas, month.days),
                    EcmcValues.dailyRate(month.water, month.days)));
        }
        records.sort(Comparator.comparing(ProductionRecord::getWellId)
                .thenComparing(ProductionRecord::getProductionDate));
        return new EcmcParseResult(wellList, records);
    }

    private static void requireHeaders(CSVParser parser) {
        Map<String, Integer> header = parser.getHeaderMap();
        if (header == null || header.isEmpty()) {
            throw new DataAccessException("ECMC CSV is missing a header row");
        }
        Set<String> present = new HashSet<>();
        for (String name : header.keySet()) {
            if (name != null) {
                present.add(name.toLowerCase(Locale.ROOT));
            }
        }
        for (String required : REQUIRED_HEADERS) {
            if (!present.contains(required.toLowerCase(Locale.ROOT))) {
                throw new DataAccessException("ECMC CSV is missing required column '" + required + "'");
            }
        }
    }

    private static String text(CSVRecord record, String column) {
        try {
            String value = record.get(column);
            return value == null ? "" : value.trim();
        } catch (IllegalArgumentException e) {
            throw new DataAccessException("ECMC CSV is missing required column '" + column + "'", e);
        }
    }

    private static int requiredInt(CSVRecord record, String column) {
        String raw = text(record, column);
        if (raw.isEmpty() || "NULL".equalsIgnoreCase(raw)) {
            throw bad(record, column + " is blank");
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw bad(record, column + " is not a whole number: " + raw, e);
        }
    }

    private static double readVolume(CSVRecord record, String column) {
        try {
            double value = EcmcValues.volume(record.get(column));
            if (value < 0) {
                throw bad(record, column + " cannot be negative: " + record.get(column));
            }
            return value;
        } catch (DataAccessException e) {
            throw e;
        } catch (IllegalArgumentException e) {
            throw bad(record, column + ": " + e.getMessage(), e);
        }
    }

    private static int readDays(CSVRecord record, String column) {
        try {
            return EcmcValues.daysProduced(record.get(column));
        } catch (IllegalArgumentException e) {
            throw bad(record, column + ": " + e.getMessage(), e);
        }
    }

    /**
     * Excel and some downloads start the file with a UTF-8 byte-order mark.
     * Left in place, it sticks to the first header name and the column lookup misses.
     */
    private static Reader skipByteOrderMark(Reader reader) throws IOException {
        Reader buffered = reader.markSupported() ? reader : new BufferedReader(reader);
        buffered.mark(1);
        int first = buffered.read();
        if (first != '\uFEFF') {
            buffered.reset();
        }
        return buffered;
    }

    private static DataAccessException bad(CSVRecord record, String message) {
        return new DataAccessException("ECMC CSV record " + record.getRecordNumber() + ": " + message);
    }

    private static DataAccessException bad(CSVRecord record, String message, Throwable cause) {
        return new DataAccessException(
                "ECMC CSV record " + record.getRecordNumber() + ": " + message, cause);
    }

    /** One well, folded from every formation row in the file. */
    private static final class WellAccumulator {
        private final String id;
        private String name = "";
        private String operator = "";
        private String countyCode = "";
        private WellStatus status = EcmcStatusMapper.UNKNOWN_FALLBACK;
        private int latestYear = Integer.MIN_VALUE;
        private int latestMonth = Integer.MIN_VALUE;
        private final Set<String> formations = new TreeSet<>();

        private WellAccumulator(String id) {
            this.id = id;
        }

        /**
         * Metadata comes from the latest calendar month. When several rows share that
         * month, the last row in the file wins name, operator, and status (multi-zone
         * rows usually agree). Formations are collected from every month, sorted, and
         * stored once each.
         */
        private void observe(
                int year,
                int month,
                String name,
                String operator,
                String countyCode,
                WellStatus status,
                String formation) {
            boolean newer = year > latestYear || (year == latestYear && month >= latestMonth);
            if (newer) {
                this.name = name;
                this.operator = operator;
                this.countyCode = countyCode;
                this.status = status;
                this.latestYear = year;
                this.latestMonth = month;
            }
            if (!formation.isBlank()) {
                formations.add(formation);
            }
        }

        private Well toWell() {
            String field = String.join(", ", formations);
            String location = "Colorado (County " + countyCode + ")";
            return new Well(id, name, operator, field, location, status, null);
        }
    }

    /** Oil, gas, water, and producing days for one well in one calendar month. */
    private static final class MonthAccumulator {
        private double oil;
        private double gas;
        private double water;
        private int days;

        private void add(double oil, double gas, double water, int days) {
            this.oil += oil;
            this.gas += gas;
            this.water += water;
            if (days > this.days) {
                this.days = days;
            }
        }
    }

    private record MonthKey(String wellId, int year, int month) {
    }
}
