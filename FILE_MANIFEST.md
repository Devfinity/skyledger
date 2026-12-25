# FILE_MANIFEST.md — SkyLedger

Paths are relative to the repository root.

## Cleanup (deleted `src/main/java/com/skyledger/ui/InfoScreen.java`; modified `ui/lists/PriceText.java`, `lang/en_us.json`, `CHANGELOG.md`, `FILE_MANIFEST.md`)

## Licence (added `LICENSE`; modified `fabric.mod.json`, `THIRD_PARTY_NOTICES.md`, `PROJECT_STATE.md`, `CHANGELOG.md`)

## Phase 8 rev2 (modified, nothing added or deleted)
`ui/ThemedScreen.java`, `ui/CongratsScreen.java`, `ui/FormScreen.java`, `ui/ItemFormScreen.java`, `ui/ConfirmDialogScreen.java`, `ui/dashboard/DashboardScreen.java`, `ui/lists/ListsScreen.java`, `ui/lists/ListDetailScreen.java`, `ui/sidequests/SidequestsScreen.java`, `ui/sidequests/SidequestDetailScreen.java`, plus the five docs.

## Documents

| File | Purpose | Introduced | Last changed |
|---|---|---|---|
| `ARCHITECTURE.md` | Identity, toolchain, packages, contracts, decisions | Phase 0 | Phase 7 |
| `PROJECT_STATE.md` | Current phase, verification level, pending items | Phase 0 | Phase 7 |
| `FILE_MANIFEST.md` | This file | Phase 0 | Phase 7 |
| `CHANGELOG.md` | Per-phase changes | Phase 0 | Phase 7 |
| `TESTING.md` | Build commands, checklists, test plans | Phase 0 | Phase 7 |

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
| `src/main/java/com/skyledger/ui/Theme.java` | ui | Obsidian & Dusty Rose colour constants (replaces `ui/dashboard/Theme.java`) |
| `src/main/java/com/skyledger/ui/ThemedScreen.java` | ui | Base class: dark background, header, pager, button skins |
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

`<minecraft folder>/config/skyledger/config.json`, `lists.json`, `sidequests.json` (Phase 4), `prices.json` and `items.json`, and their `.bak` and `.corrupt-*` siblings.



## Phase 7

NEW: `dashboard/Dashboard.java`, `GoalProgress.java`, `QuestProgress.java`, `Milestone.java`, `MilestoneItem.java`, `MarketRow.java`, `RecentGoal.java`, `DashboardService.java`; `ui/dashboard/DashboardScreen.java`, `ui/CongratsScreen.java`; tests `dashboard/DashboardServiceTest.java`, `common/CoinFormatTest.java`.
MODIFIED: `common/CoinFormat.java` (`compact`), `core/SkyLedgerApp.java` (Dashboard menu entry; `DashboardService` gets the price service), `ui/lists/ListDetailScreen.java`, `ui/sidequests/SidequestDetailScreen.java` (congratulations screen after completion), `lang/en_us.json`. Nothing deleted.

## Phase 6 revision 1

MODIFIED: `lists/ListService.java`, `sidequests/SidequestService.java` (completed goal removed), `history/HistoryService.java` (`clear()`), `ui/history/HistoryScreen.java` (Clear history button), `ui/lists/ListDetailScreen.java`, `ui/sidequests/SidequestDetailScreen.java` (return to parent), `lang/en_us.json`, tests `ListServiceTest`, `ListBulkAddTest`, `SidequestServiceTest`, `HistoryServiceTest`. No files deleted or added.

## Phase 6
| File | Status | Purpose |
|---|---|---|
| `src/main/java/com/skyledger/history/GoalRecord.java`, `HistoryData.java`, `HistoryStats.java`, `HistoryService.java` | NEW | Append-only goal history, `CompletionListener` implementation |
| `src/main/java/com/skyledger/ui/history/HistoryScreen.java`, `HistoryDetailScreen.java` | NEW | History list and detail screens |
| `src/main/java/com/skyledger/core/SkyLedgerApp.java` | REPLACE | Creates `history.json` store, the history service, and passes it as the completion listener; History menu entry on |
| `src/main/resources/assets/skyledger/lang/en_us.json` | REPLACE | History texts |
| `src/test/java/com/skyledger/history/HistoryServiceTest.java` | NEW | 8 tests |

