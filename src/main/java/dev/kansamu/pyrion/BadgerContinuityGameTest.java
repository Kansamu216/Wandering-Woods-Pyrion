package dev.kansamu.pyrion;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class BadgerContinuityGameTest {
    @GameTest(template = "root_walk_test")
    public static void firstBiteWinsUntilExpiry(GameTestHelper test) {
        var level = test.getLevel();
        var animal = WoodlandFauna.BADGER.get().create(level);
        var first = test.makeMockPlayer(GameType.SURVIVAL);
        var second = test.makeMockPlayer(GameType.SURVIVAL);
        var main = InteractionHand.MAIN_HAND;
        var off = InteractionHand.OFF_HAND;
        first.setItemInHand(main, new ItemStack(Pyrion.LANTERN_BED.get(), 2));
        second.setItemInHand(off, new ItemStack(Pyrion.LANTERN_BED.get(), 2));
        animal.setHealth(animal.getMaxHealth() - 6);
        test.assertTrue(animal.interact(first, main).consumesAction()
                && !animal.interact(second, off).consumesAction() && !animal.interact(first, main).consumesAction()
                && first.getItemInHand(main).getCount() == 1 && second.getItemInHand(off).getCount() == 2
                && animal.getHealth() == animal.getMaxHealth() - 4 && animal.trusts(first) && !animal.trusts(second),
                "Same-tick offers consumed more than one meal or reassigned trust");
        var saved = animal.saveWithoutId(new CompoundTag());
        saved.putLong("FedUntil", level.getGameTime() + 1);
        animal.load(saved);
        test.assertTrue(animal.trusts(first) && !animal.interact(second, off).consumesAction(),
                "Last tick of satiety was lost");
        saved.putLong("FedUntil", level.getGameTime());
        animal.load(saved);
        test.assertTrue(animal.interact(second, off).consumesAction() && second.getItemInHand(off).getCount() == 1
                && animal.trusts(second) && !animal.trusts(first), "Next meal did not switch feeders");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void interruptedBiteStaysInterrupted(GameTestHelper test) {
        var level = test.getLevel();
        var animal = WoodlandFauna.BADGER.get().create(level);
        var feeder = test.makeMockPlayer(GameType.SURVIVAL);
        var visitor = test.makeMockPlayer(GameType.SURVIVAL);
        var hand = InteractionHand.MAIN_HAND;
        feeder.setItemInHand(hand, new ItemStack(Pyrion.LANTERN_BED.get()));
        visitor.setItemInHand(hand, new ItemStack(Pyrion.LANTERN_BED.get()));
        animal.hurtTime = 5;
        test.assertTrue(!animal.interact(feeder, hand).consumesAction() && !feeder.getItemInHand(hand).isEmpty(),
                "A startled badger accepted food");
        animal.hurtTime = 0;
        animal.setTarget(visitor);
        test.assertTrue(!animal.interact(feeder, hand).consumesAction() && !feeder.getItemInHand(hand).isEmpty(),
                "Combat allowed a meal");
        animal.setTarget(null);
        animal.interact(feeder, hand);
        var saved = animal.saveWithoutId(new CompoundTag());
        long end = level.getGameTime() + 1600 - 12;
        saved.putLong("FedUntil", end);
        var restored = WoodlandFauna.BADGER.get().create(level);
        restored.load(saved);
        test.assertTrue(restored.mealPose(0) == 1 && restored.chew(0) > 0 && restored.trusts(feeder),
                "Mid-bite reload dropped or restarted the pose");
        restored.setLastHurtByMob(visitor);
        test.assertTrue(restored.chew(.5f) == 0 && !restored.trusts(feeder), "Bystander attack did not interrupt");
        var interrupted = restored.saveWithoutId(new CompoundTag());
        animal.load(interrupted);
        test.assertTrue(interrupted.getLong("FedUntil") == end && animal.chew(.5f) == 0
                && !animal.trusts(feeder) && !animal.interact(visitor, hand).consumesAction()
                && visitor.getItemInHand(hand).getCount() == 1, "Reload revived trust, chewing or appetite");
        test.succeed();
    }
}
