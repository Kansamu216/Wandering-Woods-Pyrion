package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Two independent inventory runs. Fixtures replace travel and combat, never the tested drops or recipes. */
@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SurvivalPathGameTest {
    private static final class Pack {
        final GameTestHelper test;
        final ServerLevel level;
        final FakePlayer player;

        Pack(GameTestHelper test) {
            this.test = test;
            level = test.getLevel();
            player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "PathCheck"));
            player.setPos(pos(3, 2).getBottomCenter());
            test.assertTrue(player.getInventory().isEmpty() && !player.hasInfiniteMaterials(), "Expected empty survival bag");
        }

        BlockPos pos(int x, int z) { return test.absolutePos(new BlockPos(x, 2, z)); }

        void expect(ItemLike item, int n) {
            int have = player.getInventory().countItem(item.asItem());
            test.assertTrue(have == n, "Expected " + n + " of " + item + ", got " + have);
        }

        void keep(ItemStack stack) {
            test.assertTrue(!stack.isEmpty(), "Empty yield");
            FieldJournal.receive(player, stack);
            player.addItem(stack);
            test.assertTrue(stack.isEmpty(), "Overflow " + stack);
        }

        ItemStack take(ItemLike item, int n) {
            for (var stack : player.getInventory().items)
                if (stack.is(item.asItem()) && stack.getCount() >= n) return stack.split(n);
            throw new AssertionError("Missing " + n + " of " + item);
        }

        void equip(ItemLike item) {
            var hand = player.getMainHandItem();
            if (hand.is(item.asItem())) return;
            var tool = take(item, 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, tool);
            if (!hand.isEmpty()) keep(hand);
        }

        void harvest(Block block, int count) {
            var target = pos(3, 4);
            var state = block.defaultBlockState();
            for (int i = 0; i < count; i++) {
                test.assertTrue(level.setBlockAndUpdate(target, state) && level.getBlockState(target).is(block)
                        && state.canSurvive(level, target) && player.hasCorrectToolForDrops(state), "Cannot harvest " + block);
                var tool = player.getMainHandItem();
                var drops = Block.getDrops(state, level, target, null, player, tool);
                test.assertTrue(!drops.isEmpty() && level.destroyBlock(target, false, player), "No drops " + block);
                tool.mineBlock(level, state, target, player);
                drops.forEach(this::keep);
            }
        }

        void craft(ItemLike expected, int width, ItemLike... slots) {
            var grid = new ItemStack[slots.length];
            for (int i = 0; i < slots.length; i++)
                grid[i] = slots[i] == null ? ItemStack.EMPTY : take(slots[i], 1);
            var product = SurvivalSurvey.craft(test, width, grid);
            test.assertTrue(product.is(expected.asItem()), "Expected " + expected + ", got " + product);
            keep(product);
        }

        void pick(ItemLike tool, ItemLike head) {
            craft(tool, 3, head,head,head, null,Items.STICK,null, null,Items.STICK,null);
            equip(tool);
        }

        void collect(EntityType<? extends Mob> type) {
            var boss = test.spawn(type, new BlockPos(6, 2, 4));
            boss.setHealth(0);
            boss.die(boss.damageSources().playerAttack(player));
            for (var drop : level.getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(1))) {
                var stack = drop.getItem();
                drop.discard();
                keep(stack);
            }
            boss.discard();
        }

        void forge(ForgingTable table, int cost, ItemLike product, int count, ItemLike... ingredients) {
            for (int i = 0; i < ingredients.length; i++)
                test.assertTrue(table.automation.insertItem(i, take(ingredients[i], 1), false).isEmpty(),
                        "Feed rejected " + ingredients[i]);
            test.assertTrue(table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), cost), FluidAction.EXECUTE) == cost,
                    "Fuel rejected for " + product);
            for (int tick = 0; tick < 240 && table.inventory.getItem(ForgingTable.OUTPUT).isEmpty(); tick++) {
                ExpeditionSurvey.crank(test, table.getBlockPos(), tick);
                ForgingTable.tick(level, table.getBlockPos(), table.getBlockState(), table);
            }
            var result = table.automation.extractItem(ForgingTable.OUTPUT, 64, false);
            test.assertTrue(result.is(product.asItem()) && result.getCount() == count
                    && table.inventory.isEmpty() && table.data.get(0) == 0, "Failed batch " + product + " got " + result);
            keep(result);
        }
    }

    @GameTest(template = "root_walk_test")
    public static void emptyBagToCompassAndGate(GameTestHelper test) {
        var bag = new Pack(test);
        var p = Items.OAK_PLANKS;
        bag.harvest(Blocks.OAK_LOG, 3);
        for (int i = 0; i < 3; i++) bag.craft(p, 1, Items.OAK_LOG);
        bag.craft(Items.CRAFTING_TABLE, 2, p,p,p,p);
        SurvivalSurvey.install(test, bag.pos(1, 1), Blocks.CRAFTING_TABLE.defaultBlockState(), bag.take(Items.CRAFTING_TABLE, 1));
        for (int i = 0; i < 2; i++) bag.craft(Items.STICK, 1, p,p);
        bag.pick(Items.WOODEN_PICKAXE, p);
        var c = Items.COBBLESTONE;
        bag.harvest(Blocks.STONE, 3);
        bag.pick(Items.STONE_PICKAXE, c);
        bag.harvest(Blocks.STONE, 8);
        bag.craft(Items.FURNACE, 3, c,c,c, c,null,c, c,c,c);
        var ovenPos = bag.pos(1, 3);
        SurvivalSurvey.install(test, ovenPos, Blocks.FURNACE.defaultBlockState(), bag.take(Items.FURNACE, 1));
        var oven = (AbstractFurnaceBlockEntity) bag.level.getBlockEntity(ovenPos);
        bag.harvest(Blocks.COAL_ORE, 2);
        bag.harvest(Blocks.IRON_ORE, 3);
        oven.setItem(1, bag.take(Items.COAL, 2));
        bag.keep(SurvivalSurvey.smelt(test, oven, bag.take(Items.RAW_IRON, 3), Items.IRON_INGOT));
        bag.pick(Items.IRON_PICKAXE, Items.IRON_INGOT);
        bag.harvest(Blocks.DIAMOND_ORE, 1);
        bag.harvest(Blocks.COPPER_ORE, 1);
        bag.harvest(Pyrion.ORE.get(), 6);
        var copper = Items.COPPER_INGOT;
        var crystal = Pyrion.CRYSTAL.get();
        bag.keep(SurvivalSurvey.smelt(test, oven, bag.take(Items.RAW_COPPER, 2), copper));
        bag.keep(SurvivalSurvey.smelt(test, oven, bag.take(Pyrion.RAW.get(), 6), crystal));

        var red = WorkshopTrees.REDHEART.log.get();
        var jade = WorkshopTrees.JADEVEIN.log.get();
        var plank = WorkshopTrees.REDHEART.planks.get();
        bag.harvest(red, 7);
        bag.harvest(jade, 5);
        bag.craft(plank, 1, red);
        bag.craft(WorkshopTrees.JADEVEIN.planks.get(), 1, jade);
        bag.craft(Pyrion.COMPASS.get(), 3, null,copper,null, plank,crystal,plank, null,copper,null);
        bag.craft(Pyrion.TOTEM.get(), 2, Items.STICK, crystal);
        bag.craft(Pyrion.GROVE_SILL.get(), 3, null,crystal,null, crystal,Items.DIAMOND,crystal, null,crystal,null);
        var sill = bag.pos(4, 11);
        for (int y = 0; y <= 4; y++) for (int x = -1; x <= 2; x++) {
            var block = GroveFrame.material(x, y);
            if (block == null || block == Blocks.AIR) continue;
            var state = block.defaultBlockState();
            if (y == 4) state = state.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            SurvivalSurvey.install(test, sill.east(x).above(y), state, bag.take(block, 1));
        }
        test.assertTrue(GroveFrame.matches(bag.level, sill), "Incomplete gate");
        bag.expect(Pyrion.COMPASS.get(), 1);
        bag.expect(Pyrion.TOTEM.get(), 1);
        bag.expect(crystal, 0);
        bag.expect(copper, 0);
        bag.expect(Items.DIAMOND, 0);
        bag.expect(red, 0);
        bag.expect(jade, 0);
        System.out.println("EXPEDITION rc_path=empty compass=1 totem=1 gate=1 crystalsSpent=6");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void fiveRewardsBackToWorkshop(GameTestHelper test) {
        var bag = new Pack(test);
        bag.level.setBlockAndUpdate(bag.pos(3, 4).below(), Pyrion.GOLDEN_SOD.get().defaultBlockState());
        bag.keep(new ItemStack(Items.IRON_PICKAXE));
        bag.equip(Items.IRON_PICKAXE);
        bag.harvest(Pyrion.RING_ORE.get(), 1);
        bag.harvest(Pyrion.WIND_FLAX.get(), 1);
        bag.harvest(Pyrion.RESIN_ICE.get(), 1);
        bag.harvest(HorizonMaterials.SULFUR_CRUST.get(), 1);
        bag.harvest(Pyrion.PEARL_REEF.get(), 2);

        bag.collect(WoodlandFauna.STAG.get());
        bag.collect(WoodlandFauna.GOLEM.get());
        var crown = Pyrion.SHED_CROWN.get();
        var core = Pyrion.GOLEM_CORE.get();
        var plate = Pyrion.STEEL_PLATE.get();
        var gear = Pyrion.PRECISION_TRANSMISSION.get();
        var pearl = Pyrion.TIDE_PEARL.get();
        var spring = Pyrion.REED_SPRING.get();
        bag.expect(crown, 2);
        bag.expect(core, 1);
        bag.expect(plate, 1);
        bag.expect(gear, 1);
        bag.expect(Pyrion.FOCUS.get(), 1);
        bag.expect(pearl, 2);
        int marks = 0;
        for (var site : new LossaTrials[]{LossaTrials.GUARD, LossaTrials.EEL, LossaTrials.MARLIN}) {
            LossaSeals.reward(bag.player, site, true);
            bag.expect(LossaSeals.relic(site), 1);
            marks++;
            test.assertTrue(LossaSeals.count(FieldJournal.discoveries(bag.player)) == marks, "Missing seal " + site);
        }

        // Only supply workshop stock. The stag pays for the hub and the golem for the transmission and ring iron.
        var copper = Items.COPPER_INGOT;
        var plank = Items.OAK_PLANKS;
        var stick = Items.STICK;
        var ring = Pyrion.RING_INGOT.get();
        var frame = Pyrion.FRAME.get();
        bag.keep(new ItemStack(copper, 4));
        bag.keep(new ItemStack(plank, 2));
        bag.keep(new ItemStack(stick, 2));
        bag.craft(Pyrion.HUB.get(), 3, copper,plank,copper, stick,crown,stick, copper,plank,copper);
        bag.expect(crown, 1);
        bag.expect(Pyrion.HUB.get(), 1);
        bag.keep(new ItemStack(plate, 1));
        bag.keep(new ItemStack(frame, 2));
        bag.keep(new ItemStack(Items.CRAFTING_TABLE));
        bag.keep(new ItemStack(Pyrion.TANK.get()));
        bag.craft(Pyrion.ASSEMBLY_TABLE.get(), 3, plate,gear,plate, ring,Items.CRAFTING_TABLE,ring,
                frame,Pyrion.TANK.get(),frame);
        bag.expect(gear, 0);
        bag.expect(plate, 0);
        var station = bag.pos(10, 10);
        SurvivalSurvey.install(test, station, Pyrion.ASSEMBLY_TABLE.get().defaultBlockState(),
                bag.take(Pyrion.ASSEMBLY_TABLE.get(), 1));
        DriveGameTest.crank(bag.level, station.west(2));

        var bench = bag.pos(4, 10);
        SurvivalSurvey.install(test, bench, Pyrion.FORGING_TABLE.get().defaultBlockState(), new ItemStack(Pyrion.FORGING_TABLE.get()));
        DriveGameTest.crank(bag.level, bench.west(2));
        var forge = (ForgingTable) bag.level.getBlockEntity(bench);
        bag.forge(forge, 500, spring, 4, Pyrion.RAW_RING.get(), Pyrion.WIND_FLOSS.get(),
                Pyrion.FROST_RESIN.get(), HorizonMaterials.SULFUR.get());
        bag.keep(new ItemStack(plate, 3));
        bag.forge(forge, 1000, core, 2, core,spring,pearl,plate);
        bag.forge(forge, 750, Pyrion.TIDE_CONCH.get(), 1, pearl,Pyrion.TWIN_CREST.get(),
                Pyrion.SLUICE_PIN.get(),Pyrion.STORM_BARB.get());
        bag.expect(pearl, 0);
        bag.expect(spring, 3);
        bag.expect(core, 2);
        for (var site : LossaTrials.SITES) bag.expect(LossaSeals.relic(site), 0);
        test.assertTrue(LossaSeals.count(FieldJournal.discoveries(bag.player)) == 3, "Forging erased seals");

        var table = (AssemblyTable) bag.level.getBlockEntity(station);
        test.assertTrue(table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 1000), FluidAction.EXECUTE) == 1000,
                "Assembly fuel rejected");
        table.inventory.setItem(0, new ItemStack(SteelGear.BOOTS.get()));
        table.inventory.setItem(1, bag.take(core, 1));
        table.inventory.setItem(2, bag.take(plate, 2));
        table.inventory.setItem(3, bag.take(Pyrion.FOCUS.get(), 1));
        table.start(EquipmentAssembly.Operation.ASSEMBLE);
        for (int i = 0; i < 240; i++) {
            ExpeditionSurvey.crank(test, station, i);
            AssemblyTable.tick(bag.level, station, table.getBlockState(), table);
        }
        bag.keep(table.inventory.removeItem(EquipmentAssembly.OUTPUT, 1));
        test.assertTrue(table.inventory.isEmpty() && table.data.get(0) == 0, "Assembly leftovers");
        bag.expect(SteelGear.DRIVEN_BOOTS.get(), 1);
        bag.expect(Pyrion.TIDE_CONCH.get(), 1);
        bag.expect(core, 1);
        bag.expect(plate, 0);
        bag.expect(Pyrion.FOCUS.get(), 0);
        var discoveries = FieldJournal.discoveries(bag.player);
        test.assertTrue(discoveries.contains("sail_hub") && discoveries.contains("tide_conch"),
                "Workshop results missing from field journal");
        System.out.println("EXPEDITION rc_path=return seals=3 hub=1 conch=1 drivenBoots=1 spareCore=1 liquidSpent=3250");
        test.succeed();
    }
}
