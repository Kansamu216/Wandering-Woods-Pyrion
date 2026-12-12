package dev.kansamu.pyrion;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

final class WoodlandFauna extends PathfinderMob {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Pyrion.ID);
    static final Supplier<EntityType<WoodlandFauna>> CRAB = create("shell_crab", .79f, .58f);
    static final Supplier<EntityType<WoodlandFauna>> BEETLE = create("sap_beetle", .56f, .42f);
    private static final Supplier<Item> CRAB_EGG = Pyrion.ITEMS.register("shell_crab_spawn_egg",
            () -> new DeferredSpawnEggItem(CRAB, 0x953C2C, 0xE8BF87, new Item.Properties()));
    private static final Supplier<Item> BEETLE_EGG = Pyrion.ITEMS.register("sap_beetle_spawn_egg",
            () -> new DeferredSpawnEggItem(BEETLE, 0x39282A, 0xE49334, new Item.Properties()));

    private static Supplier<EntityType<WoodlandFauna>> create(String name, float width, float height) {
        return TYPES.register(name, () -> EntityType.Builder.<WoodlandFauna>of(WoodlandFauna::new, MobCategory.CREATURE)
                .sized(width, height).clientTrackingRange(6).build(Pyrion.id(name).toString()));
    }

    static void register(IEventBus bus) {
        FerryCrab.register(bus);
        TYPES.register(bus);
        bus.addListener(WoodlandFauna::attributes);
        bus.addListener(WoodlandFauna::placements);
    }

    static void eggs(CreativeModeTab.Output output) {
        output.accept(CRAB_EGG.get());
        output.accept(BEETLE_EGG.get());
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(CRAB.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 8).add(Attributes.MOVEMENT_SPEED, .19).build());
        event.put(BEETLE.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 4).add(Attributes.MOVEMENT_SPEED, .24).build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        for (var type : java.util.List.of(CRAB, BEETLE)) {
            event.register(type.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (entity, world, reason, pos, random) -> world.getBlockState(pos.below()).is(net.minecraft.tags.BlockTags.DIRT)
                            && world.getRawBrightness(pos, 0) >= 6, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
    }

    WoodlandFauna(EntityType<? extends PathfinderMob> type, Level world) {
        super(type, world);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.35));
        Ingredient lure = getType() == CRAB.get() ? Ingredient.of(Items.FLOWER_POT)
                : Ingredient.of(Pyrion.RING_RESIN.get(), Items.HONEYCOMB);
        goalSelector.addGoal(2, new TemptGoal(this, 1.1, lure, false));
        goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, .9));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }
}
