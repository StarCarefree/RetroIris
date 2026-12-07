package cn.star.retroiris.mixin.iris.perf;

import cn.star.retroiris.iris.perf.NoOpVertexConsumer;
import cn.star.retroiris.iris.perf.RenderPassOptState;
import cn.star.retroiris.iris.perf.ShadowEntityCuller;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.irisshaders.batchedentityrendering.impl.FullyBufferedMultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FullyBufferedMultiBufferSource.class)
public abstract class FullyBufferedMultiBufferSourceShadowGlintMixin {
    @Inject(
            method = "getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void retroiris$skipShadowGlintBuffer(RenderType renderType, CallbackInfoReturnable<VertexConsumer> cir) {
        if (RenderPassOptState.isSkipShadowGlint() && ShadowEntityCuller.isGlintRenderType(renderType)) {
            cir.setReturnValue(NoOpVertexConsumer.get());
        }
    }
}
