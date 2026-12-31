# Releasing a Pyrion playtest

The Minecraft 1.21.1 player package is one Pyrion JAR from `build/libs`.
It includes the Pyrion Engine runtime and compressed audio. Combat and Kinetics
are optional downloads maintained in their own repositories.

Direct players to [GitHub Releases](https://github.com/Kansamu216/Wandering-Woods-Pyrion/releases).
List Java 21, NeoForge 21.1.268 or later in the 21.1.x series and **Curios API**
(9.6.1 or later within 9.x) as requirements. Clients and dedicated servers
need both the Pyrion JAR and a separate Curios JAR for NeoForge 1.21.1.
Create and Kaleidoscope Cookery are optional. Automated wok cooking uses
both. Create includes Flywheel.

## Required environment

- JDK 21
- Node.js 24 for the audit scripts
- A sibling `Pyrion-Engine` checkout when rebuilding the engine JAR
- Create API files for compilation, even when testing without Create at runtime

Clone [Pyrion Engine](https://github.com/Kansamu216/Pyrion-Engine/releases/tag/kinetics-v0.3.0-beta.1) at tag `kinetics-v0.3.0-beta.1` beside this checkout. Run the following from the mod root before compiling.

```powershell
$hostRoot = (Get-Location).Path
Push-Location ..\Pyrion-Engine
.\gradlew.bat installHost -Phost="$hostRoot"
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

For optional integration tests, `-PtestWithCreate` loads Create and
`"-PtestCookeryJar=$cookeryJar"` loads a local Kaleidoscope Cookery JAR
from the path in `$cookeryJar`. Use either flag alone or both together
with `runGameTestServer`. Neither mod is bundled in the player JAR.

## Package checks

Confirm the following before creating a GitHub Release.

- `build/libs` contains one player JAR
- the JAR includes `LICENSE`, `LICENSE-ASSETS.md`, `ASSETS.md`,
  `THIRD_PARTY_NOTICES.txt` and `TEMPLATE_LICENSE.txt`
- the JAR includes the compressed OGG library
- the JAR includes `data/kaleidoscope_cookery/tags/block/heat_source_blocks_without_lit.json`
  for the steam vent, even when built without Cookery
- the JAR contains no `META-INF/pyrion/resources.pya`
- the JAR has no development GameTest or local path entries
- the SHA-256 is recorded in the release notes

The release is a playtest candidate. It still requires manual client checks
for a fresh world, resource reload, five first-person boss fights, audio
mixing, Create Ponder scenes, optional Flywheel loading and old-save recovery.
