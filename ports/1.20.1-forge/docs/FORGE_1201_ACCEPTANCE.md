# Forge 1.20.1 acceptance record

## Environment

- Windows 11
- Minecraft 1.20.1
- Forge 47.4.20
- Java 21 runtime selected by the local ForgeGradle launcher
- Java 17 bytecode target
- JDK 25 path supplied to Gradle for the local toolchain

## Command

```powershell
.\gradlew.bat clean check build runGameTestServer --no-daemon --console=plain "-Dorg.gradle.java.installations.paths=C:\Program Files\Microsoft\jdk-25.0.3.9-hotspot"
```

## Result

- `Pyrion 1.20.1 porting verification passed`
- `Pyrion 1.20.1 integrated ResearchRecipe verification passed`
- `Pyrion audio coverage: 413/413 event keys`
- `673/673 referenced OGG files in JAR`
- `Pyrion asset integrity passed: 164 items, 167 blocks, 1263 resources`
- `All 29 required tests passed :)`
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

SHA-256: 76EC8C6AC3DE26E1E208D845D2095EA9950BEBFDEEE4371C9D74E87D30249869
