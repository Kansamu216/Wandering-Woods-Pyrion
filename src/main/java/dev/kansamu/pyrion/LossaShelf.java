package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** Broken limestone ribs on the outer shelf. Each column owns its footing and sees only its own water. */
final class LossaShelf {
    private LossaShelf() {}

    static double weight(int x, int z, double shore) {
        if (shore <= 10 || RegionMap.outer(x, z) <= 16) return 0;
        // Includes the entire sculpted bay, the pearl shoal and all three trial approaches.
        double bay = Math.hypot(x - Lossa.X, (z - Lossa.Z) * .86);
        if (bay <= 158 || LossaForest.reserved(x, z)) return 0;
        double channel = Math.abs(x - Horizons.trenchX(z));
        return fade(bay, 158, 192) * fade(shore, 10, 34) * fade(RegionMap.outer(x, z), 16, 40)
                * fade(channel, 14, 45);
    }

    // Check before the regular bed pass too, so it cannot paint over a foreign column.
    static boolean natural(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int h, int z) {
        if (!(world instanceof WorldGenRegion region) || world.getLevel().dimension() != GroveTravel.WOODS
                || region.getCenter().x != (x >> 4) || region.getCenter().z != (z >> 4)
                || !world.ensureCanWrite(pos.set(x, h, z))
                || region.getChunk(x >> 4, z >> 4).getPersistedStatus() == ChunkStatus.FULL) return false;
        for (int i = 0; i <= 4; i++) {
            var state = world.getBlockState(pos.set(x, h - i, z));
            if (!state.is(Blocks.STONE) && !state.is(Blocks.DIRT) && !state.is(Blocks.GRASS_BLOCK)
                    && !state.is(Blocks.SAND) && !state.is(Blocks.GRAVEL) && !state.is(Blocks.CLAY)
                    && !state.is(Blocks.DEEPSLATE) && !state.is(Blocks.SANDSTONE)) return false;
        }
        return Tidewillow.water(world.getBlockState(pos.set(x, h + 1, z)));
    }

    record Profile(int rise, double rib, double garden) {}

    // Small scalloped beds in a broader drift. World coordinates keep neighbouring columns in phase.
    static boolean veilPatch(long seed, int x, int z) {
        if ((RootWalk.siteKey(seed ^ 0x64fd2L, x, z) & 7) >= 5) return false;
        double drift = ForestFloor.noise(seed ^ 0x3712aL, x, z, 22);
        if (drift < -.3) return false;
        double curl = ForestFloor.noise(seed ^ 0xd02b3L, x + 4 * drift, z, 4.3);
        return curl + .48 * drift > .48;
    }

    static boolean plantVeil(WorldGenLevel world, BlockPos bed) {
        var ground = world.getBlockState(bed);
        if (!ground.is(Pyrion.SHELL_LIMESTONE.get()) && !ground.is(Pyrion.SHELLSTONE.get())
                && !ground.is(Blocks.SAND)) return false;
        var rock = world.getBlockState(bed.below());
        if (!rock.is(Pyrion.SHELLSTONE.get()) && !rock.is(Pyrion.SHELL_LIMESTONE.get())
                && !rock.is(Pyrion.TIDE_STONE.get())) return false;
        var p = bed.above();
        if (!world.ensureCanWrite(p) || !Tidewillow.water(world.getBlockState(p))
                || !Tidewillow.water(world.getBlockState(p.above()))) return false;
        var veil = HorizonMaterials.TIDE_VEIL.get().defaultBlockState();
        return veil.canSurvive(world, p) && world.setBlock(p, veil, Block.UPDATE_CLIENTS);
    }

