package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class HuntingGearGameTest {
    private static ItemStack book(Player player, ItemStack input, Holder<Enchantment> enchantment) {
        var menu = new AnvilMenu(1, player.getInventory());
        menu.getSlot(0).set(input.copy());
        menu.getSlot(1).set(EnchantedBookItem.createForEnchantment(
                new EnchantmentInstance(enchantment, enchantment.value().getMaxLevel())));
        return menu.getSlot(2).getItem().copy();
    }

    @GameTest(template = "kiln_test")
    public static void survivalBooksAndXpRepair(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var books = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var unbreaking = books.getOrThrow(Enchantments.UNBREAKING);
        var mending = books.getOrThrow(Enchantments.MENDING);
        var steel = List.<Item>of(HuntingGear.BOW.get(), HuntingGear.CROSSBOW.get(),
                HuntingGear.SPEAR.get(), PyrionShield.STEEL.get());
        var driven = List.<Item>of(HuntingGear.DRIVEN_BOW.get(), HuntingGear.DRIVEN_CROSSBOW.get(),
                HuntingGear.DRIVEN_SPEAR.get(), PyrionShield.DRIVEN.get());
        var wearer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RepairCheck"));
        for (int i = 0; i < steel.size(); i++) {
            for (var item : List.of(steel.get(i), driven.get(i))) {
                var input = new ItemStack(item);
                input.setDamageValue(12);
                var result = book(player, book(player, input, unbreaking), mending);
                test.assertTrue(result.is(item) && result.getDamageValue() == 12
                        && result.getEnchantments().getLevel(unbreaking) == 3
                        && result.getEnchantments().getLevel(mending) == 1, "Survival anvil failed for " + item);
                if (item == steel.get(i)) {
                    var output = driven.get(i);
                    var plan = ForgingPlan.plans(level).stream().map(holder -> holder.value())
                            .filter(recipe -> recipe.result().is(output)).findFirst().orElseThrow();
                    var upgraded = plan.assemble(result);
                    test.assertTrue(upgraded.getEnchantments().equals(result.getEnchantments())
                            && upgraded.getDamageValue() == 12, "Upgrade lost enchantments or wear " + item);
                }
                wearer.setItemInHand(InteractionHand.MAIN_HAND, result);
                wearer.takeXpDelay = 0;
                new ExperienceOrb(level, wearer.getX(), wearer.getY(), wearer.getZ(), 2).playerTouch(wearer);
                test.assertTrue(result.getDamageValue() == 8, "Mending did not repair " + item);
            }
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void survivalBookConflicts(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var books = test.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var infinity = books.getOrThrow(Enchantments.INFINITY);
        var mending = books.getOrThrow(Enchantments.MENDING);
        for (var bow : List.of(HuntingGear.BOW.get(), HuntingGear.DRIVEN_BOW.get())) {
            var infinite = book(player, new ItemStack(bow), infinity);
            test.assertTrue(infinite.is(bow) && book(player, infinite, mending).isEmpty()
                    && book(player, book(player, new ItemStack(bow), mending), infinity).isEmpty(),
                    "Infinity and Mending conflict lost on " + bow);
        }
        for (var crossbow : List.of(HuntingGear.CROSSBOW.get(), HuntingGear.DRIVEN_CROSSBOW.get())) {
            var multi = book(player, new ItemStack(crossbow), books.getOrThrow(Enchantments.MULTISHOT));
            test.assertTrue(multi.is(crossbow) && book(player, multi, books.getOrThrow(Enchantments.PIERCING)).isEmpty()
                    && book(player, multi, mending).is(crossbow), "Crossbow book conflict on " + crossbow);
        }
        test.succeed();
    }
}
