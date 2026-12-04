package cn.star.retroiris.mixin.sodium.sort;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.sodium.sort.SortCameraContext;
import cn.star.retroiris.sodium.upload.IrisShadowStateBridge;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSectionManager;
import me.jellysquid.mods.sodium.client.render.viewport.Viewport;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderSectionManager.class, priority = 1100)
public abstract class RenderSectionManagerSortContextMixin {
    @Inject(
            method = "createTerrainRenderList(Lnet/minecraft/client/Camera;Lme/jellysquid/mods/sodium/client/render/viewport/Viewport;IZ)V",
            at = @At("HEAD"),
            remap = false
    )
    private void retroiris$pushSortCamera(Camera camera, Viewport viewport, int frame, boolean spectator, CallbackInfo ci) {
        if (CompatGuard.isIrisPresent() && IrisShadowStateBridge.isShadowPassActive()) {
            return;
        }
        SortCameraContext.pushCamera(camera);
    }

    @Inject(
            method = "createTerrainRenderList(Lnet/minecraft/client/Camera;Lme/jellysquid/mods/sodium/client/render/viewport/Viewport;IZ)V",
            at = @At("RETURN"),
            remap = false
    )
    private void retroiris$popSortCamera(Camera camera, Viewport viewport, int frame, boolean spectator, CallbackInfo ci) {
        if (CompatGuard.isIrisPresent() && IrisShadowStateBridge.isShadowPassActive()) {
            return;
        }
        SortCameraContext.popCamera();
    }
}
