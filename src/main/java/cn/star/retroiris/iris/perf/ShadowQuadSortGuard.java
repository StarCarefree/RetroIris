package cn.star.retroiris.iris.perf;

import net.irisshaders.iris.gl.blending.BlendModeOverride;
import net.irisshaders.iris.gl.blending.BufferBlendInformation;
import net.irisshaders.iris.shaderpack.programs.ProgramSource;
import net.irisshaders.iris.shaderpack.properties.ProgramDirectives;

import java.util.List;

public final class ShadowQuadSortGuard {
    private ShadowQuadSortGuard() {
    }

    public static boolean isShadowBlendDisabled(ProgramSource shadow) {
        if (shadow == null) {
            // 无自定义 shadow 程序时 Oculus 回退创建 BlendModeOverride.OFF 的 fallback 着色器
            return true;
        }
        ProgramDirectives directives = shadow.getDirectives();
        if (directives == null) {
            return false;
        }
        boolean globalBlendOff = directives.getBlendModeOverride().orElse(null) == BlendModeOverride.OFF;
        boolean anyBufferBlendEnabled = false;
        List<BufferBlendInformation> bufferOverrides = directives.getBufferBlendOverrides();
        if (bufferOverrides != null && !bufferOverrides.isEmpty()) {
            for (int i = 0, len = bufferOverrides.size(); i < len; i++) {
                BufferBlendInformation info = bufferOverrides.get(i);
                if (info != null && info.blendMode() != null) {
                    anyBufferBlendEnabled = true;
                    break;
                }
            }
        }
        return isShadowBlendProvablyDisabled(
                true,
                directives.hasUnknownDrawBuffers(),
                directives.getDrawBuffers(),
                globalBlendOff,
                anyBufferBlendEnabled
        );
    }

    public static boolean isShadowBlendProvablyDisabled(
            boolean hasShadowProgram,
            boolean hasUnknownDrawBuffers,
            int[] drawBuffers,
            boolean globalBlendOff,
            boolean anyBufferBlendEnabled
    ) {
        if (!hasShadowProgram) {
            return true;
        }
        if (!hasUnknownDrawBuffers && (drawBuffers == null || drawBuffers.length == 0)) {
            return true;
        }
        return globalBlendOff && !anyBufferBlendEnabled;
    }

    public static boolean canSkipShadowQuadSort(
            boolean configEnabled,
            boolean shadowActive,
            boolean packHasVoxelization,
            boolean usesImages,
            boolean shadowBlendDisabled
    ) {
        return configEnabled
                && shadowActive
                && !packHasVoxelization
                && !usesImages
                && shadowBlendDisabled;
    }
}
