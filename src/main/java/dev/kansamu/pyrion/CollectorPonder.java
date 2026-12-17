package dev.kansamu.pyrion;

import static dev.kansamu.pyrion.WorkshopPonder.*;

import java.util.List;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

final class CollectorPonder {
    private CollectorPonder() {}

    static void collection(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "collection", "From air to liquid Pyrion");
        var hub = new BlockPos(6, 4, 4);
        var wheel = new BlockPos(6, 2, 1);
        var root = new BlockPos(2, 2, 4);
        var tank = root.south(2);
        var site = hub.below(3);
        scene.overlay().showControls(site.west(2).above().getCenter(), Pointing.DOWN, 55)
                .withItem(new ItemStack(Pyrion.COMPASS.get()));
        transfer(scene, site.west(3), site, PonderPalette.GREEN);
        click(scene, site, Pyrion.TOTEM.get());
        explain(scene, site, "Follow the compass, then use the totem in the air. Higher concentration shortens each batch.");

        scene.rotateCameraY(145);
        scene.idle(32);
        place(scene, util, wheel, Pyrion.WHEEL.get().defaultBlockState().setValue(DriveBlock.FACING, Direction.SOUTH));
        stream(scene, util, wheel.west());
        var lower = wheel.south();
        var upper = lower.above(2);
        place(scene, util, lower, Pyrion.GEARBOX.get().defaultBlockState());
        scene.idle(6);
        place(scene, util, lower.above(), DriveBlock.verticalShaft());
        scene.idle(6);
        place(scene, util, upper, Pyrion.GEARBOX.get().defaultBlockState());
        place(scene, util, hub.north(), Pyrion.SHAFT.get().defaultBlockState().setValue(DriveBlock.FACING, Direction.SOUTH));
        var train = util.select().fromTo(lower, upper).add(util.select().position(wheel)).add(util.select().position(hub.north()));
        turn(scene, train, MechanicalDrive.RPM, 740);
        transfer(scene, lower, upper, PonderPalette.INPUT);
        place(scene, util, hub, Pyrion.HUB.get().defaultBlockState().setValue(SailHub.FRONT, Direction.SOUTH));
        focus(scene, hub.north(), PonderPalette.INPUT, 76);
        explain(scene, hub.north(), "Two gearboxes carry water power up to the back of the bearing. Use workshop shafts here.");
        scene.rotateCameraY(-145);
        scene.idle(32);

        var assembly = SailAssembly.example(Direction.SOUTH);
        var blades = sails(scene, util, hub, assembly, false, false);
        click(scene, hub, Pyrion.WRENCH.get());
        assemble(scene, hub, blades, assembly);
        spin(scene, hub, 560);
        focus(scene, hub.west(), PonderPalette.RED, 68);
        explain(scene, hub, "The sails turn, yet nothing collects. The bearing still needs an outlet for the mist.");

