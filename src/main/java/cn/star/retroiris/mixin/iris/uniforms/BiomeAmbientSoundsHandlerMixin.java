package cn.star.retroiris.mixin.iris.uniforms;

import cn.star.retroiris.core.UniformBackports;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import net.minecraft.client.resources.sounds.BiomeAmbientSoundsHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BiomeAmbientSoundsHandler.class)
public class BiomeAmbientSoundsHandlerMixin implements UniformBackports.MoodTracker {
    @Shadow
    private float moodiness;

    @Unique
    private float retroiris$constantMood;

    @Inject(method = "tick", at = @At("HEAD"))
    private void retroiris$captureMoodBeforeTick(CallbackInfo ci,
                                                 @Share("retroiris$prevMood") LocalFloatRef prevMoodRef) {
        prevMoodRef.set(this.moodiness);
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void retroiris$updateConstantMood(CallbackInfo ci,
                                              @Share("retroiris$prevMood") LocalFloatRef prevMoodRef) {
        float prev = prevMoodRef.get();
        float curr = this.moodiness;
        // 原版在 moodiness >= 1.0 时播放音效并直接清零，此处将其钳位保持在 1.0
        if (curr == 0.0f && prev > 0.5f) {
            this.retroiris$constantMood = 1.0f;
            return;
        }
        float delta = curr - prev;
        this.retroiris$constantMood = Math.max(0.0f, Math.min(1.0f, this.retroiris$constantMood + delta));
    }

    @Override
    public float retroiris$getConstantMood() {
        return Math.max(this.retroiris$constantMood, this.moodiness);
    }
}
