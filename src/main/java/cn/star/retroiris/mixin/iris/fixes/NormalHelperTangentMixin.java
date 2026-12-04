package cn.star.retroiris.mixin.iris.fixes;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.irisshaders.iris.vertices.NormalHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NormalHelper.class)
public class NormalHelperTangentMixin {
    @ModifyReturnValue(
            method = "computeTangent(FFFLnet/irisshaders/iris/vertices/views/TriView;)I",
            at = @At("RETURN"),
            remap = false
    )
    private static int retroiris$markDegenerateTangent(int original) {
        return (original & 0x00FFFFFF) == 0 ? -1 : original;
    }
}
