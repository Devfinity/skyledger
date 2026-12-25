# TESTING.md — SkyLedger

## Verification levels used in this project
1. Code reviewed (by Claude).
2. Build executed successfully (by you, unless stated otherwise).
3. Minecraft launch verified (by you).
4. Feature tested by you.

A feature is never called complete on level 1 alone.

## Phase 8 rev2 check (in the game)
1. Complete a list (or sidequest): the congratulations card should appear over the dashboard (dimmed, readable). Click Continue: you should be on the dashboard with the list gone from Goals and the Goal History count up. Esc does the same.
2. Open Add item and any add/edit form and a confirm dialog: there should be no darker full-height band behind them, just the soft background and the card.
3. Resize the window while the congratulations card is open: the dashboard behind it and the card should re-fit.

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

# Phase 7 — Dashboard: check these in game
| # | Do this | Expect |
|---|---|---|
| 1 | Main menu > Dashboard with no data | Dark screen, 5 tabs, zero stats, "No open list with items yet", "No completed goals yet" |
| 2 | Make 2 lists with linked items, tick some | Overview: remaining cost, open lists, progress bar; Next milestone card shows the list with the highest share done and its most expensive missing items |
| 3 | Press **Open** on the milestone card, then Back | The list opens; Back returns to the dashboard |
| 4 | Goals tab | One card per open list with bar, percent, items and coins left; Open works; with many lists the `<` `>` pager appears |
| 5 | Market tab | Bazaar items show Buy now and Sell now; an auction item shows Low BIN and `-` for the others; an item without a price is terracotta "no price"; the summary line counts match |
| 6 | Add a typed item that is not linked | It counts as "no price", a `+` appears after totals, nothing is added as 0 |
| 7 | Quests tab > **Promote** | The real promote screen opens; after promoting you are back on the dashboard and the quest is gone |
| 8 | **Refresh prices** | A message appears at the bottom (started / too soon / ...); the header status shows "Updating" then the last update time |
| 9 | Complete a list, open Dashboard > History | Congratulations screen first; the goal is under History with date, days and item count |
| 10 | Change GUI scale (Options > Video > GUI Scale 2, 3, 4) and reopen | Nothing overlaps; text is cut with "..." instead of running into buttons |
| 11 | Switch tabs quickly, press Esc | Esc returns to the main menu |
Unit tests: `DashboardServiceTest` (11), `CoinFormatTest` (3). My sandbox also ran a layout check of every tab at 5 window sizes (960x540 down to 427x240) against my own stubs with a fixed 6 px per character font: no button overlaps, no text under a button, no text off screen. The real font and real rendering are not tested.

# Phase 6 — Goal history

## A. Add the files
1. At the repo root: `unzip -o skyledger-phase6.zip`. Nothing needs deleting.
2. `./gradlew build`. Expected: `BUILD SUCCESSFUL` and **164 tests**. If it fails, send me the red error text.
3. `./gradlew runClient`, open a world, press K.

## B. Test in the game
| # | Do this | Expect |
|---|---|---|
| 1 | Main menu, Goal History (before completing anything new) | The screen opens and says there are no completed goals yet |
| 2 | Make a new list with 2-3 items (include one custom, unpriced item and one real item), wait for prices, tick every item | The confirmation appears; after confirming, the list is completed |
| 3 | Open Goal History | One row: the list name, "list", "0 days", coins with a `+` (because of the unpriced item). Summary line at the top |
| 4 | Click the row | Detail screen: dates (today), days 0, cost, a yellow note about the unpriced item, each line with unit price and method; the custom item says "no price" |
| 5 | Open Lists, change prices (switch the Bazaar mode) and come back to the detail | The recorded prices did **not** change |
| 6 | Make a sidequest with items and complete it | A second row marked "sidequest" |
| 7 | Delete the completed list from Lists | It disappears from Lists, but stays in Goal History |
| 8 | Make and delete an unfinished list; promote a sidequest | Nothing new in history |
| 9 | Close and restart the game | History is still there |
| 10 | Change the system date to a later day (optional) | A goal created yesterday and completed today shows 1 day |

