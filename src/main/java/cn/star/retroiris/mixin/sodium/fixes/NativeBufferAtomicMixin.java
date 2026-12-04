package cn.star.retroiris.mixin.sodium.fixes;

import cn.star.retroiris.config.RetroIrisConfig;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.logging.LogUtils;
import me.jellysquid.mods.sodium.client.util.NativeBuffer;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicLong;

@Mixin(NativeBuffer.class)
public abstract class NativeBufferAtomicMixin {
    @Unique
    private static final Logger retroiris$LOGGER = LogUtils.getLogger();
    @Unique
    private static final AtomicLong retroiris$ALLOCATED = new AtomicLong();
    @Unique
    private static MethodHandle retroiris$LENGTH_GETTER;
    @Unique
    private static boolean retroiris$LENGTH_LOOKUP_FAILED;

    @Inject(
            method = "allocate(I)Lme/jellysquid/mods/sodium/client/util/NativeBuffer$BufferReference;",
            at = @At("RETURN"),
            remap = false
    )
    private static void retroiris$recordAllocate(int size, CallbackInfoReturnable<?> cir) {
        retroiris$ALLOCATED.addAndGet(size);
    }

    @Inject(
            method = "deallocate(Lme/jellysquid/mods/sodium/client/util/NativeBuffer$BufferReference;)V",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/system/MemoryUtil;nmemFree(J)V"),
            remap = false
    )
    private static void retroiris$recordDeallocate(@Coerce Object ref, CallbackInfo ci) {
        MethodHandle getter = retroiris$getLengthGetter(ref);
        if (getter == null) {
            return;
        }
        try {
            int length = (int) getter.invoke(ref);
            retroiris$ALLOCATED.addAndGet(-length);
        } catch (Throwable t) {
            retroiris$LENGTH_LOOKUP_FAILED = true;
            retroiris$LOGGER.warn("[RetroIris] Failed to read NativeBuffer$BufferReference.length: {}", t.getMessage());
        }
    }

    @ModifyReturnValue(method = "getTotalAllocated()J", at = @At("RETURN"), remap = false)
    private static long retroiris$getAtomicTotalAllocated(long original) {
        if (!RetroIrisConfig.Sodium.GL_SYNC_AND_MEMORY_SAFETY_FIXES.get() || retroiris$LENGTH_LOOKUP_FAILED) {
            return original;
        }
        return retroiris$ALLOCATED.get();
    }

    @Unique
    private static MethodHandle retroiris$getLengthGetter(Object ref) {
        if (retroiris$LENGTH_GETTER != null) {
            return retroiris$LENGTH_GETTER;
        }
        if (retroiris$LENGTH_LOOKUP_FAILED || ref == null) {
            return null;
        }
        try {
            Field field = ref.getClass().getDeclaredField("length");
            field.setAccessible(true);
            retroiris$LENGTH_GETTER = MethodHandles.lookup().unreflectGetter(field);
            return retroiris$LENGTH_GETTER;
        } catch (Throwable t) {
            retroiris$LENGTH_LOOKUP_FAILED = true;
            retroiris$LOGGER.warn("[RetroIris] Failed to resolve NativeBuffer$BufferReference.length: {}", t.getMessage());
            return null;
        }
    }
}
