package dev.kansamu.pyrion.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * At shutdown processUnloads drains its queue without a time limit. If a chunk
 * was reclaimed for generation while its previous unload callback was pending,
 * a completed save future can put the callback straight back in that same queue.
 * Yield to the next chunk tick so queued generation releases can run.
 */
@Mixin(ChunkMap.class)
abstract class GroveShutdownMixin {
    @Shadow @Final private Long2ObjectLinkedOpenHashMap<ChunkHolder> pendingUnloads;
    @Shadow @Final ServerLevel level;
    @Shadow private void scheduleUnload(long pos, ChunkHolder holder) { throw new AssertionError(); }
    @Unique private boolean pyrion$logged;
    @Unique private final Set<Long> pyrion$deferredUnloads = new HashSet<>();

    @Inject(method="scheduleUnload", at=@At("HEAD"), cancellable=true)
    private void pyrion$yieldUnload(long pos, ChunkHolder holder, CallbackInfo ci) {
        if (level.getServer().isRunning() || holder.getGenerationRefCount() == 0 || !holder.getSaveSyncFuture().isDone()) return;
        // A replaced holder is no longer ours to unload. Never remove a ticket or
        // modify the pending map. Vanilla still owns saving and releasing the chunk.
        if (!pyrion$logged) {
            pyrion$logged = true;
            com.mojang.logging.LogUtils.getLogger().debug("Deferring occupied unload at shutdown in {} (pending={})",
                    level.dimension().location(), pendingUnloads.get(pos) == holder);
        }
        if (pendingUnloads.get(pos) == holder) pyrion$deferredUnloads.add(pos);
        ci.cancel();
    }

    @Inject(method="processUnloads", at=@At("HEAD"))
    private void pyrion$resumeUnload(BooleanSupplier time, CallbackInfo ci) {
        if (pyrion$deferredUnloads.isEmpty()) return;
        var iterator = pyrion$deferredUnloads.iterator();
        while (iterator.hasNext()) {
            long pos = iterator.next();
            var holder = pendingUnloads.get(pos);
            if (holder != null && holder.getGenerationRefCount() != 0) continue;
            iterator.remove();
            if (holder != null) scheduleUnload(pos, holder);
        }
    }
}