## C. Decisions I made that you can overrule
- Since revision 1 there is a Clear history button (section F).
- Goals completed before this phase are not added (we have no saved prices for them).
- One record per goal id; completing again after a crash does not add a second record.

## D. What I could not verify
Everything in the game. The screens only use calls already used by screens you ran. Gradle and real JUnit were not run.

## F. Phase 6 revision 1: check these in game
| # | Do this | Expect |
|---|---|---|
| 1 | Complete a priority list (tick the last item, confirm) | You return to Lists; the list is gone; it is in Goal History |
| 2 | Complete a sidequest | You return to Sidequests; it is gone; it is in Goal History |
| 3 | Goal History > **Clear history** > Cancel | Nothing changes |
| 4 | Clear history > confirm | History is empty, shows "No completed goals yet" |
| 5 | Restart the game | History stays empty; old `[done]` lists/sidequests no longer show |

## E. Unit tests (Phase 6): `HistoryServiceTest` (11 since rev 1)
Snapshot content, duplicate goal, order newest first, restart, totals, newer-version read-only refusal, damaged records skipped, sidequest type.

---

# Phase 5 — Recipes

## A. Add the files
1. At the repo root: `unzip -o skyledger-phase5.zip`. Nothing needs deleting. (It also contains the Phase 4 revision 2 change.)
2. `./gradlew build`. Expected: `BUILD SUCCESSFUL` and **156 tests**. If it fails, send me the red error text.
3. `./gradlew runClient`, open a world, press K.

## B. Test in the game (internet needed for the first start)
| # | Do this | Expect |
|---|---|---|
| 1 | Open a list that has a linked item (e.g. Enchanted Diamond) | A crafting table button sits where Info was; there is no Recipes entry in the main menu |
| 2 | Click the crafting table, wait a few seconds if it says downloading | The recipe screen. `config/skyledger/recipes.json` appears. **If a red error shows, send me its exact text** (the archive URL is unverified) |
| 3 | Put `enchanted diamond` x1 in a list and click its crafting table | Header "Crafting...", Craft yourself and Buy it directly costs, rows of Diamond; "cheapest of 2 recipes" |
| 4 | Same for `enchanted coal block` x2 | Raw materials (Coal) with big totals; toggle **Show crafting steps** to see the tree with crafts and costs |
| 5 | Same for `refined diamond` | Header says "Forge (takes 8h)" |
| 6 | Same for `enchanted lapis lazuli` and `enchanted charcoal` (check the unit price per material) | Materials show a **price** (not "no price"). If one says "no price", tell me which (vanilla id mapping is unverified) |
| 6b | Put `sand`, `blaze rod` or `magma cream` in a list and click its crafting table | A line "Sold by NPC An: 20 coins each ..." (An is the Crimson Isle NPC in the data); "- cheapest" if it beats the market price. If nothing shows, tell me |
| 7 | Put an item with no recipe (e.g. `stonk pickaxe`) in a list | **No** crafting table button next to it |
| 9 | Press Refresh on a breakdown | A message; prices update |
| 10 | Offline, then restart the game | The old recipes still load from the file; Reload shows a named error and keeps the data |
| 11 | Phase 4 recheck: promote a sidequest | It disappears and its items stay in the list |

## C. Decisions I made that you can overrule
- Update recipes when older than 7 days; retry a failed download after 15 minutes.
- If a recipe has a missing price, another recipe with all prices known is preferred even when it costs more.
- Only crafting and forge recipes are used.

## D. What I could not verify
The real archive download (my sandbox could not reach the archive hosts), the `INK_SACK-4` to `INK_SACK:4` price mapping, Bazaar mode meaning (still open from Phase 3), and everything in the game. The two screens only use calls already used by screens you ran.

