package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/** Preserve random spread outside the entry region, including vanilla locate support. */
final class QuarryPlacement extends RandomSpreadStructurePlacement {
    static final MapCodec<QuarryPlacement> CODEC = MapCodec.unit(QuarryPlacement::new);

    QuarryPlacement() { super(24, 12, RandomSpreadType.LINEAR, 20260112); }

    @Override public StructurePlacementType<?> type() { return SouthPassage.QUARRY.get(); }

    @Override public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
        var pit = QuarryTrail.PIT;
        if (Math.floorDiv(x, spacing()) == Math.floorDiv(pit.x, spacing())
                && Math.floorDiv(z, spacing()) == Math.floorDiv(pit.z, spacing())) return pit;
        return super.getPotentialStructureChunk(seed, x, z);
    }
}
