package cn.star.retroiris.mixin.sodium.blit;

import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.sodium.blit.GlBlitCompat;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL32C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderTarget.class)
public abstract class RenderTargetFastBlitMixin {
    @Shadow
    public int frameBufferId;
    @Shadow
    public int viewWidth;
    @Shadow
    public int viewHeight;

    @Inject(method = "_blitToScreen(IIZ)V", at = @At("HEAD"), cancellable = true)
    private void retroiris$fastBlitToScreen(int width, int height, boolean disableBlend, CallbackInfo ci) {
        if (!RetroIrisConfig.Sodium.FAST_FRAME_BUFFER_BLIT.get()
                || !disableBlend
                || GlBlitCompat.shouldFallbackToShader()) {
            return;
        }

        ci.cancel();
        GL32C.glBindFramebuffer(GL32C.GL_READ_FRAMEBUFFER, this.frameBufferId);
        GL32C.glBlitFramebuffer(
                0, 0, this.viewWidth, this.viewHeight,
                0, 0, width, height,
                GL32C.GL_COLOR_BUFFER_BIT, GL32C.GL_LINEAR);
        GL32C.glBindFramebuffer(GL32C.GL_READ_FRAMEBUFFER, 0);

        // 与原版着色器 Blit 结束后的 GL 状态保持一致
        GlStateManager._depthMask(true);
        GlStateManager._colorMask(true, true, true, true);
    }
}
