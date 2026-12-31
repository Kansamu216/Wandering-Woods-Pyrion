package dev.kansamu.pyrion;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;

final class GardenFreight {
    private static final int LIMIT = 8;
    private static final String NEXT = "pyrion:garden_freight_next";

    private GardenFreight() {}

    static boolean transfer(ServerLevel level, HopperBlockEntity hopper, BarrelBlockEntity barrel) {
        var pos = barrel.getBlockPos();
        // A missing entity section could hide the only sample. Never request a chunk.
        for (var face : Direction.Plane.HORIZONTAL) {
            var adjacent = pos.relative(face);
            if (!level.hasChunkAt(adjacent) || !level.areEntitiesLoaded(ChunkPos.asLong(adjacent))) return false;
        }
        var frames = level.getEntitiesOfClass(ItemFrame.class, new AABB(pos).inflate(.125),
                frame -> frame.isAlive() && !frame.getItem().isEmpty()
                        && frame.getPos().equals(pos.relative(frame.getDirection())));
        boolean filtered = !frames.isEmpty();
        int slots = hopper.getContainerSize();
        int start = filtered ? Math.floorMod(hopper.getPersistentData().getInt(NEXT), slots) : 0;
        int remaining = LIMIT;
        for (int i = 0; i < slots && remaining > 0; i++) {
            int slot = (start + i) % slots;
            var stack = hopper.getItem(slot);
            if (stack.isEmpty() || filtered && frames.stream().noneMatch(frame ->
                    ItemStack.isSameItemSameComponents(frame.getItem(), stack))) continue;
            while (!stack.isEmpty() && remaining > 0) {
                int target = destination(barrel, stack);
                if (target < 0) break;
                var held = barrel.getItem(target);
                int count = Math.min(remaining, barrel.getMaxStackSize(stack) - held.getCount());
                if (count <= 0) break;
                var moved = stack.split(count);
                int sent = moved.getCount();
                if (held.isEmpty()) barrel.setItem(target, moved);
                else held.grow(sent);
                // Preserve the original single destination pulse for unmarked barrels.
                if (!filtered) return true;
                // Rotate first choice even when a small stack leaves room for another slot.
                if (remaining == LIMIT) hopper.getPersistentData().putInt(NEXT, (slot + 1) % slots);
                remaining -= sent;
            }
        }
        return remaining < LIMIT;
    }

    private static int destination(BarrelBlockEntity barrel, ItemStack stack) {
        int empty = -1;
        for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
            var held = barrel.getItem(slot);
            if (held.isEmpty()) {
                if (empty < 0) empty = slot;
            } else if (ItemStack.isSameItemSameComponents(held, stack)
                    && held.getCount() < barrel.getMaxStackSize(held)) {
                return slot;
            }
        }
        return empty;
    }
}
