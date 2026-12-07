package cn.star.retroiris.sodium.fixes;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.mixin.RetroIrisMixinPlugin;
import cn.star.retroiris.mixin.sodium.fixes.ChunkRenderDispatcherIdleBuffersFixMixin;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ChunkBufferBuilderPack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.*;

class ChunkRenderDispatcherIdleBuffersFixTest {
    private static final String MIXIN_RELATIVE = "sodium.fixes.ChunkRenderDispatcherIdleBuffersFixMixin";
    private static final String MIXIN_FULL = "cn.star.retroiris.mixin." + MIXIN_RELATIVE;
    private static final String EXPECTED_TARGET_CTOR = "<init>(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/client/renderer/LevelRenderer;Ljava/util/concurrent/Executor;ZLnet/minecraft/client/renderer/ChunkBufferBuilderPack;I)V";

    @BeforeAll
    static void initMinecraftBootstrap() throws Exception {
        SharedConstants.tryDetectVersion();
        Field bootstrapped = Bootstrap.class.getDeclaredField("isBootstrapped");
        bootstrapped.setAccessible(true);
        bootstrapped.setBoolean(null, true);
        assertNotNull(BuiltInRegistries.BLOCK);
        assertNotNull(RetroIrisConfig.SPEC);
    }

    @Test
    void configOptionDefaultsToEnabled() {
        assertNotNull(RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX);
        assertEquals("sodium.chunkRenderDispatcherIdleBuffersFix",
                RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX.path());
        assertTrue(RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX.get());
        assertTrue(RetroIrisConfig.isEnabled("sodium.chunkRenderDispatcherIdleBuffersFix"));
    }

    @Test
    void mixinSignatureAndTargetConstructorMatchContract() throws Exception {
        ClassNode classNode = new ClassNode();
        try (InputStream is = ChunkRenderDispatcherIdleBuffersFixMixin.class.getResourceAsStream(
                "/cn/star/retroiris/mixin/sodium/fixes/ChunkRenderDispatcherIdleBuffersFixMixin.class")) {
            assertNotNull(is);
            new ClassReader(is).accept(classNode, 0);
        }
        assertNotNull(classNode.invisibleAnnotations);
        AnnotationNode mixinAnn = classNode.invisibleAnnotations.stream()
                .filter(a -> "Lorg/spongepowered/asm/mixin/Mixin;".equals(a.desc))
                .findFirst()
                .orElse(null);
        assertNotNull(mixinAnn);
        int valueIdx = mixinAnn.values.indexOf("value");
        assertTrue(valueIdx >= 0);
        assertEquals(List.of(Type.getType(ChunkRenderDispatcher.class)), mixinAnn.values.get(valueIdx + 1));

        Method handler = ChunkRenderDispatcherIdleBuffersFixMixin.class.getDeclaredMethod(
                "retroiris$zeroIdleRenderBuilders", int.class);
        assertTrue(Modifier.isStatic(handler.getModifiers()));
        assertEquals(int.class, handler.getReturnType());

        ModifyVariable mv = handler.getAnnotation(ModifyVariable.class);
        assertNotNull(mv);
        assertArrayEquals(new String[]{EXPECTED_TARGET_CTOR}, mv.method());
        assertEquals("HEAD", mv.at().value());
        assertTrue(mv.argsOnly());
        assertEquals(0, mv.ordinal());

        Constructor<ChunkRenderDispatcher> ctor = ChunkRenderDispatcher.class.getDeclaredConstructor(
                ClientLevel.class,
                LevelRenderer.class,
                Executor.class,
                boolean.class,
                ChunkBufferBuilderPack.class,
                int.class
        );
        assertNotNull(ctor);
    }

