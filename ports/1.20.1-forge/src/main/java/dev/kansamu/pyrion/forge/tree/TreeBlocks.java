package dev.kansamu.pyrion.forge.tree;

import dev.kansamu.pyrion.shared.PyrionIds;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class TreeBlocks {
    private TreeBlocks() {}

    @SubscribeEvent
    public static void registerGrowth(RegisterEvent event) {
        event.register(Registries.FEATURE, helper -> {
            for (TreeSpecies tree : TreeSpecies.values()) {
                if (tree != TreeSpecies.TIDEWILLOW) helper.register(tree.growthId(), tree.feature());
            }
        });
    }

    public static Block create(String id, Supplier<Block> fallback) {
        return switch (id) {
            case "stonewood" -> new Stonewood(Properties.copy(Blocks.RED_SANDSTONE));
            case "cloudcrown_wood" -> new RotatedPillarBlock(Properties.copy(Blocks.OAK_WOOD));
            case "sky_root" -> new RotatedPillarBlock(Properties.copy(Blocks.OAK_LOG));
            case "frozen_wood" -> new RotatedPillarBlock(Properties.copy(Blocks.PACKED_ICE));
            case "reef_wood" -> new RotatedPillarBlock(Properties.copy(Blocks.PRISMARINE));
            case "amber_tassel" -> new AmberTasselBlock();
            case "leafdrop_vine" -> new LeafdropVine();
            default -> {
                int split = id.lastIndexOf('_');
                if (split > 0) {
                    String prefix = id.substring(0, split).toUpperCase(Locale.ROOT);
                    String part = id.substring(split + 1);
                    if (part.equals("log") || part.equals("leaves") || part.equals("sapling") || part.equals("planks")) {
                        for (TreeSpecies tree : TreeSpecies.values()) {
                            if (tree.name().equals(prefix)) yield tree.block(part);
                        }
                    }
                }
                yield fallback.get();
            }
        };
    }
}