Nothing needs deleting. New runtime file: `config/skyledger/history.json`.

## Phase 5 (this zip also carries the Phase 4 revision 2 files)
| File | Status | Purpose |
|---|---|---|
| `src/main/java/com/skyledger/recipes/*.java` (`RecipeType`, `Ingredient`, `Recipe`, `RecipeSource`, `RecipeIds`, `RecipeData`, `NeuRecipeParser`, `ArchiveFetcher`, `JavaArchiveFetcher`, `NeuRecipeSource`, `RecipeService`) | NEW | Recipe model, download and reading of NEU-REPO, cost calculation |
| `src/main/java/com/skyledger/ui/recipes/RecipesScreen.java`, `RecipeBreakdownScreen.java` | NEW | The two recipe screens |
| `src/main/java/com/skyledger/core/SkyLedgerApp.java` | REPLACE | Wires recipes, turns the Recipes menu entry on |
| `src/main/resources/assets/skyledger/lang/en_us.json` | REPLACE | Recipe texts |
| `src/main/java/com/skyledger/sidequests/SidequestService.java`, `Sidequest.java`, `SidequestStatus.java`, `SidequestEntry.java`, `SidequestsData.java` and `ui/sidequests/*` | REPLACE | Phase 4 revision 2 (promoted sidequest disappears) |
| `src/test/java/com/skyledger/recipes/NeuRecipeSourceTest.java`, `RecipeServiceTest.java`, `FakeCatalog.java` | NEW | 28 tests |
| `src/test/java/com/skyledger/pricing/MutableClock.java`, `TestPrices.java` | NEW/REPLACE | Test helpers |
| `THIRD_PARTY_NOTICES.md` | NEW | Credit, exact list of what is taken from NotEnoughUpdates-REPO, MIT text |
| `src/main/java/com/skyledger/recipes/NpcOffer.java` | NEW | An NPC coin offer |
| `src/test/resources/neu/*.json`, `README.txt` | NEW | 11 real NEU item files (MIT, credit in README) used as fixtures |
| `src/test/java/com/skyledger/sidequests/SidequestServiceTest.java` | REPLACE | Revision 2 tests |

Nothing needs deleting. New runtime file: `config/skyledger/recipes.json`.

## Phase 4 (sidequests, revision 2)
| File | Status | Purpose |
|---|---|---|
| `src/main/java/com/skyledger/sidequests/Sidequest.java`, `SidequestEntry.java`, `SidequestStatus.java`, `SidequestsData.java`, `SidequestException.java` | NEW | Sidequest model and file content (`sidequests.json`) |
| `src/main/java/com/skyledger/sidequests/SidequestService.java` | NEW | All sidequest rules: items, complete, promote (new list or merge), prices |
| `src/main/java/com/skyledger/lists/NewEntry.java` | NEW | An entry handed to a list in bulk |
| `src/main/java/com/skyledger/lists/ListService.java` | REPLACE | Adds `createListFrom` and `mergeEntries` |
| `src/main/java/com/skyledger/ui/sidequests/SidequestsScreen.java`, `SidequestDetailScreen.java`, `PromoteScreen.java` | NEW | The three sidequest screens |
| `src/main/java/com/skyledger/ui/lists/PriceText.java`, `ListsScreen.java`, `ListDetailScreen.java` | REPLACE | Made shareable with the sidequest screens (public members; `details` takes plain values) |
| `src/main/java/com/skyledger/core/SkyLedgerApp.java` | REPLACE | Creates `SidequestService`, turns the Sidequests menu entry on |
| `src/main/resources/assets/skyledger/lang/en_us.json` | REPLACE | Sidequest texts |
| `src/test/java/com/skyledger/sidequests/SidequestServiceTest.java`, `src/test/java/com/skyledger/lists/ListBulkAddTest.java` | NEW | 15 + 6 tests |
| `src/main/java/com/skyledger/catalog/CatalogService.java`, `src/test/java/com/skyledger/catalog/CatalogServiceTest.java` | REPLACE | Revision 4: typo ranking and pets first (+2 tests) |

