package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Regression checks for the five equipment issues found during the survival review. */
@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class EquipmentSurvey {
    @GameTest(template = "kiln_test")
    public static void fieldInventory(GameTestHelper test) {
        var level = test.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "InventoryCheck"));
        player.setPos(test.absolutePos(new BlockPos(2, 2, 1)).getBottomCenter());
        player.setGameMode(GameType.SURVIVAL);
        var pos = new BlockPos(2, 2, 2);
        test.setBlock(pos, Pyrion.TANK.get());
        var tank = (Tank) test.getBlockEntity(pos);
        int amount = tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), Tank.UNIT), FluidAction.EXECUTE);
        var packed = Block.getDrops(tank.getBlockState(), level, tank.getBlockPos(), tank).getFirst();
        test.assertTrue(amount == Tank.UNIT && packed.has(DataComponents.BLOCK_ENTITY_DATA), "Tank not packed");
        for (var input : List.of(new ItemStack(Pyrion.TANK.get()), packed)) {
            var grid = CraftingInput.of(3, 3, List.of(new ItemStack(Pyrion.STEEL_PLATE.get()),
                    new ItemStack(Pyrion.PRECISION_TRANSMISSION.get()), new ItemStack(Pyrion.STEEL_PLATE.get()),
                    new ItemStack(Pyrion.RING_INGOT.get()), new ItemStack(Items.CRAFTING_TABLE),
                    new ItemStack(Pyrion.RING_INGOT.get()), new ItemStack(Pyrion.FRAME.get()), input,
                    new ItemStack(Pyrion.FRAME.get())));
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level);
            test.assertTrue(recipe.isPresent() == (input != packed), "Assembly table must accept empty tanks only");
            var result = recipe.map(r -> r.value().assemble(grid, level.registryAccess())).orElse(ItemStack.EMPTY);
            System.out.println("EQUIPMENT tank=" + (input == packed ? amount : 0) + " result=" + result
                    + " patch=" + result.getComponentsPatch()
                    + " remainder=" + recipe.map(r -> r.value().getRemainingItems(grid).stream().filter(s -> !s.isEmpty()).toList()));
        }

        var shield = new ItemStack(PyrionShield.DRIVEN.get());
        var chest = new ItemStack(SteelGear.DRIVEN_CHEST.get());
        var flask = new ItemStack(Pyrion.FIELD_FLASK.get());
        GearCharge.refill(shield, tank.port());
        FieldFlask.transfer(player, flask, tank.port());
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        player.setItemInHand(InteractionHand.MAIN_HAND, flask);
        player.setItemInHand(InteractionHand.OFF_HAND, shield);
        test.assertTrue(GearCharge.stored(shield) == GearCharge.CAPACITY && FieldFlask.amount(flask) > 0, "No fuel");
        flask.use(level, player, InteractionHand.MAIN_HAND);
        System.out.println("EQUIPMENT offhand=full chest=" + GearCharge.stored(chest) + " flask=" + FieldFlask.amount(flask));
        test.assertTrue(GearCharge.stored(chest) == 1000 && FieldFlask.amount(flask) == 0
                && GearCharge.stored(shield) == 1000, "Full shield blocked chest refill");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void anvilBooks(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var books = test.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var gear = List.<Item>of(Items.BOW, SteelGear.SWORD.get(), DrivenTools.SWORD.get(), HuntingGear.SPEAR.get(),
                HuntingGear.BOW.get(), HuntingGear.CROSSBOW.get(), PyrionShield.STEEL.get(), HuntingGear.DRIVEN_SPEAR.get(),
                HuntingGear.DRIVEN_BOW.get(), HuntingGear.DRIVEN_CROSSBOW.get(), PyrionShield.DRIVEN.get());
        for (var key : List.of(Enchantments.UNBREAKING, Enchantments.MENDING)) {
            var enchantment = books.getOrThrow(key);
            var accepted = new java.util.ArrayList<Item>();
            for (var item : gear) {
                var menu = new AnvilMenu(1, player.getInventory());
                menu.getSlot(0).set(new ItemStack(item));
                menu.getSlot(1).set(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment, enchantment.value().getMaxLevel())));
                var result = menu.getSlot(2).getItem();
                if (!result.isEmpty() && result.getEnchantments().getLevel(enchantment) > 0) accepted.add(item);
            }
            test.assertTrue(accepted.equals(gear), "Anvil rejected " + key.location() + " on " + gear.stream().filter(i -> !accepted.contains(i)).toList());
            System.out.println("EQUIPMENT anvil=" + key.location() + " accepted=" + accepted + " rejected="
                    + gear.stream().filter(item -> !accepted.contains(item)).toList());
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void passiveFlight(GameTestHelper test) {
        for (int fuel : new int[]{0, 1, 1000}) {
            var level = test.getLevel();
            var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "LandingCheck"), false);
            var player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
            player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND),
                    player, cookie) {
                @Override public void send(Packet<?> packet, PacketSendListener listener) {}
            };
            player.setGameMode(GameType.SURVIVAL);
            player.setPos(test.absolutePos(new BlockPos(2, 2, 1)).getBottomCenter());
            // ServerPlayer rejects incoming damage for 60 ticks after spawning.
            for (int i = 0; i < 70; i++) player.tick();
            var armor = GearModule.with(new ItemStack(SteelGear.DRIVEN_CHEST.get()), new ItemStack(InlayCore.FLIGHT.get()));
            var supply = new FieldFlask.Reservoir(new ItemStack(Pyrion.FIELD_FLASK.get()));
            if (fuel > 0) supply.fill(new FluidStack(Pyrion.SOURCE.get(), fuel), FluidAction.EXECUTE);
            GearCharge.refill(armor, supply);
            player.setItemSlot(EquipmentSlot.CHEST, armor);
            PyrionArmor.onPlayerTick(new PlayerTickEvent.Post(player));
            test.assertTrue(!player.getAbilities().flying, "Unexpected flight");
            float before = player.getHealth();
            player.causeFallDamage(12, 1, player.damageSources().fall());
            System.out.println("EQUIPMENT landing=" + fuel + " remaining=" + GearCharge.stored(armor)
                    + " mayFly=" + player.mayFly() + " hpLost=" + (before - player.getHealth()));
            test.assertTrue(before - player.getHealth() == 9 && GearCharge.stored(armor) == fuel
                    && player.mayFly() == (fuel > 0), "Passive flight changed fall damage or charge");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void mixedHardness(GameTestHelper test) {
        var level = test.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "MiningCheck"));
        player.setPos(test.absolutePos(new BlockPos(2, 2, 1)).getBottomCenter());
        player.setOnGround(true);
        player.setYRot(0);
        player.setXRot(0);
        var pick = GearModule.with(new ItemStack(DrivenTools.PICKAXE.get()), new ItemStack(InlayCore.SPREAD.get()));
        player.setItemInHand(InteractionHand.MAIN_HAND, pick);
        var supply = new FieldFlask.Reservoir(new ItemStack(Pyrion.FIELD_FLASK.get()));
        supply.fill(new FluidStack(Pyrion.SOURCE.get(), 100), FluidAction.EXECUTE);
        GearCharge.refill(pick, supply);
        var center = test.absolutePos(new BlockPos(2, 2, 3));
        var adjacent = new java.util.ArrayList<BlockPos>();
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) {
            if (x == 0 && y == 0) continue;
            var cell = center.offset(x, y, 0);
            level.setBlockAndUpdate(cell, Blocks.OBSIDIAN.defaultBlockState());
            adjacent.add(cell);
        }
        level.setBlockAndUpdate(center, Blocks.NETHERRACK.defaultBlockState());
        test.assertTrue(player.gameMode.destroyBlock(center), "Center not mined");
        test.assertTrue(adjacent.stream().allMatch(cell -> level.getBlockState(cell).is(Blocks.OBSIDIAN))
                && GearCharge.stored(pick) == 95 && pick.getDamageValue() == 1, "Hard neighbor mined or billed");
        System.out.println("EQUIPMENT spread=nether obsidianRemoved=" + adjacent.stream().filter(level::isEmptyBlock).count()
                + " cost=" + (100 - GearCharge.stored(pick)) + " wear=" + pick.getDamageValue());
        test.succeed();
    }

    private record Kit(String name, int defense, double toughness, List<Item> pieces) {}

    @GameTest(template = "kiln_test")
    public static void compareUnblockedSwell(GameTestHelper test) {
        var driven = List.<Item>of(SteelGear.DRIVEN_HELMET.get(), SteelGear.DRIVEN_CHEST.get(),
                SteelGear.DRIVEN_LEGS.get(), SteelGear.DRIVEN_BOOTS.get());
        var kits = List.of(
                new Kit("iron", 15, 0, List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS)),
                new Kit("steel", 18, 3, List.of(SteelGear.HELMET.get(), SteelGear.CHEST.get(),
                        SteelGear.LEGS.get(), SteelGear.BOOTS.get())),
                new Kit("diamond", 20, 8, List.of(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE,
                        Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS)),
                new Kit("driven", 20, 12, driven),
                new Kit("reinforced", 22, 16, driven));
        var protection = test.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.PROTECTION);
        var attacker = test.makeMockPlayer(GameType.SURVIVAL);
        var source = test.getLevel().damageSources().mobAttack(attacker);
        float raw = LossaDance.SWELL.damage();
        for (var kit : kits) {
            float plain = 0;
            for (int rank : new int[]{0, 4}) {
                var player = test.makeMockPlayer(GameType.SURVIVAL);
                player.setPos(test.absolutePos(new BlockPos(2, 2, 2)).getCenter());
                for (var piece : kit.pieces()) {
                    var stack = new ItemStack(piece);
                    if (kit.name().equals("reinforced")) stack = GearCharge.reinforce(stack);
                    if (rank > 0) {
                        test.assertTrue(stack.supportsEnchantment(protection), "Protection unsupported on " + piece);
                        stack.enchant(protection, rank);
                    }
                    player.setItemSlot(((ArmorItem) piece).getEquipmentSlot(), stack);
                }
                player.tick();
                int armor = player.getArmorValue();
                double tough = player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
                test.assertTrue(armor == kit.defense() && tough == kit.toughness(),
                        kit.name() + " armor=" + armor + " toughness=" + tough);
                float before = player.getHealth();
                var balance = new BossBalance(WardenMove.create(), strength -> {});
                test.assertTrue(PyrionShield.strike(player, source, raw, BossBalance.Hit.NORMAL, balance),
                        "Missed " + kit.name());
                float loss = before - player.getHealth();
                test.assertTrue(loss > 0 && (rank == 0 || loss < plain), "Invalid loss " + loss + " on " + kit.name());
                if (rank == 0) plain = loss;
                System.out.println("EQUIPMENT swell=" + raw + " kit=" + kit.name() + " protection=" + rank
                        + " armor=" + armor + " toughness=" + tough + " hpLost=" + loss);
            }
        }
        test.succeed();
    }
}
