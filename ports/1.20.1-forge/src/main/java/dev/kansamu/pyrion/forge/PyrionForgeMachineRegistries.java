package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import dev.kansamu.pyrion.forge.machine.AssemblyTableBlock;
import dev.kansamu.pyrion.forge.machine.AssemblyTableBlockEntity;
import dev.kansamu.pyrion.forge.machine.BrewPotBlock;
import dev.kansamu.pyrion.forge.machine.BrewPotBlockEntity;
import dev.kansamu.pyrion.forge.machine.ForgingTableBlock;
import dev.kansamu.pyrion.forge.machine.ForgingTableBlockEntity;
import dev.kansamu.pyrion.forge.machine.KilnBlock;
import dev.kansamu.pyrion.forge.machine.KilnBlockEntity;
import dev.kansamu.pyrion.forge.machine.SteelFurnaceBlock;
import dev.kansamu.pyrion.forge.machine.SteelFurnaceBlockEntity;
import dev.kansamu.pyrion.forge.machine.WorkshopMachineMenu;
import dev.kansamu.pyrion.forge.machine.PyrionPipeBlockEntity;
import dev.kansamu.pyrion.forge.machine.kinetics.KineticBlockEntity;
import dev.kansamu.pyrion.forge.machine.kinetics.KineticBlock;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.common.extensions.IForgeMenuType;

