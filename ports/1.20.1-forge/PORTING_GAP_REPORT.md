# Pyrion 1.20.1 Forge migration gap report

## Scope and release position

This report covers the isolated Forge 1.20.1 port at D:\Minecraft-1.21.1-Mod\ports\1.20.1-forge.
The reference project is the 1.21.1 mainline at D:\Minecraft-1.21.1-Mod.

The current milestone is a runnable, test-validated migration slice. It is suitable for a controlled playtest and repository publication as an alpha port. It is not full feature parity with the mainline.

## Current evidence snapshot

| Area | Evidence |
| --- | ---: |
| Registered item identifiers | 169 |
| Verified block identifiers | 171 |
| Verified port resources | 1,280 |
| Sound-event keys | 413 / 413 |
| Referenced OGG files in JAR | 673 / 673 |
| Required Forge GameTests | 33 / 33 in the isolated 1.20.1 validation worktree |
| Build gate | BUILD SUCCESSFUL |

The resource and audio counts come from verifyPortingAssets and verifyAudioCoverage. The runtime count comes from the Forge GameTest server.

## Completed slices

### Bootstrap and registration

- Forge 1.20.1 bootstrap with DeferredRegister registries
- Static content coverage for the migrated blockstate and item-model identifiers
- BlockItems, creative-tab entries, language files, models, blockstates and Forge-compatible block loot tables
- Duplicate registration detection through registry freeze and the asset verifier

### Recipes and research

- Forge adapter for the Research recipe type and serializer
- Vanilla recipe migrations for the current equipment and workshop slice
- Recipe loading, matching and result checks in GameTest

### Workshop and tank

- Tank block entity, NBT persistence and Forge fluid capability
- Tank menu protocol and minimal client screen
- Kiln, steel furnace, forging table, assembly table and Brew Pot block entities
- Basic inventory, processing, NBT and output behavior
- Brew Pot player interaction for water bucket filling, input insertion and output extraction
- Brew Pot Forge item/fluid capability exposure for automation

### Equipment, alchemy and entities

- Pyrion steel and driven equipment registrations
- Shield, bow, crossbow, spear and tool entries
- Field flask, glow vial and tide vial registrations with recipe coverage
- Six entity types with basic combat and boss behavior
- Forge client renderer registration for the current entity slice

### Audio and verification

- 413 sound-event keys registered
- 673 referenced OGG files packaged and checked
- fastPortingCheck for short feedback
- clean check build runGameTestServer as the milestone gate

## Remaining P0 gaps

### World and progression data

The mainline custom terrain noise, density functions, vegetation features, structures and structure sets are not active in the Forge port. The port now includes a data-driven `pyrion:wandering_woods` fallback dimension using vanilla overworld noise and the registered `pyrion:woodland` biome source. Its forest region uses an active simplified `pyrion:highwood` biome with native 1.20.1 ore placement for coal, iron, copper, Pyrion ore and rich Pyrion ore. The remaining custom worldgen files are retained under src/main/resources/data/pyrion/porting_disabled/worldgen_1201/ so they do not block startup. Other inactive recipe, loot-table, NeoForge and structure data is archived under docs/porting-pending/forge-inactive-data/.

The active runtime still starts in the vanilla overworld. A complete region migration requires Forge 1.20.1 codec and registry implementations for the remaining custom features, terrain noise and structures, followed by isolated startup and fresh-world generation tests for each group. The fallback dimension now has registry and biome-source coverage, while complete region generation remains pending.

### Mainline behavior parity

The port has verified vertical slices. It does not yet contain the full mainline machine catalog, all plants and blocks with their interaction logic, the complete boss roster, the mainline combat controller, custom effects, progression loop, advancements, tags and all recipe families.

### Client presentation

The current port has basic Forge render registration. Mainline model animation, boss presentation, particles, shader paths, Ponder scenes, custom screens and animated machine rendering still require migration and client acceptance coverage.

## Remaining P1 gaps

- Optional Create, Curios, JEI and Flywheel runtime adapters
- Installed-dependency and absent-dependency matrix tests
- Complete tags and material integration
- Complete language coverage for every migrated identifier
- Full client model and rendering load checks
- Worldgen and dimension acceptance worlds
- Release metadata, checksums and CI workflow

## Verification policy

Use fastPortingCheck during an implementation slice. Use clean check build runGameTestServer before publishing a milestone. The fast check does not replace the Forge runtime GameTest server.

## Publication rule

The repository may publish this milestone as an alpha Forge 1.20.1 port when the README, licenses, build command, current gap report and acceptance output are committed together. Public text must describe the remaining gaps accurately and must not call this milestone a complete port.
