package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Survey the wild stand west of the entry, outside both authored landmarks. */
final class WildFigSurvey {
    static void verify(GameTestHelper test, ServerLevel level) {
        int green = 0, underCrown = 0, fernColumns = 0, vineColumns = 0;
        int lowCover = 0, coveredChunks = 0, accents = 0;
        var stems = new java.util.TreeSet<String>();
        var details = new java.util.TreeSet<String>();
        var landmarks = new java.util.TreeSet<String>();
        var shells = new java.util.ArrayList<BlockPos>();
        var cicadas = new java.util.ArrayList<BlockPos>();
        var decks = new java.util.ArrayList<BlockPos>();
        int fans = 0, roots = 0, crowns = 0, high = 0, tall = 0;
        BlockPos specimen = null;
        var cursor = new BlockPos.MutableBlockPos();
        // Keep the same 30-chunk vegetation sample. Survey rare landmarks separately.
        for (int cx = -16; cx <= -12; cx++) {
            for (int cz = -3; cz < 3; cz++) {
                var chunk = level.getChunk(cx, cz);
                int patch = 0;
                for (int x = cx * 16; x < cx * 16 + 16; x++) {
                    for (int z = cz * 16; z < cz * 16 + 16; z++) {
                        boolean crown = false, hasGreen = false, hasFern = false, hasVine = false;
                        int stem = 0;
                        for (int y = 54; y <= 139; y++) {
                            cursor.set(x, y, z);
                            var state = chunk.getBlockState(cursor);
                            if (state.is(WorkshopTrees.BANNERFIG.leaves.get())) crown = true;
                            if (state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN)) hasFern = true;
                            if (state.is(Blocks.FERN) || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.MOSS_CARPET)
                                    || state.is(WorkshopTrees.FAN_FERN.get())) patch++;
                            else if (state.getBlock() instanceof FanFern) accents++;
                            if (state.is(Blocks.VINE) || state.is(Blocks.CAVE_VINES) || state.is(Blocks.CAVE_VINES_PLANT)) hasVine = true;
                            if (state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.MOSS_CARPET)
                                    || state.is(Blocks.AZALEA) || state.is(Blocks.FLOWERING_AZALEA)) hasGreen = true;
                            if (state.is(Pyrion.SPUR_POST.get()) || state.is(Pyrion.TRAIL_POST.get())
                                    || state.is(RainCache.get()) || state.is(Pyrion.SAP_KNOT.get())
                                    || state.is(Pyrion.RING_ORE.get()) || state.is(Blocks.COARSE_DIRT)
                                    || state.is(Blocks.ROOTED_DIRT)) {
                                landmarks.add(x + "," + y + "," + z + " " + state);
                            }
                            if (state.is(WorkshopTrees.BANNERFIG.log.get())) {
                                if (++stem == 17) {
                                    tall++;
                                    stems.add(x + "," + (y - 16) + "," + z);
                                }
                            } else stem = 0;
                            if (state.is(Pyrion.SAP_KNOT.get()) && chunk.getBlockState(cursor.below(2)).is(WorkshopTrees.BANNERFIG.planks.get())) {
                                decks.add(cursor.immutable());
                            }
                            if (state.is(Pyrion.CICADA_SHELL.get())) {
                                var side = state.getValue(FigCicada.FACE);
                                var backing = cursor.relative(side.getOpposite());
                                test.assertTrue(state.canSurvive(level, cursor) && level.getBlockState(backing).is(WorkshopTrees.BANNERFIG.log.get()),
                                        "Detached wild shell at " + cursor);
                                shells.add(cursor.immutable());
                                details.add("S " + x + "," + y + "," + z + " " + side);
                            }
                            if (state.is(Pyrion.FIG_CICADA.get())) {
                                test.assertTrue(state.canSurvive(level, cursor), "Detached cicada " + cursor);
                                cicadas.add(cursor.immutable());
                                details.add("C " + x + "," + y + "," + z + " " + state.getValue(FigCicada.FACE));
                            }
                            if (state.is(Pyrion.APRICOT_BRACKET.get())) {
                                test.assertTrue(state.canSurvive(level, cursor), "Floating wild bracket " + cursor);
                                if (specimen == null) specimen = cursor.immutable();
                                details.add("F " + x + "," + y + "," + z + " " + state.getValue(ApricotBracket.FACE));
                                fans++;
                            }
                            if (state.is(Blocks.HANGING_ROOTS) && level.getBlockState(cursor.above()).is(WorkshopTrees.BANNERFIG.log.get())) {
                                test.assertTrue(state.canSurvive(level, cursor), "Detached wild root " + cursor);
                                details.add("R " + x + "," + y + "," + z);
                                roots++;
                                if (y >= 94) high++;
                            }
                        }
                        if (crown) crowns++;
                        if (hasFern) fernColumns++;
                        if (hasVine) vineColumns++;
                        if (hasGreen || hasFern) {
                            green++;
                            if (crown) underCrown++;
                        }
                    }
                }
                lowCover += patch;
                if (patch >= 12) coveredChunks++;
            }
        }
        System.out.println("WILD lowCover=" + lowCover + " coveredChunks=" + coveredChunks + "/30 accents=" + accents);
        test.assertTrue(coveredChunks >= 22 && lowCover < 3840 && accents < 384,
                "Western glades too bare or overgrown: " + coveredChunks + " chunks, " + lowCover + " low plants, " + accents + " accents");
        System.out.println("WILD columns=7680 crowns=" + crowns + " tallColumns=" + tall + " brackets=" + fans
                + " roots=" + roots + " high=" + high + " groundCover=" + green + " beneathFig=" + underCrown
                + " fernColumns=" + fernColumns + " vineColumns=" + vineColumns + " first=" + specimen);
        test.assertTrue(fans > 0 && roots > 0 && tall > 0, "Wild fig details missing");
        var arch = FigSite.ARCH;
        for (var pos : BlockPos.betweenClosed(arch.offset(-13,-3,-13),arch.offset(13,6,13))) {
            var state = level.getBlockState(pos);
            if (state.is(RainCache.get()) || state.is(Pyrion.SPUR_POST.get())) landmarks.add(pos + " " + state);
        }
        System.out.println("WILD fork=" + level.getBlockState(arch) + " top=" + level.getBlockState(arch.above(8))
                + " floor=" + level.getBlockState(arch.below()) + " spur=" + level.getBlockState(arch.offset(-2,0,-10)));
        for (int x = -320; x < 320; x += 64) {
            for (int z = -128; z < 512; z += 64) {
                var site = FigSite.at(level.getSeed(), x,z);
                boolean needDeck = decks.isEmpty() && Math.floorMod(site.seed(),3) == 0;
                if (!needDeck) continue;
                var root = new BlockPos(site.x(), 0, site.z());
                for (var pos : BlockPos.betweenClosed(root.offset(-2,64,-2),root.offset(2,127,2))) {
                    if (!level.getBlockState(pos).is(WorkshopTrees.BANNERFIG.log.get())) continue;
                    for (var p : BlockPos.betweenClosed(root.offset(-5,72,-5),root.offset(5,140,5))) {
                        if (level.getBlockState(p).is(Pyrion.SAP_KNOT.get())
                                && level.getBlockState(p.below(2)).is(WorkshopTrees.BANNERFIG.planks.get())) decks.add(p.immutable());
                    }
                    break;
                }
            }
        }
        test.assertTrue(landmarks.stream().anyMatch(row -> row.contains("pyrion:rain_cache"))
                && landmarks.stream().anyMatch(row -> row.contains("pyrion:spur_post")), "Wild fork or cache missing");
        try {
            var directory = java.nio.file.Path.of("..");
            java.nio.file.Files.write(directory.resolve("tall-stems.txt"), stems);
            java.nio.file.Files.write(directory.resolve("fig-landmarks.txt"), landmarks);
            System.out.println("WILD landmarks=" + landmarks.size());
            java.nio.file.Files.write(directory.resolve("fig-details.txt"), details);
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        System.out.println("WILD landmarks=decks " + decks);
        test.assertTrue(!decks.isEmpty(), "Missing tapping ledge in seed 0 sample");
        int visits = 0;
        for (var knot : decks) {
            var state = level.getBlockState(knot);
            var face = state.getValue(SapKnot.FACE);
            var lamp = knot.relative(face, 3).below(4);
            var light = level.getBlockState(lamp);
            test.assertTrue(light.is(Blocks.LANTERN) && light.canSurvive(level, lamp), "Lost deck lamp " + lamp);
            var feet = knot.relative(face).below();
            test.assertTrue(level.getBlockState(feet.below()).is(WorkshopTrees.BANNERFIG.planks.get())
                    && level.isEmptyBlock(feet) && level.isEmptyBlock(feet.above()), "Blocked deck " + feet);
            // Use a real insect on the generated ledge, with no terrain changes or artificial target.
            var beetle = WoodlandFauna.BEETLE.get().create(level);
            var start = feet.relative(face);
            beetle.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(start));
            beetle.setOnGround(true);
            for (int t = 0; t < 50 && !beetle.probing(); t++) beetle.tick();
            // The player stands one block out. The insect walks directly beneath the knot.
            var perch = net.minecraft.world.phys.Vec3.atBottomCenterOf(knot.below());
            boolean found = beetle.probing() && beetle.position().closerThan(perch, .55);
            System.out.println("WILD beetle start=" + start + " perch=" + perch + " reached=" + beetle.position() + " probing=" + beetle.probing());
            if (found) visits++;

            var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            player.setPos(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
            var hit = new net.minecraft.world.phys.BlockHitResult(knot.getCenter(), face, knot, false);
            state.useWithoutItem(level, player, hit);
            test.assertTrue(player.getMainHandItem().is(Pyrion.RING_RESIN.get()) && !SapKnot.harvest(level, knot)
                    && level.getBlockTicks().hasScheduledTick(knot, state.getBlock()), "Deck harvest failed " + knot);
            for (int t = 0; t < 8; t++) beetle.tick();
            test.assertTrue(!beetle.probing(), "Beetle still signalling harvested resin");
            beetle.discard();
        }
        System.out.println("WILD beetle visits=" + visits + " ledges=" + decks.size());
        test.assertTrue(visits > 0, "No beetle reached a natural resin ledge");
        test.assertTrue(!cicadas.isEmpty(), "No cicadas on natural figs");
        System.out.println("WILD landmarks=cicadas " + cicadas);
        test.assertTrue(FigCicada.callingHours(30000, false) && !FigCicada.callingHours(18000, false)
                && !FigCicada.callingHours(6000, true), "Cicada weather or day cycle");
        System.out.println("WILD shells=" + shells.size() + " calls=" + cicadas.size() + " sites=" + shells);
        test.assertTrue(!shells.isEmpty(), "No shed shells among the wild trees");
        var wildShell = shells.getFirst();
        var collector = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var prior = collector.getMainHandItem();
        var oldPos = collector.position();
        var beam = wildShell.above(65);
        var target = beam.north();
        test.assertTrue(level.isEmptyBlock(beam) && level.isEmptyBlock(target), "Test beam needs empty space");
        try {
            collector.setItemInHand(hand, net.minecraft.world.item.ItemStack.EMPTY);
            collector.setPos(wildShell.getCenter().add(0, 0, -1));
            test.assertTrue(collector.gameMode.destroyBlock(wildShell) && level.isEmptyBlock(wildShell), "Bare hand harvest failed");
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(wildShell).inflate(1), item -> item.getItem().is(Pyrion.CICADA_SHELL.get().asItem()));
            test.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1, "Expected one shed shell");
            var stack = drops.getFirst().getItem().copy();
            drops.getFirst().discard();
            collector.setItemInHand(hand, stack);
            collector.setPos(beam.getCenter().add(0, -1, -2));
            level.setBlockAndUpdate(beam, WorkshopTrees.BANNERFIG.planks.get().defaultBlockState());
            var face = net.minecraft.core.Direction.NORTH;
            var hit = new net.minecraft.world.phys.BlockHitResult(beam.getCenter().add(0, 0, -.5), face, beam, false);
            var result = collector.gameMode.useItemOn(collector, level, stack, hand, hit);
            test.assertTrue(result.consumesAction() && level.getBlockState(target).is(Pyrion.CICADA_SHELL.get())
                    && level.getBlockState(target).getValue(FigCicada.FACE) == face && stack.isEmpty(), "Rehang failed: " + result);
            System.out.println("WILD collected=1 rehung=1 source=" + wildShell);
        } finally {
            collector.setItemInHand(hand, prior);
            collector.setPos(oldPos);
            level.removeBlock(target, false);
            level.removeBlock(beam, false);
        }
        var bug = cicadas.getFirst();
        var trunk = bug.relative(level.getBlockState(bug).getValue(FigCicada.FACE).getOpposite());
        level.removeBlock(trunk, false);
        test.assertTrue(level.isEmptyBlock(bug), "Cicada remained after removing trunk");
        var fan = level.getBlockState(specimen);
        var support = specimen.relative(fan.getValue(ApricotBracket.FACE).getOpposite());
        level.removeBlock(support, false);
        test.assertTrue(level.isEmptyBlock(specimen), "Fungus survived trunk removal");
    }
}
