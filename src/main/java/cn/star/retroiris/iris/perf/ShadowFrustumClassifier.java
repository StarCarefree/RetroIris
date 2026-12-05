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

    private static final int MODE_FALLBACK = 0;
    private static final int MODE_NON_CULLING = 1;
    private static final int MODE_CULL_ALL = 2;
    private static final int MODE_BOX_ONLY = 3;
    private static final int MODE_ADVANCED = 4;
    private static final int MODE_REVERSED_ADVANCED = 5;

    private int mode;
    private Frustum frustum;
    private Vector4f[] planes;
    private int planeCount;
    private boolean hasBoxCuller;
    private double boxMaxDist;
    private boolean hasDistCuller;
    private double distMaxDist;

    public void prepare(Frustum frustum) {
        this.frustum = frustum;
        this.planes = null;
        this.planeCount = 0;
        this.hasBoxCuller = false;
        this.hasDistCuller = false;

        if (frustum instanceof CullEverythingFrustum) {
            this.mode = MODE_CULL_ALL;
        } else if (frustum instanceof NonCullingFrustum) {
            this.mode = MODE_NON_CULLING;
        } else if (frustum instanceof BoxCullingFrustum) {
            BoxCuller box = ((BoxCullingFrustumAccessor) frustum).retroiris$getBoxCuller();
            if (box != null) {
                this.mode = MODE_BOX_ONLY;
                this.hasBoxCuller = true;
                this.boxMaxDist = ((BoxCullerAccessor) box).retroiris$getMaxDistance();
            } else {
                this.mode = MODE_FALLBACK;
            }
        } else if (frustum instanceof ReversedAdvancedShadowCullingFrustum) {
            // Reversed 继承自 Advanced，必须先于 Advanced 分支匹配
            AdvancedShadowCullingFrustumAccessor adv = (AdvancedShadowCullingFrustumAccessor) frustum;
            this.mode = MODE_REVERSED_ADVANCED;
            this.planes = adv.retroiris$getPlanes();
            this.planeCount = adv.retroiris$getPlaneCount();
            BoxCuller box = adv.retroiris$getBoxCuller();
            if (box != null) {
                this.hasBoxCuller = true;
                this.boxMaxDist = ((BoxCullerAccessor) box).retroiris$getMaxDistance();
            }
            BoxCuller dist = ((ReversedShadowFrustumAccessor) frustum).retroiris$getDistanceCuller();
            if (dist != null) {
                this.hasDistCuller = true;
                this.distMaxDist = ((BoxCullerAccessor) dist).retroiris$getMaxDistance();
            }
        } else if (frustum instanceof AdvancedShadowCullingFrustum) {
            AdvancedShadowCullingFrustumAccessor adv = (AdvancedShadowCullingFrustumAccessor) frustum;
            this.mode = MODE_ADVANCED;
            this.planes = adv.retroiris$getPlanes();
            this.planeCount = adv.retroiris$getPlaneCount();
            BoxCuller box = adv.retroiris$getBoxCuller();
            if (box != null) {
                this.hasBoxCuller = true;
                this.boxMaxDist = ((BoxCullerAccessor) box).retroiris$getMaxDistance();
            }
        } else {
            this.mode = MODE_FALLBACK;
        }
    }

    public boolean isCullEverything() {
        return this.mode == MODE_CULL_ALL;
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
                int planeRes = classifyPlanes(this.planes, this.planeCount, minX, minY, minZ, maxX, maxY, maxZ);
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
                        int planeRes = classifyPlanes(this.planes, this.planeCount, minX, minY, minZ, maxX, maxY, maxZ);
                        return (planeRes == INSIDE && distInside) ? INSIDE : INTERSECT;
                    }
                }
                int planeRes = classifyPlanes(this.planes, this.planeCount, minX, minY, minZ, maxX, maxY, maxZ);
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
                return testPlanes(this.planes, this.planeCount, minX, minY, minZ, maxX, maxY, maxZ);
            }
            case MODE_REVERSED_ADVANCED -> {
                if (this.hasDistCuller && isOutsideBox(this.distMaxDist, minX, minY, minZ, maxX, maxY, maxZ)) {
                    return false;
                }
                if (this.hasBoxCuller && !isOutsideBox(this.boxMaxDist, minX, minY, minZ, maxX, maxY, maxZ)) {
                    return true;
                }
                return testPlanes(this.planes, this.planeCount, minX, minY, minZ, maxX, maxY, maxZ);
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

    private static int classifyPlanes(Vector4f[] planes, int planeCount,
                                      float minX, float minY, float minZ,
                                      float maxX, float maxY, float maxZ) {
        int result = INSIDE;
        for (int i = 0; i < planeCount; i++) {
            Vector4f plane = planes[i];
            float nx = plane.x;
            float ny = plane.y;
            float nz = plane.z;
            float w = plane.w;

            float px = nx < 0.0F ? minX : maxX;
            float py = ny < 0.0F ? minY : maxY;
            float pz = nz < 0.0F ? minZ : maxZ;
            if (Math.fma(nx, px, Math.fma(ny, py, nz * pz)) < -w) {
                return OUTSIDE;
            }
            if (result == INSIDE) {
                float qx = nx < 0.0F ? maxX : minX;
                float qy = ny < 0.0F ? maxY : minY;
                float qz = nz < 0.0F ? maxZ : minZ;
                if (Math.fma(nx, qx, Math.fma(ny, qy, nz * qz)) < -w) {
                    result = INTERSECT;
                }
            }
        }
        return result;
    }

    private static boolean testPlanes(Vector4f[] planes, int planeCount,
                                      float minX, float minY, float minZ,
                                      float maxX, float maxY, float maxZ) {
        for (int i = 0; i < planeCount; i++) {
            Vector4f plane = planes[i];
            float nx = plane.x;
            float ny = plane.y;
            float nz = plane.z;
            float px = nx < 0.0F ? minX : maxX;
            float py = ny < 0.0F ? minY : maxY;
            float pz = nz < 0.0F ? minZ : maxZ;
            if (Math.fma(nx, px, Math.fma(ny, py, nz * pz)) < -plane.w) {
                return false;
            }
        }
        return true;
    }
}
