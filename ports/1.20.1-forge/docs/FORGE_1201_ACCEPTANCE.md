# Forge 1.20.1 acceptance record

This record describes the current alpha migration slice as of 2026-12-27. It does not establish complete feature parity with the 1.21.1 mainline.

## Environment

- Windows 11
- Minecraft 1.20.1
- Forge 47.4.20
- JDK 25 for ForgeGradle configuration
- JDK 17 registered for the slimelauncher toolchain
- JDK 25 process JVM for the current Forge GameTest task
- Java 17 bytecode target
- Gradle 9.3.1 from the port wrapper

## Commands

```powershell
# Set JAVA_HOME to JDK 25 before running Gradle.
.\gradlew.bat clean portingAcceptance runClient -PsmokeClient --no-daemon --console=plain
```

## Result

- `Pyrion 1.20.1 porting verification passed`
- `Pyrion 1.20.1 integrated ResearchRecipe verification passed`
- `Pyrion audio coverage: 413/413 event keys`
- `673/673 referenced OGG files in JAR`
- `Pyrion asset integrity passed: 177 items, 172 blocks, 1292 resources`
- `all 134 required tests passed :)`
- `BUILD SUCCESSFUL`

The clean acceptance run covered all 134 `@GameTest` declarations across 43 GameTest source files. The runtime server reported all 134 required tests passing.

The acceptance slice includes boss loot-table resolution, persisted one-shot boss mechanism flags, deterministic boss movement without a generic stroll goal, custom particle dispatch for boss telegraphs and rings, and four additional workshop-machine GameTests.

## Artifact

The player-facing JAR is generated at

`build/libs/pyrion-forge-1.20.1-0.1.0-alpha.8-1.20.1.jar`

The JAR excludes development GameTest and verification classes, and excludes
the isolated `porting_disabled` worldgen data. The active definition for
`pyrion:wandering_woods` is included and was loaded by the GameTest server.

## Boundary

This record proves the current migration milestone. It does not prove complete
feature parity with the 1.21.1 mainline. The current boundary is maintained in
`PORTING_GAP_REPORT.md`.

## Next-stage command

Run the clean acceptance gate after the next implementation slice.

```powershell
.\gradlew.bat clean portingAcceptance --no-daemon --console=plain
```

SHA-256: `DB93326F137BF381DD1BE0D2C087A6B4B257E05CBF6517C5A5CD7DC2C7F7CDD2`

## Runtime checks on alpha.8

- The isolated Forge client reached the title screen and checked 346 item models. The final log contained no Pyrion model loader, texture or blockstate warnings.
- A Java 17 dedicated server with Forge 47.4.20 and only the remapped artifact created a fresh world on loopback. A grove sill in the Overworld, a research table in Wandering Woods and a tagged Crown Stag all survived a flush, shutdown and restart.
- The optional API task compiled all four probes, checked eight compatibility classes and excluded the probe bytecode from the player JAR.
- Coverage includes progression data, the grove frame, five challenge sites, individual and paired boss kills, forging, tree growth, harvest and machine connectivity. Manual combat feel, multiplayer balance and installed third-party mods remain outside these runs.
