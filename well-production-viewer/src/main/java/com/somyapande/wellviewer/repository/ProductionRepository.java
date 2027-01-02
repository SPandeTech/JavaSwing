package com.somyapande.wellviewer.repository;

import com.somyapande.wellviewer.model.ProductionRecord;
import com.somyapande.wellviewer.model.Well;

import java.util.List;
import java.util.Optional;

/**
 * Data-access contract for wells and production history.
 * <p>
 * Runtime implementation: {@link JdbcProductionRepository} over SQLite.
 * {@link CsvProductionRepository} still loads the ECMC CSV and is used by tests
 * and by the one-time importer's parser.
 */
public interface ProductionRepository {

    /**
     * Loads all wells.
     *
     * @return immutable list of wells (may be empty)
     * @throws DataAccessException if the underlying store cannot be read or parsed
     */
    List<Well> findAllWells();

    /**
     * Finds a well by its unique API-style id.
     *
     * @param wellId well identifier
     * @return the well if present
     * @throws DataAccessException if the underlying store cannot be read or parsed
     */
    Optional<Well> findWellById(String wellId);

    /**
     * Loads production history for a well, newest month last (chronological ascending).
     *
     * @param wellId well identifier
     * @return immutable list of records (empty if the well has no history)
     * @throws DataAccessException if the underlying store cannot be read or parsed
     */
    List<ProductionRecord> findProductionByWellId(String wellId);
}
