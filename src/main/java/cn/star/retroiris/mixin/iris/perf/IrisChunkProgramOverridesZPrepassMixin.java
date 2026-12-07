package cn.star.retroiris.mixin.iris.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.iris.perf.GlslEarlyDiscardOptimizer;
import cn.star.retroiris.iris.perf.RenderPassOptState;
import cn.star.retroiris.sodium.upload.IrisShadowStateBridge;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.logging.LogUtils;
import me.jellysquid.mods.sodium.client.gl.GlObject;
import me.jellysquid.mods.sodium.client.gl.shader.GlProgram;
import me.jellysquid.mods.sodium.client.gl.shader.GlShader;
import me.jellysquid.mods.sodium.client.gl.shader.ShaderType;
import me.jellysquid.mods.sodium.client.render.chunk.shader.ChunkFogMode;
import me.jellysquid.mods.sodium.client.render.chunk.shader.ChunkShaderOptions;
import me.jellysquid.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import me.jellysquid.mods.sodium.client.render.chunk.vertex.format.ChunkVertexType;
import net.irisshaders.iris.compat.sodium.impl.shader_overrides.IrisChunkProgramOverrides;
import net.irisshaders.iris.compat.sodium.impl.shader_overrides.IrisChunkShaderInterface;
import net.irisshaders.iris.compat.sodium.impl.shader_overrides.IrisTerrainPass;
import net.irisshaders.iris.compat.sodium.impl.shader_overrides.ShaderBindingContextExt;
import net.irisshaders.iris.gl.blending.AlphaTest;
import net.irisshaders.iris.gl.blending.AlphaTests;
import net.irisshaders.iris.gl.blending.BlendModeOverride;
import net.irisshaders.iris.gl.blending.BufferBlendOverride;
import net.irisshaders.iris.pipeline.SodiumTerrainPipeline;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;

@Mixin(IrisChunkProgramOverrides.class)
public abstract class IrisChunkProgramOverridesZPrepassMixin {
    @Unique
    private static final Logger RETROIRIS_LOGGER = LogUtils.getLogger();

    @Shadow(remap = false)
    @Final
    private EnumMap<IrisTerrainPass, GlProgram<IrisChunkShaderInterface>> programs;

    @Shadow(remap = false)
    protected abstract GlShader createVertexShader(IrisTerrainPass pass, SodiumTerrainPipeline pipeline);

    @Shadow(remap = false)
    protected abstract BlendModeOverride getBlendOverride(IrisTerrainPass pass, SodiumTerrainPipeline pipeline);

    @Shadow(remap = false)
    protected abstract List<BufferBlendOverride> getBufferBlendOverride(IrisTerrainPass pass, SodiumTerrainPipeline pipeline);

    @Shadow(remap = false)
    protected abstract float getAlphaReference(IrisTerrainPass pass, SodiumTerrainPipeline pipeline);

    @Unique
    private GlProgram<IrisChunkShaderInterface> retroiris$cutoutZPrepassProgram;

    @Unique
    private GlProgram<IrisChunkShaderInterface> retroiris$solidZPrepassProgram;

    @Inject(
            method = "createShaders(Lnet/irisshaders/iris/pipeline/SodiumTerrainPipeline;Lme/jellysquid/mods/sodium/client/render/chunk/vertex/format/ChunkVertexType;)V",
            at = @At("RETURN"),
            remap = false
    )
    private void retroiris$createCutoutZPrepassShader(
            SodiumTerrainPipeline pipeline,
            ChunkVertexType vertexType,
            CallbackInfo ci
    ) {
        this.retroiris$disposePrepassProgram();
        if (pipeline == null) {
            return;
        }
        if (RetroIrisConfig.IrisPerf.CUTOUT_DEPTH_PREPASS.get()) {
            this.retroiris$tryCreateCutoutPrepass(pipeline, vertexType);
        }
        if (RetroIrisConfig.IrisPerf.SOLID_DEPTH_PREPASS.get()) {
            this.retroiris$tryCreateSolidPrepass(pipeline, vertexType);
        }
    }

