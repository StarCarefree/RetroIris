package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.sodium.perf.ShadowCollectorControl;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSection;
import me.jellysquid.mods.sodium.client.render.chunk.lists.VisibleChunkCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = VisibleChunkCollector.class, priority = 1100)
public abstract class VisibleChunkCollectorShadowSkipMixin implements ShadowCollectorControl {
    @Unique
    private boolean retroiris$shadowMode;

    @Unique
    private int retroiris$shadowRebuildBudget;

    @Unique
    private int retroiris$shadowRebuildsQueued;

    @Override
    public void retroiris$configureShadowMode(int rebuildBudget) {
        this.retroiris$shadowMode = true;
        this.retroiris$shadowRebuildBudget = Math.max(0, rebuildBudget);
        this.retroiris$shadowRebuildsQueued = 0;
    }

    @Override
    public boolean retroiris$hasShadowRebuildsQueued() {
        return this.retroiris$shadowRebuildsQueued > 0;
    }

    @Override
    public int retroiris$getRemainingShadowRebuildBudget() {
        return this.retroiris$shadowRebuildBudget;
    }

    @WrapWithCondition(
            method = "visit(Lme/jellysquid/mods/sodium/client/render/chunk/RenderSection;Z)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/render/chunk/lists/VisibleChunkCollector;addToRebuildLists(Lme/jellysquid/mods/sodium/client/render/chunk/RenderSection;)V"
            ),
            remap = false
    )
    private boolean retroiris$filterShadowRebuildLists(VisibleChunkCollector instance, RenderSection section) {
        if (!this.retroiris$shadowMode) {
            return true;
        }
        // Oculus 阴影阶段在 createTerrainRenderList 返回后即取消 update()，仅主队列空闲时保留少量预算防止视锥后方区块饿死
        if (this.retroiris$shadowRebuildBudget <= 0) {
            return false;
        }
        if (section.getPendingUpdate() == null || section.getBuildCancellationToken() != null) {
            return false;
        }
        this.retroiris$shadowRebuildBudget--;
        this.retroiris$shadowRebuildsQueued++;
        return true;
    }
}
