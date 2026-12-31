package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class DoeGuidanceSurvey {
    @GameTest(template = "root_walk_test")
    public static void doeKeepsGuidingBetweenPulses(GameTestHelper test) {
        var woods = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        test.assertTrue(woods != null, "Missing Wandering Woods dimension");
        var doe = WoodlandFauna.DOE.get().create(woods);
        var feeder = new FakePlayer(woods, new GameProfile(UUID.randomUUID(), "DoeFeeder"));
        var hand = InteractionHand.OFF_HAND;
        var site = Vec3.atCenterOf(CrownStone.SITE);
        doe.setPos(site.add(12, 4, -16));
        feeder.setPos(doe.position().add(2, 0, 0));
        feeder.setItemInHand(hand, new ItemStack(Items.GLOW_BERRIES));
        test.assertTrue(!doe.interact(feeder, hand).consumesAction() && feeder.getItemInHand(hand).getCount() == 1,
                "Glow berries started guidance or were consumed");
        feeder.setItemInHand(hand, new ItemStack(Items.SWEET_BERRIES, 2));
        test.assertTrue(doe.interact(feeder, hand).consumesAction() && feeder.getItemInHand(hand).getCount() == 1,
                "Guidance must consume exactly one sweet berry from the feeding hand");
        assertLooksAtStone(test, doe);

        // Simulate TemptGoal writing the feeder's position before the mob's AI step.
        doe.getLookControl().setLookAt(feeder);
        doe.customServerAiStep();
        doe.getLookControl().tick();
        assertLooksAtStone(test, doe);

        var saved = doe.saveWithoutId(new CompoundTag());
        var restored = WoodlandFauna.DOE.get().create(woods);
        restored.load(saved);
        test.assertTrue(!restored.interact(feeder, hand).consumesAction() && feeder.getItemInHand(hand).getCount() == 1,
                "Reload allowed a second feeding during guidance");
        for (int tick = 1; tick < 119; tick++) restored.customServerAiStep();
        test.assertTrue(!restored.interact(feeder, hand).consumesAction() && feeder.getItemInHand(hand).getCount() == 1,
                "Reload shortened the feeding cooldown");
        restored.customServerAiStep();
        test.assertTrue(restored.interact(feeder, hand).consumesAction() && feeder.getItemInHand(hand).isEmpty(),
                "Doe did not accept a berry after the original cooldown elapsed");
        test.succeed();
    }

    private static void assertLooksAtStone(GameTestHelper test, ForestGrazer doe) {
        var look = doe.getLookControl();
        var wanted = new Vec3(look.getWantedX() - doe.getX(), 0, look.getWantedZ() - doe.getZ());
        var toStone = Vec3.atCenterOf(CrownStone.SITE).subtract(doe.position()).multiply(1, 0, 1);
        test.assertTrue(look.isLookingAtTarget() && wanted.normalize().dot(toStone.normalize()) > .999,
                "Doe lost the direction of the crown stone");
    }

}
