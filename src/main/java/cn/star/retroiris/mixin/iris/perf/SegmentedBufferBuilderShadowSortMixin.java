package cn.star.retroiris.mixin.iris.perf;

import cn.star.retroiris.iris.perf.RenderPassOptState;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.irisshaders.batchedentityrendering.impl.SegmentedBufferBuilder;
import net.irisshaders.iris.shadows.ShadowRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SegmentedBufferBuilder.class)
public abstract class SegmentedBufferBuilderShadowSortMixin {
    @ModifyReturnValue(
            method = "shouldSortOnUpload(Lnet/minecraft/client/renderer/RenderType;)Z",
            at = @At("RETURN"),
            remap = false
    )
    private static boolean retroiris$skipShadowQuadSorting(boolean original) {
        if (!original) {
            return false;
        }
        return !(ShadowRenderer.ACTIVE && RenderPassOptState.isSkipShadowQuadSort());
    }
}
