package cn.star.retroiris.mixin.iris.fixes;

import net.minecraft.client.renderer.RenderStateShard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderStateShard.class)
public interface RenderStateShardDepthAccessor {
    @Accessor("NO_DEPTH_TEST")
    static RenderStateShard.DepthTestStateShard retroiris$getNoDepthTest() {
        throw new AssertionError();
    }
}
