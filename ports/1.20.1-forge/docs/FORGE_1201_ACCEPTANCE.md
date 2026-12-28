# Forge 1.20.1 acceptance record

This record describes the current alpha migration slice as of 2026-12-28. It does not establish complete feature parity with the 1.21.1 mainline.

## Environment

- Windows 11
- Minecraft 1.20.1
- Forge 47.4.20
- JDK 25 for ForgeGradle configuration
- JDK 17 registered for the slimelauncher toolchain
- Java 17 for the standalone Forge 47.4.20 server
- Java 17 bytecode target
- Gradle 9.3.1 from the port wrapper

## Commands

```powershell
# Set JAVA_HOME to JDK 25 before running Gradle.
.\gradlew.bat clean build portingAcceptance runClient -PsmokeClient --no-build-cache --console=plain
.\gradlew.bat optionalApiProbe -PwithOptionalApis verifyPlayerJar runClient -PsmokeClient -PwithJeiRuntime --console=plain
```

## Result

- `Pyrion 1.20.1 porting verification passed`
- `Pyrion 1.20.1 integrated ResearchRecipe verification passed`
- `Pyrion audio coverage: 413/413 event keys`
- `673/673 referenced OGG files in JAR`
- `Pyrion asset integrity passed: 177 items, 172 blocks, 1292 resources`
- `all 221 required tests passed :)`
- `BUILD SUCCESSFUL`

The clean acceptance run covered all 221 `@GameTest` declarations across 64 GameTest source files. The runtime server reported all 221 required tests passing.

The acceptance slice includes boss loot-table resolution, persisted one-shot boss mechanism flags, deterministic boss movement without a generic stroll goal, custom particle dispatch for boss telegraphs and rings, and integrated processing from steel through reinforced driven gear.

## Artifact

The player-facing JAR is generated at

`build/libs/pyrion-forge-1.20.1-0.1.0-alpha.9-1.20.1.jar`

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

SHA-256: `5272FF9074A68D13468EC7C9A1E960ACA47C4359C721FDCEB91D03EC560A48E8`

## Runtime checks on alpha.9

- The isolated Forge client reached the title screen and checked 346 item models. The final log contained no Pyrion model loader, texture or blockstate warnings.
- A Java 17 dedicated server with Forge 47.4.20 and only the remapped artifact created a fresh world on loopback. A grove sill in the Overworld, a research table in Wandering Woods and a tagged Crown Stag all survived a flush, shutdown and restart.
- The optional API task compiled all four probes, checked eight compatibility classes and excluded the probe bytecode from the player JAR.
- Coverage includes progression data, the grove frame, five challenge sites, individual and paired boss kills, forging, tree growth, harvest and machine connectivity. Manual combat feel, multiplayer balance and third-party mods beyond JEI remain outside these runs.

- The installed JEI 15.75.0.244 client with Mezz Config 0.7.1 entered a fresh survival world. All six categories returned recipes through JEI's runtime lookup.
- On the standalone server, one crystal produced 250 mB in an adjacent tank. The same fluid ID and amount persisted after restart.
- A copy of the alpha.8 fixture opened with the alpha.9 JAR. The sill, research table, tagged stag and all five seals remained accessible. This covers the tested fixture only.
- The workshop tests supply upstream ingredients. They verify production, consumption and equipment state. A continuous empty-inventory playthrough remains outstanding.

## Survival and world checks

The standalone server generated all five seals in fresh Wandering Woods chunks. The test force-loaded the chunks, queried the blocks, saved and restarted, then repeated the checks without placing any seals.

| Challenge | Seal XYZ | Block |
| --- | --- | --- |
| Crown Stag | -104, 82, 232 | crown_stone |
| Forge Golem | -104, -38, 246 | forge_seal |
| Guardian | 23, 18, 902 | lossa_cache |
| Rift Eel | -38, -33, 990 | lossa_cache |
| Duet | -81, 38, 891 | lossa_cache |

The new region sampler and routes affect newly generated chunks. Use a fresh test save. Existing chunks are deliberately left intact. The tests also cover 13 equipment bases, material consumption, upgrade and repair state, the assembly menu, five-region sampling and the illustrated guide.
