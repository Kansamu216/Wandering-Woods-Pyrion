# 1.21.1 NeoForge to 1.20.1 Forge API migration inventory

This is a source-level inventory for the main Pyrion port. It describes the
direct replacements that affect the first implementation slices. The
`D:\Minecraft-1.21.1-Mod` tree was read for this inventory and was not edited.

## Registration and mod bootstrap

| 1.21.1 NeoForge mainline | 1.20.1 Forge replacement | Porting action |
| --- | --- | --- |
| `@Mod` from `net.neoforged.fml.common.Mod` | `@Mod` from `net.minecraftforge.fml.common.Mod` | Keep the mod id constant and switch the package. |
| `net.neoforged.bus.api.IEventBus` | `net.minecraftforge.eventbus.api.IEventBus` | Use the Forge event bus type. |
| `FMLJavaModLoadingContext.get().getModEventBus()` | Same call from `net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext` | The lifecycle entry point remains familiar. |
| `DeferredRegister.Blocks`, `DeferredRegister.Items`, `DeferredBlock`, `DeferredItem` | `DeferredRegister<T>`, `ForgeRegistries`, `RegistryObject<T>` | Create one `DeferredRegister` per registry and call `register(bus)`. |
| `DeferredRegister.create(Registries.X, id)` | `DeferredRegister.create(ForgeRegistries.X, id)` | Forge 47 uses Forge registry keys for common vanilla registries. |
| `registerSimpleItem` and `registerSimpleBlock` | `register(name, supplier)` | Forge 47 has no direct `registerSimple*` helper in this form. |
| NeoForge registry keys such as `NeoForgeRegistries.Keys.FLUID_TYPES` | Forge registry keys or Forge-specific registries | Check each registry separately. Fluid types and capabilities have loader-specific APIs. |
| NeoForge `RegisterEvent` and registry helpers | `RegisterEvent` from `net.minecraftforge.registries` or `DeferredRegister` | Prefer `DeferredRegister` for ordinary mod-owned content. Use `RegisterEvent` where dynamic or ordered registration is required. |

## Items, blocks and interaction results

| 1.21.1 API | 1.20.1 Forge API | Porting action |
| --- | --- | --- |
| `BlockBehaviour.Properties.ofFullCopy(existing)` | `BlockBehaviour.Properties.of()` plus explicit settings | Copy strength, map color, sound, occlusion, collision and tool requirements deliberately. |
| `Item#appendHoverText(ItemStack, TooltipContext, List<Component>, TooltipFlag)` | `Item#appendHoverText(ItemStack, Level, List<Component>, TooltipFlag)` | Replace `TooltipContext` with the 1.20.1 level parameter. |
| `Block#useWithoutItem` and `Block#useItemOn` returning `InteractionResult` or `ItemInteractionResult` | `Block#use` and `Block#use` item-aware overloads returning `InteractionResult` | Fold the separate item and empty-hand paths into the 1.20.1 block interaction signatures. |
| `ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION` | `InteractionResult.PASS` | Preserve the default-block fall-through behavior with the older result type. |
| `InteractionResult.sidedSuccess(level.isClientSide)` | Same method | This part is directly reusable once the method signature is changed. |
| `InteractionResult.CONSUME`, `FAIL`, `PASS` | Same enum values | Keep the server/client intent and update only the enclosing method signature. |
| `ResourceLocation.fromNamespaceAndPath(ns, path)` | `new ResourceLocation(ns, path)` or `ResourceLocation.tryParse` | Replace construction sites and retain validation at boundaries. |

## Recipes and recipe inputs

