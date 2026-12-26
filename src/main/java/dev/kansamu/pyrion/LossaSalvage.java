package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootTable;

enum LossaSalvage {
    BATH("lossa_bath", Direction.NORTH, 26, 32, -17),
    HOLD("lossa_hold", Direction.WEST, 32, 24, 19);

    final ResourceKey<LootTable> loot;
    final Direction facing;
    final BlockPos pos;

    LossaSalvage(String name, Direction facing, int u, int y, int v) {
        loot = ResourceKey.create(Registries.LOOT_TABLE, Pyrion.id("chests/" + name));
        this.facing = facing;
        pos = new BlockPos(Lossa.X + u, y, Lossa.Z + v);
    }

    void place(WorldGenLevel world) {
        if (world.getBlockState(pos).is(LossaTrials.CACHE.get())) return;
        world.setBlock(pos, LossaTrials.CACHE.get().defaultBlockState()
                .setValue(RainCache.FACING, facing).setValue(RainCache.STAGE, 1)
                .setValue(RainCache.RICH, false), Block.UPDATE_CLIENTS);
    }
}
