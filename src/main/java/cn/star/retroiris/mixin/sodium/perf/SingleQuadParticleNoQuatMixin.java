package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.caffeinemc.mods.sodium.api.util.ColorABGR;
import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;
import net.caffeinemc.mods.sodium.api.vertex.format.common.ParticleVertex;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// priority=900 早于 Embeddium BillboardParticleMixin(1000)，启用时跳过四元数分配与逐顶点旋转
@Mixin(value = SingleQuadParticle.class, priority = 900)
public abstract class SingleQuadParticleNoQuatMixin extends Particle {
    @Shadow
    public abstract float getQuadSize(float scaleFactor);

    @Shadow
    protected abstract float getU0();

    @Shadow
    protected abstract float getU1();

    @Shadow
    protected abstract float getV0();

    @Shadow
    protected abstract float getV1();

    protected SingleQuadParticleNoQuatMixin(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/client/Camera;F)V", at = @At("HEAD"), cancellable = true)
    private void retroiris$renderWithoutQuaternion(VertexConsumer vertexConsumer, Camera camera, float partialTicks, CallbackInfo ci) {
        if (!RetroIrisConfig.Sodium.PARTICLE_QUATERNION_ELIMINATION.get()) {
            return;
        }
        VertexBufferWriter writer = VertexBufferWriter.tryOf(vertexConsumer);
        if (writer == null) {
            return;
        }
        ci.cancel();

        Vec3 camPos = camera.getPosition();
        float cx = (float) (Mth.lerp(partialTicks, this.xo, this.x) - camPos.x());
        float cy = (float) (Mth.lerp(partialTicks, this.yo, this.y) - camPos.y());
        float cz = (float) (Mth.lerp(partialTicks, this.zo, this.z) - camPos.z());

        Quaternionf q = camera.rotation();
        float qx = q.x();
        float qy = q.y();
        float qz = q.z();
        float qw = q.w();

        // 展开旋转矩阵局部 X 轴与 Y 轴基向量
        float rx = 1.0f - 2.0f * (qy * qy + qz * qz);
        float ry = 2.0f * (qx * qy + qw * qz);
        float rz = 2.0f * (qx * qz - qw * qy);

        float ux = 2.0f * (qx * qy - qw * qz);
        float uy = 1.0f - 2.0f * (qx * qx + qz * qz);
        float uz = 2.0f * (qy * qz + qw * qx);

        if (this.roll != 0.0f) {
            float angle = Mth.lerp(partialTicks, this.oRoll, this.roll);
            float cos = Mth.cos(angle);
            float sin = Mth.sin(angle);
            float nrx = cos * rx + sin * ux;
            float nry = cos * ry + sin * uy;
            float nrz = cos * rz + sin * uz;
            float nux = -sin * rx + cos * ux;
            float nuy = -sin * ry + cos * uy;
            float nuz = -sin * rz + cos * uz;
            rx = nrx;
            ry = nry;
            rz = nrz;
            ux = nux;
            uy = nuy;
            uz = nuz;
        }

        float size = this.getQuadSize(partialTicks);
        rx *= size;
        ry *= size;
        rz *= size;
        ux *= size;
        uy *= size;
        uz *= size;

        int light = this.getLightColor(partialTicks);
        float u0 = this.getU0();
        float u1 = this.getU1();
        float v0 = this.getV0();
        float v1 = this.getV1();
        int color = ColorABGR.pack(this.rCol, this.gCol, this.bCol, this.alpha);

        try (MemoryStack stack = MemoryStack.stackPush()) {
            long buffer = stack.nmalloc(4 * ParticleVertex.STRIDE);
            long ptr = buffer;
            ParticleVertex.put(ptr, cx - rx - ux, cy - ry - uy, cz - rz - uz, u1, v1, color, light);
            ptr += ParticleVertex.STRIDE;
            ParticleVertex.put(ptr, cx - rx + ux, cy - ry + uy, cz - rz + uz, u1, v0, color, light);
            ptr += ParticleVertex.STRIDE;
            ParticleVertex.put(ptr, cx + rx + ux, cy + ry + uy, cz + rz + uz, u0, v0, color, light);
            ptr += ParticleVertex.STRIDE;
            ParticleVertex.put(ptr, cx + rx - ux, cy + ry - uy, cz + rz - uz, u0, v1, color, light);
            writer.push(stack, buffer, 4, ParticleVertex.FORMAT);
        }
    }
}
