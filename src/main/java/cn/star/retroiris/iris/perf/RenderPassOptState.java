package cn.star.retroiris.iris.perf;

import me.jellysquid.mods.sodium.client.gl.shader.GlProgram;
import net.irisshaders.iris.compat.sodium.impl.shader_overrides.IrisChunkShaderInterface;

public final class RenderPassOptState {
    public enum PrepassPhase {
        NONE,
        DEPTH_PREPASS,
        MAIN_EQUAL
    }

    private static GlProgram<IrisChunkShaderInterface> availableCutoutPrepass;
    private static GlProgram<IrisChunkShaderInterface> availableSolidPrepass;
    private static PrepassPhase prepassPhase = PrepassPhase.NONE;
    private static boolean allowShadowTranslucentCull;
    private static boolean skipShadowGlint;
    private static boolean skipShadowQuadSort;

    private RenderPassOptState() {
    }

    public static void setAvailablePrepass(GlProgram<IrisChunkShaderInterface> program) {
        availableCutoutPrepass = program;
    }

    public static void clearAvailablePrepass(GlProgram<IrisChunkShaderInterface> expected) {
        if (expected == null || availableCutoutPrepass == expected) {
            availableCutoutPrepass = null;
            if (availableSolidPrepass == null) {
                prepassPhase = PrepassPhase.NONE;
            }
        }
    }

    public static GlProgram<IrisChunkShaderInterface> getAvailablePrepass() {
        return availableCutoutPrepass;
    }

    public static void setAvailableSolidPrepass(GlProgram<IrisChunkShaderInterface> program) {
        availableSolidPrepass = program;
    }

    public static void clearAvailableSolidPrepass(GlProgram<IrisChunkShaderInterface> expected) {
        if (expected == null || availableSolidPrepass == expected) {
            availableSolidPrepass = null;
            if (availableCutoutPrepass == null) {
                prepassPhase = PrepassPhase.NONE;
            }
        }
    }

    public static GlProgram<IrisChunkShaderInterface> getAvailableSolidPrepass() {
        return availableSolidPrepass;
    }

    public static PrepassPhase getPrepassPhase() {
        return prepassPhase;
    }

    public static void setPrepassPhase(PrepassPhase phase) {
        prepassPhase = phase == null ? PrepassPhase.NONE : phase;
    }

    public static void resetPrepass() {
        prepassPhase = PrepassPhase.NONE;
    }

    public static boolean isAllowShadowTranslucentCull() {
        return allowShadowTranslucentCull;
    }

    public static void setAllowShadowTranslucentCull(boolean allow) {
        allowShadowTranslucentCull = allow;
    }

    public static boolean isSkipShadowGlint() {
        return skipShadowGlint;
    }

    public static void setSkipShadowGlint(boolean skip) {
        skipShadowGlint = skip;
    }

    public static boolean isSkipShadowQuadSort() {
        return skipShadowQuadSort;
    }

    public static void setSkipShadowQuadSort(boolean skip) {
        skipShadowQuadSort = skip;
    }
}
