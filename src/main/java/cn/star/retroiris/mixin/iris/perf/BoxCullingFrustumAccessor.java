package cn.star.retroiris.mixin.iris.perf;

import net.irisshaders.iris.shadows.frustum.BoxCuller;
import net.irisshaders.iris.shadows.frustum.fallback.BoxCullingFrustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BoxCullingFrustum.class)
public interface BoxCullingFrustumAccessor {
    @Accessor(value = "boxCuller", remap = false)
    BoxCuller retroiris$getBoxCuller();
}
