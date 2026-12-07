package cn.star.retroiris.perf;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryUtil;

import java.lang.reflect.Field;
import java.nio.ByteBuffer;

public final class QuadSortFastPath {
    public static final Vector3f[] FLAT_SENTINEL = new Vector3f[0];
    public static final int MAX_RETAINED_QUADS = 65536;

    private static final int INSERTION_SORT_MAX = 24;
    private static final int RADIX_SORT_MIN = 96;
    private static final int RADIX_HISTOGRAM_SIZE = 2048;

    private static final Class<?> EMBEDDIUM_SORT_BY_DISTANCE_CLASS;
    private static volatile Field embeddiumOriginField;

    static {
        Class<?> sortClass = null;
        Field originField = null;
        try {
            sortClass = Class.forName(
                    "me.jellysquid.mods.sodium.client.util.sorting.VertexSorters$SortByDistance",
                    false,
                    QuadSortFastPath.class.getClassLoader()
            );
            originField = sortClass.getDeclaredField("origin");
            originField.setAccessible(true);
        } catch (Throwable ignored) {
            sortClass = null;
            originField = null;
        }
        EMBEDDIUM_SORT_BY_DISTANCE_CLASS = sortClass;
        embeddiumOriginField = originField;
    }

    private static final ThreadLocal<SortScratch> SCRATCH = ThreadLocal.withInitial(SortScratch::new);

    private QuadSortFastPath() {
    }

    public static final class SortScratch {
        private float[] keys = new float[256];
        private int[] radixKeys = new int[256];
        private int[] indices = new int[256];
        private int[] tempIndices = new int[256];
        private final int[] counts = new int[RADIX_HISTOGRAM_SIZE];

        void ensureCapacity(int quadCount) {
            if (keys.length < quadCount) {
                int newCap = Math.max(quadCount, keys.length << 1);
                keys = new float[newCap];
                radixKeys = new int[newCap];
                indices = new int[newCap];
                tempIndices = new int[newCap];
            }
        }

        void trimIfOversized() {
            if (keys.length > MAX_RETAINED_QUADS) {
                keys = new float[256];
                radixKeys = new int[256];
                indices = new int[256];
                tempIndices = new int[256];
            }
        }
    }

    public static float[] extractFlatCenters(
            ByteBuffer buffer,
            int renderedBufferPointer,
            int vertexStride,
            int quadCount,
            float[] reusable
    ) {
        if (quadCount <= 0) {
            return reusable;
        }
        int needed = quadCount * 3;
        float[] centers = reusable;
        if (centers == null || centers.length < needed) {
            int oldLen = centers == null ? 0 : centers.length;
            int grown = oldLen == 0 ? 192 : (oldLen << 1);
            if (grown < needed) {
                grown = needed;
            }
            centers = new float[grown];
        }

        long baseAddr = MemoryUtil.memAddress(buffer, renderedBufferPointer);
        long v2Delta = (long) vertexStride << 1;
        long quadStride = (long) vertexStride << 2;
        long addr = baseAddr;
        int out = 0;

        for (int i = 0; i < quadCount; i++) {
            float x0 = MemoryUtil.memGetFloat(addr);
            float y0 = MemoryUtil.memGetFloat(addr + 4L);
            float z0 = MemoryUtil.memGetFloat(addr + 8L);

            long v2Addr = addr + v2Delta;
            float x2 = MemoryUtil.memGetFloat(v2Addr);
            float y2 = MemoryUtil.memGetFloat(v2Addr + 4L);
            float z2 = MemoryUtil.memGetFloat(v2Addr + 8L);

            centers[out] = (x0 + x2) * 0.5f;
            centers[out + 1] = (y0 + y2) * 0.5f;
            centers[out + 2] = (z0 + z2) * 0.5f;

            out += 3;
            addr += quadStride;
        }
        return centers;
    }

    public static Vector3f[] materializeVector3f(float[] flatCenters, int quadCount) {
        if (quadCount <= 0 || flatCenters == null) {
            return new Vector3f[0];
        }
        Vector3f[] result = new Vector3f[quadCount];
        for (int i = 0, off = 0; i < quadCount; i++, off += 3) {
            result[i] = new Vector3f(flatCenters[off], flatCenters[off + 1], flatCenters[off + 2]);
        }
        return result;
    }

