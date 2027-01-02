# Well Production Viewer

A desktop Java Swing application for browsing Colorado ECMC wells and monthly production history.
Built as a small, resume-ready portfolio project with a clean layered architecture — no Spring.

**Stack:** Java 17+, Maven, Swing, SQLite (JDBC), JUnit 5, SLF4J + Logback

## Features

- Browse wells from the 2025 ECMC production report (API id, operator, field, location, status)
- Search wells by name and filter by status (`ACTIVE`, `SHUT_IN`, `ABANDONED`, `DRILLING`)
- View monthly production (oil bbl/d, gas Mscf/d, water bbl/d)
- Summary metrics: average oil/gas/water and latest month
- Refresh from SQLite, About dialog, and recoverable error dialogs

## Architecture

```
UI (Swing) → WellService → ProductionRepository ← JdbcProductionRepository (SQLite)
                                                      ↑
                                         one-time import of the ECMC CSV
```

| Layer | Responsibility |
| --- | --- |
| `model` | Domain types (`Well`, `ProductionRecord`, `WellStatus`) |
| `ecmc` | Parse and clean the yearly ECMC production CSV |
| `repository` | Data access interface, CSV loader, SQLite import, JDBC queries |
| `service` | Filtering and production summaries (business logic) |
| `ui` | Swing frames/panels — presentation and events only |

The first launch parses `2025_prod_reports_v2.csv` (about 150 MB uncompressed) and writes
`~/.well-production-viewer/production.db`. Later launches open that file and skip the CSV.
Override the database path with `-Dwellviewer.sqlite.path=/path/to/production.db`.
Delete the `.db` file to force a fresh import.

See [LEARNING.md](LEARNING.md).

## Run in IntelliJ IDEA (recommended)

1. **File → Open** and select this project's `pom.xml` (or the project folder).
2. Trust / import as a Maven project; wait for dependencies to download.
3. Confirm **Project SDK** is Java 17 or newer (**File → Project Structure → Project**).
4. Open `src/main/java/com/somyapande/wellviewer/App.java`.
5. Click the green run gutter next to `main`, or **Run → Run 'App'**.

The first run imports the bundled report and can take a little while. After that, startup reads SQLite.

### Run tests in IntelliJ

- Right-click `src/test/java` → **Run 'All Tests'**, or run an individual test class.

## Run from the command line

```bash
# Compile and run unit tests
mvn test

# Launch the desktop app
mvn exec:java
```

Or build a jar and run:

```bash
mvn -q package
java -jar target/well-production-viewer-1.0.0-SNAPSHOT.jar
```

Requires a graphical display (local desktop, or a VM with `DISPLAY` set).
`mvn exec:java` is the reliable command-line launch: the plain jar does not bundle JDBC or other dependencies.

## Data

The app ships `src/main/resources/2025_prod_reports_v2.zip` (Colorado ECMC yearly production).
`EcmcCsvParser` turns that file into wells and monthly rates. `EcmcSqliteImporter` writes those
rows into SQLite using `src/main/resources/db/V1__create_schema.sql`.

Completion dates are stored as SQL `NULL` because the yearly production file does not include them.
The detail panel shows `N/A` in that case.

## Package layout

```
com.somyapande.wellviewer
├── App.java
├── ecmc/
├── model/
├── repository/
├── service/
└── ui/
```

## License

Portfolio / learning project — use and adapt freely for your own resume demos.
