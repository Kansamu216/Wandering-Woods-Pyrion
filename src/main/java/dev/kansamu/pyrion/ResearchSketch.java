package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

/** Item links in tabletop sketches and brewing instructions. */
record ResearchSketch(List<Sample> samples, int height, int pitch) {
    record Sample(int x, int y, int size, ItemStack item) {}

    static ResearchSketch row(int width, List<ItemStack> items) {
        int pitch = Math.min(29, width / items.size());
        int left = (width - (items.size() - 1) * pitch - 16) / 2;
        var samples = new ArrayList<Sample>();
        for (var item : items) {
            samples.add(new Sample(left, 3, 16, item));
            left += pitch;
        }
        return new ResearchSketch(samples, 25, pitch);
    }

    static ResearchSketch forEntry(Level level, FieldStudy study, int stage, int width) {
        return level.getRecipeManager().getAllRecipesFor(ResearchPlan.TYPE.get()).stream()
                .filter(holder -> holder.value().study() == study && holder.value().finding().bit == (1 << stage)
                        && holder.value().cells().size() > 1)
                .min(Comparator.comparingInt((RecipeHolder<ResearchPlan> holder) -> sketchRank(holder.value()))
                        .thenComparing(RecipeHolder::id))
                .map(holder -> layout(holder.value(), width)).orElse(null);
    }

    // The first alchemy note uses berries and a prism. Later notes illustrate the bottled route.
    private static int sketchRank(ResearchPlan plan) {
        if (plan.study() == FieldStudy.ALCHEMY) {
            var cells = plan.cells();
            boolean berries = cells.get(1).ingredient().test(Items.GLOW_BERRIES.getDefaultInstance());
            boolean prism = cells.getFirst().ingredient().test(Alchemy.Tool.PRISM.item.get().getDefaultInstance());
            if (berries && prism) return 0;
        }
        return plan.cells().size();
    }

    private static ResearchSketch layout(ResearchPlan plan, int width) {
        var cells = plan.cells();
        var x = cells.stream().mapToInt(ResearchPlan.Cell::forward).summaryStatistics();
        var y = cells.stream().mapToInt(ResearchPlan.Cell::right).summaryStatistics();
        int columns = x.getMax() - x.getMin() + 1;
        int pitch = Math.min(29, width / columns);
        int size = Math.min(pitch - 3, 16);
        int left = (width - columns * pitch + pitch - size) / 2;
        var samples = new ArrayList<Sample>();
        for (var cell : cells) {
            var options = cell.ingredient().getItems();
            if (options.length == 0) continue;
            samples.add(new Sample(left + (cell.forward() - x.getMin()) * pitch,
                    (cell.right() - y.getMin()) * pitch + 3, size, options[0]));
        }
        return new ResearchSketch(samples, (y.getMax() - y.getMin()) * pitch + size + 10, pitch);
    }

    void draw(GuiGraphics g, JournalSheet sheet, int left, int top, int color) {
        for (var from : samples) {
            int x = left + from.x + from.size / 2, y = top + from.y + from.size / 2;
            for (var to : samples) {
                if (from.y == to.y && to.x - from.x == pitch) {
                    g.hLine(x, left + to.x + to.size / 2, y, color);
                }
                if (from.x == to.x && to.y - from.y == pitch) {
                    g.vLine(x, y, top + to.y + to.size / 2, color);
                }
            }
        }
        for (var sample : samples) {
            int x = left + sample.x, y = top + sample.y;
            int size = sample.size;
            g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xffdec79d);
            g.renderOutline(x - 1, y - 1, size + 2, size + 2, color);
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(size / 16f, size / 16f, 1);
            g.renderItem(sample.item, 0, 0);
            g.pose().popPose();
            sheet.item(sample.item, x, y, size, size, 1);
        }
    }
}
