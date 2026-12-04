package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.core.steganography.ScreenshotSettingsCodec;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Screenshot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Screenshot.class)
public class ScreenshotSettingsMixin {
    @WrapOperation(
            method = "_grab",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/Screenshot;takeScreenshot(Lcom/mojang/blaze3d/pipeline/RenderTarget;)Lcom/mojang/blaze3d/platform/NativeImage;"
            )
    )
    private static NativeImage retroiris$embedShaderSettingsInScreenshot(RenderTarget buffer, Operation<NativeImage> original) {
        NativeImage image = original.call(buffer);
        if (RetroIrisConfig.Features.SHADER_SETTINGS_IN_SCREENSHOTS.get() && !CompatGuard.isEuphoriaPatcher110Plus()) {
            ScreenshotSettingsCodec.encodeActiveSettings(image);
        }
        return image;
    }
}
