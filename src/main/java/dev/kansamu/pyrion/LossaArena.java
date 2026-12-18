package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** Each trial occupies a natural hollow. Only the rock outside the swimming volume rises into view. */
final class LossaArena {
    private final WorldGenLevel world;
    private final BlockPos.MutableBlockPos pos;
    private final LossaTrials trial;
    private final int level;
    private final Block stone = Pyrion.TIDE_STONE.get();
    private final Block shell = Pyrion.SHELLSTONE.get();
    private final Block lamp = HorizonMaterials.PEARL_LAMP.get();
    private final Block fan = HorizonMaterials.MOON_FAN.get();
    private int x, z, dx, dz, bed;
    private long key;
    private double radius, wear;

    private LossaArena(WorldGenLevel world, BlockPos.MutableBlockPos pos, LossaTrials trial) {
        this.world = world;
        this.pos = pos;
        this.trial = trial;
        level = trial.center.getY();
    }

    // Distances to untouched columns of the arch, arcade, statue, grotto, hold and theatre.
    // Both the terrain pass and the decoration pass stop at these same shorelines.
    static int clearance(LossaTrials site, int dx, int dz) {
        return switch (site.kind) {
            case MARLIN -> {
                int arcade = Math.max(13 - dx, 15 + dz);
                int grotto = Math.max(10 - dx, 14 - dz);
                yield Math.min(Math.min(18 - dx, 19 + dz), Math.min(arcade, grotto));
            }
            case GUARD -> Math.min(19 + dx, 24 + dz);
            case EEL -> 23 + dz;
        };
    }

    static double relief(int x, int z, double coastBed, double detail) {
        for (var site : LossaTrials.SITES) {
            int dx = x - site.center.getX(), dz = z - site.center.getZ();
            int extent = site.radius + 8;
            if (Math.abs(dx) >= extent || Math.abs(dz) >= extent) continue;
            double r = Math.hypot(dx, dz);
            int space = clearance(site, dx, dz);
            if (space <= 0 || r >= extent) continue;
            double bed = site.bottom - 3.5 + 1.4 * detail;
            bed += switch (site.kind) {
                case MARLIN -> 1.25 * Math.sin(.51 * dx + .23 * dz + detail);
                case GUARD -> Math.cos(.81 * r - Math.atan2(dz, dx));
                case EEL -> 1.8 * Math.cos(.55 * r - 3 * Math.atan2(dz, dx)) - 2 * (1 - fade(r, 2, 9));
            };
            double coast = Math.max(fade(r, site.radius - 2, extent), 1 - fade(space, 0, 5));
            return Mth.lerp(coast, bed, coastBed);
        }
        return coastBed;
    }

