package cn.star.retroiris.mixin.iris.fixes;

import net.irisshaders.batchedentityrendering.impl.BlendingStateHolder;
import net.irisshaders.batchedentityrendering.impl.TransparencyType;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.renderer.RenderType$CompositeRenderType", priority = 1500)
public class CompositeRenderTypeDepthOrderMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void retroiris$sortNoDepthTestLast(
            String name,
            com.mojang.blaze3d.vertex.VertexFormat format,
            com.mojang.blaze3d.vertex.VertexFormat.Mode mode,
            int bufferSize,
            boolean affectsCrumbling,
            boolean sortOnUpload,
            RenderType.CompositeState state,
            CallbackInfo ci
    ) {
        if ((Object) this instanceof BlendingStateHolder holder
                && ((CompositeStateDepthAccessor) (Object) state).retroiris$getDepthTestState()
                == RenderStateShardDepthAccessor.retroiris$getNoDepthTest()) {
            holder.setTransparencyType(TransparencyType.WATER_MASK);
        }
    }
}
