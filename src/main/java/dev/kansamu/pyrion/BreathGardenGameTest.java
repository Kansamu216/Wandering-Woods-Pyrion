package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class BreathGardenGameTest {
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private static final class Diver extends FakePlayer {
        boolean submerged = true;

        Diver(GameTestHelper test, BlockPos pos) {
            super(test.getLevel(), new GameProfile(UUID.randomUUID(), "GardenDiver"));
            setPos(pos.getBottomCenter());
            tickCount = Math.floorMod(-getId(), 5);
            setAirSupply(30);
        }

        @Override public boolean isUnderWater() { return submerged; }
        @Override public boolean isInWaterOrBubble() { return submerged; }

        void swim() { BreathGarden.swim(new PlayerTickEvent.Post(this)); }
    }

    @GameTest(template = "kiln_test")
    public static void forgeOneBranch(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var frame = Pyrion.FORGING_TABLE.get();
        level.setBlockAndUpdate(pos, frame.defaultBlockState());
        frame.setPlacedBy(level, pos, frame.defaultBlockState(), null, ItemStack.EMPTY);
        DriveGameTest.crank(level, pos.west(2));
        var table = (ForgingTable) level.getBlockEntity(pos);
        table.inventory.setItem(0, new ItemStack(Pyrion.STEEL_PLATE.get()));
        table.inventory.setItem(1, new ItemStack(Pyrion.RING_RESIN.get()));
        table.inventory.setItem(2, new ItemStack(Pyrion.TIDE_PEARL.get()));
        var plan = ForgingPlan.find(level, table.inventory);
        test.assertTrue(plan != null && !plan.value().ready(table.inventory), "Missing steel plate was ignored");
        table.inventory.setItem(0, new ItemStack(Pyrion.STEEL_PLATE.get(), 2));
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 249), FluidAction.EXECUTE);
        for (int i = 0; i < 180; i++) ForgingTable.tick(level, pos, table.getBlockState(), table);
        test.assertTrue(table.inventory.getItem(ForgingTable.OUTPUT).isEmpty() && table.data.get(0) == 249,
                "Short fuel produced a branch or consumed fuel");
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 1), FluidAction.EXECUTE);
        for (int i = 0; i < 180; i++) ForgingTable.tick(level, pos, table.getBlockState(), table);
        var result = table.inventory.removeItem(ForgingTable.OUTPUT, 64);
        test.assertTrue(result.is(Pyrion.BREATH_GARDEN.get().asItem()) && result.getCount() == 1
                && table.inventory.isEmpty() && table.data.get(0) == 0, "Wrong branch yield or payment");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void plantAndRecoverInSourceWater(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var garden = Pyrion.BREATH_GARDEN.get();
        var player = new Diver(test, pos.east());
        var stack = new ItemStack(garden);
        var hit = new BlockHitResult(pos.getBottomCenter(), Direction.UP, pos.below(), false);
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        var context = new BlockPlaceContext(level, player, HAND, stack, hit);
        for (var invalid : new net.minecraft.world.level.block.state.BlockState[]{
                Blocks.AIR.defaultBlockState(), Fluids.FLOWING_WATER.getFlowing(5, false).createLegacyBlock(),
                Blocks.SEAGRASS.defaultBlockState()}) {
            level.setBlock(pos, invalid, Block.UPDATE_CLIENTS);
            test.assertTrue(garden.getStateForPlacement(context) == null, "Accepted air, flow or occupied water");
        }
        level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        player.setItemInHand(HAND, stack);
        test.assertTrue(stack.useOn(context).consumesAction(), "Source placement failed");
        var state = level.getBlockState(pos);
        test.assertTrue(state.is(garden) && state.getFluidState().isSourceOfType(Fluids.WATER)
                && !state.getValue(OPEN) && state.getLightEmission(level, pos) > 0, "Missing water or resting light");
        for (var variant : garden.getStateDefinition().getPossibleStates()) {
            var drops = Block.getDrops(variant, level, pos, null);
            boolean fitted = variant.getValue(GardenLift.LIFT);
            test.assertTrue(drops.size() == (fitted ? 2 : 1)
                            && drops.stream().filter(s -> s.is(garden.asItem())).mapToInt(ItemStack::getCount).sum() == 1
                            && drops.stream().filter(s -> s.is(Infusion.DRIFT.plate.get()))
                                    .mapToInt(ItemStack::getCount).sum() == (fitted ? 1 : 0),
                    "Branch must be reusable in either state");
        }
        level.removeBlock(pos, false);
        test.assertTrue(Tidewillow.water(level.getBlockState(pos)), "Harvest lost the water source");
        test.succeed();
    }

    @GameTest(template = "tree_test", timeoutTicks = 120)
    public static void diversShareLightButNotCooldown(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(8, 3, 8));
        var garden = Pyrion.BREATH_GARDEN.get();
        level.setBlockAndUpdate(pos, garden.defaultBlockState());
        level.setBlockAndUpdate(pos.east(2), Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(pos.east(), Blocks.STONE.defaultBlockState());
        var first = new Diver(test, pos.east(2).below());
        var second = new Diver(test, pos.east(2).below());
        first.swim();
        test.assertTrue(first.getAirSupply() == 30, "Breathed through a wall");
        level.setBlockAndUpdate(pos.east(), Blocks.WATER.defaultBlockState());
        second.submerged = false;
        second.swim();
        test.assertTrue(second.getAirSupply() == 30, "Dry player used a branch");
        second.submerged = true;
        first.swim();
        second.swim();
        test.assertTrue(first.getAirSupply() == first.getMaxAirSupply() && second.getAirSupply() == second.getMaxAirSupply()
                && level.getBlockState(pos).getValue(OPEN), "First diver locked out a teammate");
        first.setAirSupply(10);
        test.runAfterDelay(30, () -> {
            first.swim();
            var bud = level.getBlockState(pos);
            test.assertTrue(first.getAirSupply() == 10 && !bud.getValue(OPEN) && bud.getLightEmission(level, pos) > 0,
                    "Closing the bud reset the cooldown or put out the light");
        });
        test.runAfterDelay(81, () -> {
            first.swim();
            test.assertTrue(first.getAirSupply() == first.getMaxAirSupply(), "Personal cooldown never expired");
            test.succeed();
        });
    }

    @GameTest(template = "tree_test", timeoutTicks = 100)
    public static void conchLeadsAroundBendAndStopsAtWall(GameTestHelper test) {
        var level = test.getLevel();
        var start = test.absolutePos(new BlockPos(3, 3, 5));
        var turn = start.east(5);
        var end = turn.south(5);
        var blocked = end.south(3);
        for (var p : BlockPos.betweenClosed(start, turn)) level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
        for (var p : BlockPos.betweenClosed(turn, blocked)) level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
        level.setBlockAndUpdate(end.south(), Blocks.STONE.defaultBlockState());
        for (var pos : new BlockPos[]{start, turn, end, blocked}) {
            level.setBlockAndUpdate(pos, Pyrion.BREATH_GARDEN.get().defaultBlockState());
        }
        var caller = new Diver(test, start);
        caller.setAirSupply(caller.getMaxAirSupply());
        caller.setYRot(-90);
        var conch = Pyrion.TIDE_CONCH.get();
        caller.setItemInHand(HAND, new ItemStack(conch));
        conch.use(level, caller, HAND);
        test.assertTrue(caller.hasEffect(MobEffects.DOLPHINS_GRACE) && caller.getCooldowns().isOnCooldown(conch)
                && level.getBlockState(start).getValue(OPEN) && !level.getBlockState(turn).getValue(OPEN),
                "Conch lost its swim call or lit the whole path at once");
        test.runAfterDelay(15, () -> {
            caller.swim();
            test.assertTrue(level.getBlockState(turn).getValue(OPEN) && !level.getBlockState(end).getValue(OPEN),
                    "Missed the first step");
        });
        test.runAfterDelay(30, () -> {
            caller.swim();
            test.assertTrue(!level.getBlockState(start).getValue(OPEN) && level.getBlockState(end).getValue(OPEN),
                    "Path did not turn or first light did not fade");
        });
        test.runAfterDelay(45, () -> {
            caller.swim();
            test.assertFalse(level.getBlockState(blocked).getValue(OPEN), "Call passed through a wall");
            test.succeed();
        });
    }

    @GameTest(template = "tree_test", timeoutTicks = 70)
    public static void conchFollowsFacingAtUnevenFork(GameTestHelper test) {
        var level = test.getLevel();
        var start = test.absolutePos(new BlockPos(5, 3, 5));
        var behind = start.west(2);
        var ahead = start.east(6);
        for (var p : BlockPos.betweenClosed(behind, ahead)) level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
        for (var p : java.util.List.of(behind, start, ahead)) {
            level.setBlockAndUpdate(p, Pyrion.BREATH_GARDEN.get().defaultBlockState());
        }
        var caller = new Diver(test, start.west());
        caller.setAirSupply(caller.getMaxAirSupply());
        caller.setYRot(-90);
        BreathGarden.guide(level, caller);
        test.assertTrue(level.getBlockState(start).getValue(OPEN) && !level.getBlockState(behind).getValue(OPEN),
                "Equidistant first branch ignored the caller's bearing");
        test.runAfterDelay(15, () -> {
            caller.swim();
            test.assertTrue(level.getBlockState(ahead).getValue(OPEN) && !level.getBlockState(behind).getValue(OPEN),
                    "Conch turned back toward a nearer branch behind the caller");
        });
        test.runAfterDelay(30, () -> {
            caller.swim();
            test.assertFalse(level.getBlockState(behind).getValue(OPEN), "Conch doubled back at the route end");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void conchSkimsSubmergedLedge(GameTestHelper test) {
        var level = test.getLevel();
        var start = test.absolutePos(new BlockPos(1, 2, 2));
        var end = start.east(2);
        for (var pos : BlockPos.betweenClosed(start.above(), end.above())) {
            level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        }
        level.setBlockAndUpdate(start.east(), Blocks.STONE.defaultBlockState());
        for (var pos : java.util.List.of(start, end)) {
            level.setBlockAndUpdate(pos, Pyrion.BREATH_GARDEN.get().defaultBlockState());
        }
        var caller = new Diver(test, start);
        caller.setAirSupply(caller.getMaxAirSupply());
        BreathGarden.guide(level, caller);
        test.runAfterDelay(16, () -> {
            caller.swim();
            test.assertTrue(level.getBlockState(end).getValue(OPEN), "Submerged ledge broke the route");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void gardenRespectsArenaDimension(GameTestHelper test) {
        for (var site : LossaTrials.SITES) {
            test.assertTrue(BreathGarden.inArena(GroveTravel.WOODS, site.center)
                    && !BreathGarden.inArena(Level.OVERWORLD, site.center), "Wrong arena boundary at " + site);
        }
        test.succeed();
    }
}
