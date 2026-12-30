# Wandering Woods: Pyrion

An exploration, workshop, and boss-adventure mod for Minecraft 1.21.1.

Build a workshop, research Pyrion Steel, explore five regions, defeat five
bosses, and bring new materials back to expand your equipment and machines.

## Download

First public playtest: **0.1.0-alpha.6**

- [GitHub Release](https://github.com/Kansamu216/Wandering-Woods-Pyrion/releases/tag/v0.1.0-alpha.6)
- One mod JAR with compressed audio included
- A fresh world is recommended for new terrain and landmarks

## Installation

Required:

- Minecraft Java 1.21.1
- Java 21 and NeoForge 21.1.268
- Curios API 9.6.1 to 9.x for Minecraft 1.21.1

Optional:

- **Create** for workshop integration and Ponder scenes
- **JEI** for recipe lookup
- **Iris + Sodium** for shaders and client performance testing
- **Pyrion Combat** for rolls, dodges, precise guards, counters, and weapon arts

Create supplies its own Flywheel integration. Do not install a second Flywheel
copy when using Create. Pyrion Kinetics is a separate client-side compatibility
mod for Flywheel and Iris shader setups.

Pyrion Combat is optional and does not require Create, Flywheel, Kinetics,
Curios, or JEI.

## Content

- Workshop progression, research, Pyrion Steel, driven equipment, and Crimson Steel upgrades
- Five regions with distinct terrain, resources, and travel routes
- Five boss encounters with readable attacks, shields, and mechanic breaks
- Pixel-styled effects and Create-compatible workshop rendering

## Build

The alpha.6 playtest is a binary release. The public source here builds the
alpha.5 baseline. Use the release JAR above to play alpha.6.

Use Java 21 and the Gradle Wrapper. Install the matching [Pyrion Engine](https://github.com/Kansamu216/Pyrion-Engine) build first. See [build instructions](RELEASING.md).

```powershell
.\gradlew.bat clean build
.\gradlew.bat runGameTestServer
node tools/alpha-audit.cjs
node tools/boss/verify.cjs
node tools/worldgen/verify.cjs --create
```

The playable JAR is written to `build/libs`.

## License

- Code: [MIT](LICENSE)
- Original game assets: [CC BY 4.0](LICENSE-ASSETS.md)
- Asset credits: [ASSETS.md](ASSETS.md)
- Third-party notices: [THIRD_PARTY_NOTICES.txt](THIRD_PARTY_NOTICES.txt)

[中文安装说明与试玩下载](https://github.com/Kansamu216/Wandering-Woods-Pyrion/releases/tag/v0.1.0-alpha.6)
