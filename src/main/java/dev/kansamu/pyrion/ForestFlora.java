package dev.kansamu.pyrion;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;

enum ForestFlora {
    SUN_FAN("sun_fan", 0),
    BLUE_QUILL("blue_quill", 0),
    RAIN_CUP("rain_cup", 1),
    FIG_ORCHID("fig_orchid", 0),
    RUST_FROND("rust_frond", 0),
    WOVEN_PALM("woven_palm", 0),
    PEACH_BELL("peach_bell", 0),
    GOLD_POPPY("gold_poppy", 0),
    CREAM_STAR("cream_star", 0),
    HONEY_CAP("honey_cap", 8),
    MOTH_LILY("moth_lily", 9),
    EMBER_TIP("ember_tip", 7),
    POND_STAR("pond_star", 4),
    RIVER_RUSH("river_rush", 0),
    SHELL_CUP("shell_cup", 2),
    VIOLET_SHELF("violet_shelf", 8),
    MOON_CORAL("moon_coral", 11),
    COAL_BLOSSOM("coal_blossom", 10);

    final DeferredBlock<FanFern> block;

    ForestFlora(String id, int light) {
        block = Pyrion.BLOCKS.register(id, () -> new FanFern(BlockBehaviour.Properties.ofFullCopy(Blocks.FERN)
                .lightLevel(state -> light)));
        Pyrion.ITEMS.registerSimpleBlockItem(block);
    }
}
