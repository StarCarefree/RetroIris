package cn.star.retroiris.mixin.iris.fixes;

import net.irisshaders.iris.Iris;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Files;
import java.nio.file.Path;

@Mixin(Iris.class)
public class IrisFolderPackCheckMixin {
    @Inject(
            method = "isValidShaderpack",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/nio/file/Files;walk(Ljava/nio/file/Path;[Ljava/nio/file/FileVisitOption;)Ljava/util/stream/Stream;",
                    ordinal = 0
            ),
            cancellable = true,
            remap = false
    )
    private static void retroiris$checkShadersDirDirectly(Path shaderpack, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(Files.isDirectory(shaderpack.resolve("shaders")));
    }
}
