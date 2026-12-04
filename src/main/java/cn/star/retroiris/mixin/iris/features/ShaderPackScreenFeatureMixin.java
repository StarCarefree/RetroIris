package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.core.steganography.ScreenshotSettingsCodec;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.gui.NavigationController;
import net.irisshaders.iris.gui.screen.ShaderPackScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

@Mixin(ShaderPackScreen.class)
public abstract class ShaderPackScreenFeatureMixin {
    @Shadow(remap = false)
    private boolean guiHidden;

    @Shadow(remap = false)
    private NavigationController navigation;

    @Shadow(remap = false)
    private Component notificationDialog;

    @Shadow(remap = false)
    private int notificationDialogTimer;

    @Shadow(remap = false)
    public abstract void importPackOptions(Path path);

    @Shadow
    protected abstract void init();

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void retroiris$toggleHideGuiOnF1(int keyCode, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        if (!RetroIrisConfig.Features.HIDE_GUI_KEYBIND.get()) {
            return;
        }
        if (keyCode == GLFW.GLFW_KEY_F1 && Minecraft.getInstance().level != null) {
            this.guiHidden = !this.guiHidden;
            this.init();
            cir.setReturnValue(true);
        }
    }

    @ModifyConstant(method = "isDisplayingComment", constant = @Constant(intValue = 20), remap = false)
    private int retroiris$shorterHoverDelay(int original) {
        return RetroIrisConfig.Features.SHORTER_HOVER_TIME.get() ? Math.min(original, 10) : original;
    }

    @Inject(method = "onPackListFilesDrop", at = @At("HEAD"), cancellable = true, remap = false)
    private void retroiris$handleSettingsDropInPackList(List<Path> paths, CallbackInfo ci) {
        if (paths == null || paths.size() != 1 || CompatGuard.isEuphoriaPatcher110Plus()) {
            return;
        }
        Path file = paths.get(0);
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        boolean acceptTxt = name.endsWith(".txt") && RetroIrisConfig.Features.DROP_SETTINGS_IN_SELECTION_SCREEN.get();
        boolean acceptPng = name.endsWith(".png") && RetroIrisConfig.Features.SHADER_SETTINGS_IN_SCREENSHOTS.get();
        if (acceptTxt || acceptPng) {
            this.importPackOptions(file);
            ci.cancel();
        }
    }

    @Inject(method = "importPackOptions", at = @At("HEAD"), cancellable = true, remap = false)
    private void retroiris$importSettingsFromPng(Path settingFile, CallbackInfo ci) {
        if (settingFile == null || CompatGuard.isEuphoriaPatcher110Plus()
                || !RetroIrisConfig.Features.SHADER_SETTINGS_IN_SCREENSHOTS.get()) {
            return;
        }
        String fileName = settingFile.getFileName().toString();
        if (!fileName.toLowerCase(Locale.ROOT).endsWith(".png")) {
            return;
        }
        Properties decoded = ScreenshotSettingsCodec.decodeFromPng(settingFile);
        if (decoded != null && !decoded.isEmpty()) {
            Iris.queueShaderPackOptionsFromProperties(decoded);
            this.notificationDialog = Component.translatable("options.iris.shaderPackOptions.importedSettings", fileName)
                    .withStyle(ChatFormatting.ITALIC, ChatFormatting.YELLOW);
            this.notificationDialogTimer = 100;
            if (this.navigation != null) {
                this.navigation.refresh();
            }
        } else {
            this.notificationDialog = Component.translatable("options.iris.shaderPackOptions.failedImport", fileName)
                    .withStyle(ChatFormatting.ITALIC, ChatFormatting.RED);
            this.notificationDialogTimer = 100;
        }
        ci.cancel();
    }
}
