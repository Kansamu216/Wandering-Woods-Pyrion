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
    record Example(ItemStack gear, ItemStack material, ItemStack result, ItemStack returned) {}
    private record Group(Operation operation, int cost) {}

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
        return groups.entrySet().stream().map(entry -> new AssemblyDisplay(null, entry.getKey().operation(),
                entry.getKey().cost(), List.copyOf(entry.getValue()))).toList();
    }

    private static ItemStack add(Level level, LinkedHashMap<Group, List<Example>> groups,
                                 ItemStack gear, ItemStack material) {
        var table = new EquipmentAssembly();
        table.setInput(EquipmentAssembly.EQUIPMENT, gear);
        table.setInput(5, material);
        var preview = table.preview(level);
        if (preview.result().isEmpty()) return ItemStack.EMPTY;
        var operation = EquipmentAssembly.operation(gear, preview.result());
        var group = new Group(operation, preview.cost());
        groups.computeIfAbsent(group, ignored -> new ArrayList<>())
                .add(new Example(gear, material, preview.result(), GearModule.installed(gear).copy()));
        return preview.result();
    }
}
