# Forge 1.20.1 CI and release workflow

The port is built from its own directory with its own Gradle wrapper. This keeps a clean checkout independent from the root 1.21.1 build.

## Local commands

Run the following from `ports/1.20.1-forge` with JDK 25 as the Gradle JVM and JDK 17 available to the Gradle toolchain.

```powershell
.\gradlew.bat compileJava --no-daemon --console=plain
.\gradlew.bat verifyPortingAssets --no-daemon --console=plain
.\gradlew.bat verifyAudioCoverage --no-daemon --console=plain
.\gradlew.bat optionalApiProbe -PwithOptionalApis --no-daemon --console=plain
.\gradlew.bat portingAcceptance --no-daemon --console=plain
```

For the next milestone, use the clean acceptance command.

```powershell
.\gradlew.bat clean portingAcceptance --no-daemon --console=plain
```

The optional probe is opt-in. It resolves and compiles the minimum API probes for Create, Curios, JEI and Flywheel. The default artifact does not include those probe classes.

## Release checklist

Use the local commands above as the release gate. After they pass, generate a checksum with PowerShell.

```powershell
Get-FileHash build/libs/*.jar -Algorithm SHA256
```

Publish the player-facing JAR, checksum and `docs/FORGE_1201_ACCEPTANCE.md` together. The release contains the player-facing artifact only. Development GameTests and verification classes remain source-only.

The current acceptance result is an alpha-slice gate. It must not be used to claim complete 1.21.1 feature parity. Consult `PORTING_GAP_REPORT.md` before publishing a milestone.