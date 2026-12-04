package cn.star.retroiris.mixin.sodium.fixes;

import cn.star.retroiris.config.RetroIrisConfig;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.jellysquid.mods.sodium.client.render.texture.SpriteUtil;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpriteCoordinateExpander.class)
public abstract class SpriteCoordinateExpanderMixin {
    @Inject(
            method = "<init>(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V",
            at = @At("RETURN")
    )
    private void retroiris$markWrappedSpriteActive(VertexConsumer delegate, TextureAtlasSprite sprite, CallbackInfo ci) {
        if (RetroIrisConfig.Sodium.GL_SYNC_AND_MEMORY_SAFETY_FIXES.get()) {
            SpriteUtil.markSpriteActive(sprite);
        }
    }
}
