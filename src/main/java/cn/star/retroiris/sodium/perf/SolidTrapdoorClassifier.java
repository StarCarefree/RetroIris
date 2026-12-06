package cn.star.retroiris.sodium.perf;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.WeightedBakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.client.model.data.ModelData;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

public final class SolidTrapdoorClassifier {
    static final int MAX_CACHE_SIZE = 512;
    private static final double SHAPE_EPSILON = 1e-5;
    private static final double THICKNESS = 3.0 / 16.0;
    private static final double FAR_EDGE = 13.0 / 16.0;
    private static final Direction[] QUERY_DIRECTIONS = {
            null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    private static final ConcurrentHashMap<Block, Boolean> SHAPE_CACHE = new ConcurrentHashMap<>(64);
    private static final ConcurrentHashMap<Block, Boolean> CACHE = new ConcurrentHashMap<>(64);
    private static final AtomicInteger GENERATION = new AtomicInteger();
    private static volatile Predicate<Block> testEvaluator;

    private SolidTrapdoorClassifier() {
    }

    public static void invalidate() {
        GENERATION.incrementAndGet();
        SHAPE_CACHE.clear();
        CACHE.clear();
    }

    public static boolean isStandardShapeTrapdoor(Block block) {
        if (!(block instanceof TrapDoorBlock)) {
            return false;
        }
        Boolean cached = SHAPE_CACHE.get(block);
        if (cached != null) {
            return cached;
        }

        int genBefore = GENERATION.get();
        boolean result = resolveStandardTrapdoorStates(block) != null;
        if (GENERATION.get() == genBefore && SHAPE_CACHE.size() < MAX_CACHE_SIZE) {
            SHAPE_CACHE.putIfAbsent(block, result);
        }
        return result;
    }

    public static boolean isSolidStandardTrapdoor(Block block) {
        if (!isStandardShapeTrapdoor(block)) {
            return false;
        }
        Boolean cached = CACHE.get(block);
        if (cached != null) {
            return cached;
        }

        int genBefore = GENERATION.get();
        Predicate<Block> override = testEvaluator;
        Boolean evaluated = override != null ? Boolean.valueOf(override.test(block)) : evaluate(block);
        if (evaluated == null) {
            return false;
        }
        // 仅在同一资源/光影代际内回填，避免重载并发写入陈旧结果
        if (GENERATION.get() == genBefore && CACHE.size() < MAX_CACHE_SIZE) {
            CACHE.putIfAbsent(block, evaluated);
        }
        return evaluated;
    }

    static void setEvaluatorForTest(Predicate<Block> evaluator) {
        testEvaluator = evaluator;
        invalidate();
    }

    static void resetEvaluatorForTest() {
        testEvaluator = null;
        invalidate();
    }

    static int shapeCacheSize() {
        return SHAPE_CACHE.size();
    }

    static int cacheSize() {
        return CACHE.size();
    }

    static int generation() {
        return GENERATION.get();
    }

    private static BlockState[] buildCanonicalStates(Block block) {
        if (!(block instanceof TrapDoorBlock)) {
            return null;
        }
        BlockState base = block.defaultBlockState();
        if (!base.hasProperty(TrapDoorBlock.OPEN)
                || !base.hasProperty(TrapDoorBlock.HALF)
                || !base.hasProperty(TrapDoorBlock.FACING)) {
            return null;
        }
        return new BlockState[]{
                base.setValue(TrapDoorBlock.OPEN, false).setValue(TrapDoorBlock.HALF, Half.BOTTOM),
                base.setValue(TrapDoorBlock.OPEN, false).setValue(TrapDoorBlock.HALF, Half.TOP),
                base.setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.NORTH),
                base.setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.SOUTH),
                base.setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.WEST),
                base.setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.EAST)
        };
    }

    static BlockState[] resolveStandardTrapdoorStates(Block block) {
        try {
            BlockState[] states = buildCanonicalStates(block);
            if (states == null) {
                return null;
            }
            if (!matchesSingleBox(states[0], 0.0, 0.0, 0.0, 1.0, THICKNESS, 1.0)
                    || !matchesSingleBox(states[1], 0.0, FAR_EDGE, 0.0, 1.0, 1.0, 1.0)
                    || !matchesSingleBox(states[2], 0.0, 0.0, FAR_EDGE, 1.0, 1.0, 1.0)
                    || !matchesSingleBox(states[3], 0.0, 0.0, 0.0, 1.0, 1.0, THICKNESS)
                    || !matchesSingleBox(states[4], FAR_EDGE, 0.0, 0.0, 1.0, 1.0, 1.0)
                    || !matchesSingleBox(states[5], 0.0, 0.0, 0.0, THICKNESS, 1.0, 1.0)) {
                return null;
            }
            return states;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean matchesSingleBox(BlockState state, double minX, double minY, double minZ,
                                          double maxX, double maxY, double maxZ) {
        VoxelShape shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        if (shape == null || shape.isEmpty()) {
            return false;
        }
        List<AABB> boxes = shape.toAabbs();
        if (boxes.size() != 1) {
            return false;
        }
        AABB box = boxes.get(0);
        return Math.abs(box.minX - minX) <= SHAPE_EPSILON
                && Math.abs(box.minY - minY) <= SHAPE_EPSILON
                && Math.abs(box.minZ - minZ) <= SHAPE_EPSILON
                && Math.abs(box.maxX - maxX) <= SHAPE_EPSILON
                && Math.abs(box.maxY - maxY) <= SHAPE_EPSILON
                && Math.abs(box.maxZ - maxZ) <= SHAPE_EPSILON;
    }

    private static Boolean evaluate(Block block) {
        Minecraft mc;
        BlockRenderDispatcher dispatcher;
        ModelManager modelManager;
        try {
            mc = Minecraft.getInstance();
            if (mc == null) {
                return null;
            }
            dispatcher = mc.getBlockRenderer();
            modelManager = mc.getModelManager();
            if (dispatcher == null || modelManager == null) {
                return null;
            }
        } catch (Throwable ignored) {
            return null;
        }

        BlockState[] canonicalStates;
        try {
            canonicalStates = buildCanonicalStates(block);
        } catch (Throwable ignored) {
            return Boolean.FALSE;
        }
        if (canonicalStates == null) {
            return Boolean.FALSE;
        }

        BakedModel missingModel = modelManager.getMissingModel();
        IdentityHashMap<SpriteContents, Boolean> checkedSprites = new IdentityHashMap<>(4);
        RandomSource random = RandomSource.create(42L);

        for (BlockState state : canonicalStates) {
            BakedModel model;
            try {
                model = dispatcher.getBlockModel(state);
            } catch (Throwable ignored) {
                return Boolean.FALSE;
            }
            if (model == null || model == missingModel || model.isCustomRenderer() || model instanceof WeightedBakedModel) {
                return Boolean.FALSE;
            }

            int quadCount = 0;
            for (Direction dir : QUERY_DIRECTIONS) {
                List<BakedQuad> allQuads;
                List<BakedQuad> solidQuads;
                try {
                    random.setSeed(42L);
                    allQuads = model.getQuads(state, dir, random, ModelData.EMPTY, null);
                    random.setSeed(42L);
                    solidQuads = model.getQuads(state, dir, random, ModelData.EMPTY, RenderType.solid());
                } catch (Throwable ignored) {
                    return Boolean.FALSE;
                }
                if (allQuads == null || solidQuads == null || solidQuads.size() != allQuads.size()) {
                    return Boolean.FALSE;
                }
                for (int i = 0; i < allQuads.size(); i++) {
                    BakedQuad quad = allQuads.get(i);
                    if (quad == null) {
                        return Boolean.FALSE;
                    }
                    TextureAtlasSprite sprite = quad.getSprite();
                    if (sprite == null) {
                        return Boolean.FALSE;
                    }
                    SpriteContents contents = sprite.contents();
                    Boolean spriteOpaque = checkedSprites.get(contents);
                    if (spriteOpaque == null) {
                        spriteOpaque = isSpriteContentsFullyOpaqueStatic(contents);
                        checkedSprites.put(contents, spriteOpaque);
                    }
                    if (!spriteOpaque) {
                        return Boolean.FALSE;
                    }
                    quadCount++;
                }
            }
            if (quadCount == 0) {
                return Boolean.FALSE;
            }
        }
        return Boolean.TRUE;
    }

    private static boolean isSpriteContentsFullyOpaqueStatic(SpriteContents contents) {
        if (contents == null) {
            return false;
        }
        try {
            int width = contents.width();
            int height = contents.height();
            if (width <= 0 || height <= 0) {
                return false;
            }
            // 用帧流检测动画，避免调用 createTicker() 分配堆外 InterpolationData
            if (contents.getUniqueFrames().limit(2).count() != 1L) {
                return false;
            }

            NativeImage original = contents.getOriginalImage();
            if (isImageFullyOpaque(original, width, height)) {
                return true;
            }
            NativeImage[] mipLevels = contents.byMipLevel;
            if (mipLevels != null && mipLevels.length > 0 && mipLevels[0] != original) {
                return isImageFullyOpaque(mipLevels[0], width, height);
            }
            return false;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isImageFullyOpaque(NativeImage image, int expectedWidth, int expectedHeight) {
        if (image == null) {
            return false;
        }
        try {
            if (image.getWidth() != expectedWidth || image.getHeight() != expectedHeight) {
                return false;
            }
            NativeImage.Format format = image.format();
            if (format == NativeImage.Format.RGBA) {
                for (int y = 0; y < expectedHeight; y++) {
                    for (int x = 0; x < expectedWidth; x++) {
                        if (((image.getPixelRGBA(x, y) >>> 24) & 0xFF) != 255) {
                            return false;
                        }
                    }
                }
                return true;
            }
            if (format == NativeImage.Format.RGB) {
                image.getRedOrLuminance(0, 0);
                return true;
            }
            if (format == NativeImage.Format.LUMINANCE_ALPHA) {
                for (int y = 0; y < expectedHeight; y++) {
                    for (int x = 0; x < expectedWidth; x++) {
                        if ((image.getLuminanceOrAlpha(x, y) & 0xFF) != 255) {
                            return false;
                        }
                    }
                }
                return true;
            }
            return false;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
