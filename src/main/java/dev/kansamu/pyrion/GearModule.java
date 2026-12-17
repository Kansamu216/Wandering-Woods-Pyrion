package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;

/** Preserve the actual module, including a name applied on an anvil. */
final class GearModule extends Item {
    private final InlayCore core;

    GearModule(InlayCore core, Properties properties) {
        super(properties.stacksTo(1));
        this.core = core;
    }

    boolean fits(ItemStack gear) {
        return core.fits(gear);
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
        if (GearCharge.reinforced(gear)) text.add(Component.translatable("pyrion.gear.reinforced"));
        var module = installed(gear);
        if (module.isEmpty()) text.add(Component.translatable("pyrion.module.empty"));
        else {
            text.add(Component.translatable("pyrion.module.installed", module.getHoverName()));
            text.add(Component.translatable(module.getDescriptionId() + ".effect"));
        }
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> text, TooltipFlag flag) {
        text.add(Component.translatable(getDescriptionId() + ".effect"));
        if (core.host != null) text.add(Component.translatable("pyrion.module.host", core.host.get().getDescription()));
        else if (core == InlayCore.AMPLIFY) text.add(Component.translatable("pyrion.module.fit"));
    }
}
