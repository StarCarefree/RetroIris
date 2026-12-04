package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.iris.realtime.RealtimeSettingsManager;
import net.irisshaders.iris.gui.element.widget.SliderElementWidget;
import net.irisshaders.iris.gui.element.widget.StringElementWidget;
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuStringOptionElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SliderElementWidget.class)
public abstract class RealtimeSliderWidgetMixin extends StringElementWidget {
    private RealtimeSliderWidgetMixin(OptionMenuStringOptionElement element) {
        super(element);
    }

    @Inject(
            method = "whileDragging",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/irisshaders/iris/gui/element/widget/SliderElementWidget;updateLabels()V",
                    shift = At.Shift.AFTER
            ),
            remap = false
    )
    private void retroiris$updateRealtimeWhileDragging(int mouseX, CallbackInfo ci) {
        String name = this.option.getName();
        if (RealtimeSettingsManager.isRealtimeOption(name)) {
            RealtimeSettingsManager.setPendingValue(name, this.getValue());
        }
    }
}
