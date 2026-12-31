package dev.kansamu.pyrion;

import com.mojang.datafixers.util.Pair;
import java.lang.reflect.Constructor;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.ModList;

/** Cookery pours into a block and recreates the stack from that block. Each drink needs its own identity. */
enum RegionalTea {
    GROVE("honey_cap", MobEffects.DIG_SPEED, 30),
    LOSSA("tide_veil", MobEffects.DOLPHINS_GRACE, 15),
    ELAN("cloud_bloom", MobEffects.SLOW_FALLING, 20),
    SOVA("frostberry", MobEffects.REGENERATION, 5),
    CANYON("ash_rosette", MobEffects.FIRE_RESISTANCE, 15);

    final String plant;
    final Holder<MobEffect> effect;
    final int seconds;
    private Supplier<Item> leaves;
    private Supplier<Item> cup;

    RegionalTea(String plant, Holder<MobEffect> effect, int seconds) {
        this.plant = plant;
        this.effect = effect;
        this.seconds = seconds;
    }

    String tea() { return plant + "_tea"; }
    String blend() { return tea() + "_blend"; }

    static void register() {
        if (!ModList.get().isLoaded("kaleidoscope_cookery")) return;
        // Keep the optional API out of signatures and avoid mutating Cookery's map during parallel mod construction.
        String root = "com.github.ysbbbbbb.kaleidoscopecookery.";
        try {
            var loader = RegionalTea.class.getClassLoader();
            var block = Class.forName(root + "block.drink.TeacupBlock", false, loader).asSubclass(Block.class)
                    .getConstructor(int.class, Class.forName(root + "init.registry.FoodBiteAnimateTicks$AnimateTick", false, loader));
            var item = Class.forName(root + "item.TeacupItem", false, loader).asSubclass(Item.class)
                    .getConstructor(Block.class, List.class);
            for (var tea : values()) {
                tea.leaves = Pyrion.ITEMS.registerSimpleItem(tea.blend());
                var vessel = Pyrion.BLOCKS.<Block>register(tea.tea(), () -> create(block, 4, null));
                Supplier<MobEffectInstance> drink = () -> new MobEffectInstance(tea.effect, tea.seconds * 20);
                tea.cup = Pyrion.ITEMS.register(tea.tea(), () -> create(item, vessel.get(), List.of(Pair.of(drink, 1F))));
            }
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            com.mojang.logging.LogUtils.getLogger().warn("Unsupported Cookery cup API. Regional teas disabled.", incompatible);
        }
    }

    private static <T> T create(Constructor<? extends T> ctor, Object... args) {
        try {
            return ctor.newInstance(args);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot create regional teacup", failure);
        }
    }

    static void display(CreativeModeTab.Output out) {
        for (var tea : values()) {
            if (tea.cup == null) continue;
            out.accept(tea.leaves.get());
            out.accept(tea.cup.get());
        }
    }
}
