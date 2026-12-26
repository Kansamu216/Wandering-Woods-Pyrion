# Pyrion 1.20.1 Forge migration gap report

## Scope and release position

This report covers the isolated Forge 1.20.1 port at
`C:\Users\26703\Documents\Codex\2026-12-20\new-chat-3\ports\1.20.1-forge-porting`.
The reference project is `D:\Minecraft-1.21.1-Mod`.

The port is currently a **technical preview**. It is suitable for focused
migration work and compatibility experiments. It is not a complete 1.20.1
migration and should not be presented as one.

## Current evidence snapshot

| Area | Current port status |
| --- | ---: |
| Registered items | 51 |
| Registered blocks | 21 |
| Required port resources | 189, all present in the built JAR |
| Sound-event keys | 413 of 413 |
| Referenced OGG files | 673 of 673 |
| Required Forge GameTests | 18 recorded as passing in the latest milestone run |
| Tank fluid capability | Implemented for the preview slice |
| Tank menu | Implemented as a minimal protocol and client-screen slice |

These counts describe the current port slice. They do not describe the complete
mainline content set.

## Completed vertical slices

### Registration and basic content

- Forge bootstrap and DeferredRegister setup
- 51 item entries and 21 block entries
- BlockItems, creative-tab entries, models, blockstates, textures, language keys
  and block loot tables for the verified slice
- Resource integrity verification connected to Gradle `check`

### Recipes and Research

- Forge adapter for the Research recipe type and serializer
- Four safe vanilla recipe migrations
- Recipe loading, matching and result checks in GameTest

### Tank

- Tank block, BlockItem and BlockEntity registration
- Placement, NBT save and load, and self-drop behavior
- Forge fluid capability with simulation and execution paths
- Capacity checks and rejection of unsupported fluid input
- Fluid NBT restoration
- Menu type, server opening path, position validation and a minimal client screen

### Audio and fast checks

- 413 sound-event keys registered
- 673 referenced OGG files packaged and checked
- `fastPortingCheck` for incremental compilation and non-runtime verification
- Forge GameTest milestone coverage with 18 required tests recorded as passing

## P0 gaps

### Mainline content registration

The mainline contains substantially more content than the current preview slice.
The remaining registration work includes the complete workshop, equipment,
plants, machines, entities, bosses and supporting blocks and items.

Each content domain needs its Forge registration, resources, data, interaction
logic and acceptance coverage. Copying resources alone is insufficient because
unregistered identifiers cannot become playable content.

### Machines and automation

Kiln, steel furnace, forging station, assembly systems, pipes and related
workshop machines still need their Forge block entities, menus, inventories,
processing logic, capabilities, synchronization and client screens.
Create and Flywheel visual integration remains a separate compatibility layer.

### World and progression content

World generation, structures, biomes, configured and placed features, noise,
advancements, tags and progression data remain to be migrated and validated in
isolated worlds.

### Entities and combat

Bosses, entities, AI, combat actions, animations, hit detection, particles and
special rendering are not part of the completed preview slice.

## P1 gaps

### Optional integrations

Create, Curios, JEI and Flywheel currently have optional compile-time coordinates
and probes. The port does not claim complete runtime integration for any of them.
Each integration needs an isolated Forge adapter, an installed-dependency test,
an absent-dependency startup test and a clear client-side compatibility boundary.

### Client resources

The verified resource set covers the registered preview content. Mainline
models, blockstates, textures, particles, shaders, entity renderers, Ponder
scenes and dynamic visuals still require domain-by-domain migration.

### Release validation

A clean-environment build, a fresh full GameTest run after the latest source
changes, optional-dependency matrix checks and a final artifact review are still
required before a public release candidate.

## P2 gaps

- Complete language coverage for migrated content domains
- Tags for materials, tools, equipment and Curios categories
- Loot tables for content that has not yet been registered
- Client model and rendering load checks
- Machine automation tests beyond the Tank capability slice
- Release metadata, checksums and CI workflow for a future public repository

## Verification policy

Use `fastPortingCheck` for short feedback during a bounded implementation slice.
Use `clean check build runGameTestServer` as the milestone gate. A passing fast
check does not replace the Forge runtime GameTest server.

## Publication rule

The port may be published as a technical preview when the repository contains
its license files, README, reproducible build instructions, current gap report,
clean build output and an acceptance record that matches the actual code.
It must remain labelled as a technical preview until the P0 content domains and
full runtime acceptance are complete.
