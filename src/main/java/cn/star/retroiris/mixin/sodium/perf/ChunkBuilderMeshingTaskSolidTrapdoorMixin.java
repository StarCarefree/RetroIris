package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.sodium.perf.SolidTrapdoorRenderLayers;
import com.llamalad7.mixinextras.injector.ModifyReceiver;
import com.llamalad7.mixinextras.sugar.Local;
import me.jellysquid.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ChunkRenderTypeSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkBuilderMeshingTask.class)
public abstract class ChunkBuilderMeshingTaskSolidTrapdoorMixin {
    // 挂钩 iterator() 接收者，避开 Oculus 对 BakedModel.getRenderTypes 的 @Redirect 冲突
    @ModifyReceiver(
            method = "execute(Lme/jellysquid/mods/sodium/client/render/chunk/compile/ChunkBuildContext;Lme/jellysquid/mods/sodium/client/util/task/CancellationToken;)Lme/jellysquid/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraftforge/client/ChunkRenderTypeSet;iterator()Ljava/util/Iterator;",
                    remap = false
            ),
            remap = false
    )
    private ChunkRenderTypeSet retroiris$promoteSolidTrapdoorRenderTypes(
            ChunkRenderTypeSet original,
            @Local BlockState blockState
    ) {
        return SolidTrapdoorRenderLayers.resolve(original, blockState);
    }
}
