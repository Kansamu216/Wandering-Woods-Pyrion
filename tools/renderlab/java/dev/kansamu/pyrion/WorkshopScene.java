package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Six independent native drive loops, each powering a working steel plate press. */
public final class WorkshopScene {
    public static final Vec3 VIEW = new Vec3(0.5, -51, 23.5);
    public static final float YAW = 180f, PITCH = 5f;

    private static final int[] CENTERS = {-20, -12, -4, 4, 12, 20};
    private static final int BACK = -8;
    private static final List<Part> LINE = layout();

    private WorkshopScene() {}

    private record Part(BlockPos offset, DriveBlock.Kind kind, Direction.Axis axis) {
        BlockState state() {
            if (axis == Direction.Axis.Y) return DriveBlock.verticalShaft();
            DriveBlock block = switch (kind) {
                case SHAFT -> Pyrion.SHAFT.get();
                case GEARBOX -> Pyrion.GEARBOX.get();
                case CRANK -> Pyrion.CRANK.get();
                case WHEEL -> Pyrion.WHEEL.get();
            };
            return block.defaultBlockState().setValue(DriveBlock.FACING,
                    axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH);
        }
    }

    // 61 members per line, below MechanicalDrive's 64-block traversal limit.
    private static List<Part> layout() {
        var parts = new ArrayList<Part>();
        var shaft = DriveBlock.Kind.SHAFT;
        var box = DriveBlock.Kind.GEARBOX;
        // South-facing presses take power from the east. Turn the line back to the tower.
        parts.add(new Part(new BlockPos(1, -59, 0), shaft, Direction.Axis.X));
        parts.add(new Part(new BlockPos(2, -59, 0), box, Direction.Axis.X));
        for (int z = -1; z > BACK; z--) {
            parts.add(new Part(new BlockPos(2, -59, z), shaft, Direction.Axis.Z));
        }
        for (int y = -59; y <= -44; y++) {
            boolean cross = y % 4 == 0;
            for (int x : new int[]{-3, 2}) {
                if (x == -3 && y < -56) continue;
                boolean joint = cross || y == -59;
                parts.add(new Part(new BlockPos(x, y, BACK), joint ? box : shaft,
                        joint ? Direction.Axis.X : Direction.Axis.Y));
            }
            if (!cross) continue;
            for (int x = -2; x <= 1; x++) {
                boolean hub = x == 0 && y > -56;
                parts.add(new Part(new BlockPos(x, y, BACK), hub ? box : shaft, Direction.Axis.X));
            }
            // The cranked line turns these wheels. Keep their 3x3 sweep clear.
            if (y > -56) {
                parts.add(new Part(new BlockPos(0, y, BACK + 1), shaft, Direction.Axis.Z));
                parts.add(new Part(new BlockPos(0, y, BACK + 2), DriveBlock.Kind.WHEEL, Direction.Axis.Z));
            }
        }
        parts.add(new Part(crank(0), DriveBlock.Kind.CRANK, Direction.Axis.Z));
        return List.copyOf(parts);
    }

    private static BlockPos press(int x) { return new BlockPos(x - 1, -59, 0); }
    private static BlockPos crank(int x) { return new BlockPos(x - 3, -56, BACK + 1); }
    private static boolean reverse(int x) { return Math.floorMod(x, 16) == 4; }

