package cn.star.retroiris.mixin.sodium.fixes;

import cn.star.retroiris.config.RetroIrisConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.jellysquid.mods.sodium.client.gl.sync.GlFence;
import org.lwjgl.opengl.GL32C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GlFence.class)
public abstract class GlFenceSyncMixin {
    @WrapOperation(
            method = "sync(J)V",
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL32C;glWaitSync(JIJ)V"),
            remap = false
    )
    private void retroiris$useClientWaitSync(long sync, int flags, long timeout, Operation<Void> original) {
        if (!RetroIrisConfig.Sodium.GL_SYNC_AND_MEMORY_SAFETY_FIXES.get()) {
            original.call(sync, flags, timeout);
            return;
        }
        GL32C.glClientWaitSync(sync, GL32C.GL_SYNC_FLUSH_COMMANDS_BIT, timeout);
    }
}
