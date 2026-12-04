package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.sodium.perf.RegionBatchCache;
import cn.star.retroiris.sodium.perf.RegionBatchCacheHolder;
import cn.star.retroiris.sodium.upload.IrisShadowStateBridge;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import me.jellysquid.mods.sodium.client.gl.device.CommandList;
import me.jellysquid.mods.sodium.client.gl.device.MultiDrawBatch;
import me.jellysquid.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import me.jellysquid.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import me.jellysquid.mods.sodium.client.render.chunk.data.SectionRenderDataStorage;
import me.jellysquid.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import me.jellysquid.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;
import me.jellysquid.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import me.jellysquid.mods.sodium.client.render.viewport.CameraTransform;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DefaultChunkRenderer.class)
public abstract class DefaultChunkRendererBatchCacheMixin {
    @Shadow(remap = false)
    @Final
    private MultiDrawBatch batch;

    @Unique
    private final long[] retroiris$scratchMask = new long[4];
    @Unique
    private RegionBatchCache.CachedBatch retroiris$activeCachedBatch;
    @Unique
    private boolean retroiris$pendingCacheUpdate;
    @Unique
    private boolean retroiris$pendingShadowPass;
    @Unique
    private RenderRegion retroiris$pendingRegion;
    @Unique
    private SectionRenderDataStorage retroiris$pendingStorage;
    @Unique
    private ChunkRenderList retroiris$pendingRenderList;
    @Unique
    private CameraTransform retroiris$pendingCamera;
    @Unique
    private TerrainRenderPass retroiris$pendingPass;
    @Unique
    private boolean retroiris$pendingUseBlockFaceCulling;

