package dev.kansamu.pyrion;

import static dev.kansamu.pyrion.WorkshopPonder.*;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

final class FieldPonder {
    private FieldPonder() {}

    static void ore(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "hand_ore", "Crushing ore and hammering plates");
        var anvil = new BlockPos(3, 1, 5);
        var pot = anvil.east(2);
        place(scene, util, anvil, Pyrion.ANVIL.get().defaultBlockState());
        scene.idle(10);
        click(scene, anvil, Pyrion.RAW.get());
        piece(scene, util, anvil, new ItemStack(Pyrion.RAW.get()), 0);
        explain(scene, anvil, "Place one raw ore on the bench anvil. You can also smelt raw ore directly.");
        scene.overlay().showControls(anvil.above().getCenter(), Pointing.DOWN, 46)
                .rightClick().withItem(new ItemStack(Pyrion.HAMMER.get()));
        for (int hit = 1; hit <= BenchAnvil.Job.CRUSH.hits; hit++) {
            scene.idle(SmithingHammer.CYCLE);
            var sample = new ItemStack(hit == BenchAnvil.Job.CRUSH.hits ? Pyrion.CRUSHED.get() : Pyrion.RAW.get());
            piece(scene, util, anvil, sample, hit);
            scene.effects().emitParticles(anvil.getCenter().add(0, .4, 0), scene.effects().simpleParticleEmitter(
                    new ItemParticleOption(ParticleTypes.ITEM, sample), new Vec3(0, .08, 0)), 2, 3);
        }
        explain(scene, anvil, "Hold use with the smithing hammer for two blows. Take the crushed ore with an empty hand.");
        click(scene, anvil, Items.AIR);
        piece(scene, util, anvil, ItemStack.EMPTY, 0);
        place(scene, util, pot, Blocks.CAULDRON.defaultBlockState());
        click(scene, pot, Items.WATER_BUCKET);
        var water = Blocks.WATER_CAULDRON.defaultBlockState();
        scene.world().setBlock(pot, water.setValue(LayeredCauldronBlock.LEVEL, 3), false);
        explain(scene, pot, "Use crushed ore on a water cauldron. Each rinse takes one water level.");
        click(scene, pot, Pyrion.CRUSHED.get());
        scene.world().setBlock(pot, water.setValue(LayeredCauldronBlock.LEVEL, 2), false);
        scene.effects().emitParticles(pot.above().getCenter().add(0, -.5, 0),
                scene.effects().simpleParticleEmitter(ParticleTypes.SPLASH, new Vec3(0, .04, 0)), 1, 10);
        scene.effects().indicateSuccess(pot);
        scene.overlay().showControls(pot.above().getCenter(), Pointing.DOWN, 56).withItem(new ItemStack(Pyrion.CRYSTAL.get()));
        explain(scene, pot, "You always get one crystal. One rinse in four gives a second, on average.");
        click(scene, anvil, Items.COPPER_INGOT);
        var copper = new ItemStack(Items.COPPER_INGOT);
        piece(scene, util, anvil, copper, 0);
        var job = BenchAnvil.Job.COPPER;
        scene.overlay().showControls(anvil.above().getCenter(), Pointing.DOWN, 46)
                .rightClick().withItem(new ItemStack(Pyrion.HAMMER.get()));
        for (int hit = 1; hit <= job.hits; hit++) {
            scene.idle(SmithingHammer.CYCLE);
            piece(scene, util, anvil, hit == job.hits ? new ItemStack(job.result) : copper, hit);
        }
        explain(scene, anvil, "Hold use to flatten an ingot. Copper takes two blows, iron three. Collect the plate empty-handed.");
        click(scene, anvil, Items.AIR);
        piece(scene, util, anvil, ItemStack.EMPTY, 0);
        scene.markAsFinished();
    }

    private static void piece(SceneBuilder scene, SceneBuildingUtil util, BlockPos pos, ItemStack item, int blows) {
        scene.world().modifyBlockEntityNBT(util.select().position(pos), BenchAnvil.Work.class, tag -> {
            tag.put("Piece", item.saveOptional(scene.world().getHolderLookupProvider()));
            tag.putInt("Blows", blows);
        });
    }

    static void gate(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "gate", "Opening the forest gate");
        var sill = new BlockPos(3, 1, 4);
        var opening = util.select().fromTo(sill.above(), sill.east().above(3));
        place(scene, util, sill.west(), Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        place(scene, util, sill.east(2), Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        scene.idle(8);
        place(scene, util, sill, GroveFrame.material(0, 0).defaultBlockState());
        scene.idle(10);
        place(scene, util, sill.east(), GroveFrame.material(1, 0).defaultBlockState());
        scene.overlay().showControls(sill.east().above().getCenter(), Pointing.DOWN, 46)
                .withItem(new ItemStack(WorkshopTrees.JADEVEIN.planks.get()));
        explain(scene, sill, "Start with a Pyrion threshold and a Lamplimb plank side by side.");
        for (int y = 1; y <= 3; y++) {
            place(scene, util, sill.west().above(y), GroveFrame.material(-1, y).defaultBlockState());
            place(scene, util, sill.east(2).above(y), GroveFrame.material(2, y).defaultBlockState());
            scene.idle(9);
        }
        scene.overlay().showOutline(PonderPalette.GREEN, "opening", opening, 80);
        explain(scene, sill.west().above(2), "Three Windeye logs on each side. Leave the two by three opening clear.");
        var beam = GroveFrame.material(0, 4).defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int x = -1; x <= 2; x++) {
            place(scene, util, sill.east(x).above(4), beam);
            scene.idle(6);
        }
        animate(scene, 200, (frame, tick) -> {
            if (frame.getWorld().getBlockEntity(sill) instanceof GroveThreshold.Gate gate) {
                gate.visibleFrame(frame.getCurrentTime());
            }
        });
        explain(scene, sill.above(4), "Span both posts with four Lamplimb logs. Watch for the forest in the opening.");
        focus(scene, sill, PonderPalette.INPUT, 70);
        click(scene, sill, Pyrion.TOTEM.get());
        scene.effects().indicateSuccess(sill);
        explain(scene, sill, "Touch the threshold with your totem. Use the same gesture at the forest gate to return.");
        scene.markAsFinished();
    }

    static void refill(SceneBuilder scene, SceneBuildingUtil util) {
        begin(scene, "refill", "Packing Pyrion for a trip");
        var tank = new BlockPos(4, 1, 4);
        place(scene, util, tank, Pyrion.TANK.get().defaultBlockState());
        fill(scene, tank, 4000);
        focus(scene, tank, PonderPalette.BLUE, 68);
        explain(scene, tank, "Use a piece of powered gear on the tank to fill its reservoir.");
        click(scene, tank, SteelGear.DRIVEN_CHEST.get());
        fill(scene, tank, 3000);
        scene.effects().indicateSuccess(tank);
        var flask = new ItemStack(Pyrion.FIELD_FLASK.get());
        var reservoir = new FieldFlask.Reservoir(flask);
        reservoir.fill(new FluidStack(Pyrion.SOURCE.get(), 1000), IFluidHandler.FluidAction.EXECUTE);
        click(scene, tank, Pyrion.FIELD_FLASK.get());
        fill(scene, tank, 2000);
        scene.overlay().showControls(tank.above().getCenter(), Pointing.DOWN, 55).withItem(flask.copy());
        explain(scene, tank, "A clay flask carries 1,000 mB. Sneak and use it on the tank to pour back what is left.");
        var tool = new ItemStack(DrivenTools.PICKAXE.get());
        var hand = tank.east(2);
        scene.overlay().showControls(hand.getCenter(), Pointing.DOWN, 68).withItem(tool.copy());
        scene.overlay().showControls(tank.west(2).getCenter(), Pointing.DOWN, 68).rightClick().withItem(flask.copy());
        explain(scene, hand, "Use the flask in the air with a powered tool in your other hand. The tool fills first.");
        GearCharge.refill(tool, reservoir);
        scene.overlay().showControls(hand.getCenter(), Pointing.DOWN, 42).withItem(tool);
        scene.effects().indicateSuccess(hand);
        scene.idle(44);
        scene.overlay().showControls(hand.getCenter(), Pointing.DOWN, 60).withItem(new ItemStack(SteelGear.DRIVEN_HELMET.get()));
        explain(scene, hand, "With no tool in the other hand, the flask fills your least charged worn armour piece.");
        scene.markAsFinished();
    }
}