    public static void sortAndWriteIndices(
            ByteBuffer buffer,
            int nextElementByte,
            VertexFormat.IndexType indexType,
            VertexSorting sorting,
            float[] flatCenters,
            int quadCount
    ) {
        if (quadCount <= 0) {
            return;
        }
        if (quadCount == 1) {
            writeSequentialQuadIndices(buffer, nextElementByte, indexType, 1);
            return;
        }

        SortScratch scratch = SCRATCH.get();
        try {
            if (sorting == VertexSorting.DISTANCE_TO_ORIGIN) {
                scratch.ensureCapacity(quadCount);
                if (fillDistanceKeys(flatCenters, quadCount, 0.0f, 0.0f, 0.0f, scratch.keys)) {
                    writeSequentialQuadIndices(buffer, nextElementByte, indexType, quadCount);
                    return;
                }
                int[] order = sortDescendingStable(scratch.keys, quadCount, scratch);
                writeSortedQuadIndices(buffer, nextElementByte, indexType, order, quadCount);
                return;
            }

            if (sorting == VertexSorting.ORTHOGRAPHIC_Z) {
                scratch.ensureCapacity(quadCount);
                if (fillOrthoZKeys(flatCenters, quadCount, scratch.keys)) {
                    writeSequentialQuadIndices(buffer, nextElementByte, indexType, quadCount);
                    return;
                }
                int[] order = sortDescendingStable(scratch.keys, quadCount, scratch);
                writeSortedQuadIndices(buffer, nextElementByte, indexType, order, quadCount);
                return;
            }

            Vector3f origin = tryExtractSortByDistanceOrigin(sorting);
            if (origin != null) {
                scratch.ensureCapacity(quadCount);
                if (fillDistanceKeys(flatCenters, quadCount, origin.x, origin.y, origin.z, scratch.keys)) {
                    writeSequentialQuadIndices(buffer, nextElementByte, indexType, quadCount);
                    return;
                }
                int[] order = sortDescendingStable(scratch.keys, quadCount, scratch);
                writeSortedQuadIndices(buffer, nextElementByte, indexType, order, quadCount);
                return;
            }

            // 未知第三方 VertexSorting 实现：回退物化 Vector3f[] 后直接用展开写入写回索引
            int[] order = sorting.sort(materializeVector3f(flatCenters, quadCount));
            writeSortedQuadIndices(buffer, nextElementByte, indexType, order, order.length);
        } finally {
            if (quadCount > MAX_RETAINED_QUADS) {
                scratch.trimIfOversized();
            }
        }
    }

    private static Vector3f tryExtractSortByDistanceOrigin(VertexSorting sorting) {
        Field field = embeddiumOriginField;
        if (field == null || EMBEDDIUM_SORT_BY_DISTANCE_CLASS == null || !EMBEDDIUM_SORT_BY_DISTANCE_CLASS.isInstance(sorting)) {
            return null;
        }
        try {
            return (Vector3f) field.get(sorting);
        } catch (Throwable ignored) {
            // 反射失败后永久禁用该子快路，避免每帧异常重试
            embeddiumOriginField = null;
            return null;
        }
    }

    private static boolean fillDistanceKeys(
            float[] flatCenters,
            int quadCount,
            float ox,
            float oy,
            float oz,
            float[] keys
    ) {
        boolean alreadyDescending = true;
        float prevKey = Float.POSITIVE_INFINITY;
        for (int i = 0, off = 0; i < quadCount; i++, off += 3) {
            float dx = ox - flatCenters[off];
            float dy = oy - flatCenters[off + 1];
            float dz = oz - flatCenters[off + 2];
            float key = org.joml.Math.fma(dx, dx, org.joml.Math.fma(dy, dy, dz * dz));
            keys[i] = key;
            if (alreadyDescending) {
                if (Float.isNaN(key) || (i > 0 && key > prevKey)) {
                    alreadyDescending = false;
                }
                prevKey = key;
            }
        }
        return alreadyDescending;
    }

