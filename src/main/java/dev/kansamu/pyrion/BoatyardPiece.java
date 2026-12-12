package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * One chunk-aligned slice of the boatyard.  Like {@link RootPitPiece} it clips both the
 * layout pass and every write to this piece's box intersected with the chunk currently
 * being generated, so it cannot touch or load a neighbour chunk.
 *
 * <p>The one piece that owns the boss centre calls {@code FerryCrab.place(level, center)}
 * after it has laid the pool floor.  The flag is stored in NBT so a piece reloaded from a
 * saved structure start does not spawn the boss a second time.</p>
 */
final class BoatyardPiece extends StructurePiece {
    private final BlockPos origin;
    private boolean crabPlaced;

    BoatyardPiece(StructurePieceType type, BlockPos origin, BoundingBox box) {
        super(type, 0, box);
        this.origin = origin;
    }

    BoatyardPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(Boatyard.PIECE.get(), tag);
        this.origin = new BlockPos(tag.getInt("OX"), tag.getInt("OY"), tag.getInt("OZ"));
        this.crabPlaced = tag.getBoolean("CRAB");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("OX", origin.getX());
        tag.putInt("OY", origin.getY());
        tag.putInt("OZ", origin.getZ());
        tag.putBoolean("CRAB", crabPlaced);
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
        BoatyardLayout.build((x, y, z, material) -> {
            cursor.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
            if (level.ensureCanWrite(cursor)) level.setBlock(cursor, state(material), 2);
        }, minX - origin.getX(), minY - origin.getY(), minZ - origin.getZ(),
                maxX - origin.getX(), maxY - origin.getY(), maxZ - origin.getZ());

        BlockPos center = new BlockPos(origin.getX() + BoatyardLayout.CENTER_X,
                origin.getY() + BoatyardLayout.CENTER_Y,
                origin.getZ() + BoatyardLayout.CENTER_Z);
        if (!crabPlaced && piece.isInside(center) && box.isInside(center)) {
            crabPlaced = true;
            FerryCrab.place(level, center);
        }
    }

    /** Local-coordinate view of this piece, used by the game test. */
    void buildLocal(BoatyardLayout.Sink sink) {
        BoundingBox box = getBoundingBox();
        BoatyardLayout.build(sink, box.minX() - origin.getX(), box.minY() - origin.getY(),
                box.minZ() - origin.getZ(), box.maxX() - origin.getX(), box.maxY() - origin.getY(),
                box.maxZ() - origin.getZ());
    }

    boolean holdsCenter() {
        return getBoundingBox().isInside(origin.getX() + BoatyardLayout.CENTER_X,
                origin.getY() + BoatyardLayout.CENTER_Y,
                origin.getZ() + BoatyardLayout.CENTER_Z);
    }

    boolean crabPlaced() {
        return crabPlaced;
    }

    static BlockState state(BoatyardLayout.Material material) {
        return switch (material) {
            case AIR -> Blocks.AIR.defaultBlockState();
            case SANDSTONE -> Blocks.SANDSTONE.defaultBlockState();
            case CUT_SANDSTONE -> Blocks.CUT_SANDSTONE.defaultBlockState();
            case PLANK -> Pyrion.GROVE_SILL.get().defaultBlockState();
            case DARK_PLANK -> WorkshopTrees.BANNERFIG.planks.get().defaultBlockState();
            case PEELED_OAK -> Blocks.STRIPPED_OAK_LOG.defaultBlockState();
            case BEAM_Y -> WorkshopTrees.BANNERFIG.log.get().defaultBlockState();
            case BEAM_X -> WorkshopTrees.BANNERFIG.log.get().defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            case BEAM_Z -> WorkshopTrees.BANNERFIG.log.get().defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
            case FENCE -> Blocks.DARK_OAK_FENCE.defaultBlockState();
            case TERRACOTTA -> Blocks.RED_TERRACOTTA.defaultBlockState();
            case CALCITE -> Blocks.CALCITE.defaultBlockState();
            case LANTERN -> Blocks.LANTERN.defaultBlockState();
            case HANGING_LANTERN -> Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
            case LADDER -> Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST);
            case BELL -> Blocks.BELL.defaultBlockState()
                    .setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR)
                    .setValue(BellBlock.FACING, Direction.NORTH);
            case FIG_LEAVES -> WorkshopTrees.BANNERFIG.leaves.get().defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
            case MOSS -> Blocks.MOSS_BLOCK.defaultBlockState();
            case OCHRE -> Blocks.ORANGE_WOOL.defaultBlockState();
            case FLAG -> Blocks.RED_WOOL.defaultBlockState();
            case NET -> Blocks.WHITE_WOOL.defaultBlockState();
            case BARREL -> Blocks.BARREL.defaultBlockState();
        };
    }
}
