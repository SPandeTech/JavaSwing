package com.somyapande.wellviewer.repository;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Locks the portable DDL the next stage will execute. It does not open a database.
 */
class SchemaScriptTest {

    @Test
    void v1ScriptDeclaresWellsProductionAndTheHistoryIndex() throws IOException {
        String sql;
        try (InputStream in = SchemaScriptTest.class.getResourceAsStream("/db/V1__create_schema.sql")) {
            assertNotNull(in, "classpath resource /db/V1__create_schema.sql");
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        String lower = sql.toLowerCase(Locale.ROOT);

        assertTrue(lower.contains("create table wells"));
        assertTrue(lower.contains("operator"));
        assertTrue(lower.contains("completion_date"));
        assertTrue(lower.contains("create table production"));
        assertTrue(lower.contains("primary key (well_id, production_date)"));
        assertTrue(lower.contains("references wells (id) on delete cascade"));
        assertTrue(lower.contains("check (oil_bbl_d >= 0)"));
        assertTrue(lower.contains("check (gas_mscf_d >= 0)"));
        assertTrue(lower.contains("check (water_bbl_d >= 0)"));
        assertTrue(lower.contains("create index idx_production_well_date"));

        assertFalse(lower.contains("pragma"), "SQLite-only setup does not belong in the shared script");
        assertFalse(lower.contains("serial"));
        assertFalse(lower.contains("autoincrement"));
    }
}
