package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The arrival cell shares its landmark with vanilla structure location and the ferry trail. */
final class SouthPassage extends RandomSpreadStructurePlacement {
    private static final DeferredRegister<StructurePlacementType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, Pyrion.ID);
    private static final MapCodec<SouthPassage> PLACEMENT = MapCodec.unit(SouthPassage::new);
    private static final Supplier<StructurePlacementType<SouthPassage>> TYPE =
            TYPES.register("south_passage", () -> () -> PLACEMENT);

    static final Supplier<StructurePlacementType<QuarryPlacement>> QUARRY =
            TYPES.register("quarry_passage", () -> () -> QuarryPlacement.CODEC);

    SouthPassage() { super(24, 10, RandomSpreadType.LINEAR, 20260119); }

    static void register(IEventBus bus) { TYPES.register(bus); }

    @Override public StructurePlacementType<?> type() { return TYPE.get(); }

    @Override public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
        ChunkPos yard = HighwoodPlan.YARD;
        if (Math.floorDiv(x, spacing()) == Math.floorDiv(yard.x, spacing())
                && Math.floorDiv(z, spacing()) == Math.floorDiv(yard.z, spacing())) return yard;
        return super.getPotentialStructureChunk(seed, x, z);
    }

}
