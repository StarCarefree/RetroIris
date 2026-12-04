package cn.star.retroiris.mixin.iris.perf;

import com.google.common.collect.ImmutableList;
import net.irisshaders.iris.shaderpack.include.AbsolutePackPath;
import net.irisshaders.iris.shaderpack.include.IncludeProcessor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.Map;

@Mixin(IncludeProcessor.class)
public class IncludeProcessorThreadSafeMixin {
    @Shadow(remap = false)
    @Final
    @Mutable
    private Map<AbsolutePackPath, ImmutableList<String>> cache;

    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void retroiris$synchronizeIncludeCache(CallbackInfo ci) {
        // 允许 ProgramSet 并行读取并预处理多个着色器，避免非线程安全 HashMap 并发写入破坏
        this.cache = Collections.synchronizedMap(this.cache);
    }
}