## E. Unit tests (Phase 5), 156 in total
`NeuRecipeSourceTest` (12): ingredient and id parsing, real files (two recipes, old format, forge time, trade-only), archive reading, download, saved cache, age rules, failure keeps old data, empty archive. `RecipeServiceTest` (16): costs, quantity, output count, no double counting, cheapest recipe, unpriced and stale, no recipe, loops, deep chains, vanilla ids, price refresh, end-to-end on real files.

---

# Phase 4 — Sidequests and promotion

## A. Add the files
1. At the repo root: `unzip -o skyledger-phase4.zip`. Nothing needs deleting.
2. `./gradlew build`. Expected: `BUILD SUCCESSFUL` and **122 tests**. If it fails, send me the red error text. Most likely cause: none of the new screens use a Minecraft name that was not already used in Phase 2 or 3, so a compile error would be a surprise: send it to me.
3. `./gradlew runClient`, open a world, press K.

## B. Test in the game
| # | Do this | Expect |
|---|---|---|
| 1 | The main menu | "Sidequests" is a normal button now (not "coming soon") |
| 2 | Open it, press **New sidequest**, type a name, Save | Empty sidequest screen opens: "No items yet..." and Complete and Promote are greyed out |
| 3 | Add item: type `diamond`, Enter, quantity 5, Enter | Item with icon and a price line; cost line at the top |
| 4 | Add 2 more items, one a pet (e.g. Penguin), one a made-up name | The made-up item says "no price: custom item" and the top shows a note about it |
| 5 | Edit an item (change the quantity), then remove one with X | Changes show at once |
| 6 | Press Back | Sidequests screen shows the name with the item count; Refresh prices shows a message |
| 7 | Create a **priority list** with 1 item (e.g. Sponge), then go to a sidequest that has `diamond` and `sponge` and press **Promote** | The Promote screen shows "Promote to a new priority list" and your open list under "merge into" |
| 8 | Choose the open list, confirm **Merge** | You land on the Sidequests screen and that sidequest is **gone**. In the list: Sponge quantity went up, Diamond is new. |
| 9 | Make a second sidequest (do it on a later day if you can, or note today's date), press Promote, **Promote to a new priority list**, change the name, Save | The sidequest is gone; the new list exists with the items. |
| 10 | Try a list name that already exists | Red error, nothing changes, the sidequest stays open |
| 11 | On a completed (locked) sidequest | Add, Rename, Complete and Promote are greyed; Delete works |
| 12 | A third sidequest with items: press **Complete**, confirm | "Sidequest completed!", locked, `[done]` in the overview. `run/logs/latest.log` has a "Goal completed: '...' (0 days, ...)" line |
| 13 | Delete a sidequest | Asks first; it disappears; nothing is logged as completed |
| 14 | Close the game and start it again | Open and done sidequests are still there; promoted ones stay gone |
| 15 | Offline: open Sidequests | Old prices still show; a named connection error appears on the overview, no crash |

## C. Decisions I made that you can overrule
- A merge **keeps the existing list's creation date** (only a new list takes the sidequest's date).
- When merging, an item already on the list that is still **open** gets its quantity raised instead of a second line; an item that is already ticked off gets a new line.
- Lists that are completed are not offered as merge targets.
- Complete and Promote need at least one item. Promoting asks for confirmation for a merge and uses the name form for a new list.

## D. What I could not verify
Everything above was only compiled and unit tested in my sandbox. The three screens were type-checked against my own Minecraft stubs, and use only calls already used by the Phase 2 and 3 screens that you built and ran.

## E. Unit tests (Phase 4), 122 in total
`SidequestServiceTest` (15): names, items, complete (needs an item, snapshot, lock), failed recording keeps it active, delete records nothing, promote to a new list keeps the date, a promoted sidequest is gone and cannot be reused, old promoted entries are removed on load, refused promotions change nothing, empty cannot be promoted, merge, merge targets, restart, newer file read-only, prices and wanted items. `ListBulkAddTest` (6): create with a given date, refusals, merge raise and append, done items are not raised, too large merge changes nothing, completed or missing list refused.

