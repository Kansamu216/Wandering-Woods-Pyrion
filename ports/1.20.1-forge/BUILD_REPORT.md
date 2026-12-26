# Forge 1.20.1 port build report

## Release position

The current workspace is a **technical preview** of the Minecraft 1.20.1 Forge
port. It is not a complete migration of Wandering Woods Pyrion and must not be
labelled as a finished release.

## Workspace

- Port path `C:\Users\26703\Documents\Codex\2026-12-20\new-chat-3\ports\1.20.1-forge-porting`
- Reference project `D:\Minecraft-1.21.1-Mod`
- Minecraft `1.20.1`
- Forge `47.4.20`
- Java class-file target `17`
- Current local ForgeGradle runtime `JDK 25`
- No GitHub push was performed in this pass

## Validated preview slice

| Area | Current result |
| --- | --- |
| Registered items | 51 |
| Registered blocks | 21 |
| Required port resources | 189, verified in the built JAR |
| Sound-event keys | 413 of 413 registered |
| Packaged OGG files | 673 of 673 present |
| Packaged audio bytes | 13,684,384 |
| Forge GameTest milestone | 18 required tests recorded as passing |
| Tank block entity | Registration, placement, NBT persistence and drops |
| Tank fluid capability | Forge fluid handler, simulation, execution, capacity and NBT restore |
| Tank menu | Menu type, server opening path, position validation and minimal client screen |
| Research recipes | Forge recipe type and serializer adapter |
| Vanilla recipes | Four migrated recipes with load and result checks |

The resource count is the required resource set for the current port slice. It is
not a claim that all mainline resources have been migrated.

## Build output

```text
build\libs\pyrion-forge-1.20.1-0.1.0-alpha.5-1.20.1.jar
```

The latest local artifact recorded for this workspace has SHA-256

```text
1E1C5E5AE2524B0E5C473C89BAA59CDFFB7721343DE4DC66DC82A08C6546BD52
```

Build reports are generated under `build/reports`. The audio report confirms
both the 413 event keys and the 673 referenced OGG files.

## Verification commands

Daily incremental verification uses

```text
.\gradlew.bat fastPortingCheck --no-daemon --console=plain "-Dorg.gradle.java.installations.paths=C:\Program Files\Microsoft\jdk-25.0.3.9-hotspot"
```

The milestone command is

```text
.\gradlew.bat clean check build runGameTestServer --no-daemon --console=plain "-Dorg.gradle.java.installations.paths=C:\Program Files\Microsoft\jdk-25.0.3.9-hotspot"
```

The fast check covers compilation, porting verification, Research recipe
verification, resource integrity and audio coverage. The full command remains
required before a release candidate because it launches the Forge GameTest
server.

## Known limitations

The following systems remain outside the completed preview slice

- Full item, block, equipment and workshop registration
- Most machines and their processing logic
- World generation, structures, biomes and progression data
- Bosses, entities, AI and combat content
- Particles, custom effects and complete client rendering
- Full Create, Flywheel, Curios and JEI runtime integrations
- Optional-dependency startup coverage in both installed and absent states
- A clean-environment release build and final acceptance run after the latest edits

## Warnings

ForgeGradle reports legacy Forge tooling warnings in this environment, including
the missing Renamer Gradle notice and JDK 25 compatibility diagnostics. They did
not block the recorded preview build. They should be reviewed again during the
final release validation.

## Licensing files

The port root now includes the project code license, original asset license,
asset index, third-party notices and template license. These files must remain
with source distributions and release archives.

