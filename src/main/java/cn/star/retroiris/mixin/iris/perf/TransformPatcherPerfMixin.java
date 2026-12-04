package cn.star.retroiris.mixin.iris.perf;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.irisshaders.iris.pipeline.transform.TransformPatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.regex.Pattern;

@Mixin(TransformPatcher.class)
public class TransformPatcherPerfMixin {
    @WrapOperation(
            method = "<clinit>",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/regex/Pattern;compile(Ljava/lang/String;I)Ljava/util/regex/Pattern;"
            ),
            remap = false
    )
    private static Pattern retroiris$avoidVersionRegexBacktracking(String regex, int flags, Operation<Pattern> original) {
        if ("^.*#version\\s+(\\d+)".equals(regex)) {
            return original.call("#version\\s+(\\d+)", flags);
        }
        return original.call(regex, flags);
    }
}
