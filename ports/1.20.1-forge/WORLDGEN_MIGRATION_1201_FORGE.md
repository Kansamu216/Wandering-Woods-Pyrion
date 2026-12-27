# Forge 1.20.1 worldgen migration status

Status snapshot: 2026-12-27

## Active runtime

The Forge 1.20.1 port loads `pyrion:wandering_woods` as an active alpha dimension. It uses vanilla-compatible noise settings and the registered `pyrion:woodland` biome source. The active registry slice includes `highwood`, `forest_edge`, `forest_bank`, `flooded_valley`, `ridgewood` and `outer_sea`, with regional sampling and a playable origin surface covered by GameTests.

The active worldgen slice uses native 1.20.1 biome, configured-feature and placed-feature codecs. It restores the Veyran coal, iron, copper, Pyrion ore and rich Pyrion ore placement chain, plus the active woodland structures and structure sets. The migrated biomes keep their current climate colors, vanilla cave carvers and the current spawn data.

This keeps the port startable while the remaining custom worldgen is migrated. Dimension-related advancement files and the complete mainline terrain and vegetation set remain outside the active progression path.

## Isolated content

The remaining custom worldgen files are kept under `src/main/resources/data/pyrion/porting_disabled/worldgen_1201/`. Minecraft does not scan this path as an active registry data path. The files remain available for later migration without blocking datapack loading, and they are excluded from the player-facing JAR.

The isolated set includes the remaining custom biomes, custom vegetation features, density functions, noise settings, structures, structure sets and the former custom dimension definition. The active dimension definition and active registry JSON files are kept in the normal data path. The custom biome source is available through the Forge codec registration, while the mainline custom density function, terrain noise and broader region content remain isolated.

## Current boundary

The current worldgen tests prove the active registry slice, dimension availability, regional biome reachability and a playable generated origin. They do not prove the full 1.21.1 terrain generator, every vegetation feature, all region content, or complete worldgen progression.

## Restore plan

1. Restore the remaining vanilla-compatible biome and vegetation slices with registry tests.
2. Port and register the required Forge 1.20.1 codecs for the isolated custom vegetation features.
3. Expand the active structure coverage with data-driven template-pool structures where the 1.20.1 codecs allow it.
4. Add the custom density function and terrain noise after their codecs and registry lifecycles have startup coverage.
5. Restore one registry group at a time and run `fastPortingCheck`, followed by `portingAcceptance` at the milestone boundary.
6. Replace the fallback-compatible generator with the migrated generator and add fresh-world generation coverage before calling the dimension feature-complete.