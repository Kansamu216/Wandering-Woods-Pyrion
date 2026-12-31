package dev.kansamu.pyrion;

import java.util.EnumSet;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

final class WoodlandFauna extends PathfinderMob {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Pyrion.ID);
    static final Supplier<EntityType<CaveHunter>> SKITTER = hunter("split_shell", .95f, .68f);
    static final Supplier<EntityType<CaveHunter>> SPORECAP = hunter("sporecap", .85f, 1.32f);
    static final Supplier<EntityType<CaveHunter>> SLATEBACK = hunter("slateback", 1.25f, 1.14f);
    static final Supplier<EntityType<CaveHunter>> THORNTONGUE = hunter("thorntongue", .96f, .76f);
    static final Supplier<EntityType<CaveHunter>> BELL_WRAITH = hunter("bell_wraith", .78f, 1.56f);
    static final Supplier<EntityType<ForestGrazer>> DOE = grazer("dapple_doe", .85f, 1.46f);
    static final Supplier<EntityType<ForestGrazer>> TORTOISE = grazer("garden_tortoise", 1.06f, .72f);
    static final Supplier<EntityType<ReefRay>> RAY = TYPES.register("reef_ray", () ->
            EntityType.Builder.<ReefRay>of(ReefRay::new, MobCategory.WATER_CREATURE)
                    .sized(4.6f, 1.12f).clientTrackingRange(10).updateInterval(2)
                    .build(Pyrion.id("reef_ray").toString()));
    static final Supplier<EntityType<Goldsail>> GOLDSAIL = TYPES.register("goldsail", () ->
            EntityType.Builder.<Goldsail>of(Goldsail::new, MobCategory.WATER_AMBIENT)
                    .sized(.55f, .45f).clientTrackingRange(5).updateInterval(2)
                    .build(Pyrion.id("goldsail").toString()));
    static final Supplier<Item> GOLDSAIL_BUCKET = Pyrion.ITEMS.register("goldsail_bucket", () ->
            new MobBucketItem(GOLDSAIL.get(), Fluids.WATER, SoundEvents.BUCKET_EMPTY_FISH, new Item.Properties().stacksTo(1)));
    static final Supplier<EntityType<LossaFauna>> VEIL_CUTTLE = TYPES.register("veil_cuttle", () ->
            EntityType.Builder.<LossaFauna>of(LossaFauna::new, MobCategory.WATER_CREATURE)
                    .sized(.76f, .48f).clientTrackingRange(6).updateInterval(2)
                    .build(Pyrion.id("veil_cuttle").toString()));
    static final Supplier<EntityType<LossaFauna.Trenchjaw>> TRENCHJAW = TYPES.register("trenchjaw", () ->
            EntityType.Builder.<LossaFauna.Trenchjaw>of(LossaFauna.Trenchjaw::new, MobCategory.MONSTER)
                    .sized(.72f, .56f).clientTrackingRange(6).updateInterval(2)
                    .build(Pyrion.id("trenchjaw").toString()));
    private static final java.util.List<Supplier<Item>> WILD_EGGS = java.util.List.of(
            egg(GOLDSAIL, "goldsail", 0xffba47, 0x203864),
            egg(VEIL_CUTTLE, "veil_cuttle", 0x2c8c97, 0xffdc9b),
            egg(TRENCHJAW, "trenchjaw", 0x232346, 0xf77b46),
            egg(SLATEBACK, "slateback", 0x343347, 0xeab350), egg(THORNTONGUE, "thorntongue", 0x5b8750, 0xdc5538),
            egg(BELL_WRAITH, "bell_wraith", 0x46325b, 0xc99ff7), egg(DOE, "dapple_doe", 0xb7622b, 0xffdda6),
            egg(TORTOISE, "garden_tortoise", 0x536738, 0xfac650), egg(RAY, "reef_ray", 0x232e59, 0xb8e7df));

    private static Supplier<EntityType<ForestGrazer>> grazer(String id, float width, float height) {
        return TYPES.register(id, () -> EntityType.Builder.<ForestGrazer>of(ForestGrazer::new, MobCategory.CREATURE)
                .sized(width, height).clientTrackingRange(7).build(Pyrion.id(id).toString()));
    }

    private static Supplier<Item> egg(Supplier<? extends EntityType<? extends Mob>> type, String id, int shell, int spots) {
        return Pyrion.ITEMS.register(id + "_spawn_egg", () -> new DeferredSpawnEggItem(type, shell, spots, new Item.Properties()));
    }

    static final Supplier<EntityType<ForgeGolem>> GOLEM = TYPES.register("forge_golem", () ->
            EntityType.Builder.<ForgeGolem>of(ForgeGolem::new, MobCategory.MONSTER)
                    .sized(2.25f, 4.15f).clientTrackingRange(12).updateInterval(1)
                    .build(Pyrion.id("forge_golem").toString()));
    static final Supplier<EntityType<CrownStag>> STAG = TYPES.register("crown_stag", () ->
            EntityType.Builder.<CrownStag>of(CrownStag::new, MobCategory.MONSTER)
                    .sized(1.9f, 2.75f).clientTrackingRange(10).updateInterval(2)
                    .build(Pyrion.id("crown_stag").toString()));
    private static final Supplier<Item> SKITTER_EGG = Pyrion.ITEMS.register("split_shell_spawn_egg",
            () -> new DeferredSpawnEggItem(SKITTER, 0x373342, 0xefa24b, new Item.Properties()));
    private static final Supplier<Item> SPORECAP_EGG = Pyrion.ITEMS.register("sporecap_spawn_egg",
            () -> new DeferredSpawnEggItem(SPORECAP, 0x98454b, 0xf4dc9d, new Item.Properties()));

    private static Supplier<EntityType<CaveHunter>> hunter(String name, float width, float height) {
        return TYPES.register(name, () -> EntityType.Builder.<CaveHunter>of(CaveHunter::new, MobCategory.MONSTER)
                .sized(width, height).clientTrackingRange(7).updateInterval(2).build(Pyrion.id(name).toString()));
    }
    static final Supplier<EntityType<WoodlandFauna>> CRAB = create("shell_crab", .79f, .58f);
    static final Supplier<EntityType<WoodlandFauna>> BEETLE = create("sap_beetle", .56f, .42f);
    static final Supplier<EntityType<BrushAnimal>> BOAR = brush("bark_boar", 1.12f, .95f);
    static final Supplier<EntityType<BrushAnimal>> HARE = brush("silk_hare", .58f, .68f);
    static final Supplier<EntityType<MossBadger>> BADGER = TYPES.register("moss_badger", () ->
            EntityType.Builder.of(MossBadger::new, MobCategory.CREATURE).sized(.86f, .65f)
                    .clientTrackingRange(6).build(Pyrion.id("moss_badger").toString()));
    private static final Supplier<Item> BADGER_EGG = Pyrion.ITEMS.register("moss_badger_spawn_egg",
            () -> new DeferredSpawnEggItem(BADGER, 0x413d39, 0xe8b853, new Item.Properties()));
    private static final Supplier<Item> BOAR_EGG = Pyrion.ITEMS.register("bark_boar_spawn_egg",
            () -> new DeferredSpawnEggItem(BOAR, 0x56342a, 0xb8864e, new Item.Properties()));
    private static final Supplier<Item> HARE_EGG = Pyrion.ITEMS.register("silk_hare_spawn_egg",
            () -> new DeferredSpawnEggItem(HARE, 0xb18a67, 0xffedd2, new Item.Properties()));

    private static Supplier<EntityType<BrushAnimal>> brush(String name, float width, float height) {
        return TYPES.register(name, () -> EntityType.Builder.<BrushAnimal>of(BrushAnimal::new, MobCategory.CREATURE)
                .sized(width, height).clientTrackingRange(6).build(Pyrion.id(name).toString()));
    }

    static final Supplier<EntityType<CanopyGlider>> GLIDER = TYPES.register("pouch_glider", () ->
            EntityType.Builder.<CanopyGlider>of(CanopyGlider::new, MobCategory.CREATURE)
                    .sized(.59f, .48f).clientTrackingRange(6).updateInterval(2).build(Pyrion.id("pouch_glider").toString()));
    private static final Supplier<Item> GLIDER_EGG = Pyrion.ITEMS.register("pouch_glider_spawn_egg",
            () -> new DeferredSpawnEggItem(GLIDER, 0x834535, 0xffdc98, new Item.Properties()));
    private static final Supplier<Item> CRAB_EGG = Pyrion.ITEMS.register("shell_crab_spawn_egg",
            () -> new DeferredSpawnEggItem(CRAB, 0x953C2C, 0xE8BF87, new Item.Properties()));
    private static final Supplier<Item> BEETLE_EGG = Pyrion.ITEMS.register("sap_beetle_spawn_egg",
            () -> new DeferredSpawnEggItem(BEETLE, 0x39282A, 0xE49334, new Item.Properties()));

    private static Supplier<EntityType<WoodlandFauna>> create(String name, float width, float height) {
        return TYPES.register(name, () -> EntityType.Builder.<WoodlandFauna>of(WoodlandFauna::new, MobCategory.CREATURE)
                .sized(width, height).clientTrackingRange(6).build(Pyrion.id(name).toString()));
    }

    static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener(WoodlandFauna::attributes);
        bus.addListener(WoodlandFauna::placements);
    }

    static void eggs(CreativeModeTab.Output output) {
        output.accept(GOLDSAIL_BUCKET.get());
        WILD_EGGS.forEach(egg -> output.accept(egg.get()));
        output.accept(SKITTER_EGG.get());
        output.accept(SPORECAP_EGG.get());
        output.accept(CRAB_EGG.get());
        output.accept(BEETLE_EGG.get());
        output.accept(GLIDER_EGG.get());
        output.accept(BOAR_EGG.get());
        output.accept(HARE_EGG.get());
        output.accept(BADGER_EGG.get());
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(GOLDSAIL.get(), Goldsail.createAttributes().build());
        event.put(VEIL_CUTTLE.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 9).build());
        event.put(TRENCHJAW.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 12)
                .add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.FOLLOW_RANGE, 8).build());
        event.put(RAY.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 42)
                .add(Attributes.MOVEMENT_SPEED, .16).build());
        event.put(SKITTER.get(), CaveHunter.attributes(false));
        event.put(SPORECAP.get(), CaveHunter.attributes(true));
        event.put(SLATEBACK.get(), CaveHunter.traits(34, 6, .16, 10));
        event.put(THORNTONGUE.get(), CaveHunter.traits(16, 3, .24, 0));
        event.put(BELL_WRAITH.get(), CaveHunter.traits(19, 4, .27, 2));
        event.put(DOE.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 12).add(Attributes.MOVEMENT_SPEED, .29).build());
        event.put(TORTOISE.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.ARMOR, 7)
                .add(Attributes.MOVEMENT_SPEED, .14).build());
        event.put(GOLEM.get(), ForgeGolem.attributes());
        event.put(STAG.get(), CrownStag.attributes());
        event.put(BADGER.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 14)
                .add(Attributes.MOVEMENT_SPEED, .23).add(Attributes.ATTACK_DAMAGE, 2).build());
        event.put(BOAR.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 18)
                .add(Attributes.MOVEMENT_SPEED, .24).add(Attributes.ATTACK_DAMAGE, 3).build());
        event.put(HARE.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 6)
                .add(Attributes.MOVEMENT_SPEED, .29).build());
        event.put(GLIDER.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 6).add(Attributes.MOVEMENT_SPEED, .22).build());
        event.put(CRAB.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 8).add(Attributes.MOVEMENT_SPEED, .19).build());
        event.put(BEETLE.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 4).add(Attributes.MOVEMENT_SPEED, .24).build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        for (var type : java.util.List.of(SKITTER.get(), SPORECAP.get(),
                SLATEBACK.get(), THORNTONGUE.get(), BELL_WRAITH.get())) {
            event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    CaveHunter::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
        for (var type : java.util.List.of(DOE.get(), TORTOISE.get())) {
            event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (entity, world, reason, pos, random) -> pos.getY() > 48 && world.getRawBrightness(pos, 0) >= 4
                            && !ArenaBoundary.contains(pos)
                            && grazerGround(entity, world.getBlockState(pos.below()))
                            && !CrownStone.within(pos.getX(), pos.getZ(), 26), RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
        event.register(BADGER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, world, reason, pos, random) -> pos.getY() < 40
                        && world.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.MOSS_BLOCK),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(GLIDER.get(), SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING,
                (type, world, reason, pos, random) -> CanopyGlider.branch(world.getBlockState(pos.below()))
                        && !ArenaBoundary.contains(pos) && world.isEmptyBlock(pos), RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(CRAB.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, world, reason, pos, random) -> {
                    var ground = world.getBlockState(pos.below());
                    if (pos.getY() < -44 && world.getBiome(pos).is(Pyrion.id("underriver"))) {
                        return ground.is(net.minecraft.tags.BlockTags.DIRT) || ground.is(net.minecraft.world.level.block.Blocks.CLAY)
                                || ground.is(net.minecraft.world.level.block.Blocks.GRAVEL);
                    }
                    return ground.is(net.minecraft.tags.BlockTags.DIRT) && world.getRawBrightness(pos, 0) >= 6;
                }, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        for (var type : java.util.List.of(BEETLE.get(), BOAR.get(), HARE.get())) {
            event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (entity, world, reason, pos, random) -> world.getRawBrightness(pos, 0) >= 6
                            && !ArenaBoundary.contains(pos) && grazerGround(entity, world.getBlockState(pos.below())),
                    RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
        event.register(GOLDSAIL.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.OCEAN_FLOOR,
                (entity, world, reason, pos, random) -> Goldsail.openShelf(world, pos),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    static boolean grazerGround(EntityType<?> type, BlockState ground) {
        if (ground.is(BlockTags.DIRT)) return true;
        if (type == HARE.get()) return ground.is(Blocks.SNOW_BLOCK) || ground.is(Pyrion.FROST_SCREE.get());
        if (type == BEETLE.get()) return ground.is(Pyrion.CINDER_BRECCIA.get())
                || ground.is(HorizonMaterials.RED_SHALE.get());
        return type == TORTOISE.get() && ground.is(HorizonMaterials.SINTER.get());
    }

    WoodlandFauna(EntityType<? extends PathfinderMob> type, Level world) {
        super(type, world);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.35));
        Ingredient lure = getType() == CRAB.get() ? Ingredient.of(Items.FLOWER_POT, Pyrion.DRIFTFRUIT.get(),
                Pyrion.STRANDED_FRUIT.get(), Pyrion.FRUIT_HUSK.get())
                : Ingredient.of(Pyrion.RING_RESIN.get(), Items.HONEYCOMB);
        goalSelector.addGoal(2, new TemptGoal(this, 1.1, lure, false));
        if (getType() == BEETLE.get()) goalSelector.addGoal(3, new VisitResin());
        if (getType() == CRAB.get()) goalSelector.addGoal(3, new MoveToBlockGoal(this, .85, 6, 2) {
            @Override protected boolean isValidTarget(net.minecraft.world.level.LevelReader level, BlockPos ground) {
                if (!level.hasChunkAt(ground) || !level.getBlockState(ground.above()).isAir()
                        || !level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) return false;
                for (var side : Direction.Plane.HORIZONTAL) {
                    var nearby = ground.above().relative(side);
                    if (level.hasChunkAt(nearby) && level.getBlockState(nearby).is(Pyrion.CUPLEAF.get())) return true;
                }
                return false;
            }
        });
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, .9));
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    private static final EntityDataAccessor<Boolean> FRUIT_SHELL =
            SynchedEntityData.defineId(WoodlandFauna.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> POT_SHELL =
            SynchedEntityData.defineId(WoodlandFauna.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> PROBING =
            SynchedEntityData.defineId(WoodlandFauna.class, EntityDataSerializers.BOOLEAN);

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FRUIT_SHELL, false);
        builder.define(POT_SHELL, false);
        builder.define(PROBING, false);
    }

    boolean wearsFruit() { return entityData.get(FRUIT_SHELL); }

    private int shellChanged = -20;

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (level().isClientSide && tickCount > 0 && (key == POT_SHELL || key == FRUIT_SHELL)
                && (wearsPot() || wearsFruit())) {
            shellChanged = tickCount;
        }
    }

    float shellPhase(float partial) {
        float t = (tickCount - shellChanged + partial) / 16f;
        return t < 1 ? t : 0;
    }

    boolean wearsPot() {
        return entityData.get(POT_SHELL);
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack offered = player.getItemInHand(hand);
        boolean fruit = offered.is(Pyrion.DRIFTFRUIT.get().asItem()) || offered.is(Pyrion.STRANDED_FRUIT.get().asItem())
                || offered.is(Pyrion.FRUIT_HUSK.get().asItem());
        if (getType() != CRAB.get() || !isAlive() || (!fruit && !offered.is(Items.FLOWER_POT))) {
            return super.mobInteract(player, hand);
        }
        if (wearsPot() || wearsFruit() || !player.mayBuild()) return InteractionResult.FAIL;
        if (!level().isClientSide) {
            // Reserve this crab before dispatching any item events, including other mods' hooks.
            entityData.set(fruit ? FRUIT_SHELL : POT_SHELL, true);
            offered.consume(1, player);
            setPersistenceRequired();
            getNavigation().stop();
            player.getInventory().placeItemBackInInventory(new ItemStack(Pyrion.CLAY_SHELL.get()));
            playSound(PyrionSounds.ANIMAL_SHELL.get(), .8f, 1.25f);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (wearsFruit()) tag.putBoolean("FruitShell", true);
        if (wearsPot()) tag.putBoolean("PotShell", true);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(FRUIT_SHELL, getType() == CRAB.get() && tag.getBoolean("FruitShell") && !tag.getBoolean("PotShell"));
        entityData.set(POT_SHELL, getType() == CRAB.get() && tag.getBoolean("PotShell"));
    }

    boolean probing() {
        return entityData.get(PROBING);
    }

    // A beetle points out ripe resin. Harvesting remains a player interaction.
    private final class VisitResin extends Goal {
        private BlockPos knot;
        private BlockPos approach;
        private Vec3 perch;
        private Vec3 resin;
        private Path route;
        private long nextSearch;
        private long leaveAt;

        VisitResin() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean accessible(BlockPos front) {
            return level().isLoaded(front) && level().getBlockState(front).getCollisionShape(level(), front).isEmpty();
        }

        @Override public boolean canUse() {
            long now = level().getGameTime();
            // GroundPathNavigation cannot plan a route until a freshly spawned beetle has landed.
            if (now < nextSearch || !onGround() || isInWater()) return false;
            nextSearch = now + 100 + random.nextInt(80);
            int attempts = 0;
            for (var pos : BlockPos.withinManhattan(blockPosition(), 7, 3, 7)) {
                if (!level().isLoaded(pos)) continue;
                var state = level().getBlockState(pos);
                if (!state.is(Pyrion.SAP_KNOT.get()) || !state.getValue(SapKnot.RIPE)) continue;
                var outside = pos.relative(state.getValue(SapKnot.FACE));
                if (!accessible(outside)) continue;
                for (int drop = 0; drop <= 2; drop++) {
                    // Stop under the resin. The knot itself has no collision, but its log does.
                    var feet = pos.below(drop);
                    if (!accessible(feet) || !level().getFluidState(feet).isEmpty()) break;
                    if (!level().getBlockState(feet.below()).isFaceSturdy(level(), feet.below(), Direction.UP)) continue;
                    route = getNavigation().createPath(feet, 0);
                    if (route != null && route.canReach()) {
                        knot = pos.immutable();
                        approach = outside.immutable();
                        perch = Vec3.atBottomCenterOf(feet);
                        // The visible knot occupies the last five texels against its supporting log.
                        resin = Vec3.atCenterOf(knot).relative(state.getValue(SapKnot.FACE), -3.0 / 16);
                        return true;
                    }
                    if (++attempts >= 3) return false;
                    break;
                }
            }
            return false;
        }

        @Override public void start() {
            leaveAt = level().getGameTime() + 180;
            getNavigation().moveTo(route, 1.05);
        }

        @Override public boolean canContinueToUse() {
            if (level().getGameTime() >= leaveAt || !level().isLoaded(knot) || isInWater()) return false;
            var state = level().getBlockState(knot);
            return state.is(Pyrion.SAP_KNOT.get()) && state.getValue(SapKnot.RIPE)
                    && knot.relative(state.getValue(SapKnot.FACE)).equals(approach) && accessible(approach)
                    && (!getNavigation().isDone() || perch.closerThan(position(), 1.4));
        }

        @Override public void tick() {
            getLookControl().setLookAt(resin.x, resin.y, resin.z, 30, 25);
            boolean arrived = onGround() && perch.closerThan(position(), .55);
            boolean visible = arrived && level().clip(new ClipContext(getEyePosition(), resin,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, WoodlandFauna.this)).getType() == HitResult.Type.MISS;
            entityData.set(PROBING, visible);
            if (arrived && !visible) leaveAt = level().getGameTime();
        }

        @Override public void stop() {
            entityData.set(PROBING, false);
            route = null;
            getNavigation().stop();
            nextSearch = level().getGameTime() + 80 + random.nextInt(80);
        }
    }
    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return getType()==CRAB.get() ? PyrionSounds.ANIMAL_CRAB.get() : PyrionSounds.ANIMAL_BEETLE.get();
    }

    @Override public int getAmbientSoundInterval() { return 280; }
}
