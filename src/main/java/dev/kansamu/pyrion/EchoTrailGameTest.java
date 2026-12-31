package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class EchoTrailGameTest {
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private static FakePlayer miner(GameTestHelper test, BlockPos pos) {
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "EchoMiner"));
        player.setPos(pos.north(2).getBottomCenter());
        return player;
    }

    private static ItemStack pick(FakePlayer player, int fuel, boolean amplified) {
        var tool = new ItemStack(DrivenTools.PICKAXE.get());
        if (amplified) tool = GearModule.with(tool, new ItemStack(InlayCore.AMPLIFY.get()));
        var flask = new FieldFlask.Reservoir(new ItemStack(Pyrion.FIELD_FLASK.get()));
        flask.fill(new FluidStack(Pyrion.SOURCE.get(), fuel), FluidAction.EXECUTE);
        GearCharge.refill(tool, flask);
        player.setItemInHand(HAND, tool);
        return tool;
    }

    private static InteractionResult useOn(FakePlayer player, BlockPos pos) {
        var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        return player.getMainHandItem().getItem().useOn(new UseOnContext(player, HAND, hit));
    }

    private static void openDew(GameTestHelper test, FakePlayer player, BlockPos pos) {
        player.setItemInHand(HAND, new ItemStack(Infusion.ECHO.vial.get()));
        test.assertTrue(useOn(player, pos) == InteractionResult.CONSUME && player.getMainHandItem().is(Pyrion.VIAL.get()),
                "A successful echo search must return the vial");
    }

    @GameTest(template = "tree_test")
    public static void dewRequiresAFindAndLastsOneMinute(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(9, 8, 9));
        var player = miner(test, pos);
        var now = level.getGameTime();
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        var dew = Infusion.ECHO.vial.get();
        player.setItemInHand(HAND, new ItemStack(dew));
        test.assertTrue(useOn(player, pos) == InteractionResult.FAIL && player.getMainHandItem().is(dew)
                && !player.getCooldowns().isOnCooldown(dew) && !SampleVial.echoActive(player, now),
                "An empty search spent dew or activated the trail");
        level.setBlockAndUpdate(pos.east(8), Pyrion.RING_ORE.get().defaultBlockState());
        openDew(test, player, pos);
        test.assertTrue(player.getCooldowns().isOnCooldown(dew) && SampleVial.echoActive(player, now + 1199)
                && !SampleVial.echoActive(player, now + 1200), "Wrong cooldown or trail expiry");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void trailOnlyChargesForMatchingOreAfterMining(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(9, 8, 9));
        var player = miner(test, pos);
        var ore = Pyrion.ORE.get().defaultBlockState();
        level.setBlockAndUpdate(pos, ore);
        level.setBlockAndUpdate(pos.east(), Pyrion.RICH.get().defaultBlockState());
        level.setBlockAndUpdate(pos.west(), Pyrion.RING_ORE.get().defaultBlockState());
        level.setBlockAndUpdate(pos.offset(8, 0, 1), ore);
        openDew(test, player, pos);
        var tool = pick(player, 35, true);
        player.getDigSpeed(ore, pos);
        test.assertTrue(GearCharge.stored(tool) == 35 && !SpellPage.followOre(level, player, pos, ore),
                "Preview or intact ore triggered a trail");
        test.assertTrue(player.gameMode.destroyBlock(pos) && GearCharge.stored(tool) == 30,
                "Wrong ore type or a target beyond eight blocks cost extra fuel");
        level.setBlockAndUpdate(pos, ore);
        level.setBlockAndUpdate(pos.east(8), ore);
        test.assertTrue(player.gameMode.destroyBlock(pos) && GearCharge.stored(tool) == 0
                && level.getBlockState(pos.east(8)).is(ore.getBlock()) && tool.getDamageValue() == 2,
                "Matching ore must cost 5 + 25 mB without breaking the target");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void trailBelongsToMinerAndRespectsDriveLimits(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(9, 8, 9));
        var player = miner(test, pos);
        var other = miner(test, pos);
        var ore = Pyrion.RING_ORE.get().defaultBlockState();
        level.setBlockAndUpdate(pos, ore);
        level.setBlockAndUpdate(pos.above(), ore);
        openDew(test, player, pos);
        var tool = pick(other, 60, true);
        test.assertTrue(other.gameMode.destroyBlock(pos) && GearCharge.stored(tool) == 55, "Another miner inherited echo");
        other.setShiftKeyDown(true);
        test.assertTrue(useOn(other, pos.above()) == InteractionResult.CONSUME && GearCharge.stored(tool) == 30
                && other.getCooldowns().isOnCooldown(tool.getItem()), "Manual pick search changed");
        level.setBlockAndUpdate(pos, ore);
        tool = pick(player, 30, false);
        test.assertTrue(player.gameMode.destroyBlock(pos) && GearCharge.stored(tool) == 25, "Plain pick activated echo");
        level.setBlockAndUpdate(pos, ore);
        tool = pick(player, 29, true);
        player.setShiftKeyDown(true);
        test.assertTrue(player.gameMode.destroyBlock(pos) && GearCharge.stored(tool) == 29, "Sneaking used fuel");
        level.setBlockAndUpdate(pos, ore);
        player.setShiftKeyDown(false);
        test.assertTrue(player.gameMode.destroyBlock(pos) && GearCharge.stored(tool) == 24, "Underfunded trail charged extra");
        test.succeed();
    }
}
