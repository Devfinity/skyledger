# ARCHITECTURE.md — SkyLedger

Status: **Phases 0 to 6 approved (Phase 6 with revision 1: completed goals leave Lists/Sidequests, Clear history); Phase 7 (dashboard) delivered, awaiting your build and test.** The current state and what was verified are in PROJECT_STATE.md.

Evidence labels used below:
- **Verified (docs)**: confirmed from official or primary documentation found in search. Not a build.
- **Measured**: computed by me from data I downloaded and analysed.
- **Third-party**: stated by community projects, not by the official source.
- **Unverified**: could not be confirmed. A check is scheduled in the named phase.

## 1. Project identity

| Item | Value |
|---|---|
| Project / display name | SkyLedger |
| Mod ID | `skyledger` |
| Root package | `com.skyledger` |
| Minecraft | 26.2 |
| Java | 25 |
| Loader / mod type | Fabric, client-side only |

## 2. Toolchain (proposed pins for Minecraft 26.2)

| Item | Pin | Evidence |
|---|---|---|
| Minecraft | 26.2 (released 2026-06-16) | Verified (docs): Minecraft Wiki |
| Java | 25 | Verified (docs): Minecraft Wiki lists Java SE 25 as the minimum; Fabric porting docs say the same |
| Fabric Loader | Build against **0.19.5**; `fabric.mod.json` requires `>=0.19.3` | Verified (docs): 0.19.5 (28 Aug) is the version in the official `fabric-example-mod` 26.2 branch. 0.20.0 and 0.20.1 (Oct) also exist and Fabric's 26.4 post calls 0.20.1 the current stable; I kept 0.19.5 because it is the one the official 26.2 template uses. |
| Fabric Loom | Plugin id `net.fabricmc.fabric-loom`, version **1.18.4** | Plugin id verified (docs). Loom 1.18 (20 Sep) is the line the official 26.2 template used (`1.18-SNAPSHOT`), and 1.19 (23 Oct) is the newest release I saw. The patch number 1.18.4 is only **third-party** evidence (a dependency-bot PR). If Gradle cannot resolve it, change `loom_version` in `gradle.properties` to `1.18` plus a patch listed on the plugin page, or to the latest 1.19.x. |
| Gradle | **9.7.0** or newer 9.x. Found by build error: Loom 1.18.4 declares Gradle 9.7.0 as its required plugin API version, so the originally documented minimum 9.5.1 is not enough for it. | Verified (docs): Fabric's 26.2 post. Loom 1.17 moved to Gradle 9.5, and Fabric's 26.4 post uses 9.8.0. I could not confirm the newest 9.x for Loom 1.18, so the wrapper is generated at 9.5.1. |
| Fabric API | **0.161.2+26.2** | Found on the FabricMC/fabric-api releases page earlier in this project (two bug fixes). A later fetch only returned an October copy of that page and the official template pins `0.161.0+26.2`. If `0.161.2+26.2` cannot be resolved, use `0.161.0+26.2`. |
| Mappings | **None**. 26.1 and later are unobfuscated, so there is no `mappings` line | Verified (docs): Fabric porting guide |
| JSON | Gson, already shipped with Minecraft | no added dependency |
| HTTP | `java.net.http.HttpClient` from the JDK | no added dependency |
| Tests | JUnit Jupiter, test scope only, version pinned in Phase 1 | the only added dependency |

Rules:
- No dependency beyond Fabric Loader, Fabric API and JUnit without your approval.
- The pins above are a proposal. Nothing has been built, so none of them is proven to work together. The first `./gradlew build` on your machine is the real test.
- Newer Minecraft versions (26.3, 26.4) already have Fabric API builds. The target stays 26.2 as you specified. Whether Hypixel accepts a 26.2 client is not something I could verify.

## 3. Source sets

Client-only mod: `"environment": "client"` in `fabric.mod.json`, one `main` source set. The official example mod calls `splitEnvironmentSourceSets()`, but Loom documents that as an option for mods with client-only code beside server code, and SkyLedger has no server component. Rechecked in Phase 1: single source set kept; the project can switch later by adding that Loom option and moving `core` and `ui` into `src/client/java`.

## 4. Packages and dependency rules

