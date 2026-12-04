package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.core.EntityIdBackports;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderDragonRenderer.class)
public class EntityIdDragonBeamMixin {
    @Inject(method = "renderCrystalBeams", at = @At("HEAD"))
    private static void retroiris$pushCrystalBeamEntityId(float dx, float dy, float dz, float partialTick, int tickCount, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci,
                                                          @Share("retroiris$prevBeamEntityId") LocalIntRef prevIdRef) {
        prevIdRef.set(EntityIdBackports.pushEntityId(EntityIdBackports.END_CRYSTAL_BEAM));
    }

    @Inject(method = "renderCrystalBeams", at = @At("RETURN"))
    private static void retroiris$popCrystalBeamEntityId(float dx, float dy, float dz, float partialTick, int tickCount, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci,
                                                         @Share("retroiris$prevBeamEntityId") LocalIntRef prevIdRef) {
        EntityIdBackports.popEntityId(prevIdRef.get());
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderType;lightning()Lnet/minecraft/client/renderer/RenderType;")
    )
    private void retroiris$pushDragonDeathRaysEntityId(EnderDragon entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci,
                                                       @Share("retroiris$prevDeathRaysEntityId") LocalIntRef prevIdRef) {
        prevIdRef.set(EntityIdBackports.pushEntityId(EntityIdBackports.DRAGON_DEATH_RAYS));
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            slice = @Slice(
                    from = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/RenderType;lightning()Lnet/minecraft/client/renderer/RenderType;")
            ),
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V", ordinal = 0, shift = At.Shift.AFTER)
    )
    private void retroiris$popDragonDeathRaysEntityId(EnderDragon entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci,
                                                      @Share("retroiris$prevDeathRaysEntityId") LocalIntRef prevIdRef) {
        EntityIdBackports.popEntityId(prevIdRef.get());
    }
}
