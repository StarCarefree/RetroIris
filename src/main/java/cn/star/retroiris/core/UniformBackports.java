package cn.star.retroiris.core;

import cn.star.retroiris.mixin.iris.uniforms.GameRendererInvoker;
import cn.star.retroiris.mixin.iris.uniforms.LocalPlayerAccessor;
import cn.star.retroiris.mixin.iris.uniforms.TextureStateAccessor;
import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.objects.Object2IntFunction;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.irisshaders.iris.gl.state.StateUpdateNotifiers;
import net.irisshaders.iris.gl.uniform.DynamicUniformHolder;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.helpers.JomlConversions;
import net.irisshaders.iris.mixin.GlStateManagerAccessor;
import net.irisshaders.iris.shaderpack.materialmap.NamespacedId;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.irisshaders.iris.uniforms.CameraUniforms;
import net.irisshaders.iris.uniforms.CapturedRenderingState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AmbientSoundHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class UniformBackports {
    private static final Minecraft CLIENT = Minecraft.getInstance();
    private static final Vector3d ZERO_VEC3D = new Vector3d();
    private static final Vector3f NO_SELECTED_BLOCK_POS = new Vector3f(-256.0f, -256.0f, -256.0f);
    private static final AtomicInteger TEXTURE_RELOAD_COUNT = new AtomicInteger(0);

    private static volatile Object textureState0;
    private static volatile boolean textureStateProbed;

    public static final List<String> UNIFORM_MACROS = List.of(
            "IRIS_ADDITIONS_UNIFORM_HEAVY_FOG",
            "IRIS_ADDITIONS_UNIFORM_CONSTANT_MOOD",
            "IRIS_ADDITIONS_UNIFORM_FEET_IN_WATER",
            "IRIS_ADDITIONS_UNIFORM_IN_SWIMMING_ANIMATION",
            "IRIS_ADDITIONS_UNIFORM_IS_ELYTRA_FLYING",
            "IRIS_ADDITIONS_UNIFORM_IS_RIDING",
            "IRIS_ADDITIONS_UNIFORM_VEHICLE_IN_WATER",
            "IRIS_ADDITIONS_UNIFORM_VEHICLE_ID",
            "IRIS_ADDITIONS_UNIFORM_VEHICLE_LOOK_VECTOR",
            "IRIS_ADDITIONS_UNIFORM_RELATIVE_VEHICLE_POSITION",
            "IRIS_ADDITIONS_UNIFORM_GLINT_ALPHA",
            "IRIS_ADDITIONS_UNIFORM_GTEXTURE_ID",
            "IRIS_ADDITIONS_UNIFORM_TEXTURE_RELOAD_COUNT",
            "IRIS_ADDITIONS_UNIFORM_CURRENT_SELECTED_BLOCK_ID",
            "IRIS_ADDITIONS_UNIFORM_CURRENT_SELECTED_BLOCK_POS"
    );

    public interface MoodTracker {
        float retroiris$getConstantMood();
    }

    private UniformBackports() {
    }

    public static void addNonDynamicUniforms(UniformHolder uniforms) {
        uniforms.uniform1b(UniformUpdateFrequency.PER_FRAME, "heavyFog", UniformBackports::isHeavyFog)
                .uniform1f(UniformUpdateFrequency.PER_FRAME, "constantMood", UniformBackports::getConstantMood)
                .uniform1b(UniformUpdateFrequency.PER_FRAME, "feetInWater", UniformBackports::isFeetInWater)
                .uniform1b(UniformUpdateFrequency.PER_FRAME, "inSwimmingAnimation", UniformBackports::isInSwimmingAnimation)
                .uniform1b(UniformUpdateFrequency.PER_FRAME, "isElytraFlying", UniformBackports::isElytraFlying)
                .uniform1b(UniformUpdateFrequency.PER_FRAME, "isRiding", UniformBackports::isRiding)
                .uniform1b(UniformUpdateFrequency.PER_FRAME, "vehicleInWater", UniformBackports::isVehicleInWater)
                .uniform1i(UniformUpdateFrequency.PER_FRAME, "vehicleId", UniformBackports::getVehicleId)
                .uniform3d(UniformUpdateFrequency.PER_FRAME, "vehicleLookVector", UniformBackports::getVehicleLookVector)
                .uniform3d(UniformUpdateFrequency.PER_FRAME, "relativeVehiclePosition", UniformBackports::getRelativeVehiclePosition)
                .uniform1f(UniformUpdateFrequency.PER_FRAME, "glintAlpha", UniformBackports::getGlintAlpha)
                .uniform1i(UniformUpdateFrequency.PER_FRAME, "textureReloadCount", TEXTURE_RELOAD_COUNT::get)
                .uniform1i(UniformUpdateFrequency.PER_FRAME, "currentSelectedBlockId", UniformBackports::getCurrentSelectedBlockId)
                .uniform3f(UniformUpdateFrequency.PER_FRAME, "currentSelectedBlockPos", UniformBackports::getCurrentSelectedBlockPos);
    }

    public static void addDynamicUniforms(DynamicUniformHolder uniforms) {
        uniforms.uniform1i("gtextureId", UniformBackports::getGtextureId, StateUpdateNotifiers.bindTextureNotifier);
    }

    public static void onPbrTexturesCleared() {
        TEXTURE_RELOAD_COUNT.incrementAndGet();
    }

    public static void onIrisReload() {
        TEXTURE_RELOAD_COUNT.set(0);
    }

    private static boolean isHeavyFog() {
        if (CLIENT.level == null) {
            return false;
        }
        Vec3 camPos = CLIENT.gameRenderer.getMainCamera().getPosition();
        return CLIENT.level.effects().isFoggyAt((int) Math.floor(camPos.x), (int) Math.floor(camPos.z))
                || CLIENT.gui.getBossOverlay().shouldCreateWorldFog();
    }

    private static float getConstantMood() {
        if (!(CLIENT.getCameraEntity() instanceof LocalPlayer player)) {
            return 0.0f;
        }
        List<AmbientSoundHandler> handlers = ((LocalPlayerAccessor) player).retroiris$getAmbientSoundHandlers();
        if (handlers == null) {
            return 0.0f;
        }
        for (AmbientSoundHandler handler : handlers) {
            if (handler instanceof MoodTracker tracker) {
                float mood = tracker.retroiris$getConstantMood();
                return Math.max(0.0f, Math.min(1.0f, mood));
            }
        }
        return 0.0f;
    }

    private static boolean isFeetInWater() {
        Entity camera = CLIENT.getCameraEntity();
        return camera != null && camera.isInWater();
    }

    private static boolean isInSwimmingAnimation() {
        Entity camera = CLIENT.getCameraEntity();
        return camera != null && camera.isVisuallySwimming();
    }

    private static boolean isElytraFlying() {
        return CLIENT.getCameraEntity() instanceof LivingEntity living && living.isFallFlying();
    }

    private static boolean isRiding() {
        Entity camera = CLIENT.getCameraEntity();
        return camera != null && camera.isPassenger();
    }

    private static Entity getVehicle() {
        Entity camera = CLIENT.getCameraEntity();
        return camera != null ? camera.getVehicle() : null;
    }

    private static boolean isVehicleInWater() {
        Entity vehicle = getVehicle();
        return vehicle != null && vehicle.isInWater();
    }

    private static int getVehicleId() {
        Entity vehicle = getVehicle();
        if (vehicle == null) {
            return -1;
        }
        Object2IntFunction<NamespacedId> entityIds = WorldRenderingSettings.INSTANCE.getEntityIds();
        if (entityIds == null) {
            return -1;
        }
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType());
        return entityIds.applyAsInt(new NamespacedId(key.getNamespace(), key.getPath()));
    }

    private static Vector3d getVehicleLookVector() {
        Entity vehicle = getVehicle();
        if (vehicle == null) {
            return ZERO_VEC3D;
        }
        return JomlConversions.fromVec3(vehicle.getViewVector(CapturedRenderingState.INSTANCE.getTickDelta()));
    }

    private static Vector3d getRelativeVehiclePosition() {
        Entity vehicle = getVehicle();
        if (vehicle == null) {
            return ZERO_VEC3D;
        }
        Vec3 pos = vehicle.getPosition(CapturedRenderingState.INSTANCE.getTickDelta());
        return CameraUniforms.getUnshiftedCameraPosition().sub(pos.x, pos.y, pos.z);
    }

    private static float getGlintAlpha() {
        return CLIENT.options.glintStrength().get().floatValue();
    }

    private static int getGtextureId() {
        Object state0 = resolveTextureState0();
        if (state0 instanceof TextureStateAccessor accessor) {
            return accessor.retroiris$getBinding();
        }
        return RenderSystem.getShaderTexture(0);
    }

    private static Object resolveTextureState0() {
        if (!textureStateProbed) {
            synchronized (UniformBackports.class) {
                if (!textureStateProbed) {
                    try {
                        // 避开包私有类 GlStateManager.TextureState 编译期可见性限制，仅初始化时反射一次数组首元素
                        Object[] textures = (Object[]) GlStateManagerAccessor.class.getMethod("getTEXTURES").invoke(null);
                        if (textures != null && textures.length > 0) {
                            textureState0 = textures[0];
                        }
                    } catch (Throwable ignored) {
                        textureState0 = null;
                    } finally {
                        textureStateProbed = true;
                    }
                }
            }
        }
        return textureState0;
    }

    private static BlockPos getSelectedBlockPos() {
        if (CLIENT.level == null || !(CLIENT.hitResult instanceof BlockHitResult blockHit)) {
            return null;
        }
        if (blockHit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        if (!((GameRendererInvoker) CLIENT.gameRenderer).retroiris$shouldRenderBlockOutline()) {
            return null;
        }
        return blockHit.getBlockPos();
    }

    private static int getCurrentSelectedBlockId() {
        BlockPos pos = getSelectedBlockPos();
        if (pos == null || CLIENT.level == null) {
            return -1;
        }
        Object2IntMap<BlockState> blockIds = WorldRenderingSettings.INSTANCE.getBlockStateIds();
        if (blockIds == null) {
            return -1;
        }
        return blockIds.getOrDefault(CLIENT.level.getBlockState(pos), -1);
    }

    private static Vector3f getCurrentSelectedBlockPos() {
        BlockPos pos = getSelectedBlockPos();
        if (pos == null) {
            return NO_SELECTED_BLOCK_POS;
        }
        Vector3d camPos = CameraUniforms.getUnshiftedCameraPosition();
        return new Vector3f(
                (float) (pos.getX() + 0.5 - camPos.x),
                (float) (pos.getY() + 0.5 - camPos.y),
                (float) (pos.getZ() + 0.5 - camPos.z)
        );
    }
}
