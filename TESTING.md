# TESTING.md — SkyLedger

## Verification levels used in this project
1. Code reviewed (by Claude).
2. Build executed successfully (by you, unless stated otherwise).
3. Minecraft launch verified (by you).
4. Feature tested by you.

A feature is never called complete on level 1 alone.

## Requirements
- JDK 25 (check with `java -version`; it must report 25 or higher).
- Minecraft 26.2 with Fabric Loader 0.19.3 or newer and Fabric API for 26.2 in your mods folder, for the manual install.
- Git, and Gradle only if you choose option A in step 3.

## Commands
- Build: `./gradlew build` (Windows: `gradlew.bat build`)
- Development client: `./gradlew runClient`
- Unit tests only: `./gradlew test`
- Output jar: `build/libs/skyledger-0.1.0.jar` (use this one, not the `-sources` jar)

---

# Phase 2 — Priority Lists Foundation

## A. Add the files
1. Copy the files from the Phase 2 zip over your repository (the zip has no wrapping folder; paths start at `src/` and the `.md` files). Files marked REPLACE in FILE_MANIFEST.md overwrite the old ones. Your Gradle wrapper and `build.gradle` are untouched.
2. Run `./gradlew build`. Expected: `BUILD SUCCESSFUL` and 40 tests (10 + 20 + 5 + 3 + 2).

## B. Run `./gradlew runClient`, open a world, press K, click "Priority Lists"
| # | Action | Expected |
|---|---|---|
| 1 | Open the menu | "Priority Lists" is now clickable; the other four are still "(coming soon)". |
| 2 | Open Priority Lists with no lists | Empty message, summary "Open items: 0 | Remaining cost: 0 coins", New list and Back buttons. |
| 3 | New list, leave the name empty, Save | Red error, form stays open and keeps what you typed. |
| 4 | Create "Dungeon gear" | You return to the list screen and see "Dungeon gear (0/0)". |
| 5 | Try creating "  dungeon   GEAR " | Red error: a list with this name already exists. |
| 6 | Open the list, Add item "Hyperion", quantity 1 | A row appears with `1 x Hyperion`, a price line ending in "(placeholder)". |
| 7 | Add the same name with quantity "abc", then "0", then "2000000" | Red error each time; nothing added. |
| 8 | Add "Enchanted Diamond", quantity 3 | Price line shows `x ea = total`. The header shows remaining cost and a yellow note about placeholder prices. |
| 9 | Edit the second item (name and quantity) | Row and totals update. |
| 10 | Check the first item `[ ]` | It becomes `[x]`; remaining cost drops by that item. No dialog. |
| 11 | Check the last open item | A dialog "Complete this list?" appears. Cancel returns with nothing changed. |
| 12 | Repeat and confirm | Green "List completed!", header says "Completed on <today>", all buttons except Delete list and Back are greyed. |
| 13 | Back to the list screen | The list shows `[done]`; it no longer counts in the combined summary. |
| 14 | New list with two items, check one, then press X on the other | A dialog "Remove item and complete list?" appears; confirming completes the list. |
| 15 | New list with one item, press X on it | Item removed, list stays active, no dialog. |
| 16 | Delete list (on any list) | Confirm dialog; confirming returns to the list screen without it. Check the log: no "Goal completed" line for it. |
| 17 | Rename an active list to another list's name | Red error. |
| 18 | Add many items (10 or more) or make the window small | `<` and `>` page through the rows; nothing overlaps the buttons. |
| 19 | Type a very long item name (60 characters) | The row text is shortened with "..." |
| 20 | Quit the game completely, start it again | Lists, items, checks, quantities and completed state are all still there. |
| 21 | Look at the log (`run/logs/latest.log`) after step 12 | One line "Goal completed: '<name>' (0 days, <coins> coins, 0 unpriced items)". |
| 22 | Put `{ broken` in `run/config/skyledger/lists.json`, restart, open Priority Lists | Empty list screen, no crash; a `lists.json.corrupt-<number>` file appears (or the `.bak` content is restored if one existed). |
| 23 | Put `{ broken` in `config.json`, restart | A `config.json.corrupt-<number>` file appears **and a fresh `config.json` with defaults is written** (this fixes the Phase 1 gap). |
| 24 | Resize the window while a form is open | The text you typed is still there. |
| 25 | Press Escape on each screen | Goes back one level (form to its list, detail to list screen, list screen to the menu, menu to the game). |
| 26 | Create a list | It opens automatically; Back returns to the list screen. |
| 27 | In Add item, type a name and press Enter | Focus moves to Quantity; Enter again saves. In the New list and Rename forms, Enter saves. |