```
com.skyledger.common      shared records and ids (ItemId, Coins, Clock), small utils
com.skyledger.storage     JsonFileStore, atomic writes, schemaVersion, one .bak
com.skyledger.api         HypixelHttp client, response DTOs, rate-limit/backoff handling
com.skyledger.catalog     ItemCatalog (item id -> display name); added, see note below
com.skyledger.pricing     PriceService, price sources, PriceCache, refresh gate
com.skyledger.lists       PriorityList model, ListService
com.skyledger.sidequests  Sidequest model, SidequestService
com.skyledger.recipes     Recipe model, RecipeSource, RecipeService
com.skyledger.history     GoalRecord, HistoryService
com.skyledger.ui          Theme (colours), ThemedScreen (base class for every screen: dark background, button skins), forms, dialogs
com.skyledger.ui.lists / .sidequests / .recipes / .history / .dashboard    feature screens
com.skyledger.core        mod entrypoint, SkyLedgerApp (wiring), config, keybind, command
```

Note on `catalog`: your module list had no home for item display names, and both lists and recipes need them. A tiny package is cleaner than hiding it inside `pricing`. Tell me if you prefer it merged.

Rules:
- Only `core` and `ui.*` import Minecraft classes. Every other package is plain Java and can be tested with JUnit alone.
- Allowed dependencies (arrows read "may use"):
  `storage -> common`; `api -> common`; `catalog -> api, storage, common`; `pricing -> api, storage, common`; `lists -> storage, pricing, common`; `sidequests -> storage, pricing, lists, common`; `history -> storage, common`; `recipes -> pricing, catalog, storage, api (Errors only), common`; `ui.* -> the services they display`; `core -> everything`.
- Nothing depends on `core`. No cycles. `core` contains no feature logic.

## 5. Wiring: explicit constructor injection (no global registry)

There is no `ServiceRegistry`. `core.SkyLedgerApp` is the only place that constructs services, in this order, passing each dependency into the constructor:

```
clock, executor, JsonFileStore instances
api        = new HypixelHttp(httpClient, executor)
catalog    = new HypixelItemCatalog(api, store)                      // Phase 3
prices     = new CachedPriceService(api, catalog, store, clock, executor)   // Phase 3
             (Phase 2 uses PlaceholderPriceService behind the same interface)
history    = new HistoryService(historyStore, clock)                  // implements CompletionListener
lists      = new ListService(listStore, prices, history, clock)
sidequests = new SidequestService(sideStore, prices, history, lists, clock)
recipes    = new RecipeService(recipeSource, prices, catalog)
createDashboard(parent) = new DashboardScreen(parent, dashboardService, lists, sidequests, history, catalog, recipes)
```

Interfaces exist only where there is a real boundary or a test needs a fake: `PriceService`, `ItemCatalog`, `CompletionListener`, `RecipeSource`. `ListService`, `SidequestService`, `RecipeService` and `HistoryService` are plain classes.

Navigation: there is no main menu. The K key and `/skyledger` open the dashboard (`SkyLedgerApp.createDashboard(null)`). Priority Lists, Sidequests and Goal History are opened by three buttons inside the dashboard and are reachable only from there. Every screen extends `ThemedScreen`: it draws the dark background and queued panels, and paints a themed face (normal, primary green, danger red, selected) over each vanilla `Button`, which keeps its own click, keyboard and narration behaviour. Screens inside a feature create their child screens directly and pass along the services they already hold. There is no navigation registry.

## 6. Contracts (final signatures are fixed in the phase that introduces them)

**PriceService** (never blocks, never touches the network when called):
- `PriceLookup lookup(String itemId)` returns state, method, coins, fetchedAt, and an unavailable reason.
- `RefreshResult requestRefresh(Set<String> wantedItemIds, boolean manual)` only asks; it returns at once (STARTED, BUSY, TOO_SOON or NOTHING_TO_DO) and is subject to the refresh gate (section 7).
- `PriceStatus status()` gives last success per source, whether a refresh is running with its progress, and the last error per source.
- `BazaarMode bazaarMode()` and `setBazaarMode(...)`.

