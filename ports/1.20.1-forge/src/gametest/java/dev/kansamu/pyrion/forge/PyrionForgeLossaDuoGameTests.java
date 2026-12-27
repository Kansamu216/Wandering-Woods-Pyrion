package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.combat.LossaDuoEncounter;
import dev.kansamu.pyrion.forge.entity.LossaGuardianEntity;
import dev.kansamu.pyrion.forge.entity.LossaMarlinEntity;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Runtime checks for the Forge Lossa two-body recovery contract. */
@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeLossaDuoGameTests {
    private PyrionForgeLossaDuoGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_lossa_duo", timeoutTicks = 80)
    public static void partnerLocksAndEnragesWhenTheOtherReachesLastHealth(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos center = test.absolutePos(new BlockPos(2, 2, 2));
        LossaMarlinEntity marlin = spawn(test, level, PyrionForgeEntityRegistries.LOSSA_MARLIN.create(level), center);
        LossaGuardianEntity guardian = spawn(test, level, PyrionForgeEntityRegistries.LOSSA_GUARDIAN.create(level), center);
        Player player = test.makeMockPlayer();
        player.setPos(center.getCenter().add(3, 0, 0));
        marlin.setTarget(player);
        guardian.setTarget(player);

        LossaDuoEncounter.tick(marlin);
        test.assertTrue(marlin.duoPartner() != null, "marlin did not bind to the guardian");
        test.assertTrue(guardian.duoPartner() != null, "guardian did not bind to the marlin");

        marlin.setHealth(300.0F);
        marlin.tick();
        marlin.setHealth(10.0F);
        test.assertTrue(marlin.hurt(level.damageSources().playerAttack(player), 20.0F),
                "the paired marlin did not accept the final damage window");
        test.assertTrue(marlin.getHealth() == 1.0F,
                "the paired marlin was not held at one health");
        test.assertTrue(marlin.duoDown(),
                "the paired marlin did not enter its recovery state");
        test.assertTrue(guardian.combatController().enraged(),
                "the surviving guardian did not enter duo enrage");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_lossa_duo", timeoutTicks = 40)
    public static void duoStateSurvivesEntityNbtRoundTrip(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos center = test.absolutePos(new BlockPos(2, 2, 2));
        LossaMarlinEntity marlin = spawn(test, level, PyrionForgeEntityRegistries.LOSSA_MARLIN.create(level), center);
        LossaGuardianEntity guardian = spawn(test, level, PyrionForgeEntityRegistries.LOSSA_GUARDIAN.create(level), center);
        LossaDuoEncounter.tick(marlin);
        marlin.setDuoDown(true);
        marlin.setDuoDeadline(level.getGameTime() + 120L);

        CompoundTag saved = new CompoundTag();
        marlin.addAdditionalSaveData(saved);
        LossaMarlinEntity loaded = PyrionForgeEntityRegistries.LOSSA_MARLIN.create(level);
        test.assertTrue(loaded != null, "marlin could not be reconstructed");
        loaded.readAdditionalSaveData(saved);
        test.assertTrue(loaded.duoPartner().equals(guardian.getUUID()),
                "duo partner UUID was lost during NBT save");
        test.assertTrue(loaded.duoDown(), "duo down state was lost during NBT save");
        test.assertTrue(loaded.duoDeadline() == marlin.duoDeadline(),
                "duo recovery deadline was lost during NBT save");
        test.succeed();
    }

    private static <T extends PyrionBossEntity> T spawn(
            GameTestHelper test, ServerLevel level, T boss, BlockPos center) {
        test.assertTrue(boss != null, "Lossa boss could not be constructed");
        boss.setPos(center.getCenter().add(0, 1, 0));
        boss.setArena(center, 12, center.getY() - 4, center.getY() + 12);
        level.addFreshEntity(boss);
        return boss;
    }
}
