package cn.star.retroiris.mixin.iris.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.iris.perf.RenderPassOptState;
import net.irisshaders.iris.mixin.LevelRendererAccessor;
import net.irisshaders.iris.shadows.ShadowRenderer;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShadowRenderer.class)
public abstract class ShadowRendererTranslucentCullMixin {
    @Shadow(remap = false)
    private boolean packHasVoxelization;

    @Shadow(remap = false)
    @Final
    private Float fov;

    @Inject(
            method = "renderShadows(Lnet/irisshaders/iris/mixin/LevelRendererAccessor;Lnet/minecraft/client/Camera;)V",
            at = @At("HEAD"),
            remap = false
    )
    private void retroiris$beginShadowPassCullState(LevelRendererAccessor levelRenderer, Camera playerCamera, CallbackInfo ci) {
        boolean allow = RetroIrisConfig.IrisPerf.SHADOW_TRANSLUCENT_BACKFACE_CULL.get()
                && !this.packHasVoxelization
                && this.fov == null;
        RenderPassOptState.setAllowShadowTranslucentCull(allow);
    }

    @Inject(
            method = "renderShadows(Lnet/irisshaders/iris/mixin/LevelRendererAccessor;Lnet/minecraft/client/Camera;)V",
            at = @At("RETURN"),
            remap = false
    )
    private void retroiris$endShadowPassCullState(LevelRendererAccessor levelRenderer, Camera playerCamera, CallbackInfo ci) {
        RenderPassOptState.setAllowShadowTranslucentCull(false);
    }
}
