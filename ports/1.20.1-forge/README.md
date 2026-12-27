# Wandering Woods Pyrion · Forge 1.20.1

This directory contains the Forge 1.20.1 migration line for **Wandering Woods: Pyrion**.

The port is a runnable migration milestone for local playtest and integration work. It does not yet provide full parity with the 1.21.1 mainline.

## Validated milestone

- Minecraft 1.20.1
- Forge 47.4.20
- 169 registered item identifiers
- 171 verified block identifiers in the built JAR
- 1,280 verified port resources in the built JAR
- 413 registered sound-event keys
- 673 referenced OGG files packaged and checked
- Research recipe adapter and migrated vanilla recipes
- Tank capability and menu slice
- Kiln, steel furnace, forging table, assembly table and Brew Pot processing slices
- Brew Pot player interaction, water handling, Forge item/fluid capabilities and NBT persistence
- Equipment, alchemy and basic entity or boss vertical slices
- 33 required Forge GameTests passing in the isolated 1.20.1 validation worktree

## Known scope limits

The pyrion:wandering_woods dimension now has an active vanilla-overworld fallback with the registered woodland biome source and a simplified Highwood biome with native ore placement. Custom terrain noise, vegetation, structures and remaining region data remain isolated under src/main/resources/data/pyrion/porting_disabled/ until their Forge codecs and registries are migrated.

Boss entities currently use the Forge port's basic renderer path. Full mainline model animation, particles, custom rendering, Ponder scenes and optional Create, Curios, JEI and Flywheel runtime adapters still need separate migration work.

NeoForge is not part of this porting line. The supported compatibility target here is Forge 1.20.1.

## Requirements

- Minecraft 1.20.1
- Minecraft Forge 47.4.20 or a compatible 47.x Forge build
- Java 17 bytecode runtime
- JDK 25 for the current local ForgeGradle toolchain

Create, Curios, JEI and Flywheel are optional compile-time probes. The port starts without them.

## Install

1. Install Minecraft Forge 1.20.1.
2. Download the Forge JAR from the project's GitHub Releases page.
3. Put the JAR in `.minecraft/mods`.
4. Start the Forge 1.20.1 profile and create a fresh test world.

Create and Curios are optional for this milestone. JEI and Flywheel are not required.

## Build and verification

Fast incremental check

    .\gradlew.bat fastPortingCheck --no-daemon --console=plain "-Dorg.gradle.java.installations.paths=C:\Program Files\Microsoft\jdk-25.0.3.9-hotspot"

Milestone acceptance gate

    .\gradlew.bat clean check build runGameTestServer --no-daemon --console=plain "-Dorg.gradle.java.installations.paths=C:\Program Files\Microsoft\jdk-25.0.3.9-hotspot"

The shorter acceptance task is `portingAcceptance`. It runs the verification tasks and the Forge GameTest server.

The player-facing artifact is written to

    build/libs/pyrion-forge-1.20.1-0.1.0-alpha.5-1.20.1.jar

## Project layout

- src/common/java contains loader-neutral logic
- src/forge1201/java contains the Forge adapter layer
- src/main/resources contains Forge metadata and migrated resources
- src/gametest/java contains development acceptance tests
- docs/ contains migration notes and compatibility audits

## Licensing

Source code is covered by LICENSE.
Original game resources are covered by LICENSE-ASSETS.md and ASSETS.md.
Third-party material is listed in THIRD_PARTY_NOTICES.txt.
