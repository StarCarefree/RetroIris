package cn.star.retroiris.mixin.iris.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.iris.perf.RenderPassOptState;
import cn.star.retroiris.iris.perf.ShadowEntityCuller;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.irisshaders.iris.mixin.LevelRendererAccessor;
import net.irisshaders.iris.shadows.ShadowRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShadowRenderer.class)
public abstract class ShadowRendererEntityCullMixin {
    @Shadow(remap = false)
    private boolean packHasVoxelization;

    @Shadow(remap = false)
    @Final
    private float halfPlaneLength;

    @Shadow(remap = false)
    @Final
    private int resolution;

    @Shadow(remap = false)
    @Final
    private Float fov;

    @Unique
    private final BlockPos.MutableBlockPos retroiris$skyLightProbePos = new BlockPos.MutableBlockPos();

    @Inject(
            method = "renderShadows(Lnet/irisshaders/iris/mixin/LevelRendererAccessor;Lnet/minecraft/client/Camera;)V",
            at = @At("HEAD"),
            remap = false
    )
    private void retroiris$beginShadowEntityPass(LevelRendererAccessor levelRenderer, Camera playerCamera, CallbackInfo ci) {
        RenderPassOptState.setSkipShadowGlint(
                RetroIrisConfig.IrisPerf.SHADOW_SKIP_GLINT.get() && !this.packHasVoxelization
        );
    }

    @Inject(
            method = "renderShadows(Lnet/irisshaders/iris/mixin/LevelRendererAccessor;Lnet/minecraft/client/Camera;)V",
            at = @At("RETURN"),
            remap = false
    )
    private void retroiris$endShadowEntityPass(LevelRendererAccessor levelRenderer, Camera playerCamera, CallbackInfo ci) {
        RenderPassOptState.setSkipShadowGlint(false);
    }

    @WrapOperation(
            method = "renderEntities(Lnet/irisshaders/iris/mixin/LevelRendererAccessor;Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lcom/mojang/blaze3d/vertex/PoseStack;FLnet/minecraft/client/renderer/culling/Frustum;DDD)I",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z",
                    remap = true
            ),
            remap = false
    )
    private boolean retroiris$cullShadowEntity(
            EntityRenderDispatcher dispatcher,
            Entity entity,
            Frustum frustum,
            double camX,
            double camY,
            double camZ,
            Operation<Boolean> original
    ) {
        if (!original.call(dispatcher, entity, frustum, camX, camY, camZ)) {
            return false;
        }
        if (!ShadowEntityCuller.isEntityCullingEnabled()) {
            return true;
        }
        return !ShadowEntityCuller.shouldCullShadowEntity(
                entity,
                Minecraft.getInstance().level,
                camX,
                camY,
                camZ,
                this.packHasVoxelization,
                this.fov == null,
                this.halfPlaneLength,
                this.resolution,
                this.retroiris$skyLightProbePos
        );
    }
}
