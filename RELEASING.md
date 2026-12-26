# Releasing a Pyrion playtest

The public player package is one JAR from `build/libs`. Audio is already
compressed in `src/main/resources/assets/pyrion/sounds` and is included in
that JAR. Do not publish a second soundtrack package or a Lite package.

## Required environment

- JDK 21
- Node.js 24 for the audit scripts
- A sibling `Pyrion-Engine` checkout when rebuilding the engine JAR
- Create API files when running the Create integration tests

Install the engine into the mod checkout before compiling:

```powershell
Push-Location ..\Pyrion-Engine
.\gradlew.bat installHost -Phost="$PWD\..\Minecraft-1.21.1-Mod"
Pop-Location
```

## Candidate build

```powershell
.\gradlew.bat clean build
.\gradlew.bat runGameTestServer -PtestWithCreate
node tools/alpha-audit.cjs
node tools/boss/verify.cjs
node tools/worldgen/verify.cjs --create
```

The candidate is ready for packaging only when all commands succeed.

## Package checks

Confirm the following before creating a GitHub Release.

- `build/libs` contains one player JAR
- the JAR includes `LICENSE`, `LICENSE-ASSETS.md`, `ASSETS.md`,
  `THIRD_PARTY_NOTICES.txt` and `TEMPLATE_LICENSE.txt`
- the JAR includes the compressed OGG library
- the JAR contains no `META-INF/pyrion/resources.pya`
- the JAR has no development GameTest or local path entries
- the SHA-256 is recorded in the release notes

The release is a playtest candidate. It still requires manual client checks
for a fresh world, resource reload, five first-person boss fights, audio
mixing, Create Ponder scenes, optional Flywheel loading and old-save recovery.
