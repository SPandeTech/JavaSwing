# Well Production Viewer

A desktop Java Swing application for browsing oil & gas wells and monthly production history. 
Built as a small, resume-ready portfolio project with a clean layered architecture — 
no Spring, no database in the MVP.

**Stack:** Java 17+, Maven, Swing, JUnit 5, SLF4J + Logback

## Features

- Browse ~10 sample wells (API id, field, location, status, completion date)
- Search wells by name and filter by status (`ACTIVE`, `SHUT_IN`, `ABANDONED`, `DRILLING`)
- View 12 months of production (oil bbl/d, gas Mscf/d, water bbl/d)
- Summary metrics: average oil/gas/water and latest month
- Refresh CSV data, About dialog, and recoverable error dialogs

## Architecture

```
UI (Swing) → WellService → ProductionRepository ← CsvProductionRepository
```

| Layer | Responsibility |
| --- | --- |
| `model` | Domain types (`Well`, `ProductionRecord`, `WellStatus`) |
| `repository` | Data access interface + CSV implementation |
| `service` | Filtering and production summaries (business logic) |
| `ui` | Swing frames/panels — presentation and events only |

JDBC later: implement `JdbcProductionRepository` and wire it in `App` — UI and service stay the same. 
See [LEARNING.md](LEARNING.md).

## Run in IntelliJ IDEA (recommended)

1. **File → Open** and select this project's `pom.xml` (or the project folder).
2. Trust / import as a Maven project; wait for dependencies to download.
3. Confirm **Project SDK** is Java 17 or newer (**File → Project Structure → Project**).
4. Open `src/main/java/com/somyapande/wellviewer/App.java`.
5. Click the green run gutter next to `main`, or **Run → Run 'App'**.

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

## Sample data

CSV files live under `src/main/resources/`:

- `wells.csv` — well identity and metadata
- `production.csv` — monthly production rows (`yyyy-MM-dd` dates)

### How to add another well

1. Append a row to `wells.csv`:

   ```text
   42-999-12345,My New Well,Eagle Ford,Karnes County TX,ACTIVE,2023-07-01
   ```

2. Append 12 monthly rows to `production.csv` for that well id:

   ```text
   42-999-12345,2024-09-01,150.0,400.0,20.0
   42-999-12345,2024-10-01,148.0,395.0,20.5
   ...
   ```

3. Refresh in the app (**File → Refresh**) or restart.

Keep columns unquoted and free of embedded commas (the MVP parser is intentionally simple).

## Package layout

```
com.somyapande.wellviewer
├── App.java
├── model/
├── repository/
├── service/
└── ui/
```

## License

Portfolio / learning project — use and adapt freely for your own resume demos.
