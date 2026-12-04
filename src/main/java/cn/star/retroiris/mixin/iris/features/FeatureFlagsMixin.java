package cn.star.retroiris.mixin.iris.features;

import net.irisshaders.iris.features.FeatureFlags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FeatureFlags.class)
public class FeatureFlagsMixin {
    @Inject(method = "isInvalid", at = @At("HEAD"), cancellable = true, remap = false)
    private static void retroiris$allowCanDisableWeatherInvalidCheck(String flag, CallbackInfoReturnable<Boolean> cir) {
        if ("CAN_DISABLE_WEATHER".equalsIgnoreCase(flag)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "getValue", at = @At("HEAD"), cancellable = true, remap = false)
    private static void retroiris$resolveCanDisableWeatherValue(String value, CallbackInfoReturnable<FeatureFlags> cir) {
        if ("CAN_DISABLE_WEATHER".equalsIgnoreCase(value)) {
            cir.setReturnValue(FeatureFlags.UNKNOWN);
        }
    }
}
