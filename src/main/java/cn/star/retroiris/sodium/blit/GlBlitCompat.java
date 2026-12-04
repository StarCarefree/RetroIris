package cn.star.retroiris.sodium.blit;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GLCapabilities;
import org.slf4j.Logger;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class GlBlitCompat {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Pattern INTEL_HD_NUMBER = Pattern.compile("hd graphics\\s+(\\d{3,4})\\b");
    private static final Pattern INTEL_IRIS_NUMBER = Pattern.compile("iris(?:\\s+pro)?\\s+graphics\\s+(\\d{4})\\b");

    private static Boolean supportedDriver;
    private static boolean intelGpu;

    private GlBlitCompat() {
    }

    public static boolean shouldFallbackToShader() {
        if (!isDriverSupported()) {
            return true;
        }
        if (intelGpu) {
            long window = Minecraft.getInstance().getWindow().getWindow();
            return GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED) == GLFW.GLFW_FALSE;
        }
        return false;
    }

    private static boolean isDriverSupported() {
        if (supportedDriver != null) {
            return supportedDriver;
        }

        GLCapabilities caps = GL.getCapabilities();
        if (caps == null || !caps.OpenGL32) {
            LOGGER.info("[RetroIris] Disabling fast glBlitFramebuffer: OpenGL 3.2 not fully supported.");
            supportedDriver = false;
            return false;
        }

        String vendor = safeLower(GL11C.glGetString(GL11C.GL_VENDOR));
        String renderer = safeLower(GL11C.glGetString(GL11C.GL_RENDERER));
        intelGpu = vendor.contains("intel") || renderer.contains("intel");

        if (intelGpu && isLegacyIntelGen75OrOlder(renderer)) {
            LOGGER.info("[RetroIris] Disabling fast glBlitFramebuffer for legacy Intel GPU driver: {}", renderer);
            supportedDriver = false;
            return false;
        }

        supportedDriver = true;
        return true;
    }

    // 识别 Intel Gen 7.5 (Haswell) 及更早核显（避开 Skylake 510/520/530 等三位数型号误判）
    static boolean isLegacyIntelGen75OrOlder(String rendererLower) {
        if (rendererLower.isEmpty()) {
            return false;
        }
        if (rendererLower.contains("haswell")
                || rendererLower.contains("ivybridge")
                || rendererLower.contains("ivy bridge")
                || rendererLower.contains("sandybridge")
                || rendererLower.contains("sandy bridge")
                || rendererLower.contains("ironlake")
                || rendererLower.contains("bay trail")
                || rendererLower.contains("valleyview")
                || rendererLower.contains("gma")
                || rendererLower.contains("p4000")
                || rendererLower.contains("mobile intel")) {
            return true;
        }

        Matcher hdMatcher = INTEL_HD_NUMBER.matcher(rendererLower);
        if (hdMatcher.find()) {
            int model = Integer.parseInt(hdMatcher.group(1));
            // 四位数 1000..5299 为 Gen 5~7.5（Gen 8 Broadwell 自 5300 起，Gen 9 Skylake 为三位数 510/520/530）
            if (model >= 1000 && model < 5300) {
                return true;
            }
        }

        Matcher irisMatcher = INTEL_IRIS_NUMBER.matcher(rendererLower);
        if (irisMatcher.find()) {
            int model = Integer.parseInt(irisMatcher.group(1));
            if (model < 5300) {
                return true;
            }
        }

        // 无型号后缀的初代/老版本 "intel(r) hd graphics"
        return rendererLower.matches(".*intel\\(r\\)\\s+hd\\s+graphics\\s*");
    }

    private static String safeLower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }
}
