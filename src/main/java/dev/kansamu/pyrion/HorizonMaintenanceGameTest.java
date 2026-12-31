package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class HorizonMaintenanceGameTest {
    private static ForgingTable forge(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var frame = Pyrion.FORGING_TABLE.get();
        level.setBlockAndUpdate(pos, frame.defaultBlockState());
        frame.setPlacedBy(level, pos, frame.defaultBlockState(), null, ItemStack.EMPTY);
        DriveGameTest.crank(level, pos.west(2));
        return (ForgingTable) level.getBlockEntity(pos);
    }

    private static void feed(GameTestHelper test, ForgingTable table, ItemStack... inputs) {
        for (var stack : inputs) {
            test.assertTrue(ItemHandlerHelper.insertItemStacked(table.automation, stack, false).isEmpty(),
                    "Rejected automatic feed of " + stack);
        }
    }

    private static void run(ForgingTable table, int ticks) {
        for (int i = 0; i < ticks; i++) {
            ForgingTable.tick(table.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        }
    }

    @GameTest(template = "kiln_test")
    public static void journalFollowsRegionalBatches(GameTestHelper test) {
        var level = test.getLevel();
        var arrival = new WorkshopGuide.Progress(0, 0L, "", "", true, List.of("woods"));
        var locked = new JournalRecipes(level, arrival);
        var nodes = GuideRoute.archive(arrival).stream().flatMap(section -> section.nodes().stream()).toList();
        for (var study : List.of(FieldStudy.DRIFT, FieldStudy.RIME, FieldStudy.CINDER)) {
            var region = study.infusion;
            var drink = new ItemStack(region.vial.get());
            var topic = nodes.stream().filter(node -> node.study() == study).findFirst().orElseThrow();
            var sample = nodes.stream().filter(node -> node.essence() == region.essence()).findFirst().orElseThrow();
            test.assertTrue(locked.making(drink).isEmpty()
                    && locked.pagesFor(topic).stream().noneMatch(page -> page.result().is(drink.getItem())),
                    "Unstudied drink in the journal for " + study);
            var learned = new WorkshopGuide.Progress(0, 0L, "", "", true, List.of("woods", region.essence().key()));
            var book = new JournalRecipes(level, learned);
            var batch = book.making(drink).stream().filter(page -> page.layout() == JournalRecipes.Layout.FORGE)
                    .findFirst().orElseThrow();
            var cells = batch.cells();
            test.assertTrue(batch.station().is(Pyrion.FORGING_TABLE.get().asItem()) && batch.fluid() == 250
                    && batch.result().getCount() == 6 && cells.size() == 4
                    && cells.get(0).ingredient().test(new ItemStack(region.plate.get()))
                    && cells.get(1).ingredient().test(new ItemStack(region.essence().vial.get()))
                    && cells.get(2).ingredient().test(new ItemStack(Pyrion.GLOW_AMBER.get()))
                    && cells.get(3).ingredient().test(new ItemStack(Pyrion.VIAL.get())) && cells.get(3).count() == 5,
                    "Wrong batch diagram for " + study);
            var plates = book.making(new ItemStack(region.plate.get()));
            for (var entry : List.of(topic, sample)) {
                var pages = book.pagesFor(entry);
                test.assertTrue(plates.size() == 2 && pages.containsAll(plates) && pages.contains(batch)
                        && pages.stream().distinct().count() == pages.size(), "Missing or duplicate source for " + entry.key());
            }
        }
        for (var study : List.of(FieldStudy.TIDE, FieldStudy.DRIFT, FieldStudy.RIME, FieldStudy.CINDER)) {
            var topic = nodes.stream().filter(node -> node.study() == study).findFirst().orElseThrow();
            var recipes = locked.pagesFor(topic);
            test.assertTrue(recipes.stream().filter(page -> page.result().is(Pyrion.FOCUS.get())
                    && page.result().getCount() == 2 && page.fluid() == 500).count() == 1,
                    "Missing four-region focus before brewing research " + study);
            test.assertTrue(recipes.stream().anyMatch(page -> page.result().is(Pyrion.REED_SPRING.get())
                    && page.result().getCount() == 4) == (study != FieldStudy.TIDE),
                    "Regional spring inputs do not match " + study);
        }
        var springs = locked.making(new ItemStack(Pyrion.REED_SPRING.get()));
        test.assertTrue(springs.stream().map(page -> page.result().getCount()).sorted().toList().equals(List.of(2, 4, 8))
                && locked.chapter("outfitting").containsAll(springs)
                && locked.chapter("gather").stream().anyMatch(page -> page.result().is(Pyrion.REED_SPRING.get())
                        && page.result().getCount() == 4 && page.cells().size() == 4 && page.fluid() == 500),
                "Missing spring source or incorrect regional price");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void singleRegionExpeditionBatches(GameTestHelper test) {
        var table = forge(test);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        for (var region : List.of(Infusion.DRIFT, Infusion.RIME, Infusion.CINDER)) {
            var essence = region.essence();
            var raw = new ItemStack(region.sample.get());
            test.assertTrue(Alchemy.recipes().extract(raw, essence.tool) == essence, "Missing local sample " + region);
            feed(test, table, new ItemStack(Pyrion.VIAL.get(), 4), new ItemStack(Pyrion.GLOW_AMBER.get()),
                    new ItemStack(region.plate.get()));
            var wrong = region == Infusion.DRIFT ? Infusion.RIME : Infusion.DRIFT;
            test.assertFalse(table.automation.insertItem(1, new ItemStack(wrong.essence().vial.get()), true).isEmpty(),
                    "Mixed regional plate and sample");
            feed(test, table, new ItemStack(essence.vial.get()));
            table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 250), FluidAction.EXECUTE);
            run(table, 120);
            test.assertTrue(table.data.get(0) == 250 && table.data.get(1) == 0
                    && table.inventory.getItem(ForgingTable.OUTPUT).isEmpty(), "Missing fifth bottle ignored");
            feed(test, table, new ItemStack(Pyrion.VIAL.get()));
            run(table, 120);
            var batch = table.automation.extractItem(ForgingTable.OUTPUT, 64, false);
            test.assertTrue(ItemStack.matches(batch, new ItemStack(region.vial.get(), 6))
                    && table.inventory.isEmpty() && table.data.get(0) == 0, "Incorrect batch payment for " + region);

            var hand = InteractionHand.MAIN_HAND;
            player.setItemInHand(hand, batch);
            var effect = switch (region) {
                case DRIFT -> MobEffects.SLOW_FALLING;
                case RIME -> MobEffects.REGENERATION;
                case CINDER -> MobEffects.FIRE_RESISTANCE;
                default -> throw new AssertionError(region);
            };
            // Five empties plus the sealed extract account for all six bottles.
            for (int used = 1; used <= 6; used++) {
                if (region == Infusion.RIME) player.setTicksFrozen(100);
                player.getItemInHand(hand).use(test.getLevel(), player, hand);
                test.assertTrue(player.hasEffect(effect) && player.getTicksFrozen() == 0
                        && player.getInventory().countItem(region.vial.get()) == 6 - used
                        && player.getInventory().countItem(Pyrion.VIAL.get()) == used,
                        "Wrong effect or bottle return after dose " + used + " of " + region);
                player.removeEffect(effect);
                player.getCooldowns().removeCooldown(region.vial.get());
            }
            player.getInventory().clearContent();
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void fiveRegionsSupplyOneSuit(GameTestHelper test) {
        var table = forge(test);
        var pearl = Pyrion.TIDE_PEARL.get();
        var focus = Pyrion.FOCUS.get();
        var core = Pyrion.GOLEM_CORE.get();
        var first = new ItemStack(core);
        for (int i = 0; i < 3; i++) {
            feed(test, table, first.split(1), new ItemStack(Pyrion.REED_SPRING.get()),
                    new ItemStack(pearl), new ItemStack(Pyrion.STEEL_PLATE.get()));
            table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 999), FluidAction.EXECUTE);
            run(table, 200);
            test.assertTrue(table.data.get(0) == 999 && table.data.get(1) == 0
                    && table.inventory.getItem(0).is(core), "Short batch consumed core or fuel");
            table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 1), FluidAction.EXECUTE);
            run(table, 200);
            var pair = table.automation.extractItem(ForgingTable.OUTPUT, 64, false);
            test.assertTrue(ItemStack.matches(pair, new ItemStack(core, 2)) && table.inventory.isEmpty()
                    && table.data.get(0) == 0, "Incorrect core balance");
            if (first.isEmpty()) first = pair;
            else first.grow(pair.getCount());
        }
        test.assertTrue(first.getCount() == 4, "One trophy should fund exactly four cores in three runs");
        feed(test, table, new ItemStack(pearl), new ItemStack(Pyrion.WIND_FLOSS.get()),
                new ItemStack(Pyrion.FROST_RESIN.get()), new ItemStack(HorizonMaterials.SULFUR.get()));
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 500), FluidAction.EXECUTE);
        run(table, 140);
        var pair = table.automation.extractItem(ForgingTable.OUTPUT, 64, false);
        test.assertTrue(ItemStack.matches(pair, new ItemStack(focus, 2))
                && table.inventory.isEmpty() && table.data.get(0) == 0, "Wrong focus batch");
        System.out.println("EQUIPMENT workshop cores=" + first.getCount() + " focus=" + pair.getCount());
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void reinforcedReservoirRoundTrip(GameTestHelper test) {
        for (var item : List.of(SteelGear.DRIVEN_HELMET.get(), DrivenTools.SWORD.get(), PyrionShield.DRIVEN.get(),
                HuntingGear.DRIVEN_CROSSBOW.get(), DrivenTools.PICKAXE.get())) {
            var tank = new FluidTank(1700);
            tank.setFluid(new FluidStack(Pyrion.SOURCE.get(), 1700));
            var base = new ItemStack(item);
            GearCharge.refill(base, tank);
            var gear = GearCharge.reinforce(base);
            test.assertTrue(GearCharge.stored(gear) == 1000 && GearCharge.capacity(gear) == 1500, "Free fuel on upgrade");
            GearCharge.refill(gear, tank);
            var registry = test.getLevel().registryAccess();
            var saved = ItemStack.parse(registry, gear.save(registry)).orElseThrow();
            test.assertTrue(GearCharge.state(saved, 0, 0).amount() == 1500 && GearCharge.stored(saved) == 1500
                    && tank.getFluidAmount() == 200, "Reservoir truncated on load");
            test.assertTrue(GearCharge.spend(saved, 1200, 1) && GearCharge.stored(saved) == 300,
                    "Reinforced reserve inaccessible");
        }
        test.assertTrue(CrownStone.resonance(new ItemStack(HuntingGear.SPEAR.get())) == 20
                && CrownStone.resonance(new ItemStack(HuntingGear.DRIVEN_SPEAR.get())) == 30, "Missing spear opening");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void regionalSpringsRestoreDrivenGear(GameTestHelper test) {
        var level = test.getLevel();
        var table = forge(test);
        feed(test, table, new ItemStack(HorizonMaterials.SULFUR.get()), new ItemStack(Pyrion.FROST_RESIN.get()),
                new ItemStack(Pyrion.WIND_FLOSS.get()), new ItemStack(Pyrion.RAW_RING.get()));
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 499), FluidAction.EXECUTE);
        run(table, 150);
        test.assertTrue(table.data.get(1) == 0 && table.data.get(0) == 499, "Short forge batch advanced");
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 1), FluidAction.EXECUTE);
        run(table, 150);
        var springs = table.automation.extractItem(ForgingTable.OUTPUT, 64, false);
        test.assertTrue(ItemStack.matches(springs, new ItemStack(Pyrion.REED_SPRING.get(), 4))
                && table.inventory.isEmpty() && table.data.get(0) == 0, "Wrong spring batch");

        var gear = GearModule.with(new ItemStack(SteelGear.DRIVEN_CHEST.get()), new ItemStack(InlayCore.FLIGHT.get()));
        gear.set(DataComponents.CUSTOM_NAME, Component.literal("Loft"));
        gear.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 2);
        var tank = new FluidTank(173);
        tank.setFluid(new FluidStack(Pyrion.SOURCE.get(), 173));
        GearCharge.refill(gear, tank);
        var job = new EquipmentAssembly();
        job.setInput(9, springs);
        for (var gem : List.of(RegionalCraft.Gem.WIND, RegionalCraft.Gem.ICE, RegionalCraft.Gem.GARNET)) {
            var damaged = gear.copy();
            damaged.setDamageValue(damaged.getMaxDamage() - 1);
            job.setInput(0, damaged);
            job.setInput(1, new ItemStack(gem.item.get(), 2));
            job.fill(249, false);
            var preview = job.preview(level);
            test.assertTrue(preview.missing() == 1 && ItemStack.matches(preview.result(), gear) && !job.start(level),
                    "Incorrect full repair preview or price for " + gem);
            job.fill(1, false);
            test.assertTrue(job.start(level) && !job.setInput(1, ItemStack.EMPTY), "Repair did not lock inputs");
            job.tick(level, 64, false);
            job.load(job.save(level.registryAccess()), level.registryAccess());
            job.tick(level, 0, false);
            test.assertTrue(job.active() && job.progress() == 64 && job.stored() == 250, "Unpowered repair changed");
            for (int i = 1; i < 80; i++) job.tick(level, 64, false);
            gear = job.removeItem(EquipmentAssembly.OUTPUT, 1);
            springs.shrink(1);
            test.assertTrue(ItemStack.matches(gear, preview.result()) && job.item(EquipmentAssembly.RETURN).isEmpty()
                    && job.stored() == 0 && job.item(1).getCount() == 1 && ItemStack.matches(job.item(9), springs),
                    "Repair lost gear data, copied a core or mischarged " + gem);
            job.setInput(0, gear);
            test.assertTrue(job.preview(level).result().isEmpty(), "Full durability still accepts a gem");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void maintenanceRejectsMixedInputs(GameTestHelper test) {
        var level = test.getLevel();
        var job = new EquipmentAssembly();
        job.fill(500, false);
        var tool = new ItemStack(DrivenTools.PICKAXE.get());
        tool.setDamageValue(1300);
        job.setInput(0, tool);
        job.setInput(1, new ItemStack(Pyrion.REED_SPRING.get()));
        test.assertFalse(job.start(level), "Plain spring repaired unreinforced gear");
        job.setInput(0, GearCharge.reinforce(tool));
        for (var extra : List.of(RegionalCraft.Gem.JADE.item.get(), Pyrion.REED_SPRING.get(),
                RegionalCraft.STEEL.get(), InlayCore.AMPLIFY.get())) {
            job.setInput(5, new ItemStack(extra));
            test.assertFalse(job.start(level), "Spring accepted unrelated input " + extra);
        }
        job.setInput(5, new ItemStack(RegionalCraft.Gem.ICE.item.get()));
        job.setInput(8, new ItemStack(RegionalCraft.Gem.WIND.item.get()));
        test.assertFalse(job.start(level), "Accepted two different gems");
        job.setInput(8, ItemStack.EMPTY);
        var steel = new ItemStack(SteelGear.PICKAXE.get());
        steel.setDamageValue(20);
        job.setInput(0, steel);
        test.assertFalse(job.start(level), "Repair bypassed driven conversion");
        job.setInput(0, GearCharge.reinforce(tool));
        test.assertTrue(job.preview(level).result().getDamageValue() == 0 && job.start(level),
                "Gem after spring failed to restore reinforced tool");
        for (int i = 0; i < 80; i++) job.tick(level, 64, false);
        var repaired = job.removeItem(EquipmentAssembly.OUTPUT, 1);
        test.assertTrue(repaired.is(DrivenTools.PICKAXE.get()) && GearCharge.reinforced(repaired)
                && !repaired.isDamaged() && job.stored() == 250 && job.item(1).isEmpty() && job.item(5).isEmpty(),
                "Full repair changed reinforcement or payment");
        test.succeed();
    }
}