    static Profile profile(long seed, int x, int h, int z, double weight) {
        double current = ForestFloor.noise(seed ^ 0x6a2efL, x, z, 37);
        double wash = ForestFloor.noise(seed ^ 0xba627L, x, z, 10);
        double fold = ForestFloor.noise(seed ^ 0x812aeL, x + 11 * current, z * .69 + 4 * wash, 15);
        double rib = (1 - fade(Math.abs(fold + .14 * wash), .035, .34))
                * fade(current + .34 * wash, -.41, .29) * weight;
        double depth = fade(Lossa.SEA - h, 5, 29);
        double garden = ForestFloor.noise(seed ^ 0x6d883L, x, z, 6.5) + .33 * wash;
        int rise = (int) Math.round(rib * (1 + depth * (5.5 + 2 * wash)));
        return new Profile(Math.min(Math.max(0, LossaForest.CANOPY_TOP - h), rise), rib, garden);
    }

    static boolean place(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int h, int z,
                         double noise, long hash, double weight) {
        var p = profile(world.getSeed(), x, h, z, weight);
        boolean deep = h < 7;
        // Leave the original deep sponge and moon fan colonies in place.
        if (deep && (noise > .22 || noise < -.38 && (hash & 7) <= 1)) return false;
        boolean shoal = h >= 50;
        boolean ledge = p.rise > 0 || p.rib > .22;
        boolean fleck = weight * (p.garden + .45 * noise) > (shoal ? .30 : .59);
        if (!ledge && !fleck) return false;
        // A blocked candidate must not fall through to the older coral pass.
        build(world, pos.set(x, h, z).immutable(), p, hash, deep, shoal);
        return true;
    }

    static boolean build(WorldGenLevel world, BlockPos bed, Profile p, long key, boolean deep, boolean shoal) {
        var base = world.getBlockState(bed);
        if (!base.is(Pyrion.SHELLSTONE.get()) && !base.is(Pyrion.TIDE_STONE.get())
                && !base.is(Blocks.SAND) && !base.is(Blocks.GRAVEL)) return false;
        if (!world.ensureCanWrite(bed) || !world.getBlockState(bed.below()).isCollisionShapeFullBlock(world, bed.below())) return false;
        // Validate the full stack, including free water above the accent, before the first write.
        for (int i = 1; i <= p.rise + 2; i++) {
            var at = bed.above(i);
            if (!world.ensureCanWrite(at) || !Tidewillow.water(world.getBlockState(at))) return false;
        }
        Block shell = Pyrion.SHELL_LIMESTONE.get();
        int pick = (int) (key >>> 22 & 31);
        for (int i = 0; i <= p.rise; i++) {
            var at = bed.above(i);
            int cap = p.rise - i;
            Block layer = cap > 1 ? Pyrion.TIDE_STONE.get() : shell;
            if (cap == 1 && p.garden < -.13) layer = Pyrion.SHELLSTONE.get();
            if (cap == 0 && p.rise > 1 && p.garden > .24 && pick < 18)
                layer = deep ? Blocks.TUBE_CORAL_BLOCK : Blocks.BRAIN_CORAL_BLOCK;
            if (!world.setBlock(at, layer.defaultBlockState(), Block.UPDATE_CLIENTS)
                    && !world.getBlockState(at).is(layer)) return false;
        }
        if (p.garden < -.12 || pick >= 13 || bed.getY() + p.rise >= 59) return true;
        var top = bed.above(p.rise + 1);
        Block tuft = deep ? Blocks.BUBBLE_CORAL_FAN : shoal ? Blocks.SEAGRASS : Blocks.TUBE_CORAL_FAN;
        if (p.garden > .45) tuft = deep ? Blocks.TUBE_CORAL : shoal ? Blocks.HORN_CORAL_FAN : Blocks.FIRE_CORAL;
        var state = pick == 0 ? Blocks.SEA_PICKLE.defaultBlockState()
                .setValue(SeaPickleBlock.PICKLES, 1 + (int) (key >>> 31 & 3)) : tuft.defaultBlockState();
        if (state.canSurvive(world, top)) world.setBlock(top, state, Block.UPDATE_CLIENTS);
        return true;
    }
}
