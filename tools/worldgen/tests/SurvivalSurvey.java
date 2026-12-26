package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SurvivalSurvey {
    // Supply vanilla stations, sticks, field materials, brewed materials, and boss drops.
    // Hammer strikes use separate game ticks. Machines tick synchronously with a crank turn every four ticks.
    private static final int COAL = 34;

    @GameTest(template = "root_walk_test", timeoutTicks = 400)
    public static void oreToChargedEquipment(GameTestHelper test) {
        var coal = new ItemStack(Items.COAL, COAL);
        var ovenPos = new BlockPos(1, 2, 1);
        test.setBlock(ovenPos, Blocks.FURNACE);
        var oven = (AbstractFurnaceBlockEntity) test.getBlockEntity(ovenPos);
        // The furnace keeps burning while the player hammers the six copper sheets.
        oven.setItem(1, coal.split(14));
        var iron = smelt(test, oven, new ItemStack(Items.RAW_IRON, 28), Items.IRON_INGOT);
        var copper = smelt(test, oven, new ItemStack(Items.RAW_COPPER, 17), Items.COPPER_INGOT);
        var sticks = new ItemStack(Items.STICK, 12);
        var blank = ItemStack.EMPTY;
        var anvil = craft(test, 3, iron, iron, iron, blank, new ItemStack(Blocks.OAK_LOG), blank);
        var hammer = craft(test, 3, iron, sticks, iron, blank, sticks, blank);
        test.assertTrue(anvil.is(Pyrion.ANVIL.get().asItem()) && anvil.getCount() == 1
                && hammer.is(Pyrion.HAMMER.get()) && hammer.getCount() == 1, "Starter tools");
        var pos = new BlockPos(3, 2, 1);
        install(test, test.absolutePos(pos), Pyrion.ANVIL.get().defaultBlockState(), anvil);
        var work = (BenchAnvil.Work) test.getBlockEntity(pos);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(work.getBlockPos().above().getBottomCenter());
        player.setXRot(90);
        var hand = InteractionHand.MAIN_HAND;
        var plates = new SimpleContainer(2);
        var sequence = test.startSequence();
        for (int i = 0; i < 6; i++) {
            var stock = copper;
            var job = BenchAnvil.Job.COPPER;
            sequence.thenExecute(() -> {
                int before = stock.getCount();
                player.setItemInHand(hand, stock);
                test.useBlock(pos, player);
                test.assertTrue(stock.getCount() == before - 1 && work.workable() && work.piece().getCount() == 1,
                        "Anvil must take one ingot for " + job);
                player.setItemInHand(hand, hammer);
                test.useBlock(pos, player);
                test.assertTrue(player.isUsingItem(), "Hammer did not engage for " + job);
            });
            for (int blow = 0; blow < job.hits; blow++) {
                int elapsed = SmithingHammer.IMPACT + blow * SmithingHammer.CYCLE;
                sequence.thenExecuteAfter(blow == 0 ? SmithingHammer.IMPACT : SmithingHammer.CYCLE, () -> {
                    int damage = hammer.getDamageValue();
                    hammer.getItem().onUseTick(test.getLevel(), player, hammer, hammer.getUseDuration(player) - elapsed);
                    test.assertTrue(hammer.getDamageValue() == damage + 1, "Missed hammer strike for " + job);
                });
            }
            sequence.thenExecuteAfter(SmithingHammer.CYCLE - SmithingHammer.IMPACT, () -> {
                player.stopUsingItem();
                player.setItemInHand(hand, ItemStack.EMPTY);
                test.useBlock(pos, player);
                var result = player.getMainHandItem();
                test.assertTrue(work.piece().isEmpty() && result.is(job.result) && result.getCount() == 1,
                        "Empty hand must collect one plate for " + job);
                test.assertTrue(plates.addItem(result.split(1)).isEmpty(), "No space for " + job);
            });
        }
        sequence.thenExecute(() -> {
            test.assertTrue(hammer.getDamageValue() == 12 && iron.getCount() == 23 && copper.getCount() == 11
                    && plates.countItem(Pyrion.COPPER_PLATE.get()) == 6,
                    "Hand-forged plate balance");
            buildWorkshop(test, oven, coal, iron, copper, sticks, plates);
        }).thenSucceed();
    }

    private static void buildWorkshop(GameTestHelper test, AbstractFurnaceBlockEntity oven, ItemStack coal,
                                      ItemStack iron, ItemStack copper, ItemStack sticks, SimpleContainer plates) {
        var level = test.getLevel();
        int workshopOre = 37, gateOre = 4;
        var crystals = smelt(test, oven, new ItemStack(Pyrion.RAW.get(), workshopOre), Pyrion.CRYSTAL.get());
        var totem = craft(test, 2, sticks, crystals);
        test.assertTrue(totem.is(Pyrion.TOTEM.get()), "Crystal totem recipe");
        var blank = ItemStack.EMPTY;
        var wood = new ItemStack(WorkshopTrees.JADEVEIN.log.get(), 3);
        var frames = ItemStack.EMPTY;
        for (int i = 0; i < 3; i++) {
            var planks = craft(test, 1, wood);
            var pair = craft(test, 3, planks, blank, planks, sticks, blank, sticks, planks, blank, planks);
            test.assertTrue(planks.isEmpty() && pair.is(Pyrion.FRAME.get()) && pair.getCount() == 2, "Frame yield");
            if (frames.isEmpty()) frames = pair;
            else frames.grow(pair.getCount());
        }
        var clay = new ItemStack(Items.CLAY_BALL, 4);
        var sand = new ItemStack(Blocks.SAND, 8);
        var glass = smelt(test, oven, sand.split(4), Items.GLASS);
        var first = craft(test, 2, clay, clay, sand, sand);
        var second = craft(test, 2, clay, clay, sand, sand);
        test.assertTrue(first.is(Pyrion.GREEN_BRICK.get()) && ItemStack.isSameItemSameComponents(first, second)
                && first.getCount() == 4 && second.getCount() == 4 && clay.isEmpty() && sand.isEmpty(), "Clay and sand yield");
        first.grow(second.getCount());
        var bricks = smelt(test, oven, first, Pyrion.FIREBRICK.get());
        var gateCrystals = smelt(test, oven, new ItemStack(Pyrion.RAW.get(), gateOre), Pyrion.CRYSTAL.get());
        gateMaterials(test, gateCrystals);
        var ringIron = smelt(test, oven, new ItemStack(Pyrion.RAW_RING.get(), 6), Pyrion.RING_INGOT.get());
        test.assertTrue(oven.isEmpty(), "Unspent furnace stock");
        var sheets = plates.removeItemType(Pyrion.COPPER_PLATE.get(), 6);
        var kiln = craft(test, 3, bricks, copper, bricks, copper, new ItemStack(Blocks.FURNACE), copper,
                bricks, copper, bricks);
        var glue = new ItemStack(WorkshopMaterials.GLUE.get(), WorkshopMaterials.yieldCount(WorkshopMaterials.GLUE.get()));
        var vessel = tankRecipe(test, frames, sheets, glass, glue);
        var pipes = craft(test, 3, copper, glue, copper);
        test.assertTrue(glue.isEmpty() && pipes.is(Pyrion.PIPE.get().asItem()) && pipes.getCount() == 6,
                "One batch of glue must seal a tank and six pipes");
        var spareTank = tankRecipe(test, frames, sheets, glass, new ItemStack(WorkshopMaterials.GLUE.get()));
        var blast = craft(test, 3, bricks, iron, bricks, crystals, new ItemStack(Blocks.BLAST_FURNACE), crystals,
                bricks, iron, bricks);
        test.assertTrue(kiln.is(Pyrion.CORE.get().asItem()) && vessel.is(Pyrion.TANK.get().asItem())
                && blast.is(Pyrion.STEEL_FURNACE.get().asItem()) && wood.isEmpty() && frames.getCount() == 2
                && glass.isEmpty() && bricks.isEmpty() && sheets.isEmpty(), "Workshop bill of materials");
        var shafts = craft(test, 3, copper, new ItemStack(Blocks.OAK_LOG), copper);
        var smelter = test.absolutePos(new BlockPos(9, 2, 4));
        var bench = test.absolutePos(new BlockPos(4, 2, 10));
        var station = test.absolutePos(new BlockPos(10, 2, 10));
        for (var pos : new BlockPos[]{smelter, bench, station}) {
            var crank = craft(test, 3, blank, blank, sticks, blank, copper, iron, shafts, blank, blank);
            install(test, pos.west(2), Pyrion.CRANK.get().defaultBlockState(), crank);
        }
        var root = test.absolutePos(new BlockPos(3, 2, 4));
        var state = Pyrion.CORE.get().defaultBlockState().setValue(KilnBlock.FACING, Direction.NORTH)
                .setValue(KilnBlock.CELL, KilnBlock.CORE);
        install(test, root, state, kiln);
        var retort = (Kiln) level.getBlockEntity(root);
        install(test, root.east(2), Pyrion.TANK.get().defaultBlockState(), vessel);
        var tank = (Tank) level.getBlockEntity(root.east(2));
        retort.setItem(1, coal.split(2));
        pour(test, retort, crystals.split(9), tank, 2250);
        var steel = makeSteel(test, smelter, blast, tank.port(), iron.split(18), coal.split(18));
        pour(test, retort, crystals.split(22), tank, 5500);
        test.assertTrue(retort.isEmpty() && iron.isEmpty() && coal.isEmpty() && crystals.getCount() == 3,
                "Expected only three focus crystals after both pours");

        var red = craft(test, 1, new ItemStack(WorkshopTrees.REDHEART.log.get()));
        var resin = new ItemStack(Pyrion.RING_RESIN.get(), 3);
        var table = craft(test, 3, steel, steel, steel, ringIron, pipes, ringIron, red, resin, red);
        install(test, bench, Pyrion.FORGING_TABLE.get().defaultBlockState(), table);
        var forge = (ForgingTable) level.getBlockEntity(bench);
        var feed = level.getCapability(Capabilities.ItemHandler.BLOCK, bench.east().above(), Direction.UP);
        test.assertTrue(feed != null, "Missing forge feed");
        var rolled = ExpeditionSurvey.press(test, forge, feed, 4 * ExpeditionSurvey.PLATE_TICKS, 0, steel.split(8));
        test.assertTrue(rolled.is(Pyrion.STEEL_PLATE.get()) && rolled.getCount() == 8, "Steel plate yield");
        var assembly = craft(test, 3, rolled, new ItemStack(Pyrion.PRECISION_TRANSMISSION.get()), rolled,
                ringIron, new ItemStack(Blocks.CRAFTING_TABLE), ringIron, frames, spareTank, frames);
        var grips = craft(test, 1, red, new ItemStack(WorkshopMaterials.THREAD.get()), red);
        var pick = craft(test, 3, steel, steel, steel, ItemStack.EMPTY, grips, ItemStack.EMPTY);
        var boots = craft(test, 3, steel, ItemStack.EMPTY, steel, steel, new ItemStack(AlchemyMaterials.LEATHER.get()), steel);
        test.assertTrue(pick.is(SteelGear.PICKAXE.get()) && boots.is(SteelGear.BOOTS.get())
                && steel.isEmpty() && red.isEmpty() && sticks.isEmpty() && rolled.getCount() == 6 && frames.isEmpty()
                && spareTank.isEmpty() && ringIron.getCount() == 2 && resin.getCount() == 2
                && copper.isEmpty() && grips.getCount() == 1 && pipes.getCount() == 5 && shafts.getCount() == 1,
                "Table, pick and boots material balance");
        install(test, station, Pyrion.ASSEMBLY_TABLE.get().defaultBlockState(), assembly);
        fitEquipment(test, forge, tank, rolled, crystals, pick, boots, ringIron, resin,
                (AssemblyTable) level.getBlockEntity(station));
        System.out.println("EXPEDITION survival raw=" + workshopOre + " gateRaw=" + gateOre + " coal=" + COAL
                + " rawIron=28 rawCopper=17 rawRing=6 bricks=8 anvil=1 hammer=1 hits=12 ironPlates=0 copperPlates=6"
                + " amberGlue=3 chimeSand=3 thread=1 leather=1"
                + " sill=1 steel=18 steelPlates=8 liquid=7750 steelCost=2250 forgeCost=1750 assemblyCost=1750 refill=2000 spent=25");
    }

    static void install(GameTestHelper test, BlockPos pos, BlockState state, ItemStack product) {
        var level = test.getLevel();
        test.assertTrue(product.is(state.getBlock().asItem()) && product.getCount() == 1,
                "Expected one " + state.getBlock() + ", got " + product);
        test.assertTrue(level.setBlockAndUpdate(pos, state), "Cannot place " + product + " at " + pos);
        state.getBlock().setPlacedBy(level, pos, state, null, product.split(1));
    }

    private static ItemStack tankRecipe(GameTestHelper test, ItemStack frames, ItemStack sheets, ItemStack glass, ItemStack glue) {
        var blank = ItemStack.EMPTY;
        var bands = craft(test, 3, sheets, blank, sheets, blank, sheets, blank);
        test.assertTrue(bands.is(Pyrion.COPPER_BAND.get()) && bands.getCount() == 2, "Copper band yield");
        var tank = craft(test, 3, frames, bands, frames, glass, glue, glass, blank, bands, blank);
        test.assertTrue(bands.isEmpty() && tank.is(Pyrion.TANK.get().asItem()) && tank.getCount() == 1, "Tank yield");
        return tank;
    }

    private static void gateMaterials(GameTestHelper test, ItemStack crystals) {
        var diamond = new ItemStack(Items.DIAMOND);
        var blank = ItemStack.EMPTY;
        var sill = craft(test, 3, blank, crystals, blank, crystals, diamond, crystals, blank, crystals, blank);
        test.assertTrue(sill.is(Pyrion.GROVE_SILL.get().asItem()) && sill.getCount() == 1
                && crystals.isEmpty() && diamond.isEmpty(), "Gate sill cost");
        var posts = new ItemStack(WorkshopTrees.REDHEART.log.get(), 6);
        var logs = new ItemStack(WorkshopTrees.JADEVEIN.log.get(), 5);
        var boards = craft(test, 1, logs);
        var stock = java.util.List.of(posts, logs, boards, sill);
        for (int x = -1; x <= 2; x++) {
            for (int y = 0; y <= 4; y++) {
                var block = GroveFrame.material(x, y);
                if (block == null || block == Blocks.AIR) continue;
                var stack = stock.stream().filter(item -> item.is(block.asItem())).findFirst()
                        .orElseThrow(() -> new AssertionError("Missing frame component " + block));
                stack.shrink(1);
            }
        }
        test.assertTrue(posts.isEmpty() && logs.isEmpty() && sill.isEmpty()
                && boards.is(WorkshopTrees.JADEVEIN.planks.get().asItem()) && boards.getCount() == 3, "Gate frame wood bill");
    }

    static ItemStack smelt(GameTestHelper test, AbstractFurnaceBlockEntity oven, ItemStack raw, Item product) {
        int count = raw.getCount();
        oven.setItem(0, raw);
        for (int i = 0; i < count * 200; i++) {
            AbstractFurnaceBlockEntity.serverTick(test.getLevel(), oven.getBlockPos(), oven.getBlockState(), oven);
        }
        var output = oven.removeItem(2, 64);
        test.assertTrue(oven.getItem(0).isEmpty() && output.is(product) && output.getCount() == count,
                "Expected " + count + " of " + product + " from the furnace, got " + output);
        return output;
    }

    private static void fitEquipment(GameTestHelper test, ForgingTable forge, Tank tank,
                                     ItemStack plates, ItemStack crystals, ItemStack pick, ItemStack boots,
                                     ItemStack ringIron, ItemStack resin, AssemblyTable assembly) {
        var level = test.getLevel();
        var bench = forge.getBlockPos();
        var inlet = level.getCapability(Capabilities.FluidHandler.BLOCK, bench.south(), Direction.SOUTH);
        var feed = level.getCapability(Capabilities.ItemHandler.BLOCK, bench.east().above(), Direction.UP);
        test.assertTrue(feed != null && inlet != null, "Missing workshop ports");
        transfer(test, tank.port(), inlet, 1750);
        var foci = ExpeditionSurvey.press(test, forge, feed, 3 * ExpeditionSurvey.FOCUS_TICKS, 1000, crystals.split(3),
                new ItemStack(WorkshopMaterials.SAND.get(), 3));
        var core = ExpeditionSurvey.press(test, forge, feed, ExpeditionSurvey.CORE_TICKS, 0, plates.split(4),
                foci.split(2), ringIron.split(2), resin.split(1));
        transfer(test, tank.port(), assembly.inlet, 1750);
        var tool = assemble(test, assembly, 750, pick, core,
                new ItemStack(Pyrion.GLOW_AMBER.get()), resin);
        var armor = assemble(test, assembly, 1000, boots, new ItemStack(Pyrion.GOLEM_CORE.get()), plates, foci);
        test.assertTrue(tool.is(DrivenTools.PICKAXE.get()) && armor.is(SteelGear.DRIVEN_BOOTS.get())
                && crystals.isEmpty() && ringIron.isEmpty() && resin.isEmpty() && plates.isEmpty() && foci.isEmpty()
                && pick.isEmpty() && boots.isEmpty() && core.isEmpty()
                && GearCharge.stored(tool) == 0 && GearCharge.stored(armor) == 0
                && assembly.data.get(0) == 0 && tank.port().getFluidInTank(0).getAmount() == 2000, "Equipment and forge fluid balance");
        useEquipment(test, tank, tool, armor);
    }

    private static ItemStack assemble(GameTestHelper test, AssemblyTable table, int cost, ItemStack... inputs) {
        int before = table.data.get(0);
        for (int i = 0; i < inputs.length; i++) table.inventory.setItem(i, inputs[i].split(inputs[i].getCount()));
        test.assertTrue(table.data.get(1) == cost, "Wrong assembly cost");
        int duration = table.inventory.getItem(0).is(SteelGear.BOOTS.get()) ? 240 : 160;
        table.start(EquipmentAssembly.Operation.ASSEMBLE);
        for (int tick = 0; tick < duration; tick++) {
            ExpeditionSurvey.crank(test, table.getBlockPos(), tick);
            if (tick == duration - 1) test.assertTrue(table.data.get(2) == tick * EquipmentAssembly.WORK / duration
                    && table.data.get(0) == before && table.inventory.getItem(EquipmentAssembly.OUTPUT).isEmpty(), "Early assembly");
            AssemblyTable.tick(test.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        }
        var product = table.inventory.removeItem(EquipmentAssembly.OUTPUT, 1);
        test.assertTrue(!product.isEmpty() && table.inventory.isEmpty() && table.data.get(0) == before - cost,
                "Wrong assembly settlement");
        return product;
    }

    static ItemStack craft(GameTestHelper test, int width, ItemStack... slots) {
        var grid = new ArrayList<ItemStack>();
        for (var stack : slots) {
            if (stack != ItemStack.EMPTY && stack.isEmpty()) throw new AssertionError("Crafting stock exhausted");
            grid.add(stack == ItemStack.EMPTY ? ItemStack.EMPTY : stack.split(1));
        }
        var level = test.getLevel();
        var input = CraftingInput.of(width, slots.length / width, grid);
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .orElseThrow(() -> new AssertionError("Missing recipe for " + grid));
        return recipe.value().assemble(input, level.registryAccess());
    }

    private static void pour(GameTestHelper test, Kiln kiln, ItemStack crystals, Tank tank, int expected) {
        int ticks = crystals.getCount() * Kiln.DURATION;
        kiln.setItem(0, crystals);
        for (int i = 0; i <= ticks; i++) Kiln.tick(test.getLevel(), kiln.getBlockPos(), kiln.getBlockState(), kiln);
        test.assertTrue(kiln.getItem(0).isEmpty() && tank.port().getFluidInTank(0).getAmount() == expected,
                "Expected kiln delivery of " + expected);
    }

    private static void transfer(GameTestHelper test, IFluidHandler source, IFluidHandler target, int amount) {
        test.assertTrue(FluidUtil.tryFluidTransfer(target, source, amount, true).getAmount() == amount,
                "Failed to move " + amount + " mB from the workshop tank");
    }

    private static ItemStack makeSteel(GameTestHelper test, BlockPos pos, ItemStack blast, IFluidHandler tank,
                                       ItemStack iron, ItemStack coal) {
        var level = test.getLevel();
        var block = Pyrion.STEEL_FURNACE.get();
        var state = block.defaultBlockState().setValue(SteelFurnaceBlock.FACING, Direction.NORTH)
                .setValue(SteelFurnaceBlock.CELL, SteelFurnaceBlock.CORE);
        install(test, pos, state, blast);
        var furnace = (SteelFurnace) level.getBlockEntity(pos);
        var inlet = level.getCapability(Capabilities.FluidHandler.BLOCK, pos.east().south(), Direction.EAST);
        test.assertTrue(inlet != null, "Missing blast furnace inlet");
        transfer(test, tank, inlet, 2000);
        furnace.inventory.setItem(SteelFurnace.IRON, iron);
        furnace.inventory.setItem(SteelFurnace.COAL, coal);
        for (int i = 0; i < 18 * SteelFurnace.TICKS; i++) {
            if (i == 16 * SteelFurnace.TICKS) {
                test.assertTrue(furnace.inventory.getItem(SteelFurnace.OUTPUT).getCount() == 16
                        && furnace.data.get(1) == 0, "First steel furnace charge");
                transfer(test, tank, inlet, 250);
            }
            ExpeditionSurvey.crank(test, pos, i);
            if (i == 18 * SteelFurnace.TICKS - 1) {
                test.assertTrue(furnace.inventory.getItem(SteelFurnace.OUTPUT).getCount() == 17, "Steel finished early");
            }
            SteelFurnace.tick(level, pos, furnace.getBlockState(), furnace);
        }
        var output = furnace.inventory.removeItem(SteelFurnace.OUTPUT, 64);
        test.assertTrue(output.is(SteelGear.INGOT.get()) && output.getCount() == 18 && furnace.inventory.isEmpty()
                && furnace.data.get(1) == 0 && tank.getFluidInTank(0).isEmpty(), "Steel batch settlement");
        return output;
    }

    private static void useEquipment(GameTestHelper test, Tank tank, ItemStack tool, ItemStack armor) {
        ServerLevel level = test.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "WorkshopRun")) {
            @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
        };
        var pos = tank.getBlockPos();
        player.setPos(pos.north(2).getBottomCenter());
        player.setOnGround(true);
        var hand = InteractionHand.MAIN_HAND;
        var hit = new BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false);
        for (var item : new ItemStack[]{armor, tool}) {
            player.setItemInHand(hand, item);
            var event = new PlayerInteractEvent.RightClickBlock(player, hand, pos, hit);
            TankBlock.useContainerOnTank(event);
            test.assertTrue(event.isCanceled() && GearCharge.stored(item) == 1000, "Tank refill failed for " + item);
            if (item == armor) {
                player.setItemInHand(hand, ItemStack.EMPTY);
                player.setItemSlot(EquipmentSlot.FEET, item);
            }
        }
        var stone = pos.north();
        level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
        test.assertTrue(player.gameMode.destroyBlock(stone) && GearCharge.stored(tool) == 995, "Mining cost");
        var fall = new LivingFallEvent(player, 14, 1);
        PyrionArmor.onFall(fall);
        test.assertTrue(fall.getDistance() == 4 && GearCharge.stored(armor) == 980
                && tank.port().getFluidInTank(0).isEmpty(), "Landing or final reservoir balance");
    }
}
