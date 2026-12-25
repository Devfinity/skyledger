# SkyLedger

A client-side Fabric mod for **Hypixel SkyBlock** that helps you plan what to buy or craft next and what it costs. It is informational only: it never buys, bids, sends packets to the server or automates anything, and it needs no API key.

## Features

- **Dashboard** (press `K` or type `/skyledger`): overview, active goals, market prices, sidequests, history and the next milestone, all from your own data.
- **Priority lists:** keep ordered lists of items with live Bazaar and lowest-BIN prices, a running coin total, and a congratulations screen when a list is finished.
- **Sidequests:** small one-off goals; promote one into a list or merge it into an existing list.
- **Recipe breakdown:** crafting, forge and NPC shop recipes (from NotEnoughUpdates-REPO) with a craft-versus-buy cost comparison.
- **Goal history:** completed goals stay in history with the prices at the time they were completed.
- Dark, translucent "Obsidian & Dusty Rose" theme that keeps the game visible behind the screens.
- Optional item icons for FurfSky Reborn when Catharsis is installed (config `skyblockIconData`).

## Requirements

- Minecraft 26.2, Fabric Loader 0.19.3 or newer, Java 25
- [Fabric API](https://modrinth.com/mod/fabric-api)
- Optional: Catharsis + FurfSky Reborn for custom icons

## Install

Put the SkyLedger jar and Fabric API in your `mods` folder. Join Hypixel SkyBlock and press `K`.

## Build from source

```bash
./gradlew build
```

The jar is `build/libs/skyledger-<version>.jar` (not the `-sources` jar).

## Data and privacy

- Prices come from Hypixel's public API; recipes come from NotEnoughUpdates-REPO, downloaded at run time and cached in `config/skyledger/`. Nothing is uploaded anywhere.
- Your lists, sidequests and history are stored locally in `config/skyledger/`.

## Licence

MIT, see `LICENSE`. Third-party data notices are in `THIRD_PARTY_NOTICES.md`.

SkyLedger is not affiliated with, endorsed by, or supported by Hypixel, Mojang, NotEnoughUpdates or Moulberry.