**ItemCatalog** (Phase 3): `isLoaded()`, `Optional<ItemInfo> find(itemId)`, `List<ItemInfo> search(query, limit)` (every typed word must appear in the name or the id words; ranked exact, prefix, word start, contains, id-only; a typo-tolerant second pass if nothing matches), `addDiscovered(items)`, `requestLoadIfNeeded()` and `lastError()`. `CatalogService` downloads `/resources/skyblock/items` in the background when `items.json` is missing or older than 7 days, and keeps the old list if a download fails. It also stores *discovered* items (enchantment books and other Bazaar products missing from the list, and pets, runes, potions and shards seen in auctions) in the same file; discovered ids are ignored when the official list has them. `ItemInfo` (id, name, material) lives in `common`.

**CompletionListener** (lives in `common`, together with `GoalSnapshot`): `void onGoalCompleted(GoalSnapshot)`. `HistoryService` implements it. `ListService` and `SidequestService` only know the interface, so they never depend on the `history` package.

**ListService** (Phase 2, final): `createList`, `renameList`, `deleteList`, `addEntry`, `editEntry` (name and quantity), `removeEntry`, `setEntryCompleted`, `wouldCompleteByChecking` and `wouldCompleteByRemoving` (let the UI confirm first), `validateListName`, `parseQuantity`, `summarize(list)` and `summarizeAll()` returning a `CostSummary`. Mutations throw `ListException` with a message meant for the player. A list that completes is removed from the lists (it lives only in the history). Lists are read-only if `lists.json` has a newer schema version.

**Linking (Phase 3, revised 2026-12-18):** the player picks the item while typing its name in the Add/Edit form (suggestions with icons under the box; click, Up/Down, or Enter for the first match). The picked item's id is stored with the entry and the typed text is replaced by the official name. Nothing matching means a custom, unlinked entry. An entry that is not linked has no price (reason NOT_LINKED, shown as "custom item") and is counted separately, never as 0 coins. Changing only the quantity keeps the link; changing the name removes it unless another item is picked.

**Free-text entries (Phase 2 decision):** the player types any item name. An entry has a name, a quantity, a completed flag and a nullable `itemId`. Until Phase 3 adds a "link to a real item" step, `itemId` is null and the price key is the normalized name. Phase 2 used fake prices derived from the name; Phase 3 removed them. An unlinked name has no price; it is never guessed.

**Limits:** list name 40 characters, item name 60, quantity 1 to 1,000,000; list names are unique ignoring case and extra spaces.

**Completion flow:** `ListService` builds a `GoalSnapshot` (with the prices at that moment), calls `CompletionListener`, and only then removes the list (revision 1; before, it was marked completed and locked). If the listener throws, the list stays active and the change is undone. Phase 2 passed a listener that only logged; since Phase 6 `SkyLedgerApp` passes one that records into `HistoryService` first and then logs.

**SidequestService**: create, rename, delete, add/remove entries, complete, `promote(sidequestId)` (via `ListService`).

**RecipeService**: `RecipeResult breakdown(ItemId, int qty)` returns a breakdown or "recipe unavailable".

**Store**: `JsonFileStore<T>` with `load()` and `save(T)`. It writes a temp file, moves it into place atomically, and keeps one `.bak`. Every file carries `schemaVersion`. Intended rule: loaders migrate forward and never drop unknown data silently. **Phase 1 limitation:** `JsonFileStore` maps JSON onto Java classes with Gson, so unknown JSON fields are dropped on the next save, and a file with a newer schema version is only detected by `SkyLedgerApp` (it logs a warning and does not rewrite the config). Phase 2 adds `lists.json` at schema version 1; Phase 3 adds `prices.json` and `items.json` (also version 1) and a `bazaarMode` field in `config.json` (a missing field keeps the default, so the config stays at version 1), so no migration was needed yet. `ListService` treats a file with a newer schema version as read-only so that nothing is lost; real migration support is added in the first phase that changes an existing persisted format.

**AsyncSaver (Phase 2):** `AsyncSaver<T>` serializes the data to JSON on the calling thread, then writes the file on one background thread through `JsonFileStore`. It remembers the last error (`lastError()`), and `close()` waits up to 5 seconds for pending writes; `SkyLedgerApp` registers a JVM shutdown hook that calls it. The first load of each file still happens on the client thread at startup, which is acceptable for small files.

## 7. Pricing design (Feature C)

### 7.1 Price states

