# Forge 1.20.1 port build report

Status snapshot: 2026-12-28

## Release position

The current workspace is a runnable, test-validated alpha build of the Minecraft 1.20.1 Forge port. It is suitable for a controlled playtest. It is not a complete migration of the 1.21.1 mainline.

## Workspace

- Port path `ports/1.20.1-forge`
- Reference project `repository root`
- Minecraft 1.20.1
- Forge 47.4.20
- Java class-file target 17
- ForgeGradle configuration JDK 25
- Forge 1.20.1 `slimelauncher` toolchain JDK 17

## Validated milestone

| Area | Current result |
| --- | --- |
| Registered item identifiers | 177 |
| Verified block identifiers | 172 |
| Verified port resources | 1,292 |
| Sound-event keys | 413 of 413 |
| Packaged OGG files | 673 of 673 |
| Packaged audio bytes | 13,684,384 |
| Player-facing JAR bytes | 16,974,803 |
| Forge GameTests | 221 of 221 required tests in the latest clean acceptance run, across 64 source files |
| Build gate | BUILD SUCCESSFUL |

Implemented slices include the Research runtime, data-driven forging recipe adapter, migrated vanilla recipes, Tank capability and menu, the five workshop machine registrations, accepted-fluid pipe transfer, shared workshop processing and menu code, Brew Pot interaction and capabilities, equipment growth state, alchemy and basic entity or boss behavior. Brew Pot includes server-authoritative water-backed processing, player insertion and output extraction, Forge item and fluid capabilities, block removal drops and NBT persistence.

## Build output

    build\libs\pyrion-forge-1.20.1-0.1.0-alpha.9-1.20.1.jar

SHA-256 for the final alpha.9 artifact

    5272FF9074A68D13468EC7C9A1E960ACA47C4359C721FDCEB91D03EC560A48E8

The player-facing JAR excludes development GameTest and verification classes, disabled worldgen data, legacy singular recipe and loot-table directories, NeoForge biome modifiers and inactive structure test data.

## Verification commands

Light static verification

    .\gradlew.bat fastPortingCheck --no-daemon --console=plain

Optional dependency probe

    .\gradlew.bat optionalApiProbe -PwithOptionalApis --no-daemon --console=plain

Full acceptance gate

    .\gradlew.bat portingAcceptance --no-daemon --console=plain

Next-stage clean acceptance

    .\gradlew.bat clean portingAcceptance --no-daemon --console=plain

The full acceptance task runs the static checks and Forge GameTest server. The explicit clean command validates a fresh build directory.

## Known limitations

- The active custom dimension and woodland worldgen registries cover a migrated slice. The full terrain generator, vegetation set and region-specific content remain incomplete
- The machine classes are verified vertical slices. Full mainline machine semantics, multiblock behavior, automation graph and progression remain incomplete
- Mainline behavior parity is incomplete for plants, blocks, bosses, effects and progression
- Full client model animation, boss presentation, shaders, Ponder scenes and animated machine rendering are not migrated
- Create, Flywheel and Curios runtime adapters are incomplete. JEI covers six workshop categories
- Optional-dependency matrix coverage is not complete
- The latest 221 of 221 required GameTest result validates the recorded milestone. No GameTest result can be used to claim complete port parity
- The milestone also includes six resolved boss loot tables, persistent boss mechanism flags, custom boss particle dispatch, and four additional kiln contract tests

These boundaries are tracked in `PORTING_GAP_REPORT.md`.

## Release checklist

Run the clean acceptance gate from a clean checkout, recalculate the JAR
SHA-256 value, and publish the player-facing JAR together with the acceptance
record. The exact commands are maintained in `docs/CI_AND_RELEASE.md`.

## Licensing files

The port root includes the code license, original asset license, asset index, third-party notices and template license. These files must remain with source distributions and release archives.