    private static boolean fillOrthoZKeys(float[] flatCenters, int quadCount, float[] keys) {
        boolean alreadyDescending = true;
        float prevKey = Float.POSITIVE_INFINITY;
        for (int i = 0, off = 2; i < quadCount; i++, off += 3) {
            float key = -flatCenters[off];
            keys[i] = key;
            if (alreadyDescending) {
                if (Float.isNaN(key) || (i > 0 && key > prevKey)) {
                    alreadyDescending = false;
                }
                prevKey = key;
            }
        }
        return alreadyDescending;
    }

    public static int floatToDescendingRadixKey(float value) {
        int bits = Float.floatToRawIntBits(value);
        if ((bits & 0x7FFFFFFF) > 0x7F800000) {
            // 与 Floats.compare 一致：所有 NaN 视作相等且大于 +Infinity，且 +0.0f > -0.0f
            bits = 0x7FC00000;
        }
        int ascMask = -(bits >>> 31) | 0x80000000;
        return (bits ^ ascMask) ^ 0xFFFFFFFF;
    }

    public static int[] sortDescendingStable(float[] keys, int quadCount, SortScratch scratch) {
        scratch.ensureCapacity(quadCount);
        int[] radixKeys = scratch.radixKeys;
        int[] indices = scratch.indices;
        for (int i = 0; i < quadCount; i++) {
            radixKeys[i] = floatToDescendingRadixKey(keys[i]);
            indices[i] = i;
        }
        if (quadCount <= 1) {
            return indices;
        }
        if (quadCount <= INSERTION_SORT_MAX) {
            insertionSortUnsignedAsc(indices, 0, quadCount, radixKeys);
            return indices;
        }
        if (quadCount < RADIX_SORT_MIN) {
            mergeSortUnsignedAsc(indices, radixKeys, scratch.tempIndices, quadCount);
            return indices;
        }
        return radixSortUnsignedAsc(indices, scratch.tempIndices, radixKeys, scratch.counts, quadCount);
    }

    public static int[] sortDescendingStable(float[] keys, int quadCount) {
        return sortDescendingStable(keys, quadCount, SCRATCH.get());
    }

    private static void insertionSortUnsignedAsc(int[] indices, int from, int to, int[] radixKeys) {
        for (int i = from + 1; i < to; i++) {
            int current = indices[i];
            int currentKey = radixKeys[current];
            int j = i;
            while (j > from) {
                int prev = indices[j - 1];
                if (Integer.compareUnsigned(radixKeys[prev], currentKey) <= 0) {
                    break;
                }
                indices[j] = prev;
                j--;
            }
            indices[j] = current;
        }
    }

    private static void mergeSortUnsignedAsc(int[] indices, int[] radixKeys, int[] temp, int n) {
        for (int start = 0; start < n; start += INSERTION_SORT_MAX) {
            int end = Math.min(start + INSERTION_SORT_MAX, n);
            insertionSortUnsignedAsc(indices, start, end, radixKeys);
        }
        int[] src = indices;
        int[] dst = temp;
        for (int width = INSERTION_SORT_MAX; width < n; width <<= 1) {
            for (int left = 0; left < n; left += width << 1) {
                int mid = Math.min(left + width, n);
                int right = Math.min(left + (width << 1), n);
                if (mid >= right) {
                    System.arraycopy(src, left, dst, left, right - left);
                    continue;
                }
                if (Integer.compareUnsigned(radixKeys[src[mid - 1]], radixKeys[src[mid]]) <= 0) {
                    System.arraycopy(src, left, dst, left, right - left);
                    continue;
                }
                int i = left;
                int j = mid;
                for (int k = left; k < right; k++) {
                    if (i < mid && (j >= right || Integer.compareUnsigned(radixKeys[src[i]], radixKeys[src[j]]) <= 0)) {
                        dst[k] = src[i++];
                    } else {
                        dst[k] = src[j++];
                    }
                }
            }
            int[] swap = src;
            src = dst;
            dst = swap;
        }
        if (src != indices) {
            System.arraycopy(src, 0, indices, 0, n);
        }
    }

    private static int[] radixSortUnsignedAsc(
            int[] src,
            int[] dst,
            int[] radixKeys,
            int[] counts,
            int n
    ) {
        // 3-pass LSD 基数排序：11 + 11 + 10 = 32 bit
        int[] a = src;
        int[] b = dst;
        if (radixPass(a, b, radixKeys, counts, n, 0, 0x7FF) == b) {
            int[] tmp = a;
            a = b;
            b = tmp;
        }
        if (radixPass(a, b, radixKeys, counts, n, 11, 0x7FF) == b) {
            int[] tmp = a;
            a = b;
            b = tmp;
        }
        return radixPass(a, b, radixKeys, counts, n, 22, 0x3FF);
    }

