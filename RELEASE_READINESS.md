# Playtest readiness

## Current candidate

- Version `0.1.0-alpha.5`
- Branch `development`
- Release format one JAR
- Audio 673 OGG files at about 13.05 MiB
- Candidate JAR about 17.92 MiB

## Verified

- `gradlew build`
- `gradlew runGameTestServer -PtestWithCreate`
- 360 required GameTests
- `node tools/alpha-audit.cjs`
- `node tools/boss/verify.cjs`
- `node tools/worldgen/verify.cjs --create`
- 405 required world generation tests
- license notices inside the JAR
- open `assets` and `data` resources inside the JAR
- no legacy protected resource archive inside the JAR
- Pyrion Engine standalone build and host installation

## Before public release

### P0

- Build the same candidate in a clean checkout with the sibling engine
  repository and record both commit IDs.
- Start the candidate in an empty client instance.
- Walk the first survival route without test commands or injected resources.
- Test save and reload during furnace processing, research, boss shields,
  death recovery and return to the workshop.
- Verify the five first-person boss fights with a normal survival loadout.

### P1

- Recheck the occasional Lossa summon failure seen in an earlier survey.
- Listen to the five boss fights after the 6 kHz size-first audio pass.
- Run the Create, Flywheel and no-Create dependency matrix.
- Exercise journal pagination, Ponder scenes, key bindings and low-resolution
  layouts.
- Verify the later three regions through normal travel and return routes.

### P2

- Add a formal save schema version and migration tests.
- Move engine source and mod source toward stronger package boundaries.
- Add a player-facing compatibility note for old worlds and newly generated
  regions.

The current automated results support a release candidate build. They do not
replace the manual client and save checks listed above.
