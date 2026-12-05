package cn.star.retroiris.mixin.iris.perf;

import net.irisshaders.iris.shadows.frustum.BoxCuller;
import net.irisshaders.iris.shadows.frustum.advanced.ReversedAdvancedShadowCullingFrustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ReversedAdvancedShadowCullingFrustum.class)
public interface ReversedShadowFrustumAccessor {
    @Accessor(value = "distanceCuller", remap = false)
    BoxCuller retroiris$getDistanceCuller();
}