    @Unique
    private void retroiris$tryCreateCutoutPrepass(SodiumTerrainPipeline pipeline, ChunkVertexType vertexType) {
        if (this.programs.get(IrisTerrainPass.GBUFFER_CUTOUT) == null) {
            return;
        }
        if (pipeline.getTerrainCutoutGeometryShaderSource().isPresent()
                || pipeline.getTerrainCutoutTessControlShaderSource().isPresent()
                || pipeline.getTerrainCutoutTessEvalShaderSource().isPresent()) {
            return;
        }
        BlendModeOverride blendOverride = this.getBlendOverride(IrisTerrainPass.GBUFFER_CUTOUT, pipeline);
        if (blendOverride != null && blendOverride != BlendModeOverride.OFF) {
            return;
        }
        List<BufferBlendOverride> bufferOverrides = this.getBufferBlendOverride(IrisTerrainPass.GBUFFER_CUTOUT, pipeline);
        if (bufferOverrides != null && !bufferOverrides.isEmpty()) {
            return;
        }

        String vertSrc = pipeline.getTerrainCutoutVertexShaderSource().orElse(null);
        String fragSrc = pipeline.getTerrainCutoutFragmentShaderSource().orElse(null);
        AlphaTest alpha = pipeline.getTerrainCutoutAlpha().orElse(AlphaTests.ONE_TENTH_ALPHA);
        String prepassFragSrc = GlslEarlyDiscardOptimizer.buildCutoutZPrepassFragment(vertSrc, fragSrc, alpha);
        if (prepassFragSrc == null) {
            return;
        }

        GlProgram<IrisChunkShaderInterface> linked = this.retroiris$linkZPrepassProgram(
                IrisTerrainPass.GBUFFER_CUTOUT,
                pipeline,
                vertexType,
                blendOverride,
                prepassFragSrc,
                "iris_terrain_cutout_zprepass",
                "chunk_shader_for_iris_cutout_zprepass",
                "cutout"
        );
        if (linked != null) {
            this.retroiris$cutoutZPrepassProgram = linked;
            RenderPassOptState.setAvailablePrepass(linked);
        }
    }

    @Unique
    private void retroiris$tryCreateSolidPrepass(SodiumTerrainPipeline pipeline, ChunkVertexType vertexType) {
        if (this.programs.get(IrisTerrainPass.GBUFFER_SOLID) == null) {
            return;
        }
        if (pipeline.getTerrainSolidGeometryShaderSource().isPresent()
                || pipeline.getTerrainSolidTessControlShaderSource().isPresent()
                || pipeline.getTerrainSolidTessEvalShaderSource().isPresent()) {
            return;
        }
        BlendModeOverride blendOverride = this.getBlendOverride(IrisTerrainPass.GBUFFER_SOLID, pipeline);
        if (blendOverride != null && blendOverride != BlendModeOverride.OFF) {
            return;
        }
        List<BufferBlendOverride> bufferOverrides = this.getBufferBlendOverride(IrisTerrainPass.GBUFFER_SOLID, pipeline);
        if (bufferOverrides != null && !bufferOverrides.isEmpty()) {
            return;
        }

        String vertSrc = pipeline.getTerrainSolidVertexShaderSource().orElse(null);
        String fragSrc = pipeline.getTerrainSolidFragmentShaderSource().orElse(null);
        String prepassFragSrc = GlslEarlyDiscardOptimizer.buildSolidZPrepassFragment(vertSrc, fragSrc);
        if (prepassFragSrc == null) {
            return;
        }

        GlProgram<IrisChunkShaderInterface> linked = this.retroiris$linkZPrepassProgram(
                IrisTerrainPass.GBUFFER_SOLID,
                pipeline,
                vertexType,
                blendOverride,
                prepassFragSrc,
                "iris_terrain_solid_zprepass",
                "chunk_shader_for_iris_solid_zprepass",
                "solid"
        );
        if (linked != null) {
            this.retroiris$solidZPrepassProgram = linked;
            RenderPassOptState.setAvailableSolidPrepass(linked);
        }
    }

