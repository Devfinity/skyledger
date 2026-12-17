# PROJECT_STATE.md — SkyLedger

## Current phase
**Phase 1 — Mod Foundation: delivered, awaiting your build and test.** Phase 2 has not started and will not start until you approve Phase 1.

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

## Verification level (Phase 1)
| Level | Status |
|---|---|
| Code reviewed (by me) | Yes |
| `JsonFileStore` and `SkyLedgerConfig` compiled and exercised | Yes, in my sandbox with JDK 21, Gson 2.13.1 and a minimal stand-in for JUnit: 10 of 10 test cases pass. This is not Java 25, not Gradle and not the real JUnit. |
| Everything that uses Minecraft or Fabric classes (`SkyLedgerClient`, `SkyLedgerApp`, `MainMenuScreen`, `MenuEntry`) | Compiled as part of your successful build. (Earlier note: not compilable in my sandbox.) My sandbox cannot reach the Fabric, Maven, Gradle or Mojang servers. Class and method names come from Fabric's 26.2 documentation summaries; some import paths were not shown there (see TESTING.md, "Unverified imports"). |
| Gradle build (`./gradlew build`) executed | **Yes, by you on 2026-12-17: successful** (after two fixes: Gradle 9.7.0 for Loom 1.18.4, and the `processResources` block). This also compiled every Minecraft/Fabric class. |
| Minecraft launch verified | **No** |
| Tested by you | **No** |

## Pending
- Your build and in-game test of Phase 1, and your approval before Phase 2.
- Confirmation that JDK 25 is installed (not yet answered) and which IDE you use. I assumed VS Code from your earlier notes.
- Decide the mod's license before any public release (`fabric.mod.json` says All-Rights-Reserved for now).

## Known limitations / risks
- Toolchain pins are provisional (ARCHITECTURE.md section 2). Loom 1.18.4 and Fabric API 0.161.2+26.2 might not resolve; fallbacks are documented.
- Unknown JSON fields are dropped when a config is re-saved (Phase 1 store limitation, ARCHITECTURE.md section 5).
- Hypixel API response shapes and whether Hypixel accepts a 26.2 client are still unverified.

## Known bugs
None reported. None can be reported before your first build.