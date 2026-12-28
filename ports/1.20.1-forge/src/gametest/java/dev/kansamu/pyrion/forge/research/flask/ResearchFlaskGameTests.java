package dev.kansamu.pyrion.forge.research.flask;

import dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries;
import dev.kansamu.pyrion.forge.TankBlockEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.FIELD_FLASK;
import static dev.kansamu.pyrion.forge.PyrionForgeRegistries.*;
import static dev.kansamu.pyrion.forge.research.ResearchTableRuntime.*;
import static net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.*;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ResearchFlaskGameTests {
    private static final String BATCH = "pyrion_research_flask";

    private static IFluidHandlerItem reservoir(ItemStack stack) {
        return stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElseThrow(AssertionError::new);
    }

    private static FluidStack pyrion(int amount) {
        return new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), amount);
    }

    private static int amount(ItemStack stack) {
        return reservoir(stack).getFluidInTank(0).getAmount();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void flaskFiltersSimulatesAndPersists(GameTestHelper test) {
        var stack = new ItemStack(FIELD_FLASK);
        var port = reservoir(stack);
        var tagged = pyrion(250);
        tagged.getOrCreateTag().putInt("other", 1);
        test.assertTrue(stack.getMaxStackSize() == 1 && port.getTankCapacity(0) == 1000
                && port.fill(new FluidStack(Fluids.WATER, 250), EXECUTE) == 0
                && port.fill(new FluidStack(PyrionForgeFluidRegistries.FLOWING_PYRION.get(), 250), EXECUTE) == 0
                && port.fill(tagged, EXECUTE) == 0 && port.fill(pyrion(1200), SIMULATE) == 1000
                && amount(stack) == 0, "Invalid or simulated fill changed flask");
        test.assertTrue(port.fill(pyrion(1200), EXECUTE) == 1000 && port.fill(pyrion(1), EXECUTE) == 0
                && port.drain(250, SIMULATE).getAmount() == 250 && amount(stack) == 1000, "Capacity or simulated drain");
        var restored = ItemStack.of(stack.save(new CompoundTag()));
        test.assertTrue(reservoir(restored).drain(250, EXECUTE).getAmount() == 250
                && amount(restored) == 750 && amount(stack) == 1000, "Saved fluid was lost or shared");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void tankReturnsOnlyAvailableSpace(GameTestHelper test) {
        var pos = test.absolutePos(new BlockPos(0, 1, 0));
        test.getLevel().setBlockAndUpdate(pos, TANK.get().defaultBlockState());
        var tank = (TankBlockEntity) test.getLevel().getBlockEntity(pos);
        var port = tank.getCapability(ForgeCapabilities.FLUID_HANDLER).orElseThrow(AssertionError::new);
        var player = test.makeMockSurvivalPlayer();
        player.setPos(Vec3.atCenterOf(pos.above()));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(FIELD_FLASK));
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        port.fill(pyrion(1200), EXECUTE);
        for (boolean returning : List.of(false, false, true)) {
            player.setShiftKeyDown(returning);
            if (returning) port.fill(pyrion(tank.fluidCapacity() - tank.fluidAmount() - 250), EXECUTE);
            var click = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit);
            test.assertTrue(MinecraftForge.EVENT_BUS.post(click), "Tank interaction fell through");
            test.assertTrue(amount(player.getMainHandItem()) == (returning ? 750 : 1000)
                    && tank.fluidAmount() == (returning ? tank.fluidCapacity() : 200), "Tank/flask balance");
        }
        test.succeed();
    }

    private static BlockPos table(GameTestHelper test) {
        var pos = test.absolutePos(new BlockPos(0, 1, 0));
        test.getLevel().setBlockAndUpdate(pos, RESEARCH_TABLE.get().defaultBlockState());
        return pos;
    }

    private static Player samples(GameTestHelper test, Item specimen) {
        var player = test.makeMockSurvivalPlayer();
        var inv = player.getInventory();
        inv.setItem(0, new ItemStack(PYRION_STEEL_PLATE.get(), 2));
        inv.setItem(1, new ItemStack(CRUCIBLE.get()));
        inv.setItem(2, new ItemStack(FIELD_FLASK));
        inv.setItem(3, new ItemStack(specimen, 2));
        return player;
    }

    private static void beforeLastBeat(GameTestHelper test, Player player) {
        int duration = activeDuration(player);
        for (int tick = 1; tick < duration; tick++) {
            test.assertTrue(tickResearch(player) && hasActiveResearch(player), "Stopped before the last beat");
        }
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void fiveInfusionsSpendExactlyOneDosePerRun(GameTestHelper test) {
        var pos = table(test);
        record Route(String id, Item sample, Item result) {}
        for (var route : List.of(
                new Route("tide", TIDE_PEARL.get(), TIDE_PLATE.get()),
                new Route("rime", FROST_RESIN.get(), RIME_PLATE.get()),
                new Route("drift", WIND_FLOSS.get(), DRIFT_PLATE.get()),
                new Route("echo", RING_BLOOM_ITEM.get(), ECHO_PLATE.get()),
                new Route("cinder", SULFUR_CRYSTAL.get(), CINDER_PLATE.get()))) {
            var player = samples(test, route.sample());
            var inv = player.getInventory();
            test.assertTrue(!beginResearch(player, pos), "Empty flask accepted");
            reservoir(inv.getItem(2)).fill(pyrion(249), EXECUTE);
            test.assertTrue(!beginResearch(player, pos), "Short flask accepted");
            var flask = new ItemStack(FIELD_FLASK);
            flask.getOrCreateTag().putInt("marker", 7);
            reservoir(flask).fill(pyrion(500), EXECUTE);
            inv.setItem(4, flask);
            for (int run = 1; run <= 2; run++) {
                test.assertTrue(beginResearch(player, pos), "Blocked " + route.id());
                beforeLastBeat(test, player);
                test.assertTrue(amount(inv.getItem(4)) == 250 * (3 - run) && inv.countItem(route.sample()) == 3 - run
                        && inv.countItem(PYRION_STEEL_PLATE.get()) == 3 - run, "Early debit");
                test.assertTrue(tickResearch(player) && !hasActiveResearch(player)
                        && isCompleted(player, new ResourceLocation(PyrionIds.MOD_ID, "research/infuse_" + route.id()))
                        && amount(inv.getItem(2)) == 249 && amount(inv.getItem(4)) == 250 * (2 - run)
                        && inv.getItem(4).getTag().getInt("marker") == 7 && inv.countItem(FIELD_FLASK) == 2
                        && inv.countItem(route.sample()) == 2 - run && inv.countItem(PYRION_STEEL_PLATE.get()) == 2 - run
                        && inv.countItem(CRUCIBLE.get()) == 1 && inv.countItem(SEALED_VIAL.get()) == 0
                        && inv.countItem(route.result()) == run, "Wrong settlement " + route.id() + " #" + run);
            }
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void cancellationKeepsFlaskAndSamples(GameTestHelper test) {
        var pos = table(test);
        var player = samples(test, TIDE_PEARL.get());
        var inv = player.getInventory();
        reservoir(inv.getItem(2)).fill(pyrion(300), EXECUTE);
        test.assertTrue(beginResearch(player, pos), "Failed to start");
        beforeLastBeat(test, player);
        var removed = inv.removeItem(3, 2);
        test.assertTrue(!tickResearch(player) && !hasActiveResearch(player) && amount(inv.getItem(2)) == 300
                && removed.getCount() == 2 && inv.countItem(PYRION_STEEL_PLATE.get()) == 2
                && inv.countItem(TIDE_PLATE.get()) == 0, "Charged a cancelled mixture");
        inv.setItem(3, removed);
        test.assertTrue(beginResearch(player, pos), "Failed to retry");
        beforeLastBeat(test, player);
        reservoir(inv.getItem(2)).drain(51, EXECUTE);
        test.assertTrue(!tickResearch(player) && !hasActiveResearch(player) && amount(inv.getItem(2)) == 249
                && inv.countItem(TIDE_PEARL.get()) == 2 && inv.countItem(PYRION_STEEL_PLATE.get()) == 2
                && inv.countItem(TIDE_PLATE.get()) == 0, "Partial dose paid or rewarded");
        reservoir(inv.getItem(2)).fill(pyrion(51), EXECUTE);
        test.assertTrue(beginResearch(player, pos), "Failed to restart");
        beforeLastBeat(test, player);
        test.assertTrue(tickResearch(player) && !tickResearch(player) && amount(inv.getItem(2)) == 50
                && inv.countItem(TIDE_PEARL.get()) == 1 && inv.countItem(TIDE_PLATE.get()) == 1,
                "Retry must spend 250 mB exactly once");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void lostSlotsCannotBypassPayment(GameTestHelper test) {
        var pos = table(test);
        var player = samples(test, TIDE_PEARL.get());
        var inv = player.getInventory();
        reservoir(inv.getItem(2)).fill(pyrion(300), EXECUTE);
        test.assertTrue(beginResearch(player, pos), "Infusion failed to start");
        beforeLastBeat(test, player);
        player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(ROOT_TAG).remove("input_slots");
        test.assertTrue(!tickResearch(player) && !hasActiveResearch(player)
                && !isCompleted(player, new ResourceLocation(PyrionIds.MOD_ID, "research/infuse_tide"))
                && amount(inv.getItem(2)) == 300 && inv.countItem(PYRION_STEEL_PLATE.get()) == 2
                && inv.countItem(TIDE_PEARL.get()) == 2 && inv.countItem(TIDE_PLATE.get()) == 0,
                "Missing slot data was mistaken for a prepaid infusion");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void fullInventoryDropsOneVialAndOnePlate(GameTestHelper test) {
        var pos = table(test);
        var player = samples(test, PyrionForgeEquipmentRegistries.TIDE_VIAL);
        player.setPos(Vec3.atCenterOf(pos.above()));
        var inv = player.getInventory();
        for (int i = 4; i < inv.items.size(); i++) inv.setItem(i, new ItemStack(Items.STONE, 64));
        test.assertTrue(beginResearch(player, pos), "Bottled route rejected");
        beforeLastBeat(test, player);
        test.assertTrue(tickResearch(player) && !tickResearch(player) && inv.countItem(SEALED_VIAL.get()) == 0
                && inv.countItem(TIDE_PLATE.get()) == 0 && inv.countItem(PyrionForgeEquipmentRegistries.TIDE_VIAL) == 1
                && inv.countItem(PYRION_STEEL_PLATE.get()) == 1, "Overflow overwrote inputs");
        var drops = test.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos.above()).inflate(1));
        for (var item : List.of(SEALED_VIAL.get(), TIDE_PLATE.get())) {
            test.assertTrue(drops.stream().map(ItemEntity::getItem).filter(stack -> stack.is(item))
                    .mapToInt(ItemStack::getCount).sum() == 1, "Missing or duplicated overflow " + item);
        }
        test.succeed();
    }
}
