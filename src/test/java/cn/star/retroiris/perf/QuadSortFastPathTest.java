package cn.star.retroiris.perf;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class QuadSortFastPathTest {
    @Test
    void radixKeyPreservesDescendingTotalOrderIncludingSpecialFloats() {
        float[] orderedDesc = {
                Float.NaN,
                Float.POSITIVE_INFINITY,
                1000.5f,
                1.0f,
                1e-6f,
                0.0f,
                -0.0f,
                -1e-6f,
                -1.0f,
                -1000.5f,
                Float.NEGATIVE_INFINITY
        };
        for (int i = 0; i < orderedDesc.length - 1; i++) {
            int kHi = QuadSortFastPath.floatToDescendingRadixKey(orderedDesc[i]);
            int kLo = QuadSortFastPath.floatToDescendingRadixKey(orderedDesc[i + 1]);
            assertTrue(
                    Integer.compareUnsigned(kHi, kLo) < 0,
                    "Expected " + orderedDesc[i] + " before " + orderedDesc[i + 1]
            );
        }
        assertTrue(Integer.compareUnsigned(
                QuadSortFastPath.floatToDescendingRadixKey(0.0f),
                QuadSortFastPath.floatToDescendingRadixKey(-0.0f)
        ) < 0);
        assertEquals(
                QuadSortFastPath.floatToDescendingRadixKey(Float.NaN),
                QuadSortFastPath.floatToDescendingRadixKey(Float.intBitsToFloat(0x7FC01234))
        );
    }

    @Test
    void sortDescendingStableMatchesVanillaAndPreservesTieOrderAcrossAllSizes() {
        int[] sizes = {0, 1, 2, 16, 24, 25, 64, 95, 96, 257, 2048};
        Random rng = new Random(20261207L);

        for (int n : sizes) {
            float[] keys = new float[n];
            Vector3f[] dummyPoints = new Vector3f[n];
            for (int i = 0; i < n; i++) {
                float v;
                if (i % 7 == 0) {
                    v = (i % 14 == 0) ? 0.0f : -0.0f;
                } else if (i % 11 == 0) {
                    v = 42.5f;
                } else {
                    v = (rng.nextFloat() - 0.5f) * 2000.0f;
                }
                keys[i] = v;
                dummyPoints[i] = new Vector3f(v, 0.0f, 0.0f);
            }

            int[] expected = VertexSorting.byDistance(p -> p.x).sort(dummyPoints);
            int[] actual = QuadSortFastPath.sortDescendingStable(keys, n);
            for (int i = 0; i < n; i++) {
                assertEquals(expected[i], actual[i], "Mismatch at n=" + n + ", i=" + i);
            }
        }
    }

    @Test
    void sortDescendingStableHandlesPreSortedAndUniformInputs() {
        int n = 150;
        float[] desc = new float[n];
        float[] asc = new float[n];
        float[] same = new float[n];
        for (int i = 0; i < n; i++) {
            desc[i] = n - i;
            asc[i] = i;
            same[i] = 7.25f;
        }
        int[] descOrder = QuadSortFastPath.sortDescendingStable(desc, n).clone();
        int[] ascOrder = QuadSortFastPath.sortDescendingStable(asc, n).clone();
        int[] sameOrder = QuadSortFastPath.sortDescendingStable(same, n).clone();
        for (int i = 0; i < n; i++) {
            assertEquals(i, descOrder[i]);
            assertEquals(n - 1 - i, ascOrder[i]);
            assertEquals(i, sameOrder[i]);
        }
    }

    @Test
    void extractSortAndWriteMatchesVanillaForShortAndIntIndices() {
        testPipeline(18, VertexSorting.DISTANCE_TO_ORIGIN, VertexFormat.IndexType.SHORT);
        testPipeline(128, VertexSorting.ORTHOGRAPHIC_Z, VertexFormat.IndexType.SHORT);
        testPipeline(200, VertexSorting.byDistance(3.0f, -2.0f, 5.0f), VertexFormat.IndexType.SHORT);
        testPipeline(16500, VertexSorting.DISTANCE_TO_ORIGIN, VertexFormat.IndexType.INT);
    }

    @Test
    void customVertexSortingFallbackAndMaterializationWorkCorrectly() {
        VertexSorting custom = points -> {
            int[] out = new int[points.length];
            for (int i = 0; i < points.length; i++) {
                out[i] = points.length - 1 - i;
            }
            return out;
        };
        float[] centers = {1.0f, 2.0f, 3.0f, 4.0f, 5.0f, 6.0f, 7.0f, 8.0f, 9.0f};
        Vector3f[] materialized = QuadSortFastPath.materializeVector3f(centers, 3);
        assertEquals(3, materialized.length);
        assertEquals(new Vector3f(4.0f, 5.0f, 6.0f), materialized[1]);

        ByteBuffer buf = MemoryUtil.memAlloc(3 * 6 * 4);
        try {
            QuadSortFastPath.sortAndWriteIndices(buf, 0, VertexFormat.IndexType.INT, custom, centers, 3);
            assertEquals(8, buf.getInt(0));
            assertEquals(9, buf.getInt(4));
            assertEquals(4, buf.getInt(24));
            assertEquals(0, buf.getInt(48));
        } finally {
            MemoryUtil.memFree(buf);
        }
    }

    private static void testPipeline(int quadCount, VertexSorting sorting, VertexFormat.IndexType indexType) {
        int vertexStride = DefaultVertexFormat.POSITION_COLOR_TEX.getVertexSize();
        int vertexBytes = quadCount * 4 * vertexStride;
        int indexBytes = quadCount * 6 * indexType.bytes;
        ByteBuffer buf = MemoryUtil.memAlloc(vertexBytes + indexBytes);
        Random rng = new Random(9981L + quadCount);
        try {
            Vector3f[] vanillaPoints = new Vector3f[quadCount];
            for (int q = 0; q < quadCount; q++) {
                float cx = (rng.nextFloat() - 0.5f) * 200.0f;
                float cy = (rng.nextFloat() - 0.5f) * 200.0f;
                float cz = (rng.nextFloat() - 0.5f) * 200.0f;
                float dx = 0.5f;
                float dy = 0.25f;
                float dz = 0.75f;
                int base = (q * 4) * vertexStride;
                putVertexPos(buf, base, cx - dx, cy - dy, cz - dz);
                putVertexPos(buf, base + vertexStride, cx + dx, cy - dy, cz);
                putVertexPos(buf, base + vertexStride * 2, cx + dx, cy + dy, cz + dz);
                putVertexPos(buf, base + vertexStride * 3, cx - dx, cy + dy, cz);
                vanillaPoints[q] = new Vector3f(cx, cy, cz);
            }

            float[] flat = QuadSortFastPath.extractFlatCenters(buf, 0, vertexStride, quadCount, null);
            Vector3f[] materialized = QuadSortFastPath.materializeVector3f(flat, quadCount);
            for (int q = 0; q < quadCount; q++) {
                assertEquals(vanillaPoints[q].x, materialized[q].x, 1e-4f);
                assertEquals(vanillaPoints[q].y, materialized[q].y, 1e-4f);
                assertEquals(vanillaPoints[q].z, materialized[q].z, 1e-4f);
            }

            // 以与 Embeddium makeQuadSortingPoints 完全相同的 (v0+v2)*0.5 质心作为原版排序基准，排除测试构造时的 1-ULP 偏差
            int[] expectedOrder = sorting.sort(materialized);
            QuadSortFastPath.sortAndWriteIndices(buf, vertexBytes, indexType, sorting, flat, quadCount);

            int[] pattern = {0, 1, 2, 2, 3, 0};
            for (int i = 0; i < quadCount; i++) {
                int expectedBase = expectedOrder[i] * 4;
                for (int k = 0; k < 6; k++) {
                    int byteOff = vertexBytes + (i * 6 + k) * indexType.bytes;
                    int actualIdx = indexType.bytes == 2
                            ? Short.toUnsignedInt(buf.getShort(byteOff))
                            : buf.getInt(byteOff);
                    assertEquals(expectedBase + pattern[k], actualIdx, "Quad index mismatch at i=" + i + ", k=" + k);
                }
            }
        } finally {
            MemoryUtil.memFree(buf);
        }
    }

    private static void putVertexPos(ByteBuffer buf, int offset, float x, float y, float z) {
        buf.putFloat(offset, x);
        buf.putFloat(offset + 4, y);
        buf.putFloat(offset + 8, z);
    }
}
