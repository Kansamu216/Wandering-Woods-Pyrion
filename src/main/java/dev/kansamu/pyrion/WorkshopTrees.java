package dev.kansamu.pyrion;

import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.neoforged.neoforge.registries.DeferredBlock;

final class WorkshopTrees {
    static final WorkshopTrees REDHEART = new WorkshopTrees("redheart");
    static final WorkshopTrees JADEVEIN = new WorkshopTrees("jadevein");
    static final WorkshopTrees BANNERFIG = new WorkshopTrees("bannerfig");
    static final WorkshopTrees CLOUDCROWN = new WorkshopTrees("cloudcrown");
    static final DeferredBlock<RotatedPillarBlock> CLOUDCROWN_WOOD = Pyrion.BLOCKS.register("cloudcrown_wood",
            () -> new RotatedPillarBlock(Properties.ofFullCopy(Blocks.OAK_WOOD)));
    static final DeferredBlock<LeafdropVine> LEAFDROP = Pyrion.BLOCKS.register("leafdrop_vine", LeafdropVine::new);
    static final DeferredBlock<FanFern> FAN_FERN = Pyrion.BLOCKS.register("fan_fern",
            () -> new FanFern(Properties.ofFullCopy(Blocks.FERN)));
    static final WorkshopTrees COPPERPINE = new WorkshopTrees("copperpine");
    static final WorkshopTrees SILVERWILLOW = new WorkshopTrees("silverwillow");
    static final WorkshopTrees INKPLUME = new WorkshopTrees("inkplume");
    static final WorkshopTrees HONEYPLUM = new WorkshopTrees("honeyplum");
    static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> GRIP =
            Pyrion.ITEMS.registerSimpleItem("redheart_grip");

    static final DeferredBlock<AmberTasselBlock> TASSEL = Pyrion.BLOCKS.register("amber_tassel", AmberTasselBlock::new);

    final DeferredBlock<RotatedPillarBlock> log;
    final DeferredBlock<Block> planks;
    final DeferredBlock<LeavesBlock> leaves;
    final DeferredBlock<SaplingBlock> sapling;

    private WorkshopTrees(String name) {
        ResourceKey<ConfiguredFeature<?, ?>> tree = ResourceKey.create(Registries.CONFIGURED_FEATURE, Pyrion.id(name));
        TreeGrower grower = new TreeGrower(Pyrion.id(name).toString(), Optional.empty(), Optional.of(tree), Optional.empty());
        log = Pyrion.BLOCKS.register(name + "_log", () -> new RotatedPillarBlock(Properties.ofFullCopy(Blocks.OAK_LOG)));
        planks = name.equals("jadevein")
                ? Pyrion.BLOCKS.<Block>register(name + "_planks", () -> new GroveThreshold.Board(Properties.ofFullCopy(Blocks.OAK_PLANKS)))
                : Pyrion.BLOCKS.registerSimpleBlock(name + "_planks", Properties.ofFullCopy(Blocks.OAK_PLANKS));
        leaves = Pyrion.BLOCKS.register(name + "_leaves", () -> name.equals("honeyplum") || name.equals("silverwillow")
                ? new CrownLeaves() : new LeavesBlock(Properties.ofFullCopy(Blocks.OAK_LEAVES)));
        sapling = Pyrion.BLOCKS.register(name + "_sapling", () -> new SaplingBlock(grower, Properties.ofFullCopy(Blocks.OAK_SAPLING)));
    }

    void registerItems() {
        Pyrion.ITEMS.registerSimpleBlockItem(log);
        Pyrion.ITEMS.registerSimpleBlockItem(planks);
        Pyrion.ITEMS.registerSimpleBlockItem(leaves);
        Pyrion.ITEMS.registerSimpleBlockItem(sapling);
    }

    void display(CreativeModeTab.Output output) {
        output.accept(sapling.get());
        output.accept(log.get());
        output.accept(planks.get());
        output.accept(leaves.get());
    }
}
