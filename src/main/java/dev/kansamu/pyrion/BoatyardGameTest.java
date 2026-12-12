package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class BoatyardGameTest {
    @GameTest(template = "root_walk_test")
    public static void layoutMeetsBoatyardSpec(GameTestHelper test) {
        List<String> errors = BoatyardLayout.verify();
        test.assertTrue(errors.isEmpty(),
                "Boatyard layout: " + (errors.isEmpty() ? "ok" : errors.size() + " errors, first: " + errors.get(0)));

        Map<Long, BoatyardLayout.Material> first = BoatyardLayout.snapshot();
        Map<Long, BoatyardLayout.Material> second = BoatyardLayout.snapshot();
        int rim = 0;
        for (int x = BoatyardLayout.POOL_MIN_X; x <= BoatyardLayout.POOL_MAX_X; x++) {
            for (int z = BoatyardLayout.POOL_MIN_Z; z <= BoatyardLayout.POOL_MAX_Z; z++) {
                if (Math.abs(x - BoatyardLayout.CENTER_X) != FerryCrab.ARENA_X
                        && Math.abs(z - BoatyardLayout.CENTER_Z) != FerryCrab.ARENA_Z) continue;
                test.assertTrue(first.get(BoatyardLayout.key3(x, -1, z)) == BoatyardLayout.Material.TERRACOTTA,
                        "Missing challenge boundary at " + x + "," + z);
                rim++;
            }
        }
        test.assertTrue(rim == 104, "The 29 by 25 challenge floor must have a complete marked perimeter");
        test.assertTrue(first.get(BoatyardLayout.key3(5, 19, 10)) == BoatyardLayout.Material.FIG_LEAVES
                && first.get(BoatyardLayout.key3(49, 14, 9)) == BoatyardLayout.Material.FLAG
                && first.get(BoatyardLayout.key3(47, 14, 9)) == BoatyardLayout.Material.NET,
                "Missing fig crown or split sail over the galleries");
        test.assertTrue(first.equals(second), "The layout pass must be deterministic");

        test.assertTrue(BoatyardLayout.pieceBoxes(8, 8).size() == 20,
                "A 64x56 footprint at chunk offset (8,8) should split into 20 chunk pieces");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void chunkClippingSaveAndNegativeSliceAreStable(GameTestHelper test) {
        Map<Long, BoatyardLayout.Material> full = BoatyardLayout.snapshot();
        BlockPos origin = new BlockPos(8, 100, 8);
        List<BoatyardPiece> pieces = Boatyard.pieces(origin);
        test.assertTrue(pieces.size() == 20, "Expected a five by four chunk split, got " + pieces.size());

        Map<Long, BoatyardLayout.Material> union = new HashMap<>();
        int centres = 0;
        for (BoatyardPiece piece : pieces) {
            BoundingBox box = piece.getBoundingBox();
            test.assertTrue((box.minX() >> 4) == (box.maxX() >> 4) && (box.minZ() >> 4) == (box.maxZ() >> 4),
                    "Piece must stay inside one chunk: " + box);
            int x0 = box.minX() - origin.getX(), x1 = box.maxX() - origin.getX();
            int z0 = box.minZ() - origin.getZ(), z1 = box.maxZ() - origin.getZ();
            Map<Long, BoatyardLayout.Material> clipped = localMap(piece);
            Map<Long, BoatyardLayout.Material> expected = BoatyardLayout.clip(full, x0, BoatyardLayout.MIN_Y, z0, x1, BoatyardLayout.MAX_Y, z1);
            test.assertTrue(clipped.equals(expected), "Chunk clipping changed the layout in " + box);
            union.putAll(clipped);
            if (piece.holdsCenter()) centres++;
        }
        test.assertTrue(union.equals(full), "The clipped pieces must rebuild the whole layout");
        test.assertTrue(centres == 1, "Exactly one piece must own the boss centre, got " + centres);

        // A negative world origin still produces chunk-aligned pieces, all outside loaded
        // chunk margins; the local layout must be identical.
        BlockPos negative = new BlockPos(-40, 100, -40);
        int negativePieces = 0;
        boolean sawNegative = false;
        Map<Long, BoatyardLayout.Material> negativeUnion = new HashMap<>();
        for (BoatyardPiece piece : Boatyard.pieces(negative)) {
            BoundingBox box = piece.getBoundingBox();
            test.assertTrue((box.minX() >> 4) == (box.maxX() >> 4) && (box.minZ() >> 4) == (box.maxZ() >> 4),
                    "Negative-origin piece crosses a chunk: " + box);
            int x0 = box.minX() - negative.getX(), x1 = box.maxX() - negative.getX();
            int z0 = box.minZ() - negative.getZ(), z1 = box.maxZ() - negative.getZ();
            Map<Long, BoatyardLayout.Material> clipped = localMap(piece);
            Map<Long, BoatyardLayout.Material> expectedNegative = BoatyardLayout.clip(full,
                    x0, BoatyardLayout.MIN_Y, z0, x1, BoatyardLayout.MAX_Y, z1);
            test.assertTrue(clipped.equals(expectedNegative), "Negative-origin clipping changed " + box);
            negativeUnion.putAll(clipped);
            if (box.minX() < 0 || box.minZ() < 0) sawNegative = true;
            negativePieces++;
        }
        test.assertTrue(negativePieces == 20, "Negative origin should still make 20 pieces, got " + negativePieces);
        test.assertTrue(sawNegative, "Negative origin must exercise negative world coordinates");
        test.assertTrue(negativeUnion.equals(full), "Negative-origin pieces must rebuild the whole layout");

        // A deliberately negative local box exercises negative clipping with real content.
        BoatyardPiece offset = new BoatyardPiece(Boatyard.PIECE.get(), new BlockPos(0, 100, 0),
                new BoundingBox(-8, 95, -8, 7, 120, 16));
        Map<Long, BoatyardLayout.Material> offsetMap = localMap(offset);
        Map<Long, BoatyardLayout.Material> expected = BoatyardLayout.clip(full, -8, BoatyardLayout.MIN_Y, -8, 7, BoatyardLayout.MAX_Y, 16);
        test.assertTrue(offsetMap.equals(expected), "Negative local clipping changed the layout");
        test.assertTrue(!offsetMap.isEmpty(), "Negative local clip should still contain the west rack");
        test.assertTrue(offset.getBoundingBox().minX() < 0 && offset.getBoundingBox().minZ() < 0,
                "Offset piece must exercise negative coordinates");

        StructurePieceSerializationContext context = StructurePieceSerializationContext.fromLevel(test.getLevel());
        BoatyardPiece piece = pieces.get(0);
        var tag = piece.createTag(context);
        test.assertTrue(!tag.getBoolean("CRAB"), "A fresh piece must not claim the boss twice");
        var loaded = Boatyard.PIECE.get().load(context, tag);
        test.assertTrue(loaded instanceof BoatyardPiece, "Registered piece type must load its own tag");
        BoatyardPiece restored = (BoatyardPiece) loaded;
        test.assertTrue(localMap(piece).equals(localMap(restored)),
                "Save and load must keep the same deterministic layout");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void realPieceSliceWritesBellCenterAndPosts(GameTestHelper test) {
        BlockPos anchor = test.absolutePos(BlockPos.ZERO);
        BlockPos origin = new BlockPos(0, 100, 0);
        int writes = 0;
        // Template is 31 x 46 x 31: local X20..50, Y-4..41, Z11..41.
        for (BoatyardPiece piece : Boatyard.pieces(origin)) {
            int[] count = {0};
            piece.buildLocal((x, y, z, material) -> {
                int tx = x - 20;
                int ty = y + 4;
                int tz = z - 11;
                if (tx < 0 || tx > 30 || ty < 0 || ty > 45 || tz < 0 || tz > 30) return;
                test.getLevel().setBlock(anchor.offset(tx, ty, tz), BoatyardPiece.state(material), 2);
                count[0]++;
            });
            writes += count[0];
        }
        test.assertTrue(writes > 4000, "The centre slice should contain a substantial shell, got " + writes);

        test.assertTrue(blockAt(test, anchor, 12, 4, 18).isAir(), "Boss centre (32,0,29) must be empty");
        test.assertTrue(blockAt(test, anchor, 12, 3, 18).is(Pyrion.GROVE_SILL.get()), "Boss centre has a plank floor");

        var bell = blockAt(test, anchor, 12, 4, 30);
        test.assertTrue(bell.is(Blocks.BELL), "The south-rim bell must be a vanilla bell");
        test.assertTrue(bell.getValue(BellBlock.ATTACHMENT) == BellAttachType.FLOOR,
                "The south-rim bell must be a floor bell, not a floating wall bell");
        test.assertTrue(bell.getValue(BellBlock.FACING) == net.minecraft.core.Direction.NORTH,
                "The floor bell should face north");
        test.assertTrue(!blockAt(test, anchor, 12, 3, 30).isAir(), "The floor bell must have support below it");

        for (int[] post : new int[][]{{1, 4, 9}, {1, 5, 9}, {23, 4, 9}, {23, 5, 9},
                {1, 4, 27}, {1, 5, 27}, {23, 4, 27}, {23, 5, 27}}) {
            test.assertTrue(blockAt(test, anchor, post[0], post[1], post[2]).is(Blocks.STRIPPED_OAK_LOG),
                    "Two-block peeled oak post missing at template " + post[0] + "," + post[1] + "," + post[2]);
        }

        test.assertTrue(blockAt(test, anchor, 20, 12, 7).is(Blocks.RED_WOOL),
                "The small red flag on the slanted broken mast must be present");
        test.assertTrue(blockAt(test, anchor, 12, 11, 5).isAir(),
                "The five-wide stand window must stay open above the boss centre");
        test.assertTrue(blockAt(test, anchor, 9, 11, 5).is(Blocks.DARK_OAK_FENCE),
                "The stand window must be framed by a rail");

        var ladder = blockAt(test, anchor, 29, 4, 2);
        test.assertTrue(ladder.is(Blocks.LADDER), "The return ladder shaft must be present at (49,0,13)");
        test.assertTrue(ladder.getValue(net.minecraft.world.level.block.LadderBlock.FACING)
                        == net.minecraft.core.Direction.WEST,
                "The return ladder must face its east back wall, not open air");
        test.assertTrue(blockAt(test, anchor, 30, 4, 2).is(WorkshopTrees.BANNERFIG.log.get()),
                "The return ladder must have a solid bannerfig back wall");

        for (int x = 20; x <= 46; x++) {
            for (int z = 17; z <= 41; z++) {
                for (int y = 0; y <= 8; y++) {
                    int tx = x - 20, ty = y + 4, tz = z - 11;
                    if (!blockAt(test, anchor, tx, ty, tz).getFluidState().isEmpty()) {
                        test.fail("Water entered the dry dock at " + x + "," + y + "," + z);
                    }
                }
            }
        }
        test.succeed();
    }

    private static Map<Long, BoatyardLayout.Material> localMap(BoatyardPiece piece) {
        Map<Long, BoatyardLayout.Material> map = new HashMap<>();
        piece.buildLocal((x, y, z, material) -> map.put(BoatyardLayout.key3(x, y, z), material));
        return map;
    }

    private static net.minecraft.world.level.block.state.BlockState blockAt(GameTestHelper test, BlockPos anchor,
                                                                          int x, int y, int z) {
        return test.getLevel().getBlockState(anchor.offset(x, y, z));
    }
}
