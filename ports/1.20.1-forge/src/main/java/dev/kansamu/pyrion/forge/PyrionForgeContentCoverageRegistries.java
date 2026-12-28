package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.anvil.BenchAnvil;
import dev.kansamu.pyrion.forge.tree.TreeBlocks;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.common.ForgeSpawnEggItem;

/** Fallback registrations for static mainline assets without a specialized Forge implementation yet. */
public final class PyrionForgeContentCoverageRegistries {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PyrionIds.MOD_ID);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, PyrionIds.MOD_ID);

    public static final RegistryObject<Block> AMBER_TASSEL = registerBlock("amber_tassel");
    public static final RegistryObject<Block> BANNERFIG_LEAVES = registerBlock("bannerfig_leaves");
    public static final RegistryObject<Block> BANNERFIG_LOG = registerBlock("bannerfig_log");
    public static final RegistryObject<Block> BANNERFIG_PLANKS = registerBlock("bannerfig_planks");
    public static final RegistryObject<Block> BANNERFIG_SAPLING = registerBlock("bannerfig_sapling");
    public static final RegistryObject<Block> BLUE_QUILL = registerBlock("blue_quill");
    public static final RegistryObject<Block> BRINEWOOD_INLAY = registerBlock("brinewood_inlay");
    public static final RegistryObject<Block> BRINEWOOD_LEAVES = registerBlock("brinewood_leaves");
    public static final RegistryObject<Block> BRINEWOOD_LOG = registerBlock("brinewood_log");
    public static final RegistryObject<Block> BRINEWOOD_PLANKS = registerBlock("brinewood_planks");
    public static final RegistryObject<Block> BRINEWOOD_SAPLING = registerBlock("brinewood_sapling");
    public static final RegistryObject<Block> CLOUD_BLOOM = registerBlock("cloud_bloom");
    public static final RegistryObject<Block> CLOUDCROWN_LEAVES = registerBlock("cloudcrown_leaves");
    public static final RegistryObject<Block> CLOUDCROWN_LOG = registerBlock("cloudcrown_log");
    public static final RegistryObject<Block> CLOUDCROWN_PLANKS = registerBlock("cloudcrown_planks");
    public static final RegistryObject<Block> CLOUDCROWN_SAPLING = registerBlock("cloudcrown_sapling");
    public static final RegistryObject<Block> CLOUDCROWN_WOOD = registerBlock("cloudcrown_wood");
    public static final RegistryObject<Block> COAL_BLOSSOM = registerBlock("coal_blossom");
    public static final RegistryObject<Block> COPPERPINE_LEAVES = registerBlock("copperpine_leaves");
    public static final RegistryObject<Block> COPPERPINE_LOG = registerBlock("copperpine_log");
    public static final RegistryObject<Block> COPPERPINE_PLANKS = registerBlock("copperpine_planks");
    public static final RegistryObject<Block> COPPERPINE_SAPLING = registerBlock("copperpine_sapling");
    public static final RegistryObject<Block> CREAM_STAR = registerBlock("cream_star");
    public static final RegistryObject<Block> CRYSTAL_ORCHID = dev.kansamu.pyrion.forge.plant.PlantBlocks.register(BLOCKS, ITEMS, "crystal_orchid");
    public static final RegistryObject<Block> DUNE_REED = registerBlock("dune_reed");
    public static final RegistryObject<Block> EMBER_TIP = registerBlock("ember_tip");
    public static final RegistryObject<Block> EMBERTHORN_INLAY = registerBlock("emberthorn_inlay");
    public static final RegistryObject<Block> EMBERTHORN_LEAVES = registerBlock("emberthorn_leaves");
    public static final RegistryObject<Block> EMBERTHORN_LOG = registerBlock("emberthorn_log");
    public static final RegistryObject<Block> EMBERTHORN_PLANKS = registerBlock("emberthorn_planks");
    public static final RegistryObject<Block> EMBERTHORN_SAPLING = registerBlock("emberthorn_sapling");
    public static final RegistryObject<Block> FAN_FERN = registerBlock("fan_fern");
    public static final RegistryObject<Block> FIG_ORCHID = registerBlock("fig_orchid");
    public static final RegistryObject<Block> FROZEN_WOOD = registerBlock("frozen_wood");
    public static final RegistryObject<Block> GIANT_STIPE = registerBlock("giant_stipe");
    public static final RegistryObject<Block> GLOW_GLASS = registerBlock("glow_glass");
    public static final RegistryObject<Block> GLOW_THREAD = dev.kansamu.pyrion.forge.plant.PlantBlocks.register(BLOCKS, ITEMS, "glow_thread");
    public static final RegistryObject<Block> GOLD_POPPY = registerBlock("gold_poppy");
    public static final RegistryObject<Block> HONEY_CAP = registerBlock("honey_cap");
    public static final RegistryObject<Block> HONEY_CAP_BLOCK = registerBlock("honey_cap_block");
    public static final RegistryObject<Block> HONEYPLUM_LEAVES = registerBlock("honeyplum_leaves");
    public static final RegistryObject<Block> HONEYPLUM_LOG = registerBlock("honeyplum_log");
    public static final RegistryObject<Block> HONEYPLUM_PLANKS = registerBlock("honeyplum_planks");
    public static final RegistryObject<Block> HONEYPLUM_SAPLING = registerBlock("honeyplum_sapling");
    public static final RegistryObject<Block> INKPLUME_LEAVES = registerBlock("inkplume_leaves");
    public static final RegistryObject<Block> INKPLUME_LOG = registerBlock("inkplume_log");
    public static final RegistryObject<Block> INKPLUME_PLANKS = registerBlock("inkplume_planks");
    public static final RegistryObject<Block> INKPLUME_SAPLING = registerBlock("inkplume_sapling");
    public static final RegistryObject<Block> JADEVEIN_LEAVES = registerBlock("jadevein_leaves");
    public static final RegistryObject<Block> JADEVEIN_LOG = registerBlock("jadevein_log");
    public static final RegistryObject<Block> JADEVEIN_PLANKS = registerBlock("jadevein_planks");
    public static final RegistryObject<Block> JADEVEIN_SAPLING = registerBlock("jadevein_sapling");
    public static final RegistryObject<Block> LANTERN_GILLS = registerBlock("lantern_gills");
    public static final RegistryObject<Block> LEAFDROP_VINE = registerBlock("leafdrop_vine");
    public static final RegistryObject<Block> LOSSA_CACHE = WorkshopStateBlocks.register(BLOCKS, ITEMS, "lossa_cache",
            WorkshopStateBlocks.LossaCache::new);
    public static final RegistryObject<Block> LOSSA_TILE = registerBlock("lossa_tile");
    public static final RegistryObject<Block> MECHANICAL_BREW_POT = WorkshopStateBlocks.register(BLOCKS, ITEMS, "mechanical_brew_pot",
            WorkshopStateBlocks.MechanicalBrewPot::new);
    public static final RegistryObject<Block> MOON_CORAL = registerBlock("moon_coral");
    public static final RegistryObject<Block> MOON_FAN = registerBlock("moon_fan");
    public static final RegistryObject<Block> MOTH_LILY = registerBlock("moth_lily");
    public static final RegistryObject<Block> NURSERY_SOIL = registerBlock("nursery_soil");
    public static final RegistryObject<Block> PEACH_BELL = registerBlock("peach_bell");
    public static final RegistryObject<Block> PEARL_LAMP = registerBlock("pearl_lamp");
    public static final RegistryObject<Block> POND_STAR = registerBlock("pond_star");
    public static final RegistryObject<Block> PYRION = registerBlock("pyrion");
    public static final RegistryObject<Block> PYRION_LANTERN = registerBlock("pyrion_lantern");
    public static final RegistryObject<Block> RAIN_CACHE = dev.kansamu.pyrion.forge.plant.PlantBlocks.register(BLOCKS, ITEMS, "rain_cache");
    public static final RegistryObject<Block> RAIN_CUP = registerBlock("rain_cup");
    public static final RegistryObject<Block> REDHEART_LEAVES = registerBlock("redheart_leaves");
    public static final RegistryObject<Block> REDHEART_LOG = registerBlock("redheart_log");
    public static final RegistryObject<Block> REDHEART_PLANKS = registerBlock("redheart_planks");
    public static final RegistryObject<Block> REDHEART_SAPLING = registerBlock("redheart_sapling");
    public static final RegistryObject<Block> REEF_WOOD = registerBlock("reef_wood");
    public static final RegistryObject<Block> RESEARCH_TABLE =
            dev.kansamu.pyrion.forge.research.ResearchTableBlock.register(BLOCKS, ITEMS);
    public static final RegistryObject<Block> RIME_BELL = registerBlock("rime_bell");
    public static final RegistryObject<Block> RIVER_RUSH = registerBlock("river_rush");
    public static final RegistryObject<Block> RUST_FROND = registerBlock("rust_frond");
    public static final RegistryObject<Block> SHELL_BRICKS = registerBlock("shell_bricks");
    public static final RegistryObject<Block> SHELL_CUP = registerBlock("shell_cup");
    public static final RegistryObject<Block> SILVERWILLOW_LEAVES = registerBlock("silverwillow_leaves");
    public static final RegistryObject<Block> SILVERWILLOW_LOG = registerBlock("silverwillow_log");
    public static final RegistryObject<Block> SILVERWILLOW_PLANKS = registerBlock("silverwillow_planks");
    public static final RegistryObject<Block> SILVERWILLOW_SAPLING = registerBlock("silverwillow_sapling");
    public static final RegistryObject<Block> SIMPLE_ANVIL = registerBlock("simple_anvil");
    public static final RegistryObject<BlockEntityType<BenchAnvil.Work>> ANVIL_WORK =
            PyrionForgeRegistries.BLOCK_ENTITY_TYPES.register("anvil_work",
                    () -> BlockEntityType.Builder.of(BenchAnvil.Work::new, SIMPLE_ANVIL.get()).build(null));
    public static final RegistryObject<Block> SKY_ROOT = registerBlock("sky_root");
    public static final RegistryObject<Block> SNOWCEDAR_INLAY = registerBlock("snowcedar_inlay");
    public static final RegistryObject<Block> SNOWCEDAR_LEAVES = registerBlock("snowcedar_leaves");
    public static final RegistryObject<Block> SNOWCEDAR_LOG = registerBlock("snowcedar_log");
    public static final RegistryObject<Block> SNOWCEDAR_PLANKS = registerBlock("snowcedar_planks");
    public static final RegistryObject<Block> SNOWCEDAR_SAPLING = registerBlock("snowcedar_sapling");
    public static final RegistryObject<Block> STEAM_VENT = registerBlock("steam_vent");
    public static final RegistryObject<Block> STONEWOOD = registerBlock("stonewood");
    public static final RegistryObject<Block> SUN_FAN = registerBlock("sun_fan");
    public static final RegistryObject<Block> SUN_SPIKE = registerBlock("sun_spike");
    public static final RegistryObject<Block> SUN_SPONGE = registerBlock("sun_sponge");
    public static final RegistryObject<Block> TIDEWILLOW_LEAVES = registerBlock("tidewillow_leaves");
    public static final RegistryObject<Block> TIDEWILLOW_LOG = registerBlock("tidewillow_log");
    public static final RegistryObject<Block> TIDEWILLOW_PLANKS = registerBlock("tidewillow_planks");
    public static final RegistryObject<Block> TIDEWILLOW_SAPLING = registerBlock("tidewillow_sapling");
    public static final RegistryObject<Block> VEIL_CAP_BLOCK = registerBlock("veil_cap_block");
    public static final RegistryObject<Block> VIAL_RACK = dev.kansamu.pyrion.forge.plant.PlantBlocks.register(BLOCKS, ITEMS, "vial_rack");
    public static final RegistryObject<Block> VIOLET_SHELF = registerBlock("violet_shelf");
    public static final RegistryObject<Block> WINDPLUM_INLAY = registerBlock("windplum_inlay");
    public static final RegistryObject<Block> WINDPLUM_LEAVES = registerBlock("windplum_leaves");
    public static final RegistryObject<Block> WINDPLUM_LOG = registerBlock("windplum_log");
    public static final RegistryObject<Block> WINDPLUM_PLANKS = registerBlock("windplum_planks");
    public static final RegistryObject<Block> WINDPLUM_SAPLING = registerBlock("windplum_sapling");
    public static final RegistryObject<Block> WOVEN_PALM = registerBlock("woven_palm");
    public static final RegistryObject<Item> ALCHEMY_PRISM = ITEMS.register("alchemy_prism", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ALEMBIC = ITEMS.register("alembic", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> AMBER_GLUE = ITEMS.register("amber_glue", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> AMPLIFY_CORE = ITEMS.register("amplify_core", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> AQUAMARINE = ITEMS.register("aquamarine", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> BARK_BOAR_SPAWN_EGG = ITEMS.register("bark_boar_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> BELL_WRAITH_SPAWN_EGG = ITEMS.register("bell_wraith_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CHAIN_CORE = ITEMS.register("chain_core", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CHIME_SAND = ITEMS.register("chime_sand", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CINDER_PLATE = ITEMS.register("cinder_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CINDER_VIAL = ITEMS.register("cinder_vial", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> DAPPLE_DOE_SPAWN_EGG = ITEMS.register("dapple_doe_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> DRIFT_PLATE = ITEMS.register("drift_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> DRIFT_VIAL = ITEMS.register("drift_vial", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ECHO_PLATE = ITEMS.register("echo_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ECHO_VIAL = ITEMS.register("echo_vial", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_BOND = ITEMS.register("essence_bond", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_BUBBLE = ITEMS.register("essence_bubble", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_CONDUCT = ITEMS.register("essence_conduct", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_CRYSTAL = ITEMS.register("essence_crystal", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_DEW = ITEMS.register("essence_dew", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_DREAM = ITEMS.register("essence_dream", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_ECHO = ITEMS.register("essence_echo", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_EMBER = ITEMS.register("essence_ember", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_FEATHER = ITEMS.register("essence_feather", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_FILTER = ITEMS.register("essence_filter", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_FLOAT = ITEMS.register("essence_float", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_GROWTH = ITEMS.register("essence_growth", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_GUIDE = ITEMS.register("essence_guide", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_HEAT = ITEMS.register("essence_heat", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_IMPRINT = ITEMS.register("essence_imprint", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_KINDLE = ITEMS.register("essence_kindle", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_LIGHT = ITEMS.register("essence_light", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_LURE = ITEMS.register("essence_lure", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_NIGHT = ITEMS.register("essence_night", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_PRESERVE = ITEMS.register("essence_preserve", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_TIDE = ITEMS.register("essence_tide", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_WARD = ITEMS.register("essence_ward", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_WARMTH = ITEMS.register("essence_warmth", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ESSENCE_WIND = ITEMS.register("essence_wind", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FEATHER_BELT = ITEMS.register("feather_belt", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FIRE_CORE = ITEMS.register("fire_core", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FLIGHT_CORE = ITEMS.register("flight_core", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GARDEN_TORTOISE_SPAWN_EGG = ITEMS.register("garden_tortoise_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GARNET = ITEMS.register("garnet", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GARNET_BRACER = ITEMS.register("garnet_bracer", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GOLDSAIL_BUCKET = ITEMS.register("goldsail_bucket", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GOLDSAIL_SPAWN_EGG = ITEMS.register("goldsail_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ICE_GEM = ITEMS.register("ice_gem", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ICE_PENDANT = ITEMS.register("ice_pendant", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> JADE = ITEMS.register("jade", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> JADE_PENDANT = ITEMS.register("jade_pendant", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> MOSS_BADGER_SPAWN_EGG = ITEMS.register("moss_badger_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> POUCH_GLIDER_SPAWN_EGG = ITEMS.register("pouch_glider_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REDHEART_GRIP = ITEMS.register("redheart_grip", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REEF_RAY_SPAWN_EGG = ITEMS.register("reef_ray_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REINFORCED_AXE = ITEMS.register("reinforced_axe", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REINFORCED_BOOTS = ITEMS.register("reinforced_boots", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REINFORCED_BOW = ITEMS.register("reinforced_bow", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REINFORCED_CHESTPLATE = ITEMS.register("reinforced_chestplate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REINFORCED_CROSSBOW = ITEMS.register("reinforced_crossbow", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REINFORCED_HELMET = ITEMS.register("reinforced_helmet", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REINFORCED_HOE = ITEMS.register("reinforced_hoe", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REINFORCED_LEGGINGS = ITEMS.register("reinforced_leggings", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REINFORCED_PICKAXE = ITEMS.register("reinforced_pickaxe", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REINFORCED_SHIELD = ITEMS.register("reinforced_shield", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REINFORCED_SHOVEL = ITEMS.register("reinforced_shovel", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REINFORCED_SPEAR = ITEMS.register("reinforced_spear", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> REINFORCED_SWORD = ITEMS.register("reinforced_sword", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> RIME_PLATE = ITEMS.register("rime_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> RIME_VIAL = ITEMS.register("rime_vial", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ROOT_SIEVE = ITEMS.register("root_sieve", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SAP_BEETLE_SPAWN_EGG = ITEMS.register("sap_beetle_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SHELL_CRAB_SPAWN_EGG = ITEMS.register("shell_crab_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SHIELD_DRIVE_FRAME = ITEMS.register("shield_drive_frame", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SHIELD_FORGE_FRAME = ITEMS.register("shield_forge_frame", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SHIELD_FRAME = ITEMS.register("shield_frame", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SILK_HARE_SPAWN_EGG = ITEMS.register("silk_hare_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SLATEBACK_SPAWN_EGG = ITEMS.register("slateback_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SPLIT_SHELL_SPAWN_EGG = ITEMS.register("split_shell_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SPORECAP_SPAWN_EGG = ITEMS.register("sporecap_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SPREAD_CORE = ITEMS.register("spread_core", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> STREAK_FLUX = ITEMS.register("streak_flux", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> STREAK_HEART = ITEMS.register("streak_heart", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> STREAK_POWDER = ITEMS.register("streak_powder", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> STREAK_STEEL_INGOT = ITEMS.register("streak_steel_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> THORNTONGUE_SPAWN_EGG = ITEMS.register("thorntongue_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TIDE_BRACELET = ITEMS.register("tide_bracelet", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TIDE_CORE = ITEMS.register("tide_core", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TIDE_PLATE = ITEMS.register("tide_plate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TOTEM_AWAKE = ITEMS.register("totem_awake", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TOTEM_FRAME = ITEMS.register("totem_frame", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TOUGH_THREAD = ITEMS.register("tough_thread", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TRENCHJAW_SPAWN_EGG = ITEMS.register(
            "trenchjaw_spawn_egg",
            () -> new ForgeSpawnEggItem(
                    () -> PyrionForgeEntityRegistries.TRENCHJAW,
                    0x263A4A,
                    0x5CE1E6,
                    new Item.Properties()));
    public static final RegistryObject<Item> TROPHY = ITEMS.register("trophy", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> VEIL_CUTTLE_SPAWN_EGG = ITEMS.register("veil_cuttle_spawn_egg", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> WARMTH_CORE = ITEMS.register("warmth_core", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> WIND_EYE = ITEMS.register("wind_eye", () -> new Item(new Item.Properties()));

    private static RegistryObject<Block> registerBlock(String id) {
        RegistryObject<Block> block = BLOCKS.register(id, () -> "simple_anvil".equals(id)
                ? new BenchAnvil() : TreeBlocks.create(id, () -> new Block(BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GRAY)
                .strength(1.5F, 3.0F)
                .sound(SoundType.STONE))));
        ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private PyrionForgeContentCoverageRegistries() { }
}
