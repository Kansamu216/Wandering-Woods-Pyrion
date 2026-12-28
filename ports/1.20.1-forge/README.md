# Wandering Woods: Pyrion · Forge 1.20.1

**Alpha.9** brings the workshop, five regions and five boss encounters to Forge. The 18-page journal covers the gate, steelmaking and trial sites.

## Play

Use Minecraft 1.20.1, **Forge 47.4.20** and **Java 17**. Put the single remapped JAR from `build/libs` in `mods`. Back up saves first. New terrain and resources appear in fresh chunks. The 1.21.1 add-ons belong to the NeoForge line.

JEI is optional. With JEI 15.75.0.244 and Mezz Config 0.7.1 installed, search for hammering, melting, steelmaking, forging, assembly and brewing recipes. Create, Flywheel and Curios still have limited integration.

## Build

Run from this directory with JDK 25 for Gradle and JDK 17 available to the toolchain.

```powershell
.\gradlew.bat clean build portingAcceptance
```

The output is `build/libs/pyrion-forge-1.20.1-0.1.0-alpha.9-1.20.1.jar`. Keep the development JAR in `build/dev-libs` out of your game.

## Verification

221 required Forge GameTests passed. The standalone server retained workshop fluid and trial sites after restart. Full terrain, animations, automation and multiplayer balance still need work.

[Acceptance results](docs/FORGE_1201_ACCEPTANCE.md) · [Build instructions](docs/CI_AND_RELEASE.md) · [Known gaps](PORTING_GAP_REPORT.md)

## Licensing

[MIT code](../../LICENSE) · [CC BY 4.0 assets](../../LICENSE-ASSETS.md) · [Credits](../../ASSETS.md) · [Third-party notices](../../THIRD_PARTY_NOTICES.txt)
