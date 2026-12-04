package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.iris.realtime.RealtimeSettingsManager;
import com.google.common.collect.ImmutableMap;
import net.irisshaders.iris.shaderpack.option.BooleanOption;
import net.irisshaders.iris.shaderpack.option.OptionAnnotatedSource;
import net.irisshaders.iris.shaderpack.option.StringOption;
import net.irisshaders.iris.shaderpack.option.values.OptionValues;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(OptionAnnotatedSource.class)
public class RealtimeOptionAnnotatedSourceMixin {
    @Shadow(remap = false)
    @Final
    private ImmutableMap<Integer, BooleanOption> booleanOptions;

    @Shadow(remap = false)
    @Final
    private ImmutableMap<Integer, StringOption> stringOptions;

    @Inject(method = "edit", at = @At("HEAD"), cancellable = true, remap = false)
    private void retroiris$rewriteRealtimeOptionAsUniform(OptionValues values, int lineNumber, String line, CallbackInfoReturnable<String> cir) {
        if (!RealtimeSettingsManager.isActive()) {
            return;
        }
        BooleanOption boolOpt = this.booleanOptions.get(lineNumber);
        if (boolOpt != null && RealtimeSettingsManager.isRealtimeOption(boolOpt.getName())) {
            cir.setReturnValue(RealtimeSettingsManager.uniformDeclarationFor(boolOpt.getName()));
            return;
        }
        StringOption strOpt = this.stringOptions.get(lineNumber);
        if (strOpt != null && RealtimeSettingsManager.isRealtimeOption(strOpt.getName())) {
            cir.setReturnValue(RealtimeSettingsManager.uniformDeclarationFor(strOpt.getName()));
        }
    }
}
