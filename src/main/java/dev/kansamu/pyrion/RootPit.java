package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The highwood root pit: a 44x44, 26-deep cavern beneath a collapsed forest floor.
 * Placement only predicts the terrain from heightmaps; the blocks themselves come from
 * {@link RootPitLayout} split into chunk-sized {@link RootPitPiece}s.
 */
final class RootPit extends Structure {
    static final MapCodec<RootPit> CODEC = simpleCodec(RootPit::new);
    private static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, Pyrion.ID);
    private static final DeferredRegister<StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, Pyrion.ID);
    private static final StructureType<RootPit> ROOT_PIT_TYPE = () -> CODEC;
    private static final StructurePieceType ROOT_PIT_PIECE = RootPitPiece::new;
    static final Supplier<StructureType<RootPit>> TYPE = TYPES.register("root_pit", () -> ROOT_PIT_TYPE);
    static final Supplier<StructurePieceType> PIECE = PIECES.register("root_pit", () -> ROOT_PIT_PIECE);

    static final Supplier<StructureType<HollowHill>> HILL = TYPES.register("hollow_hill", () -> () -> HollowHill.CODEC);
    static final Supplier<StructurePieceType> HILL_PIECE = PIECES.register("hollow_hill", () -> HollowHillPiece::new);

    private static final int[][] CORNERS = {
        {RootPitLayout.MIN_X, RootPitLayout.MIN_Z},
        {RootPitLayout.MIN_X, RootPitLayout.MAX_Z},
        {RootPitLayout.MAX_X, RootPitLayout.MIN_Z},
        {RootPitLayout.MAX_X, RootPitLayout.MAX_Z}
    };

    private RootPit(StructureSettings settings) {
        super(settings);
    }

    static void register(IEventBus bus) {
        TYPES.register(bus);
        PIECES.register(bus);
    }

    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        if (context.biomeSource() instanceof WoodlandBiomes && HighwoodPlan.conflictsWithPit(x, z)) return Optional.empty();
        var generator = context.chunkGenerator();
        var heights = context.heightAccessor();
        var random = context.randomState();
        int surface = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, heights, random);
        int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
        if (surface != floor) return Optional.empty();
        int min = surface;
        int max = surface;
        // The fixed hollow is graded only at the mouth. Its wooded shoulders may rise over the vault.
        boolean landmark = chunk.equals(QuarryTrail.PIT);
        for (int[] corner : CORNERS) {
            if (landmark) break;
            int h = generator.getBaseHeight(x + corner[0], z + corner[1],
                    Heightmap.Types.WORLD_SURFACE_WG, heights, random);
            int f = generator.getBaseHeight(x + corner[0], z + corner[1],
                    Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
            if (h != f) return Optional.empty();
            min = Math.min(min, h);
            max = Math.max(max, h);
        }
        // A 44-wide footprint may fall three blocks; more than that reads as a cliff.
        if (max - min > 3) return Optional.empty();
        if (min <= generator.getSeaLevel()) return Optional.empty();
        if (surface + RootPitLayout.MIN_Y < heights.getMinBuildHeight() + 1) return Optional.empty();
        if (surface + RootPitLayout.MAX_Y > heights.getMaxBuildHeight() - 1) return Optional.empty();
        int approachZ = z + RootPitLayout.MIN_Z - 1;
        int lowest = surface - 1;
        int highest = surface + 1;
        for (int lane = -1; lane <= 1; lane++) {
            int ground = generator.getBaseHeight(x + lane, approachZ, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
            int top = generator.getBaseHeight(x + lane, approachZ, Heightmap.Types.WORLD_SURFACE_WG, heights, random);
            if (ground != top) return Optional.empty();
            lowest = Math.max(lowest, ground - 1);
            highest = Math.min(highest, ground + 1);
        }
        var grade = entranceHeight(surface, min, max, lowest, highest, landmark);
        if (grade.isEmpty()) return Optional.empty();
        int entrance = grade.getAsInt();
        if (entrance <= generator.getSeaLevel() || entrance + RootPitLayout.MIN_Y <= heights.getMinBuildHeight()
                || entrance + RootPitLayout.MAX_Y >= heights.getMaxBuildHeight()) return Optional.empty();
        BlockPos origin = new BlockPos(x, entrance, z);
        return Optional.of(new GenerationStub(origin, builder -> addPieces(builder, origin)));
    }

    // Stay within the existing rim clearance and preserve the fixed trail's landing height.
    static java.util.OptionalInt entranceHeight(int surface, int min, int max, int lowest, int highest, boolean landmark) {
        int lower = Math.max(lowest, Math.max(surface - 1, max - 3));
        int upper = Math.min(highest, Math.min(surface + 1, min + 3));
        if (lower > upper) return java.util.OptionalInt.empty();
        int target = landmark ? QuarryTrail.HEIGHT : Math.clamp(surface, lower, upper);
        if (target < lower || target > upper) return java.util.OptionalInt.empty();
        return java.util.OptionalInt.of(target);
    }

    static boolean approachFits(int entrance, int ground, int top) {
        return ground == top && Math.abs(ground - entrance) <= 1;
    }

    static void addPieces(StructurePiecesBuilder builder, BlockPos origin) {
        for (RootPitPiece piece : pieces(origin)) builder.addPiece(piece);
    }

    /** One piece per chunk cell touched by the 44x44 footprint; deterministic and ordered. */
    static List<RootPitPiece> pieces(BlockPos origin) {
        List<RootPitPiece> pieces = new ArrayList<>(9);
        int y0 = origin.getY() + RootPitLayout.MIN_Y;
        int y1 = origin.getY() + RootPitLayout.MAX_Y;
        for (int[] box : RootPitLayout.pieceBoxes(origin.getX(), origin.getZ())) {
            pieces.add(new RootPitPiece(PIECE.get(), origin,
                    new BoundingBox(origin.getX() + box[0], y0, origin.getZ() + box[2],
                            origin.getX() + box[1], y1, origin.getZ() + box[3])));
        }
        return pieces;
    }
}