## C. Unverified Minecraft names used in Phase 2 (a build error here is most likely one of these)
- `new EditBox(Font, x, y, width, height, Component)`, `EditBox#setMaxLength`, `EditBox#setValue`, `EditBox#setResponder`
- `Screen#setInitialFocus(...)`
- `Screen#keyPressed(KeyEvent)` (the class `net.minecraft.client.input.KeyEvent`, its `key()` method), `Screen#getFocused()` and `Screen#setFocused(...)`, used for the Enter key; Enter is matched by the numbers 257 and 335
- the vanilla language key `gui.cancel`
- Behaviour assumption: `setScreen(...)` runs `init()` again, also when the screen is already the current one (used for paging and for returning to a screen). If paging buttons do nothing, tell me; the fix is to create a new screen instance.

## D. Unit tests (Phase 2)
- `ListServiceTest` (20): name validation, rename rules, quantity parsing, empty list never completes, completing the last item completes and emits one snapshot with the right totals and days, same-day = 0 days, removing the last unchecked item completes (when another item remains), removing the only item does not, removing a checked item with open items left does not, `wouldComplete*` helpers, unchecking never completes, completed list locked but deletable, deleting emits nothing, listener failure leaves the list active, remaining cost excludes done items, unpriced items counted not summed (and stale counted), combined summary skips completed lists, persistence round-trip, newer schema is read-only, damaged entries repaired.
- `GoalSnapshotTest` (5): same day 0; late day 1 to early day 2 is 1; across month and year; `ItemKeys`; `CoinFormat`.
- `PlaceholderPriceServiceTest` (3): deterministic and case/space-insensitive; labelled placeholder and within range; blank key unavailable.
- `AsyncSaverTest` (2): save then close writes the file; a failed write is reported.
Sandbox result: 40 passed, 0 failed (not Gradle, not real JUnit).

---

# Phase 1 — Mod Foundation

## A. Set up the project
1. Copy the Phase 1 files into your repository, keeping the folder structure from FILE_MANIFEST.md. Replace the five `.md` documents from earlier phases with the new ones.
2. Do not copy anything into a `src/main/java/<other package>` folder; every Java file belongs under `src/main/java/com/skyledger/`.

## B. Create the Gradle wrapper (the wrapper jar is a binary file, so I cannot write it as text)
3. Pick one option:
   - **Option A (Gradle installed):** in the repository root run `gradle wrapper --gradle-version 9.7.0`.
   - **Option B (no Gradle installed):** download the official Fabric example mod for 26.2 from GitHub (`FabricMC/fabric-example-mod`, branch `26.2`, "Download ZIP") and copy only `gradlew`, `gradlew.bat` and the `gradle/wrapper/` folder into your repository root. Open `gradle/wrapper/gradle-wrapper.properties` and check that `distributionUrl` names Gradle 9.7.0 or newer.
   - On Linux or macOS also run `chmod +x gradlew`.
4. Commit `gradlew`, `gradlew.bat` and `gradle/wrapper/gradle-wrapper.jar`. The `.gitignore` does not exclude them.

## C. Build
5. Run `./gradlew build`. The first run downloads Minecraft and takes several minutes.
6. Expected: `BUILD SUCCESSFUL`, 10 tests run in `JsonFileStoreTest`, and `build/libs/skyledger-0.1.0.jar` exists.

## D. Run in the development client (easiest)
7. Run `./gradlew runClient`. A Minecraft window opens (offline development account).
8. Create or open a single-player world.

## E. Or install in your normal launcher
9. Install Fabric Loader 0.19.3 or newer for Minecraft 26.2 in your launcher and create a profile.
10. Put Fabric API for 26.2 and `skyledger-0.1.0.jar` into that profile's `mods` folder, then start it.

