package dev.kansamu.pyrion;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/** Each signature follows its specimen from the crucible to one replaceable fitting. */
enum Infusion {
    ECHO(Pyrion.RING_BLOOM, 0xf8b857, () -> DrivenTools.PICKAXE.get()),
    TIDE(Pyrion.TIDE_PEARL, 0x74bcee, () -> SteelGear.DRIVEN_HELMET.get()),
    DRIFT(Pyrion.WIND_FLOSS, 0xf9eaa4, () -> SteelGear.DRIVEN_CHEST.get()),
    RIME(Pyrion.FROST_RESIN, 0xbfa9ff, () -> SteelGear.DRIVEN_LEGS.get()),
    CINDER(HorizonMaterials.SULFUR, 0xff7549, () -> SteelGear.DRIVEN_BOOTS.get());

    final Supplier<? extends ItemLike> sample;
    final int tint;
    final Supplier<Item> host;
    final Supplier<Item> plate;
    final Supplier<SampleVial> vial;
    final Supplier<GearModule> module;

    Infusion(Supplier<? extends ItemLike> sample, int tint, Supplier<Item> host) {
        this.sample = sample;
        this.tint = tint;
        this.host = host;
        var key = name().toLowerCase(Locale.ROOT);
        plate = Pyrion.ITEMS.registerSimpleItem(key + "_plate");
        vial = Pyrion.ITEMS.register(key + "_vial", () -> new SampleVial(this));
        module = Pyrion.ITEMS.register(key + "_module", () -> new GearModule(host));
    }

    boolean active(ItemStack gear) {
        return gear.is(host.get()) && GearModule.installed(gear).is(module.get());
    }

    static Infusion of(ItemStack stack) {
        for (var signature : values()) if (stack.is(signature.sample.get().asItem())) return signature;
        return null;
    }

    static void display(CreativeModeTab.Output output) {
        for (var signature : values()) {
            output.accept(signature.vial.get());
            output.accept(signature.plate.get());
            output.accept(signature.module.get());
        }
    }
}