| State | Meaning | UI treatment |
|---|---|---|
| **FRESH** | A value exists and was retrieved within its source's fresh window | normal |
| **STALE** | A previously retrieved value exists but is older than the fresh window, or the latest refresh failed. The value is kept and still shown | shown with its age (for example "42 min old") and a marker |
| **UNAVAILABLE** | No usable value. Always has a reason: `NOT_LINKED` (the entry is not linked to a real item, Phase 3), `NOT_LOADED` (nothing fetched yet and nothing on disk), `NOT_LISTED` (a successful fetch showed the item is not sold there, or has no offers), `EXPIRED` (last value older than the retention limit) | shown as "no price", never as 0 |

Stale is "we have a number, but it is old". Unavailable is "we have no number". Totals use `CostSummary` (remaining and completed coins, counts of remaining, completed, unpriced, stale and unlinked entries). Unavailable lines are excluded from the sum and counted visibly; they are never treated as 0 silently.

### 7.2 Failure handling

- A failed request (network error, HTTP error, `success:false`, unparseable body) changes only `lastAttempt` and `lastError`. **It never modifies or empties the cache.** Old values simply age into STALE.
- Retries use exponential backoff and honour HTTP 429; there are no tight retry loops.
- A successful response is authoritative for what it contains. An item missing from a successful response is not erased; it stops being refreshed, ages into STALE, and becomes UNAVAILABLE(`EXPIRED`) only after the retention limit.
- The auction scan commits atomically: the new lowest-BIN map replaces the old one only if **every page** was fetched. A partial scan is discarded, because a missing page could silently raise lowest BIN.
- The cache is persisted to disk after each successful commit and loaded at startup, so prices show immediately after a restart.

### 7.3 Refresh policy (implemented in Phase 3; values are `CachedPriceService.Timings.defaults()`, not yet user-configurable)

- Screens never download. `lookup` reads memory only. Opening the lists screens only *asks* for a refresh through the gate.
- One **refresh gate** in `CachedPriceService`. A refresh runs only if none is already running. Automatic requests also need the data to be older than the auto-refresh age. Manual requests (the Refresh prices button) only need the minimum interval to have passed. After failures the automatic interval doubles up to 30 minutes.
- No linked item on an open list means no download at all.
- Bazaar: one request returns every product. Auto-refresh age 5 min, fresh window 10 min, minimum interval 30 s.
- Auction house: scanned only when a wanted item is **not** a Bazaar product. Auto-refresh age 15 min, fresh window 30 min, minimum interval 3 min. Pages are fetched one after another on the background thread (300 ms apart, one retry per page), Buy-It-Now listings only, price per single item (starting bid divided by stack size), lowest per SkyBlock item id. Item ids come from decoding each listing's `item_bytes` (base64, gzip, NBT) with a small built-in reader. A scan is capped at 500 pages. The result is committed only if every page was fetched.
- Listings whose id is a family of different items (PET, ENCHANTED_BOOK, RUNE, POTION, ATTRIBUTE_SHARD and a few others) are skipped, because a cheapest "PET" says nothing about a specific pet. Those items show "no price: not for sale" for now.
- Retention: a price older than 24 hours is shown as unavailable (EXPIRED) and is forgotten from the saved cache after 7 days.
- Bazaar price choice (decided 2026-12-18): the player switches between **Instant buy** and **Buy order** with a button on the lists screen; the choice is stored in `config.json` (`bazaarMode`) and switching needs no download.
  - **Instant buy** counts `quick_status.buyPrice`. **Buy order** counts the highest existing buy order plus 0.1 coin (what it takes to be first in line), falling back to `quick_status.sellPrice` if that book is empty.
  - The **Info** button of a linked item shows everything stored: instant buy price (`buyPrice`), instant sell price (`sellPrice`), the lowest sell offer and the highest buy order with their sizes, active order counts, and age.
  - What the official documentation (fetched 2026-12-17) says: `buyPrice` and `sellPrice` are "the weighted average of the top 2% of orders by volume"; `buy_summary` and `sell_summary` are "the current top 30 orders for each transaction type". It does **not** say which side is which. The reading used here (`buyPrice` = instant buy, `sellPrice` = instant sell, `buy_summary[0]` = lowest sell offer, `sell_summary[0]` = highest buy order) is the one in your task description and in most community tools, but it is not documented. The service therefore checks every Bazaar answer: if in at least 70% of at least 10 products the buy side is cheaper than the sell side, the status line shows a red warning that the values look reversed.
