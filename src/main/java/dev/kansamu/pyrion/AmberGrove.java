package dev.kansamu.pyrion;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Low river lights and a grove of hollow roots in the former valley clearing. */
final class AmberGrove {
    private AmberGrove() {}

    static void scatter(UndergroveFeature.Slice slice, int x, int z) {
        var cave = slice.column(x, z);
        if (!cave.open() || cave.roof() - cave.floor() < 16 || Underwood.pit(x, z)) return;
        if (Math.hypot(x - Underwood.SINK_X, z - Underwood.SINK_Z) < 11
                || Math.hypot(x - Underwood.TREE_X, z - Underwood.TREE_Z) < 13
                || x >= -169 && x <= 82 && Math.abs(z - Underwood.bridgeZ(x)) < 5) return;
        long key = RootWalk.siteKey(slice.world.getSeed() ^ 0xCA61L, x, z);
        int floor = cave.floor();
        if (Underwood.rockFace(x, z)) return;
        double patch = slice.relief.patch(x + 49, z - 21);
        if (floor < Underwood.WATER) {
            if (patch > .35 && floor < Underwood.WATER - 1
                    && slice.world.getBlockState(new net.minecraft.core.BlockPos(x, floor + 1, z)).is(Blocks.WATER)) {
                var glow = Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.DOWN, true)
                        .setValue(BlockStateProperties.WATERLOGGED, true);
                if (patch > .7) slice.set(x, floor + 1, z, glow);
                else if ((key & 1) == 0) slice.set(x, floor + 1, z, Blocks.SEAGRASS.defaultBlockState());
            }
            return;
        }
        if (cave.shore() && floor < -68 && patch > .7 && (key & 3) == 0 && slice.empty(x,floor+1,z)) {
            slice.set(x, floor, z, Blocks.MOSS_BLOCK.defaultBlockState());
            slice.set(x, floor + 1, z, Pyrion.ROOT_BLOOM.get().defaultBlockState());
        }
        double dx = x - CrownStone.SITE.getX(), dz = z - CrownStone.SITE.getZ();
        double radius = Math.hypot(dx, dz);
        if (radius < 6 || radius > 35) return;
        double angle = Math.atan2(dz, dx);
        double rift = radius - 19 - 3 * Math.sin(angle * 3) - 2 * Math.cos(angle * 5);
        double crest = Math.cos(angle * 6 + .86 * Math.sin(angle * 2));
        double strength = 1 - Math.abs(rift) / 5 + .73 * crest + .18 * patch;
        if (strength <= .23 || Math.abs(angle) < .31 || Math.abs(angle + 1.84) < .23) return;
        int height = Math.min(cave.roof() - floor - 3, 1 + (int)(10 * strength * strength));
        var trunk = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState();
        var leaf = WorkshopTrees.HONEYPLUM.leaves.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int h = 0; h < height; h++) {
            double fissure = Math.sin(.48 * h + angle * 15) + .61 * Math.cos(.73 * x - .5 * z + .18 * h);
            var state = trunk;
            if (fissure > .85 && h > 1) state = Pyrion.CHIME_STONE.get().defaultBlockState();
            if (fissure > 1.48 && h > 2 && (key & 3) == 0) state = Pyrion.GLOW_AMBER.get().defaultBlockState();
            slice.set(x, floor + h, z, state);
        }
        slice.set(x, floor + height, z, height > 7 ? leaf : Blocks.MOSS_BLOCK.defaultBlockState());
        if (height < 8 && patch > .05 && (key & 3) == 0) {
            var growth = patch > .46 ? GroveCutting.ripe(Pyrion.LANTERN_BED.get()) : Pyrion.CUPLEAF.get().defaultBlockState();
            slice.set(x, floor + height + 1, z, growth);
        }
    }
}
