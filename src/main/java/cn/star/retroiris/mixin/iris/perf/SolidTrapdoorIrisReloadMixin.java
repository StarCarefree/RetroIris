package cn.star.retroiris.mixin.iris.perf;

import cn.star.retroiris.sodium.perf.SolidTrapdoorClassifier;
import net.irisshaders.iris.Iris;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Iris.class)
public abstract class SolidTrapdoorIrisReloadMixin {
    @Inject(method = "reload()V", at = @At("HEAD"), remap = false)
    private static void retroiris$invalidateSolidTrapdoorOnIrisReloadHead(CallbackInfo ci) {
        SolidTrapdoorClassifier.invalidate();
    }

    @Inject(method = "reload()V", at = @At("RETURN"), remap = false)
    private static void retroiris$invalidateSolidTrapdoorOnIrisReloadReturn(CallbackInfo ci) {
        SolidTrapdoorClassifier.invalidate();
    }

    @Inject(method = "loadShaderpack()V", at = @At("RETURN"), remap = false)
    private static void retroiris$invalidateSolidTrapdoorOnLoadShaderpack(CallbackInfo ci) {
        SolidTrapdoorClassifier.invalidate();
    }
}
