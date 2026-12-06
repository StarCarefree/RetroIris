package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.iris.perf.RenderPassOptState;
import cn.star.retroiris.sodium.upload.IrisShadowStateBridge;
import com.mojang.blaze3d.systems.RenderSystem;
import me.jellysquid.mods.sodium.client.gl.device.CommandList;
import me.jellysquid.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import me.jellysquid.mods.sodium.client.render.chunk.DefaultChunkRenderer;
import me.jellysquid.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable;
import me.jellysquid.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import me.jellysquid.mods.sodium.client.render.viewport.CameraTransform;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DefaultChunkRenderer.class, priority = 1100)
public abstract class DefaultChunkRendererCutoutAndShadowMixin {
    @Unique
    private boolean retroiris$shadowTranslucentCulled;

    @Inject(
            method = "render(Lme/jellysquid/mods/sodium/client/render/chunk/ChunkRenderMatrices;Lme/jellysquid/mods/sodium/client/gl/device/CommandList;Lme/jellysquid/mods/sodium/client/render/chunk/lists/ChunkRenderListIterable;Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Lme/jellysquid/mods/sodium/client/render/viewport/CameraTransform;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/render/chunk/ShaderChunkRenderer;begin(Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;)V",
                    shift = At.Shift.AFTER
            ),
            remap = false
    )
    private void retroiris$applyPassGlState(
            ChunkRenderMatrices matrices,
            CommandList commandList,
            ChunkRenderListIterable renderLists,
            TerrainRenderPass pass,
            CameraTransform camera,
            CallbackInfo ci
    ) {
        RenderPassOptState.PrepassPhase phase = RenderPassOptState.getPrepassPhase();
        if (phase == RenderPassOptState.PrepassPhase.DEPTH_PREPASS) {
            RenderSystem.colorMask(false, false, false, false);
            RenderSystem.depthMask(true);
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
        } else if (phase == RenderPassOptState.PrepassPhase.MAIN_EQUAL) {
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(false);
            RenderSystem.depthFunc(GL11.GL_EQUAL);
        } else if (RetroIrisConfig.IrisPerf.SHADOW_TRANSLUCENT_BACKFACE_CULL.get()
                && CompatGuard.isIrisPresent()
                && IrisShadowStateBridge.isShadowPassActive()
                && pass.isReverseOrder()
                && RenderPassOptState.isAllowShadowTranslucentCull()) {
            // MixinShaderChunkRenderer.iris$begin 会在开始时关闭面剔除；此处仅针对正交阴影水体开启硬件背面剔除，零额外几何开销砍半双面光栅化
            RenderSystem.enableCull();
            this.retroiris$shadowTranslucentCulled = true;
        }
    }

    @Inject(
            method = "render(Lme/jellysquid/mods/sodium/client/render/chunk/ChunkRenderMatrices;Lme/jellysquid/mods/sodium/client/gl/device/CommandList;Lme/jellysquid/mods/sodium/client/render/chunk/lists/ChunkRenderListIterable;Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Lme/jellysquid/mods/sodium/client/render/viewport/CameraTransform;)V",
            at = @At("RETURN"),
            remap = false
    )
    private void retroiris$restorePassGlState(
            ChunkRenderMatrices matrices,
            CommandList commandList,
            ChunkRenderListIterable renderLists,
            TerrainRenderPass pass,
            CameraTransform camera,
            CallbackInfo ci
    ) {
        if (this.retroiris$shadowTranslucentCulled) {
            this.retroiris$shadowTranslucentCulled = false;
            RenderSystem.disableCull();
        }
    }
}
