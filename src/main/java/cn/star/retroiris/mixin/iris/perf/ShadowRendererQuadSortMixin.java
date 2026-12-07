package cn.star.retroiris.mixin.iris.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.iris.perf.RenderPassOptState;
import cn.star.retroiris.iris.perf.ShadowQuadSortGuard;
import net.irisshaders.iris.mixin.LevelRendererAccessor;
import net.irisshaders.iris.shaderpack.programs.ProgramSource;
import net.irisshaders.iris.shaderpack.properties.PackDirectives;
import net.irisshaders.iris.shadows.ShadowCompositeRenderer;
import net.irisshaders.iris.shadows.ShadowRenderTargets;
import net.irisshaders.iris.shadows.ShadowRenderer;
import net.irisshaders.iris.uniforms.custom.CustomUniforms;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShadowRenderer.class)
public abstract class ShadowRendererQuadSortMixin {
    @Shadow(remap = false)
    private boolean packHasVoxelization;

    @Unique
    private boolean retroiris$shadowBlendDisabled;

    @Unique
    private boolean retroiris$usesImages;

    @Inject(
            method = "<init>(Lnet/irisshaders/iris/shaderpack/programs/ProgramSource;Lnet/irisshaders/iris/shaderpack/properties/PackDirectives;Lnet/irisshaders/iris/shadows/ShadowRenderTargets;Lnet/irisshaders/iris/shadows/ShadowCompositeRenderer;Lnet/irisshaders/iris/uniforms/custom/CustomUniforms;Z)V",
            at = @At("RETURN"),
            remap = false
    )
    private void retroiris$captureShadowBlendState(
            ProgramSource shadow,
            PackDirectives directives,
            ShadowRenderTargets shadowRenderTargets,
            ShadowCompositeRenderer compositeRenderer,
            CustomUniforms customUniforms,
            boolean separateHardwareSamplers,
            CallbackInfo ci
    ) {
        this.retroiris$shadowBlendDisabled = ShadowQuadSortGuard.isShadowBlendDisabled(shadow);
    }

    @Inject(method = "setUsesImages(Z)V", at = @At("HEAD"), remap = false)
    private void retroiris$trackShadowUsesImages(boolean usesImages, CallbackInfo ci) {
        this.retroiris$usesImages = usesImages;
    }

    @Inject(
            method = "renderShadows(Lnet/irisshaders/iris/mixin/LevelRendererAccessor;Lnet/minecraft/client/Camera;)V",
            at = @At("HEAD"),
            remap = false
    )
    private void retroiris$beginShadowQuadSortGuard(LevelRendererAccessor levelRenderer, Camera playerCamera, CallbackInfo ci) {
        RenderPassOptState.setSkipShadowQuadSort(
                ShadowQuadSortGuard.canSkipShadowQuadSort(
                        RetroIrisConfig.IrisPerf.SHADOW_SKIP_TRANSLUCENT_SORT.get(),
                        true,
                        this.packHasVoxelization,
                        this.retroiris$usesImages,
                        this.retroiris$shadowBlendDisabled
                )
        );
    }

    @Inject(
            method = "renderShadows(Lnet/irisshaders/iris/mixin/LevelRendererAccessor;Lnet/minecraft/client/Camera;)V",
            at = @At("RETURN"),
            remap = false
    )
    private void retroiris$endShadowQuadSortGuard(LevelRendererAccessor levelRenderer, Camera playerCamera, CallbackInfo ci) {
        RenderPassOptState.setSkipShadowQuadSort(false);
    }
}
