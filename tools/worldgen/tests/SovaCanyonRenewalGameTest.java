package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SovaCanyonRenewalGameTest {
    @GameTest(template = "kiln_test", timeoutTicks = 1200)
    public static void riftResinUnderGneiss(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        for (int z : new int[]{1784, 1786}) {
            var pos = new BlockPos(-1186, 56, z);
            var cap = world.getBlockState(pos.above());
            test.assertTrue(world.getBlockState(pos).is(Pyrion.RESIN_ICE.get()), "Missing resin " + pos);
            try {
                // Exercise the high rock layer even on the default test seed.
                world.setBlockAndUpdate(pos.above(), Pyrion.FROST_GNEISS.get().defaultBlockState());
                revisit(test, world, pos, Pyrion.FROST_RESIN.get(), true);
            } finally {
                world.setBlockAndUpdate(pos.above(), cap);
            }
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test", timeoutTicks = 1200)
    public static void gallerySulfurAfterWrongTool(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        for (var pos : new BlockPos[]{new BlockPos(-549, 90, 2441), new BlockPos(-531, 85, 2450)}) {
            test.assertTrue(world.getBlockState(pos).is(HorizonMaterials.SULFUR_CRUST.get()), "Missing crust " + pos);
            revisit(test, world, pos, HorizonMaterials.SULFUR.get(), false);
        }
        test.succeed();
    }

    private static void revisit(GameTestHelper test, ServerLevel world, BlockPos pos, Item sample, boolean firstPick) {
        var original = world.getBlockState(pos);
        var data = ResourceRenewal.get(world);
        var registries = world.registryAccess();
        long now = world.getGameTime();
        long due = now + 24000;
        try {
            mine(test, world, pos, sample, firstPick, "FirstMiner");
            var loaded = ResourceRenewal.load(data.save(new CompoundTag(), registries), registries);
            var blank = ResourceRenewal.load(new CompoundTag(), registries);
            blank.visit(world, pos, now);
            blank.visit(world, pos, due);
            test.assertTrue(world.isEmptyBlock(pos), "Unrecorded passage refilled " + pos);
            loaded.visit(world, pos, due - 1);
            test.assertTrue(world.isEmptyBlock(pos), "Early renewal " + pos);
            loaded.visit(world, pos, due);
            test.assertTrue(world.getBlockState(pos) == original, "Lost passage timer " + pos);
            data.visit(world, pos, due);
            mine(test, world, pos, sample, true, "ReturnMiner");
            data.visit(world, pos, due);
            test.assertTrue(world.getBlockState(pos) == original, "Second harvest lost its timer " + pos);
        } finally {
            world.setBlockAndUpdate(pos, original);
            data.visit(world, pos, due);
        }
    }

    private static void mine(GameTestHelper test, ServerLevel world, BlockPos pos, Item sample, boolean pick, String name) {
        var player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), name));
        var tool = new ItemStack(pick ? DrivenTools.PICKAXE.get() : DrivenTools.SHOVEL.get());
        var flask = new FieldFlask.Reservoir(new ItemStack(Pyrion.FIELD_FLASK.get()));
        flask.fill(new FluidStack(Pyrion.SOURCE.get(), 10), FluidAction.EXECUTE);
        GearCharge.refill(tool, flask);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        player.setPos(pos.above().getBottomCenter());
        // Only the current player's break counts. Remote test chunks may still be pending
        // entity tracking, and unrelated drops in the same passage belong to other players.
        var drops = new ArrayList<ItemEntity>();
        Consumer<BlockDropsEvent> capture = event -> {
            if (event.getBreaker() == player && pos.equals(event.getPos())) drops.addAll(event.getDrops());
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, capture);
        try {
            test.assertTrue(player.gameMode.destroyBlock(pos) && world.isEmptyBlock(pos), "Failed break " + pos);
            test.assertTrue(pick ? drops.size() == 1 && drops.getFirst().getItem().is(sample)
                    && drops.getFirst().getItem().getCount() == 1 && drops.getFirst().isAddedToLevel()
                    : drops.isEmpty(), "Wrong yield " + name + " " + pos + " drops " + drops);
            test.assertTrue(tool.getDamageValue() == 1 && GearCharge.stored(tool) == (pick ? 5 : 10),
                    "Wrong tool cost " + pos);
        } finally {
            NeoForge.EVENT_BUS.unregister(capture);
            drops.forEach(ItemEntity::discard);
        }
    }
}
