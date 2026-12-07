package cn.star.retroiris.iris.perf;

import cn.star.retroiris.config.CompatGuard;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

public class NoOpVertexConsumer implements VertexConsumer {
    public static final NoOpVertexConsumer INSTANCE = new NoOpVertexConsumer();

    protected NoOpVertexConsumer() {
    }

    public static VertexConsumer get() {
        if (CompatGuard.isSodiumPresent()) {
            try {
                return SodiumNoOpVertexConsumer.INSTANCE;
            } catch (LinkageError ignored) {
                return INSTANCE;
            }
        }
        return INSTANCE;
    }

    @Override
    public VertexConsumer vertex(double x, double y, double z) {
        return this;
    }

    @Override
    public VertexConsumer color(int red, int green, int blue, int alpha) {
        return this;
    }

    @Override
    public VertexConsumer uv(float u, float v) {
        return this;
    }

    @Override
    public VertexConsumer overlayCoords(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer uv2(int u, int v) {
        return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z) {
        return this;
    }

    @Override
    public void endVertex() {
    }

    @Override
    public void vertex(float x, float y, float z, float red, float green, float blue, float alpha,
                       float texU, float texV, int overlayUV, int lightmapUV,
                       float normalX, float normalY, float normalZ) {
    }

    @Override
    public void defaultColor(int red, int green, int blue, int alpha) {
    }

    @Override
    public void unsetDefaultColor() {
    }

    @Override
    public VertexConsumer color(float red, float green, float blue, float alpha) {
        return this;
    }

    @Override
    public VertexConsumer color(int colorARGB) {
        return this;
    }

    @Override
    public VertexConsumer uv2(int lightmapUV) {
        return this;
    }

    @Override
    public VertexConsumer overlayCoords(int overlayUV) {
        return this;
    }

    @Override
    public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float red, float green, float blue,
                            int combinedLight, int combinedOverlay) {
    }

    @Override
    public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float[] brightness,
                            float red, float green, float blue, int[] lightmap,
                            int combinedOverlay, boolean mulColor) {
    }

    @Override
    public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float[] brightness,
                            float red, float green, float blue, float alpha, int[] lightmap,
                            int combinedOverlay, boolean mulColor) {
    }

    @Override
    public VertexConsumer vertex(Matrix4f matrix, float x, float y, float z) {
        return this;
    }

    @Override
    public VertexConsumer normal(Matrix3f matrix, float x, float y, float z) {
        return this;
    }
}
