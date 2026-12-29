# <img src="docs/icon.png" width="40" align="top" alt=""> Kill Feed

![Powered by OneConfig](https://polyfrost.org/media/branding/badges/badge_1.svg)

# AI Disclosure
This mod was made with AI assistance, feel free to pr to clean up the code^^

# What this Mod is

A kill feed HUD for Hypixel on 1.8.9 (Ornithe / Fabric). It reads kill messages from chat and shows recent kills, final kills and deaths in a OneConfig HUD element, with names in their team colors and your own kills highlighted.

![Kill Feed in game](docs/screenshot.png)

# Features

- Works with the standard Hypixel kill messages (Bed Wars, SkyWars, Duels, ...) and The Pit's `KILL!` / `DEATH!` messages
- Uses the Hypixel Mod API to know which game you're in, so it reads the right message formats and stays quiet in lobbies
- The Pit's kill streaks (`STREAK! of 160 kills by ...`) and megastreaks (OVERDRIVE, BEASTMODE, ...), with a smallest streak to show
- **FINAL** tag on final kills, and an option to show only final kills
- Clears itself when you change worlds
- Settings for how many kills to show, how long they stay, newest on top or bottom, separator, alignment and highlight color

# Requirements

- Minecraft 1.8.9 with [Ornithe](https://ornithemc.net/) (Fabric Loader and OSL)
- [OneConfig](https://github.com/Polyfrost/OneConfig)
- Fabric Language Kotlin

# Usage

Add the **Kill Feed** HUD in OneConfig's HUD editor. `/killfeed` opens the settings, `/killfeed clear` empties the feed.

# Building

Needs Java 25 for Gradle.

```
./gradlew build        # builds the jar and runs the parser tests
./gradlew runSelfTest  # starts the dev game, checks the feed in a test world and saves a screenshot
```
