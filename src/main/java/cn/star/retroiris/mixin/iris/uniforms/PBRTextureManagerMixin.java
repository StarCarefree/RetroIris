package cn.star.retroiris.mixin.iris.uniforms;

import cn.star.retroiris.core.UniformBackports;
import net.irisshaders.iris.texture.pbr.PBRTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PBRTextureManager.class)
public class PBRTextureManagerMixin {
    @Inject(method = "clear", at = @At("HEAD"), remap = false)
    private void retroiris$incrementTextureReloadCount(CallbackInfo ci) {
        UniformBackports.onPbrTexturesCleared();
    }
}
