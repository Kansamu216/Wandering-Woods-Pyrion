package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** The drowned outfalls and their three earthing spurs. Each pass owns just the current column. */
final class LossaRiftTerrain {
    private final WorldGenLevel world;
    private final BlockPos.MutableBlockPos pos;
    private final BlockPos center = LossaTrials.EEL.center;
    private final BlockPos[] anchors = {LossaRift.anchor(0), LossaRift.anchor(1), LossaRift.anchor(2)};
    private final BlockPos[] mouths = {LossaRift.mouth(0), LossaRift.mouth(1)};
    private final Block tile = HorizonMaterials.LOSSA_TILE.get();
    private final Block brick = HorizonMaterials.SHELL_BRICKS.get();
    private final Block lamp = HorizonMaterials.PEARL_LAMP.get();
    private final Block fan = HorizonMaterials.MOON_FAN.get();
    private int x, z, bed;
    private double wear;
    private long key;

    LossaRiftTerrain(WorldGenLevel world, BlockPos.MutableBlockPos pos) {
        this.world = world;
        this.pos = pos;
    }

    // The two outlets share a scoured channel. A second fracture runs south to the broken sluice.
    private static double channel(int dx) {
        return 2 * Math.cos(.15 * dx) - 2;
    }

    static double relief(int dx, int dz, double detail) {
        double cut = Math.abs(dz - channel(dx) + detail);
        if (dz > 0) cut = Math.min(cut, Math.abs(dx - 1.6 * Math.sin(.43 * dz) + detail));
        return 1.3 * Math.cos(.7 * cut) - 5 * (1 - fade(cut, 0, 5));
    }

    void column(int dx, int dz, int bed, double wear, long key, boolean rim) {
        x = center.getX() + dx;
        z = center.getZ() + dz;
        this.bed = bed;
        this.wear = wear;
        this.key = key;
        for (var mouth : mouths) {
            int side = Integer.signum(mouth.getX() - center.getX());
            int depth = side * (x - mouth.getX());
            int span = z - mouth.getZ();
            if (depth >= 0 && depth <= 9 && Math.abs(span) <= 10) {
                outfall(mouth.getY(), depth, span, side);
                return;
            }
        }
        for (var anchor : anchors) {
            int side = Integer.signum(anchor.getX() - center.getX());
            int back = side == 0 ? z - anchor.getZ() : side * (x - anchor.getX());
            int across = side == 0 ? x - anchor.getX() : z - anchor.getZ();
            if (spur(anchor.getY(), back, across)) return;
        }
        if (dz >= 22 && dz <= 25 && Math.abs(dx) <= 13) {
            sluice(dx, dz - 22);
        } else if (rim) {
            wall(dx, dz);
        } else {
            seabed(dx, dz);
        }
    }

    private void set(int y, Block block) {
        Horizons.put(world, pos, x, y, z, block);
    }

    // The tip sits on the inner lip. Keep both flanks and the approach at tip height in water.
    private boolean spur(int tip, int back, int across) {
        if (back == 0 && across == 0) {
            for (int y = bed; y < tip; y++) {
                set(y, y == tip - 1 ? Blocks.WAXED_CUT_COPPER : y == tip - 2 ? lamp : Blocks.BASALT);
            }
            world.setBlock(pos.set(x, tip, z), Blocks.LIGHTNING_ROD.defaultBlockState()
                    .setValue(BlockStateProperties.FACING, Direction.UP)
                    .setValue(BlockStateProperties.WATERLOGGED, true), Block.UPDATE_CLIENTS);
            return true;
        }
        if (back < 1 || back > 5 || Math.abs(across) > 3) return false;
        // Only the two prescribed tips and their supports enter the central swim cylinder.
        if (Math.hypot(x - center.getX(), z - center.getZ()) <= 13) return false;
        double edge = Math.hypot((back - 2.6) * 1.25, across + .45 * wear);
        if (edge > 3.35) return false;
        int crown = tip + 5 - (int)(edge * edge * 1.24) + (int)(key & 1);
        for (int y = bed; y <= crown; y++) {
            Block rock = y < crown - 6 ? Blocks.BLACKSTONE : Blocks.BASALT;
            if (across == 0 && back == 5 && y < tip - 3 && y >= tip - 9) rock = Blocks.DEEPSLATE_COPPER_ORE;
            else if (y == crown - 2 && (key & 3) == 0) rock = Blocks.SMOOTH_BASALT;
            set(y, rock);
        }
        if (edge > 2.6 && (key & 3) == 1) set(crown + 1, fan);
        return true;
    }

