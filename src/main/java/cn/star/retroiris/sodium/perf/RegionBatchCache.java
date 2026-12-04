package cn.star.retroiris.sodium.perf;

import me.jellysquid.mods.sodium.client.gl.device.MultiDrawBatch;
import me.jellysquid.mods.sodium.client.render.chunk.data.SectionRenderDataStorage;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;
import me.jellysquid.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import me.jellysquid.mods.sodium.client.render.viewport.CameraTransform;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Pointer;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

public final class RegionBatchCache {
    // 严格隔离主世界 Pass 与阴影 Pass 的 Draw Batch 缓存，避免同帧双 Pass 互相覆盖
    private final Map<TerrainRenderPass, CachedBatch> mainBatches = new IdentityHashMap<>(4);
    private final Map<TerrainRenderPass, CachedBatch> shadowBatches = new IdentityHashMap<>(4);

    public interface SectionListView {
        int retroiris$getGeometrySectionCount();

        byte[] retroiris$getGeometrySections();
    }

    public static final class CachedBatch {
        private MultiDrawBatch batch;
        private SectionRenderDataStorage storage;
        private int storageVersion;
        private boolean useBlockFaceCulling;
        private int camKeyX;
        private int camKeyY;
        private int camKeyZ;
        private long mask0;
        private long mask1;
        private long mask2;
        private long mask3;
        private byte[] sortedOrder;
        private int sortedCount;
        private int indexBufferSize;
        private boolean empty;
        private boolean valid;

        public boolean isEmpty() {
            return this.empty;
        }

        public int getIndexBufferSize() {
            return this.indexBufferSize;
        }

        public MultiDrawBatch getBatch() {
            return this.batch;
        }

        private void delete() {
            if (this.batch != null) {
                this.batch.delete();
                this.batch = null;
            }
            this.storage = null;
            this.valid = false;
        }
    }

    public CachedBatch getIfMatch(
            boolean shadowPass,
            RenderRegion region,
            SectionRenderDataStorage storage,
            SectionListView listView,
            CameraTransform camera,
            TerrainRenderPass pass,
            boolean useBlockFaceCulling,
            long[] scratchMask
    ) {
        Map<TerrainRenderPass, CachedBatch> map = shadowPass ? this.shadowBatches : this.mainBatches;
        CachedBatch cached = map.get(pass);
        if (cached == null || !cached.valid) {
            return null;
        }
        int storageVersion = ((StorageVersionHolder) storage).retroiris$getStorageVersion();
        if (cached.storage != storage
                || cached.storageVersion != storageVersion
                || cached.useBlockFaceCulling != useBlockFaceCulling) {
            return null;
        }

        if (useBlockFaceCulling && !pass.isSorted()) {
            int keyX = computeCameraAxisKey(camera.intX, region.getOriginX());
            int keyY = computeCameraAxisKey(camera.intY, region.getOriginY());
            int keyZ = computeCameraAxisKey(camera.intZ, region.getOriginZ());
            if (cached.camKeyX != keyX || cached.camKeyY != keyY || cached.camKeyZ != keyZ) {
                return null;
            }
        }

        int count = listView.retroiris$getGeometrySectionCount();
        byte[] sections = listView.retroiris$getGeometrySections();
        if (pass.isSorted()) {
            if (cached.sortedCount != count || !equalsBytes(cached.sortedOrder, sections, count)) {
                return null;
            }
        } else {
            computeSectionMask(sections, count, scratchMask);
            if (cached.mask0 != scratchMask[0]
                    || cached.mask1 != scratchMask[1]
                    || cached.mask2 != scratchMask[2]
                    || cached.mask3 != scratchMask[3]) {
                return null;
            }
        }
        return cached;
    }

