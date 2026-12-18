# FILE_MANIFEST.md — SkyLedger

Paths are relative to the repository root.

## Documents

| File | Purpose | Introduced | Last changed |
|---|---|---|---|
| `ARCHITECTURE.md` | Identity, toolchain, packages, contracts, decisions | Phase 0 | Phase 2 |
| `PROJECT_STATE.md` | Current phase, verification level, pending items | Phase 0 | Phase 2 |
| `FILE_MANIFEST.md` | This file | Phase 0 | Phase 2 |
| `CHANGELOG.md` | Per-phase changes | Phase 0 | Phase 2 |
| `TESTING.md` | Build commands, checklists, test plans | Phase 0 | Phase 2 |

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


## Java sources added or changed in Phase 2

| File | Status | Purpose |
|---|---|---|
| `src/main/java/com/skyledger/common/GoalStatus.java`, `GoalType.java` | NEW | Enums for goals |
| `src/main/java/com/skyledger/common/ItemKeys.java` | NEW | Normalizes typed item names into price keys |
| `src/main/java/com/skyledger/common/CoinFormat.java` | NEW | Formats coin amounts with thousands separators |
| `src/main/java/com/skyledger/common/GoalSnapshot.java` | NEW | Immutable record of a completed goal (days taken from calendar dates) |
| `src/main/java/com/skyledger/common/CompletionListener.java` | NEW | Interface called when a goal completes |
| `src/main/java/com/skyledger/pricing/PriceMethod.java`, `PriceState.java`, `UnavailableReason.java`, `PriceLookup.java` | NEW | Price result model |
| `src/main/java/com/skyledger/pricing/PriceService.java` | NEW | `lookup(String itemKey)` |
| `src/main/java/com/skyledger/pricing/PlaceholderPriceService.java` | NEW | Fake prices from the item name |
| `src/main/java/com/skyledger/storage/JsonFileStore.java` | REPLACE | Adds `toJson` and `saveJson` |
| `src/main/java/com/skyledger/storage/AsyncSaver.java` | NEW | Background file writer |
| `src/main/java/com/skyledger/lists/ListEntry.java`, `PriorityList.java`, `ListsData.java` | NEW | Persisted list model |
| `src/main/java/com/skyledger/lists/ListService.java`, `ListException.java`, `CostSummary.java` | NEW | List rules and totals |
| `src/main/java/com/skyledger/core/SkyLedgerApp.java` | REPLACE | Wires prices, lists, saver; config rewrite fix; enables the menu entry |
| `src/main/java/com/skyledger/ui/UiText.java`, `ConfirmDialogScreen.java`, `FormScreen.java` | NEW | Shared screen helpers |
| `src/main/java/com/skyledger/ui/lists/ListsScreen.java`, `ListDetailScreen.java` | NEW | The two list screens |
| `src/main/resources/assets/skyledger/lang/en_us.json` | REPLACE | Phase 2 text |
| `src/test/java/com/skyledger/lists/ListServiceTest.java` | NEW | 20 tests |
| `src/test/java/com/skyledger/common/GoalSnapshotTest.java` | NEW | 5 tests |
| `src/test/java/com/skyledger/pricing/PlaceholderPriceServiceTest.java` | NEW | 3 tests |
| `src/test/java/com/skyledger/storage/AsyncSaverTest.java` | NEW | 2 tests |

## Files you must generate yourself (binary or tool-created)

`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` and `gradle/wrapper/gradle-wrapper.properties` cannot be delivered as text. See TESTING.md, step 3, for two ways to create them.

## Files created at runtime (do not commit)

`<minecraft folder>/config/skyledger/config.json` and `lists.json`, and their `.bak` and `.corrupt-*` siblings.
