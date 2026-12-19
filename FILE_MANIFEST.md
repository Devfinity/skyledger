# FILE_MANIFEST.md — SkyLedger

Paths are relative to the repository root.

## Documents

| File | Purpose | Introduced | Last changed |
|---|---|---|---|
| `ARCHITECTURE.md` | Identity, toolchain, packages, contracts, decisions | Phase 0 | Phase 3 |
| `PROJECT_STATE.md` | Current phase, verification level, pending items | Phase 0 | Phase 3 |
| `FILE_MANIFEST.md` | This file | Phase 0 | Phase 3 |
| `CHANGELOG.md` | Per-phase changes | Phase 0 | Phase 3 |
| `TESTING.md` | Build commands, checklists, test plans | Phase 0 | Phase 3 |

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


## Java sources added or changed in Phase 3

| File | Status | Purpose |
|---|---|---|
| `src/main/java/com/skyledger/api/ApiException.java`, `HttpSource.java`, `JavaHttpSource.java`, `HypixelApi.java` | NEW | HTTP client on the JDK's built-in client (gzip, size limit, status errors) and the three endpoint addresses |
| `src/main/java/com/skyledger/api/JsonFields.java`, `BazaarParser.java`, `AuctionPageParser.java`, `ItemListParser.java`, `ItemNbt.java` | NEW | Careful JSON readers and the small NBT reader for auction items |
| `src/main/java/com/skyledger/common/ItemInfo.java` | NEW | Item id and name |
| `src/main/java/com/skyledger/catalog/ItemCatalog.java`, `CatalogService.java`, `CatalogData.java` | NEW | Item list: download, cache (`items.json`), search |
| `src/main/java/com/skyledger/pricing/PriceMethod.java`, `UnavailableReason.java` | REPLACE | Real methods (placeholder removed), new reason NOT_LINKED |
| `src/main/java/com/skyledger/pricing/PriceService.java` | REPLACE | Adds refresh, status and Bazaar mode |
| `src/main/java/com/skyledger/pricing/RefreshResult.java`, `PriceStatus.java`, `BazaarMode.java`, `BazaarModeSetting.java`, `PriceCacheData.java`, `CachedPriceService.java` | NEW | Real price service, gate, cache |
| `src/main/java/com/skyledger/pricing/PlaceholderPriceService.java` | **DELETE** | Fake prices are gone (a test-only copy lives in the tests) |
| `src/main/java/com/skyledger/lists/ListEntry.java`, `ListService.java`, `CostSummary.java` | REPLACE | Linking, wanted ids, refresh passthrough, unlinked counts |
| `src/main/java/com/skyledger/core/SkyLedgerApp.java`, `SkyLedgerConfig.java` | REPLACE | Wiring for catalog, prices, threads; `bazaarMode` setting |
| `src/main/java/com/skyledger/ui/ItemPickerScreen.java` | NEW | Suggests items for a typed name |
| `src/main/java/com/skyledger/ui/InfoScreen.java` | NEW | Read-only details screen (revision 1) |
| `src/main/java/com/skyledger/pricing/BazaarDetails.java` | NEW | Bazaar buy/sell/order details (revision 1) |
| `src/main/java/com/skyledger/ui/lists/PriceText.java` | NEW | Price and status texts |
| `src/main/java/com/skyledger/ui/lists/ListsScreen.java`, `ListDetailScreen.java` | REPLACE | Refresh, mode button, status line, Link button, picker flow |
| `src/main/resources/assets/skyledger/lang/en_us.json` | REPLACE | Phase 3 text |
| `src/test/java/com/skyledger/api/ParsersTest.java` (11), `FakeHttp.java`, `NbtTestData.java` | NEW | Parser tests and helpers |
| `src/test/java/com/skyledger/catalog/CatalogServiceTest.java` | NEW | 3 tests |
| `src/test/java/com/skyledger/pricing/CachedPriceServiceTest.java` (21), `TestPrices.java`, `MutableClock.java` | NEW | Price service tests and helpers |
| `src/test/java/com/skyledger/pricing/PlaceholderPriceServiceTest.java` | **DELETE** | |
| `src/test/java/com/skyledger/lists/ListServiceTest.java` | REPLACE | 27 tests (7 new) |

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

`<minecraft folder>/config/skyledger/config.json`, `lists.json`, `prices.json` and `items.json`, and their `.bak` and `.corrupt-*` siblings.


## Phase 3 revision 2 (your test feedback)
| File | Status | Purpose |
|---|---|---|
| `src/main/java/com/skyledger/ui/ItemFormScreen.java` | NEW | Add/Edit item form with search-as-you-type suggestions and icons |
| `src/main/java/com/skyledger/ui/ItemIcons.java` | NEW | Draws an item icon from a SkyBlock material |
| `src/main/java/com/skyledger/ui/ItemPickerScreen.java` | **DELETE by hand** | Replaced by the inline suggestions |
| `src/main/java/com/skyledger/ui/lists/ListDetailScreen.java` | REPLACE | Uses the new form, icons, no status line, no Link button |
| `src/main/java/com/skyledger/common/ItemInfo.java` | REPLACE | Adds `material` |
| `src/main/java/com/skyledger/common/ItemNames.java`, `LegacyMaterials.java` | NEW | Names for books/Bazaar-only ids; old to new material names |
| `src/main/java/com/skyledger/api/AuctionItemKeys.java` | NEW | Keys for pets, books, runes, potions, shards |
| `src/main/java/com/skyledger/api/Errors.java` | NEW | Describes any exception, never "null" |
| `src/main/java/com/skyledger/api/AuctionPageParser.java`, `ItemNbt.java`, `ItemListParser.java`, `JavaHttpSource.java` | REPLACE | Family keys, extra attributes, material, HTTP/1.1 and retry |
| `src/main/java/com/skyledger/catalog/CatalogService.java`, `CatalogData.java`, `ItemCatalog.java` | REPLACE | Discovered items, typo search, id-word search |
| `src/main/java/com/skyledger/pricing/CachedPriceService.java` | REPLACE | Scan without Bazaar, discoveries, error text, progress |
| `src/main/java/com/skyledger/core/SkyLedgerApp.java` | REPLACE | Passes catalog discoveries to the price service |
| `src/main/resources/assets/skyledger/lang/en_us.json` | REPLACE | Picker keys removed, form keys added |
| Tests | NEW/REPLACE | `AuctionItemKeysTest`, `ItemNamesTest`, `NbtTestData`, `FakeHttp`, `CatalogServiceTest`, `CachedPriceServiceTest` |
