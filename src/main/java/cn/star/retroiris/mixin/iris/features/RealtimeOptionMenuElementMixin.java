package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.iris.realtime.RealtimeSettingsManager;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuOptionElement;
import net.irisshaders.iris.shaderpack.option.values.MutableOptionValues;
import net.irisshaders.iris.shaderpack.option.values.OptionValues;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(OptionMenuOptionElement.class)
public class RealtimeOptionMenuElementMixin {
    @ModifyReturnValue(method = "getPendingOptionValues", at = @At("RETURN"), remap = false)
    private OptionValues retroiris$mergeRealtimePendingValues(OptionValues original) {
        if (RealtimeSettingsManager.hasPendingChanges() && original instanceof MutableOptionValues mutable) {
            mutable.addAll(RealtimeSettingsManager.getPendingValues());
        }
        return original;
    }
}
