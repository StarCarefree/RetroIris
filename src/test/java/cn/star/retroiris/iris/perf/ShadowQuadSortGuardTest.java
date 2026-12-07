package cn.star.retroiris.iris.perf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShadowQuadSortGuardTest {
    @Test
    void shadowBlendDisabledOnlyWhenProvablyOffOrNoColorOutputs() {
        // 无自定义 shadow 程序 -> fallback 强制 BlendModeOverride.OFF，允许跳过
        assertTrue(ShadowQuadSortGuard.isShadowBlendDisabled(null));
        assertTrue(ShadowQuadSortGuard.isShadowBlendProvablyDisabled(false, true, null, false, true));

        // 显式关闭 drawBuffers（仅写深度）且未知缓冲标志为 false -> 允许跳过
        assertTrue(ShadowQuadSortGuard.isShadowBlendProvablyDisabled(true, false, new int[0], false, false));
        assertTrue(ShadowQuadSortGuard.isShadowBlendProvablyDisabled(true, false, null, false, false));

        // 显式 blend.shadow=off 且无分缓冲混合覆盖 -> 允许跳过
        assertTrue(ShadowQuadSortGuard.isShadowBlendProvablyDisabled(true, true, new int[]{0}, true, false));

        // 默认开启颜色混合（globalBlendOff=false 且存在颜色目标）-> 禁止跳过
        assertFalse(ShadowQuadSortGuard.isShadowBlendProvablyDisabled(true, false, new int[]{0}, false, false));
        assertFalse(ShadowQuadSortGuard.isShadowBlendProvablyDisabled(true, true, new int[0], false, false));

        // 全局关混合但任一缓冲开启分缓冲混合 -> 禁止跳过
        assertFalse(ShadowQuadSortGuard.isShadowBlendProvablyDisabled(true, false, new int[]{0, 1}, true, true));
    }

    @Test
    void canSkipShadowQuadSortRequiresAllSafetyGates() {
        assertTrue(ShadowQuadSortGuard.canSkipShadowQuadSort(true, true, false, false, true));

        assertFalse(ShadowQuadSortGuard.canSkipShadowQuadSort(false, true, false, false, true));
        assertFalse(ShadowQuadSortGuard.canSkipShadowQuadSort(true, false, false, false, true));
        assertFalse(ShadowQuadSortGuard.canSkipShadowQuadSort(true, true, true, false, true));
        assertFalse(ShadowQuadSortGuard.canSkipShadowQuadSort(true, true, false, true, true));
        assertFalse(ShadowQuadSortGuard.canSkipShadowQuadSort(true, true, false, false, false));
    }
}
