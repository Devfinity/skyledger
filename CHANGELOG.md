# CHANGELOG.md — SkyLedger

## Phase 6 revision 1 (your Phase 6 feedback)
- **A completed priority list now disappears from Lists** and exists only in Goal History, like a promoted sidequest. You said "same as the sidequest", so a completed **sidequest** also disappears (before, it stayed with `[done]`). The history record is saved first; if recording fails, the goal stays active and nothing is lost. After completing, the screen returns to the lists/sidequests screen.
- Completed lists/sidequests that older versions left in `lists.json` / `sidequests.json` are removed when loaded. They are **not** added to history (as you said, no backfill).
- **Clear history** button on the Goal History screen, with a confirmation ("cannot be undone"). It is the only way a record is removed. Disabled when the history is empty or read-only.
- Not done on purpose: icons (waiting for your UI/UX overhaul with textures).
- Tests: 168 in my sandbox (was 164): completion now removes the goal, legacy completed entries removed on load, clear, clear then re-record, clear refused when read-only.

## Phase 6 — Goal history (approved 2026-12-20 after revision 1)
- **Goal History** (main menu) is now a real screen: completed lists and sidequests, newest first, one button each (`name | list/sidequest | days | coins`, a `+` after the coins means some items had no price). Above: number of goals, total coins, average, fastest and slowest days. Click a goal for its detail screen: created and completed date, days taken, cost at completion, and every line with quantity, unit price, line total, price method, and an "old price" or "no price" mark.
- Completion now writes to the history first (`HistoryService` is the `CompletionListener`). If the history cannot be written (a file from a newer version), the goal stays active and the error shows. Recording the same goal twice keeps the first record. Prices are the snapshot from the moment of completion, never recalculated.
- Deleting a list or sidequest, or promoting a sidequest, records nothing and does not touch history.
- New data file `history.json` (schema 1, ISO dates, damaged records skipped on load).
- 164 tests (156 + 8 new for the history).
- Not done: icons in the history screens; goals completed before this phase are not in the history.

## Phase 5, revision 1 — your first look at the recipe screen (delivered, awaiting your test)
- **No standalone Recipes menu entry any more.** Recipes live inside lists and sidequests.
- **The Info button is replaced by a crafting table button** on every linked item (lists and sidequests). It opens the recipe screen for that item and quantity. The old Info screen (price details) is no longer reachable; the code stays in the project.
- **Craft or buy:** a new line says "Cheaper to CRAFT: saves N coins" or "Cheaper to BUY: saves N coins", or that it cannot tell when a material has no price.
- **Material rows show the unit price** (`160x Coal-1 @ 937,500 = 150,000,000`) so a wrong price is visible, and a red-ish note appears when crafting costs over 20 times the buy price.
- **Fix for the 937,500 charcoal price:** it was the lowest Buy-It-Now of an odd auction whose id is `COAL:1` (your prices.json showed it with only `coins` and `at`). Vanilla-variant materials (`COAL-1`, `INK_SACK-4`, `RAW_FISH-1`) now accept **Bazaar prices only**; otherwise they show "no price". Your Bazaar list has `INK_SACK:4` and `RAW_FISH:1`, but nothing for charcoal, so Enchanted Charcoal will show a material without a price. (151 tests at that point; 155 now.)
- **The crafting table only shows for items that have a crafting or forge recipe** (and only once the recipe data is loaded; on the very first start it appears a few seconds after the download finishes). Items without a recipe get no button.
- **NPC offers:** the recipe data has NPC shop lines on the NPC's own item file (e.g. `AN_NPC`: cost `SKYBLOCK_COIN:20`, result `SAND-1`). We keep the lines whose cost is coins only, and show "Sold by NPC <name>: X coins each (Nx = total)" with "- cheapest" when it beats crafting and market buying. An item with an NPC offer but no recipe also gets the crafting table button (it opens a screen with the NPC price). NPC prices are for the item you open, not yet for its materials. `recipes.json` is now schema 2 (an older cache is used but re-downloaded at the next opening).
- **Fake-looking suggestions (Enchanted Griffin Feather):** your `items.json` shows it comes from Hypixel's own item list, and it has no price on the Bazaar or auctions. Items with no price now rank **below** priced items with the same match, and the suggestion shows a grey **(no price)**. They are not hidden (an NPC-only or soulbound item may be real). Pets still come first. 156 tests.
- **NEU credit and licence:** new `THIRD_PARTY_NOTICES.md` at the repository root says exactly what is taken from NotEnoughUpdates-REPO (crafting, forge and coin NPC shop lines, display names), that nothing is bundled, and carries the MIT text (Copyright (c) 2020 Moulberry). `recipes.json` has a `source` note. The recipe screen shows a credit line at the top.
- Why: your screenshot showed Enchanted Charcoal at 150,000,000 coins to craft against 5,000 to buy. The price used for the material `COAL-1` looks wrong; see PROJECT_STATE.md known limitations.

