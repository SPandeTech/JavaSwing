# Learning notes — Well Production Viewer

This document explains the design choices in the project so you can talk about them in interviews and extend the app confidently.

## Layered architecture

The code is split so each layer has one job:

1. **Model** — plain data (`Well`, `ProductionRecord`, `WellStatus`). No Swing, no I/O.
2. **Repository** — how data is loaded. The UI never opens a CSV file.
3. **Service** — rules and calculations (name search, status filter, averages).
4. **UI** — shows data and reacts to clicks/menus.

**Dependency direction:** UI → Service → Repository interface ← JDBC (SQLite) implementation. CSV remains the import source.

Why this matters: if you change storage, you rewrite one class — not the screens.

## Why a repository interface?

`ProductionRepository` is a small contract:

- `findAllWells()`
- `findWellById(...)`
- `findProductionByWellId(...)`

`JdbcProductionRepository` implements it at runtime. 
`CsvProductionRepository` still loads the ECMC CSV for tests and for the one-time import path. 
`WellService` and the Swing panels keep working because they depend on the interface, not on CSV or SQL details.

Interview phrasing: *“I inverted the dependency so the service owns the abstraction and the CSV/JDBC adapters plug in.”*

## Why service vs UI?

Swing code is easy to clutter with `if` statements and math. 
Putting filtering and averages in `WellService` means:

- Logic is unit-testable without opening a window.
- Panels stay thin: read inputs → call service → update tables/labels.
- You avoid duplicating average formulas in multiple listeners.

Rule of thumb: if it would still make sense in a headless CLI, it belongs in the service (or model), not in a panel.

## CSV parsing pitfalls (and how this project handles them)

The ECMC yearly file is parsed with Apache Commons CSV in `EcmcCsvParser`.

| Pitfall | Approach here |
| --- | --- |
| Quoted commas in well names | Commons CSV keeps the comma inside the field |
| Literal `NULL` volumes | Treated as zero |
| Multi-zone months | Sum oil/gas/water, keep max days, join formation codes |
| Unknown status codes | Map the nine ECMC codes; unknown codes fall back to `SHUT_IN` |
| Silent bad rows | Malformed rows throw `DataAccessException` instead of skipping |
| Encoding | Read as UTF-8 explicitly, including a leading BOM |

## Swing threading basics (EDT)

Swing is **not** thread-safe. Almost all UI work must run on the **Event Dispatch Thread (EDT)**.

- `App.main` uses `SwingUtilities.invokeLater(...)` so the frame is created on the EDT.
- Event handlers (button clicks, list selection) already run on the EDT.
- Long work (future JDBC calls, large files) should run on a background thread, 
then update the UI with `SwingUtilities.invokeLater` or `SwingWorker`.

Never update labels/tables from a random background thread — you will get intermittent painting bugs.

## Logging vs `System.out`

The app uses **SLF4J** with **Logback**:

- User-facing problems → `JOptionPane` with a short message.
- Details / stack traces → `log.error(...)`, `log.info(...)`.

That keeps the console useful for developers without dumping noise into the UI.

## JDBC + SQLite (implemented)

The 2025 ECMC CSV is about 150 MB. Parsing it on every launch is wasted work, so the app:

1. Opens `~/.well-production-viewer/production.db` through `SqliteDatabase`.
2. Applies `db/V1__create_schema.sql` on first open and runs `PRAGMA foreign_keys = ON`.
3. If `import_meta` has no row for `2025_prod_reports_v2`, `EcmcSqliteImporter` parses the bundled zip and batch-inserts wells and production in one transaction.
4. Serves queries from `JdbcProductionRepository`. `WellService` and the UI stay unchanged.

`findAllWells()` caches the well list because the search box filters in memory on every keystroke. Production history is a `SELECT ... WHERE well_id = ? ORDER BY production_date`.

Refresh rebuilds the JDBC repository against the same file. It does not re-read the CSV. Delete the database file to import again.

Startup import runs on a `SwingWorker` so the first launch does not freeze the Event Dispatch Thread.

## Three small self-learning improvements

1. **Charts** — add a simple JFreeChart (or custom `JPanel` paint) for oil vs month for the selected well. *(done)*
2. **Quoted CSV / export** — support commas in location fields and an “Export filtered wells” menu action.
3. **JDBC + SQLite** — ship a file-based DB and a `JdbcProductionRepository`, toggled from `App`, to practice the extension point for real. *(done)*

## Glossary

- **API well id** — regulatory identifier. Colorado wells in this app use `05-county-sequence-sidetrack`.
- **bbl/d** — barrels per day (oil/water rate).
- **Mscf/d** — thousand standard cubic feet per day (gas rate).
- **EDT** — Swing Event Dispatch Thread.