    public void update(
            boolean shadowPass,
            RenderRegion region,
            SectionRenderDataStorage storage,
            SectionListView listView,
            CameraTransform camera,
            TerrainRenderPass pass,
            boolean useBlockFaceCulling,
            MultiDrawBatch sourceBatch,
            long[] scratchMask
    ) {
        Map<TerrainRenderPass, CachedBatch> map = shadowPass ? this.shadowBatches : this.mainBatches;
        CachedBatch cached = map.get(pass);
        if (cached == null) {
            cached = new CachedBatch();
            map.put(pass, cached);
        }

        cached.storage = storage;
        cached.storageVersion = ((StorageVersionHolder) storage).retroiris$getStorageVersion();
        cached.useBlockFaceCulling = useBlockFaceCulling;

        if (useBlockFaceCulling && !pass.isSorted()) {
            cached.camKeyX = computeCameraAxisKey(camera.intX, region.getOriginX());
            cached.camKeyY = computeCameraAxisKey(camera.intY, region.getOriginY());
            cached.camKeyZ = computeCameraAxisKey(camera.intZ, region.getOriginZ());
        } else {
            cached.camKeyX = 0;
            cached.camKeyY = 0;
            cached.camKeyZ = 0;
        }

        int count = listView.retroiris$getGeometrySectionCount();
        byte[] sections = listView.retroiris$getGeometrySections();
        if (pass.isSorted()) {
            if (cached.sortedOrder == null || cached.sortedOrder.length < count) {
                cached.sortedOrder = new byte[Math.max(16, count)];
            }
            System.arraycopy(sections, 0, cached.sortedOrder, 0, count);
            cached.sortedCount = count;
        } else {
            computeSectionMask(sections, count, scratchMask);
            cached.mask0 = scratchMask[0];
            cached.mask1 = scratchMask[1];
            cached.mask2 = scratchMask[2];
            cached.mask3 = scratchMask[3];
        }

        if (sourceBatch.isEmpty()) {
            cached.empty = true;
            cached.indexBufferSize = 0;
            if (cached.batch != null) {
                cached.batch.clear();
            }
            cached.valid = true;
            return;
        }

        int drawCount = sourceBatch.size();
        if (cached.batch == null || cached.batch.capacity() < drawCount) {
            if (cached.batch != null) {
                cached.batch.delete();
            }
            cached.batch = new MultiDrawBatch(drawCount);
        }

        MemoryUtil.memCopy(sourceBatch.pElementPointer, cached.batch.pElementPointer,
                (long) drawCount * Pointer.POINTER_SIZE);
        MemoryUtil.memCopy(sourceBatch.pElementCount, cached.batch.pElementCount,
                (long) drawCount * Integer.BYTES);
        MemoryUtil.memCopy(sourceBatch.pBaseVertex, cached.batch.pBaseVertex,
                (long) drawCount * Integer.BYTES);
        cached.batch.size = drawCount;
        cached.empty = false;
        cached.indexBufferSize = sourceBatch.getIndexBufferSize();
        cached.valid = true;
    }

    public void deleteAll() {
        for (CachedBatch entry : this.mainBatches.values()) {
            entry.delete();
        }
        this.mainBatches.clear();
        for (CachedBatch entry : this.shadowBatches.values()) {
            entry.delete();
        }
        this.shadowBatches.clear();
    }

    // 相机在区域外同侧移动时，DefaultChunkRenderer.getVisibleFaces 对整区所有 Section 结果恒定不变
    private static int computeCameraAxisKey(int camInt, int regionOrigin) {
        if (camInt < regionOrigin - 3) {
            return Integer.MIN_VALUE;
        }
        if (camInt > regionOrigin + 128 + 3) {
            return Integer.MAX_VALUE;
        }
        return camInt;
    }

    public static void computeSectionMask(byte[] sections, int count, long[] outMask) {
        Arrays.fill(outMask, 0L);
        for (int i = 0; i < count; i++) {
            int idx = Byte.toUnsignedInt(sections[i]);
            outMask[idx >>> 6] |= 1L << (idx & 63);
        }
    }

    private static boolean equalsBytes(byte[] cached, byte[] current, int count) {
        if (cached == null) {
            return count == 0;
        }
        return Arrays.equals(cached, 0, count, current, 0, count);
    }
}
