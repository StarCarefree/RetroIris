package cn.star.retroiris.core;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import com.mojang.logging.LogUtils;
import net.irisshaders.iris.compat.dh.DHCompat;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class DhTexturesSupport {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static volatile boolean reflectionInitAttempted;
    private static volatile boolean reflectionAvailable;
    private static Field delayedRenderProxyField;
    private static Method getAtlasGlIdMethod;

    private DhTexturesSupport() {
    }

    public static boolean isActive() {
        return RetroIrisConfig.Features.DISTANT_HORIZONS_TEXTURES_SUPPORT.get()
                && CompatGuard.isDh33Plus()
                && DHCompat.hasRenderingEnabled();
    }

    public static int getDhBlockAtlasGlId() {
        if (!isActive()) {
            return 0;
        }
        ensureReflectionInitialized();
        if (!reflectionAvailable || delayedRenderProxyField == null) {
            return 0;
        }
        try {
            Object renderProxy = delayedRenderProxyField.get(null);
            if (renderProxy == null) {
                return 0;
            }
            if (getAtlasGlIdMethod == null) {
                getAtlasGlIdMethod = renderProxy.getClass().getMethod("getDhBlockRatioAtlasTextureGlId");
                getAtlasGlIdMethod.setAccessible(true);
            }
            Object result = getAtlasGlIdMethod.invoke(renderProxy);
            if (result instanceof Integer id && id > 0) {
                return id;
            }
        } catch (NoSuchMethodException e) {
            reflectionAvailable = false;
            LOGGER.warn("[RetroIris] DH renderProxy lacks getDhBlockRatioAtlasTextureGlId(), disabling DH block atlas binding.");
        } catch (Throwable t) {
            LOGGER.debug("[RetroIris] Failed to query DH block ratio atlas GL ID: {}", t.getMessage());
        }
        return 0;
    }

    private static void ensureReflectionInitialized() {
        if (reflectionInitAttempted) {
            return;
        }
        synchronized (DhTexturesSupport.class) {
            if (reflectionInitAttempted) {
                return;
            }
            try {
                Class<?> delayedClass = Class.forName("com.seibel.distanthorizons.api.DhApi$Delayed");
                delayedRenderProxyField = delayedClass.getField("renderProxy");
                Class<?> proxyInterface = Class.forName("com.seibel.distanthorizons.api.interfaces.render.IDhApiRenderProxy");
                getAtlasGlIdMethod = proxyInterface.getMethod("getDhBlockRatioAtlasTextureGlId");
                reflectionAvailable = true;
            } catch (Throwable t) {
                reflectionAvailable = false;
                LOGGER.warn("[RetroIris] Distant Horizons texture atlas reflection unavailable: {}", t.getMessage());
            } finally {
                reflectionInitAttempted = true;
            }
        }
    }
}
