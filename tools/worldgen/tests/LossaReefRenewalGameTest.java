package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaReefRenewalGameTest {
    @GameTest(template = "kiln_test", timeoutTicks = 1200)
    public static void passageReefsAfterWrongTool(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        var chunk = new ChunkPos(1, 54);
        world.getChunk(chunk.x, chunk.z);
        world.getChunk(chunk.x, chunk.z + 1); // The western shelf borders the next chunk at z=879.
        var sites = RenewableSites.candidates(world, chunk);
        test.assertTrue(sites.size() == 2, "Expected both Lossa passage reefs");
        for (var pos : sites) revisit(test, world, pos);
        test.succeed();
    }

    private static void revisit(GameTestHelper test, ServerLevel world, BlockPos pos) {
        var reef = world.getBlockState(pos);
        test.assertTrue(reef == Pyrion.PEARL_REEF.get().defaultBlockState(), "Missing natural reef " + pos);
        var player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "ReefDigger"));
        player.setPos(pos.above().getBottomCenter());
        var shovel = new ItemStack(Items.IRON_SHOVEL);
        player.setItemInHand(InteractionHand.MAIN_HAND, shovel);
        var data = ResourceRenewal.get(world);
        var registry = world.registryAccess();
        var source = Blocks.WATER.defaultBlockState();
        long due = world.getGameTime() + 24000;
        var drops = new ArrayList<ItemEntity>();
        Consumer<BlockDropsEvent> capture = event -> {
            if (event.getBreaker() == player && pos.equals(event.getPos())) drops.addAll(event.getDrops());
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, capture);
        try {
            test.assertTrue(player.gameMode.destroyBlock(pos) && world.isEmptyBlock(pos) && drops.isEmpty(),
                    "Wrong tool failed to remove reef without drops " + pos);
            var loaded = ResourceRenewal.load(data.save(new CompoundTag(), registry), registry);
            world.setBlockAndUpdate(pos, source);
            loaded.visit(world, pos, due - 1);
            test.assertTrue(world.getBlockState(pos) == source, "Early reef renewal " + pos);
            var flow = source.setValue(LiquidBlock.LEVEL, 1);
            world.setBlockAndUpdate(pos, flow);
            loaded.visit(world, pos, due);
            test.assertTrue(world.getBlockState(pos) == flow, "Reef replaced flowing water " + pos);

            // Settle the live timer only. The saved copy still has a pending renewal.
            world.setBlockAndUpdate(pos, source);
            data.visit(world, pos, due);
            test.assertTrue(world.getBlockState(pos) == reef, "Wrong tool lost the passage timer " + pos);
            world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            var stack = new ItemStack(Pyrion.PEARL_REEF.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
            var context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit);
            test.assertTrue(((BlockItem) stack.getItem()).place(context).consumesAction(), "Cannot place reef " + pos);
            var placed = world.getBlockState(pos);
            loaded.visit(world, pos, due);
            test.assertTrue(placed.is(Pyrion.PEARL_REEF.get()) && placed != reef && world.getBlockState(pos) == placed,
                    "Player reef treated as natural " + pos);
            player.setItemInHand(InteractionHand.MAIN_HAND, shovel);
            test.assertTrue(player.gameMode.destroyBlock(pos) && world.isEmptyBlock(pos) && drops.isEmpty(),
                    "Failed to remove placed reef without drops " + pos);
            world.setBlockAndUpdate(pos, source);
            data.visit(world, pos, due);
            test.assertTrue(world.getBlockState(pos) == source, "Placed reef started a new timer " + pos);
            loaded.visit(world, pos, due);
            test.assertTrue(world.getBlockState(pos) == reef, "Lost reef deadline after reload or placement " + pos);
        } finally {
            NeoForge.EVENT_BUS.unregister(capture);
            drops.forEach(ItemEntity::discard);
            world.setBlockAndUpdate(pos, reef);
            data.visit(world, pos, due);
        }
    }
}
