# Student Peer Tutoring and Study Collaboration System

Desktop application for SIT-ST-00070 · Group 6, Section B.
Java 25 · JavaFX (FXML + CSS) · Maven · CSV persistence.

> **Status: Day 1 of the build plan.** What exists today is the toolchain, the folder
> structure and a window that opens. No feature is implemented yet. The plan the team
> works from is [`docs/blueprint.md`](docs/blueprint.md); brand and asset status is in
> [`docs/asset-inventory.md`](docs/asset-inventory.md).

## Requirements

- **JDK 25** (verified on 25.0.4.1). No separate JavaFX SDK install is needed — JavaFX
  arrives as a Maven dependency.
- No global Maven install is required; the wrapper is committed.

## Build and run

```bash
./mvnw -q compile      # compile
./mvnw test            # run the JUnit 5 tests
./mvnw javafx:run      # launch the application
```

On Windows `cmd`, use `mvnw.cmd` instead of `./mvnw`.

The first `./mvnw` run downloads Maven 3.9.9 into `~/.m2/wrapper`; the first build
downloads JavaFX. Both are one-time and need a network connection.

## Layout

```
src/main/java/edu/sit/tutoring/
├── Launcher.java          entry point (plain main, so JavaFX starts without module flags)
├── MainApp.java           JavaFX Application: builds the first scene
├── model/                 data classes + model/enums/
├── service/               business logic, one per feature area
├── data/                  DataPaths, AppData, DataManager (CSV persistence)
├── util/                  validation, hashing, date/time helpers, CSV parsing
└── ui/                    SceneNavigator, controller/, component/, theme/
src/main/resources/
├── fxml/{auth,dashboard,profile,tutoring,reservation}/
├── css/                   main.css holds every colour token
├── images/{icons,illustrations}/
└── fonts/                 Poppins (bundled, OFL)
src/test/java/edu/sit/tutoring/{service,data}/
data/                      runtime CSV files, created on first run
docs/                      requirements, design, testing, reports, screenshots
```

**Layering rules (from the blueprint, section 3):**

1. Controllers do not contain business logic and never touch files — they call services.
2. Services do not know about FXML, `Stage` or `Scene`.
3. Only `data/` reads and writes files.
4. No colour literal outside `main.css`; no `FXMLLoader` outside `ui/SceneNavigator`.
5. Passwords are stored as PBKDF2 hash + salt, never as text.

## Brand assets

The login screen shows the **text wordmark** "SIT · Peer Tutoring". It is a placeholder,
**not** the SIT logo, and no SIT logo, emblem or app icon is used until written permission
and high-resolution files are supplied. The colour tokens in `css/main.css` are
**provisional** pending verification of the institutional palette. See
[`docs/asset-inventory.md`](docs/asset-inventory.md).

## Branches

`main` (always runnable) ← `dev` (integration) ← `feature/<area>-<short-name>`.
Commit style: `feat(auth): PBKDF2 hashing (D7)`, prefixes `feat|fix|test|docs|style|chore`.