| 1.21.1 API | 1.20.1 Forge API | Porting action |
| --- | --- | --- |
| `SingleRecipeInput` | `Container` or `SimpleContainer` for many vanilla recipe lookups | For a one-slot lookup, use a one-slot container or the 1.20.1 recipe input type available on the target mapping. |
| `RecipeInput`-based custom recipe signatures | `Container`-based `Recipe<C>` signatures | Change `matches`, `assemble`, `canCraftInDimensions` and `getRemainingItems` together. |
| `Recipe#assemble(input, HolderLookup.Provider)` | `Recipe#assemble(container, RegistryAccess)` or the exact 1.20.1 mapped signature | Do not retain the 1.21.1 provider parameter. Verify against the Forge 47 mapped sources for each recipe type. |
| `Recipe#resultItem(HolderLookup.Provider)` | `Recipe#getResultItem(RegistryAccess)` | Change all callers, including JEI display code and game tests. |
| `RecipeManager#getRecipeFor(type, RecipeInput, level)` | `RecipeManager#getRecipeFor(type, Container, level)` | Adapt the input object before lookup. |
| 1.21.1 recipe data generators under `net.neoforged.neoforge.client` | Forge 47 `net.minecraftforge.common.data` and vanilla `net.minecraft.data.recipes` providers | Rewire the data run and use the 1.20.1 provider constructors. |

## Registry lookup and holders

| 1.21.1 API | 1.20.1 Forge API | Porting action |
| --- | --- | --- |
| `BuiltInRegistries.ITEM.get(ResourceLocation)` | Same vanilla `BuiltInRegistries.ITEM` lookup | The lookup itself is usually reusable after fixing `ResourceLocation` construction. |
| `HolderLookup.Provider` in block entity persistence | `RegistryAccess` or the 1.20.1 block entity persistence signature | Change `saveAdditional`, `loadAdditional`, `getUpdateTag` and packet handlers as a group. |
| `HolderGetter` and `Holder.Reference` from the 1.21.1 data flow | 1.20.1 holder APIs with older provider wiring | Rebuild data provider lookups around the 1.20.1 `RegistryAccess` and bootstrap types. |
| NeoForge registry registration helpers for custom types | Forge `DeferredRegister`, `RegistryObject`, or `RegisterEvent` | Custom recipe serializers, menus, block entities, particles and worldgen types each need their Forge registry key. |

## Data packs and generated data

| 1.21.1 NeoForge mainline | 1.20.1 Forge replacement | Porting action |
| --- | --- | --- |
| `src/main/resources/data/<modid>/recipe/...` | `src/main/resources/data/<modid>/recipes/...` for vanilla recipe JSON | Verify folder names. The 1.20.1 vanilla loader expects `recipes` for recipe JSON. |
| `src/generated/resources` wired through the NeoForge ModDev plugin | ForgeGradle `runData` output under `src/generated/resources` | Keep generated resources separate and add them to the Forge resource source set if generators are added. |
| NeoForge data provider packages and event wiring | Forge `GatherDataEvent` and `net.minecraftforge.common.data` providers | Register providers on the Forge event bus and pass `PackOutput`, `CompletableFuture<HolderLookup.Provider>` and existing-file helpers as required. |
| 1.21.1 registry bootstrap code for worldgen | Forge 47 `DeferredRegister` plus vanilla bootstrap classes | Worldgen JSON and Java bootstrap code are coupled to the target version. Port configured and placed features as a separate slice. |
| NeoForge reload listeners and server data events | Forge `AddReloadListenerEvent` and server lifecycle events | Move datapack reload listeners to the Forge event bus. Avoid client-only registration for server data. |
| NeoForge `DataPackRegistryEvent.NewRegistry` | Forge 1.20.1 custom registry setup using the available Forge registry event path | Confirm whether the target type can be a normal Forge registry. If it is a vanilla datapack registry, use the 1.20.1 bootstrap path rather than copying the 1.21.1 event. |

## Capabilities, Curios, JEI, Create and Flywheel

* NeoForge capability registration through `RegisterCapabilitiesEvent` and the
  NeoForge `Capabilities` keys must be rewritten for Forge capability
  providers, `CapabilityManager` and Forge's capability event signatures.
* Curios remains a separate mod API. Keep Curios-specific imports behind a
  Forge source set or a small adapter and use the 1.20.1 Forge artifact.
* JEI 1.20.1 uses the JEI 15 API family. The plugin entry point, recipe
  categories and ingredient registration must use the Forge API artifact for
  1.20.1.
* Create 6.0.x and Flywheel 1.0.x on the 1.20.1 Maven line are separate
  compatibility targets. Kinetic block entities, Ponder registration and
  Flywheel rendering code need a dedicated adapter. The 1.21.1 Create 6.x
  package set cannot be assumed source-compatible.
