package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.iris.perf.RenderPassOptState;
import cn.star.retroiris.sodium.upload.IrisShadowStateBridge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import me.jellysquid.mods.sodium.client.gl.device.CommandList;
import me.jellysquid.mods.sodium.client.render.chunk.ChunkRenderMatrices;
import me.jellysquid.mods.sodium.client.render.chunk.ChunkRenderer;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSectionManager;
import me.jellysquid.mods.sodium.client.render.chunk.lists.ChunkRenderListIterable;
import me.jellysquid.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import me.jellysquid.mods.sodium.client.render.viewport.CameraTransform;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RenderSectionManager.class)
public abstract class RenderSectionManagerCutoutPrepassMixin {
    @WrapOperation(
            method = "renderLayer(Lme/jellysquid/mods/sodium/client/render/chunk/ChunkRenderMatrices;Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;DDD)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/render/chunk/ChunkRenderer;render(Lme/jellysquid/mods/sodium/client/render/chunk/ChunkRenderMatrices;Lme/jellysquid/mods/sodium/client/gl/device/CommandList;Lme/jellysquid/mods/sodium/client/render/chunk/lists/ChunkRenderListIterable;Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Lme/jellysquid/mods/sodium/client/render/viewport/CameraTransform;)V"
            ),
            remap = false
    )
    private void retroiris$renderCutoutWithZPrepass(
            ChunkRenderer instance,
            ChunkRenderMatrices matrices,
            CommandList commandList,
            ChunkRenderListIterable renderLists,
            TerrainRenderPass pass,
            CameraTransform camera,
            Operation<Void> original
    ) {
        if (!CompatGuard.isIrisPresent()
                || IrisShadowStateBridge.isShadowPassActive()
                || pass.isReverseOrder()
                || RenderPassOptState.getPrepassPhase() != RenderPassOptState.PrepassPhase.NONE) {
            original.call(instance, matrices, commandList, renderLists, pass, camera);
            return;
        }

        boolean usePrepass = pass.supportsFragmentDiscard()
                ? (RetroIrisConfig.IrisPerf.CUTOUT_DEPTH_PREPASS.get() && RenderPassOptState.getAvailablePrepass() != null)
                : (RetroIrisConfig.IrisPerf.SOLID_DEPTH_PREPASS.get() && RenderPassOptState.getAvailableSolidPrepass() != null);
        if (!usePrepass) {
            original.call(instance, matrices, commandList, renderLists, pass, camera);
            return;
        }

        try {
            RenderPassOptState.setPrepassPhase(RenderPassOptState.PrepassPhase.DEPTH_PREPASS);
            original.call(instance, matrices, commandList, renderLists, pass, camera);
            RenderPassOptState.setPrepassPhase(RenderPassOptState.PrepassPhase.MAIN_EQUAL);
            original.call(instance, matrices, commandList, renderLists, pass, camera);
        } finally {
            RenderPassOptState.resetPrepass();
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(true);
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
        }
    }
}
