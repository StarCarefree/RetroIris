package cn.star.retroiris.mixin.iris.fixes;

import cn.star.retroiris.iris.fixes.DegenerateTangentHelper;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.vertex.BufferBuilder;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BufferBuilder.class, priority = 1500)
public class BufferBuilderTangentMixin {
    @Dynamic("Injected by Oculus MixinBufferBuilder")
    @ModifyExpressionValue(
            method = "fillExtendedData",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/irisshaders/iris/vertices/NormalHelper;computeTangent(FFFLnet/irisshaders/iris/vertices/views/TriView;)I",
                    remap = false
            ),
            remap = false,
            require = 0
    )
    private int retroiris$fallbackDegenerateQuadTangent(int tangent) {
        if (tangent != -1) {
            return tangent;
        }
        return DegenerateTangentHelper.recomputeBufferBuilderOrZero(this);
    }
}