    @Unique
    private GlProgram<IrisChunkShaderInterface> retroiris$linkZPrepassProgram(
            IrisTerrainPass terrainPass,
            SodiumTerrainPipeline pipeline,
            ChunkVertexType vertexType,
            BlendModeOverride blendOverride,
            String prepassFragSrc,
            String fragId,
            String programId,
            String label
    ) {
        GlShader vert = null;
        GlShader frag = null;
        try {
            vert = this.createVertexShader(terrainPass, pipeline);
            if (vert == null) {
                return null;
            }
            frag = new GlShader(
                    ShaderType.FRAGMENT,
                    new ResourceLocation("sodium", fragId),
                    prepassFragSrc
            );
            float alphaRef = this.getAlphaReference(terrainPass, pipeline);
            return GlProgram
                    .builder(new ResourceLocation("sodium", programId))
                    .attachShader(vert)
                    .attachShader(frag)
                    .bindAttribute("a_PosId", 1)
                    .bindAttribute("a_Color", 2)
                    .bindAttribute("a_TexCoord", 3)
                    .bindAttribute("a_LightCoord", 4)
                    .bindAttribute("mc_Entity", 11)
                    .bindAttribute("mc_midTexCoord", 12)
                    .bindAttribute("at_tangent", 13)
                    .bindAttribute("iris_Normal", 10)
                    .bindAttribute("at_midBlock", 14)
                    .link(ctx -> new IrisChunkShaderInterface(
                            ((GlObject) ctx).handle(),
                            (ShaderBindingContextExt) ctx,
                            pipeline,
                            new ChunkShaderOptions(
                                    ChunkFogMode.SMOOTH,
                                    terrainPass.toTerrainPass(),
                                    vertexType
                            ),
                            false,
                            false,
                            blendOverride,
                            Collections.emptyList(),
                            alphaRef,
                            pipeline.getCustomUniforms()
                    ));
        } catch (Throwable t) {
            RETROIRIS_LOGGER.warn("[RetroIris] Failed to compile {} Z-prepass shader, falling back: {}", label, t.getMessage());
            return null;
        } finally {
            if (vert != null) {
                vert.delete();
            }
            if (frag != null) {
                frag.delete();
            }
        }
    }

    @ModifyReturnValue(
            method = "getProgramOverride(Lme/jellysquid/mods/sodium/client/render/chunk/terrain/TerrainRenderPass;Lme/jellysquid/mods/sodium/client/render/chunk/vertex/format/ChunkVertexType;)Lme/jellysquid/mods/sodium/client/gl/shader/GlProgram;",
            at = @At("RETURN"),
            remap = false
    )
    private GlProgram<IrisChunkShaderInterface> retroiris$selectCutoutZPrepassProgram(
            GlProgram<IrisChunkShaderInterface> original,
            TerrainRenderPass pass,
            ChunkVertexType vertexType
    ) {
        if (RenderPassOptState.getPrepassPhase() != RenderPassOptState.PrepassPhase.DEPTH_PREPASS
                || IrisShadowStateBridge.isShadowPassActive()
                || pass.isReverseOrder()) {
            return original;
        }
        if (pass.supportsFragmentDiscard()) {
            return this.retroiris$cutoutZPrepassProgram != null ? this.retroiris$cutoutZPrepassProgram : original;
        }
        return this.retroiris$solidZPrepassProgram != null ? this.retroiris$solidZPrepassProgram : original;
    }

    @Inject(method = "deleteShaders()V", at = @At("HEAD"), remap = false)
    private void retroiris$deleteCutoutZPrepassShader(CallbackInfo ci) {
        this.retroiris$disposePrepassProgram();
    }

    @Unique
    private void retroiris$disposePrepassProgram() {
        GlProgram<IrisChunkShaderInterface> existingCutout = this.retroiris$cutoutZPrepassProgram;
        if (existingCutout != null) {
            this.retroiris$cutoutZPrepassProgram = null;
            RenderPassOptState.clearAvailablePrepass(existingCutout);
            existingCutout.delete();
        }
        GlProgram<IrisChunkShaderInterface> existingSolid = this.retroiris$solidZPrepassProgram;
        if (existingSolid != null) {
            this.retroiris$solidZPrepassProgram = null;
            RenderPassOptState.clearAvailableSolidPrepass(existingSolid);
            existingSolid.delete();
        }
    }
}
