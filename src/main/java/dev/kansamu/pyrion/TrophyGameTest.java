package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class TrophyGameTest {
    @GameTest(template = "kiln_test")
    public static void bossMaterialsDropOncePerVictory(GameTestHelper test) {
        var plain = test.makeMockPlayer(GameType.SURVIVAL);
        var enchanted = test.makeMockPlayer(GameType.SURVIVAL);
        var sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(test.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.LOOTING), 3);
        enchanted.setItemInHand(InteractionHand.MAIN_HAND, sword);

        for (var player : List.of(plain, enchanted)) {
            var stag = collectDrops(test, WoodlandFauna.STAG.get(), player);
            test.assertTrue(stag.size() == 3, "Unexpected stag drops " + stag);
            assertCount(test, stag, Pyrion.SHED_CROWN.get().asItem(), 2, 2);
            assertCount(test, stag, Pyrion.RING_RESIN.get(), 2, 4);
            assertCount(test, stag, Pyrion.GLOW_AMBER.get().asItem(), 1, 2);

            var golem = collectDrops(test, WoodlandFauna.GOLEM.get(), player);
            test.assertTrue(golem.size() == 5, "Unexpected golem drops " + golem);
            assertCount(test, golem, Pyrion.GOLEM_CORE.get(), 1, 1);
            assertCount(test, golem, Pyrion.PRECISION_TRANSMISSION.get(), 1, 1);
            assertCount(test, golem, Pyrion.STEEL_PLATE.get(), 1, 1);
            assertCount(test, golem, Pyrion.FOCUS.get(), 1, 1);
            assertCount(test, golem, Pyrion.RING_INGOT.get(), 2, 4);
        }
        test.succeed();
    }

    private static Map<Item, Integer> collectDrops(GameTestHelper test, EntityType<? extends Mob> type, Player player) {
        var boss = test.spawn(type, new BlockPos(2, 2, 2));
        var source = boss.damageSources().playerAttack(player);
        boss.setHealth(0);
        boss.die(source);
        boss.die(source); // A repeated death notification must not pay out again.
        var drops = new HashMap<Item, Integer>();
        for (var entity : test.getLevel().getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(1))) {
            var stack = entity.getItem();
            drops.merge(stack.getItem(), stack.getCount(), Integer::sum);
            entity.discard();
        }
        boss.discard();
        return drops;
    }

    private static void assertCount(GameTestHelper test, Map<Item, Integer> drops, Item item, int min, int max) {
        int count = drops.getOrDefault(item, 0);
        test.assertTrue(count >= min && count <= max, "Unexpected count for " + item + " in " + drops);
    }

    @GameTest(template = "kiln_test")
    public static void onlyActiveContributorsShareTheArenaVictory(GameTestHelper test) {
        var arena = new ArenaPresence();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(CrownStone.SITE.getCenter());
        arena.include(player);
        test.assertFalse(arena.qualifies(player, true), "Spectating from inside earned a victory");
        arena.contribute(player);
        var saved = new CompoundTag();
        arena.save(saved);
        var reloaded = new ArenaPresence();
        reloaded.load(saved);
        test.assertTrue(reloaded.qualifies(player, true) && !reloaded.qualifies(player, false), "Stag credit after reload");
        player.setPos(CrownStone.FLOOR_CENTER.getCenter());
        test.assertTrue(!reloaded.qualifies(player, true) && reloaded.qualifies(player, false), "Forge bounds");
        player.setPos(CrownStone.FLOOR_CENTER.east(28).getCenter());
        test.assertFalse(reloaded.qualifies(player, false), "Player left the fight");
        reloaded.load(new CompoundTag());
        player.setPos(CrownStone.SITE.getCenter());
        test.assertFalse(reloaded.qualifies(player, true), "A previous fight leaked credit");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void trophyLedgerAndDisplayRoundTrip(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(1, 2, 1));
        var ledger = new HuntTrophies();
        var rolls = new LegacyRandomSource(1) {
            int calls;
            @Override public int nextInt(int bound) {
                test.assertTrue(bound == 200, "Unexpected rematch probability");
                return calls++ == 0 ? 1 : 0;
            }
        };
        for (var trophy : new TrophyBlock[]{Pyrion.STAG_TROPHY.get(), Pyrion.GOLEM_TROPHY.get()}) {
            String boss = trophy == Pyrion.STAG_TROPHY.get() ? "pyrion:crown_stag" : "pyrion:forge_golem";
            var stack = new ItemStack(trophy);
            test.assertTrue(ledger.drop(level, boss, stack, pos.getX(), pos.getY(), pos.getZ(), rolls),
                    "Missing first trophy for " + boss);
            var mark = stack.get(Pyrion.HUNT_MARK.get());
            test.assertTrue(mark != null && mark.first() && rolls.calls == 0, "First drop must be guaranteed");
            ledger = HuntTrophies.load(ledger.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            var repeat = new ItemStack(trophy);
            test.assertTrue(!ledger.drop(level, boss, repeat, pos.getX(), pos.getY(), pos.getZ(), rolls),
                    "Reload granted another first trophy");
            test.assertTrue(ledger.drop(level, boss, repeat, pos.getX(), pos.getY(), pos.getZ(), rolls)
                    && !repeat.get(Pyrion.HUNT_MARK.get()).first(), "Rare trophy incorrectly marked as a first");
            rolls.calls = 0;

            var state = trophy.defaultBlockState();
            level.setBlockAndUpdate(pos, state);
            var display = (TrophyBlock.Display) level.getBlockEntity(pos);
            display.applyComponentsFromItemStack(stack);
            var restored = new TrophyBlock.Display(pos, state);
            restored.loadWithComponents(display.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            var drops = Block.getDrops(state, level, pos, restored);
            test.assertTrue(drops.size() == 1 && drops.getFirst().is(trophy.asItem())
                    && mark.equals(drops.getFirst().get(Pyrion.HUNT_MARK.get())), "Display lost its provenance");
            test.assertTrue(display.ready() && state.triggerEvent(level, pos, 1, 0) && !display.ready(),
                    "Animation event did not reach the display");
            level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1),
                    item -> item.getItem().is(trophy.asItem())).forEach(ItemEntity::discard);
        }
        test.succeed();
    }
}
