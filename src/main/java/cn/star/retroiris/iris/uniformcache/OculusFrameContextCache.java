package cn.star.retroiris.iris.uniformcache;

import net.irisshaders.iris.gl.uniform.FloatSupplier;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.irisshaders.iris.gl.uniform.UniformType;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.uniforms.CapturedRenderingState;
import net.irisshaders.iris.uniforms.SystemTimeUniforms;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Math;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector2i;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.joml.Vector3i;
import org.joml.Vector4f;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

public final class OculusFrameContextCache {
    private static final Minecraft CLIENT = Minecraft.getInstance();
    private static final Vector2i ZERO_VECTOR_2I = new Vector2i();

    // 以下 14 个字段仅包含视角无关的环境与玩家状态，可在同一帧的阴影 Pass 与主世界 Pass 间安全共享
    private static int frameId = Integer.MIN_VALUE;
    private static float rainStrength;
    private static float nightVision;
    private static int eyeInWater;
    private static Vector2i eyeBrightness = ZERO_VECTOR_2I;
    private static double screenBrightness;
    private static boolean rightHanded;
    private static boolean hideGui;
    private static boolean sneaking;
    private static boolean sprinting;
    private static boolean hurt;
    private static boolean invisible;
    private static boolean burning;
    private static boolean onGround;

    private OculusFrameContextCache() {
    }

    public static UniformHolder wrapGeneralUniformHolder(UniformHolder delegate) {
        return new CachingUniformHolder(delegate);
    }

    public static float rainStrength() {
        updateIfNeeded();
        return rainStrength;
    }

    public static float nightVision() {
        updateIfNeeded();
        return nightVision;
    }

    public static int eyeInWater() {
        updateIfNeeded();
        return eyeInWater;
    }

    public static Vector2i eyeBrightness() {
        updateIfNeeded();
        return eyeBrightness;
    }

    public static double screenBrightness() {
        updateIfNeeded();
        return screenBrightness;
    }

    public static boolean rightHanded() {
        updateIfNeeded();
        return rightHanded;
    }

    public static boolean hideGui() {
        updateIfNeeded();
        return hideGui;
    }

    public static boolean sneaking() {
        updateIfNeeded();
        return sneaking;
    }

    public static boolean sprinting() {
        updateIfNeeded();
        return sprinting;
    }

    public static boolean hurt() {
        updateIfNeeded();
        return hurt;
    }

    public static boolean invisible() {
        updateIfNeeded();
        return invisible;
    }

    public static boolean burning() {
        updateIfNeeded();
        return burning;
    }

    public static boolean onGround() {
        updateIfNeeded();
        return onGround;
    }

    private static void updateIfNeeded() {
        int currentFrame = SystemTimeUniforms.COUNTER.getAsInt();
        if (frameId == currentFrame) {
            return;
        }

        frameId = currentFrame;
        rainStrength = computeRainStrength();
        nightVision = computeNightVision();
        eyeInWater = computeEyeInWater();
        eyeBrightness = computeEyeBrightness();
        screenBrightness = CLIENT.options.gamma().get();
        rightHanded = CLIENT.options.mainHand().get() == HumanoidArm.RIGHT;
        hideGui = CLIENT.options.hideGui;

        LocalPlayer player = CLIENT.player;
        sneaking = player != null && player.isCrouching();
        sprinting = player != null && player.isSprinting();
        hurt = player != null && player.hurtTime > 0;
        invisible = player != null && player.isInvisible();
        burning = player != null && player.isOnFire();
        onGround = player != null && player.onGround();
    }

    private static float computeRainStrength() {
        if (CLIENT.level == null) {
            return 0.0F;
        }
        return Math.clamp(0.0F, 1.0F, CLIENT.level.getRainLevel(CapturedRenderingState.INSTANCE.getTickDelta()));
    }

    private static Vector2i computeEyeBrightness() {
        Entity cameraEntity = CLIENT.cameraEntity;
        if (cameraEntity == null || CLIENT.level == null) {
            return ZERO_VECTOR_2I;
        }

        Vec3 position = cameraEntity.position();
        BlockPos blockPos = BlockPos.containing(position.x, cameraEntity.getEyeY(), position.z);
        int blockLight = CLIENT.level.getBrightness(LightLayer.BLOCK, blockPos);
        int skyLight = CLIENT.level.getBrightness(LightLayer.SKY, blockPos);
        return new Vector2i(blockLight * 16, skyLight * 16);
    }

