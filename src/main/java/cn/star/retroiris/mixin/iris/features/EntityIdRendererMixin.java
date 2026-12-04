package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.core.EntityIdBackports;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public class EntityIdRendererMixin {
    @Inject(method = "renderNameTag", at = @At("HEAD"))
    private void retroiris$pushNameTagEntityId(Entity entity, Component displayName, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci,
                                               @Share("retroiris$prevNameTagEntityId") LocalIntRef prevIdRef) {
        prevIdRef.set(EntityIdBackports.pushEntityId(EntityIdBackports.NAME_TAG));
    }

    @Inject(method = "renderNameTag", at = @At("RETURN"))
    private void retroiris$popNameTagEntityId(Entity entity, Component displayName, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci,
                                              @Share("retroiris$prevNameTagEntityId") LocalIntRef prevIdRef) {
        EntityIdBackports.popEntityId(prevIdRef.get());
    }
}