---

# Phase 3 — Pricing Integration (revision 2: search while typing, pets and books)

## A. Add the files
1. Unzip `skyledger-phase3-rev3.zip` over your repository at the repo root (`unzip -o ...`).
2. **Delete three old files by hand** (a zip cannot delete files; skip any you no longer have):
   ```
   rm src/main/java/com/skyledger/pricing/PlaceholderPriceService.java
   rm src/test/java/com/skyledger/pricing/PlaceholderPriceServiceTest.java
   rm src/main/java/com/skyledger/ui/ItemPickerScreen.java
   ```
   `ItemPickerScreen` is gone: the item is now picked while typing in the Add item form.
3. Run `./gradlew build`. Expected: `BUILD SUCCESSFUL` and **101 tests**. If it fails, send me the red error text. **Most likely build error:** one of the three new Minecraft names listed in section C (item icons). Send me the line and I will fix it.

## B. Test in the game (`./gradlew runClient`, internet needed)
| # | Action | Expected |
|---|---|---|
| 1 | Open Priority Lists | The status line and the **Refresh prices** and **Bazaar** buttons are on this screen. |
| 2 | Open a list | **No** update/status line inside the list, no "Linked" text, no Link button. |
| 3 | Add item. Type "penguin" slowly | After a moment (the item list downloads once) a list of matches appears **under the box while you type**, each with an icon. Pets appear after the first auction scan has run (see 11). |
| 4 | Type "hyperion", press Enter | The first match is picked (the box shows the official name), the cursor moves to Quantity. Enter again saves. The row has an icon, the name and a price line. |
| 5 | Type "enchanted diamond", press Down twice, Enter | The third match is picked, not the first. Clicking a match with the mouse also works. |
| 6 | Type "legion" | Enchantment books such as "Ultimate Legion V (Enchanted Book)" appear. Type "legion 5": the level-5 book comes first. |
| 7 | Type "pungein" (a typo) | Penguin items (e.g. "Penguin Bed", the Penguin pet) appear at or near the top, not Key/Trap/Decoy. (Revision 4 fix.) |
| 8 | Type a name that matches nothing and press Save | A note says it will be saved as a custom item; the row says "no price: custom item". |
| 9 | Press **Info** on a Bazaar item and compare with the in-game Bazaar | Instant buy price near *Buy Instantly*; instant sell price near *Sell Instantly*. **Please check this.** If swapped, tell me. |
| 10 | On the lists screen press **Bazaar: Instant buy** | Switches to "Buy order" (highest buy order + 0.1) and back; prices change at once. |
| 11 | Add "Griffin Feather", then a pet, a book, a rune | They get prices. Pets and runes need the auction scan: the status line shows "Updating prices (auctions 12/58)" while it runs. Pets show "(lowest BIN)". |
| 12 | Edit a linked item, change only the quantity | The link and price stay. |
| 13 | Edit an item and retype its name, press Enter | You can pick another item; the entry gets the new link. |
| 14 | Quit, start again | Items with icons and prices return at once, marked "old" when stale. |
| 15 | Internet off, press Refresh prices | A red message that **names the error** (for example "UnknownHostException ..."). It must never say "null". Old prices stay. |
| 16 | If the Bazaar still fails with internet on | Send me the red message **and** the lines in `run/logs/latest.log` that contain "Bazaar refresh failed" (they now include the full error). |
| 17 | Compare a lowest BIN with the in-game Auction House | Near the cheapest Buy It Now. For pets it is the cheapest listing of that type and rarity at **level 1 only and without skin or tier boost**. |
| 18 | Smoothness while "Updating prices" shows | No stutter. |