    private static int[] radixPass(
            int[] src,
            int[] dst,
            int[] radixKeys,
            int[] counts,
            int n,
            int shift,
            int mask
    ) {
        int bucketCount = mask + 1;
        java.util.Arrays.fill(counts, 0, bucketCount, 0);
        int firstBucket = (radixKeys[src[0]] >>> shift) & mask;
        boolean allSame = true;
        for (int i = 0; i < n; i++) {
            int bucket = (radixKeys[src[i]] >>> shift) & mask;
            if (bucket != firstBucket) {
                allSame = false;
            }
            counts[bucket]++;
        }
        if (allSame) {
            return src;
        }
        int sum = 0;
        for (int b = 0; b < bucketCount; b++) {
            int c = counts[b];
            counts[b] = sum;
            sum += c;
        }
        for (int i = 0; i < n; i++) {
            int idx = src[i];
            int bucket = (radixKeys[idx] >>> shift) & mask;
            dst[counts[bucket]++] = idx;
        }
        return dst;
    }

    private static void writeSequentialQuadIndices(
            ByteBuffer buffer,
            int nextElementByte,
            VertexFormat.IndexType indexType,
            int quadCount
    ) {
        long ptr = MemoryUtil.memAddress(buffer, nextElementByte);
        if (indexType.bytes == 2) {
            for (int q = 0; q < quadCount; q++) {
                int base = q << 2;
                MemoryUtil.memPutShort(ptr, (short) base);
                MemoryUtil.memPutShort(ptr + 2L, (short) (base + 1));
                MemoryUtil.memPutShort(ptr + 4L, (short) (base + 2));
                MemoryUtil.memPutShort(ptr + 6L, (short) (base + 2));
                MemoryUtil.memPutShort(ptr + 8L, (short) (base + 3));
                MemoryUtil.memPutShort(ptr + 10L, (short) base);
                ptr += 12L;
            }
        } else if (indexType.bytes == 4) {
            for (int q = 0; q < quadCount; q++) {
                int base = q << 2;
                MemoryUtil.memPutInt(ptr, base);
                MemoryUtil.memPutInt(ptr + 4L, base + 1);
                MemoryUtil.memPutInt(ptr + 8L, base + 2);
                MemoryUtil.memPutInt(ptr + 12L, base + 2);
                MemoryUtil.memPutInt(ptr + 16L, base + 3);
                MemoryUtil.memPutInt(ptr + 20L, base);
                ptr += 24L;
            }
        }
    }

    private static void writeSortedQuadIndices(
            ByteBuffer buffer,
            int nextElementByte,
            VertexFormat.IndexType indexType,
            int[] order,
            int quadCount
    ) {
        long ptr = MemoryUtil.memAddress(buffer, nextElementByte);
        if (indexType.bytes == 2) {
            for (int i = 0; i < quadCount; i++) {
                int base = order[i] << 2;
                MemoryUtil.memPutShort(ptr, (short) base);
                MemoryUtil.memPutShort(ptr + 2L, (short) (base + 1));
                MemoryUtil.memPutShort(ptr + 4L, (short) (base + 2));
                MemoryUtil.memPutShort(ptr + 6L, (short) (base + 2));
                MemoryUtil.memPutShort(ptr + 8L, (short) (base + 3));
                MemoryUtil.memPutShort(ptr + 10L, (short) base);
                ptr += 12L;
            }
        } else if (indexType.bytes == 4) {
            for (int i = 0; i < quadCount; i++) {
                int base = order[i] << 2;
                MemoryUtil.memPutInt(ptr, base);
                MemoryUtil.memPutInt(ptr + 4L, base + 1);
                MemoryUtil.memPutInt(ptr + 8L, base + 2);
                MemoryUtil.memPutInt(ptr + 12L, base + 2);
                MemoryUtil.memPutInt(ptr + 16L, base + 3);
                MemoryUtil.memPutInt(ptr + 20L, base);
                ptr += 24L;
            }
        }
    }
}
