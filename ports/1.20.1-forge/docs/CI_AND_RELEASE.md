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

The current acceptance result is an alpha-slice gate. It must not be used to claim complete 1.21.1 feature parity. Consult `PORTING_GAP_REPORT.md` before publishing a milestone. The port remains in active migration until the listed worldgen, machine, client and integration gaps are closed.

## Distribution and client checks

Run `./gradlew clean portingAcceptance` and use only the SRG-mapped JAR in `build/libs`. The Mojmap artifact in `build/dev-libs` is for development. The optional probe task leaves the player artifact free of probe classes.

On a machine with a display, run `./gradlew runClient -PsmokeClient`. This isolated client exits at the title screen after checking item models. The task also checks the client log for Pyrion resource errors. Normal interactive runs use `run/`. The acceptance task clears only its own `build/pyrion-game-run` directory.

The two files under [workflow-templates](workflow-templates/) are inactive examples. To activate them, a maintainer with workflow permission can place them under the repository's `.github/workflows/` directory and remove the `.example` suffix. Review the release tag trigger before enabling publication.

## JEI client check

Run `./gradlew runClient -PsmokeClient -PwithJeiRuntime` on a machine with a display. The build remaps JEI and Mezz Config for local use. The client creates a new survival world inside the smoke directory and verifies recipes in all six JEI categories. The standard player JAR includes the plugin only.
