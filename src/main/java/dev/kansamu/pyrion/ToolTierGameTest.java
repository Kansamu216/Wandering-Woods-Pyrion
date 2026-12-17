package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ToolTierGameTest {
    @GameTest(template = "kiln_test")
    public static void diamondHarvestSurvivesDepletion(GameTestHelper test) {
        var player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "TierTest"));
        player.setPos(test.absolutePos(new BlockPos(2, 2, 1)).getBottomCenter());
        test.assertTrue(player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "Expected survival mode");
        harvestBoth(test, player, new ItemStack(SteelGear.PICKAXE.get()), "Steel");

        var driven = new ItemStack(DrivenTools.PICKAXE.get());
        var flask = new FieldFlask.Reservoir(new ItemStack(Pyrion.FIELD_FLASK.get()));
        flask.fill(new FluidStack(Pyrion.SOURCE.get(), 10), FluidAction.EXECUTE);
        GearCharge.refill(driven, flask);
        test.assertTrue(GearCharge.stored(driven) == 10, "Driven pickaxe did not refill");
        harvestBoth(test, player, driven, "Charged");
        test.assertTrue(GearCharge.stored(driven) == 0, "Two boosted harvests should empty 10 mB");
        harvestBoth(test, player, driven, "Depleted");
        test.succeed();
    }

    private static void harvestBoth(GameTestHelper test, FakePlayer player, ItemStack pickaxe, String mode) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 3));
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        boolean charged = DrivenTools.ready(pickaxe);
        for (var block : List.of(Blocks.OBSIDIAN, Blocks.ANCIENT_DEBRIS)) {
            test.assertTrue(DrivenTools.ready(pickaxe) == charged, mode + " charge changed before mining " + block);
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            test.assertTrue(pickaxe.isCorrectToolForDrops(level.getBlockState(pos)), mode + " cannot harvest " + block);
            test.assertTrue(player.gameMode.destroyBlock(pos) && level.isEmptyBlock(pos), mode + " failed to break " + block);
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos));
            test.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(block.asItem())
                    && drops.getFirst().getItem().getCount() == 1, mode + " expected one drop of " + block);
            drops.getFirst().discard();
        }
    }
}
