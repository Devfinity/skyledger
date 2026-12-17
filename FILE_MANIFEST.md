# FILE_MANIFEST.md — SkyLedger

Paths are relative to the repository root.

## Documents

| File | Purpose | Introduced | Last changed |
|---|---|---|---|
| `ARCHITECTURE.md` | Identity, toolchain, packages, contracts, decisions | Phase 0 | Phase 1 |
| `PROJECT_STATE.md` | Current phase, verification level, pending items | Phase 0 | Phase 1 |
| `FILE_MANIFEST.md` | This file | Phase 0 | Phase 1 |
| `CHANGELOG.md` | Per-phase changes | Phase 0 | Phase 1 |
| `TESTING.md` | Build commands, checklists, test plans | Phase 0 | Phase 1 |

## Build and metadata (Phase 1)

| File | Purpose |
|---|---|
| `settings.gradle` | Plugin repositories (Fabric Maven, Maven Central) and project name |
| `build.gradle` | Loom plugin, Minecraft/Fabric dependencies, Java 25, JUnit |
| `gradle.properties` | Version pins (Minecraft, Loader, Loom, Fabric API) and mod version |
| `.gitignore` | Keeps build output, IDE files and run folder out of Git |
| `src/main/resources/fabric.mod.json` | Mod metadata, client entry point, dependencies |
| `src/main/resources/assets/skyledger/lang/en_us.json` | English text for the keybind and menu |

## Java sources (Phase 1)

| File | Package | Purpose |
|---|---|---|
| `src/main/java/com/skyledger/core/SkyLedgerClient.java` | core | Client entry point: keybind, `/skyledger` command, opens the menu |
| `src/main/java/com/skyledger/core/SkyLedgerApp.java` | core | Builds and wires the app (config store, menu) |
| `src/main/java/com/skyledger/core/SkyLedgerConfig.java` | core | Settings model (`schemaVersion`, `debugLogging`) |
| `src/main/java/com/skyledger/storage/JsonFileStore.java` | storage | Safe JSON file persistence, no Minecraft imports |
| `src/main/java/com/skyledger/ui/MenuEntry.java` | ui | One menu button (available or planned) |
| `src/main/java/com/skyledger/ui/MainMenuScreen.java` | ui | The main menu screen |
| `src/test/java/com/skyledger/storage/JsonFileStoreTest.java` | test | 10 JUnit tests for `JsonFileStore` |

The `common` package from ARCHITECTURE.md has no Phase 1 content and is created in Phase 2.

## Files you must generate yourself (binary or tool-created)

`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` and `gradle/wrapper/gradle-wrapper.properties` cannot be delivered as text. See TESTING.md, step 3, for two ways to create them.

## Files created at runtime (do not commit)

`<minecraft folder>/config/skyledger/config.json` and its `.bak` and `.corrupt-*` siblings.
