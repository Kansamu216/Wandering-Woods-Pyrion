package dev.kansamu.pyrion;

import static dev.kansamu.pyrion.WorkshopPonder.*;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

final class ProcessingPonder {
    private ProcessingPonder() {}

    static void ore(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        begin(scene, "washing", "Washing crushed Pyrion");
        var depot = new BlockPos(4, 1, 6);
        var gap = depot.above(2);
        var wheel = createBlock("crushing_wheel").setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
        for (var side : new Direction[] { Direction.WEST, Direction.EAST }) {
            var pos = gap.relative(side);
            // Stagger the two three-block wheels so their paddles have separate clearances.
            var source = pos.north(side == Direction.WEST ? 3 : 5);
            place(scene, util, source, Pyrion.WHEEL.get().defaultBlockState().setValue(DriveBlock.FACING, Direction.SOUTH));
            stream(scene, util, source.relative(side.getOpposite()));
            var shafts = util.select().fromTo(source.south(), pos.north());
            scene.world().setBlocks(shafts, createBlock("shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.Z), false);
            scene.world().showSection(shafts, Direction.SOUTH);
            scene.idle(8);
            place(scene, util, pos, wheel);
            int speed = side.getStepX() * MechanicalDrive.RPM;
            scene.world().setKineticSpeed(util.select().fromTo(pos, source), speed);
            turn(scene, util.select().position(source), speed, 470);
        }
        scene.idle(10);
        scene.effects().rotationDirectionIndicator(gap.west());
        scene.effects().rotationDirectionIndicator(gap.east());
        scene.overlay().showOutline(PonderPalette.INPUT, "feed", util.select().position(gap), 80);
        explain(scene, gap, "Leave a one-block gap. Turn the wheels towards each other to draw ore down.");
        place(scene, util, depot, createBlock("depot"));
        place(scene, util, depot.above(), createBlock("chute"));
        scene.overlay().showControls(gap.above().getCenter(), Pointing.DOWN, 24).withItem(new ItemStack(Pyrion.RAW.get()));
        scene.idle(24);
        var raw = scene.world().createItemEntity(gap.above().getCenter(), new Vec3(0, -.12, 0), new ItemStack(Pyrion.RAW.get()));
        scene.idle(9);
        scene.world().modifyEntity(raw, Entity::discard);
        scene.effects().emitParticles(gap.getCenter(), scene.effects().simpleParticleEmitter(
                new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Pyrion.RAW.get())),
                new Vec3(0, .04, 0)), 1.5f, 8);
        scene.idle(12);
        scene.world().createItemOnBeltLike(depot, Direction.DOWN, new ItemStack(Pyrion.CRUSHED.get()));
        scene.overlay().showControls(depot.getCenter().add(0, .5, .6), Pointing.DOWN, 47)
                .withItem(new ItemStack(Pyrion.CRUSHED.get()));
        explain(scene, depot, "Catch the crushed ore on a depot. It can also go straight into a furnace.");
        var fan = depot.west(2);
        place(scene, util, fan.west(), createBlock("hand_crank").setValue(BlockStateProperties.FACING, Direction.WEST));
        place(scene, util, fan, createBlock("encased_fan").setValue(BlockStateProperties.FACING, Direction.EAST));
        place(scene, util, fan.east(), Blocks.IRON_BARS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        scene.overlay().showControls(fan.west().above().getCenter(), Pointing.DOWN, 60).rightClick().whileSneaking();
        scene.world().setKineticSpeed(util.select().fromTo(fan.west(), fan), 32);
        scene.effects().rotationDirectionIndicator(fan);
        scene.effects().emitParticles(fan.east().getCenter().add(.45, .33, 0),
                scene.effects().simpleParticleEmitter(ParticleTypes.SPLASH, new Vec3(.08, .02, 0)), .35f, 84);
        transfer(scene, fan, depot, PonderPalette.BLUE);
        explain(scene, fan.east(), "Turn the crank so air blows through waterlogged bars towards the depot.");
        scene.world().setKineticSpeed(util.select().fromTo(fan.west(), fan), 0);
        scene.world().removeItemsFromBelt(depot);
        scene.world().createItemOnBeltLike(depot, Direction.DOWN, new ItemStack(Pyrion.CRYSTAL.get()));
        scene.overlay().showControls(depot.getCenter().add(0, .5, .6), Pointing.DOWN, 50)
                .withItem(new ItemStack(Pyrion.CRYSTAL.get()));
        scene.effects().indicateSuccess(depot);
        explain(scene, depot, "Each piece yields a crystal, sometimes two. An arm can deliver them to the kiln.");
        scene.markAsFinished();
    }

    private static final BlockPos TABLE = new BlockPos(4, 2, 5);
    private static final BlockPos TANK = TABLE.north(2);

    private static void bench(CreateSceneBuilder scene, SceneBuildingUtil util, int amount) {
        pedestal(scene, util, TANK.west(2), TABLE.east());
        machine(scene, util, TABLE, Pyrion.ASSEMBLY_TABLE.get());
        createInput(scene, util, TABLE, 800);
        place(scene, util, TANK, Pyrion.TANK.get().defaultBlockState());
        fill(scene, TANK, amount);
    }

    private static void pose(AssemblyTable table, WorkView view, ItemStack piece, ItemStack fitting, int amount) {
        var registry = table.getLevel().registryAccess();
        var tag = view.save();
        tag.put("Display", piece.saveOptional(registry));
        if (!fitting.isEmpty()) tag.put("Fitting", fitting.save(registry));
        tag.putInt("Gauge", AssemblyTable.gaugeLevel(amount));
        table.handleUpdateTag(tag, registry);
    }

    private static void showPiece(SceneBuilder scene, ItemStack piece, int amount) {
        scene.world().modifyBlockEntity(TABLE, AssemblyTable.class,
                table -> pose(table, WorkView.IDLE, piece, ItemStack.EMPTY, amount));
    }

    private static void runJob(SceneBuilder scene, ItemStack input, ItemStack product, int cost) {
        double rate = EquipmentAssembly.workRate(EquipmentAssembly.operation(input, product), MechanicalDrive.RPM);
        int duration = (int) Math.ceil(EquipmentAssembly.WORK / rate);
        animate(scene, duration, (frame, tick) -> {
            if (!(frame.getWorld().getBlockEntity(TABLE) instanceof AssemblyTable table)) return;
            var view = new WorkView(1, rate * tick, EquipmentAssembly.WORK, rate, frame.getWorld().getGameTime());
            pose(table, view, input, product, cost);
        });
        scene.idle(duration + 1);
        showPiece(scene, product, 0);
        scene.effects().indicateSuccess(TABLE.above());
    }

    static void equipment(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        begin(scene, "outfitting", "Assembling powered equipment");
        bench(scene, util, 2000);
        scene.overlay().showOutline(PonderPalette.INPUT, "drive", util.select().position(TABLE.east()), 80);
        explain(scene, TABLE.east(), "Leave four blocks across, two deep and three high. Connect the shaft at the front right.");
        scene.rotateCameraY(175);
        scene.idle(34);
        scene.overlay().showOutline(PonderPalette.INPUT, "fluid", util.select().position(TABLE.north()), 80);
        explain(scene, TANK, "Set a tank against the rear inlet. The table draws only what the recipe needs.");
        transfer(scene, TANK, TABLE.north(), PonderPalette.BLUE);
        scene.rotateCameraY(-175);
        scene.idle(34);
        click(scene, TABLE, Items.AIR);
        var base = new ItemStack(SteelGear.CHEST.get());
        showPiece(scene, base, 0);
        scene.overlay().showControls(TABLE.west(2).above(2).getCenter(), Pointing.DOWN, 35).withItem(base);
        scene.idle(35);
        scene.overlay().showControls(TABLE.west(2).above(2).getCenter(), Pointing.DOWN, 48).withItem(new ItemStack(Pyrion.GOLEM_CORE.get()));
        scene.idle(12);
        scene.overlay().showControls(TABLE.above(2).getCenter(), Pointing.DOWN, 48).withItem(new ItemStack(Pyrion.STEEL_PLATE.get(), 2));
        scene.idle(12);
        scene.overlay().showControls(TABLE.east(2).above(2).getCenter(), Pointing.DOWN, 48).withItem(new ItemStack(Pyrion.FOCUS.get()));
        explain(scene, TABLE.above(), "Place the steel cuirass on the left. Put a golem core, two steel plates and a focus in the grid.");
        fill(scene, TANK, 1000);
        showPiece(scene, base, 1000);
        explain(scene, TABLE, "Check the preview and select Assemble. You can close the screen to watch.");
        runJob(scene, base, new ItemStack(SteelGear.DRIVEN_CHEST.get()), 1000);
        scene.overlay().showControls(TABLE.above(2).getCenter(), Pointing.DOWN, 44).withItem(new ItemStack(SteelGear.DRIVEN_CHEST.get()));
        explain(scene, TABLE.above(), "Take the finished piece from the output slot. Use it on a tank to fill it.");
        scene.markAsFinished();
    }

    static void modules(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        begin(scene, "modules", "Fitting and exchanging modules");
        bench(scene, util, 1000);
        var gear = new ItemStack(SteelGear.DRIVEN_CHEST.get());
        var reserve = GearModule.with(gear, new ItemStack(Pyrion.RESERVE_CELL.get()));
        var valve = GearModule.with(gear, new ItemStack(Pyrion.METERING_VALVE.get()));
        showPiece(scene, gear, 0);
        scene.overlay().showControls(TABLE.west().above().getCenter(), Pointing.DOWN, 62).withItem(GearModule.installed(reserve));
        explain(scene, TABLE.above(), "Put powered gear on the left and one reserve cell in the grid. Select Install.");
        fill(scene, TANK, 900);
        runJob(scene, gear, reserve, 100);
        explain(scene, TABLE.above(), "Capacity rises to 1,500 mB. Use the extra liquid before taking out the cell.");
        scene.overlay().showControls(TABLE.west().above().getCenter(), Pointing.DOWN, 62).withItem(GearModule.installed(valve));
        explain(scene, TABLE, "Put the gear back with a metering valve. A swap costs 100 mB, just like installation.");
        fill(scene, TANK, 800);
        runJob(scene, reserve, valve, 100);
        scene.overlay().showControls(TABLE.east().above(2).getCenter(), Pointing.DOWN, 52).withItem(GearModule.installed(reserve));
        explain(scene, TABLE.east().above(), "Collect the cell from the return slot. The valve cuts consumption by a fifth.");
        explain(scene, TABLE, "To remove a module, put the gear back, leave the grid empty and select Remove. No liquid is used.");
        runJob(scene, valve, gear, 0);
        scene.markAsFinished();
    }
}
