package dev.kansamu.pyrion;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/** Regional samples, plates and the core illustrated by each journal entry. */
enum Infusion {
    ECHO(Pyrion.RING_BLOOM, 0xf8b857, InlayCore.AMPLIFY),
    TIDE(Pyrion.TIDE_PEARL, 0x74bcee, InlayCore.TIDE),
    DRIFT(Pyrion.WIND_FLOSS, 0xf9eaa4, InlayCore.FLIGHT),
    RIME(Pyrion.FROST_RESIN, 0xbfa9ff, InlayCore.WARMTH),
    CINDER(HorizonMaterials.SULFUR, 0xff7549, InlayCore.FIRE);

    final Supplier<? extends ItemLike> sample;
    final int tint;
    final Supplier<Item> host;
    final Supplier<Item> plate;
    final Supplier<SampleVial> vial;
    final InlayCore module;

    Infusion(Supplier<? extends ItemLike> sample, int tint, InlayCore module) {
        this.sample = sample;
        this.tint = tint;
        this.module = module;
        this.host = module.host == null ? () -> DrivenTools.PICKAXE.get() : module.host;
        var key = name().toLowerCase(Locale.ROOT);
        plate = Pyrion.ITEMS.registerSimpleItem(key + "_plate");
        vial = Pyrion.ITEMS.register(key + "_vial", () -> new SampleVial(this));
    }

    // Extracted samples and drinkable vials have distinct uses at the kettle.
    Alchemy.Essence essence() {
        return switch (this) {
            case ECHO -> Alchemy.Essence.ECHO;
            case TIDE -> Alchemy.Essence.TIDE;
            case DRIFT -> Alchemy.Essence.WIND;
            case RIME -> Alchemy.Essence.WARMTH;
            case CINDER -> Alchemy.Essence.WARD;
        };
    }

    boolean active(ItemStack gear) { return module.active(gear); }

    static Infusion of(ItemStack stack) {
        for (var signature : values()) if (stack.is(signature.sample.get().asItem())) return signature;
        return null;
    }

    static void display(CreativeModeTab.Output output) {
        for (var signature : values()) {
            output.accept(signature.vial.get());
            output.accept(signature.plate.get());
        }
    }
}
