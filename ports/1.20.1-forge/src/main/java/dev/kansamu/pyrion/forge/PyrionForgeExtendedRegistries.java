package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.guide.WorkshopGuideItem;
import dev.kansamu.pyrion.forge.guide.WorkshopWrenchItem;
import dev.kansamu.pyrion.forge.machine.PyrionPipeBlock;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Fallback registrations for content that is loader-neutral in the mainline
 * and does not require a custom Forge capability or menu.
 *
 * These entries keep the 1.20.1 survival line coherent while the specialized
 * machine, combat and world-generation slices are migrated independently.
 */
public final class PyrionForgeExtendedRegistries {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, PyrionIds.MOD_ID);
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, PyrionIds.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB, PyrionIds.MOD_ID);

    public static final RegistryObject<Item> GROVE_PAGE = simpleItem("grove_page");
    public static final RegistryObject<Item> MOTH_PAGE = simpleItem("moth_page");
    public static final RegistryObject<Item> WRENCH = ITEMS.register("wrench", WorkshopWrenchItem::new);
    public static final RegistryObject<Item> PYRION_TOTEM = simpleItem("pyrion_totem");
    public static final RegistryObject<Item> WORKSHOP_GUIDE = ITEMS.register("workshop_guide", WorkshopGuideItem::new);
    public static final RegistryObject<Item> RESEARCH_NOTE = simpleItem("research_note");
    public static final RegistryObject<Item> PYRION_COMPASS = simpleItem("pyrion_compass");
    public static final RegistryObject<Item> WIND_PENDANT = simpleItem("wind_pendant");
    public static final RegistryObject<Item> ANTLER_PENDANT = simpleItem("antler_pendant");
    public static final RegistryObject<Item> AMBER_BRACELET = simpleItem("amber_bracelet");
    public static final RegistryObject<Item> RING_IRON_CUFF = simpleItem("ring_iron_cuff");
    public static final RegistryObject<Item> TIDE_CONCH = simpleItem("tide_conch");
    public static final RegistryObject<Item> RESONANT_FRUIT = simpleItem("resonant_fruit");
    public static final RegistryObject<Item> GLOWFRUIT = simpleItem("glowfruit");

    public static final RegistryObject<Block> SAP_KNOT = simpleBlock("sap_knot", MapColor.COLOR_GREEN);
    public static final RegistryObject<Block> CLAY_SHELL = simpleBlock("clay_shell", MapColor.COLOR_BROWN);
    public static final RegistryObject<Block> CICADA_SHELL = simpleBlock("cicada_shell", MapColor.COLOR_BROWN);
    public static final RegistryObject<Block> FIG_CICADA = simpleBlock("fig_cicada", MapColor.COLOR_GREEN);
    public static final RegistryObject<Block> APRICOT_BRACKET = simpleBlock("apricot_bracket", MapColor.COLOR_ORANGE);
    public static final RegistryObject<Block> LANTERN_BED = simpleBlock("lantern_bed", MapColor.COLOR_YELLOW);
    public static final RegistryObject<Block> HANGING_SHOOT = simpleBlock("hanging_shoot", MapColor.COLOR_GREEN);
    public static final RegistryObject<Block> CAVE_LAMP = lightBlock("cave_lamp", MapColor.COLOR_GRAY, 12);
    public static final RegistryObject<Block> DRIFTFRUIT = simpleBlock("driftfruit", MapColor.COLOR_ORANGE);
    public static final RegistryObject<Block> STRANDED_FRUIT = simpleBlock("stranded_fruit", MapColor.COLOR_ORANGE);
    public static final RegistryObject<Block> FRUIT_HUSK = simpleBlock("fruit_husk", MapColor.COLOR_BROWN);
    public static final RegistryObject<Block> HUSK_LAMP = lightBlock("husk_lamp", MapColor.COLOR_BROWN, 12);
    public static final RegistryObject<Block> BENT_REED = simpleBlock("bent_reed", MapColor.COLOR_GREEN);
    public static final RegistryObject<Block> CUPLEAF = simpleBlock("cupleaf", MapColor.COLOR_GREEN);
    public static final RegistryObject<Block> WIND_FLAX = simpleBlock("wind_flax", MapColor.COLOR_GREEN);
    public static final RegistryObject<Block> CHIME_STONE = simpleBlock("chime_stone", MapColor.COLOR_CYAN);
    public static final RegistryObject<Block> FORGE_SEAL = simpleBlock("forge_seal", MapColor.COLOR_GRAY);
    public static final RegistryObject<Block> CROWN_STONE = simpleBlock("crown_stone", MapColor.COLOR_GRAY);
    public static final RegistryObject<Block> STAG_TROPHY = simpleBlock("stag_trophy", MapColor.COLOR_BROWN);
    public static final RegistryObject<Block> GOLEM_TROPHY = simpleBlock("golem_trophy", MapColor.COLOR_GRAY);
    public static final RegistryObject<Block> ROOT_BLOOM = simpleBlock("root_bloom", MapColor.COLOR_GREEN);
    public static final RegistryObject<Block> TRAIL_POST = simpleBlock("trail_post", MapColor.COLOR_BROWN);
    public static final RegistryObject<Block> SPUR_POST = simpleBlock("spur_post", MapColor.COLOR_BROWN);
    public static final RegistryObject<Block> GROVE_SILL = simpleBlock("grove_sill", MapColor.COLOR_BROWN);
    public static final RegistryObject<Block> WATER_WHEEL = simpleBlock("water_wheel", MapColor.COLOR_CYAN);
    public static final RegistryObject<Block> DRIVE_SHAFT = simpleBlock("drive_shaft", MapColor.COLOR_GRAY);
    public static final RegistryObject<Block> GEARBOX = simpleBlock("gearbox", MapColor.COLOR_GRAY);
    public static final RegistryObject<Block> SAIL_HUB = simpleBlock("sail_hub", MapColor.COLOR_CYAN);
    public static final RegistryObject<Block> PRECISION_SAIL_HUB = simpleBlock("precision_sail_hub", MapColor.COLOR_CYAN);
    public static final RegistryObject<Block> MIST_DUCT = simpleBlock("mist_duct", MapColor.COLOR_CYAN);
    public static final RegistryObject<Block> MIST_STILL = simpleBlock("mist_still", MapColor.COLOR_CYAN);
    public static final RegistryObject<Block> SAIL_SPAR = simpleBlock("sail_spar", MapColor.COLOR_BROWN);
    public static final RegistryObject<Block> SAIL_CANVAS = simpleBlock("sail_canvas", MapColor.SNOW);
    public static final RegistryObject<Block> HAND_CRANK = simpleBlock("hand_crank", MapColor.COLOR_GRAY);
    public static final RegistryObject<Block> PYRION_PIPE = BLOCKS.register(
            "pyrion_pipe",
            () -> new PyrionPipeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN)
                    .strength(1.2F, 3.0F)
                    .sound(SoundType.METAL)));
    public static final RegistryObject<Item> PYRION_PIPE_ITEM = ITEMS.register(
            "pyrion_pipe",
            () -> new BlockItem(PYRION_PIPE.get(), new Item.Properties()));

    public static final RegistryObject<CreativeModeTab> EXTENDED_TAB = TABS.register(
            "pyrion_extended",
            () -> CreativeModeTab.builder()
                    .title(net.minecraft.network.chat.Component.translatable("itemGroup.pyrion_extended"))
                    .icon(() -> GROVE_PAGE.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        ITEMS.getEntries().forEach(entry -> output.accept(entry.get()));
                        BLOCKS.getEntries().forEach(entry -> output.accept(entry.get()));
                    })
                    .build());

    private static RegistryObject<Item> simpleItem(String id) {
        return ITEMS.register(id, () -> new Item(new Item.Properties()));
    }

    private static RegistryObject<Block> simpleBlock(String id, MapColor color) {
        RegistryObject<Block> block = BLOCKS.register(id, () -> new Block(
                BlockBehaviour.Properties.of()
                        .mapColor(color)
                        .strength(1.5F, 3.0F)
                        .sound(SoundType.STONE)));
        ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static RegistryObject<Block> lightBlock(String id, MapColor color, int light) {
        RegistryObject<Block> block = BLOCKS.register(id, () -> new Block(
                BlockBehaviour.Properties.of()
                        .mapColor(color)
                        .strength(1.0F)
                        .sound(SoundType.WOOD)
                        .lightLevel(state -> light)));
        ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private PyrionForgeExtendedRegistries() {
    }
}
