package dev.kansamu.pyrion;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;

/** Preserve the actual module, including a name applied on an anvil. */
final class GearModule extends Item {
    private final Supplier<Item> host;

    GearModule() { this(null); }

    GearModule(Supplier<Item> host) {
        super(new Properties().stacksTo(1));
        this.host = host;
    }

    boolean fits(ItemStack gear) {
        return host == null ? GearCharge.accepts(gear) : gear.is(host.get());
    }

    /** Read-only for effects and rendering. Copy before returning a module to an inventory. */
    static ItemStack installed(ItemStack gear) {
        var contents = gear.get(Pyrion.MODULE.get());
        if (contents != null) {
            for (var module : contents.nonEmptyItems()) return module;
        }
        return ItemStack.EMPTY;
    }

    static ItemStack with(ItemStack gear, ItemStack next) {
        ItemStack result = gear.copy();
        if (next.isEmpty()) result.remove(Pyrion.MODULE.get());
        else result.set(Pyrion.MODULE.get(), ItemContainerContents.fromItems(List.of(next.copyWithCount(1))));
        return result;
    }

    static void describe(ItemStack gear, List<Component> text) {
        var module = installed(gear);
        if (module.isEmpty()) text.add(Component.translatable("pyrion.module.empty"));
        else {
            text.add(Component.translatable("pyrion.module.installed", module.getHoverName()));
            text.add(Component.translatable(module.getDescriptionId() + ".effect"));
        }
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> text, TooltipFlag flag) {
        text.add(Component.translatable(getDescriptionId() + ".effect"));
        text.add(host == null ? Component.translatable("pyrion.module.fit")
                : Component.translatable("pyrion.module.host", host.get().getDescription()));
    }
}
