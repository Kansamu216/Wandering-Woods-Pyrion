# Wandering Woods Pyrion · Forge 1.20.1

This directory contains the Forge 1.20.1 porting line for **Wandering Woods Pyrion**.
It is a **technical preview** for the 1.20.1 Forge migration. It is not a complete
port of the mainline mod.

## Current status

The validated preview slice contains the following

- 51 registered items
- 21 registered blocks
- 189 required port resources verified in the built JAR
- 413 registered sound-event keys
- 673 OGG files packaged and checked
- Tank block entity persistence and Forge fluid capability
- Tank menu protocol and a minimal client screen
- Research recipe Forge adapter
- Four safe vanilla recipe migrations
- 18 required Forge GameTests recorded as passing in the latest milestone run

The port currently focuses on registration, resource integrity and small vertical
slices. Mainline world generation, bosses, entities, most machines, full equipment,
custom effects and complete client rendering are still outside this preview.

## Requirements

- Minecraft 1.20.1
- Minecraft Forge 47.4.20
- Java 17 bytecode target
- JDK 25 for the current local ForgeGradle setup

Create, Curios, JEI and Flywheel coordinates are retained as optional compile-time
probes. Their runtime integrations are not claimed as complete in this preview.
NeoForge is not part of this porting line.

## Build and verification

Use the fast incremental check during daily porting work

```text
.\gradlew.bat fastPortingCheck --no-daemon --console=plain "-Dorg.gradle.java.installations.paths=C:\Program Files\Microsoft\jdk-25.0.3.9-hotspot"
```

Run the milestone gate before calling a slice accepted

```text
.\gradlew.bat clean check build runGameTestServer --no-daemon --console=plain "-Dorg.gradle.java.installations.paths=C:\Program Files\Microsoft\jdk-25.0.3.9-hotspot"
```

The current local artifact is written to

```text
build/libs/pyrion-forge-1.20.1-0.1.0-alpha.5-1.20.1.jar
```

## Project layout

- `src/common/java` contains loader-neutral logic
- `src/forge1201/java` contains the Forge 1.20.1 adapter layer
- `src/main/resources` contains port metadata and resources
- `src/gametest/java` contains Forge GameTest sources used by the development build

## Release position

This preview is intended for porting work, integration checks and focused
technical testing. It should not be presented as the finished 1.20.1 release.
The release checklist still requires a clean build, a fresh GameTest run and a
review of the remaining content gaps.

## Licensing

Source code is covered by `LICENSE`.
Original game resources are covered by `LICENSE-ASSETS.md` and `ASSETS.md`.
Third-party material is listed in `THIRD_PARTY_NOTICES.txt`.
