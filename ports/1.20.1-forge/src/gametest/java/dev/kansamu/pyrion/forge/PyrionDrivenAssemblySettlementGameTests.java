package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.equipment.ForgeEquipmentState;
import dev.kansamu.pyrion.forge.machine.AssemblyTableBlockEntity;
import dev.kansamu.pyrion.forge.machine.WorkshopMachine;
import dev.kansamu.pyrion.forge1201.state.ForgeItemStateAdapter;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.*;
import static dev.kansamu.pyrion.forge.machine.AssemblyTableBlockEntity.materialSlot;
import static dev.kansamu.pyrion.forge.machine.WorkshopMachine.INPUT;
import static dev.kansamu.pyrion.forge.machine.WorkshopMachine.OUTPUT;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionDrivenAssemblySettlementGameTests {
    private static final String BATCH = "pyrion_driven_assembly_settlement";

    @GameTest(template = "empty", batch = BATCH)
    public static void assemblyMenuExposesAllMaterialSlots(GameTestHelper test) {
        var table = place(test);
        var player = test.makeMockPlayer();
        var menu = new dev.kansamu.pyrion.forge.machine.WorkshopMachineMenu(1, player.getInventory(), table);
        test.assertTrue(menu.slots.size() == 47 && menu.getSlot(11).container == player.getInventory(),
                "Wrong start of player inventory");
        for (int cell = 0; cell < 9; cell++) {
            var slot = menu.getSlot(materialSlot(cell));
            test.assertTrue(slot.x == 62 + 18 * (cell % 3) && slot.y == 20 + 18 * (cell / 3),
                    "Misaligned assembly cell " + cell);
        }
        test.succeed();
    }

    private static AssemblyTableBlockEntity place(GameTestHelper test) {
        test.setBlock(BlockPos.ZERO, PyrionForgeMachineRegistries.ASSEMBLY_TABLE);
        return (AssemblyTableBlockEntity) test.getBlockEntity(BlockPos.ZERO);
    }

    private static void tick(GameTestHelper test, AssemblyTableBlockEntity table, int count) {
        for (int i = 0; i < count; i++) {
            WorkshopMachine.serverTick(test.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        }
    }

    private static void fill(GameTestHelper test, AssemblyTableBlockEntity table, int amount) {
        int accepted = table.fluidHandler().fill(new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), amount),
                IFluidHandler.FluidAction.EXECUTE);
        test.assertTrue(accepted == amount, "Could not fill the assembly reservoir");
    }

    private static void insert(GameTestHelper test, AssemblyTableBlockEntity table, int slot, ItemStack stack) {
        var port = table.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElse(null);
        test.assertTrue(port != null && port.insertItem(slot, stack, false).isEmpty(),
                "Sided assembly input rejected " + stack + " at " + slot);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void assemblyBucketAndMaterialFirstFeedSettleOnce(GameTestHelper test) {
        var table = place(test);
        var player = test.makeMockPlayer();
        var pos = table.getBlockPos();
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var hand = InteractionHand.MAIN_HAND;
        var bucket = PyrionForgeFluidRegistries.PYRION_BUCKET.get();
        player.setItemInHand(hand, new ItemStack(bucket));
        table.getBlockState().use(test.getLevel(), player, hand, hit);
        test.assertTrue(player.getMainHandItem().is(Items.BUCKET) && table.fluidAmount() == 1000
                && table.fluid().getFluid() == PyrionForgeFluidRegistries.PYRION.get(), "Bucket did not fill assembly");
        insert(test, table, materialSlot(8), new ItemStack(PyrionForgeRegistries.PYRION_DRIVE_CORE.get()));
        var port = table.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElseThrow(IllegalStateException::new);
        test.assertFalse(port.insertItem(INPUT, new ItemStack(DRIVEN_SWORD), false).isEmpty(),
                "Driven base accepted unrelated fitting materials");
        test.assertFalse(port.insertItem(materialSlot(3), new ItemStack(PyrionForgeRegistries.RING_SPRING.get()), false)
                .isEmpty(), "Mixed repair and fitting materials");
        insert(test, table, materialSlot(3), new ItemStack(PyrionForgeRegistries.RING_RESIN.get()));
        insert(test, table, materialSlot(6), new ItemStack(PyrionForgeRegistries.GLOW_AMBER_ITEM.get()));
        insert(test, table, INPUT, new ItemStack(PYRION_STEEL_SWORD));
        tick(test, table, 160);
        test.assertTrue(table.completedBatches() == 1 && table.fluidAmount() == 250
                && table.getItem(OUTPUT).is(DRIVEN_SWORD) && table.getItem(OUTPUT).getCount() == 1
                && table.getItem(INPUT).isEmpty() && table.getItem(materialSlot(3)).isEmpty()
                && table.getItem(materialSlot(6)).isEmpty() && table.getItem(materialSlot(8)).isEmpty(),
                "Material-first fitting lost ingredients or charged the wrong amount");
        fill(test, table, table.fluidCapacity() - 250 - 999);
        player.setItemInHand(hand, new ItemStack(bucket));
        test.assertTrue(table.getBlockState().use(test.getLevel(), player, hand, hit).consumesAction()
                && player.getMainHandItem().is(bucket) && table.fluidAmount() == table.fluidCapacity() - 999,
                "A partial bucket was accepted or spilled");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void drivenAssemblyFitsAllThirteenSteelBases(GameTestHelper test) {
        var table = place(test);
        Item[][] pairs = {
                {PYRION_STEEL_SWORD, DRIVEN_SWORD}, {PYRION_STEEL_PICKAXE, DRIVEN_PICKAXE},
                {PYRION_STEEL_AXE, DRIVEN_AXE}, {PYRION_STEEL_SHOVEL, DRIVEN_SHOVEL},
                {PYRION_STEEL_HOE, DRIVEN_HOE}, {PYRION_STEEL_SPEAR, DRIVEN_SPEAR},
                {PYRION_STEEL_BOW, DRIVEN_BOW}, {PYRION_STEEL_CROSSBOW, DRIVEN_CROSSBOW},
                {PYRION_STEEL_SHIELD, DRIVEN_SHIELD}, {PYRION_STEEL_HELMET, DRIVEN_HELMET},
                {PYRION_STEEL_CHESTPLATE, DRIVEN_CHESTPLATE}, {PYRION_STEEL_LEGGINGS, DRIVEN_LEGGINGS},
                {PYRION_STEEL_BOOTS, DRIVEN_BOOTS}
        };
        for (Item[] pair : pairs) {
            boolean armor = pair[0] instanceof net.minecraft.world.item.ArmorItem;
            int cost = armor ? 1000 : 750;
            int duration = armor ? 240 : 160;
            ItemStack base = new ItemStack(pair[0]);
            base.setDamageValue(19);
            base.setHoverName(Component.literal("Grove"));
            base.enchant(Enchantments.UNBREAKING, 2);
            base.setRepairCost(7);
            base.getOrCreateTag().putInt(ForgeItemStateAdapter.RESERVOIR_KEY, 500);
            if (armor) base.getOrCreateTag().put("Trim", new CompoundTag());
            if (base.is(PYRION_STEEL_CROSSBOW)) {
                ListTag arrows = new ListTag();
                arrows.add(new ItemStack(Items.ARROW).save(new CompoundTag()));
                base.getOrCreateTag().put("ChargedProjectiles", arrows);
                base.getOrCreateTag().putBoolean("Charged", true);
            }
            insert(test, table, INPUT, base);
            if (armor) {
                insert(test, table, materialSlot(1), new ItemStack(PyrionForgeRegistries.PYRION_FOCUS.get()));
                insert(test, table, materialSlot(4), new ItemStack(PyrionForgeRegistries.GOLEM_CORE.get()));
                insert(test, table, materialSlot(6), new ItemStack(PyrionForgeRegistries.PYRION_STEEL_PLATE.get(), 2));
            } else {
                insert(test, table, materialSlot(8), new ItemStack(PyrionForgeRegistries.GLOW_AMBER_ITEM.get()));
                insert(test, table, materialSlot(0), new ItemStack(PyrionForgeRegistries.RING_RESIN.get()));
                insert(test, table, materialSlot(4), new ItemStack(PyrionForgeRegistries.PYRION_DRIVE_CORE.get()));
            }
            fill(test, table, cost);
            test.assertTrue(table.duration() == duration, "Incorrect fitting duration for " + pair[0]);
            tick(test, table, duration - 1);
            test.assertTrue(table.progress() == duration - 1 && table.getItem(OUTPUT).isEmpty()
                    && table.fluidAmount() == cost && table.getItem(INPUT).is(pair[0]), "Early fitting settlement");
            tick(test, table, 1);
            ItemStack output = table.inventory().extractItem(OUTPUT, 1, false);
            test.assertTrue(output.is(pair[1]) && output.getDamageValue() == 19 && output.isEnchanted()
                    && output.getBaseRepairCost() == 7 && output.getHoverName().getString().equals("Grove")
                    && ForgeEquipmentState.read(output).charge().amount() == 0, "Bad inheritance for " + pair[0]);
            if (armor) test.assertTrue(output.getTag().contains("Trim"), "Armor lost its trim");
            if (output.is(DRIVEN_CROSSBOW)) {
                test.assertTrue(output.getTag().getBoolean("Charged")
                        && output.getTag().getList("ChargedProjectiles", 10).size() == 1, "Lost loaded arrow");
            }
            test.assertTrue(table.fluidAmount() == 0, "Wrong fitting cost");
            for (int slot = 0; slot < table.inventory().getSlots(); slot++) {
                test.assertTrue(table.getItem(slot).isEmpty(), "Unconsumed ingredient or duplicate product");
            }
        }
        test.assertTrue(table.completedBatches() == 13, "Expected one settlement per base");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void drivenAssemblySplitsPlatesAndRejectsInvalidWork(GameTestHelper test) {
        var table = place(test);
        var inv = table.inventory();
        var plate = PyrionForgeRegistries.PYRION_STEEL_PLATE.get();
        insert(test, table, INPUT, new ItemStack(PYRION_STEEL_HELMET));
        insert(test, table, materialSlot(3), new ItemStack(plate, 3));
        insert(test, table, materialSlot(5), new ItemStack(plate));
        insert(test, table, materialSlot(4), new ItemStack(PyrionForgeRegistries.GOLEM_CORE.get(), 2));
        insert(test, table, materialSlot(1), new ItemStack(PyrionForgeRegistries.PYRION_FOCUS.get()));
        fill(test, table, 999);
        tick(test, table, 2);
        test.assertTrue(table.progress() == 0 && table.fluidAmount() == 999, "Started with insufficient Pyrion");
        fill(test, table, 101);
        inv.setStackInSlot(materialSlot(7), new ItemStack(plate));
        tick(test, table, 1);
        test.assertTrue(table.progress() == 0, "Accepted an unused third plate cell");
        inv.setStackInSlot(materialSlot(7), ItemStack.EMPTY);
        inv.setStackInSlot(OUTPUT, new ItemStack(Items.STONE));
        tick(test, table, 1);
        test.assertTrue(table.progress() == 0 && table.fluidAmount() == 1100, "Consumed into blocked output");
        inv.setStackInSlot(OUTPUT, ItemStack.EMPTY);
        tick(test, table, 41);
        table.load(table.saveWithoutMetadata());
        tick(test, table, 199);
        test.assertTrue(table.getItem(OUTPUT).is(DRIVEN_HELMET) && table.fluidAmount() == 100
                && table.getItem(materialSlot(3)).getCount() == 2 && table.getItem(materialSlot(5)).isEmpty()
                && table.getItem(materialSlot(4)).getCount() == 1 && table.completedBatches() == 1,
                "Reload or split-stack settlement lost surplus materials");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void drivenAssemblyInvalidatesChangedInputsBeforeSettlement(GameTestHelper test) {
        var table = place(test);
        insert(test, table, INPUT, new ItemStack(PYRION_STEEL_SWORD));
        insert(test, table, materialSlot(0), new ItemStack(PyrionForgeRegistries.RING_RESIN.get(), 3));
        insert(test, table, materialSlot(1), new ItemStack(PyrionForgeRegistries.PYRION_DRIVE_CORE.get(), 2));
        insert(test, table, materialSlot(2), new ItemStack(PyrionForgeRegistries.GLOW_AMBER_ITEM.get(), 2));
        fill(test, table, 800);
        tick(test, table, 159);
        table.inventory().setStackInSlot(INPUT, new ItemStack(PYRION_STEEL_AXE));
        tick(test, table, 1);
        test.assertTrue(table.progress() == 1 && table.getItem(OUTPUT).isEmpty() && table.fluidAmount() == 800,
                "A different base inherited the previous job");
        var amber = table.inventory().extractItem(materialSlot(2), 2, false);
        tick(test, table, 1);
        test.assertTrue(table.progress() == 0 && table.getItem(materialSlot(0)).getCount() == 3
                && table.getItem(materialSlot(1)).getCount() == 2 && table.fluidAmount() == 800,
                "Incomplete grid advanced or consumed materials");
        insert(test, table, materialSlot(2), amber);
        tick(test, table, 160);
        test.assertTrue(table.getItem(OUTPUT).is(DRIVEN_AXE) && table.completedBatches() == 1
                && table.getItem(materialSlot(0)).getCount() == 2 && table.getItem(materialSlot(1)).getCount() == 1
                && table.getItem(materialSlot(2)).getCount() == 1 && table.fluidAmount() == 50,
                "Replaced job settled incorrectly");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void drivenAssemblyReinforcesOnceAndRepairsWithoutLosingState(GameTestHelper test) {
        var table = place(test);
        var sword = new ItemStack(DRIVEN_SWORD);
        sword.setDamageValue(900);
        ForgeEquipmentState.refill(test.getLevel(), sword, 173);
        ForgeEquipmentState.installModule(test.getLevel(), sword, "amplify");
        insert(test, table, INPUT, sword);
        int slot = materialSlot(5);
        insert(test, table, slot, new ItemStack(PyrionForgeContentCoverageRegistries.STREAK_STEEL_INGOT.get(), 2));
        tick(test, table, 159);
        test.assertTrue(!ForgeEquipmentState.read(table.getItem(INPUT)).reinforced()
                && table.getItem(slot).getCount() == 2, "Reinforced before completion");
        tick(test, table, 1);
        var upgraded = table.inventory().extractItem(OUTPUT, 1, false);
        var state = ForgeEquipmentState.read(upgraded);
        test.assertTrue(state.reinforced() && state.charge().amount() == 173 && state.modules().contains("amplify")
                && upgraded.getDamageValue() == 900 && table.getItem(slot).getCount() == 1, "Bad reinforcement");
        // Leave damage for the gem after the spring restores half the reinforced durability.
        int wear = upgraded.getMaxDamage() - 1;
        upgraded.setDamageValue(wear);
        insert(test, table, INPUT, upgraded);
        tick(test, table, 2);
        test.assertTrue(table.progress() == 0 && table.getItem(slot).getCount() == 1, "Repeated reinforcement");
        table.inventory().setStackInSlot(slot, new ItemStack(PyrionForgeRegistries.RING_SPRING.get(), 2));
        fill(test, table, 500);
        tick(test, table, 160);
        var repaired = table.inventory().extractItem(OUTPUT, 1, false);
        test.assertTrue(repaired.is(DRIVEN_SWORD) && repaired.getMaxDamage() == 2400 && repaired.isDamaged()
                && repaired.getDamageValue() == wear - repaired.getMaxDamage() / 2
                && ForgeEquipmentState.read(repaired).equals(state)
                && table.fluidAmount() == 250 && table.getItem(slot).getCount() == 1, "Wrong spring repair");
        insert(test, table, INPUT, repaired);
        insert(test, table, materialSlot(2), new ItemStack(PyrionForgeContentCoverageRegistries.ICE_GEM.get(), 2));
        tick(test, table, 160);
        var result = table.getItem(OUTPUT);
        test.assertTrue(result.is(DRIVEN_SWORD) && !result.isDamaged() && table.fluidAmount() == 0
                && table.getItem(slot).isEmpty() && table.getItem(materialSlot(2)).getCount() == 1
                && ForgeEquipmentState.read(result).equals(state), "Gem repair lost equipment state or surplus");
        test.succeed();
    }
}