    static void decorate(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        for (var site : LossaTrials.SITES) {
            int reach = site.radius + 6;
            if (Math.abs(chunk.getMiddleBlockX() - site.center.getX()) > reach + 8
                    || Math.abs(chunk.getMiddleBlockZ() - site.center.getZ()) > reach + 8) continue;
            var arena = new LossaArena(world, pos, site);
            for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
                for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                    arena.column(x, z);
                }
            }
        }
    }

    private void column(int x, int z) {
        this.x = x;
        this.z = z;
        dx = x - trial.center.getX();
        dz = z - trial.center.getZ();
        radius = Math.hypot(dx, dz);
        int space = clearance(trial, dx, dz);
        if (space <= 0 || radius > trial.radius + 5) return;
        key = RootWalk.siteKey(world.getSeed() ^ 0xc7331L, x, z);
        wear = ForestFloor.noise(world.getSeed() ^ 0x36decL, x, z, 4);
        boolean entry = switch (trial.kind) {
            case MARLIN -> dz < 0 && Math.abs(dx) <= 4 || dx > 0 && Math.abs(dz) <= 4;
            case GUARD -> dx < 0 && Math.abs(dz + .21 * dx) <= 4;
            case EEL -> dz < 0 && Math.abs(dx) <= 5;
        };
        boolean open = radius <= trial.radius - 3 && space >= 3;
        int floor = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        bed = floor;
        if (open || entry) {
            bed = Math.min(floor, open ? trial.bottom - 2 : level - 6);
            clearWater(floor, open);
        } else if (bed > Lossa.SEA - 5 || radius > trial.radius + 4 + wear) return;

        double plinth = Math.hypot(x - trial.cache.getX(), 1.25 * (z - trial.cache.getZ()));
        if (plinth < 4.4 + .5 * wear) {
            pedestal(plinth);
            return;
        }
        boolean rim = !open && !entry;
        if (rim && waymark()) return;
        switch (trial.kind) {
            case MARLIN -> meadow(rim);
            case GUARD -> whorl(rim);
            case EEL -> fault(rim);
        }
    }

    private void clearWater(int floor, boolean open) {
        int top = Math.min(Lossa.SEA - 1, Math.max(floor + 1, trial.top + 2));
        for (int y = bed + 1; y <= top; y++) {
            pos.set(x, y, z);
            if (!pos.equals(trial.cache) && !Tidewillow.water(world.getBlockState(pos))) set(y, Blocks.WATER);
        }
        if (open && trial == LossaTrials.MARLIN) {
            int surface = world.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            for (int y = Lossa.SEA; y < surface; y++) set(y, Blocks.AIR);
        }
    }

    private void set(int y, Block block) {
        Horizons.put(world, pos, x, y, z, block);
    }

    // A low outcrop to one side of each approach catches the eye from the preceding ruin.
    private boolean waymark() {
        double distance = switch (trial.kind) {
            case MARLIN -> Math.hypot(dx - 6, dz + 17);
            case GUARD -> Math.hypot(dx + 17, dz - 9);
            case EEL -> Math.hypot(dx + 7, dz + 21);
        };
        if (distance > 2.1 + .4 * wear) return false;
        int top = Math.max(bed, level - 5 - (int)(distance * 2.4));
        for (int y = bed; y < top; y++) set(y, stone);
        if (distance == 0) set(top, lamp);
        else set(top, trial.kind == LossaGuardian.Kind.EEL ? Blocks.BASALT : shell);
        if (distance <= 1 || (key & 1) == 0) set(top + 1, fan);
        return true;
    }

    private void pedestal(double distance) {
        int drop = (int)Math.max(0, distance - 1.1);
        int top = Math.max(bed, trial.cache.getY() - 1 - drop * (drop + 1));
        for (int y = bed; y < top; y++) {
            Block rock = switch (trial.kind) {
                case MARLIN -> y >= top - 3 ? shell : stone;
                case GUARD -> y == top - 2 ? HorizonMaterials.LOSSA_TILE.get() : HorizonMaterials.SHELL_BRICKS.get();
                case EEL -> y == top - 3 ? Blocks.CALCITE : Blocks.BASALT;
            };
            set(y, rock);
        }
        if (distance == 0) {
            set(top, HorizonMaterials.LOSSA_TILE.get());
            trial.placeCache(world);
        } else if (distance == 1) set(top, lamp);
        else {
            set(top, distance < 2 ? HorizonMaterials.SHELL_BRICKS.get() : shell);
            if (distance >= 2 && (key & 3) == 1) set(top + 1, fan);
        }
    }

    // Long ribbons of kelp follow the current over two staggered, scalloped reef crests.
    private void meadow(boolean rim) {
        double current = dx + .34 * dz + 2 * Math.sin(.26 * dz);
        double crest = Math.abs(radius - trial.radius - 1.7 * Math.sin(current * .51) + wear);
        int rise = rim ? (int)Math.max(0, 19 - 4 * crest + 5 * wear) : 0;
        int top = Math.min(Lossa.SEA - 5, bed + rise);
        for (int y = bed; y < top; y++) {
            int band = Math.floorMod(y + (int)(current * .36), 8);
            if (band == 0 && (key & 7) == 0) set(y, lamp);
            else set(y, band <= 1 || y > top - 3 ? shell : stone);
        }
        boolean grass = Math.cos(current * .85) + wear > .25;
        if (rise >= 3 && !grass) {
            set(top, wear > .18 ? Blocks.FIRE_CORAL_BLOCK : wear < -.24 ? Blocks.BRAIN_CORAL_BLOCK : Blocks.HORN_CORAL_BLOCK);
            set(top + 1, (key & 3) == 0 ? HorizonMaterials.SUN_SPONGE.get()
                    : wear > .18 ? Blocks.FIRE_CORAL : Blocks.HORN_CORAL_FAN);
            return;
        }
        if (!rim && Math.sin(.35 * radius - Math.atan2(dz, dx) * 2) + wear > 1.07) {
            set(top, wear > .45 ? Blocks.FIRE_CORAL_BLOCK : Blocks.HORN_CORAL_BLOCK);
            if ((key & 3) == 0) set(top + 1, Blocks.HORN_CORAL_FAN);
            return;
        }
        set(top, grass ? shell : Blocks.SAND);
        if (rim && grass && (key & 3) != 0) {
            int tip = Math.min(Lossa.SEA - 3, top + 5 + Math.floorMod(key >>> 4, 11));
            for (int y = top + 1; y < tip; y++) set(y, Blocks.KELP_PLANT);
            world.setBlock(pos.set(x, tip, z), Blocks.KELP.defaultBlockState()
                    .setValue(KelpBlock.AGE, 25), Block.UPDATE_CLIENTS);
        } else if (grass && (key & 3) != 0) set(top + 1, Blocks.SEAGRASS);
        else if ((key & 31) == 2) set(top + 1, HorizonMaterials.SUN_SPONGE.get());
    }

    // The pale spiral on the floor becomes a series of broken chambers on the high east bank.
    private void whorl(boolean rim) {
        if (rim && dx + dz >= 31 && dx + dz <= 34 && Math.abs(dx - dz) <= 10) {
            gate(dx - dz);
            return;
        }
        if (rim && dx > 0 && dz >= -12 && dz <= 0 && radius <= trial.radius) {
            spiralWall(dz + 6);
            return;
        }
        if (rim && dz >= 20 && Math.abs(dx) <= 12) {
            temple(dx, dz);
            return;
        }
        double angle = Math.atan2(dz, dx);
        double seam = .81 * radius - angle + .33 * wear;
        double rib = Math.cos(10 * angle + .14 * radius);
        double curve = Math.abs(radius - trial.radius - 1.6 * Math.sin(angle + .8) + wear);
        int height = rim ? (int)Math.max(0, 20 - 4 * curve + 6 * rib + 4 * wear) : 0;
        int top = Math.min(Lossa.SEA - 4, bed + height);
        for (int y = bed; y < top; y++) {
            int layer = top - y;
            set(y, layer == 2 || layer == 6 ? stone : rib > .35 ? Blocks.CALCITE : shell);
        }
        boolean spiral = Math.cos(seam) > .76;
        if (height > 2) {
            set(top, rib < -.3 ? Blocks.BRAIN_CORAL_BLOCK : Blocks.CALCITE);
            if (rib > .92 && (key & 1) == 0) set(top - 1, lamp);
            if ((key & 3) != 0) set(top + 1, rib > 0 ? fan : Blocks.BRAIN_CORAL_FAN);
        } else if (spiral) {
            set(top, Math.cos(seam) > .94 ? Blocks.CALCITE : shell);
            if (rib > .91 && (key & 1) == 0) set(top + 1, fan);
        } else set(top, wear > .04 ? stone : shell);
    }

    // Steps and a colonnade face the bay. Part of the entablature bridges the two western shafts.
    private void temple(int run, int depth) {
        int dais = level - 9 + Math.min(5, depth - 20);
        var blue = HorizonMaterials.LOSSA_TILE.get();
        var brick = HorizonMaterials.SHELL_BRICKS.get();
        if (bed > dais && depth > 25) return;
        for (int y = dais + 1; y <= bed + 1; y++) set(y, Blocks.WATER);
        for (int y = bed; y < dais; y++) {
            set(y, y == dais - 2 ? blue : y < dais - 4 ? stone : brick);
        }
        set(dais, Math.abs(run) == 3 ? blue : shell);
        int foot = Math.abs(Math.floorMod(run + 4, 8) - 4) + Math.abs(depth - 24);
        if (foot <= 1) {
            int cap = run > 4 ? level + 4 - foot * 2 : level + 15;
            for (int y = dais + 1; y <= cap; y++) {
                Block face = y == dais + 1 || y == cap ? Blocks.CHISELED_QUARTZ_BLOCK : Blocks.QUARTZ_PILLAR;
                if (y == level || y == cap - 2) face = depth < 24 ? lamp : blue;
                set(y, face);
            }
            if (run > 4 || depth != 24) set(cap + 1, fan);
        } else if (depth == 22 && Math.abs(run) == 4) {
            set(dais + 1, lamp);
            set(dais + 2, Blocks.BRAIN_CORAL);
        } else if ((key & 15) == 0) set(dais + 1, fan);
        if (depth == 24 && run >= -9 && run <= 1) {
            set(level + 16, run == -4 ? lamp : blue);
            set(level + 17, brick);
            if (run < -4) set(level + 18, Blocks.BRAIN_CORAL_BLOCK);
        }
    }

    // The southeast gate faces the centre diagonally. Only the right half of its arch survives.
    private void gate(int span) {
        int side = Math.abs(span);
        int sill = level - 9;
        var brick = HorizonMaterials.SHELL_BRICKS.get();
        var blue = HorizonMaterials.LOSSA_TILE.get();
        for (int y = bed; y < sill; y++) set(y, stone);
        for (int y = sill + 1; y <= bed + 1; y++) set(y, Blocks.WATER);
        set(sill, side == 2 ? blue : brick);
        if (side < 5) {
            if (span > 0) {
                int spring = level + 13 - span;
                set(spring, blue);
                set(spring + 1, brick);
                if (span == 1) set(spring + 2, lamp);
            } else if (span == -3) {
                set(sill + 1, Blocks.CHISELED_QUARTZ_BLOCK);
                set(sill + 2, fan);
            }
            return;
        }
        int cap = span > 0 ? level + 11 : level + 3 - (side - 4) / 2;
        for (int y = sill + 1; y <= cap; y++) {
            Block face = side == 6 ? Blocks.QUARTZ_PILLAR : brick;
            if (y == sill + 2 || y == level + 1 || y == level + 9) face = blue;
            if (y == level + 1 && side == 6) face = lamp;
            if (y == level + 10) face = Blocks.CHISELED_QUARTZ_BLOCK;
            set(y, face);
        }
        if (span == 6) set(cap + 1, Blocks.TUBE_CORAL_BLOCK);
        else if ((key & 3) == 1) set(cap + 1, fan);
    }

    // A second copy of the floor spiral curves around the inner face of the old seawall.
    private void spiralWall(int run) {
        int cap = level + 9 - Math.abs(run) / 2 - (run < -3 ? 3 : 0) + (int)(wear * 2);
        for (int y = bed; y <= cap; y++) {
            int rise = y - level;
            double distance = Math.hypot(run, rise);
            double twist = 1.65 * distance - Math.atan2(rise, run);
            Block face = rise < -5 ? stone : HorizonMaterials.SHELL_BRICKS.get();
            if (distance < 5.6 && Math.cos(twist) > .42) face = HorizonMaterials.LOSSA_TILE.get();
            if (distance == 0 || run == -4 && rise == -2 || run == 4 && rise == 1) face = lamp;
            set(y, face);
        }
        if (cap >= bed && (key & 3) == 1) set(cap + 1, fan);
    }

    // Three ridges wind into the vent. The same spiral ascends the basalt as a pale, luminous seam.
    private void fault(boolean rim) {
        double angle = Math.atan2(dz, dx);
        double twist = .55 * radius - 3 * angle + .6 * wear;
        if (rim) {
            double spire = Math.max(0, Math.cos(7 * angle + .22 * radius));
            double spine = Math.abs(radius - trial.radius - 1.6 * Math.sin(3 * angle) + wear);
            int top = level + (int)(19 * spire - 4.5 * spine + 5 * wear + (key & 3));
            if (top < bed) return;
            for (int y = bed; y <= top; y++) {
                double vein = Math.cos(twist + .37 * (y - trial.bottom));
                Block rock = y < top - 7 ? Blocks.BLACKSTONE : Blocks.BASALT;
                if (vein > .6) rock = shell;
                if (vein > .85) rock = Blocks.CALCITE;
                if (vein > .98 && (key & 3) == 1) rock = lamp;
                set(y, rock);
            }
            if ((key & 3) == 0 || spire > .9) set(top + 1, fan);
            return;
        }
        double vein = Math.cos(twist);
        if (radius < 2 || vein > .92) set(bed, (key & 7) == 0 ? lamp : Blocks.CALCITE);
        else if (vein > .54) set(bed, wear > 0 ? shell : stone);
        else set(bed, wear < -.2 ? Blocks.BASALT : Blocks.BLACKSTONE);
        if (vein > .78 && (key & 3) == 1) set(bed + 1, fan);
    }
}