    public static void build(ServerLevel level) {
        hall(level);
        var frame = Pyrion.FORGING_TABLE.get();
        var state = frame.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.SOUTH);
        for (int x : CENTERS) {
            var root = press(x);
            level.setBlockAndUpdate(root, state);
            frame.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
            for (Part part : LINE) {
                var pos = part.offset.offset(x, 0, 0);
                level.setBlockAndUpdate(pos, part.state());
            }
            service(level, x);
            var members = new ArrayList<BlockPos>();
            var line = MechanicalDrive.trace(level, crank(x), members, null);
            if (!line.running() || line.load() != 4 || members.size() != LINE.size()) {
                throw new IllegalStateException("Workshop drive x=" + x + " members=" + members.size() + " " + line);
            }
        }
    }

    /** Refresh through the normal hand crank API before its ten-tick timeout. */
    public static void tick(ServerLevel level) {
        if (level.getGameTime() % 4 != 0) return;
        for (int x : CENTERS) service(level, x);
    }

    private static void service(ServerLevel level, int x) {
        if (!level.hasChunkAt(crank(x)) || !level.hasChunkAt(press(x))) return;
        if (level.getBlockEntity(crank(x)) instanceof DriveUnit handle) handle.turn(reverse(x));
        if (level.getBlockEntity(press(x)) instanceof ForgingTable table) {
            var inv = table.inventory;
            if (inv.getItem(0).isEmpty()) inv.setItem(0, new ItemStack(SteelGear.INGOT.get(), 32));
            if (inv.getItem(ForgingTable.OUTPUT).getCount() >= 16) inv.removeItem(ForgingTable.OUTPUT, 16);
        }
    }

    /** Count only client replicas of the planned rotors and machine controllers. */
    public static String audit(ClientLevel level) {
        if (level == null) return null;
        int shafts = 0, boxes = 0, wheels = 0, cranks = 0, moving = 0, presses = 0, working = 0;
        long now = level.getGameTime();
        for (int x : CENTERS) {
            var root = press(x);
            if (!level.hasChunkAt(root) || !(level.getBlockEntity(root) instanceof ForgingTable table)
                    || table.isRemoved() || table.animationDuration() <= 1) return null;
            presses++;
            if (table.working()) working++;
            float expected = reverse(x) ? -MechanicalDrive.RPM : MechanicalDrive.RPM;
            for (Part part : LINE) {
                var pos = part.offset.offset(x, 0, 0);
                if (!level.hasChunkAt(pos)) return null;
                var entity = level.getBlockEntity(pos);
                if (!(entity instanceof DriveRotor rotor) || entity.isRemoved()
                        || !entity.getBlockState().equals(part.state())) return null;
                var motion = rotor.rotation().motion;
                if (motion.targetRpm() != expected || motion.rpm(now) != expected) return null;
                moving++;
                switch (part.kind) {
                    case SHAFT -> shafts++;
                    case GEARBOX -> boxes++;
                    case WHEEL -> wheels++;
                    case CRANK -> cranks++;
                }
            }
        }
        return "synced=" + (moving + presses) + "|moving=" + moving + "|shafts=" + shafts
                + "|gearboxes=" + boxes + "|wheels=" + wheels + "|cranks=" + cranks
                + "|rpm=+/-" + MechanicalDrive.RPM + "|presses=" + presses + "|working=" + working;
    }

    private static void put(ServerLevel level, int x, int y, int z, Block block) {
        level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static void hall(ServerLevel level) {
        for (int x = -26; x <= 26; x++) {
            boolean post = x % 8 == 0;
            for (int z = -12; z <= 12; z++) {
                Block floor = z == 2 || z == 6
                        ? (Math.floorMod(x, 4) < 2 ? Blocks.YELLOW_TERRACOTTA : Blocks.BLACKSTONE)
                        : post || z % 4 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.DEEPSLATE_BRICKS;
                put(level, x, -60, z, floor);
                if (z <= 1 && (post || z == -12 || z == 1)) {
                    put(level, x, -41, z, z == 1 && post ? Blocks.OCHRE_FROGLIGHT : Blocks.DARK_OAK_PLANKS);
                }
            }
            for (int y = -59; y <= -42; y++) {
                boolean beam = Math.floorMod(y, 4) == 2;
                Block wall = post || beam ? Blocks.STRIPPED_DARK_OAK_LOG
                        : y < -54 ? Blocks.STONE_BRICKS : Blocks.LIGHT_BLUE_STAINED_GLASS;
                put(level, x, y, -12, wall);
                if (post) {
                    put(level, x, y, -9, beam ? Blocks.WAXED_CUT_COPPER : Blocks.STRIPPED_SPRUCE_LOG);
                    put(level, x, y, -5, beam ? Blocks.OCHRE_FROGLIGHT : Blocks.POLISHED_DEEPSLATE);
                }
            }
        }
        for (int x : CENTERS) {
            for (int y = -59; y < -56; y++) put(level, x - 3, y, BACK, Blocks.POLISHED_ANDESITE);
            for (int dx = -3; dx <= 2; dx++) {
                put(level, x + dx, -43, BACK - 1, Blocks.WAXED_CUT_COPPER);
            }
            put(level, x + 3, -59, 0, Blocks.BARREL);
            put(level, x + 3, -58, 0, Blocks.LANTERN);
        }
        // A small observation deck behind the camera's near plane.
        for (int x = -2; x <= 2; x++) for (int z = 22; z <= 24; z++) {
            put(level, x, -52, z, Blocks.SPRUCE_PLANKS);
            if (Math.abs(x) == 2 && z != 23) {
                for (int y = -59; y < -52; y++) put(level, x, y, z, Blocks.SPRUCE_LOG);
            }
        }
    }
}
