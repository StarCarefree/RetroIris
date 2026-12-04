package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.iris.realtime.RealtimeSettingsManager;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.gui.element.ShaderPackSelectionList;
import net.irisshaders.iris.gui.screen.ShaderPackScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShaderPackScreen.class)
public class RealtimeShaderPackScreenMixin {
    @Shadow(remap = false)
    private ShaderPackSelectionList shaderPackList;

    @Inject(method = "applyChanges", at = @At("HEAD"), remap = false)
    private void retroiris$commitOrFlushRealtimeChanges(CallbackInfo ci) {
        if (!RealtimeSettingsManager.hasPendingChanges()) {
            return;
        }
        ShaderPackSelectionList.BaseEntry selected = this.shaderPackList != null ? this.shaderPackList.getSelected() : null;
        boolean samePack = selected instanceof ShaderPackSelectionList.ShaderPackEntry entry
                && entry.getPackName().equals(Iris.getCurrentPackName());
        if (!samePack || Iris.shouldResetShaderPackOptionsOnNextReload()) {
            RealtimeSettingsManager.revertPending();
            return;
        }
        if (Iris.getShaderPackOptionQueue().isEmpty()) {
            RealtimeSettingsManager.commitPending();
        } else {
            RealtimeSettingsManager.flushPendingToQueue();
        }
    }

    @Inject(method = "discardChanges", at = @At("HEAD"), remap = false)
    private void retroiris$revertRealtimeChangesOnDiscard(CallbackInfo ci) {
        RealtimeSettingsManager.revertPending();
    }
}
