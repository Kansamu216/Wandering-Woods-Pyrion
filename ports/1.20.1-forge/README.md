# Wandering Woods Pyrion · Forge 1.20.1

This directory contains the Forge 1.20.1 playtest line for **Wandering Woods: Pyrion**.

As of 2026-12-28, the port is a validated alpha build for local playtesting and integration work. The latest clean acceptance record reports 151 / 151 required GameTests passing across 47 source files. This result establishes the validated alpha slice and does not establish complete 1.21.1 feature parity. Remaining gaps are tracked in `PORTING_GAP_REPORT.md`.

## Playtesting

Use Java 17 and Forge 47.4.20. Place only the remapped mod JAR from `build/libs` in `mods`. Start a fresh world to generate the five trial approaches. The 16-page journal covers the gate, regions, trial seals and workshop. Existing chunks do not receive a terrain rewrite.

## Validated milestone

- Minecraft 1.20.1
- Forge 47.4.20
- 177 registered item identifiers
- 172 verified block identifiers in the built JAR
- 1,292 verified port resources in the built JAR
- 413 registered sound-event keys
- 673 referenced OGG files packaged and checked
- Research runtime and current forging recipe adapters with migrated vanilla recipes
- Tank capability, persistence, menu and screen slice
- Kiln, steel furnace, forging table, assembly table and Brew Pot registration and processing slices
- Brew Pot player interaction, water handling, Forge item and fluid capabilities and NBT persistence
- Pyrion pipe block entity with accepted-fluid transfer and NBT persistence
- Equipment, alchemy and basic entity or boss vertical slices
- 151 required Forge GameTests passing in the latest clean acceptance record across 47 GameTest source files
- six registered boss loot tables resolving in runtime GameTest
- Forge kinetic workshop slice with hand crank, water wheel, drive shaft, gearbox and sail hub state propagation
- Research table menu and journal screen bindings
- Boss client state synchronization, model routing and renderer contracts
- Runtime-safe optional compatibility probes for Create, Flywheel, Curios and JEI
- boss mechanism flags persisted through entity NBT
- boss telegraphs routed through the Forge custom particle registry
- Active `pyrion:wandering_woods` dimension with woodland biome transitions
- Active biome, feature, noise, structure and structure-set registry slice
- Forge client entity, machine, particle, screen and block-entity renderer registrations for the current slice

## Known scope limits

The active `pyrion:wandering_woods` dimension uses the registered woodland biome source, playable surface generation, regional biome transitions, native ore placement and the migrated worldgen registry slice. The full mainline terrain, vegetation and region content remain incomplete.

The port uses Forge-side entity, machine, particle, screen and block-entity renderer registrations. Full mainline model animation, boss presentation, Ponder scenes, complete machine visuals and optional Create, Curios, JEI and Flywheel runtime adapters remain follow-up work.

The current machine and recipe code provides tested vertical slices. It does not represent complete mainline behavior or a complete progression loop.

NeoForge is not part of this porting line. The supported compatibility target here is Forge 1.20.1.

## Requirements

- Minecraft 1.20.1
- Minecraft Forge 47.4.20 or a compatible 47.x Forge build
- Java 17 bytecode runtime
- JDK 25 to configure ForgeGradle 7.0.42
- JDK 17 available to the Gradle toolchain for the Forge `slimelauncher`

Create, Curios, JEI and Flywheel are optional compile-time probes. The port starts without them and their runtime adapters are not complete.

## Install

1. Install Minecraft Forge 1.20.1.
2. Download the Forge JAR from the project's GitHub Releases page.
3. Put the JAR in `.minecraft/mods`.
4. Start the Forge 1.20.1 profile and create a fresh test world.

## Build and verification

Run these commands from this directory. A clean checkout needs JDK 25 as the
Gradle JVM and JDK 17 available to the Gradle toolchain.

Light static verification

    .\gradlew.bat fastPortingCheck --no-daemon --console=plain

Full acceptance gate

    .\gradlew.bat portingAcceptance --no-daemon --console=plain

Next-stage clean acceptance

    .\gradlew.bat clean portingAcceptance --no-daemon --console=plain

`portingAcceptance` runs the static checks and the Forge GameTest server. The
latest clean record reports 151 of 151 required tests passing across 47 GameTest source files. This is a milestone
check for the current slice and cannot establish complete mainline parity.

For a fresh local build directory, set `JAVA_HOME` to JDK 25 before running
Gradle. On a machine where Gradle cannot discover JDK 17 automatically, add
`-Dorg.gradle.java.installations.paths=<path-to-jdk-17>` to the command. The
launcher selection in `build.gradle` remains fixed at Java 17.

The player-facing artifact is written to

    build/libs/pyrion-forge-1.20.1-0.1.0-alpha.8-1.20.1.jar

## Project layout

- `src/common/java` contains loader-neutral logic
- `src/forge1201/java` contains the Forge adapter layer
- `src/main/resources` contains Forge metadata and migrated resources
- `src/gametest/java` contains development acceptance tests
- `docs/` contains migration notes and compatibility audits

## Licensing

Source code is covered by LICENSE.
Original game resources are covered by LICENSE-ASSETS.md and ASSETS.md.
Third-party material is listed in THIRD_PARTY_NOTICES.txt.
