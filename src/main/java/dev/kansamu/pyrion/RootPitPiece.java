package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * One chunk-aligned slice of the root pit. The slice only ever writes inside the
 * intersection of its own box and the chunk box handed to {@code postProcess}, so it can
 * never reach into a neighbour chunk or force one to load.
 */
final class RootPitPiece extends StructurePiece {
    private final BlockPos origin;

    RootPitPiece(StructurePieceType type, BlockPos origin, BoundingBox box) {
        super(type, 0, box);
        this.origin = origin;
    }

    RootPitPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(RootPit.PIECE.get(), tag);
        this.origin = new BlockPos(tag.getInt("OX"), tag.getInt("OY"), tag.getInt("OZ"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("OX", origin.getX());
        tag.putInt("OY", origin.getY());
        tag.putInt("OZ", origin.getZ());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pos) {
        BoundingBox piece = getBoundingBox();
        int minX = Math.max(piece.minX(), box.minX());
        int minY = Math.max(piece.minY(), box.minY());
        int minZ = Math.max(piece.minZ(), box.minZ());
        int maxX = Math.min(piece.maxX(), box.maxX());
        int maxY = Math.min(piece.maxY(), box.maxY());
        int maxZ = Math.min(piece.maxZ(), box.maxZ());
        if (minX > maxX || minY > maxY || minZ > maxZ) return;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        RootPitLayout.build((x, y, z, material) -> {
            cursor.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
            if (level.ensureCanWrite(cursor)) level.setBlock(cursor, state(material), 2);
        }, minX - origin.getX(), minY - origin.getY(), minZ - origin.getZ(),
                maxX - origin.getX(), maxY - origin.getY(), maxZ - origin.getZ());
    }

    /** Local-coordinate view of this piece, used by the game test. */
    void buildLocal(RootPitLayout.Sink sink) {
        BoundingBox box = getBoundingBox();
        RootPitLayout.build(sink, box.minX() - origin.getX(), box.minY() - origin.getY(),
                box.minZ() - origin.getZ(), box.maxX() - origin.getX(), box.maxY() - origin.getY(),
                box.maxZ() - origin.getZ());
    }

    static BlockState state(RootPitLayout.Material material) {
        return switch (material) {
            case AIR -> Blocks.AIR.defaultBlockState();
            case DEEPSLATE -> Blocks.DEEPSLATE.defaultBlockState();
            case TILES -> Blocks.DEEPSLATE_TILES.defaultBlockState();
            case BRICKS -> Blocks.DEEPSLATE_BRICKS.defaultBlockState();
            case COBBLE -> Blocks.COBBLED_DEEPSLATE.defaultBlockState();
            case TUFF -> Blocks.TUFF.defaultBlockState();
            case POLISHED_DIORITE -> Blocks.POLISHED_DIORITE.defaultBlockState();
            case CALCITE -> Blocks.CALCITE.defaultBlockState();
            case COARSE_DIRT -> Blocks.COARSE_DIRT.defaultBlockState();
            case PLANK -> Pyrion.GROVE_SILL.get().defaultBlockState();
            case DARK_PLANK -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
            case DARK_LOG -> Blocks.DARK_OAK_LOG.defaultBlockState();
            case FENCE -> Blocks.DARK_OAK_FENCE.defaultBlockState();
            case LANTERN -> Blocks.LANTERN.defaultBlockState();
            case LADDER -> Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
            case LOG_Y -> WorkshopTrees.BANNERFIG.log.get().defaultBlockState();
            case LOG_X -> WorkshopTrees.BANNERFIG.log.get().defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            case LOG_Z -> WorkshopTrees.BANNERFIG.log.get().defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
            case RING_ORE -> Pyrion.RING_ORE.get().defaultBlockState();
            case RICH_ORE -> Pyrion.RICH.get().defaultBlockState();
            case TRAIL -> Pyrion.TRAIL_POST.get().defaultBlockState();
            case SPUR -> Pyrion.SPUR_POST.get().defaultBlockState();
            case ROOT_CACHE_EAST -> RainCache.state(Direction.EAST, 1, false);
            case RAIN_CACHE_EAST -> RainCache.state(Direction.EAST, 0, true);
            case SAP_KNOT_EAST -> Pyrion.SAP_KNOT.get().defaultBlockState()
                    .setValue(SapKnot.FACE, Direction.EAST)
                    .setValue(SapKnot.RIPE, true);
        };
    }
}
