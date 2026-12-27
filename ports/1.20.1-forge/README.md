# Wandering Woods Pyrion · Forge 1.20.1

This directory contains the Forge 1.20.1 playtest line for **Wandering Woods: Pyrion**.

The port is a validated alpha build for local playtesting and integration work.
Remaining mainline parity items are tracked in `PORTING_GAP_REPORT.md`.

## Validated milestone

- Minecraft 1.20.1
- Forge 47.4.20
- 171 registered item identifiers
- 172 verified block identifiers in the built JAR
- 1,286 verified port resources in the built JAR
- 413 registered sound-event keys
- 673 referenced OGG files packaged and checked
- Research recipe adapter and migrated vanilla recipes
- Tank capability and menu slice
- Kiln, steel furnace, forging table, assembly table and Brew Pot processing slices
- Brew Pot player interaction, water handling, Forge item/fluid capabilities and NBT persistence
- Equipment, alchemy and basic entity or boss vertical slices
- 51 required Forge GameTests passing in the isolated 1.20.1 validation worktree
- Registered `pyrion:wandering_woods` dimension with woodland biome transitions
- Active custom biome, feature, structure, noise and structure-set registries
- Boss combat controller with arena boundaries, telegraphs and mechanism windows
- Forge client entity, machine and particle renderer registrations

## Known scope limits

The `pyrion:wandering_woods` dimension is active with the registered woodland biome source, playable surface generation, regional biome transitions, native ore placement and migrated worldgen registry data.

The port uses Forge-side entity, machine and particle renderer registrations. Full mainline model animation, Ponder scenes and optional Create, Curios, JEI and Flywheel runtime adapters remain separate follow-up work.

NeoForge is not part of this porting line. The supported compatibility target here is Forge 1.20.1.

## Requirements

- Minecraft 1.20.1
- Minecraft Forge 47.4.20 or a compatible 47.x Forge build
- Java 17 bytecode runtime
- JDK 25 to configure ForgeGradle 7.0.42
- JDK 17 available to the Gradle toolchain for the Forge `slimelauncher`

Create, Curios, JEI and Flywheel are optional compile-time probes. The port starts without them.

## Install

1. Install Minecraft Forge 1.20.1.
2. Download the Forge JAR from the project's GitHub Releases page.
3. Put the JAR in `.minecraft/mods`.
4. Start the Forge 1.20.1 profile and create a fresh test world.

Create and Curios are optional for this milestone. JEI and Flywheel are not required.

## Build and verification

Run these commands from this directory. A clean checkout needs JDK 25 as the
Gradle JVM and JDK 17 available to the Gradle toolchain. The wrapper downloads
Gradle 9.3.1.

Compile Java

    .\gradlew.bat compileJava --no-daemon --console=plain

Resource integrity

    .\gradlew.bat verifyPortingAssets --no-daemon --console=plain

Audio integrity

    .\gradlew.bat verifyAudioCoverage --no-daemon --console=plain

Optional dependency probes

    .\gradlew.bat optionalApiProbe -PwithOptionalApis --no-daemon --console=plain

Full acceptance gate

    .\gradlew.bat portingAcceptance --no-daemon --console=plain

`portingAcceptance` runs the static checks and the Forge GameTest server. The
GitHub Actions workflow runs the same acceptance task from a clean checkout.

For a fresh local build directory, prepend `clean` to the command. Set
`JAVA_HOME` to JDK 25 before running Gradle. On a machine where Gradle cannot
discover JDK 17 automatically, add
`-Dorg.gradle.java.installations.paths=<path-to-jdk-17>` to the command. The
launcher selection in `build.gradle` remains fixed at Java 17 and does not use
`JavaVersion.current()`.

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
