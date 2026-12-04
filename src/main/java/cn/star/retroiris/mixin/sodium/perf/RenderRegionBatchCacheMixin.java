package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.sodium.perf.RegionBatchCache;
import cn.star.retroiris.sodium.perf.RegionBatchCacheHolder;
import me.jellysquid.mods.sodium.client.gl.device.CommandList;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderRegion.class)
public abstract class RenderRegionBatchCacheMixin implements RegionBatchCacheHolder {
    @Unique
    private RegionBatchCache retroiris$batchCache;

    @Override
    public RegionBatchCache retroiris$getOrCreateBatchCache() {
        if (this.retroiris$batchCache == null) {
            this.retroiris$batchCache = new RegionBatchCache();
        }
        return this.retroiris$batchCache;
    }

    @Override
    public void retroiris$clearBatchCache() {
        if (this.retroiris$batchCache != null) {
            this.retroiris$batchCache.deleteAll();
            this.retroiris$batchCache = null;
        }
    }

    @Inject(method = "delete(Lme/jellysquid/mods/sodium/client/gl/device/CommandList;)V", at = @At("HEAD"), remap = false)
    private void retroiris$freeCachedDrawBatches(CommandList commandList, CallbackInfo ci) {
        this.retroiris$clearBatchCache();
    }
}