        pedestal(scene, util, root.north().west(), tank);
        still(scene, util, root);
        ducts(scene, util, hub);
        collect(scene, hub, root);
        transfer(scene, hub, root.above(2), PonderPalette.BLUE);
        explain(scene, root.above(2), "Mist runs along the spars to the hub. Lead it from the side into either upper layer of the still.");
        place(scene, util, root.south(), Pyrion.PIPE.get().defaultBlockState()
                .setValue(BlockStateProperties.NORTH, true).setValue(BlockStateProperties.SOUTH, true));
        scene.idle(8);
        place(scene, util, tank, Pyrion.TANK.get().defaultBlockState());
        focus(scene, root, PonderPalette.OUTPUT, 74);
        explain(scene, root, "At the base the Pyrion is liquid. Use a liquid pipe here, or sit a tank against the base.");
        transfer(scene, root, tank, PonderPalette.OUTPUT);
        fill(scene, tank, SailRotor.BATCH);
        scene.effects().indicateSuccess(tank);
        explain(scene, tank, "Each batch adds 250 mB. After four batches you can fill a bucket.");
        for (int batch = 2; batch <= 4; batch++) {
            fill(scene, tank, batch * SailRotor.BATCH);
            scene.idle(9);
        }
        click(scene, tank, net.minecraft.world.item.Items.BUCKET);
        scene.world().modifyBlockEntityNBT(util.select().position(tank), Tank.class, tag -> tag.remove("Fluid"));
        scene.overlay().showControls(tank.above().getCenter(), Pointing.DOWN, 40).withItem(new ItemStack(Pyrion.BUCKET.get()));
        scene.idle(42);
        scene.markAsFinished();
    }

    static void horizontal(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "sails", "Building a horizontal collector");
        build(scene, util, false);
    }

    static void tower(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "tower", "Building a vertical sail tower");
        build(scene, util, true);
    }

    private static void build(SceneBuilder scene, SceneBuildingUtil util, boolean tower) {
        var axis = tower ? Direction.UP : Direction.SOUTH;
        var hub = new BlockPos(6, tower ? 2 : 4, 4);
        var rear = hub.relative(axis.getOpposite());
        if (!tower) {
            var stand = util.select().fromTo(rear.below(3), rear.below());
            scene.world().setBlocks(stand, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), false);
            scene.world().showSection(stand, Direction.DOWN);
        }
        place(scene, util, rear, Pyrion.GEARBOX.get().defaultBlockState());
        place(scene, util, rear.east(), Pyrion.CRANK.get().defaultBlockState());
        var bearing = tower ? Pyrion.PRECISION_HUB.get() : Pyrion.HUB.get();
        place(scene, util, hub, bearing.defaultBlockState().setValue(SailHub.FRONT, axis));
        explain(scene, hub, tower
                ? "Face the bearing upwards. Power it from below with a workshop gearbox and hand crank."
                : "Face the bearing forwards. Put a workshop gearbox behind it and a hand crank on the side.");

        var assembly = SailAssembly.example(axis);
        var blades = sails(scene, util, hub, assembly, tower, true);
        click(scene, hub, Pyrion.WRENCH.get());
        assemble(scene, hub, blades, assembly);
        var root = new BlockPos(2, tower ? 1 : 2, 4);
        if (!tower) pedestal(scene, util, root.north().west(2), root);
        still(scene, util, root);
        ducts(scene, util, hub);
        focus(scene, hub.west(), PonderPalette.INPUT, 78);
        explain(scene, hub.west(2), "Lock the sails with a wrench. Run mist ducts from the bearing side into either upper layer of the still.");
        var tank = root.west(2);
        place(scene, util, tank, Pyrion.TANK.get().defaultBlockState());
        scene.rotateCameraY(65);
        scene.idle(18);
        scene.overlay().showControls(rear.east().above().getCenter(), Pointing.DOWN, 72).rightClick();
        turn(scene, util.select().fromTo(rear, rear.east()), MechanicalDrive.RPM, 195);
        spin(scene, hub, 195);
        collect(scene, hub, root);
        explain(scene, rear.east(), "Hold use on the crank. A water wheel can drive the same gearbox continuously.");
        scene.rotateCameraY(-65);
        scene.idle(18);
        transfer(scene, hub, root.above(tower ? 1 : 2), PonderPalette.BLUE);
        fill(scene, tank, SailRotor.BATCH);
        scene.effects().indicateSuccess(tank);
        explain(scene, tank, "The still outputs liquid at its base. Each batch yields 250 mB. Local concentration affects collection time.");
        scene.markAsFinished();
    }

    private static Selection sails(SceneBuilder scene, SceneBuildingUtil util, BlockPos hub, SailAssembly assembly,
                                   boolean tower, boolean detailed) {
        var axis = tower ? Direction.UP : Direction.SOUTH;
        var first = hub.relative(axis);
        var all = util.select().position(first);
        for (var part : assembly.parts().entrySet()) {
            var pos = hub.offset(part.getKey());
            scene.world().setBlock(pos, part.getValue(), false);
            all = all.add(util.select().position(pos));
        }
        for (int height = 0; height < (tower ? 3 : 1); height++) {
            var centre = first.above(height);
            scene.world().showSection(util.select().position(centre), Direction.DOWN);
            scene.idle(5);
            for (var arm : Direction.values()) {
                if (arm.getAxis() != axis.getAxis()) scene.world().showSection(util.select().position(centre.relative(arm)), arm);
            }
            scene.idle(6);
        }
        if (detailed) explain(scene, first, tower
                ? "Stack three spars on the bearing. Add four horizontal arms one block long at each height."
                : "Start with a spar on the bearing face. Add one spar above, below, left and right.");
        for (var arm : Direction.values()) {
            if (arm.getAxis() == axis.getAxis()) continue;
            var tip = first.relative(arm, 2);
            var end = tower ? tip.above(2) : tip.offset(axis.getNormal().cross(arm.getNormal()));
            var panel = util.select().fromTo(tip, end);
            scene.world().showSection(panel, arm);
            if (detailed) scene.overlay().showOutline(PonderPalette.GREEN, tip, panel, 16);
            scene.idle(detailed ? 12 : 5);
        }
        if (detailed) explain(scene, first.east(2), tower
                ? "Hang three upright panels on each side. Keep the whole turning circle clear."
                : "Attach two adjacent canvas blocks to each arm. Leave room for the tips to swing.");
        return all;
    }

    private static void assemble(SceneBuilder scene, BlockPos hub, Selection blades, SailAssembly assembly) {
        // Replace loose blocks with the same joined geometry the live bearing renders.
        scene.world().setBlocks(blades, Blocks.AIR.defaultBlockState(), false);
        scene.world().modifyBlockEntity(hub, SailRotor.class, rotor -> rotor.assembly = assembly);
        scene.effects().indicateSuccess(hub);
    }

    private static void still(SceneBuilder scene, SceneBuildingUtil util, BlockPos root) {
        var still = Pyrion.STILL.get().defaultBlockState().setValue(SailHub.FRONT, Direction.SOUTH);
        for (int cell = 1; cell <= 12; cell++) {
            var pos = CondenserBlock.location(root, Direction.SOUTH, cell);
            scene.world().setBlock(pos, still.setValue(CondenserBlock.CELL, cell), false);
        }
        scene.world().showSection(util.select().fromTo(root.north().west(), root.above(2)), Direction.DOWN);
        scene.idle(12);
    }

    private static void ducts(SceneBuilder scene, SceneBuildingUtil util, BlockPos hub) {
        var duct = Pyrion.MIST.get().defaultBlockState().setValue(SailLink.LINKS,
                (1 << Direction.WEST.ordinal()) | (1 << Direction.EAST.ordinal()));
        for (int i = 1; i <= 3; i++) {
            place(scene, util, hub.west(i), duct);
            scene.idle(7);
        }
    }

    private static void spin(SceneBuilder scene, BlockPos hub, int duration) {
        animate(scene, duration, (frame, tick) -> {
            if (frame.getWorld().getBlockEntity(hub) instanceof SailRotor rotor) {
                rotor.step = MechanicalDrive.RPM * .3f;
                rotor.angle = (tick * rotor.step) % 360;
            }
        });
    }

    private static void collect(SceneBuilder scene, BlockPos hub, BlockPos root) {
        scene.world().modifyBlockEntity(hub, SailRotor.class, rotor -> {
            rotor.mistPath = List.of(BlockPos.ZERO.west(), BlockPos.ZERO.west(2), BlockPos.ZERO.west(3), BlockPos.ZERO.west(4));
            rotor.collecting = true;
        });
        animate(scene, 390, (frame, tick) -> {
            if (frame.getWorld().getBlockEntity(root) instanceof SailRotor still) {
                still.collecting = true;
                still.filterSpeed = Math.min(1f, tick / 12f);
                still.filterAngle = (Math.max(0, tick - 6) * 2.4f) % 360;
                still.dropTicks = tick < 12 ? 0 : Math.max(0, SailRotor.DROP_TIME - (tick - 12) % 42);
            }
        });
    }
}
