package dev.kansamu.pyrion;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class BadgerFeedingGameTest {
    @GameTest(template = "root_walk_test")
    public static void mealBelongsToOneFeeder(GameTestHelper test) {
        var level = test.getLevel();
        var animal = WoodlandFauna.BADGER.get().create(level);
        var feeder = test.makeMockPlayer(GameType.SURVIVAL);
        var visitor = test.makeMockPlayer(GameType.SURVIVAL);
        var hand = InteractionHand.OFF_HAND;
        animal.setHealth(animal.getMaxHealth() - 4);
        feeder.setItemInHand(hand, new ItemStack(Items.BROWN_MUSHROOM));
        test.assertTrue(!animal.interact(feeder, hand).consumesAction() && !feeder.getItemInHand(hand).isEmpty(),
                "An unrelated mushroom was accepted");
        feeder.setItemInHand(hand, new ItemStack(Pyrion.LANTERN_BED.get(), 2));
        visitor.setItemInHand(hand, new ItemStack(Pyrion.LANTERN_BED.get()));
        test.assertTrue(animal.interact(feeder, hand).consumesAction() && feeder.getItemInHand(hand).getCount() == 1
                && animal.getHealth() == animal.getMaxHealth() - 2 && animal.chew(.5f) > 0, "No single meal response");
        test.assertTrue(animal.trusts(feeder) && !animal.trusts(visitor), "Trust leaked to a bystander");
        var saved = animal.saveWithoutId(new CompoundTag());
        var restored = WoodlandFauna.BADGER.get().create(level);
        restored.load(saved);
        test.assertTrue(restored.trusts(feeder) && !restored.interact(visitor, hand).consumesAction()
                && visitor.getItemInHand(hand).getCount() == 1 && restored.getHealth() == animal.getHealth(),
                "Reload reset the meal or allowed a second player to feed");
        restored.setLastHurtByMob(feeder);
        test.assertTrue(!restored.trusts(feeder) && !restored.interact(feeder, hand).consumesAction(),
                "Attack failed to break trust or bypassed satiety");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void trustExpiresWithoutTakingCreativeItems(GameTestHelper test) {
        var level = test.getLevel();
        var animal = WoodlandFauna.BADGER.get().create(level);
        var player = test.makeMockPlayer(GameType.CREATIVE);
        GameType.CREATIVE.updatePlayerAbilities(player.getAbilities());
        var hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, new ItemStack(Pyrion.LANTERN_BED.get()));
        animal.interact(player, hand);
        var saved = animal.saveWithoutId(new CompoundTag());
        test.assertTrue(animal.trusts(player) && !player.getItemInHand(hand).isEmpty()
                && saved.getLong("FedUntil") == level.getGameTime() + 1600, "Creative meal changed stack or duration");
        saved.putLong("FedUntil", level.getGameTime());
        animal.load(saved);
        test.assertTrue(!animal.trusts(player) && animal.interact(player, hand).consumesAction(),
                "Expired meal blocked feeding");
        test.succeed();
    }
}