- Rate limits: the documentation lists neither 429 nor `Retry-After` for these two endpoints and gives no limits for them. SkyLedger still handles both: on HTTP 429 it stops all requests until the server's `Retry-After` time (at least 5 minutes) and shows that on screen. Other failures use the doubling backoff above. HTTP 503 ("data not yet populated") is an ordinary failure.
- Auction scan rules: the page count is re-read from every answer, because auctions are created and end during a scan (the count can change by one). The scan is complete only if every page from 0 up to the latest reported total was fetched exactly once and each answer carried the page number that was asked for. Anything else discards the whole scan. Listings move between pages while the scan runs (the pages are sorted by last update), so a listing can be missed; that can only make a lowest-BIN price slightly higher, never lower. Only listings with `bin: true` that are not `claimed` and whose `end` is after the answer's `lastUpdated` count.
- The documentation's sample for active auctions has **no `bin` field** (it appears only in the recently-ended sample). The real answer is expected to have it. If a scan sees auctions but none with a boolean `bin`, or finds no BIN listing at all among more than 100 auctions, the scan fails with a message instead of reporting "no BIN listings".
- Lowest BIN counts the cheapest listing of the item id whatever its reforge, stars, enchantments or skin, so it can be lower than the cost of an identical upgraded item.

### 7.4 Still unverified (listed in TESTING.md, Phase 3 section C)

My sandbox cannot reach `api.hypixel.net` (blocked by the session's network settings), so I could not inspect live responses. Response shapes, the real auction page count and Bazaar product ids are not measured yet. The first Phase 3 task is to confirm them against real responses, on your machine if necessary.

### 7.5 Pets, books, runes, potions, attribute shards (revision 2)
These ids stand for many different products, so the auction scan prices them under keys built from the item's own data (`AuctionItemKeys`): pets `PET_<TYPE>_<TIER>` (lowest BIN at **level 1 only**, without skin and without tier boost), single-enchantment books `ENCHANTMENT_<NAME>_<LEVEL>` (the id the Bazaar uses, so Bazaar and auction agree), runes `RUNE_<NAME>_<LEVEL>`, potions `POTION_<NAME>_<LEVEL>[flags]`, shards `ATTRIBUTE_SHARD_<NAME>_<LEVEL>`. Items I cannot tell apart (multi-enchantment books, skinned pets, party hats, cakes, balloons) are skipped, never mixed. The catalog learns each key and a readable name from the answers, so they appear in the search. A pet needs at least one BIN listing at scan time to be offered. While the Bazaar has never loaded, only these auction-only keys trigger a scan. **Decided 2026-12-19:** pets are priced at level 1 only. A pet counts as level 1 if its experience is below 100 (level 2 needs at least 100 xp in every rarity), so I use no experience tables; a pet with unreadable xp is skipped.

### 7.6 Item search and icons (planned design; your request of 2026-12-18)
The item search should work like the Skyblocker / SkyHanni auction and Bazaar searchers: results show the item's icon instead of repeating the name twice, so with a texture pack such as Furfsky the player sees the same item look as in the game.
- **Built now (revision 2):** search-as-you-type with icons drawn from each item's Minecraft material (vanilla look: player head for pets, enchanted book for books). `ItemIcons` is the only class that draws icons.
- **Planned, not built:** pack-aware icons. A pack such as Furfsky replaces an item's look by matching data on the item stack (its SkyBlock id and similar), so `ItemIcons` would build the stack the way the pack expects (SkyBlock id, pet type and tier, enchantment) instead of a plain material. I have not verified how the pack identifies items in 26.2, so this step starts with a small test (one item, with and without the pack) before it is promised. It also gives the Phase 7 dashboard and Phase 5 recipe screens the same icons.
- Never planned: copying a pack's textures into the mod (they belong to the pack's author).

## 8. Goals, completion and history (Features A, B, E)

### 8.1 What a goal is

- A **priority list** is a goal. A **sidequest** is a goal. `GoalType` is `PRIORITY_LIST` or `SIDEQUEST`, so history can always tell them apart.
- Every goal stores: id, name, `createdOn` (calendar date) and `createdAt` (instant, for ordering), its entries, and a status of `ACTIVE` or `COMPLETED`.

