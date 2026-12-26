package dev.kansamu.pyrion;

import dev.kansamu.boss.Cue;
import dev.kansamu.pyrion.BossBalance.Hit;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaDamageSurvey {
    private static final String BATCH = "pyrion_lossa_damage";
    private static final BlockPos CENTER = new BlockPos(2, 2, 2);

    @GameTest(template = "kiln_test", batch = BATCH)
    public static void swell(GameTestHelper test) {
        measure(test, "SWELL", Move.PAS, LossaDance.SWELL, LossaDance.SWELL, 20, 20);
    }

    @GameTest(template = "kiln_test", batch = BATCH)
    public static void returnWave(GameTestHelper test) {
        measure(test, "RETURN", Move.REPRISE, LossaDance.RETURN, LossaDance.RETURN, 20, 20);
    }

    @GameTest(template = "kiln_test", batch = BATCH)
    public static void cut(GameTestHelper test) {
        measure(test, "CUT", Move.PAS, LossaDance.CUT, LossaDance.CUT, 20, 20);
    }

    @GameTest(template = "kiln_test", batch = BATCH)
    public static void turn(GameTestHelper test) {
        measure(test, "TURN", Move.PAS, LossaDance.TURN, LossaDance.TURN_AGAIN, 20, 20);
    }

    @GameTest(template = "kiln_test", batch = BATCH)
    public static void tailSweep(GameTestHelper test) {
        measure(test, "TAIL_SWEEP", Move.TAIL_SWEEP, LossaDuet.TAIL, LossaDuet.TAIL, 20, 20);
    }

    @GameTest(template = "kiln_test", batch = BATCH)
    public static void waterBlades(GameTestHelper test) {
        measure(test, "WATER_BLADES", Move.WATER_BLADES, LossaDuet.bladeCue(0), LossaDuet.bladeCue(1), 20, 20);
    }

    private static Player diver(GameTestHelper test) {
        test.assertTrue(test.getLevel().getDifficulty() == Difficulty.NORMAL, "Expected NORMAL difficulty");
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(test.absolutePos(CENTER).getBottomCenter());
        player.setNoGravity(true);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(SteelGear.HELMET.get()));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(SteelGear.CHEST.get()));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(SteelGear.LEGS.get()));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(SteelGear.BOOTS.get()));
        // The mock player is outside the level tick list. Apply equipment modifiers before contact.
        player.tick();
        for (var piece : player.getArmorSlots()) {
            test.assertTrue(!piece.isEmpty() && !piece.isEnchanted(), "Expected plain steel armor");
        }
        test.assertTrue(player.getArmorValue() == 18 && player.getHealth() == 20 && player.getMaxHealth() == 20
                && player.getAbsorptionAmount() == 0 && !player.isBlocking() && !player.getAbilities().invulnerable,
                "Invalid diver armor=" + player.getArmorValue() + " hp=" + player.getHealth());
        return player;
    }

    private static LossaGuardian marlin(GameTestHelper test, int slot, Move move) {
        var boss = LossaTrials.MARLIN.type().create(test.getLevel());
        boss.setUUID(LossaTrials.MARLIN.guardianId(slot));
        boss.anchor(test.absolutePos(CENTER));
        boss.configureDuo(true);
        boss.setPos(boss.center.getCenter().add(0, 0, slot == 0 ? 2 : -2));
        boss.begin(move);
        return boss;
    }

    private static float contact(LossaGuardian boss, Player player, Cue cue) {
        float before = player.getHealth();
        if (boss.move() == Move.TAIL_SWEEP) {
            boss.resolveContact(player, boss.damageSources().mobAttack(boss), cue, Hit.HEAVY);
        } else {
            var source = new LossaDuet.BladeDamage(boss, boss.position());
            boss.resolveContact(player, source, cue, boss.move() == Move.WATER_BLADES ? Hit.NORMAL : Hit.UNBLOCKABLE);
        }
        return before - player.getHealth();
    }

    private static void measure(GameTestHelper test, String name, Move move, Cue first, Cue second,
                                float minimum, float maximum) {
        var player = diver(test);
        var boss = marlin(test, 0, move);
        float loss = contact(boss, player, first);
        // A repeated pulse needs a fresh cast. Keep the authored spacing within a turn or volley.
        int delay = first == second ? 20 : second.impact() - first.impact();
        test.runAfterDelay(delay, () -> {
            for (int i = 0; i < delay; i++) player.baseTick();
            if (first == second) boss.begin(move);
            float nextLoss = contact(boss, player, second);
            float total = loss + nextLoss;
            String result = "LOSSA_DAMAGE " + name + " first=" + loss + " second=" + nextLoss
                    + " total=" + total + " hp=" + player.getHealth() + " gap=" + delay;
            System.out.println(result);
            test.assertTrue(loss >= 10 && loss < 15 && nextLoss > 0 && total >= minimum && total <= maximum, result);
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", batch = BATCH)
    public static void sharedContactSpacing(GameTestHelper test) {
        var lead = marlin(test, 0, Move.TAIL_SWEEP);
        var partner = marlin(test, 1, Move.WATER_BLADES);
        var atEight = diver(test);
        var atSeven = diver(test);
        // Stagger the openers so both players meet the same blade on the same world tick.
        test.assertTrue(contact(lead, atEight, LossaDuet.TAIL) > 0, "Missing first sweep");
        test.runAfterDelay(1, () ->
                test.assertTrue(contact(lead, atSeven, LossaDuet.TAIL) > 0, "Missing staggered sweep"));
        test.runAfterDelay(8, () -> {
            // Only companion lookup needs the fixed trial UUID in the level.
            test.assertTrue(test.getLevel().addFreshEntity(lead), "Cannot register MARLIN lead");
            try {
                test.assertTrue(LossaTrials.companion(test.getLevel(), partner) == lead, "Missing shared lead");
                // Isolate the duet window from vanilla's longer hurt cooldown.
                atSeven.invulnerableTime = 0;
                atEight.invulnerableTime = 0;
                float blocked = contact(partner, atSeven, LossaDuet.bladeCue(0));
                float landed = contact(partner, atEight, LossaDuet.bladeCue(0));
                String result = "LOSSA_DAMAGE spacing t7=" + blocked + " t8=" + landed;
                System.out.println(result);
                test.assertTrue(blocked == 0 && landed > 0, result);
            } finally {
                lead.discard();
            }
            test.succeed();
        });
    }
}
