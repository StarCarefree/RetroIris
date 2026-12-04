package cn.star.retroiris.mixin.iris;

import cn.star.retroiris.core.ShaderDefines;
import com.google.common.collect.ImmutableList;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.irisshaders.iris.gl.shader.StandardMacros;
import net.irisshaders.iris.helpers.StringPair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StandardMacros.class)
public class StandardMacrosMixin {
    @ModifyReturnValue(
            method = "createStandardEnvironmentDefines",
            at = @At("RETURN"),
            remap = false
    )
    private static ImmutableList<StringPair> retroiris$appendShaderDefines(ImmutableList<StringPair> original) {
        return ShaderDefines.appendDefines(original);
    }
}