### 8.2 Completion rules

- A priority list becomes `COMPLETED` automatically when **every entry is completed and it has at least one entry**. This is checked after every change that can make that true (ticking an entry, removing an entry). A partially completed list stays `ACTIVE`.
- A sidequest is completed by an explicit user action, and requires at least one entry.
- **Promotion (decided 2026-12-19, implemented in Phase 4):** a sidequest can be promoted in two ways. *New list:* `ListService.createListFrom(name, sidequest.createdOn, entries)`, so the new list starts on the sidequest's creation date. *Merge:* `ListService.mergeEntries(listId, entries)` into an open list; an item already on the list and not yet ticked gets its quantity raised, anything else is added; the list keeps its own date; a completed list is not a target. After either, the sidequest is **removed** (changed on 2026-12-19 after your Phase 4 test; first it was kept and marked promoted): its items live on in the list. Promoting records no completed goal. Entries are checked first, so a refused promotion changes nothing.
- **Deleting a list or sidequest records nothing.** Deleting an unfinished list never creates a completed goal.
- Completed goals are preserved in history. Deleting a completed list (after confirmation) does not touch its history record.
- Proposed (needs your confirmation): a completed list is **locked** (read-only) so history cannot drift from what the user sees. The UI asks for confirmation before an action that would complete a goal, so a stray click on the last checkbox cannot complete it.

### 8.3 GoalRecord (history entry; never edited)

| Field | Notes |
|---|---|
| goalId, type | the list or sidequest id; `PRIORITY_LIST` or `SIDEQUEST` |
| name | name at completion |
| createdOn, completedOn | calendar dates (`LocalDate`) in the user's system time zone, stored as ISO dates so a later time-zone change cannot alter history |
| daysTaken | `ChronoUnit.DAYS.between(createdOn, completedOn)`, computed once from the two dates. Same-day completion is 0 |
| items | per line: itemId, display name, quantity, unit price (nullable), price method, price fetchedAt, price state at that moment |
| totalCost | sum of priced lines at completion, plus `unpricedLines` count, so an incomplete snapshot is visible |
| status | `COMPLETED` |

Prices are snapshots taken when the goal completes. They are never recomputed from current market prices.

### 8.3.1 As built in Phase 6
`HistoryService` implements `CompletionListener`. Records are stored in `history.json` (schema 1) with ISO dates. Recording is idempotent per goal id; a history file from a newer schema is read-only and recording throws, which keeps the goal active. `SkyLedgerApp` calls the history first and logs afterwards. Startup reconciliation (below) was not needed: idempotence per goal id covers a crash between the two writes. Goals completed before Phase 6 are not backfilled, because their prices were never stored. Records are not editable. Revision 1 added `HistoryService.clear()`, called only by the Clear history button after confirmation (an explicit exception to the append-only idea, requested by the user), refused when read-only. Completed goals are removed from `ListService` / `SidequestService` after the listener succeeds; legacy completed entries are removed on load and not added to history.

### 8.4 Safe completion

`record()` is idempotent per `goalId`. The history record is written first, then the list is marked completed. If the app stops between the two, startup reconciliation finds a history record for a list still marked active and marks it completed. If the history write fails, the list stays active and the user is told.

## 9. Recipes (Feature D): findings on NotEnoughUpdates-REPO

Measured on 2026-12-15 from commit `aa44505` (committed 2026-12-14) of `NotEnoughUpdates/NotEnoughUpdates-REPO`.

**License.** MIT, "Copyright (c) 2020 Moulberry" (the LICENSE file is the standard 21-line MIT text). MIT allows using, copying and caching the data, provided the copyright and license notice are kept with copies or substantial portions. Plan: do not bundle the data in the jar; download at runtime, cache locally, and credit NEU-REPO in the README and an About screen. If a snapshot is ever bundled, `THIRD_PARTY_NOTICES` must carry the license text. This is not legal advice, and the underlying game content belongs to Hypixel; I did not assess that further.

**Structure.** `items/<INTERNAL_NAME>.json`, 9,359 files, all valid JSON. Each file has `internalname` and display fields. Recipes appear in two forms:

