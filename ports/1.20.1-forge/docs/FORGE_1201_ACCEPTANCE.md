# Forge 1.20.1 acceptance record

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
.\gradlew.bat portingAcceptance --no-daemon --console=plain
```

## Result

- `Pyrion 1.20.1 porting verification passed`
- `Pyrion 1.20.1 integrated ResearchRecipe verification passed`
- `Pyrion audio coverage: 413/413 event keys`
- `673/673 referenced OGG files in JAR`
- `Pyrion asset integrity passed: 171 items, 172 blocks, 1286 resources`
- `All 54 required tests passed :)`
- `BUILD SUCCESSFUL`

## Artifact

The player-facing JAR is generated at

`build/libs/pyrion-forge-1.20.1-0.1.0-alpha.5-1.20.1.jar`

The JAR excludes development GameTest and verification classes, and excludes
the isolated `porting_disabled` worldgen data. The active fallback definition
for `pyrion:wandering_woods` is included and was loaded by the GameTest server.

## Boundary

This record proves the current migration milestone. It does not prove complete
feature parity with the 1.21.1 mainline. The current boundary is maintained in
`PORTING_GAP_REPORT.md`.

SHA-256: 7493777FC824BCD7B163406F4F3CB01881381CABA7DC37B558D141D9CCF50BFE
