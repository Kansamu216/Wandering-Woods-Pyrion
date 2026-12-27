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
.\gradlew.bat clean build portingAcceptance --no-daemon --console=plain
```

## Result

- `Pyrion 1.20.1 porting verification passed`
- `Pyrion 1.20.1 integrated ResearchRecipe verification passed`
- `Pyrion audio coverage: 413/413 event keys`
- `673/673 referenced OGG files in JAR`
- `Pyrion asset integrity passed: 171 items, 172 blocks, 1286 resources`
- `all 64 required tests passed :)`
- `BUILD SUCCESSFUL`

The clean acceptance run covered all 64 `@GameTest` declarations across 20 GameTest source files. The runtime server reported all 64 required tests passing.

The acceptance slice includes boss loot-table resolution, persisted one-shot boss mechanism flags, deterministic boss movement without a generic stroll goal, custom particle dispatch for boss telegraphs and rings, and four additional workshop-machine GameTests.

## Artifact

The player-facing JAR is generated at

`build/libs/pyrion-forge-1.20.1-0.1.0-alpha.5-1.20.1.jar`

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

SHA-256: `729DEBDF7ACE5AC0A098A0F55C438A407FD5485046CFBD7A0669DA0BB0013B9A`