| Form | Count | Shape |
|---|---|---|
| Legacy `recipe` object | 1,874 items | 3x3 grid keys `A1`..`C3`, values `"ITEM_ID:count"` or empty; 156 have an extra `count` (output quantity) |
| `recipes` array, `type: crafting` | 887 entries | same grid plus `type`; many declare an output `count` (1,038 crafting recipes in total declare one) |
| `recipes` array, `type: forge` | 124 | `inputs`, `count`, `duration` |
| `npc_shop` / `trade` / `katgrade` / `drops` | 1,111 / 77 / 233 / 517 | not crafting; ignored for breakdowns |

**Coverage.** 2,715 items have at least one crafting-table recipe (29.0% of all files). That percentage is **not** a "coverage of craftable items": the files include mobs, NPCs and other entries, and no authoritative list of craftable items exists to measure against. 39 items have more than one crafting recipe. Items without a recipe will show "recipe unavailable"; recipes are never invented.

**Integrity and pricing.** All 1,501 distinct ingredient ids in the legacy grids exist as item files. 80 ingredient ids use a vanilla-variant form such as `COAL-1` or `INK_SACK-1`. A third-party SDK test uses `INK_SACK:3` for Bazaar, so these likely need an explicit id mapping to market ids. **Unverified** until Phase 5. Output `count` must be honoured: cost per unit is total ingredient cost divided by the output count.

**Size.** The `items` folder is 38 MB on disk, but a compact index of only crafting and forge recipes (2,839 items) is 683 KB raw and 104 KB gzipped. The archive's download size was not measured.

**Official Hypixel items resource.** I could not fetch it. The documentation excerpt I saw lists fields such as material, color, name and category and shows no recipe fields, but this is **unverified**, and NEU-REPO remains the recipe source.

Design rules for Phase 5:
- The recipe data sits behind the `RecipeSource` interface, so the source can change without touching `RecipeService`.
- Crafting cost and direct purchase cost are separate fields. Totals aggregate leaf ingredients by id across the whole tree; an intermediate item is never counted together with its own ingredients (no double counting). Recursion has a cycle guard.
- Prices come only through `PriceService`, so FRESH, STALE and UNAVAILABLE carry through into breakdowns.

### 9.1 Phase 5 as built (your decisions of 2026-12-19)
- **Data is downloaded at runtime**, not bundled: `NeuRecipeSource` fetches the repository archive (`https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/archive/refs/heads/master.zip`) on a background thread, keeps only `items/*.json` files that have a crafting or forge recipe, and stores the compact result in `recipes.json`. It is refreshed when older than 7 days; after a failed download the old data stays and the next try is 15 minutes later. The archive URL itself is **unverified from the game**: my sandbox cannot reach the archive hosts.
- **Forge recipes are included and labelled** (`Forge, takes 8h`). **Several recipes: the cheapest by current prices is used**; a recipe with all prices known beats a cheaper-looking one with missing prices; with no prices at all the first recipe is used.
- Ingredients `ID:count` are split at the last colon. Vanilla-variant ids (`COAL-1`, `INK_SACK-4`, `RAW_FISH-1`) are looked up as `COAL:1`, `INK_SACK:4`, `RAW_FISH:1` (**unverified** against the live Bazaar). Output count is honoured. Raw materials are aggregated by id over the whole tree; intermediates are never counted with their own ingredients. Limits: depth 12, 1500 nodes (the screen says when a tree was cut). An unpriced raw material is counted and shown as "no price", never as 0.
- `RecipeService` depends on `RecipeSource` (interface), `PriceService` and `ItemCatalog`; only `ui.recipes` imports Minecraft classes.

## 10. Threading

All HTTP runs on two daemon threads (prices, item list) created in `SkyLedgerApp`; file writes run on `AsyncSaver` threads. Prices are read from memory snapshots, so the screens never wait. Results reach the client thread through Minecraft's main-thread executor (the exact call is confirmed in Phase 1). Screens read cached state only and never block.

## 11. Agent ownership

Roles are simulated one after another by me. No independent subagents have run so far. From Phase 1 the QA review can be run as a separate subagent if you want that.

