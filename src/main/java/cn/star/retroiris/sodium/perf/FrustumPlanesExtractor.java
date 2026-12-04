package cn.star.retroiris.sodium.perf;

import com.mojang.logging.LogUtils;
import org.joml.FrustumIntersection;
import org.joml.Vector4f;
import org.slf4j.Logger;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;

public final class FrustumPlanesExtractor {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final MethodHandle PLANES_GETTER = resolvePlanesGetter();
    private static volatile boolean disabled;

    private FrustumPlanesExtractor() {
    }

    private static MethodHandle resolvePlanesGetter() {
        try {
            Field field = FrustumIntersection.class.getDeclaredField("planes");
            field.setAccessible(true);
            return MethodHandles.lookup().unreflectGetter(field);
        } catch (Throwable t) {
            LOGGER.warn("[RetroIris] Failed to access FrustumIntersection.planes, falling back to uncached frustum checks: {}", t.getMessage());
            disabled = true;
            return null;
        }
    }

    public static Vector4f[] extract(FrustumIntersection frustum) {
        if (disabled || PLANES_GETTER == null || frustum == null) {
            return null;
        }
        try {
            return (Vector4f[]) PLANES_GETTER.invokeExact(frustum);
        } catch (Throwable t) {
            disabled = true;
            LOGGER.warn("[RetroIris] Disabling SimpleFrustum unroll after reflection failure: {}", t.getMessage());
            return null;
        }
    }
}
