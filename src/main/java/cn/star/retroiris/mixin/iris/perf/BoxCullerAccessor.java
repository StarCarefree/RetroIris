package cn.star.retroiris.mixin.iris.perf;

import net.irisshaders.iris.shadows.frustum.BoxCuller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BoxCuller.class)
public interface BoxCullerAccessor {
    @Accessor(value = "maxDistance", remap = false)
    double retroiris$getMaxDistance();
}
