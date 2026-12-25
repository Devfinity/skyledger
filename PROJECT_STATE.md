# PROJECT_STATE.md — SkyLedger

## Current phase
**Phase 7 — Dashboard: redesigned to your design brief, delivered, awaiting your build, your test and your approval.** Phase 6 (goal history) was approved by you on 2026-12-20, including revision 1. Phase 8 (final QA) will not start until you say so.

## Project identity (final)
SkyLedger, mod id `skyledger`, root package `com.skyledger`, Minecraft 26.2, Java 25, Fabric (client-side).

## Completed
- Phase 0: architecture approved by you on 2026-12-15 (six decisions confirmed, see ARCHITECTURE.md section 13).
- Phase 1 delivered (code written and partly checked, see below):
  - Gradle project for Minecraft 26.2 (Loom, no mappings), `fabric.mod.json` (client environment).
  - Client entry point `SkyLedgerClient`, wiring class `SkyLedgerApp`, config file `config/skyledger/config.json`.
  - Keybind "Open SkyLedger" (default K, rebindable) and the `/skyledger` client command.
  - Main menu screen with five disabled "coming soon" entries and a Done button.
  - `JsonFileStore` (atomic write, `.bak` backup, corrupt-file quarantine) with 10 unit tests.

- Phase 1 approved by you on 2026-12-17 (built, launched and tested by you).
- Phase 2 approved by you on 2026-12-18 (built and tested by you).
- Phase 3 approved by you on 2026-12-19. You built it (`./gradlew build` and `test` successful) and tested it in the game; revision 4 fixed the typo search (Key/Trap/... outranking Penguin) and lists real pets before cosmetics. Icons (still plain Minecraft icons) and the recipe list in Info were left for later by your choice.
- Phase 6 delivered: real goal history (`history.json`), see below and CHANGELOG.md.
- Phase 5 approved by you on 2026-12-20 (after revision 1: crafting table button, craft-or-buy verdict, NPC offers, NEU credit). Phase 5 delivered: recipes (now reached from the crafting table button, no menu entry); look up an item and a quantity; breakdown with raw materials or crafting steps, craft cost versus buy cost, forge recipes labelled, cheapest recipe by price, "no price" counted separately; recipe data downloaded at runtime from NotEnoughUpdates-REPO (MIT) into `recipes.json`.
- Phase 4 approved by you on 2026-12-19 (revision 2 included). Phase 4 delivered (see FILE_MANIFEST.md and CHANGELOG.md): sidequests with items, prices and icons like lists; complete (explicit action, needs at least one item, price snapshot through `CompletionListener`); promote into a **new list** (keeps the sidequest's creation date) or **merge into an open list** (list keeps its own date; same open item raises the quantity); a promoted sidequest is removed (revision 2, your request) and its items live on in the list; `sidequests.json`.
- Phase 3 revision 2 (your test feedback): search-as-you-type item box with icons that links the picked item at once (no Link step or "linked" text); pets, enchanted books, runes, potions and attribute shards are priced and searchable; price update status only on the lists overview; Bazaar error text always names the error. Revision 1: Info screen, buy order = highest buy order + 0.1, reversed-data warning, 429 pause, stricter auction scan.
- Phase 3 delivered (see FILE_MANIFEST.md):
  - Real prices: Bazaar (switchable instant buy / buy order) and lowest Buy-It-Now from our own auction scan; cache in `prices.json`; refresh gate; stale and unavailable states with reasons.
  - Item catalog from Hypixel's item list plus items learned from Bazaar and auction answers (`items.json`); matches are suggested while typing (revision 2).
  - Lists screen: price status line, Refresh prices button, Bazaar mode button. Placeholder prices removed.
- Phase 2 delivered (earlier, approved):
  - Priority lists: create, rename, delete; add, edit, remove items; quantities; check boxes; combined and per-list cost summary.
  - Placeholder prices derived from the item name, labelled "(placeholder)" on screen.
  - Auto-completion with confirmation, locked completed lists, `lists.json` persistence through a background writer.
  - Fix for the Phase 1 gap: a quarantined (corrupt) `config.json` is now rewritten with defaults.

## Verification level (Phase 7)
| Level | Status |
|---|---|
| Code reviewed (by me) | Yes |
| Plain-Java classes (`history` package) compiled and tested | Yes, in my sandbox (JDK 21, Gson, a stand-in for JUnit): 164 of 164 test cases pass (156 earlier + 8 new). Not Java 25, not Gradle, not real JUnit. |
| Screens (`ui.history`) and `SkyLedgerApp` | Type-checked against my own stubs of the Minecraft classes only; they use only calls already used by screens you ran. |
| Gradle build executed for Phase 7 | **No** |
| Minecraft launch verified | **No** |
| Tested by you | **No** |

## Verification level (Phase 5, approved 2026-12-20)
Built and tested by you in the game (several revisions). Details of what was and was not verified are in the older notes below.

## Verification level (Phase 5, as delivered)
| Level | Status |
|---|---|
| Code reviewed (by me) | Yes |
| Plain-Java classes (new `recipes` package) compiled and tested | Yes, in my sandbox (JDK 21, Gson, a stand-in for JUnit): 156 of 156 test cases pass (122 earlier + 34 new). The parser and cost tests use 10 **real** NEU item files (`src/test/resources/neu`). Not Java 25, not Gradle, not real JUnit. |
| Screens (`ui.recipes`) and `SkyLedgerApp` | Type-checked against my own stubs of the Minecraft classes only; they use only calls already used by screens you ran. |
| Recipe archive download | **Not verified**: my sandbox could not reach the archive hosts, so the real zip was never downloaded. Single item files were fetched (they are the test fixtures). |
| Gradle build executed for Phase 5 | **No** |
| Minecraft launch verified | **No** |
| Tested by you | **No** |

## Verification level (Phase 4, approved 2026-12-19)
Built and tested by you (revision 1). Revision 2 (promoted sidequests disappear) is part of the Phase 5 zip and has not been built or tested by you yet; it was unit tested in my sandbox.

## Verification level (Phase 4, as delivered)
| Level | Status |
|---|---|
| Code reviewed (by me) | Yes |
| Plain-Java classes (including `sidequests` and the two new `ListService` methods) compiled and tested | Yes, in my sandbox (JDK 21, Gson, a stand-in for JUnit): 122 of 122 test cases pass (101 earlier + 6 list merge/create + 15 sidequest tests), mocked data only. Not Java 25, not Gradle, not real JUnit. |
| Screens (`ui.sidequests`, changed `PriceText`) and `SkyLedgerApp` | Type-checked against my own stubs of the Minecraft classes only. They use only calls that already exist in the screens you built and ran in Phase 2 and 3. |
| Gradle build executed for Phase 4 | **No** |
| Minecraft launch verified | **No** |
| Tested by you | **No** |

## Verification level (Phase 3, approved 2026-12-19)
Built by you with Gradle (`build` and `test` successful on revision 4) and tested in the game (offline error, Info screen, typo search, pets). Still **not** verified against the live Hypixel API by anyone: Bazaar field meaning, `bin` field, NBT names.

## Verification level (Phase 3, as delivered)
| Level | Status |
|---|---|
| Code reviewed (by me) | Yes |
| Plain-Java classes (`api`, `catalog`, `pricing`, `lists`, `storage`, `common`) compiled and tested | Yes, in my sandbox (JDK 21, Gson, a stand-in for JUnit): 99 of 99 test cases pass, using canned Hypixel-shaped JSON that I wrote from the API documentation. I tried a real Gradle test run too, but the sandbox cannot download JUnit or Gson, so it did not run. Not Java 25, not Gradle, not real JUnit. |
| Official documentation | Read (api.hypixel.net, stored copy of 2026-12-17). It confirms the endpoints, no key, `item_bytes` as `{type, data}` and that `buyPrice`/`sellPrice` are weighted averages of the top 2% of orders. It does **not** say which side is instant buy, has no `bin` field in the active-auction sample, and lists no 429 for these endpoints. |
| Real Hypixel answers | **No.** My sandbox cannot reach `api.hypixel.net`, so the real response shapes, the real NBT layout of `item_bytes`, the Bazaar field meanings and the rate limits are **unverified** (TESTING.md section C). |
| Screens (`ui`, `ui.lists`), `SkyLedgerApp` | Type-checked against my own stubs of the Minecraft classes only. |
| Gradle build executed for Phase 3 | **No** |
| Minecraft launch verified | **No** |
| Tested by you | **No** |

## Verification level (Phase 2, approved)
| Level | Status |
|---|---|
| Code reviewed (by me) | Yes |
| Plain-Java classes (`common`, `pricing`, `storage`, `lists`) compiled and tested | Yes, in my sandbox: JDK 21, Gson 2.13.1, a stand-in for JUnit. 40 of 40 test cases pass (Phase 1's 10 plus 30 new). This is not Java 25, not Gradle and not the real JUnit. |
| Screens (`ui`, `ui.lists`), `SkyLedgerApp` | Type-checked only against hand-written stubs of the Minecraft classes. That proves my own code is consistent, **not** that the real Minecraft 26.2 names match. Not built against the real game. |
| Gradle build executed for Phase 2 | **No** |
| Minecraft launch verified | **No** |
| Tested by you | **No** |

## Verification level (Phase 1, unchanged)
| Level | Status |
|---|---|
| Code reviewed (by me) | Yes |
| `JsonFileStore` and `SkyLedgerConfig` compiled and exercised | Yes, in my sandbox with JDK 21, Gson 2.13.1 and a minimal stand-in for JUnit: 10 of 10 test cases pass. This is not Java 25, not Gradle and not the real JUnit. |
| Everything that uses Minecraft or Fabric classes (`SkyLedgerClient`, `SkyLedgerApp`, the screens) | Compiled as part of your successful build. (Earlier note: not compilable in my sandbox.) My sandbox cannot reach the Fabric, Maven, Gradle or Mojang servers. Class and method names come from Fabric's 26.2 documentation summaries; some import paths were not shown there (see TESTING.md, "Unverified imports"). |
| Gradle build (`./gradlew build`) executed | **Yes, by you on 2026-12-17: successful** (after two fixes: Gradle 9.7.0 for Loom 1.18.4, and the `processResources` block). This also compiled every Minecraft/Fabric class. |
| Minecraft launch verified | **No** |
| Tested by you | **No** |

## Phase 7 revision 4 — item icon investigation
How icons are chosen: `ItemIcons` builds a real vanilla `ItemStack` from the **`material` field of Hypixel's item list** (1.8-style names such as `DIAMOND_SWORD`, `SKULL_ITEM`), converted to modern names by `LegacyMaterials`, and draws it with Minecraft's normal item renderer. It is not a placeholder system: vanilla items already render as real vanilla icons. Paper is the last fallback.
Why paper still appears (from the code; I cannot see your data or run the game, so this is not confirmed on your screen):
1. **Items without a material:** items first seen in Bazaar or auction answers (enchanted books, runes, pets...) are added to the catalog with no material or a guessed one; before this revision they went straight to paper. Now the SkyBlock id is also tried as a vanilla name.
2. **Entries never linked to a catalog item:** a typed name that was never linked has no id, so nothing can be identified; paper is the clear fallback.
3. **Legacy names that do not map by rule:** 1.8 names that changed in the flattening can miss. Hypixel also gives a separate `durability` (damage) value that selects variants (dyes, heads, fish); the catalog does not store it, so those variants cannot be told apart. Not changed: it would change the saved catalog file.
4. **Player heads:** items made from heads show a plain head, not the SkyBlock skin, because the skin texture is not stored.
To find the real cause on your machine: open a list with paper icons, then search `latest.log` for `No vanilla icon for item id`. Each line names the item and its material. Send me a few and I can fix the mapping from facts.
Custom textures (FurfSky Reborn): resource packs change how items look when the game draws a stack that carries the right SkyBlock data (item model or custom data components). SkyLedger builds plain vanilla stacks, so a pack would not change them. Options, none added: (a) leave as is (vanilla look, no dependency); (b) build stacks with the SkyBlock id in custom data so packs that key off it can restyle them; unverified for 26.2 and for FurfSky's Catharsis-based packs, and needs a test with the pack installed; (c) bundle textures: not allowed without licence. I recommend (a) now and (b) only if you want it, as a separate approved step.

## Phase 7 revision 3 (theme)
Obsidian & Dusty Rose theme with translucent surfaces delivered 2026-12-21, awaiting your test. The font is unchanged.

## Phase 7 revision 2
Delivered 2026-12-21, awaiting your build and test: dashboard is the entry screen (K and /skyledger), three nav buttons inside it, red delete buttons, all screens restyled via ThemedScreen. Unverified: button-face draw order and `fill` in the real game; real font widths. Phase 8 waits for your approval.

## Pending
- Your build and in-game test of Phase 5 (TESTING.md), and your approval before Phase 6. Also re-check that a promoted sidequest disappears (Phase 4 revision 2).
- Check the Bazaar instant buy / instant sell mapping against the in-game Bazaar (Phase 3 test step still open).
- Licence decided 2026-12-23: MIT, copyright (c) 2026 Anantshree Yadav (`LICENSE`; `fabric.mod.json` says MIT). Phase 8 approved the same day.

## Known limitations / risks
- Custom (unlinked) entries have no price. Pets are priced at level 1 only (xp below 100; your decision of 2026-12-19), without skin or tier boost. Multi-enchantment books, skinned pets, party hats, cakes and balloons are skipped. Icons are plain Minecraft icons; texture-pack (Furfsky) icons are planned (ARCHITECTURE.md 7.6).
- The cause of the Bazaar "update failed: null" is not confirmed (could not reproduce); see TESTING.md C.
- New unverified Minecraft 26.2 names: `GuiGraphicsExtractor#item`, `BuiltInRegistries.ITEM.getValue`, `Button#visible`.
- Unverified Minecraft 26.2 names used by the screens (TESTING.md lists them), in particular `keyPressed(KeyEvent)` for Enter and the `EditBox` calls. Phase 2's names compiled and worked in your build.
- Unverified Hypixel facts (TESTING.md Phase 3, section C): response shapes, the `item_bytes` format, which Bazaar field is instant buy (a warning appears if it looks reversed), whether active auctions carry `bin`, rate limits, and whether a typical scan is fast enough.
- The first full auction scan downloads every auction page (dozens of pages) in the background; it only happens when a wanted item is not on the Bazaar (or is a pet, rune, potion or shard).
- Phase 6 revision 1: a completed list or sidequest is removed from Lists/Sidequests at once and lives only in Goal History. Older completed entries still in `lists.json` / `sidequests.json` are removed when the game loads them.
- Pagination replaces scrolling (no scroll widget used).
- Toolchain pins are provisional (ARCHITECTURE.md section 2). Loom 1.18.4 and Fabric API 0.161.2+26.2 might not resolve; fallbacks are documented.
- Unknown JSON fields are dropped when a config is re-saved (Phase 1 store limitation, ARCHITECTURE.md section 5).
- Hypixel API response shapes and whether Hypixel accepts a 26.2 client are still unverified.

- Phase 4: promoting writes `lists.json` and `sidequests.json` separately on background threads. If the game crashed in the instant between the two writes, the sidequest could still be there after its items already moved. (Promoting again would then duplicate them.) The window is tiny; a combined write is not worth the complexity now.
- Phase 4: when merging, an item already on the list **and still open** gets its quantity raised; an item that is already ticked off gets a new separate line. The merged list keeps its **own** creation date (you asked to keep the original date for a new list; a merge cannot change an existing list's date).
- Phase 4: price refresh from the Sidequests screens covers sidequest items only, and the Lists screens cover list items only.

- Phase 5: the recipe archive URL and the vanilla-variant price ids (`INK_SACK-4` to `INK_SACK:4`) are unverified. If a material shows "no price" that should have one, tell me which. Only crafting and forge recipes are used (no NPC shop, trades or drops). Recipe data may be a few days old. The Info screen has no Recipe button yet (you chose to leave it).
- Phase 5 (found by you; fixed in revision 1, unverified in game): Enchanted Charcoal showed 160 x `COAL-1` at 937,500 each. That cannot be right (the item itself costs 5,000). I map `COAL-1` to the price id `COAL:1`, and the price cache returned a number for it; I do not know where that number comes from (not verified). Check `run/config/skyledger/prices.json` for `"COAL:1"`. Recipe data also lists NPC shop sources, which I do not use yet.
- Search: Hypixel's item list contains items nobody can get (e.g. Enchanted Griffin Feather). They are ranked last and labelled "(no price)", not removed. While prices have not loaded yet, all items count as unpriced and the order is unchanged.
- Phase 5: NPC offers use the shape seen in the real `AN_NPC.json` file (one file only; other NPC files may differ, and non-coin costs are skipped). NPC prices are shown for the opened item only, not used for its materials.
- Licence: `THIRD_PARTY_NOTICES.md` (new, repository root) documents the NEU-REPO use. The mod's own licence is still undecided.
- Phase 5: the "buy it directly" figure uses the same Bazaar mode and auction rules as lists.

- Phase 6: goals completed **before** this phase (your earlier tests) are not in the history: they were only written to the log, and rebuilding them from today's prices would break the rule that history holds the prices of the day of completion. Only goals completed from now on are recorded.
- Phase 6 rev 1: records cannot be edited. The only removal is the **Clear history** button (asks first; cannot be undone; disabled if the file is from a newer version).
- Item icons are not shown in the history screens. Icons wait for the UI/UX overhaul with textures that you announced.
- Phase 6: if the game stops between the history write and the list write, the list stays active; completing it again does not create a second record (one record per goal id).

## Known bugs
None reported. None can be reported before your first build.

## Known limitations (Phase 7 dashboard)
- Buttons are vanilla Minecraft buttons; panels, bars and text are themed. The texture overhaul can restyle buttons.
- No market charts: there is no stored price history.
- The reference websites could not be opened from my sandbox; the design follows your brief.
- The dashboard reads its numbers when it opens, on tab or page change and after Refresh prices. Only the price status line in the header is live. After a refresh finishes, switch tab or press Refresh again to see new prices.
- The theme needs `fill` on the 26.2 drawing class (confirmed in Fabric's 26.2 docs, not compiled by me). If the dark background does not cover the vanilla one in your game, tell me.
- Layout was checked only against my own stubs with a fixed-width font.

## 2026-12-21: Phase 7 approved
You approved Phase 7. FurfSky Reborn support (soft, no dependency) was delivered ahead of Phase 8 and is waiting for your test; Phase 8 (final QA, jar, that test) starts when you say so.

## Phase 8 status (2026-12-22)
Sandbox QA done (see CHANGELOG). Still unverified, all needing your machine: Gradle build and real JUnit run; Java 25; every UI call that I could only type-check against my own stubs (button faces drawn over buttons, `fill`, translucent backgrounds, `GuiGraphicsExtractor.item`, `DataComponents.CUSTOM_DATA` and friends); real font widths; the live Hypixel and NEU-REPO data paths in this exact version; FurfSky/Catharsis behaviour; the jar. Known limitations: pets, enchanted books, runes and potions have vanilla icons only; item variants that depend on Hypixel `durability` and head skins are not distinguished; no in-game settings screen (config.json only); licence still to be chosen before any public release.
