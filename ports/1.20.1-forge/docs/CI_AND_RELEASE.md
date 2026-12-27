# Forge 1.20.1 CI and release workflow

The port is built from its own directory with its own Gradle wrapper. This
keeps a clean checkout independent from the root 1.21.1 build.

## Local commands

Run the following from `ports/1.20.1-forge` with JDK 25 as the Gradle JVM and
JDK 17 available to the Gradle toolchain:

```powershell
.\gradlew.bat compileJava --no-daemon --console=plain
.\gradlew.bat verifyPortingAssets --no-daemon --console=plain
.\gradlew.bat verifyAudioCoverage --no-daemon --console=plain
.\gradlew.bat optionalApiProbe -PwithOptionalApis --no-daemon --console=plain
.\gradlew.bat portingAcceptance --no-daemon --console=plain
```

The optional probe is opt-in. It resolves and compiles the minimum API probes
for Create, Curios, JEI and Flywheel. The default artifact does not include
those probe classes.

## GitHub Actions

`forge-1.20.1.yml` runs four independent clean-checkout jobs:

- `compile` runs `compileJava`
- `static-integrity` runs `verifyPortingAssets` and `verifyAudioCoverage`
- `optional-apis` resolves the optional classpath and runs `optionalApiProbe`
- `acceptance` runs `portingAcceptance`, including the Forge GameTest server

Every job installs both JDKs. JDK 25 remains the process JVM for Gradle,
ForgeGradle configuration and the current Forge GameTest task. JDK 17 remains
available for the fixed `slimelauncher` toolchain. The workflow uses the port
wrapper and pins `org.gradle.java.installations.paths` to the installed JDK 17
before running Gradle. It uploads reports when they exist. It is active for `development`,
`main`, pull requests that touch the port, and manual dispatch.

## Tagging a Forge release

Push a tag in the form `forge-1.20.1-vX.Y.Z` after the CI workflow is green.
`forge-1.20.1-release.yml` reruns `portingAcceptance`, generates a SHA-256
file, and creates a GitHub release containing the player-facing JAR and its
checksum. It does not publish source-only development classes separately.

The release workflow has `contents: write` permission only for the tagged run.