## F. Test checklist (in a world)
| # | Action | Expected result |
|---|---|---|
| 1 | Open Options > Controls > Key Binds | A "SkyLedger" category with "Open SkyLedger" bound to K. It can be rebound. |
| 2 | Press K in the world | The SkyLedger menu opens: title, a "Foundation build" line, five greyed-out buttons ending in "(coming soon)", and a Done button. |
| 3 | Hover and click the greyed buttons | Nothing happens. |
| 4 | Click Done | Back to the game. |
| 5 | Open chat, type `/skyledger`, press Enter | The menu opens (one tick after chat closes). |
| 6 | Press Escape while the menu is open | Back to the game. |
| 7 | Resize the window while the menu is open | Buttons stay centred; Done stays at the bottom. |
| 8 | Quit, then check `<minecraft folder>/config/skyledger/config.json` (for `runClient`, the `run/config/skyledger/` folder) | The file exists and contains `"schemaVersion": 1` and `"debugLogging": false`. |
| 9 | Edit the file so it contains `{ broken`, restart, open the menu | The menu still opens; a `config.json.corrupt-<number>` file appears next to it; the log has a warning, not a crash. |
| 10 | Set `"debugLogging": true` in a valid file, restart | The log contains "Debug logging is enabled in config.json". |
| 11 | In the Minecraft log (`logs/latest.log`) search for `SkyLedger initialised` | One line naming the data directory. |
| 12 | Press K while a chest or inventory screen is open | Nothing opens (the key only works in game). |

## G. If the build or launch fails
Send me the first error and the lines around it. For compile errors, the "Unverified imports" list below tells you what is most likely wrong.

### Unverified imports and names (could not be compiled by me)
Names from Fabric's 26.2 documentation; the docs did not show the package paths of the ones marked "path guessed".
- `net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper` (path guessed from the older `keybinding.v1` package)
- `net.fabricmc.fabric.api.client.command.v2.ClientCommands` (the docs gave the package only for `ClientCommandRegistrationCallback`)
- `net.minecraft.resources.Identifier` and `Identifier.fromNamespaceAndPath(...)` (path and factory name guessed)
- `net.minecraft.client.gui.GuiGraphicsExtractor` (path guessed)
- `InputConstants.Type.KEYSYM` (the 26.2 page uses it; the 26.3 page says `KEYBOARD`)
- `Minecraft#gui.setScreen(...)` (stated by the 26.2 docs)
- `Component.translatable("gui.done")` relies on a vanilla language key being present

### If the unit tests fail to compile
If `./gradlew test` reports that `com.google.gson` cannot be found, uncomment the `testImplementation "com.google.code.gson:gson:2.13.2"` line in `build.gradle`.

## Unit tests (Phase 1)
`JsonFileStoreTest` covers: missing file returns defaults; save and load round-trip; missing JSON fields keep defaults; second save keeps the previous value as `.bak`; corrupt main file falls back to the backup and is renamed, not deleted; corrupt file with no backup returns defaults; empty file counts as corrupt; saving over a corrupt file does not destroy the good backup; no `.tmp` files are left behind; missing directories are created.

Result in my sandbox (JDK 21, Gson 2.13.1, stand-in test runner, not Gradle): 10 passed, 0 failed.

---

# Planned tests for later phases
- **Lists (Phase 2, now implemented above; schema migration still open):** a list with no entries is never completed; completing the last entry completes the list; a partially completed list stays active; removing the last unchecked entry completes the list if at least one entry remains; completed entries do not count toward remaining cost; completed lists reject edits; deleting an active list produces no completion event; schema migration keeps unknown fields.
- **Pricing (Phase 3):** FRESH becomes STALE after the fresh window; a failed refresh leaves cached values intact; an item missing from a successful response is kept and ages; the retention limit produces UNAVAILABLE(`EXPIRED`); a scan with one failed page changes nothing; the refresh gate blocks calls inside the minimum interval; totals count unavailable lines separately instead of as 0.
- **Sidequests (Phase 4):** an empty sidequest cannot be completed; promotion creates a list and removes nothing silently.
- **Recipes (Phase 5):** output `count` divides the cost correctly; ingredients are aggregated without double counting; cycles terminate; a missing recipe returns "unavailable"; a missing price propagates as UNAVAILABLE.
- **History (Phase 6):** days taken uses calendar dates (created late on day 1, completed early on day 2 is 1 day; same day is 0); a time-zone change does not alter stored dates; recording the same goal twice stores one record; price snapshots do not change when current prices change; deleting an unfinished list records nothing.
