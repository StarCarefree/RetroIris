package cn.star.retroiris.iris.perf;

import cn.star.retroiris.mixin.iris.perf.AdvancedShadowCullingFrustumAccessor;
import cn.star.retroiris.mixin.iris.perf.BoxCullerAccessor;
import cn.star.retroiris.mixin.iris.perf.BoxCullingFrustumAccessor;
import cn.star.retroiris.mixin.iris.perf.ReversedShadowFrustumAccessor;
import me.jellysquid.mods.sodium.client.render.viewport.frustum.Frustum;
import net.irisshaders.iris.shadows.frustum.BoxCuller;
import net.irisshaders.iris.shadows.frustum.CullEverythingFrustum;
import net.irisshaders.iris.shadows.frustum.advanced.AdvancedShadowCullingFrustum;
import net.irisshaders.iris.shadows.frustum.advanced.ReversedAdvancedShadowCullingFrustum;
import net.irisshaders.iris.shadows.frustum.fallback.BoxCullingFrustum;
import net.irisshaders.iris.shadows.frustum.fallback.NonCullingFrustum;
import org.joml.Math;
import org.joml.Vector4f;

public final class ShadowFrustumClassifier {
    public static final int OUTSIDE = 0;
    public static final int INTERSECT = 1;
    public static final int INSIDE = 2;

    private static final int MAX_PLANES = 13;

    private static final int MODE_FALLBACK = 0;
    private static final int MODE_NON_CULLING = 1;
    private static final int MODE_CULL_ALL = 2;
    private static final int MODE_BOX_ONLY = 3;
    private static final int MODE_ADVANCED = 4;
    private static final int MODE_REVERSED_ADVANCED = 5;

    private final float[] planeX = new float[MAX_PLANES];
    private final float[] planeY = new float[MAX_PLANES];
    private final float[] planeZ = new float[MAX_PLANES];
    private final float[] planeNegW = new float[MAX_PLANES];

    private int mode;
    private Object frustumObj;
    private Frustum frustum;
    private int planeCount;
    private boolean hasBoxCuller;
    private double boxMaxDist;
    private boolean hasDistCuller;
    private double distMaxDist;

    public void prepare(Frustum frustum) {
        this.frustum = frustum;
        prepareObject(frustum);
    }

    void prepareObject(Object frustumObj) {
        this.frustumObj = frustumObj;
        this.planeCount = 0;
        this.hasBoxCuller = false;
        this.hasDistCuller = false;

        if (frustumObj instanceof CullEverythingFrustum) {
            this.mode = MODE_CULL_ALL;
        } else if (frustumObj instanceof NonCullingFrustum) {
            this.mode = MODE_NON_CULLING;
        } else if (frustumObj instanceof BoxCullingFrustum) {
            BoxCuller box = ((BoxCullingFrustumAccessor) frustumObj).retroiris$getBoxCuller();
            if (box != null) {
                this.mode = MODE_BOX_ONLY;
                this.hasBoxCuller = true;
                this.boxMaxDist = ((BoxCullerAccessor) box).retroiris$getMaxDistance();
            } else {
                this.mode = MODE_FALLBACK;
            }
        } else if (frustumObj instanceof ReversedAdvancedShadowCullingFrustum) {
            // Reversed 继承自 Advanced，必须先于 Advanced 分支匹配
            AdvancedShadowCullingFrustumAccessor adv = (AdvancedShadowCullingFrustumAccessor) frustumObj;
            this.mode = MODE_REVERSED_ADVANCED;
            if (!loadPlanes(adv.retroiris$getPlanes(), adv.retroiris$getPlaneCount())) {
                return;
            }
            BoxCuller box = adv.retroiris$getBoxCuller();
            if (box != null) {
                this.hasBoxCuller = true;
                this.boxMaxDist = ((BoxCullerAccessor) box).retroiris$getMaxDistance();
            }
            BoxCuller dist = ((ReversedShadowFrustumAccessor) frustumObj).retroiris$getDistanceCuller();
            if (dist != null) {
                this.hasDistCuller = true;
                this.distMaxDist = ((BoxCullerAccessor) dist).retroiris$getMaxDistance();
            }
        } else if (frustumObj instanceof AdvancedShadowCullingFrustum) {
            AdvancedShadowCullingFrustumAccessor adv = (AdvancedShadowCullingFrustumAccessor) frustumObj;
            this.mode = MODE_ADVANCED;
            if (!loadPlanes(adv.retroiris$getPlanes(), adv.retroiris$getPlaneCount())) {
                return;
            }
            BoxCuller box = adv.retroiris$getBoxCuller();
            if (box != null) {
                this.hasBoxCuller = true;
                this.boxMaxDist = ((BoxCullerAccessor) box).retroiris$getMaxDistance();
            }
        } else {
            this.mode = MODE_FALLBACK;
        }
    }

