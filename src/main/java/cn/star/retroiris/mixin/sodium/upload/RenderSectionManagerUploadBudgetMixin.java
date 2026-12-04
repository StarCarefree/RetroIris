package cn.star.retroiris.mixin.sodium.upload;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.sodium.upload.IrisShadowStateBridge;
import cn.star.retroiris.sodium.upload.Sodium08UploadBudget;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.jellysquid.mods.sodium.client.gl.device.CommandList;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSectionManager;
import me.jellysquid.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import me.jellysquid.mods.sodium.client.render.chunk.compile.executor.ChunkJobResult;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;
import java.util.concurrent.ConcurrentLinkedDeque;

@Mixin(value = RenderSectionManager.class, priority = 1100)
public abstract class RenderSectionManagerUploadBudgetMixin {
    @Inject(method = "uploadChunks()V", at = @At("HEAD"), cancellable = true, remap = false)
    private void retroiris$deferChunkUploadsUntilMainTerrainPass(CallbackInfo ci) {
        if (RetroIrisConfig.Sodium.DEFER_SHADOW_PASS_UPLOADS.get()
                && CompatGuard.isIrisPresent()
                && IrisShadowStateBridge.isShadowPassActive()) {
            ci.cancel();
        }
    }

    @WrapOperation(
            method = "collectChunkBuildResults()Ljava/util/ArrayList;",
            at = @At(value = "INVOKE", target = "Ljava/util/concurrent/ConcurrentLinkedDeque;poll()Ljava/lang/Object;"),
            remap = false
    )
    private Object retroiris$pollWithinUploadBudget(ConcurrentLinkedDeque<?> queue, Operation<Object> original) {
        if (!RetroIrisConfig.Sodium.UPLOAD_BUDGET_ESTIMATION.get()) {
            return original.call(queue);
        }
        Object candidate = queue.peek();
        if (candidate == null) {
            return null;
        }
        if (candidate instanceof ChunkJobResult<?> result
                && !Sodium08UploadBudget.INSTANCE.tryReserve(result)) {
            return null;
        }
        return original.call(queue);
    }

    @WrapOperation(
            method = "processChunkBuildResults(Ljava/util/ArrayList;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/render/chunk/region/RenderRegionManager;uploadMeshes(Lme/jellysquid/mods/sodium/client/gl/device/CommandList;Ljava/util/Collection;)V"
            ),
            remap = false
    )
    private void retroiris$measureChunkUploads(RenderRegionManager regions, CommandList commandList,
                                               Collection<ChunkBuildOutput> outputs, Operation<Void> original) {
        if (!RetroIrisConfig.Sodium.UPLOAD_BUDGET_ESTIMATION.get()) {
            original.call(regions, commandList, outputs);
            return;
        }
        long start = System.nanoTime();
        original.call(regions, commandList, outputs);
        Sodium08UploadBudget.INSTANCE.recordUpload(outputs, System.nanoTime() - start);
    }
}
