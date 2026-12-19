# PROJECT_STATE.md — SkyLedger

## Current phase
**Phase 3 — Pricing Integration (revision 2 after your test): delivered, awaiting your build and test.** Phase 2 was approved by you on 2026-12-18. Phase 4 has not started and will not start until you approve Phase 3.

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

## Verification level (Phase 3)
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
| Everything that uses Minecraft or Fabric classes (`SkyLedgerClient`, `SkyLedgerApp`, `MainMenuScreen`, `MenuEntry`) | Compiled as part of your successful build. (Earlier note: not compilable in my sandbox.) My sandbox cannot reach the Fabric, Maven, Gradle or Mojang servers. Class and method names come from Fabric's 26.2 documentation summaries; some import paths were not shown there (see TESTING.md, "Unverified imports"). |
| Gradle build (`./gradlew build`) executed | **Yes, by you on 2026-12-17: successful** (after two fixes: Gradle 9.7.0 for Loom 1.18.4, and the `processResources` block). This also compiled every Minecraft/Fabric class. |
| Minecraft launch verified | **No** |
| Tested by you | **No** |

## Pending
- Your build and in-game test of Phase 3, and your approval before Phase 4.
- Decide the mod's license before any public release (`fabric.mod.json` says All-Rights-Reserved for now).

## Known limitations / risks
- Custom (unlinked) entries have no price. Pets are priced at level 1 only (xp below 100; your decision of 2026-12-19), without skin or tier boost. Multi-enchantment books, skinned pets, party hats, cakes and balloons are skipped. Icons are plain Minecraft icons; texture-pack (Furfsky) icons are planned (ARCHITECTURE.md 7.6).
- The cause of the Bazaar "update failed: null" is not confirmed (could not reproduce); see TESTING.md C.
- New unverified Minecraft 26.2 names: `GuiGraphicsExtractor#item`, `BuiltInRegistries.ITEM.getValue`, `Button#visible`.
- Unverified Minecraft 26.2 names used by the screens (TESTING.md lists them), in particular `keyPressed(KeyEvent)` for Enter and the `EditBox` calls. Phase 2's names compiled and worked in your build.
- Unverified Hypixel facts (TESTING.md Phase 3, section C): response shapes, the `item_bytes` format, which Bazaar field is instant buy (a warning appears if it looks reversed), whether active auctions carry `bin`, rate limits, and whether a typical scan is fast enough.
- The first full auction scan downloads every auction page (dozens of pages) in the background; it only happens when a wanted item is not on the Bazaar (or is a pet, rune, potion or shard).
- A completed goal is only written to the game log until Phase 6; completed lists stay in `lists.json` meanwhile.
- Pagination replaces scrolling (no scroll widget used).
- Toolchain pins are provisional (ARCHITECTURE.md section 2). Loom 1.18.4 and Fabric API 0.161.2+26.2 might not resolve; fallbacks are documented.
- Unknown JSON fields are dropped when a config is re-saved (Phase 1 store limitation, ARCHITECTURE.md section 5).
- Hypixel API response shapes and whether Hypixel accepts a 26.2 client are still unverified.

## Known bugs
None reported. None can be reported before your first build.
