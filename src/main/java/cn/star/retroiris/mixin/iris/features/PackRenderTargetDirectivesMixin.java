package cn.star.retroiris.mixin.iris.features;

import net.irisshaders.iris.shaderpack.properties.PackRenderTargetDirectives;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(PackRenderTargetDirectives.class)
public class PackRenderTargetDirectivesMixin {
    @ModifyConstant(method = "<clinit>", constant = @Constant(intValue = 16), remap = false)
    private static int retroiris$expandMaxColorBuffers(int original) {
        return Math.max(original, 32);
    }
}
