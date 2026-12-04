package cn.star.retroiris.mixin.sodium.sort;

import cn.star.retroiris.sodium.sort.ChunkRenderListSorter;
import cn.star.retroiris.sodium.sort.SortScratchBuffers;
import me.jellysquid.mods.sodium.client.render.chunk.LocalSectionIndex;
import me.jellysquid.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Arrays;

@Mixin(value = ChunkRenderList.class, priority = 1100)
public abstract class ChunkRenderListDistanceSortMixin implements ChunkRenderListSorter {
    @Unique
    private static final ThreadLocal<SortScratchBuffers.SectionScratch> retroiris$SORT_SCRATCH =
            ThreadLocal.withInitial(SortScratchBuffers.SectionScratch::new);

    @Shadow(remap = false)
    @Final
    private RenderRegion region;
    @Shadow(remap = false)
    @Final
    private byte[] sectionsWithGeometry;
    @Shadow(remap = false)
    private int sectionsWithGeometryCount;

    @Override
    public void retroiris$sortSections(SectionPos cameraSection) {
        if (this.sectionsWithGeometryCount < 2) {
            return;
        }

        int relativeX = Mth.clamp(cameraSection.getX() - this.region.getChunkX(),
                0, RenderRegion.REGION_WIDTH - 1);
        int relativeY = Mth.clamp(cameraSection.getY() - this.region.getChunkY(),
                0, RenderRegion.REGION_HEIGHT - 1);
        int relativeZ = Mth.clamp(cameraSection.getZ() - this.region.getChunkZ(),
                0, RenderRegion.REGION_LENGTH - 1);

        SortScratchBuffers.SectionScratch scratch = retroiris$SORT_SCRATCH.get();
        int[] histogram = scratch.histogram;
        int[] sortItems = scratch.sortItems;

        Arrays.fill(histogram, 0);
        for (int i = 0; i < this.sectionsWithGeometryCount; i++) {
            int index = Byte.toUnsignedInt(this.sectionsWithGeometry[i]);
            int distance = Math.abs(LocalSectionIndex.unpackX(index) - relativeX)
                    + Math.abs(LocalSectionIndex.unpackY(index) - relativeY)
                    + Math.abs(LocalSectionIndex.unpackZ(index) - relativeZ);
            histogram[distance]++;
            sortItems[i] = distance << 8 | index;
        }

        for (int i = 1; i < histogram.length; i++) {
            histogram[i] += histogram[i - 1];
        }
        for (int i = 0; i < this.sectionsWithGeometryCount; i++) {
            int item = sortItems[i];
            int distance = item >>> 8;
            this.sectionsWithGeometry[--histogram[distance]] = (byte) item;
        }
    }
}
