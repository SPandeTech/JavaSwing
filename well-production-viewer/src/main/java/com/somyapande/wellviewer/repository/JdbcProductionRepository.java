package com.somyapande.wellviewer.repository;

import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;
import com.somyapande.wellviewer.model.WellStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * JDBC {@link ProductionRepository} over the wells and production tables.
 * <p>
 * {@link #findAllWells()} caches the well list because the Swing filters call
 * it on every keystroke. Production history is queried per well, oldest month
 * first, using {@code idx_production_well_date}.
 */
public final class JdbcProductionRepository implements ProductionRepository {

    private static final Logger log = LoggerFactory.getLogger(JdbcProductionRepository.class);

    private static final String SELECT_ALL_WELLS = """
            SELECT id, name, operator, field, location, status, completion_date
            FROM wells
            ORDER BY id
            """;

    private static final String SELECT_WELL_BY_ID = """
            SELECT id, name, operator, field, location, status, completion_date
            FROM wells
            WHERE id = ?
            """;

    private static final String SELECT_PRODUCTION_BY_WELL = """
            SELECT well_id, production_date, oil_bbl_d, gas_mscf_d, water_bbl_d
            FROM production
            WHERE well_id = ?
            ORDER BY production_date
            """;

    private final Connection connection;
    private List<Well> cachedWells;

    public JdbcProductionRepository(Connection connection) {
        this.connection = Objects.requireNonNull(connection, "connection");
    }

    public JdbcProductionRepository(SqliteDatabase database) {
        this(Objects.requireNonNull(database, "database").connection());
    }

    @Override
    public List<Well> findAllWells() {
        if (cachedWells != null) {
            return cachedWells;
        }
        try (PreparedStatement statement = connection.prepareStatement(SELECT_ALL_WELLS);
             ResultSet rs = statement.executeQuery()) {
            List<Well> wells = new ArrayList<>();
            while (rs.next()) {
                wells.add(mapWell(rs));
            }
            cachedWells = List.copyOf(wells);
            log.debug("Loaded {} wells from JDBC", cachedWells.size());
            return cachedWells;
        } catch (SQLException e) {
            throw new DataAccessException("Could not load wells from the database", e);
        }
    }

    @Override
    public Optional<Well> findWellById(String wellId) {
        if (wellId == null || wellId.isBlank()) {
            return Optional.empty();
        }
        try (PreparedStatement statement = connection.prepareStatement(SELECT_WELL_BY_ID)) {
            statement.setString(1, wellId);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapWell(rs));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load well " + wellId, e);
        }
    }

    @Override
    public List<ProductionRecord> findProductionByWellId(String wellId) {
        if (wellId == null) {
            return List.of();
        }
        try (PreparedStatement statement = connection.prepareStatement(SELECT_PRODUCTION_BY_WELL)) {
            statement.setString(1, wellId);
            try (ResultSet rs = statement.executeQuery()) {
                List<ProductionRecord> records = new ArrayList<>();
                while (rs.next()) {
                    records.add(mapProduction(rs));
                }
                return List.copyOf(records);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load production for well " + wellId, e);
        }
    }

    private static Well mapWell(ResultSet rs) throws SQLException {
        String completion = rs.getString("completion_date");
        LocalDate completionDate = (completion == null || completion.isBlank())
                ? null
                : LocalDate.parse(completion);
        try {
            return new Well(
                    rs.getString("id"),
                    rs.getString("name"),
                    rs.getString("operator"),
                    rs.getString("field"),
                    rs.getString("location"),
                    WellStatus.fromCsv(rs.getString("status")),
                    completionDate);
        } catch (IllegalArgumentException e) {
            throw new DataAccessException("Invalid well row in the database: " + e.getMessage(), e);
        }
    }

    private static ProductionRecord mapProduction(ResultSet rs) throws SQLException {
        try {
            return new ProductionRecord(
                    rs.getString("well_id"),
                    LocalDate.parse(rs.getString("production_date")),
                    rs.getDouble("oil_bbl_d"),
                    rs.getDouble("gas_mscf_d"),
                    rs.getDouble("water_bbl_d"));
        } catch (RuntimeException e) {
            throw new DataAccessException("Invalid production row in the database: " + e.getMessage(), e);
        }
    }
}
