package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.iris.realtime.RealtimeSettingsManager;
import net.irisshaders.iris.gui.element.widget.StringElementWidget;
import net.irisshaders.iris.shaderpack.option.StringOption;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StringElementWidget.class)
public abstract class RealtimeStringWidgetMixin {
    @Shadow(remap = false)
    @Final
    protected StringOption option;

    @Shadow(remap = false)
    public abstract String getValue();

    @Inject(method = "queue", at = @At("HEAD"), cancellable = true, remap = false)
    private void retroiris$queueRealtimeString(CallbackInfo ci) {
        String name = this.option.getName();
        if (RealtimeSettingsManager.isRealtimeOption(name)) {
            RealtimeSettingsManager.setPendingValue(name, this.getValue());
            ci.cancel();
        }
    }
}
