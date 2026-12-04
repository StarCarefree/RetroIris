package cn.star.retroiris.mixin.iris.uniforms;

import cn.star.retroiris.core.UniformBackports;
import net.irisshaders.iris.Iris;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Iris.class)
public class IrisReloadMixin {
    @Inject(method = "reload", at = @At("HEAD"), remap = false)
    private static void retroiris$resetTextureReloadCount(CallbackInfo ci) {
        UniformBackports.onIrisReload();
    }
}
