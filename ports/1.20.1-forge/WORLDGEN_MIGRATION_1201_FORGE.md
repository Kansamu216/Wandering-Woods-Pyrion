# Forge 1.20.1 worldgen migration status

## Active runtime

The Forge 1.20.1 port now loads `pyrion:wandering_woods` as a minimal fallback dimension. It uses vanilla overworld noise and the registered `pyrion:woodland` biome source. The forest region now uses an active, simplified `pyrion:highwood` biome so the dimension registry, a Pyrion biome, and a travel target are available during the alpha migration.

The first restored worldgen slice is active. `pyrion:highwood` uses native 1.20.1 biome, configured-feature, and placed-feature codecs. It restores the Veyran coal, iron, copper, Pyrion ore, and rich Pyrion ore placement chain. The biome keeps the original Highwood climate colors, vanilla cave carvers, and a small vanilla creature spawn table.

This keeps the port startable while the custom worldgen registries are migrated. Dimension-related advancement files that reference the mainline region remain outside the active progression path until the custom generator is restored.

## Isolated content

The previous custom worldgen files were moved to src/main/resources/data/pyrion/porting_disabled/worldgen_1201/. Minecraft does not scan this path as an active registry data path. The files remain available for later migration without blocking datapack loading, and they are excluded from the player-facing JAR. Other inactive 1.21.1 or NeoForge data is archived under docs/porting-pending/forge-inactive-data/.

The isolated set includes the remaining custom biomes, custom vegetation features, density functions, noise settings, structures, structure sets and the former custom dimension definition. The active fallback dimension type and dimension definition are kept in the normal data path. The active structure JSON files were removed from the load path because their custom structure types and placement registries are not implemented on the Forge port. The custom biome source is now available through the Forge codec registration, while the mainline custom density function and terrain noise remain isolated.

## Restore plan

1. Restore the remaining vanilla-compatible ore and biome slices with registry tests.
2. Port and register the required Forge 1.20.1 codecs for custom vegetation features.
3. Start with data-driven template-pool structures using vanilla jigsaw structures and random-spread placement.
4. Add the custom density function and terrain noise after their codecs and registry lifecycles have startup coverage.
5. Restore one registry group at a time and run `runGameTestServer` after each group.
6. Replace the fallback generator with the migrated generator and add a fresh-world generation test before calling the dimension feature-complete.
