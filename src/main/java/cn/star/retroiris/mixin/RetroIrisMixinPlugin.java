package cn.star.retroiris.mixin;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import com.mojang.logging.LogUtils;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class RetroIrisMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String MIXIN_PACKAGE_PREFIX = "cn.star.retroiris.mixin.";

    private static final Map<String, Supplier<String>> MIXIN_GATES = new LinkedHashMap<>();
    private static final Set<String> APPLIED_MIXINS = ConcurrentHashMap.newKeySet();
    private static final Set<String> APPLIED_TARGETS = ConcurrentHashMap.newKeySet();
    private static final Map<String, String> SKIPPED_MIXINS = new ConcurrentHashMap<>();

    static {
        // 业务里程碑新增 Mixin 时在此注册精确门控（返回 null 表示允许应用，返回非空字符串为跳过原因）
        registerGate("iris.StandardMacrosMixin", () -> null);

        // M1: Oculus 帧缓存与 IrisAdditions 8 项 Fixes
        registerGate("iris.uniforms.CommonUniformsFrameCacheMixin",
                () -> checkConfig(RetroIrisConfig.IrisPerf.FRAME_CONTEXT_UNIFORM_CACHE.path()));
        registerGate("iris.fixes.ExtendedDataHelperMidBlockMixin",
                () -> checkNoIrisAdditionsOrEuphoria110(RetroIrisConfig.Fixes.AT_MID_BLOCK_HIGH_COORDINATES_FIX.path()));
        registerGate("iris.fixes.CustomTextureManagerMipmapMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Fixes.BLOCK_ATLAS_MIPMAPS_FIX.path()));
        registerGate("iris.fixes.BlockItemHeldLightMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Fixes.HELD_LIGHT_LEVEL_FIX.path()));
        registerGate("iris.fixes.IrisFolderPackCheckMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Fixes.FOLDER_PACK_CHECK_FIX.path()));
        registerGate("iris.fixes.IrisRenderSystemAmdVramMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Fixes.AMD_VRAM_CHECK_FIX.path()));
        registerGate("iris.fixes.IdMapEmptyEntryMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Fixes.ID_MAP_EMPTY_ENTRY_FIX.path()));
        registerGate("iris.fixes.ShaderPackSelectionListCenterMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Fixes.SELECTED_PACK_CENTERED_FIX.path()));
        registerGate("iris.fixes.ShaderPackScreenFixMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Fixes.HIDE_GUI_MENU_JUMP_FIX.path()));

        // M1: Sodium/Embeddium AFoP 迁入与重构
        registerGate("sodium.upload.RenderSectionManagerUploadBudgetMixin",
                () -> checkAnyConfig(
                        RetroIrisConfig.Sodium.UPLOAD_BUDGET_ESTIMATION.path(),
                        RetroIrisConfig.Sodium.DEFER_SHADOW_PASS_UPLOADS.path()));
        registerGate("sodium.upload.MinecraftFrameTickMixin",
                () -> checkAnyConfig(
                        RetroIrisConfig.Sodium.UPLOAD_BUDGET_ESTIMATION.path(),
                        RetroIrisConfig.Sodium.FRAME_TIME_STATISTICS.path()));
        registerGate("sodium.sort.ChunkRenderListDistanceSortMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.CHUNK_DISTANCE_SORT.path()));
        registerGate("sodium.sort.VisibleChunkCollectorDistanceSortMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.CHUNK_DISTANCE_SORT.path()));
        registerGate("sodium.sort.RenderSectionManagerSortContextMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.CHUNK_DISTANCE_SORT.path()));
        registerGate("sodium.blit.RenderTargetFastBlitMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.FAST_FRAME_BUFFER_BLIT.path()));
        registerGate("sodium.perf.BlockOcclusionCacheTrapdoorMixin",
                () -> checkAnyConfig(
                        RetroIrisConfig.Sodium.TRAPDOOR_BLOCK_OCCLUSION.path(),
                        RetroIrisConfig.Sodium.SOLID_TRAPDOOR_OPTIMIZATION.path()));
        registerGate("sodium.perf.ChunkBuilderMeshingTaskSolidTrapdoorMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.SOLID_TRAPDOOR_OPTIMIZATION.path()));
        registerGate("iris.perf.SolidTrapdoorIrisReloadMixin",
                () -> checkIrisAndAnyConfig(
                        RetroIrisConfig.Sodium.TRAPDOOR_BLOCK_OCCLUSION.path(),
                        RetroIrisConfig.Sodium.SOLID_TRAPDOOR_OPTIMIZATION.path()));
        registerGate("iris.perf.SolidTrapdoorWorldSettingsMixin",
                () -> checkIrisAndAnyConfig(
                        RetroIrisConfig.Sodium.TRAPDOOR_BLOCK_OCCLUSION.path(),
                        RetroIrisConfig.Sodium.SOLID_TRAPDOOR_OPTIMIZATION.path()));

        // M2: Iris 1.21.1 P0/P1 性能优化与 Bug 修复
        registerGate("iris.perf.TriEqualsPerfMixin",
                () -> checkConfig(RetroIrisConfig.IrisPerf.TRANSFORM_PATCHER_CACHE_AND_PARALLEL_LOAD.path()));
        registerGate("iris.perf.ParametersCacheKeyMixin",
                () -> checkConfig(RetroIrisConfig.IrisPerf.TRANSFORM_PATCHER_CACHE_AND_PARALLEL_LOAD.path()));
        registerGate("iris.perf.TransformPatcherPerfMixin",
                () -> checkConfig(RetroIrisConfig.IrisPerf.TRANSFORM_PATCHER_CACHE_AND_PARALLEL_LOAD.path()));
        registerGate("iris.perf.TransformPatcherEarlyDiscardMixin",
                () -> checkAnyConfig(
                        RetroIrisConfig.IrisPerf.GLSL_EARLY_DISCARD_OPTIMIZATION.path(),
                        RetroIrisConfig.IrisPerf.GLSL_TRANSLUCENT_REFLECTION_EARLY_OUT.path(),
                        RetroIrisConfig.IrisPerf.CUTOUT_DEPTH_PREPASS.path(),
                        RetroIrisConfig.IrisPerf.SOLID_DEPTH_PREPASS.path()));
        registerGate("iris.perf.IrisChunkProgramOverridesZPrepassMixin",
                () -> checkAnyConfig(
                        RetroIrisConfig.IrisPerf.CUTOUT_DEPTH_PREPASS.path(),
                        RetroIrisConfig.IrisPerf.SOLID_DEPTH_PREPASS.path()));
        registerGate("iris.perf.ShadowRendererTranslucentCullMixin",
                () -> checkConfig(RetroIrisConfig.IrisPerf.SHADOW_TRANSLUCENT_BACKFACE_CULL.path()));
        registerGate("iris.perf.ShadowRendererEntityCullMixin", () -> {
            if (!CompatGuard.isIrisPresent()) {
                return "Oculus/Iris (net.irisshaders.iris) not present";
            }
            if (RetroIrisConfig.IrisPerf.SHADOW_SKIP_GLINT.get()
                    || RetroIrisConfig.IrisPerf.SHADOW_ENTITY_SKIP_ZERO_SKY_LIGHT.get()
                    || RetroIrisConfig.IrisPerf.SHADOW_ENTITY_MIN_TEXELS.get() > 0) {
                return null;
            }
            return "disabled in config (irisPerf.shadowSkipGlint, irisPerf.shadowEntitySkipZeroSkyLight, irisPerf.shadowEntityMinTexels)";
        });
        registerGate("iris.perf.FullyBufferedMultiBufferSourceShadowGlintMixin",
                () -> checkIrisAndConfig(RetroIrisConfig.IrisPerf.SHADOW_SKIP_GLINT.path()));
        registerGate("iris.perf.ShadowRendererQuadSortMixin",
                () -> checkIrisAndConfig(RetroIrisConfig.IrisPerf.SHADOW_SKIP_TRANSLUCENT_SORT.path()));
        registerGate("iris.perf.SegmentedBufferBuilderShadowSortMixin",
                () -> checkIrisAndConfig(RetroIrisConfig.IrisPerf.SHADOW_SKIP_TRANSLUCENT_SORT.path()));
        registerGate("perf.BufferBuilderQuadSortMixin",
                () -> checkConfig(RetroIrisConfig.IrisPerf.FLAT_QUAD_SORTING.path()));
        registerGate("iris.perf.ClientLevelSkyColorFastMixin", () -> {
            if (!CompatGuard.isIrisPresent()) {
                return "Oculus/Iris (net.irisshaders.iris) not present";
            }
            if (CompatGuard.hasAfopCubicSamplerMixin() || CompatGuard.hasAfopClientLevelSkyMixin()) {
                return "bypassed for afop sky/cubic sampler mixin";
            }
            return checkConfig(RetroIrisConfig.IrisPerf.FAST_BIOME_SKY_FOG_SAMPLER.path());
        });
        registerGate("iris.perf.FogRendererFastMixin", () -> {
            if (!CompatGuard.isIrisPresent()) {
                return "Oculus/Iris (net.irisshaders.iris) not present";
            }
            if (CompatGuard.hasAfopCubicSamplerMixin() || CompatGuard.hasAfopFogRendererMixin()) {
                return "bypassed for afop fog/cubic sampler mixin";
            }
            return checkConfig(RetroIrisConfig.IrisPerf.FAST_BIOME_SKY_FOG_SAMPLER.path());
        });
        registerGate("sodium.perf.DefaultChunkRendererCutoutAndShadowMixin",
                () -> checkIrisAndAnyConfig(
                        RetroIrisConfig.IrisPerf.CUTOUT_DEPTH_PREPASS.path(),
                        RetroIrisConfig.IrisPerf.SOLID_DEPTH_PREPASS.path(),
                        RetroIrisConfig.IrisPerf.SHADOW_TRANSLUCENT_BACKFACE_CULL.path()));
        registerGate("sodium.perf.RenderSectionManagerCutoutPrepassMixin",
                () -> checkIrisAndAnyConfig(
                        RetroIrisConfig.IrisPerf.CUTOUT_DEPTH_PREPASS.path(),
                        RetroIrisConfig.IrisPerf.SOLID_DEPTH_PREPASS.path()));
        registerGate("iris.perf.IncludeProcessorThreadSafeMixin",
                () -> checkConfig(RetroIrisConfig.IrisPerf.TRANSFORM_PATCHER_CACHE_AND_PARALLEL_LOAD.path()));
        registerGate("iris.perf.ProgramSetParallelMixin",
                () -> checkConfig(RetroIrisConfig.IrisPerf.TRANSFORM_PATCHER_CACHE_AND_PARALLEL_LOAD.path()));
        registerGate("iris.perf.ShaderPackScreenPerfMixin",
                () -> checkConfig(RetroIrisConfig.IrisPerf.SHADER_PACK_SCREEN_NO_DOUBLE_RENDER.path()));
        registerGate("iris.perf.AdvancedShadowCullingFrustumFmaMixin",
                () -> checkConfig(RetroIrisConfig.IrisPerf.SHADOW_FRUSTUM_FMA.path()));
        registerGate("iris.fixes.EntityRenderDispatcherLevelCheckMixin",
                () -> checkConfig(RetroIrisConfig.Fixes.NON_LEVEL_ENTITY_RENDER_TYPE_FIX.path()));
        registerGate("iris.fixes.BlockEntityRenderDispatcherLevelCheckMixin",
                () -> checkConfig(RetroIrisConfig.Fixes.NON_LEVEL_ENTITY_RENDER_TYPE_FIX.path()));
        registerGate("iris.fixes.CompositeStateDepthAccessor",
                () -> checkConfig(RetroIrisConfig.Fixes.NO_DEPTH_TEST_ORDER_FIX.path()));
        registerGate("iris.fixes.RenderStateShardDepthAccessor",
                () -> checkConfig(RetroIrisConfig.Fixes.NO_DEPTH_TEST_ORDER_FIX.path()));
        registerGate("iris.fixes.CompositeRenderTypeDepthOrderMixin",
                () -> checkConfig(RetroIrisConfig.Fixes.NO_DEPTH_TEST_ORDER_FIX.path()));
        registerGate("iris.fixes.SupportedGraphicsModeFabulousMixin",
                () -> checkConfig(RetroIrisConfig.Fixes.FABULOUS_GRAPHICS_DOWNGRADE_FIX.path()));
        registerGate("iris.fixes.TextureTypeRectangleMixin",
                () -> checkConfig(RetroIrisConfig.Fixes.TEXTURE_RECTANGLE_GL_FIX.path()));
        registerGate("iris.fixes.PackShadowDirectivesMipmapMixin",
                () -> checkConfig(RetroIrisConfig.Fixes.SHADOW_MIPMAP_FIX.path()));
        registerGate("iris.fixes.ShadowCompositeRendererMipmapMixin",
                () -> checkConfig(RetroIrisConfig.Fixes.SHADOW_MIPMAP_FIX.path()));
        registerGate("iris.fixes.NormalHelperTangentMixin",
                () -> checkConfig(RetroIrisConfig.Fixes.DEGENERATE_QUAD_TANGENT_FIX.path()));
        registerGate("iris.fixes.XHFPTerrainVertexTangentMixin",
                () -> checkConfig(RetroIrisConfig.Fixes.DEGENERATE_QUAD_TANGENT_FIX.path()));
        registerGate("iris.fixes.BufferBuilderTangentMixin",
                () -> checkConfig(RetroIrisConfig.Fixes.DEGENERATE_QUAD_TANGENT_FIX.path()));
        registerGate("iris.fixes.RawData1DBoundsMixin",
                () -> checkConfig(RetroIrisConfig.Fixes.CUSTOM_TEXTURE_BOUNDS_FIX.path()));
        registerGate("iris.fixes.RawData2DBoundsMixin",
                () -> checkConfig(RetroIrisConfig.Fixes.CUSTOM_TEXTURE_BOUNDS_FIX.path()));
        registerGate("iris.fixes.RawData3DBoundsMixin",
                () -> checkConfig(RetroIrisConfig.Fixes.CUSTOM_TEXTURE_BOUNDS_FIX.path()));
        registerGate("iris.fixes.IrisSamplersDepthTex2Mixin",
                () -> checkConfig(RetroIrisConfig.Fixes.GBUFFERS_DEPTH_TEX2_FIX.path()));
        registerGate("iris.fixes.ShaderSynthesizerTextureMatMixin",
                () -> checkConfig(RetroIrisConfig.Fixes.MISC_RENDERING_FIXES.path()));

        // M2: IrisAdditions 核心特性与维度自动匹配
        registerGate("iris.features.FeatureFlagsMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.SKY_AND_WEATHER_PROPERTIES.path()));
        registerGate("iris.features.ShaderPropertiesMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.SKY_AND_WEATHER_PROPERTIES.path()));
        registerGate("iris.features.PackDirectivesMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.SKY_AND_WEATHER_PROPERTIES.path()));
        registerGate("iris.features.IrisRenderingPipelineMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.SKY_AND_WEATHER_PROPERTIES.path()));
        registerGate("iris.features.LevelRendererSkyWeatherMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.SKY_AND_WEATHER_PROPERTIES.path()));
        registerGate("iris.features.PackRenderTargetDirectivesMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.MORE_COLOR_BUFFERS.path()));
        registerGate("iris.features.ShaderPropertiesStorageBufferMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.MORE_STORAGE_BUFFERS.path()));
        registerGate("iris.uniforms.CommonUniformsBackportMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.UNIFORM_BACKPORTS.path()));
        registerGate("iris.uniforms.BiomeAmbientSoundsHandlerMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.UNIFORM_BACKPORTS.path()));
        registerGate("iris.uniforms.LocalPlayerAccessor",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.UNIFORM_BACKPORTS.path()));
        registerGate("iris.uniforms.TextureStateAccessor",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.UNIFORM_BACKPORTS.path()));
        registerGate("iris.uniforms.GameRendererInvoker",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.UNIFORM_BACKPORTS.path()));
        registerGate("iris.uniforms.PBRTextureManagerMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.UNIFORM_BACKPORTS.path()));
        registerGate("iris.uniforms.IrisReloadMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.UNIFORM_BACKPORTS.path()));
        registerGate("iris.features.DHTerrainTransformerMixin",
                () -> checkDh33PlusNoIrisAdditions(RetroIrisConfig.Features.DISTANT_HORIZONS_TEXTURES_SUPPORT.path()));
        registerGate("iris.features.DHGenericTransformerMixin",
                () -> checkDh33PlusNoIrisAdditions(RetroIrisConfig.Features.DISTANT_HORIZONS_TEXTURES_SUPPORT.path()));
        registerGate("iris.features.IrisLodRenderProgramMixin",
                () -> checkDh33PlusNoIrisAdditions(RetroIrisConfig.Features.DISTANT_HORIZONS_TEXTURES_SUPPORT.path()));
        registerGate("iris.features.EntityIdRenderDispatcherMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.ENTITY_ID_BACKPORTS.path()));
        registerGate("iris.features.EntityIdRendererMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.ENTITY_ID_BACKPORTS.path()));
        registerGate("iris.features.EntityIdDragonBeamMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.ENTITY_ID_BACKPORTS.path()));
        registerGate("iris.features.ShaderPackDimensionAccessor",
                () -> checkConfig(RetroIrisConfig.Features.CUSTOM_DIMENSION_AUTO_MATCH.path()));
        registerGate("iris.features.IrisDimensionMatchMixin",
                () -> checkConfig(RetroIrisConfig.Features.CUSTOM_DIMENSION_AUTO_MATCH.path()));

        // M3: Sodium 1.21.1 P0 优化与底层修复移植
        registerGate("sodium.perf.GlStateManagerViewportMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.GL_VIEWPORT_CACHE.path()));
        registerGate("sodium.perf.OcclusionCullerAngularMixin",
                () -> checkNoFlerovium(RetroIrisConfig.Sodium.ANGULAR_OCCLUSION_CULLING.path()));
        registerGate("sodium.perf.RenderSectionManagerDirtyGraphMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.SKIP_UNCHANGED_RENDER_SECTION_DIRTY.path()));
        registerGate("sodium.perf.SingleQuadParticleNoQuatMixin",
                () -> checkNoFlerovium(RetroIrisConfig.Sodium.PARTICLE_QUATERNION_ELIMINATION.path()));
        registerGate("sodium.perf.SimpleFrustumUnrollMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.SIMPLE_FRUSTUM_UNROLL.path()));
        registerGate("sodium.fixes.OcclusionCullerAboveWorldMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.ABOVE_WORLD_OCCLUSION_FIX.path()));
        registerGate("sodium.fixes.FluidRendererWaterloggedMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.WATERLOGGED_FLUID_CULL_FIX.path()));
        registerGate("sodium.fixes.AoFaceDataLightFixMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.LIGHT_SOURCE_AO_FIX.path()));
        registerGate("sodium.fixes.GlFenceSyncMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.GL_SYNC_AND_MEMORY_SAFETY_FIXES.path()));
        registerGate("sodium.fixes.MappedStagingBufferDeleteMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.GL_SYNC_AND_MEMORY_SAFETY_FIXES.path()));
        registerGate("sodium.fixes.GlBufferArenaCapacityMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.GL_SYNC_AND_MEMORY_SAFETY_FIXES.path()));
        registerGate("sodium.fixes.NativeBufferAtomicMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.GL_SYNC_AND_MEMORY_SAFETY_FIXES.path()));
        registerGate("sodium.fixes.SpriteCoordinateExpanderMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.GL_SYNC_AND_MEMORY_SAFETY_FIXES.path()));
        registerGate("sodium.fixes.DefaultChunkRendererNullResourceMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.GL_SYNC_AND_MEMORY_SAFETY_FIXES.path()));
        registerGate("sodium.fixes.BakedQuadNormalFaceMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.GL_SYNC_AND_MEMORY_SAFETY_FIXES.path()));
        registerGate("sodium.fixes.ChunkRenderDispatcherIdleBuffersFixMixin",
                () -> checkSodiumAndConfig(RetroIrisConfig.Sodium.CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX.path()));

        // M4: RenderRegion Draw Batch 双缓存、UI 便利性、截图隐写与实时参数
        registerGate("sodium.perf.RenderRegionBatchCacheMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.RENDER_REGION_DRAW_BATCH_CACHE.path()));
        registerGate("sodium.perf.SectionRenderDataStorageVersionMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.RENDER_REGION_DRAW_BATCH_CACHE.path()));
        registerGate("sodium.perf.ChunkRenderListSnapshotMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.RENDER_REGION_DRAW_BATCH_CACHE.path()));
        registerGate("sodium.perf.DefaultChunkRendererBatchCacheMixin",
                () -> checkConfig(RetroIrisConfig.Sodium.RENDER_REGION_DRAW_BATCH_CACHE.path()));
        registerGate("sodium.perf.RenderRegionManagerAccessor",
                () -> checkIrisAndConfig(RetroIrisConfig.Sodium.SHADOW_PASS_FAST_CULLING.path()));
        registerGate("sodium.perf.RenderRegionSectionsAccessor",
                () -> checkIrisAndConfig(RetroIrisConfig.Sodium.SHADOW_PASS_FAST_CULLING.path()));
        registerGate("sodium.perf.ViewportFrustumAccessor",
                () -> checkIrisAndConfig(RetroIrisConfig.Sodium.SHADOW_PASS_FAST_CULLING.path()));
        registerGate("sodium.perf.RenderRegionNonEmptyMaskMixin",
                () -> checkIrisAndConfig(RetroIrisConfig.Sodium.SHADOW_PASS_FAST_CULLING.path()));
        registerGate("sodium.perf.RenderSectionNonEmptyMaskMixin",
                () -> checkIrisAndConfig(RetroIrisConfig.Sodium.SHADOW_PASS_FAST_CULLING.path()));
        registerGate("sodium.perf.VisibleChunkCollectorListsAccessor",
                () -> checkIrisAndConfig(RetroIrisConfig.Sodium.SHADOW_PASS_FAST_CULLING.path()));
        registerGate("iris.perf.BoxCullerAccessor",
                () -> checkIrisAndConfig(RetroIrisConfig.Sodium.SHADOW_PASS_FAST_CULLING.path()));
        registerGate("iris.perf.AdvancedShadowCullingFrustumAccessor",
                () -> checkIrisAndConfig(RetroIrisConfig.Sodium.SHADOW_PASS_FAST_CULLING.path()));
        registerGate("iris.perf.ReversedShadowFrustumAccessor",
                () -> checkIrisAndConfig(RetroIrisConfig.Sodium.SHADOW_PASS_FAST_CULLING.path()));
        registerGate("iris.perf.BoxCullingFrustumAccessor",
                () -> checkIrisAndConfig(RetroIrisConfig.Sodium.SHADOW_PASS_FAST_CULLING.path()));
        registerGate("sodium.perf.RenderSectionManagerShadowCullMixin",
                () -> checkIrisAndConfig(RetroIrisConfig.Sodium.SHADOW_PASS_FAST_CULLING.path()));

        registerGate("iris.features.ShaderPackScreenFeatureMixin",
                () -> checkNoIrisAdditionsAny(
                        RetroIrisConfig.Features.HIDE_GUI_KEYBIND.path(),
                        RetroIrisConfig.Features.SHORTER_HOVER_TIME.path(),
                        RetroIrisConfig.Features.DROP_SETTINGS_IN_SELECTION_SCREEN.path(),
                        RetroIrisConfig.Features.SHADER_SETTINGS_IN_SCREENSHOTS.path()));
        registerGate("iris.features.ScreenshotSettingsMixin",
                () -> checkNoIrisAdditionsOrEuphoria110(RetroIrisConfig.Features.SHADER_SETTINGS_IN_SCREENSHOTS.path()));
        registerGate("iris.features.RealtimeIrisInvoker",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.REALTIME_SETTINGS.path()));
        registerGate("iris.features.RealtimeShaderPackMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.REALTIME_SETTINGS.path()));
        registerGate("iris.features.RealtimeOptionAnnotatedSourceMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.REALTIME_SETTINGS.path()));
        registerGate("iris.features.RealtimeCommonUniformsMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.REALTIME_SETTINGS.path()));
        registerGate("iris.features.RealtimeOptionMenuElementMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.REALTIME_SETTINGS.path()));
        registerGate("iris.features.RealtimeBooleanWidgetMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.REALTIME_SETTINGS.path()));
        registerGate("iris.features.RealtimeStringWidgetMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.REALTIME_SETTINGS.path()));
        registerGate("iris.features.RealtimeSliderWidgetMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.REALTIME_SETTINGS.path()));
        registerGate("iris.features.RealtimeShaderPackScreenMixin",
                () -> checkNoIrisAdditions(RetroIrisConfig.Features.REALTIME_SETTINGS.path()));
    }

    private static String checkNoIrisAdditions(String configPath) {
        if (CompatGuard.isIrisAdditionsPresent()) {
            return "bypassed for iris_additions";
        }
        return checkConfig(configPath);
    }

    private static String checkNoIrisAdditionsAny(String... configPaths) {
        if (CompatGuard.isIrisAdditionsPresent()) {
            return "bypassed for iris_additions";
        }
        return checkAnyConfig(configPaths);
    }

    private static String checkNoIrisAdditionsOrEuphoria110(String configPath) {
        if (CompatGuard.isIrisAdditionsPresent()) {
            return "bypassed for iris_additions";
        }
        return checkNoEuphoria110(configPath);
    }

    private static String checkDh33PlusNoIrisAdditions(String configPath) {
        if (CompatGuard.isIrisAdditionsPresent()) {
            return "bypassed for iris_additions";
        }
        return checkDh33Plus(configPath);
    }

    private static String checkNoFlerovium(String configPath) {
        if (CompatGuard.isFleroviumPresent()) {
            return "bypassed for flerovium";
        }
        return checkConfig(configPath);
    }

    private static String checkAnyConfig(String... configPaths) {
        for (String path : configPaths) {
            if (RetroIrisConfig.isEnabled(path)) {
                return null;
            }
        }
        return "disabled in config (" + String.join(", ", configPaths) + ")";
    }

    private static void registerGate(String relativeName, Supplier<String> skipReasonSupplier) {
        MIXIN_GATES.put(relativeName, skipReasonSupplier);
    }

    private static String checkConfig(String configPath) {
        return RetroIrisConfig.isEnabled(configPath) ? null : "disabled in config (" + configPath + ")";
    }

    private static String checkNoEuphoria110(String configPath) {
        if (CompatGuard.isEuphoriaPatcher110Plus()) {
            return "bypassed for euphoria_patcher >= 1.10.0";
        }
        return checkConfig(configPath);
    }

    private static String checkDh33Plus(String configPath) {
        if (!CompatGuard.isDh33Plus()) {
            return "requires Distant Horizons >= 3.3.0";
        }
        return checkConfig(configPath);
    }

    private static String checkIrisAndConfig(String configPath) {
        if (!CompatGuard.isIrisPresent()) {
            return "Oculus/Iris (net.irisshaders.iris) not present";
        }
        return checkConfig(configPath);
    }

    private static String checkSodiumAndConfig(String configPath) {
        if (!CompatGuard.isSodiumPresent()) {
            return "Embeddium/Sodium not present";
        }
        return checkConfig(configPath);
    }

    private static String checkIrisAndAnyConfig(String... configPaths) {
        if (!CompatGuard.isIrisPresent()) {
            return "Oculus/Iris (net.irisshaders.iris) not present";
        }
        return checkAnyConfig(configPaths);
    }

    @Override
    public void onLoad(String mixinPackage) {
        CompatGuard.init(RetroIrisMixinPlugin.class.getClassLoader());
        RetroIrisConfig.preloadForMixin();
        CompatGuard.logDiagnostics();
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String relative = mixinClassName.startsWith(MIXIN_PACKAGE_PREFIX)
                ? mixinClassName.substring(MIXIN_PACKAGE_PREFIX.length())
                : mixinClassName;

        String skipReason = evaluateSkipReason(relative);
        if (skipReason != null) {
            SKIPPED_MIXINS.put(relative, skipReason);
            LOGGER.info("[RetroIris] Skipping mixin {}: {}", relative, skipReason);
            return false;
        }

        APPLIED_MIXINS.add(relative);
        if (targetClassName != null && !targetClassName.isEmpty()) {
            APPLIED_TARGETS.add(targetClassName);
        }
        return true;
    }

    private String evaluateSkipReason(String relative) {
        if (relative.startsWith("iris.") && !CompatGuard.isIrisPresent()) {
            return "Oculus/Iris (net.irisshaders.iris) not present";
        }
        if (relative.startsWith("sodium.") && !CompatGuard.isSodiumPresent()) {
            return "Embeddium/Sodium not present";
        }
        Supplier<String> gate = MIXIN_GATES.get(relative);
        return gate != null ? gate.get() : null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    public static Set<String> getAppliedTargets() {
        return Collections.unmodifiableSet(new java.util.TreeSet<>(APPLIED_TARGETS));
    }

    public static String getPolicySummary() {
        return "applied=" + APPLIED_MIXINS.size() + ", skipped=" + SKIPPED_MIXINS.size()
                + (SKIPPED_MIXINS.isEmpty() ? "" : " " + Collections.unmodifiableMap(SKIPPED_MIXINS));
    }
}
