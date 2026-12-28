# Pyrion 1.20.1 Forge migration gap report

## Scope and release position

This report covers the isolated Forge 1.20.1 port at `ports/1.20.1-forge`. The reference project is the 1.21.1 mainline at `repository root`.

As of 2026-12-28, the port is a runnable, test-validated alpha migration slice for controlled playtesting and integration work. It is not full feature parity with the mainline and must not be described as a complete port.

## Current evidence snapshot

| Area | Current evidence |
| --- | ---: |
| Registered item identifiers | 177 |
| Verified block identifiers | 172 |
| Verified port resources | 1,292 |
| Sound-event keys | 413 / 413 |
| Referenced OGG files in JAR | 673 / 673 |
| Forge GameTests | 221 source-declared across 64 files, 221 / 221 required tests in the latest clean acceptance run |
| Build gate | `BUILD SUCCESSFUL` in the latest acceptance record |

The resource and audio counts come from `verifyPortingAssets` and `verifyAudioCoverage`. The current worktree contains 221 `@GameTest` declarations across 64 files under `src/gametest/java`. The latest clean acceptance run covered all 221 required tests and reported them passing.

The current slice also closes the registered boss loot-table resources for six Forge boss entities, adds NBT persistence for one-shot combat mechanism flags, removes generic random strolling from the boss entity base, routes boss telegraph and ring emissions through the existing custom particle registry, adds arena isolation, closes the Lossa duo lock/enrage/timeout state, adds idempotent boss reward storage, and lets Kiln resolve vanilla smelting and blasting recipes through RecipeManager with a legacy fallback.

## Completed in the current slice

### Bootstrap and registration

- Forge 1.20.1 bootstrap with `DeferredRegister` and `RegistryObject`
- Current block, item, blockstate, model, language and loot-table resource closure
- Duplicate registration detection through registry loading and the asset verifier
- Forge client registration for the current entity, machine, particle, screen and block-entity renderer slice with a single entity-renderer subscriber

### Recipes and research

- Forge adapter for the Research recipe type and serializer
- Forge `pyrion:forging` recipe type, serializer and current checked recipe slice
- Migrated vanilla recipes for the current equipment and workshop content
- Recipe loading, matching and result checks in GameTest

### Machines and fluids

- Tank block entity, NBT persistence, menu protocol and Forge fluid capability
- Kiln, steel furnace, forging table, assembly table and Brew Pot block, BlockItem and block-entity registration
- Shared workshop processing, three-slot inventory, NBT persistence and current output behavior
- Shared workshop menu protocol and basic client screen
- Brew Pot server-authoritative water processing, player insertion, output extraction and block-removal drops
- Brew Pot Forge `ITEM_HANDLER` and `FLUID_HANDLER` exposure for the current automation slice
- Pyrion fluid type, source fluid, liquid block, bucket and Tank capability registration
- Pyrion pipe block entity with accepted-fluid transfer, Forge capability exposure and NBT persistence
- Forge kinetic workshop slice with hand crank, water wheel, drive shaft, gearbox and sail hub propagation, NBT state persistence and GameTest coverage
- Client research-table menu and journal screen bindings for the Forge playtest line
- Boss client state synchronization, model routing and renderer contracts for the six registered boss entities
- Optional Create, Flywheel, Curios and JEI runtime-safe compatibility probes with absent-dependency handling
- Research table runtime with RecipeManager lookup, material consumption, progress persistence and result delivery
- Equipment growth state for charge, reinforcement, module slots and Forge attribute modifiers

### Worldgen, entities and audio

- Active `pyrion:wandering_woods` dimension and registered woodland biome source
- Active woodland biome, configured-feature, placed-feature, noise, structure and structure-set registry slice
- Regional biome sampling and a playable generated origin surface covered by GameTests
- Six entity types with basic combat and boss behavior plus a loader-local boss combat controller
- 413 sound-event keys and 673 referenced OGG files packaged and checked
- `fastPortingCheck` for light feedback and `portingAcceptance` as the full milestone gate

## Still missing

### World and progression data

The active worldgen slice covers the dimension, biome registries, configured and placed features, structures, structure sets and a fresh generated origin surface. The isolated mainline worldgen data, full terrain generator, complete vegetation set and region-specific content remain follow-up work.

The port does not yet contain the complete progression loop, all advancement triggers, full tags, all recipe families or the complete mainline block and plant interaction set.

### Mainline machine parity

The current machine classes are verified Forge-local vertical slices. They do not yet provide the full mainline machine catalog, complete multiblock semantics, the full automation graph, every machine-specific recipe family, or the complete equipment assembly and fluid-routing behavior.

### Client presentation and integrations

The current port has basic Forge render registration, screens and block-entity renderers for the migrated slice. Mainline model animation, boss presentation parity, shader paths, Ponder scenes, complete custom screens and animated machine rendering still require migration and client acceptance coverage.

Create, Flywheel and Curios have compile-time API probes. Their installed runtime integrations remain incomplete. The JEI client check verifies six populated categories in a new survival world.

## Cannot claim complete

- The latest `221 / 221` runtime result proves the recorded acceptance slice. It does not prove full mainline parity.
- Registered machines and basic processing prove a Forge-local vertical slice. They do not prove complete mainline machine behavior, visuals or progression.
- Optional API probes prove compile-time coordinates only. They do not prove Create, Flywheel or Curios runtime integration.
- Active worldgen registry tests prove the migrated slice only. They do not prove the complete 1.21.1 terrain and region content.
- The alpha JAR is suitable for controlled playtesting. It is not a feature-complete replacement for the 1.21.1 mainline.

## Next-stage acceptance commands

Use the light static gate during an implementation slice.

```powershell
.\gradlew.bat fastPortingCheck --no-daemon --console=plain
```

Use the clean full acceptance gate before publishing the next milestone.

```powershell
.\gradlew.bat clean portingAcceptance --no-daemon --console=plain
```

The full command runs the static checks and the Forge GameTest server. The light command does not replace the runtime GameTest server.

## Publication rule

The repository may publish this milestone as an alpha Forge 1.20.1 port when the README, licenses, build command, current gap report and acceptance output are committed together. Public text must retain the boundaries above and must not call this milestone a complete port.
