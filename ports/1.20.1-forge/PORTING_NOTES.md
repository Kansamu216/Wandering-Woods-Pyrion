# 1.20.1 Forge port notes

## Pinned toolchain

| Component | Version |
| --- | --- |
| Minecraft | 1.20.1 |
| Forge | 47.4.20 |
| Java | 17 |
| Gradle wrapper | copied from the mainline wrapper, Gradle version is reported by `gradlew --version` |
| Create | 6.0.8-291 |
| Curios | 5.14.1+1.20.1 |
| JEI common API | 15.75.0.244 |
| JEI Forge API | 15.75.0.244 |
| Flywheel Forge artifact | 1.0.6 |

Create, Curios, JEI and Flywheel are recorded as optional API coordinates.
The default `build` task does not resolve them, which keeps the minimum
project buildable offline. Add `-PwithOptionalApis` when the API jars have
been provisioned locally or network access is allowed.

## Shared source boundary

`dev.kansamu.pyrion.shared` contains identifiers and contracts that can be
reused by another loader line. `dev.kansamu.pyrion.forge` contains Forge
registration and lifecycle code. Future shared gameplay code should depend on
the shared package and receive loader services through small adapters.

The first implementation slice uses these source directories, all aggregated
into the Forge `main` source set by `build.gradle`.

| Source directory | Boundary |
| --- | --- |
| `src/common/java` | Java 17 logic and value objects with no Minecraft or loader imports |
| `src/forge1201/java` | Forge 47 and Minecraft 1.20.1 adapters |
| `src/main/java` | Existing Forge bootstrap, registries and verification entry point |

The migrated shared modules are `AxleMotion` for deterministic RPM and angle
integration, `WindeyeShape` for procedural local shape generation and
`WorkshopParts` for model part descriptors. `ChargeState`, `ChargeRules` and
`ItemStateAdapter` define the item-state boundary. `ForgeItemStateAdapter`
implements that boundary with `ItemStack` NBT fields.

The adapter contract is intentionally small.

```java
ChargeState read(S stack, int baseCapacity);
void write(S stack, ChargeState state);
```

Shared rules never read `ItemStack`, `DataComponentType`, `CompoundTag` or
loader capability types. A future NeoForge source directory can provide its
own implementation without changing `ChargeRules`.

## Offline verification

The shared verification entry point checks the motion ramp, procedural passage,
model part counts and charge transitions.

```text
.\gradlew.bat --offline clean compileJava portingVerification
.\gradlew.bat --offline build
```

The build JVM in this environment is Microsoft OpenJDK 25.0.3 because the
selected ForgeGradle Mavenizer requires Java 25. Java compilation uses
`--release 17`, and the resulting classes have class file major version 61.

## API differences that cannot be copied directly from 1.21.1 NeoForge

- `@Mod` bootstrap uses `FMLJavaModLoadingContext` and `net.minecraftforge`
  event buses instead of the NeoForge package and lifecycle APIs.
- `DeferredRegister` uses `ForgeRegistries` and `RegistryObject` instead of
  NeoForge's typed `DeferredRegister.Blocks`, `DeferredRegister.Items` and
  `DeferredBlock`.
- 1.21.1 data components such as `DataComponentType`,
  `ItemContainerContents`, `Codec` persistence and stream codecs have no
  source-compatible 1.20.1 equivalent. They need NBT capability or item
  stack tag adapters.
- NeoForge `Capabilities` and `RegisterCapabilitiesEvent` use different
  packages and registration signatures. The 1.20.1 line needs Forge
  capability providers and `CapabilityManager` based adapters.
- `BlockBehaviour.Properties.ofFullCopy` is a 1.21.1 API. 1.20.1 blocks need
  explicit `BlockBehaviour.Properties.of()` settings or a compatibility
  helper.
- `ResourceLocation.fromNamespaceAndPath` is a 1.21.1 API. 1.20.1 uses the
  constructor or `ResourceLocation.tryParse`.
- 1.21.1 item tooltip methods use `TooltipContext`. 1.20.1 code uses the
  older tooltip signature.
- NeoForge fluid type, particle, menu, biome and worldgen registration
  helpers have different registry keys and event wiring in Forge 47.x.
- The mainline's Flywheel/Create bindings target Create 6.x and the 1.21.1
  rendering and kinetic APIs. The 1.20.1 Maven line currently exposes Create
  6.0.x and Flywheel 1.0.x, but their package and lifecycle contracts still
  need a separate adapter layer.
