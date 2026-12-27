package dev.kansamu.pyrion.forge.machine;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;

/**
 * Stable automation entry point for machine faces.
 *
 * The first slice exposes the same three-slot handler on every side. The
 * face-specific hatch and tray routing can be layered on after the machine
 * contract is exercised in 1.20.1.
 */
public final class FurnacePorts {
    private FurnacePorts() {
    }

    public static LazyOptional<IItemHandler> items(BlockEntity entity, Direction side) {
        return entity.getCapability(ForgeCapabilities.ITEM_HANDLER, side);
    }
}
