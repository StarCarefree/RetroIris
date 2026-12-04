package cn.star.retroiris.mixin.iris.fixes;

import cn.star.retroiris.RetroIris;
import net.irisshaders.iris.compat.sodium.impl.options.SupportedGraphicsMode;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SupportedGraphicsMode.class)
public class SupportedGraphicsModeFabulousMixin {
    @Unique
    private static boolean retroiris$warnedFabulous;

    @Inject(method = "fromVanilla", at = @At("HEAD"), remap = false)
    private static void retroiris$downgradeFabulousWithWarning(GraphicsStatus vanilla, CallbackInfoReturnable<SupportedGraphicsMode> cir) {
        if (vanilla == GraphicsStatus.FABULOUS) {
            if (!retroiris$warnedFabulous) {
                retroiris$warnedFabulous = true;
                RetroIris.LOGGER.warn("[RetroIris] Fabulous graphics mode is incompatible with Oculus shaders; downgrading to Fancy.");
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.options != null && mc.options.graphicsMode().get() == GraphicsStatus.FABULOUS) {
                mc.options.graphicsMode().set(GraphicsStatus.FANCY);
            }
        }
    }
}
