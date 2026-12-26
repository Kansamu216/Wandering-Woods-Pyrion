package dev.kansamu.pyrion;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import static dev.kansamu.pyrion.TrailBag.*;
import static dev.kansamu.pyrion.TrailClient.*;

/** Client thread only. Keep world opening and any confirmation scoped to the new run. */
final class TrailRestore {
    static final String SOURCE = System.getProperty("pyrion.trailRestore", "");
    private static boolean confirmed, cancelled;
    private static long lastLog;
    private static String previous = "";

    static void sandbox(Minecraft mc, boolean existing) throws IOException {
        var root = ROOT.toRealPath();
        var id = root.getFileName().toString();
        check(root.equals(ROOT) && root.equals(mc.gameDirectory.toPath().toRealPath())
                && root.getParent().endsWith("build/review/p0") && id.matches("p0-[0-9]+"), "unsafe run " + ROOT);
        check(SOURCE.isEmpty() || SOURCE.matches("p0-[0-9]+") && !id.equals(SOURCE), "unsafe restore id");
        var saves = root.resolve("saves");
        var world = saves.resolve(NAME);
        check(Files.notExists(saves, LinkOption.NOFOLLOW_LINKS) || saves.equals(saves.toRealPath()), "linked saves");
        if (existing) {
            var data = world.resolve("level.dat");
            check(world.equals(world.toRealPath()) && Files.isRegularFile(data, LinkOption.NOFOLLOW_LINKS)
                    && data.equals(data.toRealPath()), "missing or linked trail save");
        } else check(Files.notExists(world, LinkOption.NOFOLLOW_LINKS), "refuse existing save");
    }

    static void open(Minecraft mc) throws IOException {
        sandbox(mc, true);
        check(mc.screen instanceof TitleScreen && mc.getSingleplayerServer() == null && mc.level == null
                && mc.player == null && (saved != null || !SOURCE.isEmpty()), "unexpected trail open");
        confirmed = cancelled = false;
        next(14);
        log("OPEN world=" + NAME + " mode=" + (saved == null ? "clone" : "rejoin"));
        mc.createWorldOpenFlows().openWorld(NAME, () -> cancelled = true);
    }

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents t ? t.getKey() : "";
    }

    static void monitor(Minecraft mc) throws IOException {
        if (stage != 0 && stage != 14 && stage != 15 && stage != 16 && stage != 20) return;
        var screen = mc.screen;
        var overlay = mc.getOverlay();
        long now = System.nanoTime();
        String state = "stage=" + stage + " screen=" + (screen == null ? "-" : screen.getClass().getName()
                + " key=" + key(screen.getTitle()) + " title=" + screen.getTitle().getString())
                + " overlay=" + (overlay == null ? "-" : overlay.getClass().getName())
                + " server=" + (mc.getSingleplayerServer() != null) + " player=" + (mc.player != null)
                + " level=" + (mc.level != null) + " pending=" + (wait != null && !wait.isDone());
        if (!previous.equals(state) || now - lastLog >= 10_000_000_000L) {
            log("SCREEN " + state + " ticks=" + ticks);
            previous = state;
            lastLog = now;
        }
        check(now - stageStart < 90_000_000_000L, "screen timeout " + state);
        if (stage != 14) return;
        check(!cancelled, "openWorld cancelled " + state);
        if (overlay != null || screen == null) return;
        check(!(screen instanceof TitleScreen), "returned to title during openWorld");
        if (!(screen instanceof BackupConfirmScreen || screen instanceof ConfirmScreen)) return;
        String title = key(screen.getTitle());
        String action;
        if (screen.getClass() == BackupConfirmScreen.class && title.equals("selectWorld.backupQuestion.experimental"))
            action = "selectWorld.backupJoinSkipButton";
        else if (screen.getClass() == ConfirmScreen.class && title.equals("selectWorld.warning.experimental.title"))
            action = "gui.yes";
        else throw new IllegalStateException("refuse confirmation " + state);
        // The callback may leave the same screen visible while the bundled pack loads.
        if (confirmed) return;
        check(mc.getSingleplayerServer() == null && mc.player == null && mc.level == null, "unexpected confirmation");
        sandbox(mc, true);
        var buttons = screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> key(b.getMessage()).equals(action)).toList();
        check(buttons.size() == 1, "expected one " + action + " in " + state);
        var button = buttons.getFirst();
        if (!button.visible || !button.active) return;
        confirmed = true;
        log("EXPERIMENTAL title=" + title + " action=" + action);
        button.onPress();
    }
}
