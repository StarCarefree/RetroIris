package cn.star.retroiris.mixin.iris.fixes;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.irisshaders.iris.shadows.ShadowCompositeRenderer;
import net.irisshaders.iris.targets.RenderTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ShadowCompositeRenderer.class)
public class ShadowCompositeRendererMipmapMixin {
    @WrapWithCondition(
            method = "renderAll",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/irisshaders/iris/shadows/ShadowCompositeRenderer;resetRenderTarget(Lnet/irisshaders/iris/targets/RenderTarget;)V"
            ),
            remap = false
    )
    private boolean retroiris$keepShadowMipmapState(RenderTarget target) {
        return false;
    }
}
