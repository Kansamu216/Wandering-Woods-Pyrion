# Forge 1.20.1 port build report

## Release position

The current workspace is a runnable, test-validated alpha build of the Minecraft 1.20.1 Forge port. It is suitable for a controlled playtest. It is not a complete migration of the 1.21.1 mainline.

## Workspace

- Port path D:\Minecraft-1.21.1-Mod\ports\1.20.1-forge
- Reference project D:\Minecraft-1.21.1-Mod
- Minecraft 1.20.1
- Forge 47.4.20
- Java class-file target 17
- ForgeGradle configuration JDK 25
- Forge 1.20.1 `slimelauncher` toolchain JDK 17

## Validated milestone

| Area | Current result |
| --- | --- |
| Registered item identifiers | 171 |
| Verified block identifiers | 172 |
| Verified port resources | 1,286 |
| Sound-event keys | 413 of 413 |
| Packaged OGG files | 673 of 673 |
| Packaged audio bytes | 13,684,384 |
| Forge GameTests | 51 of 51 |
| Build gate | BUILD SUCCESSFUL |

Implemented slices include the Research recipe adapter, migrated vanilla recipes, tank capability and menu, kiln, steel furnace, forging table, assembly table, Brew Pot, equipment, alchemy and basic entity or boss behavior. Brew Pot includes server-authoritative water-backed processing, player insertion and output extraction, Forge item/fluid capabilities, block removal drops and NBT persistence.

## Build output

    build\libs\pyrion-forge-1.20.1-0.1.0-alpha.5-1.20.1.jar

SHA-256 for the latest local artifact

    F5A4432DB0760B5832151046B2EDD742F6C0B5F028475624546CC111994EC7F6

The player-facing JAR excludes development GameTest and verification classes, disabled worldgen data, legacy singular recipe and loot-table directories, NeoForge biome modifiers and inactive structure test data.

## Verification commands

Daily incremental verification

    .\gradlew.bat compileJava --no-daemon --console=plain
    .\gradlew.bat verifyPortingAssets --no-daemon --console=plain
    .\gradlew.bat verifyAudioCoverage --no-daemon --console=plain

Optional dependency probe

    .\gradlew.bat optionalApiProbe -PwithOptionalApis --no-daemon --console=plain

Complete acceptance gate

    .\gradlew.bat portingAcceptance --no-daemon --console=plain

The acceptance task runs the static checks and Forge GameTest server. The explicit clean command remains useful when validating a fresh build directory.

## Known limitations

- The custom dimension and current woodland worldgen registries are active. Further terrain tuning and region-specific content remain
- Mainline behavior parity is incomplete for machines, plants, bosses, effects and progression
- Full client model animation, particles, shaders, Ponder scenes and animated machine rendering are not migrated
- Create, Flywheel, Curios and JEI runtime adapters are not complete
- Optional-dependency matrix coverage is not complete

These boundaries are tracked in PORTING_GAP_REPORT.md.

## GitHub Actions

`.github/workflows/forge-1.20.1.yml` runs compile, resource integrity, audio
integrity, optional API probes and the complete Forge GameTest acceptance gate
on a clean checkout with JDK 25 for ForgeGradle and JDK 17 registered for the
`slimelauncher` toolchain. Tags matching `forge-1.20.1-v*` are handled by
`.github/workflows/forge-1.20.1-release.yml`, which reruns acceptance and
publishes the player-facing JAR with `SHA256SUMS.txt`.

## Licensing files

The port root includes the code license, original asset license, asset index, third-party notices and template license. These files must remain with source distributions and release archives.
