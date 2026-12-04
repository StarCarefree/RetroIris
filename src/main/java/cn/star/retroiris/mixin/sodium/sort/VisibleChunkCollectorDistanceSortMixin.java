package cn.star.retroiris.mixin.sodium.sort;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.sodium.sort.ChunkRenderListSorter;
import cn.star.retroiris.sodium.sort.SortCameraContext;
import cn.star.retroiris.sodium.sort.SortScratchBuffers;
import cn.star.retroiris.sodium.upload.IrisShadowStateBridge;
import it.unimi.dsi.fastutil.ints.IntArrays;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import me.jellysquid.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import me.jellysquid.mods.sodium.client.render.chunk.lists.SortedRenderLists;
import me.jellysquid.mods.sodium.client.render.chunk.lists.VisibleChunkCollector;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = VisibleChunkCollector.class, priority = 1100)
public abstract class VisibleChunkCollectorDistanceSortMixin {
    @Unique
    private static final ThreadLocal<SortScratchBuffers.RegionScratch> retroiris$REGION_SCRATCH =
            ThreadLocal.withInitial(SortScratchBuffers.RegionScratch::new);

    @Shadow(remap = false)
    @Final
    private ObjectArrayList<ChunkRenderList> sortedRenderLists;

    @Inject(method = "createRenderLists()Lme/jellysquid/mods/sodium/client/render/chunk/lists/SortedRenderLists;", at = @At("HEAD"), remap = false)
    private void retroiris$sortVisibleRenderLists(CallbackInfoReturnable<SortedRenderLists> cir) {
        if (!RetroIrisConfig.Sodium.CHUNK_DISTANCE_SORT.get()) {
            return;
        }
        if (CompatGuard.isIrisPresent() && IrisShadowStateBridge.isShadowPassActive()) {
            return;
        }

        int size = this.sortedRenderLists.size();
        if (size == 0) {
            return;
        }

        SectionPos cameraSection = SortCameraContext.currentCameraSection();
        SortScratchBuffers.RegionScratch scratch = retroiris$REGION_SCRATCH.get();
        scratch.ensureCapacity(size);

        int[] regionSortItems = scratch.sortItems;
        ChunkRenderList[] regionScratch = scratch.renderLists;

        int cameraRegionX = cameraSection.getX() >> 3;
        int cameraRegionY = cameraSection.getY() >> 2;
        int cameraRegionZ = cameraSection.getZ() >> 3;
        for (int i = 0; i < size; i++) {
            ChunkRenderList list = this.sortedRenderLists.get(i);
            regionScratch[i] = list;
            RenderRegion region = list.getRegion();
            int distance = Math.abs((region.getChunkX() >> 3) - cameraRegionX)
                    + Math.abs((region.getChunkY() >> 2) - cameraRegionY)
                    + Math.abs((region.getChunkZ() >> 3) - cameraRegionZ);
            regionSortItems[i] = distance << 16 | i;
        }

        IntArrays.unstableSort(regionSortItems, 0, size);
        try {
            for (int i = 0; i < size; i++) {
                ChunkRenderList list = regionScratch[regionSortItems[i] & 0xFFFF];
                this.sortedRenderLists.set(i, list);
                ((ChunkRenderListSorter) list).retroiris$sortSections(cameraSection);
            }
        } finally {
            // 释放暂存引用，避免跨帧滞留 ChunkRenderList
            scratch.clearReferences(size);
        }
    }
}
