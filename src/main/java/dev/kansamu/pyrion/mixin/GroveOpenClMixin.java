package dev.kansamu.pyrion.mixin;

import com.bawnorton.mixinsquared.TargetHandler;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * C2ME OpenCL 0.4.0-alpha.0.124 cannot compile ForestRelief. Skip only its
 * per-world setup, leaving the CL context null as in C2ME's own CPU fallback.
 * The generated handler prefix varies with the installed mods. Apply after
 * the optional handler has merged and never cancel ChunkMap construction.
 */
@Mixin(value = ChunkMap.class, priority = 1200)
abstract class GroveOpenClMixin {
    @Shadow @Final ServerLevel level;

    @TargetHandler(mixin = "com.ishland.c2me.opts.accel.opencl.mixin.MixinThreadedAnvilChunkStorage", name = "postInit")
    @Inject(method = "@MixinSquared:Handler",
            at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void pyrion$skipUnsupportedRouter(CallbackInfo original, CallbackInfo ci) {
        if (level.dimension().location().equals(ResourceLocation.fromNamespaceAndPath("pyrion", "wandering_woods"))) {
            LogUtils.getLogger().info("Using CPU terrain generation for {} (C2ME OpenCL does not support ForestRelief)",
                    level.dimension().location());
            ci.cancel();
        }
    }
}
