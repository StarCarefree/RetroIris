package cn.star.retroiris.mixin.iris.fixes;

import net.irisshaders.iris.vertices.ExtendedDataHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ExtendedDataHelper.class)
public class ExtendedDataHelperMidBlockMixin {
    @ModifyVariable(method = "computeMidBlock", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private static int retroiris$maskLocalPosX(int localPosX) {
        return localPosX & 0xFFFF;
    }

    @ModifyVariable(method = "computeMidBlock", at = @At("HEAD"), argsOnly = true, ordinal = 1, remap = false)
    private static int retroiris$maskLocalPosY(int localPosY) {
        return localPosY & 0xFFFF;
    }

    @ModifyVariable(method = "computeMidBlock", at = @At("HEAD"), argsOnly = true, ordinal = 2, remap = false)
    private static int retroiris$maskLocalPosZ(int localPosZ) {
        return localPosZ & 0xFFFF;
    }
}
