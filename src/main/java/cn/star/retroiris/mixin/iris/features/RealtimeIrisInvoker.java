package cn.star.retroiris.mixin.iris.features;

import net.irisshaders.iris.Iris;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.nio.file.Path;
import java.util.Properties;

@Mixin(Iris.class)
public interface RealtimeIrisInvoker {
    @Invoker(value = "tryUpdateConfigPropertiesFile", remap = false)
    static void retroiris$tryUpdateConfigPropertiesFile(Path path, Properties properties) {
        throw new AssertionError();
    }
}