## C. What I could not verify (please tell me if any step above disagrees)
- **Why the Bazaar failed with "null" for you.** I could not reproduce it (my sandbox cannot reach Hypixel). A likely cause is a network error whose Java exception has no message (the old text printed that as "null"). I changed three things: the message now always names the exception, the HTTP client now uses HTTP/1.1 and retries a request once after a connection error, and saving prices can no longer turn a downloaded answer into a "failed" one. Step 16 tells me whether that was enough.
- **Hypixel response shapes**, **`item_bytes` layout** (`i[0].tag.ExtraAttributes.id`, `Count`), **`bin` in active auctions**, **rate limits**: as before, written from the documentation, not measured.
- **The data layout of pets, books, runes, potions, shards.** I read `petInfo` (a JSON string with `type`, `tier`, `skin`, `heldItem`), `enchantments`, `runes`, `potion`/`potion_level`, `attributes` from `ExtraAttributes`. This is my understanding of the format, not verified. If pets never show a price after a full scan, tell me.
- **Which Bazaar field is which**: as before; the mod warns if most products look reversed.
- **Item icons.** They are the plain Minecraft icon for the item's material (player head for pets, enchanted book for books). Old Minecraft material names are translated to new ones by a list I wrote; unknown ones show paper. Showing Furfsky or other texture-pack looks is planned, not built (ARCHITECTURE.md 7.6).
- **Minecraft 26.2 names used for the first time (a build error is most likely one of these):** `GuiGraphicsExtractor#item(ItemStack, int, int)`, `BuiltInRegistries.ITEM.getValue(Identifier)`, `Button#visible`. Still unverified from before: `Screen#keyPressed(KeyEvent)`, `getFocused()`, `setFocused(...)`.

## D. Unit tests (Phase 3), 101 in total (99 + 2 added in revision 4)
- `ParsersTest` (11), `CatalogServiceTest` (7), `CachedPriceServiceTest` (25), `ListServiceTest` (27), plus the Phase 1 and 2 tests (`JsonFileStoreTest` 10, `GoalSnapshotTest` 5, `AsyncSaverTest` 2).
- New in revision 2: `AuctionItemKeysTest` (10): ordinary id, pet key and catalog entry, tiers never share a key, skinned / tier-boosted / info-less pets skipped, single-enchantment book uses the Bazaar id, multi-enchantment book skipped, runes and potions, unsupported families skipped, a page keeps pet listings under their keys. `ItemNamesTest` (2): names and old-to-new material names. `CatalogServiceTest` +4: discovered items searchable (also "legion 5"), they survive restart and an item-list refresh, typo search, discovered items alone do not count as a downloaded list. `CachedPriceServiceTest` +4: an exception without a message is still described; pets are priced while the Bazaar is down; book, pet and rune keys match what the catalog learns; a Bazaar outage does not start a full scan for ordinary items.
- Mocked JSON only; no live API call. Sandbox result: 99 passed, 0 failed with `javac` and a stand-in runner. A real Gradle run was not possible there (Maven Central blocked), so the real JUnit run is yours (A3). The screens were type-checked only against my own Minecraft stubs.

---

# Phase 2 — Priority Lists Foundation (approved)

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
- **Sidequests (Phase 4, now implemented, see section E above).**
- **Recipes (Phase 5):** output `count` divides the cost correctly; ingredients are aggregated without double counting; cycles terminate; a missing recipe returns "unavailable"; a missing price propagates as UNAVAILABLE.
- **History (Phase 6):** days taken uses calendar dates (created late on day 1, completed early on day 2 is 1 day; same day is 0); a time-zone change does not alter stored dates; recording the same goal twice stores one record; price snapshots do not change when current prices change; deleting an unfinished list records nothing.

