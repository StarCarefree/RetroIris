package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.core.EntityIdBackports;
import com.mojang.blaze3d.vertex.PoseStack;
import net.irisshaders.iris.uniforms.CapturedRenderingState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
public class EntityIdRenderDispatcherMixin {
    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"
            )
    )
    private <E extends Entity> void retroiris$applyCurrentPlayerEntityId(E entity, double x, double y, double z, float rotationYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        if (entity != null && entity == Minecraft.getInstance().player) {
            int mapped = EntityIdBackports.resolveMappedId(EntityIdBackports.CURRENT_PLAYER);
            if (mapped != EntityIdBackports.NOT_OVERRIDDEN) {
                CapturedRenderingState.INSTANCE.setCurrentEntity(mapped);
            }
        }
    }
}
