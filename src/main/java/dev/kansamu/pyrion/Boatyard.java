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
 * The highwood boatyard: a 64x56 two-level slip cut into a low bank.
 *
 * <p>The layout is fixed local-coordinate data in {@link BoatyardLayout}; this class only
 * decides whether a candidate is a sensible low, dry, coastal spot. The blocks are written
 * by chunk-sized {@link BoatyardPiece}s so generation never reaches outside the chunk being
 * generated.</p>
 */
final class Boatyard extends Structure {
    static final MapCodec<Boatyard> CODEC = simpleCodec(Boatyard::new);
    private static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, Pyrion.ID);
    private static final DeferredRegister<StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, Pyrion.ID);
    private static final StructureType<Boatyard> BOATYARD_TYPE = () -> CODEC;
    private static final StructurePieceType BOATYARD_PIECE = BoatyardPiece::new;
    static final Supplier<StructureType<Boatyard>> TYPE = TYPES.register("boatyard", () -> BOATYARD_TYPE);
    static final Supplier<StructurePieceType> PIECE = PIECES.register("boatyard", () -> BOATYARD_PIECE);

    /** Footprint sample points in local coordinates, including both entry halves and the pool. */
    private static final int[][] SAMPLES = {
        {2, 2}, {61, 2}, {2, 53}, {61, 53},
        {32, 2}, {32, 53}, {2, 28}, {61, 28}, {32, 28},
        {18, 17}, {46, 17}, {18, 41}, {46, 41}, {32, 17}, {32, 41}
    };

    private Boatyard(StructureSettings settings) {
        super(settings);
    }

    static void register(IEventBus bus) {
        TYPES.register(bus);
        PIECES.register(bus);
        SouthPassage.register(bus);
    }

    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        int cx = chunk.getMiddleBlockX();
        int cz = chunk.getMiddleBlockZ();
        var generator = context.chunkGenerator();
        int sea = generator.getSeaLevel();

        boolean planned = context.biomeSource() instanceof WoodlandBiomes && chunk.equals(HighwoodPlan.YARD);
        if (context.biomeSource() instanceof WoodlandBiomes && !planned
                && !HighwoodPlan.secondaryYardAllowed(cx, cz)) return Optional.empty();

        // The entrance is the highest level of the yard (Y=7).  Put the origin seven below
        // it so the dry-dock floor at Y=-1 keeps its top face at or above the generator's
        // sea level.  This is what makes the pool dry instead of an ocean basin.
        int entrySurface = height(context, cx, cz + HighwoodPlan.ENTRY_OFFSET, Heightmap.Types.WORLD_SURFACE_WG);
        int entryFloor = height(context, cx, cz + HighwoodPlan.ENTRY_OFFSET, Heightmap.Types.OCEAN_FLOOR_WG);
        if (entrySurface != entryFloor) return Optional.empty();
        int baseY = entrySurface - BoatyardLayout.ENTRY_Y;
        if (baseY < sea || (planned && baseY != HighwoodPlan.FLOOR)) return Optional.empty();

        // The two entry steps must meet ground, not float.
        for (int dx = -2; dx <= 2; dx++) {
            int surface = height(context, cx + dx, cz - HighwoodPlan.HALF_DEPTH - 2, Heightmap.Types.WORLD_SURFACE_WG);
            int floor = height(context, cx + dx, cz - HighwoodPlan.HALF_DEPTH - 2, Heightmap.Types.OCEAN_FLOOR_WG);
            if (surface != floor) return Optional.empty();
            int rise = surface - baseY;
            if (rise < 4 || rise > 7) return Optional.empty();
        }

        int originX = cx - HighwoodPlan.HALF_WIDTH;
        int originZ = cz - HighwoodPlan.HALF_DEPTH;
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int[] sample : SAMPLES) {
            int x = originX + sample[0];
            int z = originZ + sample[1];
            int surface = height(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
            int floor = height(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG);
            // No water or plants inside the 64x56 footprint; the dry dock has to stay dry.
            if (surface != floor) return Optional.empty();
            min = Math.min(min, floor);
            max = Math.max(max, floor);
        }
        if (min < sea - 2) return Optional.empty();
        if (max - min > 8) return Optional.empty();
        if (max > sea + 24) return Optional.empty();

        // Prefer a low, shallow coast just south of the yard.  The band starts two blocks
        // beyond the footprint so ocean directly under the lower court is still rejected.
        // A dry forest clearing with no near water is also acceptable; a deep-water edge is
        // not, because the yard's whole lower level is meant to be walkable and dry.
        int water = 0;
        int shallow = 0;
        int nearestDistance = Integer.MAX_VALUE;
        int nearestDepth = Integer.MAX_VALUE;
        for (int dz = 58; dz <= 82; dz += 4) {
            for (int dx = -32; dx <= 32; dx += 8) {
                int x = originX + 32 + dx;
                int z = originZ + dz;
                int surface = height(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
                int floor = height(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG);
                if (surface <= floor) continue;
                water++;
                int depth = surface - floor;
                if (depth <= 4) shallow++;
                int distance = dz - 56;
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearestDepth = depth;
                }
            }
        }
        if (water > 0 && !planned) {
            if (shallow < 2) return Optional.empty();
            if (nearestDistance <= 24 && nearestDepth > 4) return Optional.empty();
        }

        if (baseY + BoatyardLayout.MIN_Y < context.heightAccessor().getMinBuildHeight() + 1)
            return Optional.empty();
        if (baseY + BoatyardLayout.MAX_Y > context.heightAccessor().getMaxBuildHeight() - 1)
            return Optional.empty();

        BlockPos origin = new BlockPos(originX, baseY, originZ);
        return Optional.of(new GenerationStub(origin, builder -> addPieces(builder, origin)));
    }

    private static int height(GenerationContext context, int x, int z, Heightmap.Types type) {
        return context.chunkGenerator().getBaseHeight(x, z, type,
                context.heightAccessor(), context.randomState());
    }

    static void addPieces(StructurePiecesBuilder builder, BlockPos origin) {
        for (BoatyardPiece piece : pieces(origin)) builder.addPiece(piece);
    }

    /** One piece per chunk cell touched by the 64x56 footprint; ordered west to east, then north to south. */
    static List<BoatyardPiece> pieces(BlockPos origin) {
        List<BoatyardPiece> pieces = new ArrayList<>(25);
        int y0 = origin.getY() + BoatyardLayout.MIN_Y;
        int y1 = origin.getY() + BoatyardLayout.MAX_Y;
        for (int[] box : BoatyardLayout.pieceBoxes(origin.getX(), origin.getZ())) {
            pieces.add(new BoatyardPiece(PIECE.get(), origin,
                    new BoundingBox(origin.getX() + box[0], y0, origin.getZ() + box[2],
                            origin.getX() + box[1], y1, origin.getZ() + box[3])));
        }
        return pieces;
    }
}
