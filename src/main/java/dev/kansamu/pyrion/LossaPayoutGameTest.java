package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaPayoutGameTest {
    private static void pack(GameTestHelper test, Player player, boolean emptyHand) {
        // Keep drops in the ticking test structure even when the loot key requires a remote site.
        player.setPos(test.absolutePos(new BlockPos(15, 3, 15)).getBottomCenter());
        var bag = player.getInventory();
        for (int slot = 0; slot < bag.items.size(); slot++) bag.setItem(slot, new ItemStack(Items.STONE, 64));
        if (emptyHand) bag.setItem(bag.selected, ItemStack.EMPTY);
    }

    private static void forbidToss(Player player, Runnable payout) {
        Consumer<ItemTossEvent> veto = event -> {
            if (event.getPlayer() == player) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, veto);
        try {
            payout.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(veto);
        }
    }

    @GameTest(template = "root_walk_test")
    public static void threeTrialClaimsSurviveTossVetoAndReload(GameTestHelper test) {
        var pearl = Pyrion.TIDE_PEARL.get();
        var sponge = HorizonMaterials.SUN_SPONGE.get().asItem();
        claim(test, LossaTrials.GUARD, Map.of(pearl, 2, HorizonMaterials.PEARL_LAMP.get().asItem(), 4,
                HorizonMaterials.LOSSA_TILE.get().asItem(), 12));
        claim(test, LossaTrials.EEL, Map.of(pearl, 4, sponge, 3, HorizonMaterials.REEF_WOOD.get().asItem(), 8));
        claim(test, LossaTrials.MARLIN, Map.of(pearl, 3, sponge, 1, HorizonMaterials.MOON_FAN.get().asItem(), 2));
        test.succeed();
    }

    private static void claim(GameTestHelper test, LossaTrials site, Map<Item, Integer> expected) {
        var level = test.getLevel();
        var pos = site.cache;
        var original = level.getBlockState(pos);
        test.assertTrue(!original.hasBlockEntity() && !(original.getBlock() instanceof RainCache),
                "Occupied test site " + pos);
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        var first = test.makeMockPlayer(GameType.SURVIVAL);
        var next = test.makeMockPlayer(GameType.SURVIVAL);
        pack(test, first, true);
        var hit = new BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false);
        var ready = LossaTrials.CACHE.get().defaultBlockState().setValue(RainCache.STAGE, 1);
        try {
            level.setBlock(pos, ready, flags);
            forbidToss(first, () -> ready.useWithoutItem(level, first, hit));
            var saved = NbtUtils.writeBlockState(level.getBlockState(pos));
            var spent = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), saved);
            test.assertTrue(spent == ready.setValue(RainCache.STAGE, 2), "Lost claim state " + site);
            level.setBlock(pos, spent, flags);
            site.placeCache(level);
            ready.useWithoutItem(level, next, hit);
            test.assertTrue(next.getInventory().isEmpty() && !RainCache.open(level, pos, first)
                    && level.getBlockState(pos) == spent, "Replayed trial claim " + site);

            var paid = new HashMap<Item, Integer>();
            var hand = first.getMainHandItem();
            paid.put(hand.getItem(), hand.getCount());
            for (var drop : level.getEntitiesOfClass(ItemEntity.class, first.getBoundingBox().inflate(2),
                    item -> item.getOwner() == first)) {
                test.assertTrue(first.getUUID().equals(drop.getTarget()) && drop.hasPickUpDelay(),
                        "Unprotected trial overflow " + site);
                paid.merge(drop.getItem().getItem(), drop.getItem().getCount(), Integer::sum);
            }
            test.assertTrue(expected.equals(paid), "Wrong combined trial payout " + site + " " + paid);
        } finally {
            level.setBlock(pos, original, flags);
        }
    }

    @GameTest(template = "root_walk_test")
    public static void fullPackRelicsStayPersonalAcrossRejoin(GameTestHelper test) {
        var level = test.getLevel();
        var profile = new GameProfile(UUID.randomUUID(), "Diver");
        var first = new FakePlayer(level, profile);
        var next = test.makeMockPlayer(GameType.SURVIVAL);
        pack(test, first, false);
        forbidToss(first, () -> {
            for (var site : LossaTrials.SITES) LossaSeals.reward(first, site, true);
        });
        var rejoined = new FakePlayer(level, profile);
        rejoined.load(first.saveWithoutId(new CompoundTag()));
        test.assertTrue(LossaSeals.count(FieldJournal.discoveries(rejoined)) == 3,
                "Lost personal marks on rejoin");
        var drops = level.getEntitiesOfClass(ItemEntity.class, first.getBoundingBox().inflate(2),
                item -> item.getOwner() == first);
        test.assertTrue(drops.size() == 3, "Missing full-pack relics " + drops.size());
        for (int i = 0; i < drops.size(); i++) {
            var drop = drops.get(i);
            var saved = drop.saveWithoutId(new CompoundTag());
            drop.discard();
            var restored = new ItemEntity(EntityType.ITEM, level);
            restored.load(saved);
            test.assertTrue(restored.hasPickUpDelay() && rejoined.getUUID().equals(restored.getTarget()),
                    "Reload lost the relic owner or pickup delay");
            restored.setNoPickUpDelay();
            restored.playerTouch(next);
            test.assertTrue(next.getInventory().isEmpty(), "Another diver took a personal relic");
            rejoined.getInventory().setItem(i, ItemStack.EMPTY);
            restored.playerTouch(rejoined);
        }
        for (var site : LossaTrials.SITES) {
            test.assertTrue(rejoined.getInventory().countItem(LossaSeals.relic(site)) == 1,
                    "Owner failed to recover exactly one relic " + site);
        }
        test.succeed();
    }
}
