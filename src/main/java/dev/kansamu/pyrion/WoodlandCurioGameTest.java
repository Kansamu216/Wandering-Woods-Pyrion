package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WoodlandCurioGameTest {
    private static void equip(Player player, String slot, ItemStack stack) {
        var slots = CuriosApi.getCuriosInventory(player).orElseThrow().getStacksHandler(slot).orElseThrow().getStacks();
        if (!slots.isItemValid(0, stack)) throw new AssertionError("Invalid " + slot + " item " + stack);
        slots.setStackInSlot(0, stack);
        // Mock players are outside the level tick loop. Curios reconciles equipment after that tick.
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(player));
    }

    @GameTest(template = "kiln_test")
    public static void gemHarvestAndRescue(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        player.setPos(pos.east().getBottomCenter());
        equip(player, "necklace", new ItemStack(GemCurios.JADE.get()));
        level.setBlockAndUpdate(pos.below(), Blocks.FARMLAND.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        var seeds = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Items.CARROT, 3));
        var carrot = (CropBlock) Blocks.CARROTS;
        for (int age : new int[]{0, carrot.getMaxAge()}) {
            NeoForge.EVENT_BUS.post(new BlockDropsEvent(level, pos, carrot.getStateForAge(age), null,
                    new java.util.ArrayList<>(List.of(seeds)), player, ItemStack.EMPTY));
            test.assertTrue(seeds.getItem().getCount() == (age == 0 ? 3 : 2)
                    && (age == 0 ? level.isEmptyBlock(pos) : level.getBlockState(pos).equals(carrot.getStateForAge(0))),
                    "Wrong replant or seed charge at age " + age);
        }
        equip(player, "necklace", new ItemStack(GemCurios.ICE.get()));
        player.setHealth(8);
        player.hurt(player.damageSources().generic(), 9);
        test.assertTrue(player.getHealth() == 2 && player.getCooldowns().isOnCooldown(GemCurios.ICE.get()),
                "Ice pendant did not leave exactly one heart");
        equip(player, "necklace", new ItemStack(GemCurios.JADE.get()));
        equip(player, "necklace", new ItemStack(GemCurios.ICE.get()));
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().generic(), 3);
        test.assertTrue(!player.isAlive(), "Re-equipping the pendant bypassed its cooldown");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void gemJumpAndStrike(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(test.absolutePos(new BlockPos(2, 3, 2)).getCenter());
        player.setOnGround(false);
        test.assertFalse(GemCurios.jump(player), "Jump accepted without belt");
        equip(player, "belt", new ItemStack(GemCurios.FEATHER.get()));
        test.assertTrue(GemCurios.jump(player) && player.getDeltaMovement().y > 0 && !GemCurios.jump(player),
                "Expected one jump while airborne");
        player.setOnGround(true);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        test.assertFalse(GemCurios.jump(player), "Air jump accepted on the ground");
        player.setOnGround(false);
        test.assertTrue(GemCurios.jump(player), "Landing did not restore the extra jump");
        equip(player, "bracelet", new ItemStack(GemCurios.GARNET.get()));
        var victim = test.spawn(EntityType.COW, new BlockPos(3, 2, 2));
        for (boolean critical : new boolean[]{false, true}) {
            victim.invulnerableTime = 0;
            NeoForge.EVENT_BUS.post(new CriticalHitEvent(player, victim, 1.5f, critical));
            victim.hurt(player.damageSources().playerAttack(player), 1);
            test.assertTrue(victim.isOnFire() == critical, "Garnet bracer ignored critical hit status");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void tideBraceletRestoresUnderwaterSpeed(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        player.setPos(pos.getBottomCenter());
        var stone = Blocks.STONE.defaultBlockState();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        player.setOnGround(true);
        float land = player.getDigSpeed(stone, pos);
        test.getLevel().setBlockAndUpdate(pos.above(), Blocks.WATER.defaultBlockState());
        player.baseTick();
        player.setOnGround(false);
        test.assertTrue(player.getDigSpeed(stone, pos) < land, "Missing underwater penalty");
        equip(player, "bracelet", new ItemStack(GemCurios.TIDE.get()));
        test.assertTrue(Math.abs(player.getDigSpeed(stone, pos) - land) < 1e-4, "Underwater penalty remained");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void changingPendants(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        double fall = player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        equip(player, "necklace", new ItemStack(Pyrion.WIND_PENDANT.get()));
        test.assertTrue(player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE) == fall + 5
                && player.getAttributeValue(Attributes.MOVEMENT_SPEED) > speed, "Missing travel modifiers");
        var pendant = Pyrion.ANTLER_PENDANT.get();
        equip(player, "necklace", new ItemStack(pendant));
        test.assertTrue(player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE) == fall
                && player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "Travel modifiers survived replacement");
        player.setHealth(10);
        player.hurt(player.damageSources().generic(), 2);
        test.assertTrue(player.getAbsorptionAmount() == 8 && player.hasEffect(MobEffects.REGENERATION)
                && player.getCooldowns().isOnCooldown(pendant), "Missing antler rescue at 40% health");
        player.removeAllEffects();
        equip(player, "necklace", new ItemStack(Pyrion.WIND_PENDANT.get()));
        equip(player, "necklace", new ItemStack(pendant));
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().generic(), 1);
        test.assertTrue(!player.hasEffect(MobEffects.ABSORPTION), "Re-equipping reset rescue");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void miningAndParry(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(1, 2, 1));
        player.setPos(pos.getCenter());
        var tool = new ItemStack(Items.IRON_PICKAXE);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        equip(player, "bracelet", new ItemStack(Pyrion.AMBER_BRACELET.get()));
        var ore = Blocks.IRON_ORE.defaultBlockState();
        var speed = NeoForge.EVENT_BUS.post(new PlayerEvent.BreakSpeed(player, ore, 10, pos));
        test.assertTrue(Math.abs(speed.getNewSpeed() - 13.5f) < .01f, "Missing pickaxe bonus");
        var source = pos.east(2).getCenter();
        for (boolean crouching : new boolean[]{false, true}) {
            player.setShiftKeyDown(crouching);
            var drop = new ItemEntity(level, source.x, source.y, source.z, new ItemStack(Items.RAW_IRON, 3));
            NeoForge.EVENT_BUS.post(new BlockDropsEvent(level, pos.east(2), ore, null, List.of(drop), player, tool));
            test.assertTrue(drop.position().equals(crouching ? source : player.position())
                    && drop.getItem().getCount() == 3, "Incorrect drop location or stack size");
        }
        player.setShiftKeyDown(false);
        double attack = player.getAttributeValue(Attributes.ATTACK_SPEED);
        equip(player, "bracelet", new ItemStack(Pyrion.RING_IRON_CUFF.get()));
        test.assertTrue(player.getAttributeValue(Attributes.ATTACK_SPEED) > attack, "Missing attack speed");
        var attacker = test.makeMockPlayer(GameType.SURVIVAL);
        attacker.setPos(player.position().add(0, 0, 2));
        var shield = new ItemStack(PyrionShield.STEEL.get());
        player.setItemInHand(InteractionHand.OFF_HAND, shield);
        shield.use(level, player, InteractionHand.OFF_HAND);
        player.setYHeadRot(0);
        player.setHealth(10);
        var shot = level.damageSources().mobProjectile(attacker, attacker);
        test.assertTrue(!player.hurt(shot, 5) && player.getHealth() == 10
                && !player.getCooldowns().isOnCooldown(Pyrion.RING_IRON_CUFF.get()), "Ranged block triggered the cuff");
        player.invulnerableTime = 0;
        player.hurt(level.damageSources().playerAttack(attacker), 5);
        test.assertTrue(player.getHealth() == 14, "Perfect block did not heal");
        WoodlandCurio.onPerfectBlock(player);
        test.assertTrue(player.getHealth() == 14, "Perfect block ignored cooldown");
        test.succeed();
    }
}
