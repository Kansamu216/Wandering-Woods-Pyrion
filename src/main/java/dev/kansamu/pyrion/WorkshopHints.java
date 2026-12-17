package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
public final class WorkshopHints {
    private static final Map<ResourceLocation, WorkshopReading> readings = new HashMap<>();

    static void accept(WorkshopReading reading) {
        readings.put(reading.tool(), reading);
        readings.put(BuiltInRegistries.ITEM.getKey(Pyrion.JOURNAL.get()), reading);
    }

    static void clear() { readings.clear(); }

    @SubscribeEvent
    public static void reading(ItemTooltipEvent event) {
        var player = event.getEntity();
        if (player == null || !(Minecraft.getInstance().screen instanceof AbstractContainerScreen<?>)) return;
        var stack = event.getItemStack();
        if ((stack.is(Pyrion.HUB.get().asItem()) || stack.is(Pyrion.PRECISION_HUB.get().asItem()))
                && net.neoforged.fml.ModList.get().isLoaded("aeronautics")) {
            event.getToolTip().add(Component.translatable("pyrion.sail.airship").withStyle(ChatFormatting.GRAY));
        }
        if (stack.is(Pyrion.COMPASS.get())) {
            var fix = CompassRenderer.bearing(player);
            if (fix != null) event.getToolTip().add(fix.hint(player));
            return;
        }
        var note = readings.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (note == null || !player.level().dimension().location().equals(note.dimension())) return;
        event.getToolTip().add(Component.translatable("pyrion.reading.last", note.position().toShortString())
                .withStyle(ChatFormatting.GRAY));
        event.getToolTip().add(note.text());
    }

