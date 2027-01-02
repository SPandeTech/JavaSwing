package com.somyapande.wellviewer.ecmc;

/**
 * Turns raw ECMC cells into the numbers {@code ProductionRecord} stores.
 * <p>
 * Yearly files write a missing measurement as an empty cell or the literal text
 * {@code NULL} (any letter case). Both mean zero. Callers never have to special-case
 * the token again.
 */
public final class EcmcValues {

    private EcmcValues() {
    }

    /**
     * Monthly oil, gas, or water volume.
     * A blank cell and the literal {@code NULL} become {@code 0.0}.
     *
     * @throws IllegalArgumentException when the cell is not a finite number
     */
    public static double volume(String raw) {
        String token = numericToken(raw);
        if (token.isEmpty()) {
            return 0.0;
        }
        try {
            double value = Double.parseDouble(token);
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                throw new IllegalArgumentException("Volume is not a finite number: " + raw);
            }
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Volume is not a number: " + raw, e);
        }
    }

    /**
     * Producing-day count for one formation row.
     * Blank, literal {@code NULL}, and any value &lt;= 0 become {@code 0}.
     * A fractional count is rounded to the nearest integer ({@code 23.0} stays 23).
     *
     * @throws IllegalArgumentException when the cell is not a number, or does not fit in an {@code int}
     */
    public static int daysProduced(String raw) {
        double value = volume(raw);
        if (value <= 0.0) {
            return 0;
        }
        if (value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("DaysProduced is too large: " + raw);
        }
        return (int) Math.round(value);
    }

    /**
     * Daily rate for a month that has already been aggregated across formations.
     * <p>
     * {@code daysProduced <= 0} returns {@code 0.0}. The domain model stores a rate,
     * not a monthly total, and dividing by zero would be {@code Infinity} or {@code NaN}.
     * A shut-in month that still carries a stray volume is stored as a zero rate.
     * <p>
     * Use this after summing oil, gas, and water and after taking
     * {@code max(DaysProduced)} for the well-month. Do not divide each formation row
     * on its own and then add the rates.
     */
    public static double dailyRate(double monthlyVolume, int daysProduced) {
        if (daysProduced <= 0) {
            return 0.0;
        }
        return monthlyVolume / daysProduced;
    }

    /**
     * @return the trimmed token, or {@code ""} when the cell is blank or literal {@code NULL}
     */
    static String numericToken(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || "NULL".equalsIgnoreCase(trimmed)) {
            return "";
        }
        return trimmed;
    }
}