    @WrapWithCondition(
            method = "render(Lme/jellysquid/mods/sodium/client/render/chunk/ChunkRenderMatrices;Lme/jellysquid/mods/sodium/client/gl/device/CommandList;Lme/jellysquid/mods/sodium/client/render/chunk/lists/ChunkRenderListIterable;Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Lme/jellysquid/mods/sodium/client/render/viewport/CameraTransform;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/render/chunk/DefaultChunkRenderer;fillCommandBuffer(Lme/jellysquid/mods/sodium/client/gl/device/MultiDrawBatch;Lme/jellysquid/mods/sodium/client/render/chunk/region/RenderRegion;Lme/jellysquid/mods/sodium/client/render/chunk/data/SectionRenderDataStorage;Lme/jellysquid/mods/sodium/client/render/chunk/lists/ChunkRenderList;Lme/jellysquid/mods/sodium/client/render/viewport/CameraTransform;Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Z)V"
            ),
            remap = false
    )
    private boolean retroiris$useOrPopulateRegionBatchCache(
            MultiDrawBatch batch,
            RenderRegion region,
            SectionRenderDataStorage storage,
            ChunkRenderList renderList,
            CameraTransform camera,
            TerrainRenderPass pass,
            boolean useBlockFaceCulling
    ) {
        this.retroiris$activeCachedBatch = null;
        this.retroiris$pendingCacheUpdate = false;
        if (!RetroIrisConfig.Sodium.RENDER_REGION_DRAW_BATCH_CACHE.get()) {
            ((RegionBatchCacheHolder) region).retroiris$clearBatchCache();
            this.retroiris$clearPendingContext();
            return true;
        }

        boolean shadowPass = CompatGuard.isIrisPresent() && IrisShadowStateBridge.isShadowPassActive();
        RegionBatchCache cache = ((RegionBatchCacheHolder) region).retroiris$getOrCreateBatchCache();
        RegionBatchCache.SectionListView listView = (RegionBatchCache.SectionListView) renderList;

        RegionBatchCache.CachedBatch hit = cache.getIfMatch(
                shadowPass, region, storage, listView, camera, pass, useBlockFaceCulling, this.retroiris$scratchMask
        );
        if (hit != null) {
            this.retroiris$activeCachedBatch = hit;
            this.retroiris$clearPendingContext();
            return false;
        }

        this.retroiris$pendingCacheUpdate = true;
        this.retroiris$pendingShadowPass = shadowPass;
        this.retroiris$pendingRegion = region;
        this.retroiris$pendingStorage = storage;
        this.retroiris$pendingRenderList = renderList;
        this.retroiris$pendingCamera = camera;
        this.retroiris$pendingPass = pass;
        this.retroiris$pendingUseBlockFaceCulling = useBlockFaceCulling;
        return true;
    }

    @Inject(
            method = "render(Lme/jellysquid/mods/sodium/client/render/chunk/ChunkRenderMatrices;Lme/jellysquid/mods/sodium/client/gl/device/CommandList;Lme/jellysquid/mods/sodium/client/render/chunk/lists/ChunkRenderListIterable;Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Lme/jellysquid/mods/sodium/client/render/viewport/CameraTransform;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/render/chunk/DefaultChunkRenderer;fillCommandBuffer(Lme/jellysquid/mods/sodium/client/gl/device/MultiDrawBatch;Lme/jellysquid/mods/sodium/client/render/chunk/region/RenderRegion;Lme/jellysquid/mods/sodium/client/render/chunk/data/SectionRenderDataStorage;Lme/jellysquid/mods/sodium/client/render/chunk/lists/ChunkRenderList;Lme/jellysquid/mods/sodium/client/render/viewport/CameraTransform;Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Z)V",
                    shift = At.Shift.AFTER
            ),
            remap = false
    )
    private void retroiris$updateRegionBatchCache(
            ChunkRenderMatrices matrices,
            CommandList commandList,
            ChunkRenderListIterable lists,
            TerrainRenderPass pass,
            CameraTransform camera,
            CallbackInfo ci
    ) {
        if (!this.retroiris$pendingCacheUpdate) {
            return;
        }
        this.retroiris$pendingCacheUpdate = false;
        RenderRegion region = this.retroiris$pendingRegion;
        SectionRenderDataStorage storage = this.retroiris$pendingStorage;
        ChunkRenderList renderList = this.retroiris$pendingRenderList;
        CameraTransform pendingCamera = this.retroiris$pendingCamera;
        TerrainRenderPass pendingPass = this.retroiris$pendingPass;
        boolean useBlockFaceCulling = this.retroiris$pendingUseBlockFaceCulling;
        boolean shadowPass = this.retroiris$pendingShadowPass;
        this.retroiris$clearPendingContext();

        RegionBatchCache cache = ((RegionBatchCacheHolder) region).retroiris$getOrCreateBatchCache();
        cache.update(shadowPass, region, storage, (RegionBatchCache.SectionListView) renderList,
                pendingCamera, pendingPass, useBlockFaceCulling, this.batch, this.retroiris$scratchMask);
    }

    @ModifyExpressionValue(
            method = "render(Lme/jellysquid/mods/sodium/client/render/chunk/ChunkRenderMatrices;Lme/jellysquid/mods/sodium/client/gl/device/CommandList;Lme/jellysquid/mods/sodium/client/render/chunk/lists/ChunkRenderListIterable;Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Lme/jellysquid/mods/sodium/client/render/viewport/CameraTransform;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/gl/device/MultiDrawBatch;isEmpty()Z"
            ),
            remap = false
    )
    private boolean retroiris$checkCachedBatchEmpty(boolean original) {
        RegionBatchCache.CachedBatch cached = this.retroiris$activeCachedBatch;
        if (cached != null) {
            boolean empty = cached.isEmpty();
            if (empty) {
                this.retroiris$activeCachedBatch = null;
            }
            return empty;
        }
        return original;
    }

    @ModifyExpressionValue(
            method = "render(Lme/jellysquid/mods/sodium/client/render/chunk/ChunkRenderMatrices;Lme/jellysquid/mods/sodium/client/gl/device/CommandList;Lme/jellysquid/mods/sodium/client/render/chunk/lists/ChunkRenderListIterable;Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Lme/jellysquid/mods/sodium/client/render/viewport/CameraTransform;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/gl/device/MultiDrawBatch;getIndexBufferSize()I"
            ),
            remap = false
    )
    private int retroiris$getCachedBatchIndexBufferSize(int original) {
        RegionBatchCache.CachedBatch cached = this.retroiris$activeCachedBatch;
        if (cached != null) {
            return cached.getIndexBufferSize();
        }
        return original;
    }

    @ModifyArg(
            method = "render(Lme/jellysquid/mods/sodium/client/render/chunk/ChunkRenderMatrices;Lme/jellysquid/mods/sodium/client/gl/device/CommandList;Lme/jellysquid/mods/sodium/client/render/chunk/lists/ChunkRenderListIterable;Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Lme/jellysquid/mods/sodium/client/render/viewport/CameraTransform;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/render/chunk/DefaultChunkRenderer;executeDrawBatch(Lme/jellysquid/mods/sodium/client/gl/device/CommandList;Lme/jellysquid/mods/sodium/client/gl/tessellation/GlTessellation;Lme/jellysquid/mods/sodium/client/gl/device/MultiDrawBatch;)V"
            ),
            index = 2,
            remap = false
    )
    private MultiDrawBatch retroiris$substituteCachedDrawBatch(MultiDrawBatch batch) {
        RegionBatchCache.CachedBatch cached = this.retroiris$activeCachedBatch;
        this.retroiris$activeCachedBatch = null;
        if (cached != null) {
            return cached.getBatch();
        }
        return batch;
    }

    @Inject(
            method = "render(Lme/jellysquid/mods/sodium/client/render/chunk/ChunkRenderMatrices;Lme/jellysquid/mods/sodium/client/gl/device/CommandList;Lme/jellysquid/mods/sodium/client/render/chunk/lists/ChunkRenderListIterable;Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Lme/jellysquid/mods/sodium/client/render/viewport/CameraTransform;)V",
            at = @At("RETURN"),
            remap = false
    )
    private void retroiris$clearActiveCachedBatch(
            ChunkRenderMatrices matrices,
            CommandList commandList,
            ChunkRenderListIterable lists,
            TerrainRenderPass pass,
            CameraTransform camera,
            CallbackInfo ci
    ) {
        this.retroiris$activeCachedBatch = null;
        this.retroiris$pendingCacheUpdate = false;
        this.retroiris$clearPendingContext();
    }

    @Unique
    private void retroiris$clearPendingContext() {
        this.retroiris$pendingRegion = null;
        this.retroiris$pendingStorage = null;
        this.retroiris$pendingRenderList = null;
        this.retroiris$pendingCamera = null;
        this.retroiris$pendingPass = null;
    }
}
