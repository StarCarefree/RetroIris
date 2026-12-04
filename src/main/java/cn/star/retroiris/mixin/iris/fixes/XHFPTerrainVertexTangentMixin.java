package cn.star.retroiris.mixin.iris.fixes;

import cn.star.retroiris.iris.fixes.DegenerateTangentHelper;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.irisshaders.iris.compat.sodium.impl.vertex_format.terrain_xhfp.QuadViewTerrain;
import net.irisshaders.iris.compat.sodium.impl.vertex_format.terrain_xhfp.XHFPTerrainVertex;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(XHFPTerrainVertex.class)
public abstract class XHFPTerrainVertexTangentMixin {
    @Shadow(remap = false)
    @Final
    private QuadViewTerrain.QuadViewTerrainUnsafe quad;

    @Shadow(remap = false)
    @Final
    private Vector3f normal;

    @ModifyExpressionValue(
            method = "write",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/irisshaders/iris/vertices/NormalHelper;computeTangent(FFFLnet/irisshaders/iris/vertices/views/TriView;)I",
                    remap = false
            ),
            remap = false
    )
    private int retroiris$fallbackDegenerateQuadTangent(int tangent) {
        if (tangent != -1) {
            return tangent;
        }
        return DegenerateTangentHelper.recomputeShiftedOrZero(this.normal.x, this.normal.y, this.normal.z, this.quad);
    }
}
