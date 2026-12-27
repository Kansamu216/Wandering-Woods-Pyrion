package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.common.extensions.IForgeMenuType;

import java.util.function.Supplier;

public final class PyrionForgeRegistries {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, PyrionIds.MOD_ID);
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, PyrionIds.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, PyrionIds.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, PyrionIds.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, PyrionIds.MOD_ID);

    public static final RegistryObject<Item> RAW_PYRION = registerSimpleItem(PyrionIds.RAW_PYRION);
    public static final RegistryObject<Item> CRUSHED_RAW_PYRION = registerSimpleItem(PyrionIds.CRUSHED_RAW_PYRION);
    public static final RegistryObject<Item> PYRION_STEEL_PLATE = registerSimpleItem(PyrionIds.PYRION_STEEL_PLATE);
    public static final RegistryObject<Item> PYRION_FOCUS = ITEMS.register(
            PyrionIds.PYRION_FOCUS, () -> new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> CRUCIBLE = registerSimpleItem(PyrionIds.CRUCIBLE);
    public static final RegistryObject<Item> SEALED_VIAL = registerSimpleItem(PyrionIds.SEALED_VIAL);
    public static final RegistryObject<Item> GOLEM_CORE = registerSimpleItem(PyrionIds.GOLEM_CORE);
    public static final RegistryObject<Item> PRECISION_TRANSMISSION = registerSimpleItem(PyrionIds.PRECISION_TRANSMISSION);
    public static final RegistryObject<Item> PYRION_DRIVE_CORE = registerSimpleItem(PyrionIds.PYRION_DRIVE_CORE);
    public static final RegistryObject<Item> PYRION_CRYSTAL = registerSimpleItem(PyrionIds.PYRION_CRYSTAL);
    public static final RegistryObject<Item> WOODEN_FRAME = registerSimpleItem(PyrionIds.WOODEN_FRAME);
    public static final RegistryObject<Item> WHEEL_HUB = registerSimpleItem(PyrionIds.WHEEL_HUB);
    public static final RegistryObject<Item> COPPER_BAND = registerSimpleItem(PyrionIds.COPPER_BAND);
    public static final RegistryObject<Item> COPPER_PLATE = registerSimpleItem(PyrionIds.COPPER_PLATE);
    public static final RegistryObject<Item> IRON_PLATE = registerSimpleItem(PyrionIds.IRON_PLATE);
    public static final RegistryObject<Item> FIREBRICK = registerSimpleItem(PyrionIds.FIREBRICK);
    public static final RegistryObject<Item> UNFIRED_BRICK = registerSimpleItem(PyrionIds.UNFIRED_BRICK);
    public static final RegistryObject<Item> LOOM_SILK = registerSimpleItem(PyrionIds.LOOM_SILK);
    public static final RegistryObject<Item> RING_SPRING = registerSimpleItem(PyrionIds.RING_SPRING);
    public static final RegistryObject<Item> WIND_FLOSS = registerSimpleItem(PyrionIds.WIND_FLOSS);
    public static final RegistryObject<Item> FROST_RESIN = registerSimpleItem(PyrionIds.FROST_RESIN);
    public static final RegistryObject<Item> TIDE_PEARL = registerSimpleItem(PyrionIds.TIDE_PEARL);
    public static final RegistryObject<Item> TWIN_CREST = registerSimpleItem(PyrionIds.TWIN_CREST);
    public static final RegistryObject<Item> SLUICE_PIN = registerSimpleItem(PyrionIds.SLUICE_PIN);
    public static final RegistryObject<Item> STORM_BARB = registerSimpleItem(PyrionIds.STORM_BARB);
    public static final RegistryObject<Item> RAW_RING_IRON = registerSimpleItem(PyrionIds.RAW_RING_IRON);
    public static final RegistryObject<Item> RING_IRON_INGOT = registerSimpleItem(PyrionIds.RING_IRON_INGOT);
    public static final RegistryObject<Item> RING_RESIN = registerSimpleItem(PyrionIds.RING_RESIN);
    public static final RegistryObject<Item> SULFUR_CRYSTAL = registerSimpleItem(PyrionIds.SULFUR_CRYSTAL);
    public static final RegistryObject<Item> SMITHING_HAMMER = ITEMS.register(
            PyrionIds.SMITHING_HAMMER,
            () -> new Item(new Item.Properties().durability(256)));

    public static final RegistryObject<Block> PYRION_ORE = BLOCKS.register(
            PyrionIds.PYRION_ORE,
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN)
                    .strength(3.0F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE)));
    public static final RegistryObject<Block> PYRION_BLOCK = BLOCKS.register(
            PyrionIds.PYRION_BLOCK,
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN)
                    .strength(5.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)));

    public static final RegistryObject<Block> RING_IRON_ORE = BLOCKS.register(
            PyrionIds.RING_IRON_ORE, () -> new Block(BlockBehaviour.Properties.copy(Blocks.IRON_ORE)));
    public static final RegistryObject<Block> CREEKSTONE = BLOCKS.register(
            PyrionIds.CREEKSTONE, () -> new Block(BlockBehaviour.Properties.copy(Blocks.TUFF)
                    .mapColor(MapColor.COLOR_CYAN)));
    public static final RegistryObject<Block> DUSK_SLATE = BLOCKS.register(
            PyrionIds.DUSK_SLATE, () -> new Block(BlockBehaviour.Properties.copy(Blocks.COBBLED_DEEPSLATE)
                    .mapColor(MapColor.TERRACOTTA_PURPLE)));
    public static final RegistryObject<Block> WIND_TUFF = BLOCKS.register(
            PyrionIds.WIND_TUFF, () -> new Block(BlockBehaviour.Properties.copy(Blocks.TUFF)
                    .mapColor(MapColor.SAND)));
    public static final RegistryObject<Block> GOLDEN_SOD = BLOCKS.register(
            PyrionIds.GOLDEN_SOD, () -> new Block(BlockBehaviour.Properties.copy(Blocks.ROOTED_DIRT)
                    .mapColor(MapColor.COLOR_YELLOW)
                    .sound(SoundType.GRASS)));
    public static final RegistryObject<Block> FROST_GNEISS = BLOCKS.register(
            PyrionIds.FROST_GNEISS, () -> new Block(BlockBehaviour.Properties.copy(Blocks.ANDESITE)
                    .mapColor(MapColor.TERRACOTTA_LIGHT_BLUE)));
    public static final RegistryObject<Block> BANDED_ICE = BLOCKS.register(
            PyrionIds.BANDED_ICE, () -> new Block(BlockBehaviour.Properties.copy(Blocks.PACKED_ICE)));
    public static final RegistryObject<Block> RESIN_ICE = BLOCKS.register(
            PyrionIds.RESIN_ICE, () -> new Block(BlockBehaviour.Properties.copy(Blocks.PACKED_ICE)
                    .strength(0.9F)));
    public static final RegistryObject<Block> SHELLSTONE = BLOCKS.register(
            PyrionIds.SHELLSTONE, () -> new Block(BlockBehaviour.Properties.copy(Blocks.CALCITE)));
    public static final RegistryObject<Block> TIDE_STONE = BLOCKS.register(
            PyrionIds.TIDE_STONE, () -> new Block(BlockBehaviour.Properties.copy(Blocks.PRISMARINE)));
    public static final RegistryObject<Block> PEARL_REEF = BLOCKS.register(
            PyrionIds.PEARL_REEF, () -> new Block(BlockBehaviour.Properties.copy(Blocks.PRISMARINE)
                    .lightLevel(state -> 6)));
    public static final RegistryObject<Block> GLOW_AMBER = BLOCKS.register(
            PyrionIds.GLOW_AMBER, () -> new Block(BlockBehaviour.Properties.copy(Blocks.SHROOMLIGHT)
                    .strength(0.65F)
                    .lightLevel(state -> 15)));
    public static final RegistryObject<Block> RING_BLOOM = BLOCKS.register(
            PyrionIds.RING_BLOOM, () -> new AmethystClusterBlock(
                    8,
                    2,
                    BlockBehaviour.Properties.copy(Blocks.SMALL_AMETHYST_BUD)
                            .noCollission()
                            .lightLevel(state -> 11)));
    public static final RegistryObject<Block> SHED_CROWN = BLOCKS.register(
            PyrionIds.SHED_CROWN, () -> new Block(BlockBehaviour.Properties.copy(Blocks.OAK_WOOD)
                    .noOcclusion()
                    .noCollission()
                    .lightLevel(state -> 14)));
    public static final RegistryObject<Block> RICH_PYRION_ORE = BLOCKS.register(
            PyrionIds.RICH_PYRION_ORE, () -> new Block(BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_IRON_ORE)));
    public static final RegistryObject<Block> RED_SHALE = BLOCKS.register(
            PyrionIds.RED_SHALE, () -> new Block(BlockBehaviour.Properties.copy(Blocks.TUFF)
                    .mapColor(MapColor.TERRACOTTA_RED)));
    public static final RegistryObject<Block> SINTER = BLOCKS.register(
            PyrionIds.SINTER, () -> new Block(BlockBehaviour.Properties.copy(Blocks.CALCITE)));
    public static final RegistryObject<Block> SULFUR_CRUST = BLOCKS.register(
            PyrionIds.SULFUR_CRUST, () -> new Block(BlockBehaviour.Properties.copy(Blocks.CALCITE)
                    .mapColor(MapColor.COLOR_YELLOW)));
    public static final RegistryObject<Block> TANK = BLOCKS.register(
            PyrionIds.TANK, () -> new TankBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()));

    public static final RegistryObject<Item> PYRION_ORE_ITEM = registerBlockItem(PYRION_ORE);
    public static final RegistryObject<Item> PYRION_BLOCK_ITEM = registerBlockItem(PYRION_BLOCK);
    public static final RegistryObject<Item> RING_IRON_ORE_ITEM = registerBlockItem(RING_IRON_ORE);
    public static final RegistryObject<Item> CREEKSTONE_ITEM = registerBlockItem(CREEKSTONE);
    public static final RegistryObject<Item> DUSK_SLATE_ITEM = registerBlockItem(DUSK_SLATE);
    public static final RegistryObject<Item> WIND_TUFF_ITEM = registerBlockItem(WIND_TUFF);
    public static final RegistryObject<Item> GOLDEN_SOD_ITEM = registerBlockItem(GOLDEN_SOD);
    public static final RegistryObject<Item> FROST_GNEISS_ITEM = registerBlockItem(FROST_GNEISS);
    public static final RegistryObject<Item> BANDED_ICE_ITEM = registerBlockItem(BANDED_ICE);
    public static final RegistryObject<Item> RESIN_ICE_ITEM = registerBlockItem(RESIN_ICE);
    public static final RegistryObject<Item> SHELLSTONE_ITEM = registerBlockItem(SHELLSTONE);
    public static final RegistryObject<Item> TIDE_STONE_ITEM = registerBlockItem(TIDE_STONE);
    public static final RegistryObject<Item> PEARL_REEF_ITEM = registerBlockItem(PEARL_REEF);
    public static final RegistryObject<Item> GLOW_AMBER_ITEM = registerBlockItem(GLOW_AMBER);
    public static final RegistryObject<Item> RING_BLOOM_ITEM = registerBlockItem(RING_BLOOM);
    public static final RegistryObject<Item> SHED_CROWN_ITEM = registerBlockItem(SHED_CROWN);
    public static final RegistryObject<Item> RICH_PYRION_ORE_ITEM = registerBlockItem(RICH_PYRION_ORE);
    public static final RegistryObject<Item> RED_SHALE_ITEM = registerBlockItem(RED_SHALE);
    public static final RegistryObject<Item> SINTER_ITEM = registerBlockItem(SINTER);
    public static final RegistryObject<Item> SULFUR_CRUST_ITEM = registerBlockItem(SULFUR_CRUST);
    public static final RegistryObject<Item> TANK_ITEM = registerBlockItem(TANK);
    public static final RegistryObject<BlockEntityType<TankBlockEntity>> TANK_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register(
                    PyrionIds.TANK_BLOCK_ENTITY,
                    () -> BlockEntityType.Builder.of(TankBlockEntity::new, TANK.get()).build(null));
    public static final RegistryObject<MenuType<TankMenu>> TANK_MENU =
            MENU_TYPES.register(
                    PyrionIds.TANK_MENU,
                    () -> IForgeMenuType.create(TankMenu::new));

    public static final RegistryObject<CreativeModeTab> PYRION_TAB = CREATIVE_TABS.register(
            PyrionIds.MOD_ID,
            () -> CreativeModeTab.builder()
                    .title(net.minecraft.network.chat.Component.translatable("itemGroup." + PyrionIds.MOD_ID))
                    .icon(() -> RAW_PYRION.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(RAW_PYRION.get());
                        output.accept(CRUSHED_RAW_PYRION.get());
                        output.accept(PYRION_STEEL_PLATE.get());
                        output.accept(PYRION_FOCUS.get());
                        output.accept(CRUCIBLE.get());
                        output.accept(SEALED_VIAL.get());
                        output.accept(GOLEM_CORE.get());
                        output.accept(PRECISION_TRANSMISSION.get());
                        output.accept(PYRION_DRIVE_CORE.get());
                        output.accept(PYRION_CRYSTAL.get());
                        output.accept(WOODEN_FRAME.get());
                        output.accept(WHEEL_HUB.get());
                        output.accept(COPPER_BAND.get());
                        output.accept(COPPER_PLATE.get());
                        output.accept(IRON_PLATE.get());
                        output.accept(FIREBRICK.get());
                        output.accept(UNFIRED_BRICK.get());
                        output.accept(LOOM_SILK.get());
                        output.accept(RING_SPRING.get());
                        output.accept(WIND_FLOSS.get());
                        output.accept(FROST_RESIN.get());
                        output.accept(TIDE_PEARL.get());
                        output.accept(TWIN_CREST.get());
                        output.accept(SLUICE_PIN.get());
                        output.accept(STORM_BARB.get());
                        output.accept(RAW_RING_IRON.get());
                        output.accept(RING_IRON_INGOT.get());
                        output.accept(RING_RESIN.get());
                        output.accept(SULFUR_CRYSTAL.get());
                        output.accept(SMITHING_HAMMER.get());
                        output.accept(PyrionForgeFluidRegistries.PYRION_BUCKET.get());
                        output.accept(PYRION_ORE_ITEM.get());
                        output.accept(PYRION_BLOCK_ITEM.get());
                        output.accept(RING_IRON_ORE_ITEM.get());
                        output.accept(CREEKSTONE_ITEM.get());
                        output.accept(DUSK_SLATE_ITEM.get());
                        output.accept(WIND_TUFF_ITEM.get());
                        output.accept(GOLDEN_SOD_ITEM.get());
                        output.accept(FROST_GNEISS_ITEM.get());
                        output.accept(BANDED_ICE_ITEM.get());
                        output.accept(RESIN_ICE_ITEM.get());
                        output.accept(SHELLSTONE_ITEM.get());
                        output.accept(TIDE_STONE_ITEM.get());
                        output.accept(PEARL_REEF_ITEM.get());
                        output.accept(GLOW_AMBER_ITEM.get());
                        output.accept(RING_BLOOM_ITEM.get());
                        output.accept(SHED_CROWN_ITEM.get());
                        output.accept(RICH_PYRION_ORE_ITEM.get());
                        output.accept(RED_SHALE_ITEM.get());
                        output.accept(SINTER_ITEM.get());
                        output.accept(SULFUR_CRUST_ITEM.get());
                        output.accept(TANK_ITEM.get());
                    })
                    .build());

    private static RegistryObject<Item> registerSimpleItem(String id) {
        return ITEMS.register(id, () -> new Item(new Item.Properties()));
    }

    private static RegistryObject<Item> registerBlockItem(RegistryObject<Block> block) {
        return ITEMS.register(block.getId().getPath(),
                () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private PyrionForgeRegistries() {
    }
}