/**
 * Forge 1.20.1 machine registration kept separate from the existing material
 * registry. The mod event subscriber makes this slice available without
 * changing the port entry point.
 */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PyrionForgeMachineRegistries {
    public static Block KILN;
    public static Block KILN_CORE;
    public static Block STEEL_FURNACE;
    public static Block PYRION_BLAST_FURNACE;
    public static Block FORGING_TABLE;
    public static Block ASSEMBLY_TABLE;
    public static Block BREW_POT;
    public static Block WATER_WHEEL;
    public static Block DRIVE_SHAFT;
    public static Block GEARBOX;
    public static Block SAIL_HUB;
    public static Block HAND_CRANK;

    public static Item KILN_ITEM;
    public static Item KILN_CORE_ITEM;
    public static Item STEEL_FURNACE_ITEM;
    public static Item PYRION_BLAST_FURNACE_ITEM;
    public static Item FORGING_TABLE_ITEM;
    public static Item ASSEMBLY_TABLE_ITEM;
    public static Item BREW_POT_ITEM;
    public static Item WATER_WHEEL_ITEM;
    public static Item DRIVE_SHAFT_ITEM;
    public static Item GEARBOX_ITEM;
    public static Item SAIL_HUB_ITEM;
    public static Item HAND_CRANK_ITEM;

    public static BlockEntityType<KilnBlockEntity> KILN_BLOCK_ENTITY;
    public static BlockEntityType<KilnBlockEntity> KILN_CORE_BLOCK_ENTITY;
    public static BlockEntityType<SteelFurnaceBlockEntity> STEEL_FURNACE_BLOCK_ENTITY;
    public static BlockEntityType<SteelFurnaceBlockEntity> PYRION_BLAST_FURNACE_BLOCK_ENTITY;
    public static BlockEntityType<ForgingTableBlockEntity> FORGING_TABLE_BLOCK_ENTITY;
    public static BlockEntityType<AssemblyTableBlockEntity> ASSEMBLY_TABLE_BLOCK_ENTITY;
    public static BlockEntityType<BrewPotBlockEntity> BREW_POT_BLOCK_ENTITY;
    public static BlockEntityType<PyrionPipeBlockEntity> PYRION_PIPE_BLOCK_ENTITY;
    public static BlockEntityType<KineticBlockEntity> KINETIC_BLOCK_ENTITY;
    public static net.minecraft.world.inventory.MenuType<WorkshopMachineMenu> WORKSHOP_MACHINE_MENU;

    private PyrionForgeMachineRegistries() {
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        if (event.getRegistryKey().equals(ForgeRegistries.Keys.BLOCKS)) {
            ensureBlocks();
            event.register(ForgeRegistries.Keys.BLOCKS, helper -> {
                helper.register(id("kiln"), KILN);
                helper.register(id("kiln_core"), KILN_CORE);
                helper.register(id("steel_furnace"), STEEL_FURNACE);
                helper.register(id("pyrion_blast_furnace"), PYRION_BLAST_FURNACE);
                helper.register(id("forging_table"), FORGING_TABLE);
                helper.register(id("assembly_table"), ASSEMBLY_TABLE);
                helper.register(id("brew_pot"), BREW_POT);
                helper.register(id("water_wheel"), WATER_WHEEL);
                helper.register(id("drive_shaft"), DRIVE_SHAFT);
                helper.register(id("gearbox"), GEARBOX);
                helper.register(id("sail_hub"), SAIL_HUB);
                helper.register(id("hand_crank"), HAND_CRANK);
            });
        }
        if (event.getRegistryKey().equals(ForgeRegistries.Keys.ITEMS)) {
            ensureBlocks();
            ensureItems();
            event.register(ForgeRegistries.Keys.ITEMS, helper -> {
                helper.register(id("kiln"), KILN_ITEM);
                helper.register(id("kiln_core"), KILN_CORE_ITEM);
                helper.register(id("steel_furnace"), STEEL_FURNACE_ITEM);
                helper.register(id("pyrion_blast_furnace"), PYRION_BLAST_FURNACE_ITEM);
                helper.register(id("forging_table"), FORGING_TABLE_ITEM);
                helper.register(id("assembly_table"), ASSEMBLY_TABLE_ITEM);
                helper.register(id("brew_pot"), BREW_POT_ITEM);
                helper.register(id("water_wheel"), WATER_WHEEL_ITEM);
                helper.register(id("drive_shaft"), DRIVE_SHAFT_ITEM);
                helper.register(id("gearbox"), GEARBOX_ITEM);
                helper.register(id("sail_hub"), SAIL_HUB_ITEM);
                helper.register(id("hand_crank"), HAND_CRANK_ITEM);
            });
        }
        if (event.getRegistryKey().equals(ForgeRegistries.Keys.BLOCK_ENTITY_TYPES)) {
            ensureBlocks();
            ensureBlockEntities();
            event.register(ForgeRegistries.Keys.BLOCK_ENTITY_TYPES, helper -> {
                helper.register(id("kiln"), KILN_BLOCK_ENTITY);
                helper.register(id("kiln_core"), KILN_CORE_BLOCK_ENTITY);
                helper.register(id("steel_furnace"), STEEL_FURNACE_BLOCK_ENTITY);
                helper.register(id("pyrion_blast_furnace"), PYRION_BLAST_FURNACE_BLOCK_ENTITY);
                helper.register(id("forging_table"), FORGING_TABLE_BLOCK_ENTITY);
                helper.register(id("assembly_table"), ASSEMBLY_TABLE_BLOCK_ENTITY);
                helper.register(id("brew_pot"), BREW_POT_BLOCK_ENTITY);
                helper.register(id("pyrion_pipe"), PYRION_PIPE_BLOCK_ENTITY);
                helper.register(id("kinetic"), KINETIC_BLOCK_ENTITY);
            });
        }
        if (event.getRegistryKey().equals(ForgeRegistries.Keys.MENU_TYPES)) {
            WORKSHOP_MACHINE_MENU = IForgeMenuType.create(WorkshopMachineMenu::new);
            event.register(ForgeRegistries.Keys.MENU_TYPES, helper ->
                    helper.register(id("workshop_machine"), WORKSHOP_MACHINE_MENU));
        }
    }

    private static void ensureBlocks() {
        if (KILN != null) {
            return;
        }
        KILN = new KilnBlock(machineProperties(MapColor.COLOR_GRAY, 3.5F));
        KILN_CORE = new WorkshopStateBlocks.Furnace(machineProperties(MapColor.COLOR_GRAY, 3.5F), true);
        STEEL_FURNACE = new SteelFurnaceBlock(machineProperties(MapColor.COLOR_GRAY, 4.0F));
        PYRION_BLAST_FURNACE = new WorkshopStateBlocks.Furnace(machineProperties(MapColor.COLOR_GRAY, 4.0F), false);
        FORGING_TABLE = new ForgingTableBlock(machineProperties(MapColor.COLOR_BROWN, 3.0F));
        ASSEMBLY_TABLE = new AssemblyTableBlock(machineProperties(MapColor.COLOR_BROWN, 2.5F));
        BREW_POT = new BrewPotBlock(machineProperties(MapColor.COLOR_BROWN, 1.5F));
        WATER_WHEEL = new KineticBlock(KineticBlock.Kind.WATER_WHEEL, machineProperties(MapColor.COLOR_CYAN, 1.5F));
        DRIVE_SHAFT = new KineticBlock(KineticBlock.Kind.DRIVE_SHAFT, machineProperties(MapColor.COLOR_GRAY, 1.5F));
        GEARBOX = new KineticBlock(KineticBlock.Kind.GEARBOX, machineProperties(MapColor.COLOR_GRAY, 1.5F));
        SAIL_HUB = new SailHub(machineProperties(MapColor.COLOR_CYAN, 1.5F));
        HAND_CRANK = new KineticBlock(KineticBlock.Kind.HAND_CRANK, machineProperties(MapColor.COLOR_GRAY, 1.5F));
    }

    private static void ensureItems() {
        if (KILN_ITEM != null) {
            return;
        }
        KILN_ITEM = new BlockItem(KILN, new Item.Properties());
        KILN_CORE_ITEM = new BlockItem(KILN_CORE, new Item.Properties());
        STEEL_FURNACE_ITEM = new BlockItem(STEEL_FURNACE, new Item.Properties());
        PYRION_BLAST_FURNACE_ITEM = new BlockItem(PYRION_BLAST_FURNACE, new Item.Properties());
        FORGING_TABLE_ITEM = new BlockItem(FORGING_TABLE, new Item.Properties());
        ASSEMBLY_TABLE_ITEM = new BlockItem(ASSEMBLY_TABLE, new Item.Properties());
        BREW_POT_ITEM = new BlockItem(BREW_POT, new Item.Properties());
        WATER_WHEEL_ITEM = new BlockItem(WATER_WHEEL, new Item.Properties());
        DRIVE_SHAFT_ITEM = new BlockItem(DRIVE_SHAFT, new Item.Properties());
        GEARBOX_ITEM = new BlockItem(GEARBOX, new Item.Properties());
        SAIL_HUB_ITEM = new BlockItem(SAIL_HUB, new Item.Properties());
        HAND_CRANK_ITEM = new BlockItem(HAND_CRANK, new Item.Properties());
    }

    private static void ensureBlockEntities() {
        if (KILN_BLOCK_ENTITY != null) {
            return;
        }
        KILN_BLOCK_ENTITY = BlockEntityType.Builder.of(KilnBlockEntity::new, KILN).build(null);
        KILN_CORE_BLOCK_ENTITY = BlockEntityType.Builder.of(KilnBlockEntity::new, KILN_CORE).build(null);
        STEEL_FURNACE_BLOCK_ENTITY =
                BlockEntityType.Builder.of(SteelFurnaceBlockEntity::new, STEEL_FURNACE).build(null);
        PYRION_BLAST_FURNACE_BLOCK_ENTITY =
                BlockEntityType.Builder.of(SteelFurnaceBlockEntity::new, PYRION_BLAST_FURNACE).build(null);
        FORGING_TABLE_BLOCK_ENTITY =
                BlockEntityType.Builder.of(ForgingTableBlockEntity::new, FORGING_TABLE).build(null);
        ASSEMBLY_TABLE_BLOCK_ENTITY =
                BlockEntityType.Builder.of(AssemblyTableBlockEntity::new, ASSEMBLY_TABLE).build(null);
        BREW_POT_BLOCK_ENTITY =
                BlockEntityType.Builder.of(BrewPotBlockEntity::new, BREW_POT).build(null);
        PYRION_PIPE_BLOCK_ENTITY = BlockEntityType.Builder.of(
                PyrionPipeBlockEntity::new,
                PyrionForgeExtendedRegistries.PYRION_PIPE.get()).build(null);
        KINETIC_BLOCK_ENTITY = BlockEntityType.Builder.of(
                KineticBlockEntity::new,
                WATER_WHEEL, DRIVE_SHAFT, GEARBOX, SAIL_HUB, PyrionForgeExtendedRegistries.PRECISION_SAIL_HUB.get(), HAND_CRANK).build(null);
    }

    private static BlockBehaviour.Properties machineProperties(MapColor color, float strength) {
        return BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)
                .mapColor(color)
                .strength(strength, 6.0F)
                .sound(SoundType.METAL)
                .noOcclusion();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, path);
    }
}
