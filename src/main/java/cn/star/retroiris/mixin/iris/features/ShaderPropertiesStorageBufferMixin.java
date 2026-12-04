package cn.star.retroiris.mixin.iris.features;

import net.irisshaders.iris.shaderpack.properties.ShaderProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(ShaderProperties.class)
public class ShaderPropertiesStorageBufferMixin {
    @ModifyConstant(method = "lambda$new$38", constant = @Constant(intValue = 8), remap = false)
    private int retroiris$expandMaxStorageBuffers(int original) {
        return Math.max(original, 12);
    }

    @ModifyConstant(
            method = "lambda$new$38",
            constant = @Constant(stringValue = "SSBO's cannot use buffer numbers higher than 8, they're reserved!"),
            remap = false
    )
    private String retroiris$updateMaxStorageBuffersMessage(String original) {
        return original.replace(" 8,", " 12,");
    }
}