    private static float computeNightVision() {
        Entity cameraEntity = CLIENT.getCameraEntity();
        if (cameraEntity instanceof LivingEntity livingEntity) {
            try {
                float nightVisionScale = GameRenderer.getNightVisionScale(livingEntity, CapturedRenderingState.INSTANCE.getTickDelta());
                if (nightVisionScale > 0.0F) {
                    return Math.clamp(0.0F, 1.0F, nightVisionScale);
                }
            } catch (NullPointerException ignored) {
                return 0.0F;
            }
        }

        LocalPlayer player = CLIENT.player;
        if (player != null && player.hasEffect(MobEffects.CONDUIT_POWER)) {
            float waterVision = player.getWaterVision();
            if (waterVision > 0.0F) {
                return Math.clamp(0.0F, 1.0F, waterVision);
            }
        }
        return 0.0F;
    }

    private static int computeEyeInWater() {
        FogType fogType = CLIENT.gameRenderer.getMainCamera().getFluidInCamera();
        if (fogType == FogType.WATER) {
            return 1;
        }
        if (fogType == FogType.LAVA) {
            return 2;
        }
        if (fogType == FogType.POWDER_SNOW) {
            return 3;
        }
        return 0;
    }

    private static final class CachingUniformHolder implements UniformHolder {
        private final UniformHolder delegate;

        private CachingUniformHolder(UniformHolder delegate) {
            this.delegate = delegate;
        }

        @Override
        public UniformHolder uniform1f(UniformUpdateFrequency frequency, String name, FloatSupplier value) {
            delegate.uniform1f(frequency, name, value);
            return this;
        }

        @Override
        public UniformHolder uniform1f(UniformUpdateFrequency frequency, String name, IntSupplier value) {
            delegate.uniform1f(frequency, name, value);
            return this;
        }

        @Override
        public UniformHolder uniform1f(UniformUpdateFrequency frequency, String name, DoubleSupplier value) {
            DoubleSupplier wrapped = "screenBrightness".equals(name) ? OculusFrameContextCache::screenBrightness : value;
            delegate.uniform1f(frequency, name, wrapped);
            return this;
        }

        @Override
        public UniformHolder uniform1i(UniformUpdateFrequency frequency, String name, IntSupplier value) {
            delegate.uniform1i(frequency, name, value);
            return this;
        }

        @Override
        public UniformHolder uniform1b(UniformUpdateFrequency frequency, String name, BooleanSupplier value) {
            BooleanSupplier wrapped = switch (name) {
                case "hideGUI" -> OculusFrameContextCache::hideGui;
                case "isRightHanded" -> OculusFrameContextCache::rightHanded;
                default -> value;
            };
            delegate.uniform1b(frequency, name, wrapped);
            return this;
        }

        @Override
        public UniformHolder uniform2f(UniformUpdateFrequency frequency, String name, Supplier<Vector2f> value) {
            delegate.uniform2f(frequency, name, value);
            return this;
        }

        @Override
        public UniformHolder uniform2i(UniformUpdateFrequency frequency, String name, Supplier<Vector2i> value) {
            delegate.uniform2i(frequency, name, value);
            return this;
        }

        @Override
        public UniformHolder uniform3f(UniformUpdateFrequency frequency, String name, Supplier<Vector3f> value) {
            delegate.uniform3f(frequency, name, value);
            return this;
        }

        @Override
        public UniformHolder uniform3i(UniformUpdateFrequency frequency, String name, Supplier<Vector3i> value) {
            delegate.uniform3i(frequency, name, value);
            return this;
        }

        @Override
        public UniformHolder uniformTruncated3f(UniformUpdateFrequency frequency, String name, Supplier<Vector4f> value) {
            delegate.uniformTruncated3f(frequency, name, value);
            return this;
        }

        @Override
        public UniformHolder uniform3d(UniformUpdateFrequency frequency, String name, Supplier<Vector3d> value) {
            delegate.uniform3d(frequency, name, value);
            return this;
        }

        @Override
        public UniformHolder uniform4f(UniformUpdateFrequency frequency, String name, Supplier<Vector4f> value) {
            delegate.uniform4f(frequency, name, value);
            return this;
        }

        @Override
        public UniformHolder uniform4fArray(UniformUpdateFrequency frequency, String name, Supplier<float[]> value) {
            delegate.uniform4fArray(frequency, name, value);
            return this;
        }

        @Override
        public UniformHolder uniformMatrix(UniformUpdateFrequency frequency, String name, Supplier<Matrix4f> value) {
            delegate.uniformMatrix(frequency, name, value);
            return this;
        }

        @Override
        public UniformHolder uniformMatrixFromArray(UniformUpdateFrequency frequency, String name, Supplier<float[]> value) {
            delegate.uniformMatrixFromArray(frequency, name, value);
            return this;
        }

        @Override
        public UniformHolder externallyManagedUniform(String name, UniformType type) {
            delegate.externallyManagedUniform(name, type);
            return this;
        }
    }
}
