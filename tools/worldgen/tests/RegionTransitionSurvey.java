package dev.kansamu.pyrion;

import dev.kansamu.pyrion.RegionMap.Region;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.RegionMap.Region.*;

/** Read only finished columns away from the expedition, outposts, arena and order probes. */
@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class RegionTransitionSurvey {
    private record Window(int x, int z, Region a, Region b) {}

    private static final int[] PREVIOUS = {1, 32};
    private static final Window[] EDGES = {
            new Window(-528, -48, VEYRA, ELAN),
            new Window(288, 720, VEYRA, LOSSA),
            new Window(-544, 560, VEYRA, SOVA),
            new Window(-992, 864, ELAN, SOVA),
            new Window(-1120, 1984, SOVA, CANYON),
            new Window(-336, 2048, CANYON, LOSSA),
            new Window(-512, 1088, SOVA, LOSSA)
    };

    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void regionalMargins(GameTestHelper test) {
        NaturalWorld.enable(test);
        var level = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        int mixed = 0, plants = 0, faces = 0, joins = 0, paths = 0;
        for (var edge : EDGES) {
            var result = inspect(level, edge);
            String report = edge + " " + result;
            System.out.println("TRANSITION seed=" + level.getSeed() + " " + report);
            if (level.getSeed() == 0) {
                test.assertTrue(result.onA >= 3 && result.onB >= 3, "One-sided margin " + report);
                test.assertTrue(result.joins >= 4 && result.reach >= 8, "Isolated or inaccessible margin " + report);
                if ((edge.a == SOVA || edge.b == SOVA) && edge.b != LOSSA) {
                    test.assertTrue(result.bare >= 6 && result.snow >= 12 && result.remnants >= 4
                            && result.snowJoins >= 2, "Abrupt snowline " + report);
                }
                if (edge.a == VEYRA && edge.b == ELAN) {
                    test.assertTrue(result.tufts >= 6 && result.tufts < 160, "Windward ground cover " + report);
                }
                if (edge.a == SOVA && edge.b == CANYON) {
                    // The old 32-square window had 70 direct red/white contacts.
                    test.assertTrue(result.contacts <= 28 && result.ribs >= 12,
                            "Missing broken rock between snow and shale " + report);
                }
            }
            mixed += result.onA + result.onB;
            plants += result.plants;
            faces += result.faces;
            joins += result.joins;
            paths += result.steps;
        }
        // At the glacier mouth this separate window looks for submerged erratics.
        var inlet = inspect(level, new Window(-752, 832, SOVA, LOSSA));
        String totals = "mix=" + mixed + " joins=" + joins + " plants=" + plants + " faces=" + faces
                + " steps=" + paths + " submerged=" + inlet.submerged;
        System.out.println("TRANSITION totals seed=" + level.getSeed() + " " + totals);
        test.assertTrue(mixed >= 70 && joins >= mixed / 3 && plants >= 3 && plants < mixed / 2, totals);
        if (level.getSeed() == 0) test.assertTrue(faces >= 3 && inlet.submerged > 0, totals);
        test.succeed();
    }

    private record Result(int onA, int onB, int joins, int plants, int faces, int submerged, int steps, int reach,
                          BlockPos view, int bare, int snow, int remnants, int snowJoins, int tufts,
                          int contacts, int ribs, int accents) {}

    private static Result inspect(ServerLevel level, Window edge) {
        for (int x = edge.x - 16; x < edge.x + 16; x += 16) {
            for (int z = edge.z - 16; z < edge.z + 16; z += 16) level.getChunk(x >> 4, z >> 4);
        }
        int onA = 0, onB = 0, joins = 0, plants = 0, faces = 0, submerged = 0, steps = 0;
        int bare = 0, snow = 0, remnants = 0, snowJoins = 0, tufts = 0;
        var outsideSnow = new boolean[1024];
        int contacts = 0, ribs = 0, accents = 0;
        var palette = new int[1024];
        int[] parent = new int[1024];
        var heights = new int[1024];
        var mixed = new boolean[1024];
        var sides = new Region[1024];
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 1024; i++) {
            parent[i] = i;
            int x = edge.x - 16 + (i & 31), z = edge.z - 16 + (i >> 5);
            Region home = sides[i] = RegionMap.at(x, z);
            if (home != edge.a && home != edge.b) continue;
            int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
            if (level.getBlockState(pos.set(x, y, z)).is(Blocks.SNOW)) y--;
            var floor = level.getBlockState(pos.set(x, y, z));
            var cover = level.getBlockState(pos.set(x, y + 1, z));
            boolean accent = floor.is(Pyrion.FROST_SCREE.get()) || floor.is(Pyrion.CINDER_BRECCIA.get())
                    || floor.is(Pyrion.SHELL_LIMESTONE.get()) || floor.is(Pyrion.LEAF_MOULD.get())
                    || floor.is(Pyrion.LICHEN_TUFF.get());
            if (accent) accents++;
            if (floor.is(Blocks.SNOW_BLOCK)) palette[i] = 1;
            else if (floor.is(HorizonMaterials.RED_SHALE.get()) || floor.is(Blocks.RED_TERRACOTTA)
                    || floor.is(Blocks.ORANGE_TERRACOTTA)) palette[i] = -1;
            else if (accent || floor.is(Pyrion.FROST_GNEISS.get()) || floor.is(Blocks.TUFF)
                    || floor.is(Blocks.LIGHT_GRAY_TERRACOTTA) || floor.is(Blocks.TERRACOTTA)) palette[i] = 2;
            // Measure visible gneiss and full snow separately from the mixed palette.
            // A dusting over a swapped rock should never pass as a break in the snow.
            if (home == SOVA) {
                if (floor.is(Blocks.SNOW_BLOCK)) snow++;
                if (floor.is(Pyrion.FROST_GNEISS.get()) && cover.isAir()) bare++;
            } else if (floor.is(Blocks.SNOW_BLOCK)) {
                outsideSnow[i] = true;
                remnants++;
            }
            if (home == ELAN && (floor.is(Blocks.GRASS_BLOCK) || floor.is(Pyrion.WIND_TUFF.get()))
                    && (cover.is(Blocks.FERN) || cover.is(Blocks.SHORT_GRASS)
                    || cover.is(HorizonMaterials.CLOUD_BLOOM.get()))) tufts++;
            if (matches(home == edge.a ? edge.b : edge.a, floor.getBlock())) {
                mixed[i] = true;
                if (home == edge.a) onA++; else onB++;
                if (cover.is(Blocks.WATER)) submerged++;
                if (level.getBlockState(pos.set(x, y - 1, z)).is(floor.getBlock())) faces++;
                if (cover.is(Blocks.FERN) || cover.is(Blocks.LARGE_FERN) || cover.is(HorizonMaterials.DUNE_REED.get())
                        || cover.is(HorizonMaterials.RIME_BELL.get()) || cover.is(HorizonMaterials.SUN_SPIKE.get())
                        || cover.is(HorizonMaterials.CLOUD_BLOOM.get())) plants++;
            }
            // Count dry, head-clear, reversible single steps across the actual map line.
            if (y >= 62 && floor.isCollisionShapeFullBlock(level, pos.set(x, y, z))
                    && clear(level, pos.set(x, y + 1, z)) && clear(level, pos.set(x, y + 2, z))) heights[i] = y;
            for (int d : PREVIOUS) {
                if (i < d || (d == 1 && (i & 31) == 0)) continue;
                int j = i - d;
                if (palette[i] * palette[j] == -1) contacts++;
                if (palette[i] == 2 && palette[j] == 2 && Math.abs(RegionMap.thermal(x, z)) < 10) ribs++;
                if (sides[j] == home && mixed[i] && mixed[j]) joins++;
                if (outsideSnow[i] && outsideSnow[j]) snowJoins++;
                if (heights[i] == 0 || heights[j] == 0 || Math.abs(heights[i] - heights[j]) > 1) continue;
                parent[root(parent, i)] = root(parent, j);
                if (sides[j] != home) steps++;
            }
        }
        // An isolated pair of blocks astride a cliff is no return route. Require
        // one connected patch with room to approach and turn back on both sides.
        int[] a = new int[1024], b = new int[1024];
        for (int i = 0; i < 1024; i++) {
            if (heights[i] == 0) continue;
            int component = root(parent, i);
            if (sides[i] == edge.a) a[component]++; else b[component]++;
        }
        int reach = 0, best = -1;
        BlockPos view = null;
        for (int i = 0; i < 1024; i++) {
            if (heights[i] == 0) continue;
            int component = root(parent, i);
            int room = Math.min(a[component], b[component]);
            reach = Math.max(reach, room);
            if (room < 8) continue;
            int dx = (i & 31) - 16, dz = (i >> 5) - 16;
            int score = (mixed[i] ? 1024 : 512) - dx * dx - dz * dz;
            if (score <= best) continue;
            best = score;
            view = new BlockPos(edge.x + dx, heights[i] + 1, edge.z + dz);
        }
        return new Result(onA, onB, joins, plants, faces, submerged, steps, reach, view,
                bare, snow, remnants, snowJoins, tufts, contacts, ribs, accents);
    }

    private static int root(int[] parent, int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    private static boolean clear(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean matches(Region guest, Block block) {
        return switch (guest) {
            case VEYRA -> block == Blocks.MOSS_BLOCK || block == Blocks.MOSSY_COBBLESTONE || block == Blocks.CLAY;
            case ELAN -> block == Pyrion.WIND_TUFF.get();
            case SOVA -> block == Pyrion.FROST_GNEISS.get();
            case LOSSA -> block == Pyrion.SHELLSTONE.get() || block == Pyrion.TIDE_STONE.get();
            case CANYON -> block == HorizonMaterials.RED_SHALE.get();
            default -> false;
        };
    }
}