Nothing needs deleting. New runtime file: `config/skyledger/sidequests.json`.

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

## Phase 7 revision 2
NEW: `ui/Theme.java`, `ui/ThemedScreen.java`.
DELETED (delete these by hand, a zip cannot delete): `ui/MenuEntry.java`, `ui/MainMenuScreen.java`, `ui/dashboard/Theme.java`.
MODIFIED: `core/SkyLedgerApp.java`, `core/SkyLedgerClient.java`, `ui/dashboard/DashboardScreen.java`, `ui/ConfirmDialogScreen.java`, `ui/CongratsScreen.java`, `ui/FormScreen.java`, `ui/ItemFormScreen.java`, `ui/lists/ListsScreen.java`, `ui/lists/ListDetailScreen.java`, `ui/sidequests/SidequestsScreen.java`, `ui/sidequests/SidequestDetailScreen.java`, `ui/sidequests/PromoteScreen.java`, `ui/history/HistoryScreen.java`, `ui/history/HistoryDetailScreen.java`, `ui/recipes/RecipeBreakdownScreen.java`, `lang/en_us.json`, the five docs.

## Phase 7 revision 3
MODIFIED only: `ui/Theme.java`, `ui/ThemedScreen.java`, and colour uses in `ui/ConfirmDialogScreen.java`, `ui/lists/ListDetailScreen.java`, `ui/sidequests/SidequestDetailScreen.java`, `ui/recipes/RecipeBreakdownScreen.java`, and every screen that used the old warning colour; docs. Nothing new, nothing to delete.

## Phase 7 revision 4
NEW: `common/IconNames.java`, `common/LayoutMath.java`; tests `common/IconNamesTest.java`, `common/LayoutMathTest.java`.
MODIFIED: `common/LegacyMaterials.java` (3 names), `ui/ItemIcons.java`, `ui/ThemedScreen.java`, `ui/FormScreen.java`, `ui/ItemFormScreen.java`, `ui/dashboard/DashboardScreen.java`, `ui/lists/ListsScreen.java`, `ui/lists/ListDetailScreen.java`, `ui/sidequests/SidequestsScreen.java`, `ui/sidequests/SidequestDetailScreen.java`, `ui/history/HistoryScreen.java`, `ui/history/HistoryDetailScreen.java`, `ui/recipes/RecipeBreakdownScreen.java`, the five docs. Nothing to delete.

## FurfSky support (ahead of Phase 8)
NEW: `ui/SkyblockStacks.java`, `core/SkyLedgerConfigTest.java` (tests).
MODIFIED: `ui/ItemIcons.java`, `core/SkyLedgerConfig.java`, `core/SkyLedgerApp.java` (one line), `src/main/resources/fabric.mod.json` (`suggests`), docs.

## Crash fix
MODIFIED: `ui/ItemIcons.java`, `CHANGELOG.md`, `FILE_MANIFEST.md`. NEW: `src/test/java/com/skyledger/ui/ItemIconsInitTest.java`.

## Phase 8
MODIFIED: `lists/ListService.java`, `ui/FormScreen.java`, `core/SkyLedgerApp.java`, `ui/sidequests/SidequestsScreen.java`, `ui/dashboard/DashboardScreen.java` (unused imports only), `lang/en_us.json` (9 unused keys removed), docs.

## Phase 8 follow-up
MODIFIED: `common/LayoutMath.java`, `common/LayoutMathTest.java` (test), `ui/ConfirmDialogScreen.java`, `ui/CongratsScreen.java`, `ui/sidequests/PromoteScreen.java`, `CHANGELOG.md`, `FILE_MANIFEST.md`.
