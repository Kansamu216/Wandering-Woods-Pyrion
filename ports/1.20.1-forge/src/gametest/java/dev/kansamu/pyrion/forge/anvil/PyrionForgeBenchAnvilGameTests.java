package dev.kansamu.pyrion.forge.anvil;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeBenchAnvilGameTests {
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    @GameTest(template = "empty", batch = "pyrion_bench_anvil")
    public static void pyrionBenchAnvilCopperPlate(GameTestHelper test) {
        forge(test, Items.COPPER_INGOT, PyrionForgeRegistries.COPPER_PLATE.get(), 2);
    }

    @GameTest(template = "empty", batch = "pyrion_bench_anvil")
    public static void pyrionBenchAnvilIronResumeAndBreak(GameTestHelper test) {
        forge(test, Items.IRON_INGOT, PyrionForgeRegistries.IRON_PLATE.get(), 3);
    }

    @GameTest(template = "empty", batch = "pyrion_bench_anvil")
    public static void pyrionBenchAnvilStreakPowder(GameTestHelper test) {
        forge(test, PyrionForgeContentCoverageRegistries.STREAK_HEART.get(),
                PyrionForgeContentCoverageRegistries.STREAK_POWDER.get(), 3);
    }

    @GameTest(template = "empty", batch = "pyrion_bench_anvil")
    public static void pyrionBenchAnvilCrushRawOre(GameTestHelper test) {
        forge(test, PyrionForgeRegistries.RAW_PYRION.get(), PyrionForgeRegistries.CRUSHED_RAW_PYRION.get(), 2);
    }

    @GameTest(template = "empty", batch = "pyrion_bench_anvil")
    public static void pyrionBenchAnvilTargetLockAndRemoval(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockSurvivalPlayer();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var other = pos.east();
        for (var target : new BlockPos[] {pos, other}) {
            level.setBlockAndUpdate(target, PyrionForgeContentCoverageRegistries.SIMPLE_ANVIL.get().defaultBlockState());
            player.setItemInHand(HAND, new ItemStack(Items.IRON_INGOT));
            use(player, target);
        }
        var hammer = new ItemStack(PyrionForgeRegistries.SMITHING_HAMMER.get());
        player.setItemInHand(HAND, hammer);
        player.setPos(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5);
        player.setXRot(90);
        use(player, pos);
        test.assertTrue(player.isUsingItem(), "Expected to start on first anvil");
        player.setPos(other.getX() + .5, other.getY() + 1, other.getZ() + .5);
        ForgeEventFactory.onItemUseTick(player, hammer, player.getUseItemRemainingTicks() - 7);
        test.assertTrue(!player.isUsingItem() && hammer.getDamageValue() == 0
                && ((BenchAnvil.Work) level.getBlockEntity(other)).fraction() == 0, "Strike moved to another anvil");
        level.removeBlock(pos, false);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos),
                entity -> entity.getItem().is(Items.IRON_INGOT));
        test.assertTrue(drops.size() == 1 && drops.get(0).getItem().getCount() == 1, "Expected one dropped ingot");
        test.succeed();
    }

    private static void use(Player player, BlockPos pos) {
        var level = player.level();
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        level.getBlockState(pos).use(level, player, HAND, hit);
    }

    private static void forge(GameTestHelper test, Item input, Item output, int hits) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(pos, PyrionForgeContentCoverageRegistries.SIMPLE_ANVIL.get().defaultBlockState());
        var work = (BenchAnvil.Work) level.getBlockEntity(pos);
        var player = test.makeMockSurvivalPlayer();
        player.setPos(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5);
        player.setXRot(90);
        var stock = new ItemStack(input, 2);
        player.setItemInHand(HAND, stock);
        use(player, pos);
        use(player, pos);
        test.assertTrue(stock.getCount() == 1 && work.piece().is(input) && work.piece().getCount() == 1,
                "Only one piece should be accepted");
        var hammer = new ItemStack(PyrionForgeRegistries.SMITHING_HAMMER.get());
        boolean iron = input == Items.IRON_INGOT;
        int damage = iron ? 253 : 0;
        hammer.setDamageValue(damage);
        player.setItemInHand(HAND, hammer);
        use(player, pos);
        int duration = player.getUseItemRemainingTicks();
        test.assertTrue(player.isUsingItem() && duration == 72000, "Hammer did not enter continuous use");
        ForgeEventFactory.onItemUseTick(player, hammer, duration - 6);
        test.assertTrue(work.fraction() == 0 && hammer.getDamageValue() == damage, "Early impact");
        ForgeEventFactory.onItemUseTick(player, hammer, duration - 7);
        ForgeEventFactory.onItemUseTick(player, hammer, duration - 7);
        test.assertTrue(work.fraction() == 1f / hits && hammer.getDamageValue() == damage + 1,
                "First impact must count exactly once");
        if (iron) {
            player.stopUsingItem();
            work.load(work.saveWithoutMetadata());
            test.assertTrue(work.fraction() == 1f / 3, "Saved progress lost");
            use(player, pos);
        }
        for (int index = 1; index < hits; index++) {
            int blow = index;
            test.runAfterDelay(12 * blow, () -> {
                int remaining = duration - 7 - 12 * (iron ? blow - 1 : blow);
                ForgeEventFactory.onItemUseTick(player, hammer, remaining);
                if (blow + 1 < hits) {
                    test.assertTrue(work.fraction() == (blow + 1f) / hits, "Incorrect intermediate progress");
                    return;
                }
                test.assertTrue(work.piece().is(output) && !work.workable(), "Wrong or repeatable output");
                test.assertTrue(iron ? hammer.isEmpty() : hammer.getDamageValue() == hits, "Hammer wear");
                if (!iron) {
                    ForgeEventFactory.onItemUseTick(player, hammer, remaining - 4);
                    test.assertTrue(!player.isUsingItem(), "Hammer did not settle");
                }
                player.stopUsingItem();
                player.setItemInHand(HAND, ItemStack.EMPTY);
                use(player, pos);
                test.assertTrue(player.getMainHandItem().is(output) && player.getMainHandItem().getCount() == 1
                        && work.piece().isEmpty(), "Expected one output in empty hand");
                test.succeed();
            });
        }
    }
}
