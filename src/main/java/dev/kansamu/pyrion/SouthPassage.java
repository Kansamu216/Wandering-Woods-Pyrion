package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class SouthPassage {
    private static final DeferredRegister<StructurePlacementType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, Pyrion.ID);
    static final Supplier<StructurePlacementType<QuarryPlacement>> QUARRY =
            TYPES.register("quarry_passage", () -> () -> QuarryPlacement.CODEC);

    static final Supplier<StructurePlacementType<CreekTree.Placement>> CREEK =
            TYPES.register("creek_tree", () -> () -> CreekTree.Placement.CODEC);

    static final Supplier<StructurePlacementType<HollowHill.Placement>> HILLS =
            TYPES.register("hollow_hill", () -> () -> HollowHill.Placement.CODEC);

    static void register(IEventBus bus) { TYPES.register(bus); }
}
