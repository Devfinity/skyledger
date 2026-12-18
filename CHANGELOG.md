# CHANGELOG.md — SkyLedger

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
