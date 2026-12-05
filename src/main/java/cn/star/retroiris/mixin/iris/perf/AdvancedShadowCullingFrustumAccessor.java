package cn.star.retroiris.mixin.iris.perf;

import net.irisshaders.iris.shadows.frustum.BoxCuller;
import net.irisshaders.iris.shadows.frustum.advanced.AdvancedShadowCullingFrustum;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AdvancedShadowCullingFrustum.class)
public interface AdvancedShadowCullingFrustumAccessor {
    @Accessor(value = "planes", remap = false)
    Vector4f[] retroiris$getPlanes();

    @Accessor(value = "planeCount", remap = false)
    int retroiris$getPlaneCount();

    @Accessor(value = "boxCuller", remap = false)
    BoxCuller retroiris$getBoxCuller();
}
