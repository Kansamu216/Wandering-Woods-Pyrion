# Wandering Woods: Pyrion

An exploration, workshop, and boss-adventure mod for Minecraft 1.21.1.

Build a workshop, research Pyrion Steel, explore five regions, defeat five
bosses, and bring new materials back to expand your equipment and machines.

## Download

Current prerelease: **0.1.0-alpha.5**

- [GitHub Release](https://github.com/Kansamu216/Wandering-Woods-Pyrion/releases/tag/v0.1.0-alpha.5)
- One mod JAR with compressed audio included
- A fresh world is recommended for new terrain and landmarks

## Installation

Required:

- Minecraft Java 1.21.1
- NeoForge 21.1.268 or a compatible 21.1.x build
- Curios API 9.6.1 or newer for Minecraft 1.21.1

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

Use Java 21 and the Gradle Wrapper.

```powershell
.\gradlew.bat clean build
.\gradlew.bat runGameTestServer
node tools/alpha-audit.cjs
node tools/boss/verify.cjs
node tools/worldgen/verify.cjs --create
```

The playable JAR is written to `build/libs`.

## Forge 1.20.1 playtest

[Forge alpha.9](ports/1.20.1-forge) targets Minecraft 1.20.1, Forge 47.4.20
and Java 17. Use a fresh world. Install the remapped JAR from `build/libs`.
This line includes woodland travel, five challenge sites, workshop processing
and research. JEI adds six optional workshop recipe categories. The mainline add-ons above target Minecraft 1.21.1.

- [Build and test](ports/1.20.1-forge/docs/CI_AND_RELEASE.md)
- [Test results](ports/1.20.1-forge/docs/FORGE_1201_ACCEPTANCE.md)
- [Known differences from the mainline](ports/1.20.1-forge/PORTING_GAP_REPORT.md)

## License

- Code: [MIT](LICENSE)
- Original game assets: [CC BY 4.0](LICENSE-ASSETS.md)
- Asset credits: [ASSETS.md](ASSETS.md)
- Third-party notices: [THIRD_PARTY_NOTICES.txt](THIRD_PARTY_NOTICES.txt)

中文说明请参阅 [README.zh-CN.md](README.zh-CN.md)。
