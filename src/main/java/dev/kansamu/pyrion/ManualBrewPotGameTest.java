package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ManualBrewPotGameTest {
    private static void pour(GameTestHelper test, Player player, BlockPos pos) {
        var level = test.getLevel();
        var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        var result = level.getBlockState(pos).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
        test.assertTrue(result.consumesAction(), "Pour fell through to vanilla item use");
    }

    @GameTest(template = "kiln_test")
    public static void fullPackWaterReturnsAndOverflow(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var state = Pyrion.BREW_POT.get().defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        level.setBlockAndUpdate(pos.east(), state);
        var partial = (Apothecary.Contents) level.getBlockEntity(pos);
        var full = (Apothecary.Contents) level.getBlockEntity(pos.east());
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var inventory = player.getInventory();
        var bottle = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        inventory.setItem(0, bottle.copy());
        inventory.setItem(1, new ItemStack(Items.WATER_BUCKET));
        inventory.setItem(2, bottle.copy());
        for (int i = 3; i < inventory.items.size(); i++) inventory.setItem(i, new ItemStack(Items.DIRT, 64));

        inventory.selected = 0;
        pour(test, player, pos);
        test.assertTrue(partial.water == Apothecary.WATER && player.getMainHandItem().is(Items.GLASS_BOTTLE),
                "One dose should return the glass bottle in hand");
        inventory.selected = 1;
        pour(test, player, pos);
        pour(test, player, pos);
        test.assertTrue(partial.water == Apothecary.WATER && player.getMainHandItem().is(Items.WATER_BUCKET),
                "A partial pot spent a bucket");
        pour(test, player, pos.east());
        test.assertTrue(full.water == Apothecary.BUCKET_WATER && player.getMainHandItem().is(Items.BUCKET),
                "An empty pot should return the bucket in hand");
        full.loadWithComponents(full.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        inventory.selected = 2;
        pour(test, player, pos.east());
        test.assertTrue(full.water == Apothecary.BUCKET_WATER && ItemStack.matches(player.getMainHandItem(), bottle)
                && inventory.countItem(Items.BUCKET) == 1 && inventory.countItem(Items.GLASS_BOTTLE) == 1,
                "Reloaded full pot changed the bottle or duplicated a container");
        test.succeed();
    }
}
