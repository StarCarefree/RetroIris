package cn.star.retroiris.mixin.iris.fixes;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.irisshaders.iris.gl.IrisRenderSystem;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GLCapabilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(IrisRenderSystem.class)
public class IrisRenderSystemAmdVramMixin {
    @ModifyReturnValue(method = "getVRAM", at = @At("RETURN"), remap = false)
    private static long retroiris$queryAtiVram(long original) {
        GLCapabilities caps = GL.getCapabilities();
        if (!caps.GL_NVX_gpu_memory_info && caps.GL_ATI_meminfo) {
            int[] buf = new int[4];
            GL32C.glGetIntegerv(0x87FC, buf);
            long bytes = Math.max((long) buf[1], (long) buf[3]) * 1024L;
            if (bytes > 0L) {
                return bytes;
            }
        }
        return original;
    }
}
