package cn.star.retroiris.mixin.sodium.fixes;

import cn.star.retroiris.config.RetroIrisConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.jellysquid.mods.sodium.client.gl.arena.GlBufferArena;
import me.jellysquid.mods.sodium.client.gl.device.CommandList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GlBufferArena.class)
public abstract class GlBufferArenaCapacityMixin {
    @Shadow(remap = false)
    @Final
    private int stride;
    @Shadow(remap = false)
    private int capacity;
    @Shadow(remap = false)
    private int used;

    @WrapOperation(
            method = "ensureCapacity(Lme/jellysquid/mods/sodium/client/gl/device/CommandList;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/gl/arena/GlBufferArena;resize(Lme/jellysquid/mods/sodium/client/gl/device/CommandList;I)V"
            ),
            remap = false
    )
    private void retroiris$guardCapacityOverflow(
            GlBufferArena instance,
            CommandList commandList,
            int newCapacity,
            Operation<Void> original
    ) {
        if (!RetroIrisConfig.Sodium.GL_SYNC_AND_MEMORY_SAFETY_FIXES.get()) {
            original.call(instance, commandList, newCapacity);
            return;
        }

        int elementStride = Math.max(1, this.stride);
        int maxElements = Integer.MAX_VALUE / elementStride;
        int safeCapacity = newCapacity;
        if (safeCapacity < this.capacity || safeCapacity <= this.used) {
            // capacity + resizeIncrement 发生 int 溢出时钳制到安全上限，防止负容量异常
            safeCapacity = maxElements;
        } else if ((long) safeCapacity * elementStride > Integer.MAX_VALUE && this.used < maxElements) {
            safeCapacity = Math.max(this.used + 1, maxElements);
        }

        original.call(instance, commandList, safeCapacity);
    }
}
