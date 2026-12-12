package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class FerryCrabGameTest {
    private static final int CENTER_X = 15;
    private static final int CENTER_Y = 3;
    private static final int CENTER_Z = 15;

    @GameTest(template = "root_walk_test", timeoutTicks = 100)
    public static void dormantWaitsForBellOrShell(GameTestHelper test) {
        floor(test);
        FerryCrab crab = spawn(test);
        Player player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(crab.getX() + 3.0, crab.getY(), crab.getZ());

        test.runAfterDelay(10, () -> {
            test.assertTrue(crab.stateId() == FerryCrab.STATE_DORMANT,
                    "Standing near the dormant crab must not open the fight");
            BlockPos bell = crab.designatedBellPos();
            test.assertTrue(bell != null, "Placed crab must remember the boatyard centre");
            test.getLevel().setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState());
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(bell), Direction.NORTH, bell, false);
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, bell, hit));

            test.assertTrue(crab.stateId() == FerryCrab.STATE_WAKING, "Ringing the designated bell must wake the crab");
            test.assertTrue(crab.participantCount() == 1, "The player who rings the bell is a participant");
            test.assertTrue(crab.bossBarVisible(), "The fight must show a boss bar");
        });

        test.runAfterDelay(80, () -> {
            test.assertTrue(crab.stateId() == FerryCrab.STATE_FIGHTING, "Waking must take 60 ticks");
            crab.discard();
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 80)
    public static void placedCrabFacesGrandstandAndWakesOnBell(GameTestHelper test) {
        floor(test);
        BlockPos center = test.absolutePos(new BlockPos(CENTER_X, CENTER_Y, CENTER_Z));
        FerryCrab.place(test.getLevel(), center);
        List<FerryCrab> placed = test.getLevel().getEntitiesOfClass(FerryCrab.class,
                new AABB(center).inflate(4.0));
        test.assertTrue(placed.size() == 1, "Real placement must add exactly one ferry crab");
        FerryCrab crab = placed.get(0);
        test.assertTrue(crab.stateId() == FerryCrab.STATE_DORMANT, "A placed crab must start dormant");
        test.assertTrue(center.offset(0, 0, FerryCrab.RING_BELL_Z).equals(crab.designatedBellPos()),
                "The designated bell must stay twelve blocks south of the centre");
        assertFacingGrandstand(test, crab);

        test.runAfterDelay(10, () -> {
            test.assertTrue(crab.stateId() == FerryCrab.STATE_DORMANT, "The dormant pose must not wake on its own");
            assertFacingGrandstand(test, crab);

            BlockPos bell = crab.designatedBellPos();
            test.getLevel().setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState());
            Player player = test.makeMockPlayer(GameType.SURVIVAL);
            player.setPos(crab.getX() + 2.0, crab.getY(), crab.getZ());
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(bell), Direction.NORTH, bell, false);
            NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, bell, hit));
            test.assertTrue(crab.stateId() == FerryCrab.STATE_WAKING,
                    "The dormant crab must wake on its designated bell");
            test.assertTrue(crab.participantCount() == 1, "The bell ringer must join the fight");
            test.assertTrue(crab.bossBarVisible(), "Waking from a real placement must show the boss bar");
            crab.discard();
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 180)
    public static void shellShedsAtHalfHealthAndSaves(GameTestHelper test) {
        floor(test);
        FerryCrab crab = spawn(test);
        Player player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(crab.getX() + 2.0, crab.getY(), crab.getZ());
        test.assertTrue(crab.mobInteract(player, InteractionHand.MAIN_HAND).consumesAction(),
                "Touching the shell must start the fight");

        test.runAfterDelay(65, () -> {
            test.assertTrue(crab.stateId() == FerryCrab.STATE_FIGHTING, "The crab must be awake before damage is applied");
            crab.setHealth(crab.getMaxHealth() * 0.45F);
            crab.hurt(test.getLevel().damageSources().playerAttack(player), 1.0F);
            test.assertTrue(crab.actionId() == FerryCrab.ACTION_SHED, "Half health must start the shell shed");
            test.assertTrue(crab.phaseId() == 1 && !crab.shellGone(), "The shell must still be sliding off");
        });

        test.runAfterDelay(115, () -> {
            test.assertTrue(crab.shellGone(), "The shell must be gone after the shed animation");
            test.assertTrue(crab.phaseId() == 2, "Shedding the shell must enter phase two");
            test.assertTrue(crab.getHealth() <= crab.getMaxHealth() * 0.5F, "The shed must happen at half health");

            CompoundTag saved = new CompoundTag();
            crab.saveWithoutId(saved);
            FerryCrab loaded = new FerryCrab(FerryCrab.TYPE.get(), test.getLevel());
            loaded.load(saved);
            test.assertTrue(crab.centerPos() != null && crab.centerPos().equals(loaded.centerPos()),
                    "Save and load must preserve the boatyard centre");
            test.assertTrue(loaded.stateId() == FerryCrab.STATE_FIGHTING, "Save and load must preserve the fight state");
            test.assertTrue(loaded.phaseId() == 2, "Save and load must preserve the phase");
            test.assertTrue(loaded.shellGone(), "Save and load must preserve the shed shell");
            test.assertTrue(loaded.participantCount() == 1, "Save and load must preserve participants");
            test.assertTrue(loaded.actionAge() == crab.actionAge(), "Save and load must preserve the action timer");
            loaded.discard();
            crab.discard();
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 140)
    public static void emptyArenaResetsAfterSixHundredTicks(GameTestHelper test) {
        floor(test);
        FerryCrab crab = spawn(test);
        Player player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(crab.getX() + 2.0, crab.getY(), crab.getZ());
        crab.mobInteract(player, InteractionHand.MAIN_HAND);

        test.runAfterDelay(65, () -> {
            test.assertTrue(crab.stateId() == FerryCrab.STATE_FIGHTING, "The fight must be active before the empty timer");
            crab.setEmptyTicksForTest(FerryCrab.EMPTY_RESET_TICKS - 1);
            test.runAfterDelay(3, () -> {
                test.assertTrue(crab.stateId() == FerryCrab.STATE_DORMANT, "An empty arena must reset the encounter");
                test.assertTrue(crab.getHealth() == crab.getMaxHealth(), "Reset must restore health");
                test.assertTrue(crab.participantCount() == 0, "Reset must clear participants");
                test.assertTrue(!crab.shellGone() && crab.phaseId() == 1, "Reset must restore the shell and phase one");
                test.assertTrue(!crab.bossBarVisible(), "Reset must hide the boss bar");
                test.assertTrue(crab.blockPosition().equals(crab.centerPos()),
                        "Reset must return the dormant crab to the boatyard centre");
                assertFacingGrandstand(test, crab);

                BlockPos bell = crab.designatedBellPos();
                test.getLevel().setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState());
                Player ringer = test.makeMockPlayer(GameType.SURVIVAL);
            ringer.setPos(bell.getX() + 0.5, bell.getY(), bell.getZ() - 0.5);
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(bell), Direction.NORTH, bell, false);
                NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(ringer, InteractionHand.MAIN_HAND, bell, hit));
                test.assertTrue(crab.stateId() == FerryCrab.STATE_WAKING,
                        "A player returning to the bell must start the fight again");
                test.assertTrue(crab.participantCount() == 1, "The returning player must join the new fight");
                test.assertTrue(crab.bossBarVisible(), "The returning fight must show the boss bar");
                test.assertTrue(!crab.shellGone() && crab.phaseId() == 1 && crab.getHealth() == crab.getMaxHealth(),
                        "The return fight must start with a full, unshed crab");
                crab.discard();
                test.succeed();
            });
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 220)
    public static void victoryRewardsEachParticipantOnlyOnce(GameTestHelper test) {
        floor(test);
        FerryCrab crab = spawn(test);
        Player first = test.makeMockPlayer(GameType.SURVIVAL);
        Player second = test.makeMockPlayer(GameType.SURVIVAL);
        first.setPos(crab.getX() + 2.0, crab.getY(), crab.getZ());
        second.setPos(crab.getX() - 2.0, crab.getY(), crab.getZ());
        for (int slot = 0; slot < second.getInventory().items.size(); slot++) {
            second.getInventory().items.set(slot, new ItemStack(Items.STONE, 64));
        }

        test.assertTrue(crab.mobInteract(first, InteractionHand.MAIN_HAND).consumesAction(), "First player starts the fight");
        crab.mobInteract(second, InteractionHand.MAIN_HAND);
        test.assertTrue(crab.participantCount() == 2, "Both players must join the encounter");

        test.runAfterDelay(65, () -> {
            test.assertTrue(crab.stateId() == FerryCrab.STATE_FIGHTING, "The fight must start before victory");
            crab.hurt(test.getLevel().damageSources().playerAttack(first), 9999.0F);
            test.assertTrue(crab.stateId() == FerryCrab.STATE_RESTING, "Victory must leave the boss resting");
            test.assertTrue(crab.hasCleared(), "Victory must be stored as cleared");
            test.assertTrue(bellCount(first) == 1, "First participant receives exactly one bell");
            test.assertTrue(rewarded(first), "First participant receives the persistent reward flag");
            test.assertTrue(bellCount(second) == 0, "A full inventory must not silently lose the bell");
            test.assertTrue(rewarded(second), "A full inventory still receives the persistent reward flag");
            test.assertTrue(droppedBells(test, second) == 1, "The bell must be dropped at the full player's feet");

            test.assertTrue(crab.mobInteract(first, InteractionHand.MAIN_HAND).consumesAction(), "Resting crab accepts a rematch");
            crab.mobInteract(second, InteractionHand.MAIN_HAND);
            test.runAfterDelay(65, () -> {
                test.assertTrue(crab.stateId() == FerryCrab.STATE_FIGHTING, "Rematch must wake again");
                crab.hurt(test.getLevel().damageSources().playerAttack(first), 9999.0F);
                test.assertTrue(bellCount(first) == 1, "Repeating victory must not duplicate the bell");
                test.assertTrue(droppedBells(test, second) == 1, "Repeating victory must not drop another bell");

                BlockPos bell = crab.designatedBellPos();
                test.getLevel().setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState());
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(bell), Direction.NORTH, bell, false);
                NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(first, InteractionHand.MAIN_HAND, bell, hit));
                test.assertTrue(crab.stateId() == FerryCrab.STATE_WAKING,
                        "The memorial bell must reopen the fight after a victory");
                test.assertTrue(crab.participantCount() == 1, "Only the returning ringer joins the restarted fight");
                test.assertTrue(!crab.shellGone() && crab.phaseId() == 1,
                        "A restarted fight must restore the shed shell and phase one");
                crab.discard();
                test.succeed();
            });
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 70)
    public static void shedClawEchoRespectsCoverAndHeight(GameTestHelper test) {
        floor(test);
        FerryCrab crab = spawn(test);
        Vec3 feet = crab.position().add(6, 0, 0);
        test.assertTrue(crab.echoReaches(feet), "Exposed floor should carry the echo");
        test.assertTrue(!crab.echoReaches(feet.add(0, 1, 0)), "Jumping should clear the echo");
        test.assertTrue(!crab.echoReaches(crab.position().add(3, 0, 0))
                && !crab.echoReaches(crab.position().add(10, 0, 0)), "Echo outside marked band");
        BlockPos cover = crab.centerPos().east(4);
        test.getLevel().setBlockAndUpdate(cover, Blocks.OAK_LOG.defaultBlockState());
        test.assertTrue(!crab.echoReaches(feet), "Mooring post must shield the player");
        test.getLevel().removeBlock(cover, false);
        test.assertTrue(crab.echoReaches(feet), "Removed cover must reopen the lane");
        CompoundTag save = new CompoundTag();
        crab.addAdditionalSaveData(save);
        save.putInt("FState", FerryCrab.STATE_FIGHTING);
        save.putInt("FAction", FerryCrab.ACTION_SLAM);
        save.putInt("FActionTick", FerryCrab.SLAM_HIT_TICK);
        save.putInt("FPhase", 2);
        save.putBoolean("FShell", true);
        crab.readAdditionalSaveData(save);
        test.runAfterDelay(18, () -> test.assertTrue(crab.actionId() == FerryCrab.ACTION_SLAM
                && crab.actionAge() >= FerryCrab.ECHO_TICK, "Second phase must finish the echo before recovery"));
        test.runAfterDelay(36, () -> {
            test.assertTrue(crab.actionId() == FerryCrab.ACTION_IDLE, "Missing opening after the echo");
            crab.discard();
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 70)
    public static void lockedChargeCanBeDodgedIntoPost(GameTestHelper test) {
        for (int x = 0; x <= 30; x++) {
            for (int z = 0; z <= 30; z++) {
                test.setBlock(new BlockPos(x, CENTER_Y - 1, z), Blocks.STONE);
            }
        }
        FerryCrab crab = spawn(test);
        BlockPos post = crab.centerPos().offset(FerryCrab.PILLAR_X, 0, FerryCrab.PILLAR_Z);
        for (int y = 0; y < 4; y++) {
            test.getLevel().setBlockAndUpdate(post.above(y), Blocks.OAK_LOG.defaultBlockState());
        }
        Player player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        CompoundTag start = new CompoundTag();
        crab.addAdditionalSaveData(start);
        start.putInt("FState", FerryCrab.STATE_FIGHTING);
        start.putInt("FAction", FerryCrab.ACTION_TELEGRAPH);
        start.putInt("FActionTick", FerryCrab.TELEGRAPH_LOCK_TICK);
        crab.readAdditionalSaveData(start);
        crab.lockDash(player);
        Vec3 end = crab.lockedDestination();
        test.assertTrue(end != null && end.distanceTo(player.position()) < 2.5,
                "The long charge closes the gap to the player by the post");
        player.setPos(crab.getX() - 8, crab.getY(), crab.getZ());
        crab.lockDash(player);
        test.assertTrue(end.equals(crab.lockedDestination()), "Moving after the bell must dodge the locked charge");
        CompoundTag saved = new CompoundTag();
        crab.addAdditionalSaveData(saved);
        crab.readAdditionalSaveData(saved);
        test.assertTrue(end.equals(crab.lockedDestination()), "Reload must preserve the marked destination");
        test.runAfterDelay(12, () -> test.assertTrue(crab.actionId() == FerryCrab.ACTION_DASH,
                "The crab must travel after the wind-up"));
        test.runAfterDelay(40, () -> {
            test.assertTrue(crab.actionId() == FerryCrab.ACTION_STUN, "The post must stop the charge");
            test.assertTrue(crab.lockedDestination() == null, "Stun clears the charge target");
            crab.discard();
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 90)
    public static void dockBoundaryKeepsTheGallerySafe(GameTestHelper test) {
        floor(test);
        FerryCrab crab = spawn(test);
        Player visitor = test.makeMockPlayer(GameType.SURVIVAL);
        Player fighter = test.makeMockPlayer(GameType.SURVIVAL);
        Player leaving = test.makeMockPlayer(GameType.SURVIVAL);
        BlockPos bell = crab.designatedBellPos();
        test.getLevel().setBlockAndUpdate(bell.below(), Blocks.STONE.defaultBlockState());
        test.getLevel().setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState());
        var hit = new BlockHitResult(Vec3.atCenterOf(bell), Direction.SOUTH, bell, false);
        visitor.setPos(bell.getX() + 0.5, bell.getY(), bell.getZ() + 1.05);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(visitor, InteractionHand.MAIN_HAND, bell, hit));
        test.assertTrue(crab.stateId() == FerryCrab.STATE_DORMANT, "The quay is outside the encounter");
        for (int x : new int[]{-14, 14}) {
            for (int z : new int[]{-12, 12}) {
                visitor.setPos(crab.getX() + x, crab.getY(), crab.getZ() + z);
                test.assertTrue(crab.isValidTarget(visitor), "Each marked corner belongs to the arena");
            }
        }
        visitor.setPos(crab.getX(), crab.getY() + 7, crab.getZ());
        test.assertTrue(!crab.isValidTarget(visitor), "The overhead gallery is safe");
        fighter.setPos(bell.getX() + 0.5, bell.getY(), bell.getZ() - 0.5);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(fighter, InteractionHand.MAIN_HAND, bell, hit));
        test.assertTrue(crab.stateId() == FerryCrab.STATE_WAKING, "Ringing from inside starts the challenge");
        leaving.setPos(crab.getX() + 2, crab.getY(), crab.getZ());
        crab.mobInteract(leaving, InteractionHand.MAIN_HAND);
        leaving.setPos(bell.getX(), bell.getY(), bell.getZ() + 2);
        test.runAfterDelay(65, () -> {
            float before = crab.getHealth();
            test.assertTrue(!crab.hurt(test.getLevel().damageSources().playerAttack(visitor), 500),
                    "A player above the pool cannot finish the boss");
            test.assertTrue(crab.getHealth() == before && crab.participantCount() == 2, "Viewing must not grant participation");
            crab.hurt(test.getLevel().damageSources().playerAttack(fighter), 500);
            test.assertTrue(rewarded(fighter) && !rewarded(leaving) && !rewarded(visitor),
                    "Only present fighters get the first-clear reward");
            crab.discard();
            test.succeed();
        });
    }

    private static void assertFacingGrandstand(GameTestHelper test, FerryCrab crab) {
        test.assertTrue(sameYaw(crab.getYRot(), FerryCrab.HOME_YAW),
                "The dormant crab must face the grandstand on the north side");
        test.assertTrue(sameYaw(crab.yHeadRot, crab.getYRot()), "The head must share the spawn yaw");
        test.assertTrue(sameYaw(crab.yBodyRot, crab.getYRot()), "The body must share the spawn yaw");
        test.assertTrue(sameYaw(crab.yRotO, crab.getYRot()),
                "The previous yaw must match so the first frame cannot snap");
        test.assertTrue(sameYaw(crab.yHeadRotO, crab.yHeadRot),
                "The previous head yaw must match the first frame");
        test.assertTrue(sameYaw(crab.yBodyRotO, crab.yBodyRot),
                "The previous body yaw must match the first frame");
    }

    private static boolean sameYaw(float first, float second) {
        return Math.abs(Mth.wrapDegrees(first - second)) < 0.01F;
    }

    private static FerryCrab spawn(GameTestHelper test) {
        BlockPos absolute = test.absolutePos(new BlockPos(CENTER_X, CENTER_Y, CENTER_Z));
        FerryCrab crab = new FerryCrab(FerryCrab.TYPE.get(), test.getLevel());
        crab.setCenterForTest(absolute);
        crab.setPos(absolute.getX() + 0.5, absolute.getY(), absolute.getZ() + 0.5);
        crab.setYRot(0.0F);
        crab.setYHeadRot(0.0F);
        crab.yBodyRot = 0.0F;
        test.getLevel().addFreshEntity(crab);
        return crab;
    }

    private static void floor(GameTestHelper test) {
        for (int x = 7; x <= 23; x++) {
            for (int z = 7; z <= 23; z++) {
                test.setBlock(new BlockPos(x, CENTER_Y - 1, z), Blocks.STONE);
            }
        }
    }

    private static int bellCount(Player player) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(Items.BELL)) count += stack.getCount();
        }
        return count;
    }

    private static boolean rewarded(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(FerryCrab.REWARD_FLAG);
    }

    private static int droppedBells(GameTestHelper test, Player player) {
        int count = 0;
        List<ItemEntity> items = test.getLevel().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(6.0));
        for (ItemEntity item : items) {
            if (item.getItem().is(Items.BELL)) count += item.getItem().getCount();
        }
        return count;
    }
}
