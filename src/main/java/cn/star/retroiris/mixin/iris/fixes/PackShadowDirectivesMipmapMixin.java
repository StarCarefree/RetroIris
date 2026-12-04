package cn.star.retroiris.mixin.iris.fixes;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.irisshaders.iris.shaderpack.properties.PackShadowDirectives;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PackShadowDirectives.class)
public class PackShadowDirectivesMipmapMixin {
    @WrapOperation(
            method = {"acceptColorMipmapSettings", "acceptColorFilteringSettings"},
            at = @At(
                    value = "INVOKE",
                    target = "Lit/unimi/dsi/fastutil/ints/Int2ObjectMap;size()I"
            ),
            remap = false
    )
    private static int retroiris$useMaxShadowColorBuffers(Int2ObjectMap<?> instance, Operation<Integer> original) {
        return PackShadowDirectives.MAX_SHADOW_COLOR_BUFFERS_IRIS;
    }
}
