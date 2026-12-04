package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.sodium.perf.GlViewportCache;
import com.mojang.blaze3d.platform.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GlStateManager.class)
public abstract class GlStateManagerViewportMixin {
    @Inject(method = "_viewport(IIII)V", at = @At("HEAD"), cancellable = true)
    private static void retroiris$cacheViewport(int x, int y, int width, int height, CallbackInfo ci) {
        if (RetroIrisConfig.Sodium.GL_VIEWPORT_CACHE.get() && GlViewportCache.trySkip(x, y, width, height)) {
            ci.cancel();
        }
    }

    // 切 FBO 时失效视口缓存，防止 Oculus 或其他模组直接调用 GL20C.glViewport 后主视口失步
    @Inject(method = "_glBindFramebuffer(II)V", at = @At("HEAD"))
    private static void retroiris$invalidateViewportOnFboBind(int target, int framebuffer, CallbackInfo ci) {
        if (RetroIrisConfig.Sodium.GL_VIEWPORT_CACHE.get()) {
            GlViewportCache.invalidate();
        }
    }
}
