package dev.kansamu.pyrion;

import dev.kansamu.pyrion.EquipmentAssembly.Operation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A data-pack assembly plan, or linked examples of one operation on existing equipment. */
record AssemblyDisplay(ForgingPlan plan, Operation operation, int cost, List<Example> examples) {
    record Example(ItemStack gear, ItemStack material, ItemStack gem, ItemStack result, ItemStack returned) {}
    private record Group(Operation operation, int cost, boolean hasGem) {}

    static AssemblyDisplay assembly(ForgingPlan plan) {
        return new AssemblyDisplay(plan, Operation.ASSEMBLE, plan.cost, List.of());
    }

    static List<AssemblyDisplay> modifications(Level level) {
        var groups = new LinkedHashMap<Group, List<Example>>();
        for (var item : BuiltInRegistries.ITEM) {
            var gear = new ItemStack(item);
            if (!GearCharge.accepts(gear)) continue;
            add(level, groups, gear, new ItemStack(RegionalCraft.STEEL.get()));
            var fitted = new ArrayList<ItemStack>();
            for (var core : InlayCore.values()) {
                var result = add(level, groups, gear, new ItemStack(core.get()));
                if (!result.isEmpty()) fitted.add(result);
            }
            for (int i = 0; i < fitted.size(); i++) {
                add(level, groups, fitted.get(i), ItemStack.EMPTY);
                // One swap per fitted core covers every compatible replacement without a cross product.
                if (fitted.size() > 1) {
                    var next = fitted.get((i + 1) % fitted.size());
                    add(level, groups, fitted.get(i), GearModule.installed(next).copy());
                }
            }
        }
        return pages(groups);
    }

    // Repairs share ASSEMBLE with reinforcement, but have their own inputs and caption.
    static List<AssemblyDisplay> repairs(Level level) {
        var groups = new LinkedHashMap<Group, List<Example>>();
        for (var item : BuiltInRegistries.ITEM) {
            var gear = new ItemStack(item);
            if (!GearCharge.accepts(gear) || !gear.isDamageableItem()) continue;
            for (var sample : List.of(gear, GearCharge.reinforce(gear))) {
                if (sample.isEmpty()) continue;
                // Leave enough damage for a half repair to remain visibly distinct.
                sample.setDamageValue(sample.getMaxDamage() * 3 / 4);
                var spring = new ItemStack(Pyrion.REED_SPRING.get());
                add(level, groups, sample, spring);
                for (var gem : RegionalCraft.Gem.values()) {
                    add(level, groups, sample, spring, new ItemStack(gem.item.get()));
                }
            }
        }
        return pages(groups);
    }

    boolean repair() {
        return plan == null && examples.getFirst().material().is(Pyrion.REED_SPRING.get());
    }

    private static List<AssemblyDisplay> pages(LinkedHashMap<Group, List<Example>> groups) {
        return groups.entrySet().stream().map(entry -> new AssemblyDisplay(null, entry.getKey().operation(),
                entry.getKey().cost(), List.copyOf(entry.getValue()))).toList();
    }

    private static ItemStack add(Level level, LinkedHashMap<Group, List<Example>> groups,
                                 ItemStack gear, ItemStack material) {
        return add(level, groups, gear, material, ItemStack.EMPTY);
    }

    private static ItemStack add(Level level, LinkedHashMap<Group, List<Example>> groups,
                                 ItemStack gear, ItemStack material, ItemStack gem) {
        var table = new EquipmentAssembly();
        table.setInput(EquipmentAssembly.EQUIPMENT, gear);
        table.setInput(5, material);
        if (!gem.isEmpty()) table.setInput(6, gem);
        var preview = table.preview(level);
        if (preview.result().isEmpty()) return ItemStack.EMPTY;
        var operation = EquipmentAssembly.operation(gear, preview.result());
        var group = new Group(operation, preview.cost(), !gem.isEmpty());
        var returned = operation == Operation.REMOVE || operation == Operation.SWAP
                ? GearModule.installed(gear).copy() : ItemStack.EMPTY;
        groups.computeIfAbsent(group, ignored -> new ArrayList<>())
                .add(new Example(gear, material, gem, preview.result(), returned));
        return preview.result();
    }
}
