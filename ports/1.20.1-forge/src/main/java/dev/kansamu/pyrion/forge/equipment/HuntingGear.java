package dev.kansamu.pyrion.forge.equipment;

import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;

public final class HuntingGear {
    private HuntingGear() {
    }

    /**
     * A sword-backed spear keeps the 1.20.1 slice dependency-free while
     * preserving the intended high-reach hunting item identity in recipes and
     * presentation.
     */
    public static Item spear(SteelVariant variant) {
        return new SwordItem(variant.tier(), 4, -2.8F, new Item.Properties());
    }

    public static Item bow(SteelVariant variant) {
        return new BowItem(new Item.Properties().durability(variant == SteelVariant.STEEL ? 560 : 896));
    }

    public static Item crossbow(SteelVariant variant) {
        return new CrossbowItem(new Item.Properties().durability(variant == SteelVariant.STEEL ? 600 : 960));
    }

    public enum SteelVariant {
        STEEL(SteelGear.STEEL_TIER),
        DRIVEN(SteelGear.DRIVEN_TIER);

        private final net.minecraft.world.item.Tier tier;

        SteelVariant(net.minecraft.world.item.Tier tier) {
            this.tier = tier;
        }

        public net.minecraft.world.item.Tier tier() {
            return tier;
        }
    }
}
