package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class RootPitGameTest {
    @GameTest(template = "root_walk_test", timeoutTicks = 110)
    public static void hollowSignalsFollowOreAndFootsteps(GameTestHelper test) {
        var level = test.getLevel();
        var stone = test.absolutePos(new BlockPos(9, 6, 9));
        var ore = stone.east(4);
        var bloom = stone.south(3);
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var hit = new net.minecraft.world.phys.BlockHitResult(stone.getCenter(), net.minecraft.core.Direction.UP, stone, false);
        level.setBlockAndUpdate(stone, Pyrion.CHIME_STONE.get().defaultBlockState());
        level.setBlockAndUpdate(bloom.below(), Blocks.MOSS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(bloom, Pyrion.ROOT_BLOOM.get().defaultBlockState());
        level.setBlockAndUpdate(ore.east(), Pyrion.RING_ORE.get().defaultBlockState());
        test.assertTrue(!ChimeStone.resonates(level, stone), "Ringing iron beyond four blocks should be silent");
        level.setBlockAndUpdate(ore, Pyrion.RING_ORE.get().defaultBlockState());
        level.getBlockState(stone).useWithoutItem(level, player, hit);
        test.assertTrue(level.getBlockState(stone).getValue(BlockStateProperties.LIT), "Missing resonance at four blocks");
        level.removeBlock(ore, false);
        player.setShiftKeyDown(true);
        level.gameEvent(player, GameEvent.STEP, bloom.west());
        test.runAfterDelay(10, () -> {
            test.assertTrue(level.getBlockState(bloom).getValue(BlockStateProperties.OPEN), "Sneaking disturbed bloom");
            player.setShiftKeyDown(false);
            level.gameEvent(player, GameEvent.STEP, bloom.west());
        });
        test.runAfterDelay(25, () -> {
            test.assertTrue(!level.getBlockState(bloom).getValue(BlockStateProperties.OPEN), "No reaction to footstep");
            level.getBlockState(stone).useWithoutItem(level, player, hit);
            test.assertTrue(!level.getBlockState(stone).getValue(BlockStateProperties.LIT), "Depleted vein still rings");
        });
        test.runAfterDelay(85, () -> {
            test.assertTrue(level.getBlockState(bloom).getValue(BlockStateProperties.OPEN), "Bloom failed to reopen");
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test")
    public static void layoutMeetsWalkSpec(GameTestHelper test) {
        for (int change = -3; change <= 3; change++) {
            int ground = 80 + change;
            test.assertTrue(RootPit.approachFits(80, ground, ground) == (change >= -1 && change <= 1),
                    "Unexpected entrance step at " + change);
            test.assertTrue(!RootPit.approachFits(80, ground, ground + 1), "Flooded entrance allowed");
        }
        test.assertTrue(RootPit.entranceHeight(80, 79, 82, 81, 81, false).orElseThrow() == 81, "Step up");
        test.assertTrue(RootPit.entranceHeight(80, 78, 81, 79, 79, false).orElseThrow() == 79, "Step down");
        test.assertTrue(RootPit.entranceHeight(80, 77, 80, 81, 81, false).isEmpty(), "Unsupported rim");
        test.assertTrue(RootPit.entranceHeight(80, 79, 80, 81, 79, false).isEmpty(), "Conflicting lanes");
        test.assertTrue(RootPit.entranceHeight(79, 79, 79, 80, 80, true).isEmpty(), "Landmark moved off trail");
        List<String> errors = RootPitLayout.verify();
        test.assertTrue(errors.isEmpty(),
                "Root pit layout: " + (errors.isEmpty() ? "ok" : errors.size() + " errors, first: " + errors.get(0)));
        Map<Long, RootPitLayout.Material> full = RootPitLayout.snapshot();
        for (int x = -1; x <= 1; x++) {
            for (int z = -22; z <= -19; z++) {
                for (int y = 0; y < 3; y++) {
                    test.assertTrue(full.get(RootPitLayout.key3(x, y, z)) == RootPitLayout.Material.AIR,
                            "North gate blocked at " + x + "," + y + "," + z);
                }
            }
        }
        for (int[] peak : new int[][]{{-11, -20}, {-7, -21}}) {
            int x = peak[0];
            int z = peak[1];
            test.assertTrue(full.get(RootPitLayout.key3(x, 1, z)) == RootPitLayout.Material.CALCITE
                    && full.get(RootPitLayout.key3(x, 0, z)) == RootPitLayout.Material.TUFF
                    && full.get(RootPitLayout.key3(x, -3, z - 1)) == RootPitLayout.Material.TUFF
                    && full.get(RootPitLayout.key3(x, 0, z - 1)) == RootPitLayout.Material.CALCITE,
                    "West seam cap or base overwritten at " + x + "," + z);
        }
        int ring = 0, pyrion = 0, rich = 0;
        for (RootPitLayout.Material material : full.values()) {
            if (material == RootPitLayout.Material.RING_ORE) ring++;
            if (material == RootPitLayout.Material.PYRION_ORE) pyrion++;
            if (material == RootPitLayout.Material.RICH_ORE) rich++;
        }
        test.assertTrue(ring == 77 && pyrion == 55 && rich == 39,
                "Quarry yield, ring=" + ring + ", pyrion=" + pyrion + ", rich=" + rich);
        test.assertTrue(RootPitLayout.ROUTE.size() == 156, "A..H is 127 points, the return loop 29 more");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void chunkClippingAndSaveAreStable(GameTestHelper test) {
        BlockPos origin = new BlockPos(8, 100, 8);
        Map<Long, RootPitLayout.Material> full = RootPitLayout.snapshot();
        Map<Long, RootPitLayout.Material> union = new HashMap<>();
        List<RootPitPiece> pieces = RootPit.pieces(origin);
        test.assertTrue(pieces.size() == 9, "Expected a 3x3 chunk split, got " + pieces.size());
        boolean negative = false;
        for (RootPitPiece piece : pieces) {
            BoundingBox box = piece.getBoundingBox();
            test.assertTrue((box.minX() >> 4) == (box.maxX() >> 4) && (box.minZ() >> 4) == (box.maxZ() >> 4),
                    "Piece must stay inside one chunk: " + box);
            int x0 = box.minX() - origin.getX(), x1 = box.maxX() - origin.getX();
            int z0 = box.minZ() - origin.getZ(), z1 = box.maxZ() - origin.getZ();
            Map<Long, RootPitLayout.Material> clipped = localMap(piece);
            Map<Long, RootPitLayout.Material> expected = RootPitLayout.clip(full, x0, RootPitLayout.MIN_Y, z0, x1, RootPitLayout.MAX_Y, z1);
            test.assertTrue(clipped.equals(expected), "Chunk clipping changed the layout in " + box);
            union.putAll(clipped);
            if (x0 < 0 || z0 < 0) negative = true;
        }
        test.assertTrue(negative, "The west and north pieces must exercise negative local coordinates");
        test.assertTrue(union.equals(full), "The nine clipped pieces must rebuild the whole layout");

        StructurePieceSerializationContext context = StructurePieceSerializationContext.fromLevel(test.getLevel());
        RootPitPiece piece = pieces.get(0);
        var tag = piece.createTag(context);
        var loaded = RootPit.PIECE.get().load(context, tag);
        test.assertTrue(loaded instanceof RootPitPiece, "Registered piece type must load its own tag");
        test.assertTrue(localMap(piece).equals(localMap((RootPitPiece) loaded)),
                "Save and load must keep the same deterministic layout");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void westNorthPieceWritesInsideTemplate(GameTestHelper test) {
        BlockPos origin = new BlockPos(8, 100, 8);
        RootPitPiece piece = RootPit.pieces(origin).stream()
                .filter(p -> p.getBoundingBox().minX() < origin.getX() && p.getBoundingBox().minZ() < origin.getZ())
                .findFirst().orElseThrow();
        BoundingBox box = piece.getBoundingBox();
        BlockPos anchor = test.absolutePos(new BlockPos(22, 28, 22));
        var world = test.getLevel();
        int[] writes = {0};
        piece.buildLocal((x, y, z, material) -> {
            BlockPos pos = anchor.offset(x, y, z);
            int tx = pos.getX() - test.absolutePos(BlockPos.ZERO).getX();
            int ty = pos.getY() - test.absolutePos(BlockPos.ZERO).getY();
            int tz = pos.getZ() - test.absolutePos(BlockPos.ZERO).getZ();
            if (tx < 0 || tx > 30 || ty < 0 || ty > 45 || tz < 0 || tz > 30) return;
            world.setBlock(pos, RootPitPiece.state(material), 2);
            writes[0]++;
        });
        test.assertTrue(writes[0] > 1000, "The sliced piece should write a substantial shell, got " + writes[0]);
        test.assertTrue(!blockAt(test, anchor, -16, -27, -9).isAir(), "Bottom slab in the slice");
        test.assertTrue(!blockAt(test, anchor, -17, -27, -9).isAir(), "Wall ring reaches the bottom");
        test.assertTrue(!blockAt(test, anchor, -16, -5, -18).isAir(), "Outer bedrock seals the vault");
        test.assertTrue(blockAt(test, anchor, -9, -15, -9).isAir(), "Pit interior is carved");
        test.assertTrue(!blockAt(test, anchor, -20, -10, -10).isAir(), "West mineral wall is present");
        test.assertTrue(box.minX() < origin.getX() && box.minZ() < origin.getZ(),
                "This piece must be a west/north negative-coordinate slice");
        test.succeed();
    }

    private static Map<Long, RootPitLayout.Material> localMap(RootPitPiece piece) {
        Map<Long, RootPitLayout.Material> map = new HashMap<>();
        piece.buildLocal((x, y, z, material) -> map.put(RootPitLayout.key3(x, y, z), material));
        return map;
    }

    // ---------------------------------------------------------------- west wall treasures

    /** The cache and the knot are in the layout exactly once, in the right states and facing east. */
    @GameTest(template = "root_walk_test")
    public static void westTreasuresAreDeterministicAndFaceTheRoad(GameTestHelper test) {
        test.assertTrue(RootPitLayout.verify().isEmpty(),
                "Layout must verify before the treasure checks: " + RootPitLayout.verify());
        Map<Long, RootPitLayout.Material> first = RootPitLayout.snapshot();
        Map<Long, RootPitLayout.Material> second = RootPitLayout.snapshot();
        test.assertTrue(first.equals(second), "The west treasures must be deterministic");

        int caches = 0, knots = 0;
        for (RootPitLayout.Material m : first.values()) {
            if (m == RootPitLayout.Material.RAIN_CACHE_EAST) caches++;
            if (m == RootPitLayout.Material.SAP_KNOT_EAST) knots++;
        }
        test.assertTrue(caches == 1, "Exactly one rain cache in the pit, got " + caches);
        test.assertTrue(knots == 1, "Exactly one sap knot in the pit, got " + knots);

        int cx = RootPitLayout.CACHE_X, cy = RootPitLayout.CACHE_Y, cz = RootPitLayout.CACHE_Z;
        int kx = RootPitLayout.KNOT_X, ky = RootPitLayout.KNOT_Y, kz = RootPitLayout.KNOT_Z;
        test.assertTrue(!(cx == kx && cy == ky && cz == kz), "The cache and the knot must not share a cell");
        test.assertTrue(first.get(RootPitLayout.key3(cx, cy, cz)) == RootPitLayout.Material.RAIN_CACHE_EAST,
                "The cache must be at the documented cell");
        test.assertTrue(first.get(RootPitLayout.key3(kx, ky, kz)) == RootPitLayout.Material.SAP_KNOT_EAST,
                "The knot must be at the documented cell");

        // Both are embedded in the inner west course with the sealed shell behind them.
        test.assertTrue(isSolid(first, cx - 1, cy, cz), "The cache must be set into a solid wall");
        test.assertTrue(first.get(RootPitLayout.key3(kx - 1, ky, kz)) == RootPitLayout.Material.LOG_Y,
                "The knot must grow from a real bannerfig trunk");
        test.assertTrue(first.get(RootPitLayout.key3(cx, cy - 1, cz)) == RootPitLayout.Material.CALCITE,
                "The cache must sit on a pale calcite shelf");
        test.assertTrue(first.get(RootPitLayout.key3(cx, cy, RootPitLayout.CACHE_LAMP_Z)) == RootPitLayout.Material.LANTERN,
                "The cache must be marked by a lantern on the same shelf");
        // The pale cue is a short run, not a new wall.
        int pale = 0;
        for (int z = RootPitLayout.CACHE_SHELF_Z0; z <= RootPitLayout.CACHE_SHELF_Z1; z++)
            if (first.get(RootPitLayout.key3(cx, cy - 1, z)) == RootPitLayout.Material.CALCITE) pale++;
        test.assertTrue(pale >= 2 && pale <= 3, "The pale shelf must be a short run of 2-3, got " + pale);

        // The knot is met on the way down, the cache after it.
        test.assertTrue(kz < cz, "The knot must sit higher up the descent than the cache");
        test.succeed();
    }

    /** Every generated pit puts the same pair of blocks, and nothing else, in the west wall. */
    @GameTest(template = "root_walk_test")
    public static void everyGeneratedPitGetsOneCacheAndOneKnot(GameTestHelper test) {
        for (int ox : new int[]{8, -40, 0, 33}) {
            for (int oz : new int[]{8, -40, 0, 33}) {
                Map<Long, RootPitLayout.Material> union = new HashMap<>();
                for (RootPitPiece piece : RootPit.pieces(new BlockPos(ox, 100, oz))) {
                    union.putAll(localMap(piece));
                }
                int caches = 0, knots = 0;
                for (RootPitLayout.Material m : union.values()) {
                    if (m == RootPitLayout.Material.RAIN_CACHE_EAST) caches++;
                    if (m == RootPitLayout.Material.SAP_KNOT_EAST) knots++;
                }
                test.assertTrue(caches == 1 && knots == 1,
                        "Origin " + ox + "," + oz + " must yield one cache and one knot, got " + caches + "/" + knots);
                test.assertTrue(union.get(RootPitLayout.key3(RootPitLayout.CACHE_X, RootPitLayout.CACHE_Y, RootPitLayout.CACHE_Z))
                                == RootPitLayout.Material.RAIN_CACHE_EAST,
                        "Origin " + ox + "," + oz + " lost the cache cell");
            }
        }
        test.succeed();
    }

    /** The cache and knot each belong to exactly one chunk slice, so no later pass can overwrite them. */
    @GameTest(template = "root_walk_test")
    public static void eachTreasureIsOwnedByOneSlice(GameTestHelper test) {
        BlockPos origin = new BlockPos(8, 100, 8);
        int cacheSlices = 0, knotSlices = 0;
        for (RootPitPiece piece : RootPit.pieces(origin)) {
            Map<Long, RootPitLayout.Material> slice = localMap(piece);
            if (slice.get(RootPitLayout.key3(RootPitLayout.CACHE_X, RootPitLayout.CACHE_Y, RootPitLayout.CACHE_Z))
                    == RootPitLayout.Material.RAIN_CACHE_EAST) cacheSlices++;
            if (slice.get(RootPitLayout.key3(RootPitLayout.KNOT_X, RootPitLayout.KNOT_Y, RootPitLayout.KNOT_Z))
                    == RootPitLayout.Material.SAP_KNOT_EAST) knotSlices++;
            // No slice may place either block anywhere else.
            int otherCaches = 0, otherKnots = 0;
            for (Map.Entry<Long, RootPitLayout.Material> e : slice.entrySet()) {
                if (e.getValue() == RootPitLayout.Material.RAIN_CACHE_EAST
                        && e.getKey() != RootPitLayout.key3(RootPitLayout.CACHE_X, RootPitLayout.CACHE_Y, RootPitLayout.CACHE_Z))
                    otherCaches++;
                if (e.getValue() == RootPitLayout.Material.SAP_KNOT_EAST
                        && e.getKey() != RootPitLayout.key3(RootPitLayout.KNOT_X, RootPitLayout.KNOT_Y, RootPitLayout.KNOT_Z))
                    otherKnots++;
            }
            test.assertTrue(otherCaches == 0 && otherKnots == 0,
                    "A slice placed a treasure outside the documented cells: " + otherCaches + "/" + otherKnots);
        }
        test.assertTrue(cacheSlices == 1, "Exactly one slice must own the cache, got " + cacheSlices);
        test.assertTrue(knotSlices == 1, "Exactly one slice must own the knot, got " + knotSlices);
        test.succeed();
    }

    /** The real blocks written by the west/north slice carry the sealed-rich and ripe-east states. */
    @GameTest(template = "root_walk_test")
    public static void westSliceWritesRealCacheAndKnotBlocks(GameTestHelper test) {
        BlockPos origin = new BlockPos(8, 100, 8);
        RootPitPiece piece = RootPit.pieces(origin).stream()
                .filter(p -> p.getBoundingBox().minX() <= origin.getX() + RootPitLayout.CACHE_X
                        && origin.getX() + RootPitLayout.CACHE_X <= p.getBoundingBox().maxX()
                        && p.getBoundingBox().minZ() <= origin.getZ() + RootPitLayout.CACHE_Z
                        && origin.getZ() + RootPitLayout.CACHE_Z <= p.getBoundingBox().maxZ())
                .findFirst().orElseThrow();
        test.assertTrue(piece.getBoundingBox().minX() < origin.getX(),
                "The cache must live in the west, negative-coordinate slice");

        BlockPos anchor = test.absolutePos(new BlockPos(22, 28, 22));
        BlockPos cache = anchor.offset(RootPitLayout.CACHE_X, RootPitLayout.CACHE_Y, RootPitLayout.CACHE_Z);
        BlockPos knot = anchor.offset(RootPitLayout.KNOT_X, RootPitLayout.KNOT_Y, RootPitLayout.KNOT_Z);
        var world = test.getLevel();
        int[] writes = {0};
        for (RootPitPiece slice : RootPit.pieces(origin)) {
            slice.buildLocal((x, y, z, material) -> {
                BlockPos pos = anchor.offset(x, y, z);
                int tx = pos.getX() - test.absolutePos(BlockPos.ZERO).getX();
                int ty = pos.getY() - test.absolutePos(BlockPos.ZERO).getY();
                int tz = pos.getZ() - test.absolutePos(BlockPos.ZERO).getZ();
                if (tx < 0 || tx > 30 || ty < 0 || ty > 45 || tz < 0 || tz > 30) return;
                world.setBlock(pos, RootPitPiece.state(material), 2);
                writes[0]++;
            });
        }
        test.assertTrue(writes[0] > 1000, "The whole pit should write a substantial shell, got " + writes[0]);

        var cacheState = world.getBlockState(cache);
        test.assertTrue(cacheState.is(RainCache.get()), "The west cache must be a real rain cache block");
        test.assertTrue(cacheState.getValue(RainCache.STAGE) == 0, "The west cache must arrive sealed");
        test.assertTrue(cacheState.getValue(RainCache.RICH), "The west cache must be the rich puzzle cache");
        test.assertTrue(cacheState.getValue(RainCache.FACING) == net.minecraft.core.Direction.EAST,
                "The west cache must face east, onto the descent");

        var knotState = world.getBlockState(knot);
        test.assertTrue(knotState.is(Pyrion.SAP_KNOT.get()), "The west knot must be a real sap knot block");
        test.assertTrue(knotState.getValue(SapKnot.FACE) == net.minecraft.core.Direction.EAST,
                "The west knot must face east, onto the descent");
        test.assertTrue(knotState.getValue(SapKnot.RIPE), "The west knot must arrive ripe");
        test.assertTrue(knotState.canSurvive(world, knot),
                "The west knot must survive on its real bannerfig trunk");
        test.assertTrue(world.getBlockState(knot.offset(-1, 0, 0)).is(WorkshopTrees.BANNERFIG.log.get()),
                "The bannerfig trunk behind the knot must be a real log");
        test.assertTrue(world.getBlockState(knot.offset(1, 0, 0)).isAir(),
                "The knot must look into open air over the rail");
        test.succeed();
    }

    /** Walk-and-use: resin unlocks, an empty hand pays once, a second attempt pays nothing. */
    @GameTest(template = "root_walk_test", timeoutTicks = 200)
    public static void pitCachePaysOnceAfterResinAndNeverTwice(GameTestHelper test) {
        BlockPos origin = new BlockPos(8, 100, 8);
        BlockPos anchor = test.absolutePos(new BlockPos(22, 28, 22));
        var world = test.getLevel();
        for (RootPitPiece slice : RootPit.pieces(origin)) {
            slice.buildLocal((x, y, z, material) -> {
                BlockPos pos = anchor.offset(x, y, z);
                int tx = pos.getX() - test.absolutePos(BlockPos.ZERO).getX();
                int ty = pos.getY() - test.absolutePos(BlockPos.ZERO).getY();
                int tz = pos.getZ() - test.absolutePos(BlockPos.ZERO).getZ();
                if (tx < 0 || tx > 30 || ty < 0 || ty > 45 || tz < 0 || tz > 30) return;
                world.setBlock(pos, RootPitPiece.state(material), 2);
            });
        }
        BlockPos cache = anchor.offset(RootPitLayout.CACHE_X, RootPitLayout.CACHE_Y, RootPitLayout.CACHE_Z);
        BlockPos knot = anchor.offset(RootPitLayout.KNOT_X, RootPitLayout.KNOT_Y, RootPitLayout.KNOT_Z);

        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var knotHit = rayFromPath(test, player, anchor, knot, 0.16);
        var picked = world.getBlockState(knot).useWithoutItem(world, player, knotHit);
        var resin = player.getMainHandItem();
        test.assertTrue(picked.consumesAction() && resin.is(Pyrion.RING_RESIN.get()) && resin.getCount() == 1,
                "The player must actually receive one resin from the knot");
        test.assertTrue(!SapKnot.harvest(world, knot), "The west knot must not be harvested twice in a row");
        test.assertTrue(world.getBlockTicks().hasScheduledTick(knot, Pyrion.SAP_KNOT.get()),
                "The west knot must schedule its regrowth");

        var hit = rayFromPath(test, player, anchor, cache, 0.5);
        player.getInventory().selected = 1;
        var sealed = world.getBlockState(cache).useWithoutItem(world, player, hit);
        test.assertTrue(sealed.consumesAction(), "A sealed cache must answer an empty hand");
        test.assertTrue(world.getBlockState(cache).getValue(RainCache.STAGE) == 0, "The seal must stay shut");

        // 3. Resin unlocks it and is consumed one for one.
        player.getInventory().selected = 0;
        var unlocked = world.getBlockState(cache).useItemOn(resin, world, player,
                net.minecraft.world.InteractionHand.MAIN_HAND, hit);
        test.assertTrue(resin.isEmpty(), "The seal consumes the harvested resin");
        test.assertTrue(unlocked.consumesAction(), "Ringing resin must unlock the west cache");
        test.assertTrue(world.getBlockState(cache).getValue(RainCache.STAGE) == 1, "Stage 0 becomes stage 1");
        test.assertTrue(world.getBlockState(cache).getValue(RainCache.RICH), "The rich flag survives unlocking");
        test.assertTrue(world.getBlockState(cache).getValue(RainCache.FACING) == net.minecraft.core.Direction.EAST,
                "Unlocking must not change the facing");

        // 4. An empty hand pays out exactly once.
        player.getInventory().items.set(player.getInventory().selected, net.minecraft.world.item.ItemStack.EMPTY);
        var opened = world.getBlockState(cache).useWithoutItem(world, player, hit);
        test.assertTrue(opened.consumesAction(), "An empty hand must open the unlocked cache");
        int crystals = countOf(player, Pyrion.CRYSTAL.get());
        int raw = countOf(player, Pyrion.RAW_RING.get());
        test.assertTrue(crystals >= 2 && crystals <= 3, "The rich cache gives 2-3 crystals, got " + crystals);
        test.assertTrue(raw == 1, "The rich cache gives exactly one raw ringing iron, got " + raw);
        test.assertTrue(world.getBlockState(cache).getValue(RainCache.STAGE) == 2, "The cache opens into stage 2");

        // 5. A second attempt cannot pay twice.
        var again = world.getBlockState(cache).useWithoutItem(world, player, hit);
        test.assertTrue(again.consumesAction(), "An opened cache still answers");
        test.assertTrue(countOf(player, Pyrion.CRYSTAL.get()) == crystals, "A second attempt must not add crystals");
        test.assertTrue(countOf(player, Pyrion.RAW_RING.get()) == raw, "A second attempt must not add raw iron");
        test.assertTrue(world.getBlockState(cache).getValue(RainCache.STAGE) == 2, "Re-reading keeps stage 2");
        test.succeed();
    }

    private static boolean isSolid(Map<Long, RootPitLayout.Material> full, int x, int y, int z) {
        RootPitLayout.Material m = full.get(RootPitLayout.key3(x, y, z));
        return m != null && m != RootPitLayout.Material.AIR;
    }

    private static net.minecraft.world.phys.BlockHitResult rayFromPath(GameTestHelper test,
            net.minecraft.world.entity.player.Player player, BlockPos anchor, BlockPos target, double offsetX) {
        var world = test.getLevel();
        var local = target.subtract(anchor);
        var candidates = RootPitLayout.standCells(RootPitLayout.snapshot(), local.getX(), local.getY(), local.getZ());
        var point = new net.minecraft.world.phys.Vec3(target.getX() + offsetX, target.getY() + 0.5, target.getZ() + 0.5);
        StringBuilder misses = new StringBuilder();
        for (int[] cell : candidates) {
            BlockPos stand = anchor.offset(cell[0], cell[1], cell[2]);
            if (world.getBlockState(stand.below()).isAir() || !world.isEmptyBlock(stand)
                    || !world.isEmptyBlock(stand.above()) || !world.isEmptyBlock(stand.above(2))) continue;
            player.setPos(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
            var eye = player.getEyePosition();
            var hit = world.clip(new net.minecraft.world.level.ClipContext(eye, point,
                    net.minecraft.world.level.ClipContext.Block.OUTLINE,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, player));
            double distance = hit.getLocation().distanceTo(eye);
            if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && target.equals(hit.getBlockPos())
                    && distance <= player.blockInteractionRange()) return hit;
            misses.append(stand.subtract(anchor)).append(" hit ").append(hit.getBlockPos().subtract(anchor))
                    .append(" ").append(hit.getType()).append(" distance ").append(distance).append(" / ")
                    .append(player.blockInteractionRange());
        }
        throw new AssertionError("No survival click from the path to " + local + " from " + candidates.size() + " positions " + misses);
    }

    private static int countOf(net.minecraft.world.entity.player.Player player, net.minecraft.world.item.Item item) {
        int n = 0;
        for (net.minecraft.world.item.ItemStack stack : player.getInventory().items)
            if (stack.is(item)) n += stack.getCount();
        return n;
    }

    private static net.minecraft.world.level.block.state.BlockState blockAt(GameTestHelper test, BlockPos anchor,
                                                                          int x, int y, int z) {
        return test.getLevel().getBlockState(anchor.offset(x, y, z));
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 130)
    public static void beetleVisitsRipeResin(GameTestHelper test) {
        beetleVisit(test, false);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 130)
    public static void beetleLosesSightOfResin(GameTestHelper test) {
        beetleVisit(test, true);
    }

    @GameTest(template = "root_walk_test")
    public static void crabTradesItsFirstShellOnlyOnce(GameTestHelper test) {
        var level = test.getLevel();
        var crab = WoodlandFauna.CRAB.get().create(level);
        var first = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var next = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var pot = net.minecraft.world.item.Items.FLOWER_POT;
        var reward = Pyrion.CLAY_SHELL.get().asItem();
        first.setItemInHand(hand, new net.minecraft.world.item.ItemStack(pot, 2));
        next.setItemInHand(hand, new net.minecraft.world.item.ItemStack(pot));
        test.assertTrue(crab.interact(first, hand).consumesAction() && crab.wearsPot(), "Pot must replace the original shell");
        crab.interact(next, hand);
        test.assertTrue(first.getInventory().countItem(reward) == 1 && first.getInventory().countItem(pot) == 1
                && next.getInventory().countItem(reward) == 0 && next.getInventory().countItem(pot) == 1, "Same tick duplicate trade");
        var saved = crab.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        var loaded = WoodlandFauna.CRAB.get().create(level);
        loaded.load(saved);
        loaded.interact(next, hand);
        test.assertTrue(loaded.wearsPot() && next.getInventory().countItem(reward) == 0
                && next.getInventory().countItem(pot) == 1, "Reload duplicated a clay shell");
        saved.remove("PotShell");
        loaded.load(saved);
        test.assertTrue(!loaded.wearsPot(), "Legacy crab lost its original shell");
        test.succeed();
    }

    private static void beetleVisit(GameTestHelper test, boolean obstruct) {
        var world = test.getLevel();
        var base = test.absolutePos(new BlockPos(10, 3, 10));
        for (var pos : BlockPos.betweenClosed(base.offset(-7, -1, -3), base.offset(7, -1, 3))) {
            world.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
        }
        var ripe = base.east(5).above();
        var empty = base.west(2).above();
        var log = WorkshopTrees.BANNERFIG.log.get().defaultBlockState();
        world.setBlockAndUpdate(ripe.east(), log);
        world.setBlockAndUpdate(empty.west(), log);
        var knot = Pyrion.SAP_KNOT.get().defaultBlockState();
        world.setBlockAndUpdate(ripe, knot.setValue(SapKnot.FACE, net.minecraft.core.Direction.WEST));
        world.setBlockAndUpdate(empty, knot.setValue(SapKnot.FACE, net.minecraft.core.Direction.EAST).setValue(SapKnot.RIPE, false));
        var beetle = new WoodlandFauna(WoodlandFauna.BEETLE.get(), world);
        // Exercise a fresh spawn before the first ground contact.
        beetle.setPos(base.getX() + .5, base.getY() + 1.5, base.getZ() + .5);
        world.addFreshEntity(beetle);
        test.runAfterDelay(65, () -> {
            test.assertTrue(net.minecraft.world.phys.Vec3.atBottomCenterOf(ripe.below()).closerThan(beetle.position(), .55),
                    "Beetle should choose the farther ripe knot " + beetle.position());
            test.assertTrue(beetle.probing(), "Beetle did not signal the ripe knot");
            if (obstruct) {
                world.setBlockAndUpdate(ripe.west(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                test.runAfterDelay(8, () -> {
                    test.assertTrue(!beetle.probing(), "Beetle signalled through a new wall");
                    test.assertTrue(world.getBlockState(ripe).getValue(SapKnot.RIPE), "Obstruction consumed resin");
                    beetle.discard();
                    test.succeed();
                });
                return;
            }
            test.assertTrue(SapKnot.harvest(world, ripe), "Beetle must leave the resin for the player");
            test.runAfterDelay(8, () -> {
                test.assertTrue(!world.getBlockState(ripe).getValue(SapKnot.RIPE), "Beetle refilled a harvested knot");
                test.assertTrue(!beetle.probing(), "Beetle still signals harvested resin");
                beetle.discard();
                test.succeed();
            });
        });
    }
}
