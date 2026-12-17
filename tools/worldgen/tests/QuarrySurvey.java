package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class QuarrySurvey {
    private static void walk(GameTestHelper test, ServerLevel world, BlockPos p, BlockPos last) {
        var ground = world.getBlockState(p.below());
        test.assertTrue(ground.isCollisionShapeFullBlock(world, p.below()), "Quarry floor " + p + ground);
        test.assertTrue(!world.getBlockCollisions(null, new AABB(p).expandTowards(0, 2, 0).deflate(.001)).iterator().hasNext()
                && world.getFluidState(p).isEmpty(), "Blocked quarry path " + p + world.getBlockState(p));
        if (last != null) test.assertTrue(Math.abs(p.getX() - last.getX()) + Math.abs(p.getZ() - last.getZ()) <= 1
                && Math.abs(p.getY() - last.getY()) <= 1, "Broken quarry trail " + last + " to " + p);
    }

    private static BlockHitResult aim(GameTestHelper test, ServerLevel world, Player player,
                                      BlockPos origin, BlockPos target) {
        var local = target.subtract(origin);
        var candidates = RootPitLayout.standCells(RootPitLayout.snapshot(), local.getX(), local.getY(), local.getZ());
        var outline = world.getBlockState(target).getShape(world, target);
        test.assertTrue(!outline.isEmpty(), "Missing outline " + target + world.getBlockState(target));
        var point = outline.bounds().getCenter().add(Vec3.atLowerCornerOf(target));
        var misses = new StringBuilder();
        for (var cell : candidates) {
            var feet = origin.offset(cell[0], cell[1], cell[2]);
            walk(test, world, feet, null);
            player.setPos(feet.getX() + .5, feet.getY(), feet.getZ() + .5);
            var eye = player.getEyePosition();
            var hit = world.clip(new ClipContext(eye, point, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.BLOCK && target.equals(hit.getBlockPos())
                    && eye.distanceTo(hit.getLocation()) <= player.blockInteractionRange()) {
                System.out.println("QUARRY target=" + target + " feet=" + feet + " distance=" + eye.distanceTo(hit.getLocation()));
                return hit;
            }
            misses.append(feet).append(" hits ").append(hit.getBlockPos()).append(world.getBlockState(hit.getBlockPos()))
                    .append(" at ").append(eye.distanceTo(hit.getLocation())).append(" ");
        }
        throw new IllegalStateException("No reachable quarry fixture " + target + " " + misses);
    }

    private static void treasure(GameTestHelper test, ServerLevel world, BlockPos origin, net.minecraft.world.item.ItemStack fromFig) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var knot = origin.offset(RootPitLayout.KNOT_X, RootPitLayout.KNOT_Y, RootPitLayout.KNOT_Z);
        var box = origin.offset(RootPitLayout.CACHE_X, RootPitLayout.CACHE_Y, RootPitLayout.CACHE_Z);
        var pick = aim(test, world, player, origin, knot);
        world.getBlockState(knot).useWithoutItem(world, player, pick);
        var resin = player.getMainHandItem();
        test.assertTrue(resin.is(Pyrion.RING_RESIN.get()) && resin.getCount() == 1, "Quarry harvest failed");
        var hit = aim(test, world, player, origin, box);
        var seal = world.getBlockState(box);
        test.assertTrue(seal.is(RainCache.get()) && seal.getValue(RainCache.STAGE) == 0
                && seal.getValue(RainCache.RICH), "Missing quarry seal");
        if (!fromFig.isEmpty()) {
            ExpeditionSurvey.verify(test, world, origin, fromFig, resin);
            test.assertTrue(world.getBlockState(box).getValue(RainCache.STAGE) == 0, "Quarry cache opened");
            return;
        }
        seal.useItemOn(resin, world, player, InteractionHand.MAIN_HAND, hit);
        test.assertTrue(resin.isEmpty() && world.getBlockState(box).getValue(RainCache.STAGE) == 1, "Quarry unlock failed");
        world.getBlockState(box).useWithoutItem(world, player, hit);
        int crystals = player.getInventory().countItem(Pyrion.CRYSTAL.get());
        test.assertTrue(player.getInventory().countItem(Pyrion.RAW_RING.get()) == 1 && crystals >= 2 && crystals <= 3
                && world.getBlockState(box).getValue(RainCache.STAGE) == 2 && !RainCache.open(world, box, player),
                "Quarry payout failed");
        System.out.println("QUARRY reward=1 crystals=" + crystals + " cache=" + box);
    }

    private static void surveyApproaches(ServerLevel world) {
        var generator = world.getChunkSource().getGenerator();
        var random = world.getChunkSource().randomState();
        var spread = new QuarryPlacement();
        var surface = net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG;
        var floor = net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG;
        int eligible = 0, retained = 0, sampled = 0, adjusted = 0;
        int[][] corners = {{-22,-22}, {-22,21}, {21,-22}, {21,21}};
        for (int i = -8; i <= 8; i++) {
            for (int j = -8; j <= 8; j++) {
                var chunk = spread.getPotentialStructureChunk(world.getSeed(), i * spread.spacing(), j * spread.spacing());
                if (chunk.equals(QuarryTrail.PIT)) continue;
                sampled++;
                int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
                if (HighwoodPlan.conflictsWithPit(x, z)) continue;
                int y = generator.getBaseHeight(x, z, surface, world, random);
                if (y != generator.getBaseHeight(x, z, floor, world, random)) continue;
                if (y + RootPitLayout.MIN_Y <= world.getMinBuildHeight() || y + RootPitLayout.MAX_Y >= world.getMaxBuildHeight()) continue;
                var biome = generator.getBiomeSource().getNoiseBiome(x >> 2, y >> 2, z >> 2, random.sampler());
                if (!biome.is(Pyrion.id("highwood"))) continue;
                int low = y, high = y;
                for (int[] corner : corners) {
                    int cx = x + corner[0], cz = z + corner[1];
                    int h = generator.getBaseHeight(cx, cz, surface, world, random);
                    if (h != generator.getBaseHeight(cx, cz, floor, world, random)) {
                        low = Integer.MIN_VALUE;
                        break;
                    }
                    low = Math.min(low, h);
                    high = Math.max(high, h);
                }
                if (low <= generator.getSeaLevel() || high - low > 3) continue;
                eligible++;
                boolean dryStep = true;
                boolean dry = true;
                int lower = y - 1, upper = y + 1;
                for (int lane = -1; lane <= 1; lane++) {
                    int edge = z + RootPitLayout.MIN_Z - 1;
                    int ground = generator.getBaseHeight(x + lane, edge, floor, world, random);
                    int top = generator.getBaseHeight(x + lane, edge, surface, world, random);
                    dryStep &= RootPit.approachFits(y, ground, top);
                    dry &= ground == top;
                    lower = Math.max(lower, ground - 1);
                    upper = Math.min(upper, ground + 1);
                }
                var grade = RootPit.entranceHeight(y, low, high, lower, upper, false);
                if (dry && grade.isPresent() && grade.getAsInt() > generator.getSeaLevel()
                        && grade.getAsInt() + RootPitLayout.MIN_Y > world.getMinBuildHeight()
                        && grade.getAsInt() + RootPitLayout.MAX_Y < world.getMaxBuildHeight()) adjusted++;
                if (dryStep) retained++;
            }
        }
        System.out.println("QUARRY terrain seed=" + world.getSeed() + " sampled=" + sampled + " before=" + eligible + " fixed=" + retained + " adjusted=" + adjusted);
    }

    private static void verifyHill(GameTestHelper test, ServerLevel world, ChunkPos chunk, boolean wet) {
        var start = world.getChunk(chunk.x, chunk.z).getAllStarts().values().stream()
                .filter(s -> s.isValid() && s.getStructure() instanceof HollowHill).findFirst();
        test.assertTrue(start.isPresent(), "Missing hillside at " + chunk);
        var hill = (HollowHillPiece) start.orElseThrow().getPieces().getFirst();
        int ore = 0, flowers = 0, water = 0, crystals = 0, rich = 0, stashes = 0;
        BlockPos last = null;
        for (int v = 14; v >= -4; v--) {
            var feet = hill.site(0, HollowHillPiece.pathHeight(v), v);
            walk(test, world, feet, last);
            last = feet;
        }
        for (var pos : BlockPos.betweenClosed(hill.site(-8, -6, -8), hill.site(8, 5, 8))) {
            var state = world.getBlockState(pos);
            if (state.is(Pyrion.ROOT_BLOOM.get())) flowers++;
            if (state.is(Pyrion.RING_BLOOM.get())) crystals++;
            if (state.is(Pyrion.RING_ORE.get())) ore++;
            if (state.is(Pyrion.RICH.get())) rich++;
            if (state.is(RainCache.get())) {
                stashes++;
                test.assertTrue(!state.getValue(RainCache.RICH) && state.getValue(RainCache.STAGE) == 1, "Hill stash seal");
            }
            if (state.is(Blocks.WATER)) water++;
        }
        System.out.println("QUARRY hill wet=" + wet + " mouth=" + hill.site(0, 0, 12) + " center=" + hill.site(0, -4, 0)
                + " ore=" + ore + " flowers=" + flowers + " water=" + water + " crystals=" + crystals);
        test.assertTrue(wet ? flowers > 0 && water > 0 : ore >= 4 && ore <= 6 && rich == 1 && crystals > 0, "Hill contents " + chunk);
        test.assertTrue(stashes == (hill.hasStash() ? 1 : 0), "Hill stash distribution");
    }

    static void verify(GameTestHelper test, ServerLevel world, net.minecraft.world.item.ItemStack fromFig) {
        if (world.getSeed() == 0L) {
            verifyHill(test, world, HollowHill.WET_SITE, true);
            verifyHill(test, world, HollowHill.ORE_SITE, false);
        }
        var registry = world.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var pit = registry.getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE, Pyrion.id("root_pit")));
        var origin = new BlockPos(QuarryTrail.X, QuarryTrail.HEIGHT, QuarryTrail.Z);
        var hit = world.getChunkSource().getGenerator().findNearestMapStructure(world, HolderSet.direct(pit),
                HighwoodPlan.ARRIVAL, 4, false);
        test.assertTrue(hit != null && new ChunkPos(hit.getFirst()).equals(QuarryTrail.PIT), "Quarry locate " + hit);
        var start = world.getChunkAt(origin).getStartForStructure(pit.value());
        test.assertTrue(start != null && start.isValid() && start.getPieces().size() == 9, "Missing quarry pieces");
        surveyApproaches(world);
        var sample = new java.util.TreeSet<String>();
        BlockPos prior = new BlockPos(HighwoodPlan.roadX(QuarryTrail.FORK), HighwoodPlan.pathY(QuarryTrail.FORK), QuarryTrail.FORK);
        int steps = 0;
        for (int z = QuarryTrail.FORK; z < QuarryTrail.MOUTH; z++) {
            for (int x = QuarryTrail.x(z); x <= QuarryTrail.x(z + 1); x++) {
                var p = new BlockPos(x, QuarryTrail.y(z), z);
                walk(test, world, p, prior);
                var floor = world.getBlockState(p.below());
                test.assertTrue(floor.is(Blocks.COARSE_DIRT) || floor.is(Blocks.ROOTED_DIRT)
                        || floor.is(WorkshopTrees.BANNERFIG.planks.get()), "Unmarked quarry path " + p + floor);
                prior = p;
                sample.add(p.toShortString() + " " + floor);
                steps++;
            }
        }
        for (int z : new int[]{QuarryTrail.FORK + 3, QuarryTrail.MOUTH - 12, QuarryTrail.MOUTH - 4}) {
            test.assertTrue(world.getBlockState(QuarryTrail.sign(z).above(2)).is(Blocks.LANTERN), "Missing quarry light " + z);
        }
        for (var cell : RootPitLayout.ROUTE) {
            var p = origin.offset(cell[0], cell[1], cell[2]);
            if (p.equals(origin.offset(-3, -26, -18))) break;
            walk(test, world, p, prior);
            prior = p;
        }
        test.assertTrue(prior.equals(origin.offset(-4, -26, -18)), "Missing ladder landing " + prior);
        for (int y = -26; y <= 0; y++) {
            var rung = origin.offset(-3, y, -18);
            var state = world.getBlockState(rung);
            test.assertTrue(state.is(Blocks.LADDER) && state.canSurvive(world, rung), "Ladder gap " + rung);
            sample.add(rung.toShortString() + " " + state);
        }
        BlockPos shore = origin.offset(8, -25, 5);
        walk(test, world, shore, null);
        for (var step : RootHollow.PATH) {
            var next = origin.offset(step.x(), step.y(), step.z());
            walk(test, world, next, shore);
            shore = next;
        }
        System.out.println("QUARRY hollow=" + RootHollow.PATH.size() + " end=" + shore);
        var top = origin.offset(-3, 0, -18);
        test.assertTrue(!world.getBlockCollisions(null, new AABB(top.above()).expandTowards(0, 1, 0)
                .deflate(.001)).iterator().hasNext(), "Blocked ladder top");
        prior = top;
        for (int x = -2; x <= 0; x++) {
            var step = origin.offset(x, 0, -18);
            walk(test, world, step, prior);
            prior = step;
        }
        for (int z = -19; z >= RootPitLayout.MIN_Z - 1; z--) {
            var step = origin.offset(0, 0, z);
            walk(test, world, step, prior);
            prior = step;
        }
        for (var c : RootPitLayout.CLUSTERS) {
            var vein = origin.offset(c[0], c[1], c[2]);
            test.assertTrue(world.getBlockState(vein).is(Pyrion.RING_ORE.get()), "Missing vein");
            boolean exposed = false;
            for (var rock : BlockPos.betweenClosed(vein.offset(-3, -2, -3), vein.offset(3, 2, 3))) {
                if (!world.getBlockState(rock).is(Pyrion.CHIME_STONE.get())) continue;
                test.assertTrue(ChimeStone.resonates(world, rock), "Silent chime stone beside ore at " + rock);
                for (var side : net.minecraft.core.Direction.values()) {
                    if (world.isEmptyBlock(rock.relative(side))) exposed = true;
                }
            }
            test.assertTrue(exposed, "No exposed chime stone at " + vein);
        }
        test.assertTrue(world.getBlockState(origin.offset(-17, -1, -13)).is(RainCache.get()), "Missing pit cache");
        test.assertTrue(world.getBlockState(origin.offset(-17, -1, -16)).is(Pyrion.SAP_KNOT.get()), "Missing pit knot");
        test.assertTrue(world.getBlockState(origin.offset(0, -14, 12)).is(WorkshopTrees.COPPERPINE.planks.get()),
                "Missing copperpine bridge deck");
        int bridgePlanks = 0;
        int ringingIron = 0, pyrion = 0, richPyrion = 0;
        int iron = 0, copper = 0, coal = 0;
        int deepIron = 0, deepCopper = 0;
        for (var pos : BlockPos.betweenClosed(origin.offset(-22, -27, -22), origin.offset(21, 4, 21))) {
            var state = world.getBlockState(pos);
            if (state.is(Pyrion.GROVE_SILL.get())) test.fail("Gate sill in quarry at " + pos);
            if (state.is(WorkshopTrees.COPPERPINE.planks.get())) bridgePlanks++;
            if (state.is(Pyrion.RING_ORE.get())) ringingIron++;
            if (state.is(Pyrion.ORE.get())) pyrion++;
            if (state.is(Pyrion.RICH.get())) richPyrion++;
            if (state.is(Blocks.IRON_ORE)) iron++;
            if (state.is(Blocks.COPPER_ORE)) copper++;
            if (state.is(Blocks.COAL_ORE)) coal++;
            if (pos.getY() <= origin.getY() - 24) {
                if (state.is(Blocks.IRON_ORE)) deepIron++;
                if (state.is(Blocks.COPPER_ORE)) deepCopper++;
            }
            if (state.is(Pyrion.RING_ORE.get()) || state.is(Pyrion.RICH.get()) || state.is(Pyrion.SAP_KNOT.get())
                    || state.is(RainCache.get()) || state.is(WorkshopTrees.COPPERPINE.planks.get())) {
                sample.add(pos.toShortString() + " " + state);
            }
        }
        System.out.println("QUARRY bridge=" + bridgePlanks + " sills=0 ringingIron=" + ringingIron
                + " pyrion=" + pyrion + " richPyrion=" + richPyrion
                + " iron=" + iron + " copper=" + copper + " coal=" + coal);
        test.assertTrue(ringingIron >= 64 && pyrion >= 48 && richPyrion >= 32 && iron >= 8 && copper >= 4 && coal >= 4,
                "The main pit lost a seam during world decoration");
        test.assertTrue(deepIron > 0 && deepCopper > 0, "Missing deep companion ores " + deepIron + "/" + deepCopper);
        var comparison = origin.west(64);
        int outside = 0;
        for (var pos : BlockPos.betweenClosed(comparison.offset(-22, -27, -22), comparison.offset(21, 4, 21))) {
            var state = world.getBlockState(pos);
            if (state.is(Pyrion.RING_ORE.get()) || state.is(Pyrion.ORE.get()) || state.is(Pyrion.RICH.get())) outside++;
        }
        int inside = ringingIron + pyrion + richPyrion;
        System.out.println("QUARRY volume=44x32x44 ores=" + inside + " west64=" + outside);
        test.assertTrue(inside > 2 * outside, "Background ore competes with the quarry");
        try {
            java.nio.file.Files.write(java.nio.file.Path.of("..", "quarry-route.txt"), sample);
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        // A direct arrival at the broken limb can claim the ordinary cache before the west seal.
        var branch = origin.offset(5, -7, 1);
        var perch = branch.east();
        walk(test, world, perch, null);
        var stash = world.getBlockState(branch);
        test.assertTrue(stash.is(RainCache.get()) && !stash.getValue(RainCache.RICH)
                && stash.getValue(RainCache.STAGE) == 1, "Unsealed branch cache missing");
        var visitor = test.makeMockPlayer(GameType.SURVIVAL);
        visitor.setPos(perch.getX() + .5, perch.getY(), perch.getZ() + .5);
        var click = world.clip(new ClipContext(visitor.getEyePosition(), Vec3.atCenterOf(branch),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, visitor));
        test.assertTrue(click.getType() == HitResult.Type.BLOCK && click.getBlockPos().equals(branch), "Blocked branch cache");
        stash.useWithoutItem(world, visitor, click);
        test.assertTrue(world.getBlockState(branch).getValue(RainCache.STAGE) == 2
                && !visitor.getInventory().isEmpty() && !RainCache.open(world, branch, visitor), "Branch reward");
        System.out.println("QUARRY open branch=" + branch);
        treasure(test, world, origin, fromFig);
        System.out.println("QUARRY center=" + origin + " steps=" + steps + " route=" + RootPitLayout.ROUTE.size() + " rungs=27");
    }
}
