package cn.star.retroiris.mixin.iris.perf;

import net.irisshaders.iris.helpers.Tri;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Objects;

@Mixin(Tri.class)
public class TriEqualsPerfMixin<X, Y, Z> {
    @Shadow(remap = false)
    @Final
    private X first;

    @Shadow(remap = false)
    @Final
    private Y second;

    @Shadow(remap = false)
    @Final
    private Z third;

    @Inject(method = "equals", at = @At("HEAD"), cancellable = true, remap = false)
    private void retroiris$valueEquals(Object obj, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this == obj) {
            cir.setReturnValue(true);
            return;
        }
        if (!(obj instanceof Tri<?, ?, ?> other)) {
            cir.setReturnValue(false);
            return;
        }
        cir.setReturnValue(
                Objects.equals(this.first, other.first())
                        && Objects.equals(this.second, other.second())
                        && Objects.equals(this.third, other.third())
        );
    }
}
