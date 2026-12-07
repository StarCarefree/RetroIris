package cn.star.retroiris.config;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.mojang.logging.LogUtils;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class RetroIrisConfig {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String CONFIG_FILE_NAME = "retroiris-client.toml";

    private static final Map<String, BoolOption> BOOL_OPTIONS = new LinkedHashMap<>();
    private static final Map<String, IntOption> INT_OPTIONS = new LinkedHashMap<>();

    public static final ForgeConfigSpec SPEC;
    private static volatile boolean preloaded;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        General.init(builder);
        Fixes.init(builder);
        Features.init(builder);
        IrisPerf.init(builder);
        Sodium.init(builder);
        Experimental.init(builder);
        SPEC = builder.build();
    }

    private RetroIrisConfig() {
    }

    public static void preloadForMixin() {
        if (preloaded) {
            return;
        }
        synchronized (RetroIrisConfig.class) {
            if (preloaded) {
                return;
            }
            Path configPath;
            try {
                configPath = FMLPaths.CONFIGDIR.get().resolve(CONFIG_FILE_NAME);
            } catch (Throwable t) {
                preloaded = true;
                return;
            }

            if (Files.isRegularFile(configPath)) {
                try (CommentedFileConfig cfg = CommentedFileConfig.builder(configPath, TomlFormat.instance()).build()) {
                    cfg.load();
                    for (BoolOption option : BOOL_OPTIONS.values()) {
                        Object raw = cfg.get(option.path);
                        if (raw instanceof Boolean value) {
                            option.value = value;
                        }
                    }
                    for (IntOption option : INT_OPTIONS.values()) {
                        Object raw = cfg.get(option.path);
                        if (raw instanceof Number num) {
                            option.clampAndSet(num.intValue());
                        }
                    }
                } catch (Throwable t) {
                    LOGGER.warn("[RetroIris] Failed to preload {}, falling back to defaults: {}", configPath, t.getMessage());
                }
            }
            preloaded = true;
        }
    }

    public static void onConfigEvent(ModConfigEvent event) {
        if (event.getConfig().getSpec() != SPEC) {
            return;
        }
        for (BoolOption option : BOOL_OPTIONS.values()) {
            option.value = option.specValue.get();
        }
        for (IntOption option : INT_OPTIONS.values()) {
            option.value = option.specValue.get();
        }
    }

    public static boolean isEnabled(String path) {
        BoolOption option = BOOL_OPTIONS.get(path);
        return option != null && option.get();
    }

    private static BoolOption defineBool(ForgeConfigSpec.Builder builder, String section, String key, boolean defaultVal, String comment) {
        String fullPath = section + "." + key;
        ForgeConfigSpec.BooleanValue specVal = builder.comment(comment).define(key, defaultVal);
        BoolOption option = new BoolOption(fullPath, defaultVal, specVal);
        BOOL_OPTIONS.put(fullPath, option);
        return option;
    }

    private static IntOption defineInt(ForgeConfigSpec.Builder builder, String section, String key, int defaultVal, int min, int max, String comment) {
        String fullPath = section + "." + key;
        ForgeConfigSpec.IntValue specVal = builder.comment(comment).defineInRange(key, defaultVal, min, max);
        IntOption option = new IntOption(fullPath, defaultVal, min, max, specVal);
        INT_OPTIONS.put(fullPath, option);
        return option;
    }

    public static final class BoolOption {
        private final String path;
        private final ForgeConfigSpec.BooleanValue specValue;
        private volatile boolean value;

        private BoolOption(String path, boolean defaultVal, ForgeConfigSpec.BooleanValue specValue) {
            this.path = path;
            this.value = defaultVal;
            this.specValue = specValue;
        }

        public boolean get() {
            return value;
        }

        public String path() {
            return path;
        }
    }

    public static final class IntOption {
        private final String path;
        private final int min;
        private final int max;
        private final ForgeConfigSpec.IntValue specValue;
        private volatile int value;

        private IntOption(String path, int defaultVal, int min, int max, ForgeConfigSpec.IntValue specValue) {
            this.path = path;
            this.value = defaultVal;
            this.min = min;
            this.max = max;
            this.specValue = specValue;
        }

        private void clampAndSet(int raw) {
            this.value = Math.max(min, Math.min(max, raw));
        }

        public int get() {
            return value;
        }

        public String path() {
            return path;
        }
    }

    public static final class General {
        public static BoolOption IS_IRIS_ADDITIONS;

        private static void init(ForgeConfigSpec.Builder builder) {
            builder.push("general");
            IS_IRIS_ADDITIONS = defineBool(builder, "general", "isIrisAdditions", true,
                    "Expose IS_IRIS_ADDITIONS macro for shaderpacks expecting IrisAdditions.");
            builder.pop();
        }
    }

    public static final class Fixes {
        public static BoolOption AT_MID_BLOCK_HIGH_COORDINATES_FIX;
        public static BoolOption BLOCK_ATLAS_MIPMAPS_FIX;
        public static BoolOption HELD_LIGHT_LEVEL_FIX;
        public static BoolOption FOLDER_PACK_CHECK_FIX;
        public static BoolOption AMD_VRAM_CHECK_FIX;
        public static BoolOption ID_MAP_EMPTY_ENTRY_FIX;
        public static BoolOption SELECTED_PACK_CENTERED_FIX;
        public static BoolOption HIDE_GUI_MENU_JUMP_FIX;

        public static BoolOption NON_LEVEL_ENTITY_RENDER_TYPE_FIX;
        public static BoolOption MISSING_BLOCK_TAG_FIX;
        public static BoolOption NO_DEPTH_TEST_ORDER_FIX;
        public static BoolOption FABULOUS_GRAPHICS_DOWNGRADE_FIX;
        public static BoolOption TEXTURE_RECTANGLE_GL_FIX;
        public static BoolOption NON_QUAD_BUFFER_BOUNDS_FIX;
        public static BoolOption SHADOW_MIPMAP_FIX;
        public static BoolOption DEGENERATE_QUAD_TANGENT_FIX;
        public static BoolOption CUSTOM_TEXTURE_BOUNDS_FIX;
        public static BoolOption GBUFFERS_DEPTH_TEX2_FIX;
        public static BoolOption MISC_RENDERING_FIXES;

        private static void init(ForgeConfigSpec.Builder builder) {
            builder.push("fixes");
            AT_MID_BLOCK_HIGH_COORDINATES_FIX = defineBool(builder, "fixes", "atMidBlockHighCoordinatesFix", true,
                    "Mask at_midBlock local offsets to prevent high-coordinate overflow.");
            BLOCK_ATLAS_MIPMAPS_FIX = defineBool(builder, "fixes", "blockAtlasMipmapsFix", true,
                    "Preserve block atlas mipmaps when custom textures resolve atlases.");
            HELD_LIGHT_LEVEL_FIX = defineBool(builder, "fixes", "heldLightLevelFix", true,
                    "Resolve BlockStateTag properties for dynamic held block light levels.");
            FOLDER_PACK_CHECK_FIX = defineBool(builder, "fixes", "folderPackCheckFix", true,
                    "Check folder shaderpack validity in O(1) via shaders directory presence.");
            AMD_VRAM_CHECK_FIX = defineBool(builder, "fixes", "amdVramCheckFix", true,
                    "Use GL_ATI_meminfo fallback for VRAM detection on AMD GPUs.");
            ID_MAP_EMPTY_ENTRY_FIX = defineBool(builder, "fixes", "idMapEmptyEntryFix", true,
                    "Skip blank entries in IdMap properties and summarize once.");
            SELECTED_PACK_CENTERED_FIX = defineBool(builder, "fixes", "selectedPackCenteredFix", true,
                    "Center scroll on selected shaderpack when refreshing the list.");
            HIDE_GUI_MENU_JUMP_FIX = defineBool(builder, "fixes", "hideGUIMenuJumpFix", true,
                    "Preserve navigation submenu state across pack reload/apply.");

            NON_LEVEL_ENTITY_RENDER_TYPE_FIX = defineBool(builder, "fixes", "nonLevelEntityRenderTypeFix", true,
                    "Avoid wrapping entity/block-entity RenderTypes outside level rendering.");
            MISSING_BLOCK_TAG_FIX = defineBool(builder, "fixes", "missingBlockTagFix", true,
                    "Prevent crash when block.properties references a missing mod block tag.");
            NO_DEPTH_TEST_ORDER_FIX = defineBool(builder, "fixes", "noDepthTestOrderFix", true,
                    "Sort NO_DEPTH_TEST composite render types last as WATER_MASK.");
            FABULOUS_GRAPHICS_DOWNGRADE_FIX = defineBool(builder, "fixes", "fabulousGraphicsDowngradeFix", true,
                    "Downgrade Fabulous graphics mode to Fancy instead of throwing.");
            TEXTURE_RECTANGLE_GL_FIX = defineBool(builder, "fixes", "textureRectangleGlFix", true,
                    "Fix TextureType.TEXTURE_RECTANGLE GL target constant.");
            NON_QUAD_BUFFER_BOUNDS_FIX = defineBool(builder, "fixes", "nonQuadBufferBoundsFix", true,
                    "Skip vertex pointer tracking for non-quad/triangle primitives.");
            SHADOW_MIPMAP_FIX = defineBool(builder, "fixes", "shadowMipmapFix", true,
                    "Backport shadowcolor mipmap/nearest and shadowtex mipmap sampler fixes.");
            DEGENERATE_QUAD_TANGENT_FIX = defineBool(builder, "fixes", "degenerateQuadTangentFix", true,
                    "Fallback tangent calculation on degenerate terrain quads.");
            CUSTOM_TEXTURE_BOUNDS_FIX = defineBool(builder, "fixes", "customTextureBoundsFix", true,
                    "Validate raw custom texture data length before OpenGL upload.");
            GBUFFERS_DEPTH_TEX2_FIX = defineBool(builder, "fixes", "gbuffersDepthTex2Fix", true,
                    "Expose depthtex2 sampler to gbuffers programs.");
            MISC_RENDERING_FIXES = defineBool(builder, "fixes", "miscRenderingFixes", true,
                    "Miscellaneous Iris 1.21.1 compatibility fixes (ShaderSynthesizer, RenderType.draw, RGB10_A2UI, DHCompat).");
            builder.pop();
        }
    }

    public static final class Features {
        public static BoolOption SKY_AND_WEATHER_PROPERTIES;
        public static BoolOption MORE_COLOR_BUFFERS;
        public static BoolOption MORE_STORAGE_BUFFERS;
        public static BoolOption UNIFORM_BACKPORTS;
        public static BoolOption DISTANT_HORIZONS_TEXTURES_SUPPORT;
        public static BoolOption ENTITY_ID_BACKPORTS;
        public static BoolOption CUSTOM_DIMENSION_AUTO_MATCH;

        public static BoolOption HIDE_GUI_KEYBIND;
        public static BoolOption SHORTER_HOVER_TIME;
        public static BoolOption DROP_SETTINGS_IN_SELECTION_SCREEN;
        public static BoolOption SHADER_SETTINGS_IN_SCREENSHOTS;
        public static BoolOption REALTIME_SETTINGS;

        private static void init(ForgeConfigSpec.Builder builder) {
            builder.push("features");
            SKY_AND_WEATHER_PROPERTIES = defineBool(builder, "features", "skyAndWeatherProperties", true,
                    "Allow shaderpacks to disable vanilla sky, stars, weather, and weather particles.");
            MORE_COLOR_BUFFERS = defineBool(builder, "features", "moreColorBuffers", true,
                    "Raise maximum shader color buffers from 16 to 32 (requires restart).");
            MORE_STORAGE_BUFFERS = defineBool(builder, "features", "moreStorageBuffers", true,
                    "Raise maximum shader storage buffers (SSBO) from 8 to 12.");
            UNIFORM_BACKPORTS = defineBool(builder, "features", "uniformBackports", true,
                    "Backport 15 modern Iris uniforms and expose corresponding macros.");
            DISTANT_HORIZONS_TEXTURES_SUPPORT = defineBool(builder, "features", "distantHorizonsTexturesSupport", true,
                    "Enable Distant Horizons 3.3.0+ block texture atlas shader support.");
            ENTITY_ID_BACKPORTS = defineBool(builder, "features", "entityIdBackports", true,
                    "Backport missing hardcoded entity IDs (current_player, end_crystal_beam, name_tag, dragon_death_rays).");
            CUSTOM_DIMENSION_AUTO_MATCH = defineBool(builder, "features", "customDimensionAutoMatch", true,
                    "Fallback unmapped custom dimensions to nether/end shaders via dimension effects.");

            HIDE_GUI_KEYBIND = defineBool(builder, "features", "hideGUIKeybind", true,
                    "Toggle GUI visibility in ShaderPackScreen with F1.");
            SHORTER_HOVER_TIME = defineBool(builder, "features", "shorterHoverTime", true,
                    "Reduce tooltip hover delay in ShaderPackScreen to 10 ticks.");
            DROP_SETTINGS_IN_SELECTION_SCREEN = defineBool(builder, "features", "dropSettingsInSelectionScreen", true,
                    "Allow dragging .txt shader settings files onto the pack selection screen.");
            SHADER_SETTINGS_IN_SCREENSHOTS = defineBool(builder, "features", "shaderSettingsInScreenshots", true,
                    "Embed and import shader settings in PNG screenshots via LSB steganography.");
            REALTIME_SETTINGS = defineBool(builder, "features", "realtimeSettings", true,
                    "Support shaders/realtime.properties dynamic uniforms without pipeline reload.");
            builder.pop();
        }
    }

    public static final class IrisPerf {
        public static BoolOption FRAME_CONTEXT_UNIFORM_CACHE;
        public static BoolOption END_BATCH_HOIST_CLEAR_TIME;
        public static BoolOption TRANSFORM_PATCHER_CACHE_AND_PARALLEL_LOAD;
        public static BoolOption SHADER_PACK_SCREEN_NO_DOUBLE_RENDER;
        public static BoolOption SHADOW_FRUSTUM_FMA;
        public static BoolOption SEGMENTED_BUFFER_ON_DEMAND_SIZE;
        public static BoolOption GLSL_EARLY_DISCARD_OPTIMIZATION;
        public static BoolOption CUTOUT_DEPTH_PREPASS;
        public static BoolOption SOLID_DEPTH_PREPASS;
        public static BoolOption GLSL_TRANSLUCENT_REFLECTION_EARLY_OUT;
        public static BoolOption SHADOW_TRANSLUCENT_BACKFACE_CULL;
        public static BoolOption SHADOW_SKIP_GLINT;
        public static BoolOption SHADOW_ENTITY_SKIP_ZERO_SKY_LIGHT;
        public static IntOption SHADOW_ENTITY_MIN_TEXELS;
        public static IntOption SHADOW_ENTITY_CULL_MIN_DISTANCE;
        public static BoolOption FLAT_QUAD_SORTING;
        public static BoolOption SHADOW_SKIP_TRANSLUCENT_SORT;
        public static BoolOption FAST_BIOME_SKY_FOG_SAMPLER;

        private static void init(ForgeConfigSpec.Builder builder) {
            builder.push("irisPerf");
            FRAME_CONTEXT_UNIFORM_CACHE = defineBool(builder, "irisPerf", "frameContextUniformCache", true,
                    "Cache view-independent common uniforms once per frame across passes.");
            END_BATCH_HOIST_CLEAR_TIME = defineBool(builder, "irisPerf", "endBatchHoistClearTime", true,
                    "Hoist getTargetClearTime() out of the builder loop in FullyBufferedMultiBufferSource.endBatch.");
            TRANSFORM_PATCHER_CACHE_AND_PARALLEL_LOAD = defineBool(builder, "irisPerf", "transformPatcherCacheAndParallelLoad", true,
                    "Fix Tri/Parameters AST cache keys and load ProgramSet shaders in parallel.");
            SHADER_PACK_SCREEN_NO_DOUBLE_RENDER = defineBool(builder, "irisPerf", "shaderPackScreenNoDoubleRender", true,
                    "Eliminate redundant double list rendering in ShaderPackScreen.");
            SHADOW_FRUSTUM_FMA = defineBool(builder, "irisPerf", "shadowFrustumFma", true,
                    "Use hardware FMA acceleration for AdvancedShadowCullingFrustum.");
            SEGMENTED_BUFFER_ON_DEMAND_SIZE = defineBool(builder, "irisPerf", "segmentedBufferOnDemandSize", true,
                    "Allocate SegmentedBufferBuilder buffers using RenderType.bufferSize().");
            GLSL_EARLY_DISCARD_OPTIMIZATION = defineBool(builder, "irisPerf", "glslEarlyDiscardOptimization", true,
                    "Hoist safe cutout alpha discard and shadow water vertex discard earlier.");
            CUTOUT_DEPTH_PREPASS = defineBool(builder, "irisPerf", "cutoutDepthPrepass", true,
                    "Run a lightweight depth prepass for forward-lit cutout terrain to eliminate overdraw.");
            SOLID_DEPTH_PREPASS = defineBool(builder, "irisPerf", "solidDepthPrepass", true,
                    "Run a lightweight depth prepass for forward-lit solid terrain to eliminate overdraw.");
            GLSL_TRANSLUCENT_REFLECTION_EARLY_OUT = defineBool(builder, "irisPerf", "glslTranslucentReflectionEarlyOut", true,
                    "Short-circuit zero-contribution sky/cloud reflection work in translucent terrain shaders.");
            SHADOW_TRANSLUCENT_BACKFACE_CULL = defineBool(builder, "irisPerf", "shadowTranslucentBackfaceCull", true,
                    "Enable hardware backface culling for translucent terrain during standard shadow pass.");
            SHADOW_SKIP_GLINT = defineBool(builder, "irisPerf", "shadowSkipGlint", true,
                    "Skip glint overlay RenderTypes during non-voxelized shadow pass (strictly lossless).");
            SHADOW_ENTITY_SKIP_ZERO_SKY_LIGHT = defineBool(builder, "irisPerf", "shadowEntitySkipZeroSkyLight", true,
                    "Cull small/medium entities in completely enclosed zero-skylight spaces during non-voxelized shadow pass.");
            SHADOW_ENTITY_MIN_TEXELS = defineInt(builder, "irisPerf", "shadowEntityMinTexels", 2, 0, 8,
                    "Minimum shadow-map texel footprint for distant small entities during orthogonal shadow pass (0 disables).");
            SHADOW_ENTITY_CULL_MIN_DISTANCE = defineInt(builder, "irisPerf", "shadowEntityCullMinDistance", 16, 8, 64,
                    "Minimum distance in blocks before shadow entity culling applies.");
            FLAT_QUAD_SORTING = defineBool(builder, "irisPerf", "flatQuadSorting", true,
                    "Use zero-allocation flat float array centroids and reusable sort buffers in BufferBuilder quad sorting.");
            SHADOW_SKIP_TRANSLUCENT_SORT = defineBool(builder, "irisPerf", "shadowSkipTranslucentSort", true,
                    "Skip translucent quad sorting during shadow pass when shader blending is provably disabled.");
            FAST_BIOME_SKY_FOG_SAMPLER = defineBool(builder, "irisPerf", "fastBiomeSkyFogSampler", true,
                    "Use zero-allocation cubic biome color sampling for sky and fog when Oculus/Mekalus disables Embeddium sky mixins.");
            builder.pop();
        }
    }

    public static final class Sodium {
        public static BoolOption UPLOAD_BUDGET_ESTIMATION;
        public static BoolOption DEFER_SHADOW_PASS_UPLOADS;
        public static BoolOption CHUNK_DISTANCE_SORT;
        public static BoolOption FAST_FRAME_BUFFER_BLIT;
        public static BoolOption FRAME_TIME_STATISTICS;
        public static BoolOption FRAME_TIME_IN_F3;
        public static BoolOption TRAPDOOR_BLOCK_OCCLUSION;
        public static BoolOption SOLID_TRAPDOOR_OPTIMIZATION;

        public static BoolOption GL_VIEWPORT_CACHE;
        public static BoolOption ANGULAR_OCCLUSION_CULLING;
        public static BoolOption SKIP_UNCHANGED_RENDER_SECTION_DIRTY;
        public static BoolOption PARTICLE_QUATERNION_ELIMINATION;
        public static BoolOption SIMPLE_FRUSTUM_UNROLL;
        public static BoolOption ABOVE_WORLD_OCCLUSION_FIX;
        public static BoolOption SKIP_ZERO_BIOME_BLEND;
        public static BoolOption WATERLOGGED_FLUID_CULL_FIX;
        public static BoolOption LIGHT_SOURCE_AO_FIX;
        public static BoolOption GL_SYNC_AND_MEMORY_SAFETY_FIXES;
        public static BoolOption CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX;

        public static BoolOption RENDER_REGION_DRAW_BATCH_CACHE;
        public static BoolOption SHADOW_PASS_FAST_CULLING;

        private static void init(ForgeConfigSpec.Builder builder) {
            builder.push("sodium");
            UPLOAD_BUDGET_ESTIMATION = defineBool(builder, "sodium", "uploadBudgetEstimation", true,
                    "Use Sodium 0.8 2D linear regression upload budget estimation.");
            DEFER_SHADOW_PASS_UPLOADS = defineBool(builder, "sodium", "deferShadowPassUploads", true,
                    "Defer chunk mesh uploads during shadow pass.");
            CHUNK_DISTANCE_SORT = defineBool(builder, "sodium", "chunkDistanceSort", true,
                    "Sort chunk regions and sections by distance using counting sort.");
            FAST_FRAME_BUFFER_BLIT = defineBool(builder, "sodium", "fastFrameBufferBlit", true,
                    "Use hardware glBlitFramebuffer with Intel Gen 7.5 and legacy GL driver fallback.");
            FRAME_TIME_STATISTICS = defineBool(builder, "sodium", "frameTimeStatistics", true,
                    "Collect frame time p50/p98/p99.5 statistics.");
            FRAME_TIME_IN_F3 = defineBool(builder, "sodium", "frameTimeInF3", false,
                    "Append frame time percentiles to the F3 debug screen.");
            TRAPDOOR_BLOCK_OCCLUSION = defineBool(builder, "sodium", "trapdoorBlockOcclusion", true,
                    "Cull hidden narrow faces between adjacent standard trapdoors.");
            SOLID_TRAPDOOR_OPTIMIZATION = defineBool(builder, "sodium", "solidTrapdoorOptimization", true,
                    "Promote fully opaque standard trapdoors to solid render layer and cull hidden 16x16 faces.");

            GL_VIEWPORT_CACHE = defineBool(builder, "sodium", "glViewportCache", true,
                    "Cache GlStateManager._viewport calls with FBO/Oculus invalidation guard.");
            ANGULAR_OCCLUSION_CULLING = defineBool(builder, "sodium", "angularOcclusionCulling", true,
                    "Enable angle-aware chunk path occlusion culling.");
            SKIP_UNCHANGED_RENDER_SECTION_DIRTY = defineBool(builder, "sodium", "skipUnchangedRenderSectionDirty", true,
                    "Avoid marking the render graph dirty when RenderSection visibility info is unchanged.");
            PARTICLE_QUATERNION_ELIMINATION = defineBool(builder, "sodium", "particleQuaternionElimination", true,
                    "Expand camera basis vectors in SingleQuadParticle instead of allocating quaternions.");
            SIMPLE_FRUSTUM_UNROLL = defineBool(builder, "sodium", "simpleFrustumUnroll", true,
                    "Unroll frustum plane fields for faster AABB intersection checks.");
            ABOVE_WORLD_OCCLUSION_FIX = defineBool(builder, "sodium", "aboveWorldOcclusionFix", true,
                    "Fix occlusion culling gaps when looking down from above build height.");
            SKIP_ZERO_BIOME_BLEND = defineBool(builder, "sodium", "skipZeroBiomeBlend", true,
                    "Skip color blending loops when biomeBlendRadius == 0.");
            WATERLOGGED_FLUID_CULL_FIX = defineBool(builder, "sodium", "waterloggedFluidCullFix", true,
                    "Fix hidden fluid face culling next to waterlogged blocks.");
            LIGHT_SOURCE_AO_FIX = defineBool(builder, "sodium", "lightSourceAoFix", true,
                    "Fix ambient occlusion and sky light normalization near light sources.");
            GL_SYNC_AND_MEMORY_SAFETY_FIXES = defineBool(builder, "sodium", "glSyncAndMemorySafetyFixes", true,
                    "Backport Sodium GL fence, staging buffer, arena overflow, and NativeBuffer safety fixes.");
            CHUNK_RENDER_DISPATCHER_IDLE_BUFFERS_FIX = defineBool(builder, "sodium", "chunkRenderDispatcherIdleBuffersFix", true,
                    "Fix Embeddium leaving vanilla ChunkRenderDispatcher idle off-heap chunk buffers allocated.");

            RENDER_REGION_DRAW_BATCH_CACHE = defineBool(builder, "sodium", "renderRegionDrawBatchCache", true,
                    "Cache RenderRegion draw batches separately for main and shadow passes.");
            SHADOW_PASS_FAST_CULLING = defineBool(builder, "sodium", "shadowPassFastCulling", true,
                    "Use hierarchical region culling and skip translucency sorting during shadow pass.");
            builder.pop();
        }
    }

    public static final class Experimental {
        public static BoolOption LEAVES_SHADOW_LOD_DECIMATION;
        public static IntOption LEAVES_SHADOW_LOD_DISTANCE;

        private static void init(ForgeConfigSpec.Builder builder) {
            builder.push("experimental");
            LEAVES_SHADOW_LOD_DECIMATION = defineBool(builder, "experimental", "leavesShadowLodDecimation", false,
                    "Enable lossy distant leaves shadow LOD decimation.");
            LEAVES_SHADOW_LOD_DISTANCE = defineInt(builder, "experimental", "leavesShadowLodDistance", 48, 16, 256,
                    "Distance threshold in blocks for leaves shadow LOD decimation.");
            builder.pop();
        }
    }
}
