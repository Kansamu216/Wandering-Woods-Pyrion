package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
