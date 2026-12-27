package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

public final class ForgingTableBlockEntity extends WorkshopMachine {
    private static final String RECIPE_ID_TAG = "ForgingRecipeId";
    private static final String OPERATION_TAG = "ForgingOperation";
    private static final String PYRION_COST_TAG = "ForgingPyrionCost";
    private static final String UPGRADE_TAG = "ForgingUpgrade";

    private ResourceLocation activeRecipeId;
    private String activeOperation = "legacy";
    private int activePyrionCost;
    private boolean activeUpgrade;

    public ForgingTableBlockEntity(BlockPos pos, BlockState state) {
        super(PyrionForgeMachineRegistries.FORGING_TABLE_BLOCK_ENTITY, pos, state, Kind.FORGING_TABLE);
    }

    @Override
    protected ProcessingPlan resolveProcessingPlan() {
        ForgingRecipeAccess.Resolved resolved = ForgingRecipeAccess.find(
                level,
                getItem(INPUT),
                getItem(AUXILIARY));
        if (resolved == null) {
            clearActiveRecipe();
            return super.resolveProcessingPlan();
        }

        activeRecipeId = resolved.recipe().getId();
        activeOperation = resolved.recipe().operation();
        activePyrionCost = resolved.recipe().pyrionCost();
        activeUpgrade = resolved.recipe().upgrade();
        return resolved.plan();
    }

    public ResourceLocation activeRecipeId() {
        return activeRecipeId;
    }

    public String activeOperation() {
        return activeOperation;
    }

    public int activePyrionCost() {
        return activePyrionCost;
    }

    public boolean activeUpgrade() {
        return activeUpgrade;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (activeRecipeId != null) {
            tag.putString(RECIPE_ID_TAG, activeRecipeId.toString());
        }
        tag.putString(OPERATION_TAG, activeOperation);
        tag.putInt(PYRION_COST_TAG, activePyrionCost);
        tag.putBoolean(UPGRADE_TAG, activeUpgrade);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        activeRecipeId = tag.contains(RECIPE_ID_TAG)
                ? ResourceLocation.tryParse(tag.getString(RECIPE_ID_TAG))
                : null;
        activeOperation = tag.getString(OPERATION_TAG);
        if (activeOperation.isEmpty()) {
            activeOperation = "legacy";
        }
        activePyrionCost = Math.max(0, tag.getInt(PYRION_COST_TAG));
        activeUpgrade = tag.getBoolean(UPGRADE_TAG);
    }

    private void clearActiveRecipe() {
        activeRecipeId = null;
        activeOperation = "legacy";
        activePyrionCost = 0;
        activeUpgrade = false;
    }
}