    // Broken ceramic collars face one another across the trench. Keep the first six slices
    // wide enough for a 9 x 9 square of source water, then pinch the bore into a dark recess.
    private void outfall(int axis, int depth, int span, int side) {
        int crest = axis + 11 + Math.min(depth, 6) * 2 + (int)(wear * 5 + (key & 3));
        crest = Math.max(axis + 9, crest - Math.max(0, Math.abs(span) - 7) * 3);
        int top = Math.max(crest, bed);
        double bore = depth <= 5 ? 5.85 : 5.85 - 1.8 * (depth - 5);
        for (int y = Math.min(bed, axis - 9); y <= top; y++) {
            int rise = y - axis;
            double radius = Math.hypot(span, rise);
            if (radius < bore) {
                set(y, Blocks.WATER);
                continue;
            }
            Block face = y > top - 5 ? Blocks.BASALT : Blocks.BLACKSTONE;
            boolean breach = span * side > 1 && rise >= 3 && Math.abs(span * side - rise) <= 2;
            if (depth <= 1 && radius < 8.6 && !breach) {
                face = radius < 6.8 ? tile : brick;
                if (Math.abs(span) == 7 && rise == 0 || span == 0 && Math.abs(rise) == 7) face = lamp;
                else if (radius >= 8 && (key & 3) == 0) face = Blocks.OXIDIZED_CUT_COPPER;
            } else if (depth == 0 && breach && radius < 8.6) {
                face = Blocks.WATER;
            } else if (depth == 4 && radius < 7) {
                face = Math.abs(span) == 6 && rise == 0 ? lamp : Blocks.OXIDIZED_COPPER;
            } else if (Math.abs(span) <= 1 && rise < -5 && (depth == 0 || rise == -6)) {
                face = span == 0 ? Blocks.DEEPSLATE_COPPER_ORE : Blocks.CALCITE;
            } else if (Math.abs(span) == 9 && depth < 2 && rise < 9) {
                face = rise == 7 ? lamp : rise % 5 == 0 ? tile : brick;
            }
            set(y, face);
        }
        if ((key & 3) == 0) set(top + 1, fan);
    }

    // A tiled trough on paired piers. The eastern span has fallen, leaving its feet and one abutment.
    private void sluice(int run, int depth) {
        int deck = center.getY() - 3;
        int foot = Math.abs(Math.floorMod(run, 8) - 4);
        boolean pier = foot == 0 || foot == 1 && (depth == 0 || depth == 3);
        boolean broken = run > 5 && run < 11;
        int base = center.getY() - 18 + (int)(wear * 2);
        for (int y = bed; y <= base; y++) set(y, y == base ? tile : Blocks.BLACKSTONE);
        if (broken) {
            int rubble = (int)(key & 3);
            for (int i = 1; i <= rubble; i++) set(base + i, i == 2 ? tile : brick);
            if (rubble > 1) set(base + rubble + 1, fan);
            return;
        }
        int spring = pier ? base + 1 : deck - Math.max(0, 4 - foot);
        for (int y = spring; y <= deck; y++) {
            Block block = y == deck ? tile : y < deck - 4 ? Blocks.QUARTZ_PILLAR : brick;
            if (depth == 0 && foot == 0 && y == deck - 5) block = lamp;
            set(y, block);
        }
        if (depth == 0 || depth == 3) {
            if (run < 4 || (key & 3) != 0) set(deck + 1, foot == 0 ? Blocks.OXIDIZED_CUT_COPPER : brick);
            if (run < 4 && foot == 0) set(deck + 2, fan);
        }
    }

    private void seabed(int dx, int dz) {
        double vein = Math.abs(dz - channel(dx) + .6 * wear);
        if (dz > 0) {
            vein = Math.min(vein, Math.abs(dx - 1.6 * Math.sin(.43 * dz) + .6 * wear));
            // Branches climb from the channel to the two side spurs.
            vein = Math.min(vein, Math.abs(Math.abs(dx) - 9 - dz) + Math.max(0, dz - 3));
        }
        Block rock = wear < -.2 ? Blocks.BLACKSTONE : Blocks.BASALT;
        if (vein < .68) rock = (key & 7) == 0 ? lamp : Blocks.DEEPSLATE_COPPER_ORE;
        else if (vein < 1.45) rock = Blocks.CALCITE;
        else if (vein < 2.4) rock = Pyrion.TIDE_STONE.get();
        set(bed, rock);
        if (vein >= 1 && vein < 2 && (key & 3) == 0) set(bed + 1, fan);
    }

    private void wall(int dx, int dz) {
        double angle = Math.atan2(dz, dx);
        double radius = Math.hypot(dx, dz);
        double spine = Math.abs(radius - LossaTrials.EEL.radius - 1.6 * Math.sin(3 * angle) + wear);
        double spire = Math.max(0, Math.cos(7 * angle + .22 * radius));
        int top = center.getY() + (int)(19 * spire - 4.5 * spine + 5 * wear + (key & 3));
        for (int y = bed; y <= top; y++) {
            int layer = Math.floorMod(y + (int)(wear * 5) + dz / 3, 13);
            Block rock = y < top - 7 ? Blocks.BLACKSTONE : Blocks.BASALT;
            if (layer == 0) rock = (key & 7) == 1 ? lamp : Blocks.CALCITE;
            set(y, rock);
        }
        if (top >= bed && ((key & 3) == 0 || spire > .9)) set(top + 1, fan);
    }
}