| Agent | Owns |
|---|---|
| 1 Lead Architect | the five project documents, `common`, all interfaces, integration |
| 2 Minecraft Integration | `core`, build files, `fabric.mod.json`, keybind, command |
| 3 UI/UX | `ui` and `ui.*` |
| 4 Hypixel API | `api`, `catalog`, `pricing` |
| 5 Data & Storage | `storage`, persisted models, migrations |
| 6 Feature | `lists`, `sidequests`, `recipes`, `history` (one feature per phase) |
| 7 QA | `src/test`, TESTING.md, review before every delivery |

No two agents edit the same file. Interfaces are written by Agent 1 first.

## 12. Roadmap

| Phase | Scope |
|---|---|
| 1 | Gradle project, `fabric.mod.json`, client entrypoint, `SkyLedgerApp` wiring, keybind and command, empty main menu, config, `JsonFileStore` |
| 2 | Priority lists with placeholder prices, auto-completion rule, persistence. Items typed as free text (confirmed 2026-12-17); real item linking in Phase 3 |
| 3 | Item catalog and picker, Bazaar and lowest BIN (own auction scan), cache, refresh gate, real cost totals, switchable Bazaar price. **Approved 2026-12-19** |
| 4 | Sidequests and promotion (new list or merge; keeps original date; promoted sidequest disappears). **Approved 2026-12-19** |
| 5 | Recipe breakdown (crafting and forge, NPC offers, cheapest recipe by price). **Approved 2026-12-20** |
| 6 | Goal history (append-only record of completed goals with price snapshots). **Delivered, awaiting your test** |
| 7 | Dashboard (`dashboard` package: `DashboardService` builds a read-only `Dashboard` from lists, sidequests, history and the price service; `ui.dashboard.DashboardScreen` with five tabs and a fixed dark theme in `Theme`; `ui.CongratsScreen` after a completion). The only action the service offers is a price refresh. **Approved 2026-12-21** |
| 8 | Final QA, the drop-in jar, and the test of the FurfSky Reborn support (code delivered ahead of the phase, see CHANGELOG) |

Goal completion logic arrives in Phase 2 (list auto-completion) with the `CompletionListener` interface and a no-op listener; Phase 6 supplies the real `HistoryService`. This keeps phases independent.

## 13. Decisions

**Confirmed by you on 2026-12-15:**
1. Days taken is the difference between calendar dates; same-day completion is 0 days.
2. Completed lists are locked, and the UI asks for confirmation before an action that completes a list.
3. Removing the last unchecked entry completes the list, provided at least one entry remains.
4. A sidequest needs at least one entry; an empty sidequest cannot be completed.
5. The `catalog` package stays as its own module.
6. The toolchain pins in section 2 are accepted **provisionally**. At the start of Phase 1, before any build file is generated, I recheck compatibility and the available stable versions of Loader, Loom, Gradle and Fabric API, and report any change to you.

**Feedback from you on 2026-12-18 (Phase 3 test, revision 2):** items must be suggested while typing, with icons (Skyblocker/SkyHanni-style search, Furfsky look planned: 7.6); no separate Link step and no "linked" text; the user can choose among several matches, Enter takes the first; pets, books, runes, potions, shards and cosmetics must be priceable and linkable (7.5); price update status belongs on the lists overview only.

**Task from you on 2026-12-18 (Phase 3 revision 1, before testing):** use the official public endpoints without an API key; show instant buy, instant sell and order information; use `buyPrice` as instant buy and `sellPrice` as instant sell; make the auction scan all-or-nothing; handle rate limits; keep everything informational (no purchases, bids, packets or automated actions: SkyLedger only reads two public endpoints and shows numbers).

**Confirmed by you on 2026-12-18 (Phase 3):** the Bazaar price is switchable between instant buy and buy order (your choice, instead of my single default); lowest-BIN prices come from our own scan of Hypixel's auction API, not a community feed; typed names are linked by suggesting matches that you confirm.

**Confirmed by you on 2026-12-17 (Phase 2):** items are added by typing any free-text name; placeholder prices are derived from the item name.

**Deferred, asked in the phase that needs them:** promotion semantics, including whether the original creation date is kept and whether it creates a new list (Phase 4); recipe delivery (runtime download vs bundled snapshot), forge recipes, and multiple recipes per item (Phase 5); the mod's own license (before any public release).

**Prerequisites for Phase 1 (not blocking Phase 0 approval):** JDK 25 installed and which IDE you use.
