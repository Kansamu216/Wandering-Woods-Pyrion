package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class WoodlandStructures {
    private static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, Pyrion.ID);
    private static final DeferredRegister<StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, Pyrion.ID);
    static final Supplier<StructureType<CreekTree>> CREEK_TREE = TYPES.register("creek_tree", () -> () -> CreekTree.CODEC);
    static final Supplier<StructurePieceType> CREEK_PIECE = PIECES.register("creek_tree", () -> CreekTreePiece::new);
    static void register(IEventBus bus) {
        TYPES.register(bus);
        PIECES.register(bus);
        SouthPassage.register(bus);
    }

}
