# Learning notes — Well Production Viewer

This document explains the design choices in the project so you can talk about them in interviews and extend the app confidently.

## Layered architecture

The code is split so each layer has one job:

1. **Model** — plain data (`Well`, `ProductionRecord`, `WellStatus`). No Swing, no I/O.
2. **Repository** — how data is loaded. The UI never opens a CSV file.
3. **Service** — rules and calculations (name search, status filter, averages).
4. **UI** — shows data and reacts to clicks/menus.

**Dependency direction:** UI → Service → Repository interface ← CSV (or later JDBC) implementation.

Why this matters: if you change storage, you rewrite one class — not the screens.

## Why a repository interface?

`ProductionRepository` is a small contract:

- `findAllWells()`
- `findWellById(...)`
- `findProductionByWellId(...)`

`CsvProductionRepository` implements it today. 
Tomorrow you can add `JdbcProductionRepository` with the same methods. 
`WellService` and the Swing panels keep working because they depend on the interface, not on CSV details.

Interview phrasing: *“I inverted the dependency so the service owns the abstraction and the CSV/JDBC adapters plug in.”*

## Why service vs UI?

Swing code is easy to clutter with `if` statements and math. 
Putting filtering and averages in `WellService` means:

- Logic is unit-testable without opening a window.
- Panels stay thin: read inputs → call service → update tables/labels.
- You avoid duplicating average formulas in multiple listeners.

Rule of thumb: if it would still make sense in a headless CLI, it belongs in the service (or model), not in a panel.

## CSV parsing pitfalls (and how this project handles them)

| Pitfall | Approach here |
| --- | --- |
| Wrong column count | Fail the load with a clear line number |
| Bad dates / status enums | Strict `yyyy-MM-dd` and `WellStatus.fromCsv` |
| Commas inside fields | Sample data avoids quoted commas; splitter is simple on purpose |
| Silent bad rows | Malformed rows throw `DataAccessException` instead of skipping |
| Encoding | Read as UTF-8 explicitly |

For production systems you would usually use a real CSV library (OpenCSV, Apache Commons CSV) and support quoted fields. Keeping the parser small here is intentional for a learning project.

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

## Next step: JDBC behind the same interface

Sketch (not implemented in MVP):

1. Create `JdbcProductionRepository implements ProductionRepository`.
2. Use `DriverManager` / `DataSource` and SQL `SELECT` for wells and production.
3. In `App.createService()`, construct JDBC instead of CSV (or choose via a flag).
4. Keep `WellService` and UI unchanged.

Schema ideas:

```sql
CREATE TABLE wells (
  id VARCHAR PRIMARY KEY,
  name VARCHAR NOT NULL,
  field VARCHAR NOT NULL,
  location VARCHAR NOT NULL,
  status VARCHAR NOT NULL,
  completion_date DATE NOT NULL
);

CREATE TABLE production (
  well_id VARCHAR NOT NULL,
  production_date DATE NOT NULL,
  oil_bbl_d DOUBLE NOT NULL,
  gas_mscf_d DOUBLE NOT NULL,
  water_bbl_d DOUBLE NOT NULL,
  PRIMARY KEY (well_id, production_date)
);
```

## Three small self-learning improvements

1. **Charts** — add a simple JFreeChart (or custom `JPanel` paint) for oil vs month for the selected well.
2. **Quoted CSV / export** — support commas in location fields and an “Export filtered wells” menu action.
3. **JDBC + SQLite** — ship a file-based DB and a `JdbcProductionRepository`, toggled from `App`, to practice the extension point for real.

## Glossary

- **API well id** — regulatory-style identifier (here fictional `42-...` strings).
- **bbl/d** — barrels per day (oil/water rate).
- **Mscf/d** — thousand standard cubic feet per day (gas rate).
- **EDT** — Swing Event Dispatch Thread.
