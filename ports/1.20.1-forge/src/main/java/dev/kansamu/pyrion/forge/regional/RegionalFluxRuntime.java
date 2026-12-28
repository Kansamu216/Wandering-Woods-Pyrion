package dev.kansamu.pyrion.forge.regional;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries;
import dev.kansamu.pyrion.forge.machine.kinetics.KineticBlockEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.common.Mod;

/** The port's single-block pot has no block entity. Keep just the flux batch at its position. */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RegionalFluxRuntime extends SavedData {
    private static final String KEY = "pyrion_regional_flux";
    private final Map<BlockPos, RegionalFluxBatch> batches = new HashMap<>();

    private static RegionalFluxRuntime load(CompoundTag tag) {
        var data = new RegionalFluxRuntime();
        ListTag entries = tag.getList("Batches", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            data.batches.put(BlockPos.of(entry.getLong("Pos")), RegionalFluxBatch.load(entry));
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        ListTag entries = new ListTag();
        batches.forEach((pos, batch) -> {
            CompoundTag entry = batch.save();
            entry.putLong("Pos", pos.asLong());
            entries.add(entry);
        });
        tag.put("Batches", entries);
        return tag;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getUseBlock() == Event.Result.DENY
                || event.getUseItem() == Event.Result.DENY) return;
        BlockPos pos = event.getPos();
        var level = event.getLevel();
        if (!level.getBlockState(pos).is(PyrionForgeContentCoverageRegistries.MECHANICAL_BREW_POT.get())
                || level.getBlockEntity(pos) != null) return;
        var player = event.getEntity();
        if (!player.mayBuild() || player.isSpectator() || !level.mayInteract(player, pos)) return;
        if (!(level instanceof ServerLevel server)) {
            // Avoid client-side placement of sand or water before the server accepts the input.
            var held = event.getItemStack();
            if (RegionalFluxRecipe.slot(held) >= 0 || held.is(Items.WATER_BUCKET)) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
            return;
        }
        var data = server.getDataStorage().computeIfAbsent(RegionalFluxRuntime::load, RegionalFluxRuntime::new, KEY);
        RegionalFluxBatch batch = data.batches.get(pos);
        if (batch == null) batch = new RegionalFluxBatch();
        if (!batch.use(player, event.getHand())) return;
        if (batch.items.stream().allMatch(stack -> stack.isEmpty()) && batch.water == 0 && batch.pyrion == 0) {
            data.batches.remove(pos);
        } else {
            data.batches.put(pos.immutable(), batch);
        }
        data.setDirty();
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var data = level.getDataStorage().get(RegionalFluxRuntime::load, KEY);
        if (data == null) return;
        var iterator = data.batches.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            BlockPos pos = entry.getKey();
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            var batch = entry.getValue();
            if (!state.is(PyrionForgeContentCoverageRegistries.MECHANICAL_BREW_POT.get())
                    || level.getBlockEntity(pos) != null) {
                iterator.remove();
                data.setDirty();
                Containers.dropContents(level, pos, batch.items);
                continue;
            }
            if (!batch.approved || !batch.complete()) continue;
            var front = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            var rear = pos.relative(front.getOpposite());
            var right = pos.relative(front.getClockWise());
            var left = pos.relative(front.getCounterClockWise());
            if (batch.water < RegionalFluxRecipe.WATER && level.hasChunkAt(right)
                    && level.getFluidState(right).isSourceOfType(Fluids.WATER)) {
                batch.water = RegionalFluxRecipe.WATER;
                data.setDirty();
            }
            if (batch.pyrion < RegionalFluxRecipe.PYRION && level.hasChunkAt(rear)) {
                var source = level.getBlockEntity(rear);
                if (source != null) {
                    var port = source.getCapability(ForgeCapabilities.FLUID_HANDLER, front).orElse(null);
                    if (port != null) {
                        FluidStack request = new FluidStack(PyrionForgeFluidRegistries.PYRION.get(),
                                RegionalFluxRecipe.PYRION - batch.pyrion);
                        FluidStack moved = port.drain(request, IFluidHandler.FluidAction.EXECUTE);
                        if (!moved.isEmpty()) {
                            batch.pyrion += moved.getAmount();
                            data.setDirty();
                        }
                    }
                }
            }
            if (batch.advance(level.hasChunkAt(left) && level.getBlockEntity(left) instanceof KineticBlockEntity drive
                    && drive.powered() && drive.speed() != 0)) data.setDirty();
        }
    }
}
