# CHANGELOG.md — SkyLedger

## Cleanup (2026-12-23, after Phase 8 approval)
- **Deleted:** `ui/InfoScreen.java` (unreachable since Phase 5).
- **Removed from `ui/lists/PriceText.java`:** `details(...)`, `grey(...)`, `book(...)` and five imports that only they used.
- **Removed from `en_us.json`:** the 11 `skyledger.info.*` keys that only the details screen used (now 198 keys; the only key not found by name in code is `key.category.skyledger.main`, which the game looks up for the key-binding category).
- Nothing else changed. Checks in my sandbox: `-Xlint:all` clean, 198 of 198 tests, layout checker 0 issues. `BazaarDetails` is still stored and used by the pricing code.

## Licence (2026-12-23, after Phase 8 approval)
- SkyLedger is under the MIT licence: new `LICENSE` file (copyright (c) 2026 Anantshree Yadav), `fabric.mod.json` `license` changed from All-Rights-Reserved to MIT, notes updated in `THIRD_PARTY_NOTICES.md` and `PROJECT_STATE.md`. No code changed.

## Phase 8 rev2: congratulations lands on the dashboard; no narrow band behind forms (your 2026-12-22 feedback)
- **Congratulations:** the dashboard is now drawn behind the congratulations card (on a solid card so the text stays readable). Continue, or Esc, opens a fresh dashboard with updated numbers, so you no longer have to press Esc to get there.
- How: the dashboard passes itself (`DashboardScreen.fresh()`) as a `Supplier<Screen> home` through `ListsScreen`/`SidequestsScreen` to `ListDetailScreen`/`SidequestDetailScreen`, which give it to `CongratsScreen` (constructor injection, no global state). The dashboard's own parent (none for K and /skyledger) is kept.
- **Narrow dark band:** `ThemedScreen` has a new `showColumn()` (default true). The small forms (`FormScreen`, `ItemFormScreen`), the confirm dialogs and the congratulations screen turn it off, so only the soft background shows with the card on top. The wide list/dashboard screens are unchanged. I assumed this is what "they are still here" meant.
- Build fixes (your two compile errors): the real `Screen` only has `init(int,int)`, and its `minecraft` and `font` fields are final and already set on every screen. `ThemedScreen.prepareAsBackdrop(w, h)` therefore just calls `init(w, h)`. My stand-in `Screen` had the wrong shape, which is why my check missed both.
- Files changed: `ThemedScreen`, `CongratsScreen`, `FormScreen`, `ItemFormScreen`, `ConfirmDialogScreen`, `DashboardScreen`, `ListsScreen`, `SidequestsScreen`, `ListDetailScreen`, `SidequestDetailScreen`.
- Checks: `-Xlint:all` clean against my stubs; 198 of 198 tests in my sandbox; layout checker 0 issues on every screen (the Congratulations entries only list the background dashboard's own text sitting behind the solid card, which is intended). Not seen in the game.

## Phase 8 follow-up: wider dialogs and merge screen (your 2026-12-22 feedback)
- The confirmation dialogs (including the "complete list" confirmation) and the congratulations message were a fixed 300 wide. They now use about 60% of the window (`LayoutMath.dialogWidth`: 300 to 560, always inside the window), still centred.
- The merge screen (Promote a sidequest: new list or merge into an existing one) now uses the same wide layout as the lists (about 86% of the window).
- You confirmed the NEU-REPO credit shows at the bottom of the recipe screen and recipes work as before.
- Tests: 198 of 198 in my sandbox (one new for the dialog width); layout checker 0 issues. Not seen in the game.

## Phase 8 — final QA (delivered; includes the crash fix below; awaiting your build and test)
Done in my sandbox (no Gradle, real JUnit, Java 25 or Minecraft available):
- **Compile check with every warning on** (`javac -Xlint:all`) against my Minecraft stubs: 0 warnings after cleanup.
- **Unused code removed:** five unused imports (`ListService`, `FormScreen`, `SkyLedgerApp`, `SidequestsScreen`, `DashboardScreen`) and nine unused translation keys (old summary/info/history texts). All other keys used in code exist in `en_us.json`, including the computed ones (refresh results, price methods: every enum value has a key).
- **Layout checker** against my stubs, 17 screens at 5 window sizes (960x540 to 427x240), with 0, 1, 9 and 30 lists: 0 overlapping or off-screen buttons or text. Text boxes are not covered by the checker.
- **Tests:** 197 of 197 (JDK 21, stand-in runner).
- **Left in on purpose:** `ui/InfoScreen.java` and `PriceText.details(...)` are no longer reachable from any button (the Info button became the crafting table in Phase 5). They are harmless dead code; say if you want them deleted.
Not done / cannot be done by me: the Gradle build, the real JUnit run, any in-game check, the jar, the FurfSky test. Those are in TESTING.md, "Phase 8 checklist".

## Fix: startup crash "Components not bound yet" (your 2026-12-21 crash report)
- **Root cause (my mistake):** `ItemIcons` had a static field `CRAFTING_TABLE = new ItemStack(Items.CRAFTING_TABLE)`. Creating an ItemStack needs Minecraft's item components, which are only bound after the game has loaded its registries. It had been harmless while `ItemIcons` was first loaded by a screen being drawn. In the FurfSky delivery I added a call `ItemIcons.setSkyblockData(...)` to `SkyLedgerApp.create()`, which runs during client start-up, so the class was loaded then, its static initializer ran, and the ItemStack constructor failed (`ExceptionInInitializerError` at `SkyLedgerApp.create`).
- **Fix:** no ItemStack is created when the class loads any more. The crafting table stack is created on first draw (a screen being drawn is long after registries are bound). The icon cache already created stacks only while drawing. No exception handling or null checks were added around the crash; the early creation is simply gone. The `create()` call stays: it now only sets a flag.
- **Other classes checked:** the only place in the mod that creates stacks or reads item registries is `ItemIcons`; no other class touches `Items`, `BuiltInRegistries`, `new ItemStack` or `Minecraft.getInstance()` outside methods run while a screen is open. `LegacyMaterials` has a static block, but only of strings.
- **Test:** `ItemIconsInitTest` initialises `ItemIcons` with no Minecraft bootstrap. It is a real regression test only when Minecraft classes are on the test classpath (it quietly passes if they are not). In my sandbox, with a stand-in `ItemStack` that throws "Components not bound yet": it fails on the old code (error at `ItemIcons.<clinit>`) and passes on the fix.
- Not run: Gradle build and tests (not possible in my sandbox); 197 logic tests pass with my stand-in runner on JDK 21.

## FurfSky Reborn support, delivered ahead of Phase 8 (your 2026-12-21 request; Phase 7 approved the same day)
- **What it does:** icons SkyLedger draws for linked items now carry the SkyBlock id as item custom data (`id`), the place where Hypixel stores it. The Catharsis mod, which FurfSky Reborn needs on 26.x, recognises SkyBlock items that way, so with Catharsis and FurfSky installed the icons may show the pack's texture. Without them nothing changes: the icon is the plain vanilla item.
- **No dependency:** SkyLedger does not reference or require Catharsis or FurfSky and bundles no textures. `fabric.mod.json` only gains `suggests: catharsis` (a hint, not a requirement).
- **Switch:** `config.json` setting `skyblockIconData` (default `true`). Set `false` and restart to get plain stacks again.
- **Covers plain items only.** Pets, enchanted books, runes and potions use extra data (for example the pet type) that SkyLedger does not store, so packs will not restyle those; they keep the vanilla icon.
- **Unverified (to be tested in Phase 8):** the 26.2 names `DataComponents.CUSTOM_DATA`, `CustomData.of`, `CompoundTag#putString`; and whether Catharsis reads `custom_data.id` on a stack that a mod draws in its own screen. Catharsis's documentation does not state which data key it reads; this is the standard Hypixel location, not a confirmed fact. If the pack does not apply, the icons are simply vanilla.
- Tests: 197 of 197 in my sandbox (3 new for the config setting). The new class compiles against my stubs only.
- **The jar:** I cannot build it (no Gradle, Fabric or Minecraft files in my sandbox). Your `./gradlew build` already produces it: `build/libs/skyledger-<version>.jar` (not the `-sources` one). That single file goes in the mods folder; it needs Fabric API next to it. See TESTING.md, "Phase 8 preparation".

## Phase 7 revision 4 — layout and icons (your 2026-12-21 layout feedback; delivered, awaiting your build and test)
- **Wide, responsive screens:** dashboard, Priority Lists, Sidequests, Goal History, the list/sidequest detail screens, goal history detail and recipe breakdown now use about **86% of the window width** (`LayoutMath.wideWidth`: at least 360, at most 1000, always inside the window). Cards, names and prices expand with it; at 960 wide the column is 826, at 427 wide it is 366.
- **More breathing room:** wider gaps between stat cards and nav/tab buttons, more space between dashboard sections, item rows are 30 high (was 24) with the name on the first line and the price on the second, Edit and X buttons grow on wide screens (Edit 54, X 24).
- **Forms centred:** the text form (new list, rename, new sidequest...) is centred horizontally and vertically in the window; the item form (name, quantity, suggestions, hint, buttons) is one framed block centred in the window; confirmation and congratulations screens were already centred. Small forms stay at a sensible width (340 and 380), not full screen.
- **Item icons (see the investigation in PROJECT_STATE.md):** icons now try the Hypixel material first, then the SkyBlock id as a vanilla item name (DIAMOND, COBBLESTONE...), and only then paper. Every item that still gets paper is written once to the game log: `No vanilla icon for item id '...' (material '...'): showing paper`. Three missing legacy horse-armour names were added.
- **Not done on purpose:** custom SkyBlock textures (FurfSky) and player-head skins; no dependency added (options in PROJECT_STATE.md).
- Tests: 194 of 194 in my sandbox (was 182): `IconNamesTest` (6) and `LayoutMathTest` (6) are new. Layout checker against my stubs: 17 screens, 5 window sizes, 0 overlaps; content width 85-86% on Lists and list detail; forms centred.

## Phase 7 revision 3 — Obsidian & Dusty Rose theme (your 2026-12-21 theme file; delivered, awaiting your build and test)
- **New palette** from your file: obsidian/ash/graphite/charcoal surfaces, warm ivory text, muted stone secondary text, **dusty rose** as the interface identity (progress bars, selected tab, primary buttons, headings). The old green and olive/teal accents are gone.
- **Status colours kept apart from the rose:** sage = success and completed goals; antique gold = warnings, stale and missing prices; muted red = errors and destructive actions only.
- **Translucent screens:** the full-screen layer, the centre column and the cards are semi-transparent, so the world is visible behind every screen (like Firmament). Button faces stay opaque so they read clearly.
- **Calmer lists:** card borders are subtle; the per-row X is a dark red that only brightens on hover (the solid red stays on Delete list, Delete sidequest and Clear history); ticked check boxes are sage; primary buttons are a deep rose that lightens on hover.
- Text colours follow your contrast rules (ivory, not white; stone, not dark grey). The font itself is unchanged: Minecraft's default font is used because I have not verified any way to change it in 26.2.
- Not verified in the real game: how the translucent layers look over the game, and whether Minecraft's own background blur is also drawn behind (that would make it darker than intended; tell me and I will change the alpha). Sandbox: compiles against my stubs; layout checker 0 issues; no logic changed (182 tests as before).

## Phase 7 revision 2 (your 2026-12-21 feedback; delivered, awaiting your build and test)
- **The dashboard is now the first screen**: the K key and `/skyledger` both open it. The main menu is removed.
- **Priority Lists, Sidequests and Goal History** are three buttons at the top of the dashboard and are reachable only from there. Back returns to the dashboard.
- **Button colours:** buttons now have themed faces: grey-green normal, forest-green for main actions (New list, Add item, Save, Complete, Open nav), and **red for destructive ones: Delete list, Delete sidequest, the X on an item, Clear history, and the confirm button of delete dialogs**. Buttons are still normal Minecraft buttons underneath (clicks, keyboard, Tab keep working); the themed face is painted on top.
- **Restyled to match the dashboard:** Priority Lists, Sidequests, Goal History and their detail screens (stat cards, cards with progress bar and accent stripe, entry rows as cards), item form, text forms, confirm dialogs, promote screen, recipe breakdown, congratulations screen.
- Not verified: the painted button faces depend on draw order in the real game, and `fill` was taken from Fabric's docs, not compiled. If faces do not show, only looks are affected, not function.
- Tests: 182 of 182 in my sandbox (no logic changed). Layout checker against my own Minecraft stubs: 17 screens at 5 window sizes (960x540 to 427x240), 0 overlaps or off-screen buttons/text (text boxes are not checked by it).

## Phase 7 — Dashboard (delivered, awaiting your build and test; redesigned after your design brief)
- **Dashboard** (main menu) is now a dark-theme command centre with five tabs: **Overview, Goals, Market, Quests, History**. Colours follow your brief (warm charcoal backgrounds, off-white text, forest-green accent for progress and completion, terracotta for warnings, teal for market numbers, olive for sidequests, sage for history; no blue, violet or indigo).
- **Overview:** four stat cards (remaining cost, open lists, sidequests, completed goals), overall item progress bar, a prominent **Next milestone** card (the open list that is furthest along: percent done, items done/total, coins left, its most expensive missing items, "+ N more", an **Open** button) and the most recently completed goals.
- **Goals:** every open list with a progress bar, percent, items done/total, coins left and an **Open** button.
- **Market:** every item still needed by an open list or sidequest, with Bazaar **Buy now** and **Sell now** prices and **Low BIN**. A price kind that does not exist for an item shows `-` (never 0). `*` marks a stale price, terracotta "no price" marks an unavailable one. A summary line counts tracked, stale and unpriced items. There is no price chart: the mod stores no price history, so a chart would be invented.
- **Quests:** every open sidequest with item count and cost, an **Open** button and a **Promote** button (opens the real promote screen, then returns to the dashboard).
- **History:** totals, the 5 most recent goals (completion date, days, item count, total as recorded) and a **Full history** button.
- **Refresh prices** (bottom left) asks for fresh prices for lists and sidequests together. The price status (updating, error, last update) is drawn live in the header with a coloured dot.
- Empty states for every tab; long text is cut with "..."; lists are paged to fit the window height; the layout adapts to the window size.
- Numbers use a short form in tight places (`16.2M`, `12.5K`). A trailing `+` means some items have no price, so the real total is higher.
- Congratulations screen after completing a goal (from the earlier Phase 7 delivery) is unchanged.
- Not done: the website references (Linear, Stripe, PostHog, Notion, Vercel) could not be opened from my sandbox, so the design follows the principles in your brief, not the pages themselves. Buttons are normal Minecraft buttons (the only button type verified for this version); the texture overhaul can restyle them.
- Tests: 182 in my sandbox (was 168 before Phase 7): `DashboardServiceTest` (11) and `CoinFormatTest` (3) are new.

## Phase 6 revision 1 (your Phase 6 feedback; approved)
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
