package cn.star.retroiris.mixin.sodium.perf;

import me.jellysquid.mods.sodium.client.render.chunk.RenderSection;
import me.jellysquid.mods.sodium.client.render.chunk.occlusion.OcclusionCuller;
import me.jellysquid.mods.sodium.client.render.viewport.CameraTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(OcclusionCuller.class)
public interface OcclusionCullerInvoker {
    @Invoker(value = "isWithinRenderDistance", remap = false)
    static boolean retroiris$isWithinRenderDistance(CameraTransform camera, RenderSection section, float maxDistance) {
        throw new AssertionError();
    }
}
