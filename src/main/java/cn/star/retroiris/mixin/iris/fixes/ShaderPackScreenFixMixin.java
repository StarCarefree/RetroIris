package cn.star.retroiris.mixin.iris.fixes;

import net.irisshaders.iris.gui.NavigationController;
import net.irisshaders.iris.gui.screen.ShaderPackScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShaderPackScreen.class)
public class ShaderPackScreenFixMixin {
    @Shadow(remap = false)
    private NavigationController navigation;

    @Unique
    private NavigationController retroiris$savedNavigation;

    @Inject(method = "refreshForChangedPack", at = @At("HEAD"), remap = false)
    private void retroiris$saveNavigation(CallbackInfo ci) {
        this.retroiris$savedNavigation = this.navigation;
    }

    @Inject(method = "refreshForChangedPack", at = @At("TAIL"), remap = false)
    private void retroiris$restoreNavigation(CallbackInfo ci) {
        if (this.navigation != null && this.retroiris$savedNavigation != null) {
            this.navigation = this.retroiris$savedNavigation;
        }
        this.retroiris$savedNavigation = null;
    }

    @Inject(
            method = "applyChanges",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/irisshaders/iris/Iris;clearShaderPackOptionQueue()V",
                    remap = false
            ),
            remap = false
    )
    private void retroiris$resetNavigationOnPackSwitch(CallbackInfo ci) {
        this.navigation = null;
        this.retroiris$savedNavigation = null;
    }
}
