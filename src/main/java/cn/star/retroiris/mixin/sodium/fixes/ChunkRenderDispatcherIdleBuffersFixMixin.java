package cn.star.retroiris.mixin.sodium.fixes;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChunkRenderDispatcher.class)
public abstract class ChunkRenderDispatcherIdleBuffersFixMixin {
    // Embeddium 0.3.31 ChunkBuilderMixin 因 Forge 6 参构造器局部变量顺移误改 slot 9，在构造器入口将 countRenderBuilders 归零以跳过闲置堆外缓冲分配
    @ModifyVariable(
            method = "<init>(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/client/renderer/LevelRenderer;Ljava/util/concurrent/Executor;ZLnet/minecraft/client/renderer/ChunkBufferBuilderPack;I)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private static int retroiris$zeroIdleRenderBuilders(int countRenderBuilders) {
        if (!RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX.get() || !CompatGuard.isSodiumPresent()) {
            return countRenderBuilders;
        }
        return 0;
    }
}