# Phase 7 revision 2 — in-game checks
1. Press **K**: the dashboard opens first (no menu). Type `/skyledger`: same.
2. The three buttons (Priority Lists, Sidequests, Goal History) open their screens; Back returns to the dashboard. There is no other way to them.
3. Delete list, Delete sidequest, the X on items, Clear history and the confirm button of their dialogs are **red**; Add/Save/Complete are green.
4. Hover changes a button's colour; greyed buttons look dim and do not click. Tab/Enter still work.
5. Try GUI scale 2, 3 and 4: nothing overlaps or leaves the screen. The crafting-table icon still appears on craftable items.
6. If button faces look wrong or missing, tell me what you see (draw order is unverified).

# Phase 7 revision 3 — theme checks
1. Press K: the game world is visible behind the dashboard, which looks dusty rose on dark ash, not green.
2. Open a list with several items: it should feel calm; the X buttons are dark red until hovered; ticked boxes are sage.
3. Warnings (stale or missing price) are gold; errors and Delete are red; completed goals are sage.
4. Text readable at GUI scale 2, 3, 4. Tell me if the background is too dark/too light (I can change the transparency) and what is still hard to read.

# Phase 7 revision 4 — layout and icon checks
1. Dashboard and Lists fill most of the window width at GUI scale 2 and 3; nothing is cut off at scale 4.
2. Open a list: rows are roomier, long names are not cut, Edit/X scale with the width.
3. New sidequest / New list / Add item forms sit in the middle of the screen, not at the top; resize the window and they stay centred.
4. Icons: vanilla items show their own icon; note which items still show paper, then search `latest.log` for `No vanilla icon for item id` and send me the lines.

# Phase 8 preparation — the jar and the FurfSky test
**Getting a jar you can use without the source code**
1. In the project folder run `./gradlew build`.
2. Take `build/libs/skyledger-<version>.jar` (ignore `...-sources.jar`) and copy it into `.minecraft/mods` of a normal Fabric 26.2 profile, next to Fabric API. Start the game and press K.
3. Check `latest.log` shows SkyLedger starting without errors. Tell me if the jar is missing or has a different name; I have not seen your `build.gradle` output.
**FurfSky test (optional, only after the jar works on its own)**
1. Add the Catharsis mod (26.2 version from Modrinth; it needs Fabric Language Kotlin) and the FurfSky Reborn pack for 26.x; enable the pack.
2. Open a list with linked plain items (for example Hyperion, Terminator). Do the icons show FurfSky textures? Compare with the pack disabled.
3. In the game run `/catharsis dev hand_id` with an item in hand to see what id Catharsis resolves; tell me what it shows.
4. If nothing changes, set `skyblockIconData` to `false` in `config/skyledger/config.json` to compare, and send me the log lines containing `No vanilla icon` and the Catharsis answer.

# Crash fix check
Start the game with the new jar: it must reach the title screen with no `Components not bound yet`. Then press K and open a list with a craftable item; the crafting table icon must still show.

# Phase 8 checklist (everything below needs your machine)
1. `./gradlew build` and `./gradlew test`: both must pass. Send me any error text.
2. Start `./gradlew runClient`: reaches the title screen (crash fix); join a world; K opens the dashboard; `/skyledger` too.
3. Create a list, add a linked item, tick it, complete the list: congratulations screen, goal in history, list gone from Lists.
4. Sidequest: create, add item, promote to a new list and to an existing list, complete one.
5. Prices: Refresh prices on the dashboard; a stale or missing price shows in gold; go offline and refresh: error in red, old prices kept.
6. Recipes: crafting-table button on a craftable item opens the breakdown; credit line visible.
7. GUI scale 2, 3, 4 and a small window: nothing overlaps, forms stay centred.
8. Jar: take `build/libs/skyledger-<version>.jar` (not `-sources`), copy it to the mods folder of a normal Fabric 26.2 profile with Fabric API, start, press K.
9. Optional FurfSky: steps in "Phase 8 preparation" above.
10. Restart the game: lists, sidequests, history and the Bazaar mode are still there.
