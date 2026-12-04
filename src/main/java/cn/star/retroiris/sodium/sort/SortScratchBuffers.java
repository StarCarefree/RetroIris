package cn.star.retroiris.sodium.sort;

import me.jellysquid.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;

import java.util.Arrays;

public final class SortScratchBuffers {
    private SortScratchBuffers() {
    }

    public static final int SECTION_HISTOGRAM_SIZE =
            RenderRegion.REGION_WIDTH + RenderRegion.REGION_HEIGHT + RenderRegion.REGION_LENGTH - 2;

    public static final class SectionScratch {
        public final int[] sortItems = new int[RenderRegion.REGION_SIZE];
        public final int[] histogram = new int[SECTION_HISTOGRAM_SIZE];
    }

    public static final class RegionScratch {
        public int[] sortItems = new int[64];
        public ChunkRenderList[] renderLists = new ChunkRenderList[64];

        public void ensureCapacity(int size) {
            if (size > 0xFFFF) {
                throw new IllegalStateException("Visible render-region count exceeds the sort key capacity");
            }
            if (this.sortItems.length < size) {
                int capacity = Math.max(size, this.sortItems.length << 1);
                this.sortItems = Arrays.copyOf(this.sortItems, capacity);
                this.renderLists = Arrays.copyOf(this.renderLists, capacity);
            }
        }

        public void clearReferences(int count) {
            Arrays.fill(this.renderLists, 0, count, null);
        }
    }
}
