package cn.star.retroiris.mixin.sodium.upload;

import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.sodium.metrics.FrameTimeStatistics;
import cn.star.retroiris.sodium.upload.Sodium08UploadBudget;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftFrameTickMixin {
    @Shadow
    private long frameTimeNs;

    @Inject(method = "runTick(Z)V", at = @At("HEAD"))
    private void retroiris$beginFrameUploadBudget(boolean advanceGameTime, CallbackInfo ci) {
        if (RetroIrisConfig.Sodium.UPLOAD_BUDGET_ESTIMATION.get()) {
            Sodium08UploadBudget.INSTANCE.beginFrame();
        }
    }

    @Inject(method = "runTick(Z)V", at = @At("RETURN"))
    private void retroiris$captureFrameDuration(boolean advanceGameTime, CallbackInfo ci) {
        if (RetroIrisConfig.Sodium.FRAME_TIME_STATISTICS.get()) {
            FrameTimeStatistics.INSTANCE.logSample(this.frameTimeNs);
        }
    }
}
