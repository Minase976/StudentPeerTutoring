# Student Peer Tutoring and Study Collaboration System

Desktop application for SIT, Group 6, Section B.  
Java 25 · JavaFX (FXML + CSS) · Maven · CSV persistence.

## Features

- User registration and login with PBKDF2 password hashing
- Student and peer mentor profiles with subject selection
- Availability slots with overlap checks
- Study space management and bulk weekday slot creation
- Administrator dashboard for users, subjects and spaces
- CSV-based persistence with atomic writes
- Reusable JavaFX components and light/dark theme support

## Requirements

- JDK 25
- No global Maven install is required; the wrapper is committed

## Build and run

```bash
./mvnw -q compile      # compile
./mvnw test            # run the JUnit 5 tests
./mvnw javafx:run      # launch the application
```

On Windows `cmd`, use `mvnw.cmd` instead of `./mvnw`.

The first `./mvnw` run downloads Maven 3.9.9 into `~/.m2/wrapper`; the first build downloads JavaFX. Both are one-time and need a network connection.

## Project layout

```
src/main/java/edu/sit/tutoring/
├── Launcher.java          entry point
├── MainApp.java           JavaFX Application
├── model/                 data classes and enums
├── service/               business logic by feature area
├── data/                  paths, app data and CSV manager
├── util/                  validation, hashing, CSV parsing
└── ui/                    navigation, controllers, components, theme
src/main/resources/
├── fxml/                  screens by feature area
├── css/                   colour tokens and styles
├── images/                icons and illustrations
└── fonts/                 bundled Poppins font
data/                      runtime CSV files, created on first run
```

## Testing

```bash
./mvnw test
```

## Data storage

Runtime CSV files are created in `data/` on first run. They are excluded from version control.
