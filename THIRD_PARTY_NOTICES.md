# THIRD_PARTY_NOTICES.md — SkyLedger

SkyLedger's own code is under the MIT licence (see `LICENSE`). It uses data from one third-party project. This file says exactly what, how, and under which licence.

## NotEnoughUpdates-REPO

- Project: NotEnoughUpdates-REPO, the item data repository of the NotEnoughUpdates mod
  (https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO)
- Licence: MIT. Copyright (c) 2020 Moulberry. The full licence text is below.
- SkyLedger is not affiliated with, endorsed by, or supported by NotEnoughUpdates, Moulberry, or Hypixel.

### What SkyLedger takes from it

From each file in the repository's `items/` folder, and only these parts:

1. **Crafting recipes** (`recipe` object and `recipes` entries of type `crafting`): the ingredients, their amounts, and the number of items one craft makes.
2. **Forge recipes** (`recipes` entries of type `forge`): the ingredients, their amounts, the number of items made, and the time in seconds.
3. **NPC shop lines** (`recipes` entries of type `npc_shop`): only lines whose cost is coins alone: the item sold, how many come per purchase, the coin price, and the NPC's display name.
4. **Display names** of items that have a recipe (colour codes removed).

Everything else in the repository (item descriptions, textures, stats, trades, drops, other recipe kinds and so on) is ignored.

### How it is used

- **Downloaded at run time, not bundled.** The mod downloads the repository archive from GitHub on a background thread when you first use the recipe screen, and again when the data is older than 7 days. No NEU data is inside the mod's jar.
- **Cached locally.** The parts listed above are saved on your computer in `config/skyledger/recipes.json`. The file contains a `source` note naming NotEnoughUpdates-REPO and this licence. It is never sent anywhere.
- **Read only.** The data is used to show recipes, craft costs and NPC prices. SkyLedger never changes or uploads it.
- **Test data.** The folder `src/test/resources/neu/` holds 11 unchanged item files copied from the repository (fetched 2026-12-19 and 2026-12-20) that are used only by the automated tests. They are in the source repository only, not in the mod jar. They keep the notice in `src/test/resources/neu/README.txt`.

### Licence text (as published by the project)

MIT License

Copyright (c) 2020 Moulberry

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.

### Note

The MIT licence covers the repository's files. The game content they describe belongs to Hypixel. This is not legal advice.

## Hypixel public API

Prices and the item list come from Hypixel's public SkyBlock API (no API key). It is a service, not a bundled work, and is used under Hypixel's API terms.
