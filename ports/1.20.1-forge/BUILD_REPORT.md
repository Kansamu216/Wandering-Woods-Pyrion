# Forge 1.20.1 port build report

## Release position

The current workspace is a runnable, test-validated alpha build of the Minecraft 1.20.1 Forge port. It is suitable for a controlled playtest. It is not a complete migration of the 1.21.1 mainline.

## Workspace

- Port path D:\Minecraft-1.21.1-Mod\ports\1.20.1-forge
- Reference project D:\Minecraft-1.21.1-Mod
- Minecraft 1.20.1
- Forge 47.4.20
- Java class-file target 17
- Current local ForgeGradle runtime JDK 25

## Validated milestone

| Area | Current result |
| --- | --- |
| Registered item identifiers | 169 |
| Verified block identifiers | 171 |
| Verified port resources | 1,280 |
| Sound-event keys | 413 of 413 |
| Packaged OGG files | 673 of 673 |
| Packaged audio bytes | 13,684,384 |
| Forge GameTests | 41 of 41 |
| Build gate | BUILD SUCCESSFUL |

Implemented slices include the Research recipe adapter, migrated vanilla recipes, tank capability and menu, kiln, steel furnace, forging table, assembly table, Brew Pot, equipment, alchemy and basic entity or boss behavior. Brew Pot includes server-authoritative water-backed processing, player insertion and output extraction, Forge item/fluid capabilities, block removal drops and NBT persistence.

## Build output

    build\libs\pyrion-forge-1.20.1-0.1.0-alpha.5-1.20.1.jar

SHA-256 for the latest local artifact

    A9CA5701F8BD9FB8C4B55CEC10C47177ED8330BC6A9F660577ED683BBFF94C71

The player-facing JAR excludes development GameTest and verification classes, disabled worldgen data, legacy singular recipe and loot-table directories, NeoForge biome modifiers and inactive structure test data.

## Verification commands

Daily incremental verification

    .\gradlew.bat fastPortingCheck --no-daemon --console=plain "-Dorg.gradle.java.installations.paths=C:\Program Files\Microsoft\jdk-25.0.3.9-hotspot"

Complete acceptance gate

    .\gradlew.bat portingAcceptance --no-daemon --console=plain "-Dorg.gradle.java.installations.paths=C:\Program Files\Microsoft\jdk-25.0.3.9-hotspot"

The acceptance task runs the static checks and Forge GameTest server. The explicit clean command remains useful when validating a fresh build directory.

## Known limitations

- The custom dimension and current woodland worldgen registries are active. Further terrain tuning and region-specific content remain
- Mainline behavior parity is incomplete for machines, plants, bosses, effects and progression
- Full client model animation, particles, shaders, Ponder scenes and animated machine rendering are not migrated
- Create, Flywheel, Curios and JEI runtime adapters are not complete
- Optional-dependency matrix coverage is not complete

These boundaries are tracked in PORTING_GAP_REPORT.md.

## Licensing files

The port root includes the code license, original asset license, asset index, third-party notices and template license. These files must remain with source distributions and release archives.
