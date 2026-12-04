package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.iris.realtime.RealtimeSettingsManager;
import net.irisshaders.iris.gui.element.widget.BooleanElementWidget;
import net.irisshaders.iris.shaderpack.option.BooleanOption;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BooleanElementWidget.class)
public abstract class RealtimeBooleanWidgetMixin {
    @Shadow(remap = false)
    @Final
    private BooleanOption option;

    @Shadow(remap = false)
    public abstract String getValue();

    @Inject(method = "queue", at = @At("HEAD"), cancellable = true, remap = false)
    private void retroiris$queueRealtimeBoolean(CallbackInfo ci) {
        String name = this.option.getName();
        if (RealtimeSettingsManager.isRealtimeOption(name)) {
            RealtimeSettingsManager.setPendingValue(name, this.getValue());
            ci.cancel();
        }
    }
}
