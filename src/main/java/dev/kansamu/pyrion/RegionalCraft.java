package dev.kansamu.pyrion;

import java.util.function.Supplier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;

final class RegionalCraft {
    static final Supplier<Item> HEART = Pyrion.ITEMS.registerSimpleItem("streak_heart");
    static final Supplier<Item> POWDER = Pyrion.ITEMS.registerSimpleItem("streak_powder");
    static final Supplier<Item> FLUX = Pyrion.ITEMS.registerSimpleItem("streak_flux");
    static final Supplier<Item> STEEL = Pyrion.ITEMS.registerSimpleItem("streak_steel_ingot");
    static final DeferredBlock<CrystalOrchid> ORCHID = Pyrion.BLOCKS.register("crystal_orchid",
            () -> new CrystalOrchid(BlockBehaviour.Properties.ofFullCopy(Blocks.POPPY)
                    .lightLevel(state -> state.getValue(CrystalOrchid.OPEN) ? 6 : 0)));

    enum Gem {
        JADE("jade", Alchemy.Essence.ECHO),
        AQUAMARINE("aquamarine", Alchemy.Essence.TIDE),
        WIND("wind_eye", Alchemy.Essence.WIND),
        ICE("ice_gem", Alchemy.Essence.WARMTH),
        GARNET("garnet", Alchemy.Essence.WARD);

        final Supplier<Item> item;
        final Alchemy.Essence sample;

        Gem(String id, Alchemy.Essence sample) {
            this.item = Pyrion.ITEMS.registerSimpleItem(id);
            this.sample = sample;
        }
    }

    static void register() {
        Pyrion.ITEMS.registerSimpleBlockItem(ORCHID);
        Gem.values();
    }

    static void display(CreativeModeTab.Output output) {
        output.accept(HEART.get());
        output.accept(POWDER.get());
        output.accept(FLUX.get());
        output.accept(STEEL.get());
        output.accept(ORCHID.get());
        for (var gem : Gem.values()) output.accept(gem.item.get());
    }

    private RegionalCraft() {}
}
