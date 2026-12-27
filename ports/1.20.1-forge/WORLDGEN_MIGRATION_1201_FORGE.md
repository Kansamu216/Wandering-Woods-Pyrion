# Forge 1.20.1 worldgen migration status

## Active runtime

The Forge 1.20.1 port now loads `pyrion:wandering_woods` as a minimal fallback dimension. It uses vanilla overworld noise and a fixed plains biome so the dimension registry and travel target are available during the alpha migration.

This keeps the port startable while the custom worldgen registries are migrated. Dimension-related advancement files that reference the mainline region remain outside the active progression path until the custom generator is restored.

## Isolated content

The previous custom worldgen files were moved to src/main/resources/data/pyrion/porting_disabled/worldgen_1201/. Minecraft does not scan this path as an active registry data path. The files remain available for later migration without blocking datapack loading, and they are excluded from the player-facing JAR. Other inactive 1.21.1 or NeoForge data is archived under docs/porting-pending/forge-inactive-data/.

The isolated set includes custom biomes, configured and placed features, density functions, noise settings, structures, structure sets and the former custom dimension definition. The active fallback dimension type and dimension definition are kept in the normal data path. The active structure JSON files were removed from the load path because their custom structure types and placement registries are not implemented on the Forge port. The custom biome source and density function types are also not implemented on this line.

## Restore plan

1. Port and register the required Forge 1.20.1 worldgen codecs.
2. Start with data-driven template-pool structures using vanilla jigsaw structures and random-spread placement.
3. Add custom biome source and density function implementations after their codecs and registry lifecycles have startup coverage.
4. Restore one registry group at a time and run runGameTestServer after each group.
5. Replace the fallback generator with the migrated generator and add a fresh-world generation test before calling the dimension feature-complete.
