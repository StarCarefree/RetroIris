package cn.star.retroiris.mixin.iris.fixes;

import net.irisshaders.batchedentityrendering.impl.Groupable;
import net.irisshaders.iris.vertices.ImmediateState;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = BlockEntityRenderDispatcher.class, priority = 500)
public class BlockEntityRenderDispatcherLevelCheckMixin {
    // 非世界渲染阶段剥离 Groupable 接口，使后续 Oculus 包装逻辑自然跳过
    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource retroiris$unwrapOutsideLevel(MultiBufferSource bufferSource) {
        if (!ImmediateState.isRenderingLevel && bufferSource instanceof Groupable) {
            return bufferSource::getBuffer;
        }
        return bufferSource;
    }
}
