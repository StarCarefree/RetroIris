package cn.star.retroiris.mixin.iris.fixes;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.platform.GlStateManager;
import net.irisshaders.iris.pipeline.CustomTextureManager;
import net.irisshaders.iris.texture.pbr.PBRAtlasTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.lwjgl.opengl.GL11C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CustomTextureManager.class)
public class CustomTextureManagerMipmapMixin {
    @ModifyExpressionValue(
            method = {"lambda$createCustomTexture$5", "lambda$createCustomTexture$6"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/texture/TextureManager;getTexture(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/texture/AbstractTexture;",
                    remap = true
            ),
            remap = false,
            require = 0
    )
    private static AbstractTexture retroiris$preserveAtlasMipmaps(AbstractTexture texture) {
        if (texture instanceof TextureAtlas || texture instanceof PBRAtlasTexture) {
            int prevActiveUnit = GlStateManager._getActiveTexture();
            int prevBinding = GlStateManager._getInteger(GL11C.GL_TEXTURE_BINDING_2D);

            boolean mipmap = Minecraft.getInstance().options.mipmapLevels().get() > 0;
            texture.setFilter(false, mipmap);

            GlStateManager._activeTexture(prevActiveUnit);
            GlStateManager._bindTexture(prevBinding);
        }
        return texture;
    }
}
