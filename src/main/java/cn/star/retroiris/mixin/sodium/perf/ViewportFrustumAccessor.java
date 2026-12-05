package cn.star.retroiris.mixin.sodium.perf;

import me.jellysquid.mods.sodium.client.render.viewport.Viewport;
import me.jellysquid.mods.sodium.client.render.viewport.frustum.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Viewport.class)
public interface ViewportFrustumAccessor {
    @Accessor(value = "frustum", remap = false)
    Frustum retroiris$getFrustum();
}
