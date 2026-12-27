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

    public static Item KILN_ITEM;
    public static Item KILN_CORE_ITEM;
    public static Item STEEL_FURNACE_ITEM;
    public static Item PYRION_BLAST_FURNACE_ITEM;
    public static Item FORGING_TABLE_ITEM;
    public static Item ASSEMBLY_TABLE_ITEM;
    public static Item BREW_POT_ITEM;

    public static BlockEntityType<KilnBlockEntity> KILN_BLOCK_ENTITY;
    public static BlockEntityType<KilnBlockEntity> KILN_CORE_BLOCK_ENTITY;
    public static BlockEntityType<SteelFurnaceBlockEntity> STEEL_FURNACE_BLOCK_ENTITY;
    public static BlockEntityType<SteelFurnaceBlockEntity> PYRION_BLAST_FURNACE_BLOCK_ENTITY;
    public static BlockEntityType<ForgingTableBlockEntity> FORGING_TABLE_BLOCK_ENTITY;
    public static BlockEntityType<AssemblyTableBlockEntity> ASSEMBLY_TABLE_BLOCK_ENTITY;
    public static BlockEntityType<BrewPotBlockEntity> BREW_POT_BLOCK_ENTITY;
    public static BlockEntityType<PyrionPipeBlockEntity> PYRION_PIPE_BLOCK_ENTITY;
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
        KILN_CORE = new KilnBlock(machineProperties(MapColor.COLOR_GRAY, 3.5F));
        STEEL_FURNACE = new SteelFurnaceBlock(machineProperties(MapColor.COLOR_GRAY, 4.0F));
        PYRION_BLAST_FURNACE = new SteelFurnaceBlock(machineProperties(MapColor.COLOR_GRAY, 4.0F));
        FORGING_TABLE = new ForgingTableBlock(machineProperties(MapColor.COLOR_BROWN, 3.0F));
        ASSEMBLY_TABLE = new AssemblyTableBlock(machineProperties(MapColor.COLOR_BROWN, 2.5F));
        BREW_POT = new BrewPotBlock(machineProperties(MapColor.COLOR_BROWN, 1.5F));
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
