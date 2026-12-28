package dev.kansamu.pyrion.forge.regional;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;

/** Only the three inputs and single output for the regional recipe are staged here. */
final class RegionalFluxBatch {
    final NonNullList<ItemStack> items = NonNullList.withSize(4, ItemStack.EMPTY);
    int water;
    int pyrion;
    int progress;
    boolean approved;

    boolean complete() {
        return RegionalFluxRecipe.matches(items.get(0), items.get(1), items.get(2));
    }

    boolean use(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty()) {
            if (hand != InteractionHand.MAIN_HAND) return false;
            if (items.get(3).isEmpty() && !player.isShiftKeyDown()) {
                if (!complete() || !RegionalFluxRecipe.known(player)) return false;
                approved = true;
                return true;
            }
            for (int i = 3; i >= 0; i--) {
                if (items.get(i).isEmpty()) continue;
                player.setItemInHand(hand, items.set(i, ItemStack.EMPTY));
                approved = false;
                progress = 0;
                return true;
            }
            return false;
        }
        if (!items.get(3).isEmpty()) return false;
        boolean bucket = stack.is(Items.WATER_BUCKET);
        if (bucket || (stack.is(Items.POTION) && PotionUtils.getPotion(stack) == Potions.WATER)) {
            int amount = bucket ? 1000 : RegionalFluxRecipe.WATER;
            if (water + amount > 1000) return false;
            water += amount;
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player,
                    new ItemStack(bucket ? Items.BUCKET : Items.GLASS_BOTTLE)));
            return true;
        }
        int slot = RegionalFluxRecipe.slot(stack);
        if (slot < 0 || !items.get(slot).isEmpty()) return false;
        items.set(slot, stack.copyWithCount(1));
        if (!player.getAbilities().instabuild) stack.shrink(1);
        if (complete()) approved = RegionalFluxRecipe.known(player);
        return true;
    }

    boolean advance(boolean powered) {
        if (!approved || !powered || !complete() || !items.get(3).isEmpty()
                || water < RegionalFluxRecipe.WATER || pyrion < RegionalFluxRecipe.PYRION) return false;
        if (++progress == RegionalFluxRecipe.TICKS) {
            water -= RegionalFluxRecipe.WATER;
            pyrion -= RegionalFluxRecipe.PYRION;
            items.clear();
            items.set(3, RegionalFluxRecipe.result());
            progress = 0;
            approved = false;
        }
        return true;
    }

    CompoundTag save() {
        CompoundTag tag = ContainerHelper.saveAllItems(new CompoundTag(), items);
        tag.putInt("Water", water);
        tag.putInt("Pyrion", pyrion);
        tag.putInt("Progress", progress);
        tag.putBoolean("Approved", approved);
        return tag;
    }

    static RegionalFluxBatch load(CompoundTag tag) {
        RegionalFluxBatch batch = new RegionalFluxBatch();
        ContainerHelper.loadAllItems(tag, batch.items);
        batch.water = Mth.clamp(tag.getInt("Water"), 0, 1000);
        batch.pyrion = Mth.clamp(tag.getInt("Pyrion"), 0, RegionalFluxRecipe.PYRION);
        batch.approved = tag.getBoolean("Approved") && batch.complete();
        batch.progress = Mth.clamp(tag.getInt("Progress"), 0, RegionalFluxRecipe.TICKS - 1);
        return batch;
    }
}
