package cn.star.retroiris.sodium.perf;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;

public final class GlViewportCache {
    private static boolean valid;
    private static int cachedX;
    private static int cachedY;
    private static int cachedWidth;
    private static int cachedHeight;

    private GlViewportCache() {
    }

    public static boolean trySkip(int x, int y, int width, int height) {
        if (!RenderSystem.isOnRenderThread()) {
            return false;
        }
        if (valid
                && cachedX == x
                && cachedY == y
                && cachedWidth == width
                && cachedHeight == height
                && GlStateManager.Viewport.x() == x
                && GlStateManager.Viewport.y() == y
                && GlStateManager.Viewport.width() == width
                && GlStateManager.Viewport.height() == height) {
            return true;
        }
        cachedX = x;
        cachedY = y;
        cachedWidth = width;
        cachedHeight = height;
        valid = true;
        return false;
    }

    public static void invalidate() {
        valid = false;
    }
}
