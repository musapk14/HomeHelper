# HomeHelper

HomeHelper is a JavaFX desktop application for managing dormitory/residence operations — resident records, room allocation, fee calculation, payments, and compatibility-based roommate matching — backed by a MySQL database.

## Features

- Resident and room management (CRUD)
- Compatibility-based room allocation engine
- Fee calculation and adjustment tracking
- Payment tracking
- Audit logging
- Simulation engine for testing allocation scenarios
- Report generation
- Dark-themed JavaFX UI

## Tech Stack

- **Language:** Java 24
- **UI:** JavaFX 24.0.2
- **Database:** MySQL 8.x

## Project Structure

```
src/
├── db/          DatabaseConnection (singleton)
├── model/       Resident, Room, Payment, PreferenceProfile, etc.
├── dao/         Data access objects for each entity
├── engine/      FeeCalculator, SimulationEngine, CompatibilityScorer, ReportGenerator
├── ui/          App entry point, MainLayout, styles.css
│   └── views/   Individual screen views
└── Main.java    Standalone test harness

projectSchema.sql       Creates all database tables
homehelperdemodata.sql  Sample data for testing
resetdb.sql             Drops and rebuilds the schema from scratch
docs/Class_Diagram.png  UML class diagram
```

## Setup

### Requirements

- [JDK 24](https://www.oracle.com/java/technologies/downloads/#java24)
- [JavaFX 24.0.2 SDK](https://gluonhq.com/products/javafx/) (Windows SDK zip)
- [MySQL 8.x](https://dev.mysql.com/downloads/mysql/)
- [MySQL Connector/J](https://dev.mysql.com/downloads/connector/j/) (`mysql-connector-j-9.6.0.jar`)

After installing the JDK, make sure `JAVA_HOME` is set and `%JAVA_HOME%\bin` is on your `PATH`. Verify with:

```
java -version
javac -version
```

### Folder layout expected by the build script

```
project/
├── src/                (this repo's contents)
├── lib/
│   ├── mysql-connector-j-9.6.0.jar
│   └── openjfx-24-sdk/
│       └── javafx-sdk-24.0.2/
│           └── lib/    <- JavaFX jars go here
├── bin/                 (created automatically on compile)
└── run-homehelper.bat
```

The `lib/` folder isn't included in this repo (see `.gitignore`) — download the JavaFX SDK and MySQL connector separately and place them as shown above.

### Database setup

```sql
CREATE DATABASE semester_project;
```

Then load the schema:

```
mysql -u root -p semester_project < projectSchema.sql
```

Optionally load sample data:

```
mysql -u root -p semester_project < homehelperdemodata.sql
```

To wipe and rebuild from scratch at any point:

```
mysql -u root -p semester_project < resetdb.sql
```

### Configuring database credentials

By default the app expects:

- Host: `localhost`
- Port: `3306`
- Database: `semester_project`
- User: `root`

Set your password via an environment variable rather than editing the source:

```
set HOMEHELPER_DB_PASSWORD=your_password_here
```

(or `HOMEHELPER_DB_URL` / `HOMEHELPER_DB_USER` to override the other connection details).

### Running

Double-click `run-homehelper.bat` (or run it from a command prompt in the project root). It will compile the project and launch the app automatically.

Manual compile/run, if you'd rather not use the script:

```
javac --module-path "lib\openjfx-24-sdk\javafx-sdk-24.0.2\lib" --add-modules javafx.controls,javafx.fxml -cp "lib\mysql-connector-j-9.6.0.jar" -d bin src\db\*.java src\model\*.java src\dao\*.java src\engine\*.java src\ui\*.java src\ui\views\*.java

java --module-path "lib\openjfx-24-sdk\javafx-sdk-24.0.2\lib" --add-modules javafx.controls,javafx.fxml -cp "bin;lib\mysql-connector-j-9.6.0.jar" ui.App
```

### Troubleshooting

| Problem | Fix |
|---|---|
| `'javac' is not recognized` | Add `%JAVA_HOME%\bin` to your PATH |
| `MySQL JDBC Driver not found` | Make sure the connector JAR is at `lib\mysql-connector-j-9.6.0.jar` exactly |
| `Failed to connect to the database` | Check MySQL is running and credentials are correct |
| `JavaFX runtime components are missing` | Confirm the SDK is at `lib\openjfx-24-sdk\javafx-sdk-24.0.2\lib\` |
| `Compilation failed / cannot find symbol` | Check that the folder structure matches the layout above |

## Notes

- The app opens a single database connection per session (singleton pattern).
- `styles.css` is loaded at runtime from `src/ui/` — don't move it.
- `bin/` is safe to delete at any time; it's recreated on compile.

## Author

Muhammad Musa