    private boolean loadPlanes(Vector4f[] src, int count) {
        if (src == null || count < 0 || count > MAX_PLANES || count > src.length) {
            this.mode = MODE_FALLBACK;
            this.planeCount = 0;
            return false;
        }
        for (int i = 0; i < count; i++) {
            Vector4f p = src[i];
            if (p == null) {
                this.mode = MODE_FALLBACK;
                this.planeCount = 0;
                return false;
            }
            this.planeX[i] = p.x;
            this.planeY[i] = p.y;
            this.planeZ[i] = p.z;
            this.planeNegW[i] = -p.w;
        }
        this.planeCount = count;
        return true;
    }

    public boolean isCullEverything() {
        return this.mode == MODE_CULL_ALL;
    }

    public boolean canCacheExactKey() {
        return this.mode != MODE_FALLBACK;
    }

    public boolean matchesSnapshot(Snapshot snapshot) {
        if (snapshot == null
                || !this.canCacheExactKey()
                || snapshot.mode != this.mode
                || snapshot.planeCount != this.planeCount
                || snapshot.hasBoxCuller != this.hasBoxCuller
                || snapshot.hasDistCuller != this.hasDistCuller) {
            return false;
        }
        if (this.hasBoxCuller && snapshot.boxMaxDistBits != Double.doubleToRawLongBits(this.boxMaxDist)) {
            return false;
        }
        if (this.hasDistCuller && snapshot.distMaxDistBits != Double.doubleToRawLongBits(this.distMaxDist)) {
            return false;
        }
        for (int i = 0; i < this.planeCount; i++) {
            if (snapshot.planeXBits[i] != Float.floatToRawIntBits(this.planeX[i])
                    || snapshot.planeYBits[i] != Float.floatToRawIntBits(this.planeY[i])
                    || snapshot.planeZBits[i] != Float.floatToRawIntBits(this.planeZ[i])
                    || snapshot.planeNegWBits[i] != Float.floatToRawIntBits(this.planeNegW[i])) {
                return false;
            }
        }
        return true;
    }

    public void copyToSnapshot(Snapshot snapshot) {
        snapshot.mode = this.mode;
        snapshot.planeCount = this.planeCount;
        snapshot.hasBoxCuller = this.hasBoxCuller;
        snapshot.boxMaxDistBits = this.hasBoxCuller ? Double.doubleToRawLongBits(this.boxMaxDist) : 0L;
        snapshot.hasDistCuller = this.hasDistCuller;
        snapshot.distMaxDistBits = this.hasDistCuller ? Double.doubleToRawLongBits(this.distMaxDist) : 0L;
        for (int i = 0; i < this.planeCount; i++) {
            snapshot.planeXBits[i] = Float.floatToRawIntBits(this.planeX[i]);
            snapshot.planeYBits[i] = Float.floatToRawIntBits(this.planeY[i]);
            snapshot.planeZBits[i] = Float.floatToRawIntBits(this.planeZ[i]);
            snapshot.planeNegWBits[i] = Float.floatToRawIntBits(this.planeNegW[i]);
        }
    }

    public static final class Snapshot {
        private int mode = -1;
        private int planeCount;
        private boolean hasBoxCuller;
        private long boxMaxDistBits;
        private boolean hasDistCuller;
        private long distMaxDistBits;
        private final int[] planeXBits = new int[MAX_PLANES];
        private final int[] planeYBits = new int[MAX_PLANES];
        private final int[] planeZBits = new int[MAX_PLANES];
        private final int[] planeNegWBits = new int[MAX_PLANES];
    }

    public int classifyBox(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        switch (this.mode) {
            case MODE_NON_CULLING -> {
                return INSIDE;
            }
            case MODE_CULL_ALL -> {
                return OUTSIDE;
            }
            case MODE_BOX_ONLY -> {
                if (isOutsideBox(this.boxMaxDist, minX, minY, minZ, maxX, maxY, maxZ)) {
                    return OUTSIDE;
                }
                return isInsideBox(this.boxMaxDist, minX, minY, minZ, maxX, maxY, maxZ) ? INSIDE : INTERSECT;
            }
            case MODE_ADVANCED -> {
                boolean boxInside = true;
                if (this.hasBoxCuller) {
                    if (isOutsideBox(this.boxMaxDist, minX, minY, minZ, maxX, maxY, maxZ)) {
                        return OUTSIDE;
                    }
                    boxInside = isInsideBox(this.boxMaxDist, minX, minY, minZ, maxX, maxY, maxZ);
                }
                int planeRes = classifyPlanes(minX, minY, minZ, maxX, maxY, maxZ);
                if (planeRes == OUTSIDE) {
                    return OUTSIDE;
                }
                return (planeRes == INSIDE && boxInside) ? INSIDE : INTERSECT;
            }
            case MODE_REVERSED_ADVANCED -> {
                boolean distInside = true;
                if (this.hasDistCuller) {
                    if (isOutsideBox(this.distMaxDist, minX, minY, minZ, maxX, maxY, maxZ)) {
                        return OUTSIDE;
                    }
                    distInside = isInsideBox(this.distMaxDist, minX, minY, minZ, maxX, maxY, maxZ);
                }
                if (this.hasBoxCuller) {
                    if (isInsideBox(this.boxMaxDist, minX, minY, minZ, maxX, maxY, maxZ)) {
                        return distInside ? INSIDE : INTERSECT;
                    }
                    if (!isOutsideBox(this.boxMaxDist, minX, minY, minZ, maxX, maxY, maxZ)) {
                        int planeRes = classifyPlanes(minX, minY, minZ, maxX, maxY, maxZ);
                        return (planeRes == INSIDE && distInside) ? INSIDE : INTERSECT;
                    }
                }
                int planeRes = classifyPlanes(minX, minY, minZ, maxX, maxY, maxZ);
                if (planeRes == OUTSIDE) {
                    return OUTSIDE;
                }
                return (planeRes == INSIDE && distInside) ? INSIDE : INTERSECT;
            }
            default -> {
                return this.frustum.testAab(minX, minY, minZ, maxX, maxY, maxZ) ? INTERSECT : OUTSIDE;
            }
        }
    }