    @Test
    void handlerZerosCountAndDispatcherCreatesZeroFreeBuffersWhenEnabled() throws Exception {
        Method handler = ChunkRenderDispatcherIdleBuffersFixMixin.class.getDeclaredMethod(
                "retroiris$zeroIdleRenderBuilders", int.class);
        handler.setAccessible(true);

        CompatGuardSnapshot guardSnapshot = CompatGuardSnapshot.capture();
        boolean prevConfig = RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX.get();
        try {
            setCompatGuardSodium(true);
            setOptionValue(RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX, true);

            assertEquals(0, (int) handler.invoke(null, -1));
            assertEquals(0, (int) handler.invoke(null, 24));
            assertEquals(0, (int) handler.invoke(null, 0));

            int modifiedCount = (int) handler.invoke(null, -1);
            ChunkRenderDispatcher dispatcher = new ChunkRenderDispatcher(
                    null, null, Runnable::run, true, null, modifiedCount);
            try {
                assertEquals(0, dispatcher.getFreeBufferCount());
                Field freeBuffersField = ChunkRenderDispatcher.class.getDeclaredField("freeBuffers");
                freeBuffersField.setAccessible(true);
                Queue<?> freeBuffers = (Queue<?>) freeBuffersField.get(dispatcher);
                assertNotNull(freeBuffers);
                assertTrue(freeBuffers.isEmpty());
                assertEquals(0, freeBuffers.size());
                assertTrue(dispatcher.getStats().contains("aB: 00"));
            } finally {
                dispatcher.dispose();
            }

            setOptionValue(RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX, false);
            assertEquals(-1, (int) handler.invoke(null, -1));
            assertEquals(8, (int) handler.invoke(null, 8));

            setOptionValue(RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX, true);
            setCompatGuardSodium(false);
            assertEquals(-1, (int) handler.invoke(null, -1));
            assertEquals(8, (int) handler.invoke(null, 8));
        } finally {
            setOptionValue(RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX, prevConfig);
            guardSnapshot.restore();
        }
    }

    @Test
    void mixinPluginStrictlyGatesOnSodiumPresenceAndConfig() throws Exception {
        CompatGuardSnapshot guardSnapshot = CompatGuardSnapshot.capture();
        boolean prevConfig = RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX.get();
        RetroIrisMixinPlugin plugin = new RetroIrisMixinPlugin();
        try {
            setCompatGuardSodium(false);
            setOptionValue(RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX, true);
            assertFalse(plugin.shouldApplyMixin(ChunkRenderDispatcher.class.getName(), MIXIN_FULL));

            setCompatGuardSodium(true);
            setOptionValue(RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX, false);
            assertFalse(plugin.shouldApplyMixin(ChunkRenderDispatcher.class.getName(), MIXIN_FULL));

            setOptionValue(RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX, true);
            assertTrue(plugin.shouldApplyMixin(ChunkRenderDispatcher.class.getName(), MIXIN_FULL));
        } finally {
            clearMixinPluginTracking();
            setOptionValue(RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX, prevConfig);
            guardSnapshot.restore();
        }
    }

    private static void setOptionValue(RetroIrisConfig.BoolOption option, boolean value) throws Exception {
        Field field = RetroIrisConfig.BoolOption.class.getDeclaredField("value");
        field.setAccessible(true);
        field.setBoolean(option, value);
    }

    private static void setCompatGuardSodium(boolean present) throws Exception {
        Field initField = CompatGuard.class.getDeclaredField("initialized");
        initField.setAccessible(true);
        initField.setBoolean(null, true);

        Field sodiumField = CompatGuard.class.getDeclaredField("sodiumPresent");
        sodiumField.setAccessible(true);
        sodiumField.setBoolean(null, present);
    }

    @SuppressWarnings("unchecked")
    private static void clearMixinPluginTracking() throws Exception {
        Field appliedMixins = RetroIrisMixinPlugin.class.getDeclaredField("APPLIED_MIXINS");
        appliedMixins.setAccessible(true);
        ((Set<String>) appliedMixins.get(null)).remove(MIXIN_RELATIVE);

        Field appliedTargets = RetroIrisMixinPlugin.class.getDeclaredField("APPLIED_TARGETS");
        appliedTargets.setAccessible(true);
        ((Set<String>) appliedTargets.get(null)).remove(ChunkRenderDispatcher.class.getName());

        Field skippedMixins = RetroIrisMixinPlugin.class.getDeclaredField("SKIPPED_MIXINS");
        skippedMixins.setAccessible(true);
        ((Map<String, String>) skippedMixins.get(null)).remove(MIXIN_RELATIVE);
    }

    private record CompatGuardSnapshot(boolean initialized, boolean sodiumPresent) {
        static CompatGuardSnapshot capture() throws Exception {
            Field initField = CompatGuard.class.getDeclaredField("initialized");
            initField.setAccessible(true);
            Field sodiumField = CompatGuard.class.getDeclaredField("sodiumPresent");
            sodiumField.setAccessible(true);
            return new CompatGuardSnapshot(initField.getBoolean(null), sodiumField.getBoolean(null));
        }

        void restore() throws Exception {
            Field initField = CompatGuard.class.getDeclaredField("initialized");
            initField.setAccessible(true);
            initField.setBoolean(null, initialized);
            Field sodiumField = CompatGuard.class.getDeclaredField("sodiumPresent");
            sodiumField.setAccessible(true);
            sodiumField.setBoolean(null, sodiumPresent);
        }
    }
}
