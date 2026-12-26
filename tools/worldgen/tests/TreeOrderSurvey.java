package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Optional --trees regression. Two fresh copies of the dimension in a single server run. */
final class TreeOrderSurvey {
    static void check(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var forward = server.getLevel(ResourceKey.create(Registries.DIMENSION, Pyrion.id("trees_forward")));
        if (forward == null) return;
        var reverse = server.getLevel(ResourceKey.create(Registries.DIMENSION, Pyrion.id("trees_reverse")));
        test.assertTrue(reverse != null && forward.getSeed() == reverse.getSeed(), "Missing same-seed forest");
        for (int i = 0; i < 144; i++) {
            forward.getChunk(i % 12 - 3, i / 12 + 26);
            reverse.getChunk(8 - i % 12, 37 - i / 12);
        }
        var cursor = new BlockPos.MutableBlockPos();
        int matched = 0, mismatches = 0;
        int banks = 0, wooded = 0;
        for (int z = 416; z < 608; z++) {
            for (int x = -48; x < 144; x++) {
                var a = forward.getChunk(x >> 4, z >> 4);
                var b = reverse.getChunk(x >> 4, z >> 4);
                int ground = 0, crown = 0;
                for (int y = 55; y <= 160; y++) {
                    cursor.set(x, y, z);
                    var first = a.getBlockState(cursor);
                    var second = b.getBlockState(cursor);
                    if (first.is(BlockTags.DIRT) || first.is(Blocks.STONE)
                            || first.is(Pyrion.CREEKSTONE.get()) || first.is(Pyrion.DUSK_SLATE.get())) ground = y;
                    if (first.is(BlockTags.LEAVES)) crown = y;
                    if (!cloudcrown(first) && !cloudcrown(second)) continue;
                    if (first == second) matched++;
                    else if (mismatches++ < 8) System.out.println("TREES mismatch " + cursor + " " + first + " " + second);
                }
                double bank = WoodlandAtlas.sample(x, z, 0).toWater();
                if (bank >= 17 && bank <= 80 && ground > forward.getSeaLevel()) {
                    banks++;
                    if (crown >= ground + 5) wooded++;
                }
            }
        }
        test.assertTrue(mismatches == 0 && matched > 0, "Order-dependent cloudcrown blocks " + mismatches);
        System.out.println("TREES matched=" + matched + " woodedBanks=" + wooded + "/" + banks);
        test.assertTrue(wooded > banks / 10, "Missing upper canopy over the gorge banks");
    }

    private static boolean cloudcrown(BlockState state) {
        return state.is(WorkshopTrees.CLOUDCROWN.log.get()) || state.is(WorkshopTrees.CLOUDCROWN_WOOD.get())
                || state.is(Pyrion.DRIFTFRUIT.get()) || state.is(Pyrion.CUPLEAF.get())
                || state.is(Pyrion.BENT_REED.get()) || state.getBlock() instanceof ShoreFruit;
    }
}
