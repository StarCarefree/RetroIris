package cn.star.retroiris.mixin.iris.uniforms;

import cn.star.retroiris.iris.uniformcache.OculusFrameContextCache;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.irisshaders.iris.uniforms.CommonUniforms;
import org.joml.Vector2i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CommonUniforms.class)
public class CommonUniformsFrameCacheMixin {
    @Inject(method = "getRainStrength", at = @At("HEAD"), cancellable = true, remap = false)
    private static void retroiris$cacheRainStrength(CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(OculusFrameContextCache.rainStrength());
    }

    @Inject(method = "getEyeBrightness", at = @At("HEAD"), cancellable = true, remap = false)
    private static void retroiris$cacheEyeBrightness(CallbackInfoReturnable<Vector2i> cir) {
        cir.setReturnValue(OculusFrameContextCache.eyeBrightness());
    }

    @Inject(method = "getNightVision", at = @At("HEAD"), cancellable = true, remap = false)
    private static void retroiris$cacheNightVision(CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(OculusFrameContextCache.nightVision());
    }

    @Inject(method = "isEyeInWater", at = @At("HEAD"), cancellable = true, remap = false)
    private static void retroiris$cacheEyeInWater(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(OculusFrameContextCache.eyeInWater());
    }

    @Inject(method = "isOnGround", at = @At("HEAD"), cancellable = true, remap = false)
    private static void retroiris$cacheOnGround(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(OculusFrameContextCache.onGround());
    }

    @Inject(method = "isHurt", at = @At("HEAD"), cancellable = true, remap = false)
    private static void retroiris$cacheHurt(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(OculusFrameContextCache.hurt());
    }

    @Inject(method = "isInvisible", at = @At("HEAD"), cancellable = true, remap = false)
    private static void retroiris$cacheInvisible(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(OculusFrameContextCache.invisible());
    }

    @Inject(method = "isBurning", at = @At("HEAD"), cancellable = true, remap = false)
    private static void retroiris$cacheBurning(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(OculusFrameContextCache.burning());
    }

    @Inject(method = "isSneaking", at = @At("HEAD"), cancellable = true, remap = false)
    private static void retroiris$cacheSneaking(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(OculusFrameContextCache.sneaking());
    }

    @Inject(method = "isSprinting", at = @At("HEAD"), cancellable = true, remap = false)
    private static void retroiris$cacheSprinting(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(OculusFrameContextCache.sprinting());
    }

    @ModifyVariable(method = "generalCommonUniforms", at = @At("HEAD"), argsOnly = true, remap = false)
    private static UniformHolder retroiris$wrapGeneralUniformHolder(UniformHolder holder) {
        return OculusFrameContextCache.wrapGeneralUniformHolder(holder);
    }
}
