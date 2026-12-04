package cn.star.retroiris.mixin.iris.fixes;

import cn.star.retroiris.iris.fixes.RawTextureValidator;
import net.irisshaders.iris.shaderpack.texture.CustomTextureData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CustomTextureData.RawData1D.class)
public class RawData1DBoundsMixin {
    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void retroiris$validateRaw1DLength(CallbackInfo ci) {
        CustomTextureData.RawData1D self = (CustomTextureData.RawData1D) (Object) this;
        RawTextureValidator.validate(self.getContent(), self.getPixelFormat(), self.getPixelType(), self.getSizeX(), 1, 1);
    }
}
