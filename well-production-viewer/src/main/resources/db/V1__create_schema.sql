-- Portable well + monthly production schema for SQLite and PostgreSQL.
--
-- Both engines accept TEXT and DOUBLE PRECISION. Dates are ISO-8601 text
-- (YYYY-MM-DD), not a vendor DATE type: lexical order matches chronological
-- order, so ORDER BY production_date works the same on both.
--
-- completion_date is nullable because ECMC yearly production files have no
-- completion date. operator defaults to '' so a row from the bundled wells.csv
-- (no operator column) still fits.
--
-- status stores a WellStatus name: ACTIVE, SHUT_IN, ABANDONED, DRILLING.
--
-- Keep this script free of engine-specific statements. SQLite only enforces
-- the foreign key when the connection turns enforcement on; that setup belongs
-- in the connection code (a later stage), not in this file.

CREATE TABLE wells (
    id              TEXT NOT NULL PRIMARY KEY,
    name            TEXT NOT NULL,
    operator        TEXT NOT NULL DEFAULT '',
    field           TEXT NOT NULL,
    location        TEXT NOT NULL,
    status          TEXT NOT NULL,
    completion_date TEXT NULL
);

CREATE TABLE production (
    well_id         TEXT NOT NULL,
    production_date TEXT NOT NULL,
    oil_bbl_d       DOUBLE PRECISION NOT NULL,
    gas_mscf_d      DOUBLE PRECISION NOT NULL,
    water_bbl_d     DOUBLE PRECISION NOT NULL,
    PRIMARY KEY (well_id, production_date),
    FOREIGN KEY (well_id) REFERENCES wells (id) ON DELETE CASCADE,
    CHECK (oil_bbl_d >= 0),
    CHECK (gas_mscf_d >= 0),
    CHECK (water_bbl_d >= 0)
);

-- History for one well, oldest month first (the path findProductionByWellId uses).
CREATE INDEX idx_production_well_date ON production (well_id, production_date);
