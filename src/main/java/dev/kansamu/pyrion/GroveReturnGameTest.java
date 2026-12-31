package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class GroveReturnGameTest {
    @GameTest(template = "tree_test")
    public static void compassUsesEitherFootWithoutDroppingExtras(GameTestHelper test) {
        var level = test.getLevel();
        var local = new BlockPos(8, 3, 8);
        var base = test.absolutePos(local);
        for (int i = -1; i <= 2; i++) test.setBlock(local.north(i).below(), Blocks.DIRT);
        test.assertTrue(GroveFrame.tryBuild(level, base, Direction.NORTH), "Missing gate");
        var board = base.north();
        var hit = new BlockHitResult(Vec3.atCenterOf(board), Direction.UP, board, false);
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(base.east()));
        var hand = InteractionHand.OFF_HAND;
        var bag = player.getInventory();
        for (int i = 0; i < bag.items.size(); i++) bag.items.set(i, new ItemStack(Items.STONE, 64));
        var stack = new ItemStack(Items.COMPASS, 2);
        player.setItemInHand(hand, stack);
        var state = level.getBlockState(board);
        state.useItemOn(stack, level, player, hand, hit);
        test.assertTrue(stack.getCount() == 2 && !stack.has(DataComponents.LODESTONE_TRACKER),
                "Full inventory dropped a compass");
        stack.setCount(1);
        state.useItemOn(stack, level, player, hand, hit);
        var bound = player.getOffhandItem();
        var tracker = bound.get(DataComponents.LODESTONE_TRACKER);
        test.assertTrue(tracker != null && tracker.target().orElseThrow().pos().equals(base),
                "Jadevein side did not bind to the actual sill");
        test.setBlock(local.above(4), Blocks.AIR);
        var blank = new ItemStack(Items.COMPASS);
        player.setItemInHand(hand, blank);
        state.useItemOn(blank, level, player, hand, hit);
        test.assertTrue(player.getOffhandItem() == blank && !blank.has(DataComponents.LODESTONE_TRACKER),
                "Loose boards bound a compass");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void gateCompassRemembersJustOneThreshold(GameTestHelper test) {
        var level = test.getLevel();
        var local = new BlockPos(8, 3, 8);
        var base = test.absolutePos(local);
        for (int i = -1; i <= 2; i++) test.setBlock(local.east(i).below(), Blocks.DIRT);
        test.assertTrue(GroveFrame.tryBuild(level, base, Direction.EAST), "Gate failed to assemble");
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(base.south()));
        var hand = InteractionHand.MAIN_HAND;
        var stack = new ItemStack(Items.COMPASS, 2);
        player.setItemInHand(hand, stack);
        var state = level.getBlockState(base);
        var hit = new BlockHitResult(Vec3.atCenterOf(base), Direction.UP, base, false);
        state.useItemOn(stack, level, player, hand, hit);
        var bound = player.getInventory().items.stream().filter(s -> s.has(DataComponents.LODESTONE_TRACKER))
                .findFirst().orElseThrow();
        var bearing = bound.get(DataComponents.LODESTONE_TRACKER);
        test.assertTrue(player.getInventory().countItem(Items.COMPASS) == 2 && stack.getCount() == 1
                && !stack.has(DataComponents.LODESTONE_TRACKER) && !bearing.tracked()
                && bearing.target().orElseThrow().pos().equals(base)
                && bearing.target().get().dimension() == level.dimension(), "Compass stack or destination changed");
        var loaded = ItemStack.parseOptional(level.registryAccess(), (CompoundTag) bound.save(level.registryAccess()));
        test.assertTrue(bearing.equals(loaded.get(DataComponents.LODESTONE_TRACKER).tick(level)),
                "Unloaded wooden gate lost its compass target");
        player.setItemInHand(InteractionHand.OFF_HAND, loaded);
        state.useItemOn(loaded, level, player, InteractionHand.OFF_HAND, hit);
        test.assertTrue(player.getOffhandItem() == loaded, "Rebound an already marked compass");
        test.setBlock(local.above(4), Blocks.AIR);
        state.useItemOn(stack, level, player, hand, hit);
        test.assertTrue(!player.getMainHandItem().has(DataComponents.LODESTONE_TRACKER), "Broken gate bound a compass");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void damagedExitAfterReload(GameTestHelper test) {
        var level = test.getLevel();
        var anchor = new BlockPos(8, 3, 8);
        var base = anchor.north(3);
        for (int x = -1; x <= 2; x++) test.setBlock(base.east(x).below(), Blocks.DIRT);
        var landing = new GroveLanding();
        var exit = test.absolutePos(base);
        test.assertTrue(landing.establish(level, test.absolutePos(anchor)) && exit.equals(landing.exit())
                && GroveTravel.usableExit(level, exit, null), "Expected an intact frame");
        test.setBlock(base.above(4), Blocks.AIR);
        var saved = landing.save(new CompoundTag(), level.registryAccess());
        var restored = GroveLanding.load(saved, level.registryAccess());
        test.assertTrue(GroveTravel.usableExit(level, exit, restored.exit())
                && !GroveTravel.usableExit(level, exit, exit.east()), "Broken frames require the recorded exit");
        test.setBlock(base, Blocks.AIR);
        var hit = GroveTravel.missingSill(level, restored.exit(), exit.below(), Direction.UP);
        test.assertTrue(exit.equals(hit) && GroveTravel.usableExit(level, hit, restored.exit())
                && level.isEmptyBlock(exit), "Targeting the lost sill must work without duplicating it");
        test.assertTrue(GroveTravel.missingSill(level, restored.exit(), exit.below(), Direction.NORTH) == null,
                "Unrelated face triggered a return");
        test.setBlock(base, Blocks.STONE);
        test.assertTrue(exit.equals(GroveTravel.missingSill(level, restored.exit(), exit, Direction.UP))
                && level.getBlockState(exit).is(Blocks.STONE), "Preserve player construction");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void blockedOriginUnderRoof(GameTestHelper test) {
        var level = test.getLevel();
        var base = new BlockPos(8, 3, 8);
        var sill = test.absolutePos(base);
        for (int x = -1; x <= 2; x++) test.setBlock(base.east(x).below(), Blocks.DIRT);
        test.assertTrue(GroveFrame.tryBuild(level, sill, Direction.EAST), "Missing gate");
        test.setBlock(base.above(2), Blocks.STONE);
        test.setBlock(base.north(), Blocks.MAGMA_BLOCK);
        test.setBlock(base.south(), Blocks.STONE);
        test.setBlock(base.south().above(2), Blocks.STONE);
        test.assertTrue(GroveTravel.returnSpot(level, sill) == null, "Blocked origin accepted");
        var target = GroveTravel.fallbackSpot(level, sill);
        test.assertTrue(sill.east().above().equals(target) && GroveTravel.safe(level, target),
                "Use the clear plank beside the obstruction");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void rebuildTotemAfterRespawn(GameTestHelper test) {
        var level = test.getLevel();
        var profile = new GameProfile(UUID.randomUUID(), "GroveReturn");
        var player = new FakePlayer(level, profile);
        var origin = new BlockPos(-17020, 87, 34011);
        GroveTravel.rememberOrigin(player.getPersistentData(), origin);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Pyrion.TOTEM.get()));
        var loaded = new FakePlayer(level, profile);
        loaded.load(player.saveWithoutId(new CompoundTag()));
        test.assertTrue(loaded.getMainHandItem().is(Pyrion.TOTEM.get()), "Save lost the carried totem");
        loaded.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var respawned = new FakePlayer(level, profile);
        respawned.restoreFrom(loaded, false);
        test.assertTrue(origin.equals(GroveTravel.origin(respawned.getPersistentData(), level))
                && respawned.getInventory().countItem(Pyrion.TOTEM.get()) == 0,
                "Respawn lost the personal threshold or restored a lost totem");
        var knot = new BlockPos(5, 3, 5);
        test.setBlock(knot.south(), WorkshopTrees.BANNERFIG.log.get());
        test.setBlock(knot, Pyrion.SAP_KNOT.get().defaultBlockState().setValue(SapKnot.FACE, Direction.NORTH));
        var pos = test.absolutePos(knot);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
        level.getBlockState(pos).useWithoutItem(level, respawned, hit);
        var resin = respawned.getMainHandItem();
        test.assertTrue(resin.is(Pyrion.RING_RESIN.get()), "Empty-handed resin harvest failed");
        var input = CraftingInput.of(2, 1, List.of(resin, new ItemStack(Items.STICK)));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var totem = recipe.value().assemble(input, level.registryAccess());
        test.assertTrue(totem.is(Pyrion.TOTEM.get()) && totem.getCount() == 1, "Cannot replace lost totem");
        test.succeed();
    }
}
