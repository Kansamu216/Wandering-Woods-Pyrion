package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class RenewalContinuityGameTest {
    private static FakePlayer gatherer(ServerLevel world, BlockPos pos, String name) {
        var player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), name));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        player.setPos(pos.above().getBottomCenter());
        return player;
    }

    private static long due(ServerLevel world, ResourceRenewal data, BlockPos pos) {
        var saved = data.save(new CompoundTag(), world.registryAccess());
        for (var element : saved.getList("Sites", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) element;
            if (entry.getLong("Pos") == pos.asLong()) return entry.getLong("Due");
        }
        return -1;
    }

    @GameTest(template = "kiln_test", timeoutTicks = 1200)
    public static void vetoThenTwoGatherersShareOneFlax(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        var pos = new BlockPos(-580, 142, 22);
        var flax = world.getBlockState(pos);
        test.assertTrue(flax.is(Pyrion.WIND_FLAX.get()), "Missing passage flax");
        var first = gatherer(world, pos, "FirstGatherer");
        var second = gatherer(world, pos, "NextGatherer");
        var data = ResourceRenewal.get(world);
        Consumer<BlockEvent.BreakEvent> veto = event -> {
            if (event.getPlayer() == first && pos.equals(event.getPos())) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, veto);
        try {
            test.assertTrue(!first.gameMode.destroyBlock(pos) && world.getBlockState(pos) == flax
                    && due(world, data, pos) == -1, "Vetoed break left a timer");
        } finally {
            NeoForge.EVENT_BUS.unregister(veto);
        }

        long end = world.getGameTime() + 12000;
        try {
            test.assertTrue(first.gameMode.destroyBlock(pos), "Could not harvest flax");
            second.gameMode.destroyBlock(pos);
            var drops = world.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1),
                    item -> item.getItem().is(Pyrion.WIND_FLOSS.get()));
            test.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1
                    && due(world, data, pos) == end, "Expected one harvest and one shared deadline");
            drops.getFirst().setPos(pos.getCenter());
            data.visit(world, pos, end);
            test.assertTrue(world.getBlockState(pos).isAir() && due(world, data, pos) == end,
                    "Entity did not defer renewal at the original deadline");
            drops.getFirst().discard();
            data.visit(world, pos, end + 100);
            test.assertTrue(world.getBlockState(pos) == flax && due(world, data, pos) == -1,
                    "Vacated flax did not settle its shared timer");
        } finally {
            world.setBlockAndUpdate(pos, flax);
            data.visit(world, pos, end);
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test", timeoutTicks = 1200)
    public static void legacyVacancyKeepsDeadlineUnderDecor(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        var pos = new BlockPos(ElanRootway.X - 2, 152, 34);
        var flax = world.getBlockState(pos);
        test.assertTrue(flax.is(Pyrion.WIND_FLAX.get()), "Missing main route flax");
        var registry = world.registryAccess();
        var data = ResourceRenewal.load(new CompoundTag(), registry);
        long start = world.getGameTime();
        long end = start + 12000;
        try {
            world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            data.visit(world, pos, start);
            data.visit(world, pos, start + 100);
            var loaded = ResourceRenewal.load(data.save(new CompoundTag(), registry), registry);
            loaded.visit(world, pos, end - 1);
            test.assertTrue(world.getBlockState(pos).isAir() && due(world, loaded, pos) == end,
                    "Legacy timer changed across repeated visits or reload");
            world.setBlockAndUpdate(pos, Blocks.LIGHT.defaultBlockState());
            loaded.visit(world, pos, end);
            test.assertTrue(world.getBlockState(pos).is(Blocks.LIGHT) && due(world, loaded, pos) == end,
                    "Replaced a player's light or lost the deadline");
            world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            loaded.visit(world, pos, end + 100);
            test.assertTrue(world.getBlockState(pos) == flax && due(world, loaded, pos) == -1,
                    "Removing decor restarted the entire interval");
        } finally {
            world.setBlockAndUpdate(pos, flax);
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test", timeoutTicks = 1200)
    public static void passageReefNeedsBothHarvestAndSource(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        var chunk = new ChunkPos(1, 54);
        world.getChunk(chunk.x, chunk.z);
        var pos = RenewableSites.candidates(world, chunk).stream().filter(p -> p.getX() == 24)
                .findFirst().orElseThrow();
        var reef = world.getBlockState(pos);
        test.assertTrue(reef.is(Pyrion.PEARL_REEF.get()), "Missing passage reef");
        var data = ResourceRenewal.get(world);
        long end = world.getGameTime() + 24000;
        try {
            test.assertTrue(gatherer(world, pos, "ReefGatherer").gameMode.destroyBlock(pos)
                    && due(world, data, pos) == end, "Reef harvest lost before water returned");
            world.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1),
                    item -> item.getItem().is(Pyrion.TIDE_PEARL.get())).forEach(ItemEntity::discard);
            world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            data.visit(world, pos, end);
            test.assertTrue(world.getBlockState(pos).isAir() && due(world, data, pos) == end,
                    "Dry reef regrew or lost its timer");
            world.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
            var blank = ResourceRenewal.load(new CompoundTag(), world.registryAccess());
            blank.visit(world, pos, world.getGameTime());
            blank.visit(world, pos, end);
            test.assertTrue(world.getBlockState(pos).is(Blocks.WATER) && due(world, blank, pos) == -1,
                    "Unharvested old passage gained a reef");
            data.visit(world, pos, end);
            test.assertTrue(world.getBlockState(pos) == reef && due(world, data, pos) == -1,
                    "Reflooded reef failed to settle its harvest");
        } finally {
            world.setBlockAndUpdate(pos, reef);
            data.visit(world, pos, end);
        }
        test.succeed();
    }
}