    public boolean testBox(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        switch (this.mode) {
            case MODE_NON_CULLING -> {
                return true;
            }
            case MODE_CULL_ALL -> {
                return false;
            }
            case MODE_BOX_ONLY -> {
                return !isOutsideBox(this.boxMaxDist, minX, minY, minZ, maxX, maxY, maxZ);
            }
            case MODE_ADVANCED -> {
                if (this.hasBoxCuller && isOutsideBox(this.boxMaxDist, minX, minY, minZ, maxX, maxY, maxZ)) {
                    return false;
                }
                return testPlanes(minX, minY, minZ, maxX, maxY, maxZ);
            }
            case MODE_REVERSED_ADVANCED -> {
                if (this.hasDistCuller && isOutsideBox(this.distMaxDist, minX, minY, minZ, maxX, maxY, maxZ)) {
                    return false;
                }
                if (this.hasBoxCuller && !isOutsideBox(this.boxMaxDist, minX, minY, minZ, maxX, maxY, maxZ)) {
                    return true;
                }
                return testPlanes(minX, minY, minZ, maxX, maxY, maxZ);
            }
            default -> {
                return this.frustum.testAab(minX, minY, minZ, maxX, maxY, maxZ);
            }
        }
    }

    private static boolean isOutsideBox(double maxDist, float minX, float minY, float minZ,
                                        float maxX, float maxY, float maxZ) {
        return (double) maxX < -maxDist || (double) minX > maxDist
                || (double) maxY < -maxDist || (double) minY > maxDist
                || (double) maxZ < -maxDist || (double) minZ > maxDist;
    }

    private static boolean isInsideBox(double maxDist, float minX, float minY, float minZ,
                                       float maxX, float maxY, float maxZ) {
        return (double) minX >= -maxDist && (double) maxX <= maxDist
                && (double) minY >= -maxDist && (double) maxY <= maxDist
                && (double) minZ >= -maxDist && (double) maxZ <= maxDist;
    }

    private int classifyPlanes(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        int result = INSIDE;
        int count = this.planeCount;
        float[] pxArr = this.planeX;
        float[] pyArr = this.planeY;
        float[] pzArr = this.planeZ;
        float[] negWArr = this.planeNegW;

        for (int i = 0; i < count; i++) {
            float nx = pxArr[i];
            float ny = pyArr[i];
            float nz = pzArr[i];
            float negW = negWArr[i];

            float px = nx < 0.0F ? minX : maxX;
            float py = ny < 0.0F ? minY : maxY;
            float pz = nz < 0.0F ? minZ : maxZ;
            if (Math.fma(nx, px, Math.fma(ny, py, nz * pz)) < negW) {
                return OUTSIDE;
            }
            if (result == INSIDE) {
                float qx = nx < 0.0F ? maxX : minX;
                float qy = ny < 0.0F ? maxY : minY;
                float qz = nz < 0.0F ? maxZ : minZ;
                if (Math.fma(nx, qx, Math.fma(ny, qy, nz * qz)) < negW) {
                    result = INTERSECT;
                }
            }
        }
        return result;
    }

    private boolean testPlanes(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        int count = this.planeCount;
        float[] pxArr = this.planeX;
        float[] pyArr = this.planeY;
        float[] pzArr = this.planeZ;
        float[] negWArr = this.planeNegW;

        for (int i = 0; i < count; i++) {
            float nx = pxArr[i];
            float ny = pyArr[i];
            float nz = pzArr[i];
            float px = nx < 0.0F ? minX : maxX;
            float py = ny < 0.0F ? minY : maxY;
            float pz = nz < 0.0F ? minZ : maxZ;
            if (Math.fma(nx, px, Math.fma(ny, py, nz * pz)) < negWArr[i]) {
                return false;
            }
        }
        return true;
    }
}
