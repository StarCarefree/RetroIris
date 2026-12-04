package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.sodium.perf.RegionBatchCache;
import me.jellysquid.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ChunkRenderList.class)
public abstract class ChunkRenderListSnapshotMixin implements RegionBatchCache.SectionListView {
    @Shadow(remap = false)
    @Final
    private byte[] sectionsWithGeometry;
    @Shadow(remap = false)
    private int sectionsWithGeometryCount;

    @Override
    public int retroiris$getGeometrySectionCount() {
        return this.sectionsWithGeometryCount;
    }

    @Override
    public byte[] retroiris$getGeometrySections() {
        return this.sectionsWithGeometry;
    }
}