    @SubscribeEvent
    public static void show(RenderGuiEvent.Post event) {
        var game = Minecraft.getInstance();
        if (game.player == null || game.level == null || game.options.hideGui || game.screen != null
                || !(game.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        var held = game.player.getMainHandItem();
        boolean book = held.is(Pyrion.JOURNAL.get());
        if (!book && !game.player.isShiftKeyDown()) return;
        if (held.isEmpty() || book) {
            var pos = hit.getBlockPos();
            var state = game.level.getBlockState(pos);
            if (state.is(Pyrion.RESEARCH_TABLE.get()) && game.level.getBlockEntity(pos) instanceof ResearchTable.Top top) {
                var piece = top.target(hit);
                var title = piece == null ? Component.translatable(state.getBlock().getDescriptionId()) : piece.sample.getHoverName();
                String action = book ? "consult" : piece == null ? "place" : "lift";
                label(event, title, hint(action));
                return;
            }
            if (!state.is(Pyrion.BREW_POT.get()) && !state.is(Pyrion.MECHANICAL_POT.get())) return;
            var entity = state.is(Pyrion.BREW_POT.get()) ? game.level.getBlockEntity(pos) : WorkshopFrame.machine(game.level, pos);
            if (entity instanceof Apothecary.Contents kettle) inspect(event, kettle, book);
            return;
        }
        boolean wrench = held.is(Pyrion.WRENCH.get());
        boolean pipe = held.is(Pyrion.PIPE.get().asItem());
        boolean mist = held.is(Pyrion.MIST.get().asItem());
        boolean spar = held.is(Pyrion.SPAR.get().asItem());
        boolean hopper = held.is(net.minecraft.world.item.Items.HOPPER);
        boolean shaft = held.is(Pyrion.GEARBOX.get().asItem()) || held.is(Pyrion.SHAFT.get().asItem()) || held.is(Pyrion.CRANK.get().asItem());
        if (!wrench && !pipe && !shaft && !mist && !spar && !hopper) return;
        var state = game.level.getBlockState(hit.getBlockPos());
        var face = WorkshopFace.at(state, hit.getDirection());
        if (face == null || pipe && face != WorkshopFace.FLUID_IN && face != WorkshopFace.FLUID_OUT
                || mist && face != WorkshopFace.MIST_IN && face != WorkshopFace.MIST_OUT
                || spar && face != WorkshopFace.SAILS
                || hopper && face != WorkshopFace.FEED && face != WorkshopFace.PRODUCT
                    && face != WorkshopFace.RETURN && face != WorkshopFace.ANVIL
                || shaft && face != WorkshopFace.POWER) return;
        String key = "hud.pyrion.port." + face.name().toLowerCase(Locale.ROOT);
        var label = Component.translatable(key);
        if (face == WorkshopFace.POWER) {
            if (game.level.getBlockEntity(hit.getBlockPos()) instanceof SailRotor rotor) {
                label = rotor.assembly == null ? Component.translatable("hud.pyrion.port.bearing")
                        : Component.translatable(key, rotor.assembly.load());
            } else label = Component.translatable(key, MechanicalDrive.loadFor(state));
        }
        var gui = event.getGuiGraphics();
        int x = gui.guiWidth() / 2;
        int y = gui.guiHeight() / 2 + 14;
        int half = game.font.width(label) / 2 + 5;
        gui.fill(x - half, y - 3, x + half, y + 11, 0xd0181416);
        gui.drawCenteredString(game.font, label, x, y, 0xfff5dcaa);
    }

    private static Component hint(String key, Object... args) {
        return Component.translatable("journal.pyrion.inspect." + key, args);
    }

    private static void inspect(RenderGuiEvent.Post event, Apothecary.Contents pot, boolean book) {
        var pending = pot.pendingResearch();
        if (pot.ready()) {
            var output = pot.items.get(Apothecary.RECEIVER);
            label(event, output.getHoverName().copy().append(" ×" + output.getCount()), hint("ready"));
            return;
        }
        if (!pot.mechanical() && !pot.heated()) {
            label(event, hint("water", pot.water / Apothecary.WATER),
                    Component.translatableWithFallback("pyrion.kettle.heat", "Light a campfire under the pot"));
            return;
        }
        if (pending != null && (pot.mechanical() || pot.manualSupplies())) {
            label(event, Alchemy.researchHint(pending), book ? hint("consult") : Component.translatable("pyrion.kettle.wait"));
            return;
        }
        var status = hint("water", pot.water / Apothecary.WATER);
        if (pot.tool() != null) status = status.copy().append(" · ").append(pot.items.get(Apothecary.TOOL).getHoverName());
        var source = pot.items.get(Apothecary.SOURCE);
        var receiver = pot.items.get(Apothecary.RECEIVER);
        Component action;
        if (!pot.mechanical() && pot.water < Apothecary.WATER) action = hint("dry");
        else if (!pot.mechanical() && pot.items.get(Apothecary.CRYSTAL).isEmpty()) action = hint("crystal");
        else if (source.isEmpty()) action = hint("source");
        else if (receiver.isEmpty() && pot.product() == null) {
            var batch = WorkshopMaterials.batches().stream().filter(b -> source.is(b.source())).findFirst();
            if (batch.isPresent()) action = hint("add", batch.get().receiver().getDescription());
            else if (Alchemy.recipes().extract(source, pot.tool()) != null) action = hint("add", Pyrion.VIAL.get().getDescription());
            else action = hint("receiver");
        } else if (pot.mechanical() && pot.water < Apothecary.WATER) action = hint("dry");
        else if (pot.mechanical() && pot.product() == null) action = hint("receiver");
        else if (pot.mechanical() && pot.pyrion < pot.dose()) action = hint("liquid");
        else if (pot.mechanical() && !pot.working()) action = hint("power");
        else if (!pot.mechanical() && pot.due == 0) action = Component.translatable("pyrion.kettle.wait");
        else {
            long remaining = Math.max(0, pot.due - pot.getLevel().getGameTime());
            long end = pot.progress < Apothecary.STEEP_TIME ? Apothecary.STEEP_TIME : Apothecary.BREW_TIME;
            float fraction = pot.mechanical() ? pot.animationPhase(0) : (end - remaining) / (float) Apothecary.BREW_TIME;
            action = hint("brewing", Math.clamp(Math.round(fraction * 100), 0, 99) + "%");
        }
        label(event, status, action);
    }

    private static void label(RenderGuiEvent.Post event, Component title, Component action) {
        var gui = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        int x = gui.guiWidth() / 2, y = gui.guiHeight() / 2 + 16;
        int half = Math.min(x - 3, Math.max(font.width(title), font.width(action)) / 2 + 6);
        gui.fill(x - half, y - 4, x + half, y + 23, 0xdc211b19);
        gui.fill(x - half, y - 4, x - half + 1, y + 23, 0xffd5a566);
        JournalButton.label(gui, font, title, x - half + 4, y, half * 2 - 8, 0xfff5dcaa);
        JournalButton.label(gui, font, action, x - half + 4, y + 11, half * 2 - 8, 0xffead9bd);
    }
}
