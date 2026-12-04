package cn.star.retroiris.mixin.iris.fixes;

import cn.star.retroiris.RetroIris;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.irisshaders.iris.shaderpack.IdMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Properties;
import java.util.function.BiConsumer;

@Mixin(IdMap.class)
public class IdMapEmptyEntryMixin {
    @WrapOperation(
            method = {"parseIdMap", "parseBlockMap", "parseRenderTypeMap", "parseDimensionMap"},
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/Properties;forEach(Ljava/util/function/BiConsumer;)V"
            ),
            remap = false
    )
    private static void retroiris$skipEmptyPropertyValues(Properties properties, BiConsumer<Object, Object> action, Operation<Void> original) {
        int[] skipped = {0};
        BiConsumer<Object, Object> filtered = (key, value) -> {
            if (value instanceof String str && str.strip().isEmpty()) {
                skipped[0]++;
                return;
            }
            action.accept(key, value);
        };
        original.call(properties, filtered);
        if (skipped[0] > 0) {
            RetroIris.LOGGER.debug("[RetroIris] Skipped {} empty IdMap property entries.", skipped[0]);
        }
    }
}