## Phase 5 — Recipes (delivered, awaiting your build and test)
Your decisions of 2026-12-19: recipe data downloaded at runtime, forge recipes included and labelled, cheapest recipe by current prices. This zip also contains Phase 4 revision 2 (promoted sidequests disappear), which you asked to have folded in.
- **Recipes screen** (main menu): shows whether recipes are loaded (and how many items have one), any download error, **Look up an item** (same search box as lists, plus a quantity), **Reload recipes**, and the NEU-REPO credit.
- **Recipe screen:** header with the recipe kind (`Crafting (makes N per craft)` or `Forge (takes 8h)`), **Craft yourself** cost against **Buy it directly** cost, notes for materials without a price, old prices, or a cut-short tree; paged rows with icons. Button toggles **raw materials** (everything totalled by item) and **crafting steps** (the tree, with each step's craft count and cost). Refresh asks for fresh prices of every material.
- Behaviour: output count honoured; intermediates never double counted; loops and very deep recipes stop safely; a missing price is shown as "no price" and never as 0.
- Code: new package `com.skyledger.recipes` (`NeuRecipeSource`, `NeuRecipeParser`, `RecipeService`, `RecipeData`, `RecipeIds`, `JavaArchiveFetcher` and small records), new screens in `ui.recipes`, `SkyLedgerApp` wires them. New data file `recipes.json`.
- 155 tests, including real NEU item files as fixtures.
- Not done: Recipe button in the Info screen (you postponed it).

## Phase 4 — Sidequests and promotion (approved 2026-12-19)
Your decisions of 2026-12-19: a promoted sidequest keeps its original creation date, and you can choose between merging into an existing list and making a new list.
- **Sidequests screen** (main menu, "Sidequests"): list of sidequests with state ([done]), open count and cost, Refresh prices, New sidequest. New sidequests open straight away.
- **Sidequest screen:** items with icon, quantity, price line, Info, Edit, X (same item box with suggestions as lists). Buttons: Add item, Rename, **Complete**, **Promote**, Delete, Back. No check boxes: a sidequest is one small goal.
- **Complete** (asks first): needs at least one item; records the goal with a price snapshot through `CompletionListener` (type `SIDEQUEST`; for now only written to the game log, history comes in Phase 6); the sidequest is then locked.
- **Promote:** opens a screen with **Promote to a new priority list** (you type its name, the sidequest's name is filled in; the new list starts on the sidequest's creation date, so days taken counts from then) and a list of your **open lists to merge into** (asks first). Merging raises the quantity of an item that is already on the list and not yet ticked, and adds the rest; the list keeps its own creation date. Either way the sidequest is removed and its items live on in the list (see revision 2 below).
- Deleting a sidequest records nothing. Empty sidequests cannot be completed or promoted. A newer-version `sidequests.json` is read-only.
- Code: new package `com.skyledger.sidequests` (`Sidequest`, `SidequestEntry`, `SidequestStatus`, `SidequestsData`, `SidequestService`, `SidequestException`), new `ListService.createListFrom` and `mergeEntries` (with `NewEntry`), new screens in `ui.sidequests`, `PriceText` made public, `SkyLedgerApp` wires the service and menu entry. New data file `sidequests.json`.
- 121 tests (101 + 6 for the list additions + 14 for sidequests), sandbox method as before.

### Phase 4, revision 2 (your test feedback)
- **A promoted sidequest now disappears** instead of staying with [promoted]. Its items stay in the priority list (new or merged), the list keeps the dates described above, and after promoting you land back on the Sidequests screen. The name of the removed sidequest can be used again.
- Promoted sidequests that your first test left in `sidequests.json` are removed the next time the game starts (nothing else in the file changes).
- Removed the "promoted" fields and texts. 122 tests expected (121 plus one for the clean-up on load).

## Phase 3, revision 4 — typo search fix (delivered, awaiting your test)
- **Bug (your test 7):** typing "pungein" showed Key, Trap, Decoy, Hammer... instead of Penguin. Cause: the typo search also compared your word with words inside item ids, and ids like DUNGEON_KEY are as close to "pungein" as "penguin" is. Ties were sorted by shorter name first, so short-named items filled all 7 rows and pushed Penguin out.
- **Fix:** a typo match on a word of the item's *name* now ranks better than one that only matches an id word (`CatalogService.fuzzyScore`, 3 steps penalty). Exact search is unchanged.
- Reproduced before the fix and verified after, in my sandbox with a small program (Key/Trap/... plus Penguin Bed). New test `aTypoPrefersNameWordsOverIdWords` (100 tests expected). The full suite was not re-run by me; run `./gradlew test`.
- **Pets first (your test feedback):** when several items match equally well, real pets (`PET_...` ids, not pet skins or pet items) are listed before cosmetics such as Penguin Bed. New test `aPetIsListedBeforeEquallyGoodCosmetics` (101 tests expected). Same sandbox method as above.
- Known leftover: id-only typo matches (like Key) can still appear *below* the real matches.

## Phase 3, revision 2 — your test feedback (delivered, awaiting your test)
From your first test of Phase 3:
- **Search while typing.** The Add and Edit item form now shows matching items under the name box as you type, each with an icon. Click, Up/Down, or Enter (takes the highlighted or else the first match). The picked item is linked at once; the separate Link button, picker screen and "Linked to ..." text are gone. If nothing matches, the entry is a custom item without a price. Typos are tolerated ("pungein" finds Penguin).
- **Pets, enchanted books, runes, potions, attribute shards are no longer skipped.** They are priced under keys built from their own data (pets: type and rarity, level 1 only; books: the Bazaar's `ENCHANTMENT_<NAME>_<LEVEL>` id) and the catalog learns them from Bazaar and auction answers, so they can be picked. Enchantments missing from Hypixel's item list now come from the Bazaar product list.
- **Update status only on the lists overview**, not inside a list.
- **"Update failed: null".** The message now always names the exception, errors are logged with their full stack trace, the HTTP client uses HTTP/1.1 with one retry after a connection error, and saving prices cannot fail a download. I could not reproduce the failure, so the cause is not confirmed (TESTING.md C).
- **Auction scan no longer waits for the Bazaar.** Pets, runes, potions and shards are scanned even while the Bazaar is down. The status line shows scan progress.
- Item icons beside names (plain Minecraft icons; texture-pack looks are planned, ARCHITECTURE.md 7.6).
- 99 tests (19 new), mocked data only.

## Phase 3, revision 1 — API corrections before testing (delivered, awaiting your test)
Your task asked me to check the official documentation first. I fetched it (api.hypixel.net, stored copy of 2026-12-17) and compared it with the first Phase 3.
- **Already correct:** public endpoints without a key; asynchronous refresh on background threads; one refresh at a time; cache with a time per item; a failed refresh keeps old prices; fresh, stale and unavailable states; last refresh time shown; the auction scan commits only if every page was fetched; no automated actions of any kind.
- **Corrected:** the Buy order mode is now the highest existing buy order plus 0.1 (before: `sellPrice`, which is the instant-sell price, so the two meanings were mixed up).
- **Added:** instant buy price, instant sell price, lowest sell offer, highest buy order (with sizes) and order counts are stored and shown on a new **Info** button per linked item (`InfoScreen`).
- **Added:** a data check that warns on screen if buy and sell values look reversed, because the documentation does not say which side is which.
- **Added:** HTTP 429 handling with `Retry-After` (all refreshes pause, at least 5 minutes, shown on screen). The documentation does not list 429 for these endpoints.
- **Added:** auction scan hardening: page number must match, the page count may change during a scan and is followed, claimed and already ended listings are ignored, and a scan with no `bin` field or no BIN listings fails instead of reporting an empty result. The documentation's sample for active auctions has no `bin` field.
- **Tests:** 12 new (79 in total): Bazaar order books, claimed/ended listings, `bin` accounting, buy order price, details, reversed-field warning (both ways), rate limit, growing page count, wrong page number, missing `bin`, incomplete scan keeping old values.
- **Gradle:** I tried a real Gradle run in my sandbox, but it cannot download JUnit and Gson (Maven Central is blocked), so no Gradle test run happened. The tests ran with `javac` and a stand-in runner. Everything about the real API is still unverified.

## Phase 3 — Pricing Integration (delivered, awaiting your test)
- Decisions from you (2026-12-18): switchable Bazaar price, own auction scan, picker with suggestions.
- Real prices replace the placeholders: Bazaar (instant buy or buy order, switchable with a button, saved in `config.json`) and lowest Buy-It-Now from a background scan of Hypixel's auction pages.
- Cache in `prices.json` with a timestamp per item. FRESH after a refresh, STALE when old (still shown, with its age), UNAVAILABLE with a reason (not linked, loading, not for sale, too old). A failed refresh never removes prices; the auction scan is all-or-nothing.
- Refresh gate: one refresh at a time, minimum intervals, backoff after failures, no download when no linked item is on an open list, auction scan only when an item is not on the Bazaar. Lists screens ask when they open; Refresh prices button for manual refreshes.
- Item list (`items.json`, downloaded at most weekly) and `ItemPickerScreen`: after adding an item, or renaming it, you pick the matching SkyBlock item; a Link button handles the rest. Unlinked items have no price and are counted separately.
- Lists screens show a price status line, per-item price lines with source and age, and combined totals that say how many items are unlinked, old or unpriced.
- `PlaceholderPriceService` deleted. `ItemInfo` placed in `common` to avoid a package cycle.
- Tests: 67 in total (27 list, 12 price service, 8 parser, 3 catalog, plus the earlier 17), all passing in my sandbox against canned JSON written from the API documentation.
- Not verified: real Hypixel answers (my sandbox cannot reach the API), the Gradle build, the Minecraft launch, `keyPressed(KeyEvent)` and other Minecraft names.

## Phase 2 — Priority Lists Foundation (delivered, awaiting your test)
- Priority lists: create, rename, delete; add, edit and remove items (free-text names, quantity 1 to 1,000,000); check boxes; per-list and combined remaining cost; paging instead of scrolling.
- Placeholder prices derived from the item name through the new `PriceService` interface; labelled "(placeholder)". Items without a price are counted separately, never as 0.
- Completion rules from the approved architecture: a list completes when all items are done and at least one exists, also when removing the last unchecked item; a confirmation dialog appears first; completed lists are locked; deleting records nothing; calendar-date day counting. A listener failure leaves the list active.
- Persistence: `lists.json` (schema version 1) written on a background thread (`AsyncSaver`), flushed on exit; read-only mode for files from a newer version; damaged entries repaired on load.
- Completed goals are only logged for now (`CompletionListener`); Phase 6 adds the history.
- Phase 2 revision 1 (after your test): a newly created list now opens straight away; Enter moves from the name field to the quantity field and saves from the last field; the "Goal completed" log line prints coins as `62,981,461` instead of `6.2981461E7`; `ListServiceTest` now closes its background writers after each test (my guess for the 4 failing tests, unconfirmed until you rebuild).
- Fixed the Phase 1 gap: a corrupt `config.json` that was moved aside is now rewritten with defaults.
- `JsonFileStore` gained `toJson` and `saveJson`.
- Tests: 30 new (40 in total), all passing in my sandbox only. Documents updated: all five.
- Not verified: Gradle build, Minecraft launch, and the real Minecraft names used by the new screens.

## Phase 1 — Mod Foundation (delivered, awaiting your test)
- **Second build result:** `processResources` failed because `inputs.properties` could not be resolved inside the `filesMatching` closure. `build.gradle` now uses a plain `modVersion` variable. After this fix `./gradlew build` succeeded (reported by you, 2026-12-17).
- **First build result:** Loom 1.18.4 resolved but requires Gradle 9.7.0 or newer; the wrapper (9.5.1) was too old. Gradle pin raised to 9.7.0; no code changed.
- Rechecked the toolchain before creating build files. Loom pin changed from 1.17.20 to 1.18.4 (the line used by the official 26.2 template). Loader 0.19.5 confirmed from the official template. Fabric API 0.161.2+26.2 kept, with 0.161.0+26.2 as the documented fallback. Details in ARCHITECTURE.md section 2.
- Source sets: single `main` source set kept (ARCHITECTURE.md section 3).
- Added the Gradle project, `fabric.mod.json`, English language file and `.gitignore`.
- Added `SkyLedgerClient` (keybind K, `/skyledger` command, opens the menu on the next tick), `SkyLedgerApp` (wiring) and `SkyLedgerConfig`.
- Added `MainMenuScreen` and `MenuEntry`: five disabled "coming soon" entries and a Done button; screens return to their parent on close.
- Added `JsonFileStore` (temp file then atomic move, `.bak` backup only from a valid file, corrupt file renamed not deleted) and 10 unit tests.
- Documented a Phase 1 limitation: unknown JSON fields are dropped when a file is re-saved.
- Documents updated: ARCHITECTURE.md, PROJECT_STATE.md, FILE_MANIFEST.md, CHANGELOG.md, TESTING.md.
- Not verified: Gradle build, Minecraft launch, and compilation of the classes that use Minecraft or Fabric (see PROJECT_STATE.md).

## Phase 0, revision 3 — Architecture and Planning (decisions recorded)
- Recorded your confirmations: calendar-date day counting (same day = 0); completed lists locked with a confirmation before completing; removing the last unchecked entry completes a list if at least one entry remains; empty sidequests cannot be completed; `catalog` package kept.
- Toolchain pins accepted provisionally; Phase 1 begins by rechecking compatibility and stable versions before build files are generated.
- ARCHITECTURE.md section 13, PROJECT_STATE.md and this file updated. FILE_MANIFEST.md and TESTING.md are unchanged from revision 2.
- No code created.

## Phase 0, revision 2 — Architecture and Planning (review changes)
- **Identity:** renamed to SkyLedger; mod id `skyledger`; root package `com.skyledger`. All five documents now use these names.
- **Toolchain:** re-checked against Minecraft 26.2. Fabric API changed from 0.161.1 to **0.161.2+26.2**. Loader pinned to 0.19.5 with a `>=0.19.3` requirement, Loom to 1.17.20, Gradle to 9.5.1. The Loader and Loom pins are third-party sourced and flagged for re-checking in Phase 1.
- **Wiring:** removed the global `ServiceRegistry` and `NavigationRegistry`. Services are built by `core.SkyLedgerApp` through constructors. Menu navigation is a list of `MenuEntry` objects passed to `MainMenuScreen`. Interfaces are kept only for `PriceService`, `ItemCatalog`, `CompletionListener` and `RecipeSource`.
- **Packages:** feature screens moved to `ui.*` so non-UI packages stay free of Minecraft imports. Added a small `catalog` package for item names (flagged for your confirmation).
- **Goals:** a priority list is a goal and a sidequest is a goal. Added the auto-completion rule (all entries completed, at least one entry), no history for deleted lists, calendar-date day counting, immutable history snapshots, and idempotent recording with startup reconciliation.
- **Pricing:** defined FRESH, STALE and UNAVAILABLE (with reasons). Failed refreshes never erase cached prices. Auction scans commit only when every page succeeded. Added a refresh gate and proposed intervals; screens never trigger downloads. Totals now report unpriced lines instead of counting them as zero.
- **Recipes:** investigated NotEnoughUpdates-REPO. It is MIT licensed; 9,359 item files, 2,715 items with a crafting-table recipe, two recipe formats, 80 vanilla-variant ingredient ids needing mapping, and a 104 KB gzipped compact index. Recipes are never invented.
- **Unverified items recorded:** Hypixel API response shapes (host not reachable from my sandbox), the official items resource's lack of recipes, and whether Hypixel accepts a 26.2 client.
- No code created.

## Phase 0, revision 1 — Architecture and Planning
- First proposal: toolchain, package layout, interfaces, models, agent ownership, roadmap (Phases 1 to 8).
- No code created.
