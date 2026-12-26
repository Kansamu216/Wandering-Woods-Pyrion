package dev.kansamu.pyrion;

import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.flywheel.FlywheelBlockEntity;
import com.simibubi.create.content.kinetics.gearbox.GearboxBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** Two terraced rows of independent passive boilers. Only the water feed is scripted. */
final class SteamLine {
    private static final int COUNT = 12, HEIGHT = 4, WATER = 10;
    private final Cell[] cells = new Cell[COUNT];
    private long age;
    private volatile int running, moving;

    // Client-only samples of Create's actual crank angle.
    private final float[] angles = new float[COUNT];
    private final boolean[] advanced = new boolean[COUNT];
    private long sampleTick = Long.MIN_VALUE;

    private record Cell(BlockPos tank, BlockPos engine, BlockPos crank, BlockPos shaft,
                        BlockPos gearbox, BlockPos wheel) {}

    SteamLine() {
        for (int i = 0; i < COUNT; i++) {
            var tank = new BlockPos(-52 + 6 * (i % 6), i < 6 ? -57 : -53, i < 6 ? 21 : 14);
            var engine = tank.offset(1, 2, 2);
            var crank = engine.south(2);
            var gearbox = crank.east(2);
            cells[i] = new Cell(tank, engine, crank, crank.east(), gearbox, gearbox.south());
        }
    }

    private static BlockState create(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("create", id))
                .orElseThrow().defaultBlockState();
    }

    private static void put(ServerLevel world, BlockPos pos, BlockState state) {
        if (!world.isEmptyBlock(pos) || !world.setBlockAndUpdate(pos, state))
            throw new IllegalStateException("Steam line placement " + pos + " " + state);
    }

    void build(ServerLevel world) {
        var tank = create("fluid_tank");
        var engine = create("steam_engine").setValue(BlockStateProperties.ATTACH_FACE, AttachFace.WALL)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        var shaft = create("shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.X);
        var gearbox = create("gearbox").setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
        var wheel = create("flywheel").setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
        for (var c : cells) {
            var floor = c.tank.below(2);
            for (int x = 0; x < 6; x++) for (int z = 0; z < 6; z++) {
                var p = floor.offset(x, 0, z);
                var tile = z != 5 ? Blocks.DEEPSLATE_BRICKS
                        : x == 5 ? Blocks.OCHRE_FROGLIGHT : Blocks.WAXED_CUT_COPPER;
                put(world, p, tile.defaultBlockState());
                if ((x == 0 || x == 5) && (z == 0 || z == 5))
                    for (int y = -59; y < p.getY(); y++)
                        put(world, new BlockPos(p.getX(), y, p.getZ()), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            }
            for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++)
                put(world, c.tank.offset(x, -1, z), Blocks.MAGMA_BLOCK.defaultBlockState());
            for (int y = 0; y < HEIGHT; y++) for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++)
                put(world, c.tank.offset(x, y, z), tank);
            for (int y = 1; y <= 3; y++)
                put(world, c.gearbox.below(y), Blocks.POLISHED_ANDESITE.defaultBlockState());

            // SteamEngineBlock.onPlace converts the perpendicular shaft two blocks ahead.
            put(world, c.crank, shaft);
            put(world, c.engine, engine);
            put(world, c.shaft, shaft);
            put(world, c.gearbox, gearbox);
            put(world, c.wheel, wheel);
        }
    }

    private static FluidTankBlockEntity boiler(Level world, Cell c) {
        if (world.getBlockEntity(c.tank) instanceof FluidTankBlockEntity tank && tank.isController()
                && tank.getWidth() == 2 && tank.getHeight() == HEIGHT && tank.boiler.attachedEngines == 1)
            return tank;
        return null;
    }

    private static boolean driven(Level world, BlockPos pos, BlockPos from, float rpm) {
        return world.getBlockEntity(pos) instanceof KineticBlockEntity k
                && from.equals(k.source) && Math.abs(k.getSpeed()) == rpm;
    }

    private static SteamEngineBlockEntity turning(Level world, Cell c, FluidTankBlockEntity tank) {
        if (tank == null || !tank.boiler.isPassive(tank.getTotalTankSize())
                || !(world.getBlockEntity(c.engine) instanceof SteamEngineBlockEntity engine)
                || engine.getTank() != tank || !(world.getBlockEntity(c.crank) instanceof PoweredShaftBlockEntity crank)
                || engine.getShaft() != crank || !crank.isPoweredBy(c.engine) || crank.hasSource()
                || crank.getSpeed() == 0 || crank.getSpeed() != crank.getGeneratedSpeed()) return null;
        float rpm = Math.abs(crank.getSpeed());
        if (!(world.getBlockEntity(c.gearbox) instanceof GearboxBlockEntity)
                || !(world.getBlockEntity(c.wheel) instanceof FlywheelBlockEntity)
                || !driven(world, c.shaft, c.crank, rpm) || !driven(world, c.gearbox, c.shaft, rpm)
                || !driven(world, c.wheel, c.gearbox, rpm)) return null;
        return engine;
    }

    void tick(ServerLevel world) {
        int formed = 0, fed = 0, hot = 0, spinning = 0;
        for (var c : cells) {
            if (!world.hasChunkAt(c.tank) || !world.hasChunkAt(c.wheel)) continue;
            var tank = boiler(world, c);
            if (tank == null) continue;
            formed++;
            // Feed the boiler's NeoForge inlet. Create samples flow and computes heat and torque.
            var inlet = world.getCapability(Capabilities.FluidHandler.BLOCK, c.tank, Direction.NORTH);
            if (inlet == null || inlet.fill(new FluidStack(Fluids.WATER, WATER), FluidAction.EXECUTE) != WATER)
                continue;
            fed++;
            if (tank.boiler.passiveHeat) hot++;
            if (turning(world, c, tank) != null) spinning++;
        }
        running = spinning;
        if (++age % 100 == 0)
            System.out.println("[STEAM] tick=" + age + " boilers=" + formed + " fed=" + fed
                    + " heated=" + hot + " running=" + spinning + "/" + COUNT + " clientMoving=" + moving);
    }

    String audit(Level world) {
        long now = world.getGameTime();
        int count = 0;
        for (int i = 0; i < COUNT; i++) {
            var c = cells[i];
            var engine = running == COUNT ? turning(world, c, boiler(world, c)) : null;
            Float angle = engine == null ? null : engine.getTargetAngle();
            if (angle == null || !Float.isFinite(angle)) {
                angles[i] = Float.NaN;
                advanced[i] = false;
                continue;
            }
            if (sampleTick != Long.MIN_VALUE && now > sampleTick && Math.abs(angle - angles[i]) > .001f)
                advanced[i] = true;
            angles[i] = angle;
            if (advanced[i]) count++;
        }
        sampleTick = now;
        moving = count;
        if (count != COUNT) return null;
        return "steam=" + count + " boilers=" + count + " poweredShafts=" + count + " flywheels=" + count;
    }
}
