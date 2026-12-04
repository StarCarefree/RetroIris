package cn.star.retroiris.mixin.sodium.fixes;

import cn.star.retroiris.config.RetroIrisConfig;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.PriorityQueue;
import me.jellysquid.mods.sodium.client.gl.arena.staging.MappedStagingBuffer;
import me.jellysquid.mods.sodium.client.gl.device.CommandList;
import me.jellysquid.mods.sodium.client.gl.sync.GlFence;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;

@Mixin(MappedStagingBuffer.class)
public abstract class MappedStagingBufferDeleteMixin {
    @Unique
    private static final Logger retroiris$LOGGER = LogUtils.getLogger();
    @Unique
    private static MethodHandle retroiris$FENCE_GETTER;
    @Unique
    private static boolean retroiris$FENCE_LOOKUP_FAILED;

    @Shadow(remap = false)
    @Final
    private PriorityQueue<?> fencedRegions;

    @Inject(method = "delete(Lme/jellysquid/mods/sodium/client/gl/device/CommandList;)V", at = @At("HEAD"), remap = false)
    private void retroiris$deleteRemainingFences(CommandList commandList, CallbackInfo ci) {
        if (!RetroIrisConfig.Sodium.GL_SYNC_AND_MEMORY_SAFETY_FIXES.get() || this.fencedRegions.isEmpty()) {
            return;
        }
        MethodHandle getter = retroiris$getFenceGetter();
        if (getter == null) {
            return;
        }
        while (!this.fencedRegions.isEmpty()) {
            Object region = this.fencedRegions.dequeue();
            try {
                GlFence fence = (GlFence) getter.invoke(region);
                if (fence != null) {
                    fence.delete();
                }
            } catch (Throwable t) {
                retroiris$FENCE_LOOKUP_FAILED = true;
                retroiris$LOGGER.warn("[RetroIris] Failed to delete fenced staging region fence: {}", t.getMessage());
                break;
            }
        }
        this.fencedRegions.clear();
    }

    @Unique
    private static MethodHandle retroiris$getFenceGetter() {
        if (retroiris$FENCE_GETTER != null) {
            return retroiris$FENCE_GETTER;
        }
        if (retroiris$FENCE_LOOKUP_FAILED) {
            return null;
        }
        try {
            Class<?> regionClass = Class.forName(
                    "me.jellysquid.mods.sodium.client.gl.arena.staging.MappedStagingBuffer$FencedMemoryRegion"
            );
            Method method = regionClass.getDeclaredMethod("fence");
            method.setAccessible(true);
            retroiris$FENCE_GETTER = MethodHandles.lookup().unreflect(method);
            return retroiris$FENCE_GETTER;
        } catch (Throwable t) {
            retroiris$FENCE_LOOKUP_FAILED = true;
            retroiris$LOGGER.warn("[RetroIris] Failed to resolve FencedMemoryRegion.fence(), skipping fence cleanup: {}", t.getMessage());
            return null;
        }
    }
}
