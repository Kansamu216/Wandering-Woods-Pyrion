package dev.kansamu.pyrion;

import dev.kansamu.pyrion.Alchemy.Essence;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** The top inlet takes the first ingredient and the front takes the second. Either can also feed the base. */
final class AdvancedBrewing {
    private static final List<Recipe> RECIPES = new ArrayList<>();
    private static final List<Recipe> VIEW = Collections.unmodifiableList(RECIPES);

    record Recipe(String key, Supplier<? extends ItemLike> first, Supplier<? extends ItemLike> second,
                  Supplier<? extends ItemLike> base, Supplier<? extends ItemLike> product, int dose) {
        boolean matches(ItemStack source, ItemStack receiver, ItemStack carrier) {
            return (source.isEmpty() || source.is(first.get().asItem()))
                    && (receiver.isEmpty() || receiver.is(second.get().asItem()))
                    && (carrier.isEmpty() || carrier.is(base.get().asItem()));
        }
    }

    // Resolve deferred items only after both registries have loaded.
    static void register() {
        add(Essence.ECHO, Essence.ECHO.vial, WorkshopMaterials.SAND, Pyrion.FOCUS, InlayCore.AMPLIFY, 500);
        add(Essence.TIDE, Essence.TIDE.vial, ForestFlora.RAIN_CUP.block, Pyrion.FOCUS, InlayCore.TIDE, 750);
        add(Essence.NIGHT, HorizonTrees.Species.BRINEWOOD.log, ForestFlora.MOON_CORAL.block,
                Pyrion.FOCUS, InlayCore.CHAIN, 500);
        add(Essence.WIND, Essence.WIND.vial, Pyrion.FRUIT_HUSK, Pyrion.FOCUS, InlayCore.FLIGHT, 750);
        add(Essence.FEATHER, HorizonMaterials.CLOUD_BLOOM, WorkshopTrees.FAN_FERN, Pyrion.FOCUS, InlayCore.SPREAD, 500);
        add(Essence.WARMTH, Essence.WARMTH.vial, Pyrion.LOOM_SILK, Pyrion.FOCUS, InlayCore.WARMTH, 750);
        add(Essence.WARD, Essence.WARD.vial, HorizonMaterials.SINTER, Pyrion.FOCUS, InlayCore.FIRE, 750);
        add(Essence.WARD, RegionalCraft.POWDER, HorizonMaterials.SULFUR, () -> Items.SAND, RegionalCraft.FLUX, 250);
    }

    private static void add(Essence knowledge, Supplier<? extends ItemLike> first, Supplier<? extends ItemLike> second,
                            Supplier<? extends ItemLike> base, Supplier<? extends ItemLike> product, int dose) {
        if (dose <= 0 || dose > Apothecary.CAPACITY) throw new IllegalArgumentException("Invalid dose " + dose);
        RECIPES.add(new Recipe(knowledge.key(), first, second, base, product, dose));
    }

    static List<Recipe> recipes() { return VIEW; }

    static boolean isBase(ItemStack stack) {
        for (var recipe : RECIPES) if (stack.is(recipe.base().get().asItem())) return true;
        return false;
    }

    static Recipe find(ItemStack source, ItemStack receiver, ItemStack carrier) {
        for (var recipe : RECIPES) {
            if (recipe.matches(source, receiver, carrier)) return recipe;
        }
        return null;
    }
}
