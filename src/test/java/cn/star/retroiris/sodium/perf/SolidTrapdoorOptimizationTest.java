package cn.star.retroiris.sodium.perf;

import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.client.ChunkRenderTypeSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class SolidTrapdoorOptimizationTest {
    private static Block customThickTrapdoor;
    private static Block customMultiShapeTrapdoor;
    private static Block customEmptyShapeTrapdoor;
    private static Block customThrowingShapeTrapdoor;
    private static Block customMissingPropertyTrapdoor;
    private static Block modStandardTrapdoorA;
    private static Block modStandardTrapdoorB;
    private static Block nonOccludingFullShapeBlock;

    @BeforeAll
    static void initRegistries() throws Exception {
        SharedConstants.tryDetectVersion();
        // 离线单测 JVM 无 ModLauncher 转换，提前置位绕过 NetworkHooks.init() 并保持注册表未冻结
        Field bootstrapped = Bootstrap.class.getDeclaredField("isBootstrapped");
        bootstrapped.setAccessible(true);
        bootstrapped.setBoolean(null, true);
        assertNotNull(BuiltInRegistries.BLOCK);
        assertNotNull(Blocks.SPRUCE_TRAPDOOR);

        customThickTrapdoor = new TrapDoorBlock(BlockBehaviour.Properties.copy(Blocks.SPRUCE_TRAPDOOR), BlockSetType.SPRUCE) {
            private final VoxelShape thickBottom = Block.box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0);

            @Override
            public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
                if (!state.getValue(OPEN) && state.getValue(HALF) == Half.BOTTOM) {
                    return thickBottom;
                }
                return super.getShape(state, level, pos, ctx);
            }
        };

        customMultiShapeTrapdoor = new TrapDoorBlock(BlockBehaviour.Properties.copy(Blocks.SPRUCE_TRAPDOOR), BlockSetType.SPRUCE) {
            private final VoxelShape splitBottom = Shapes.or(
                    Block.box(0.0, 0.0, 0.0, 7.0, 3.0, 16.0),
                    Block.box(9.0, 0.0, 0.0, 16.0, 3.0, 16.0)
            );

            @Override
            public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
                if (!state.getValue(OPEN) && state.getValue(HALF) == Half.BOTTOM) {
                    return splitBottom;
                }
                return super.getShape(state, level, pos, ctx);
            }
        };

        customEmptyShapeTrapdoor = new TrapDoorBlock(BlockBehaviour.Properties.copy(Blocks.SPRUCE_TRAPDOOR), BlockSetType.SPRUCE) {
            @Override
            public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
                return Shapes.empty();
            }
        };

        customThrowingShapeTrapdoor = new TrapDoorBlock(BlockBehaviour.Properties.copy(Blocks.SPRUCE_TRAPDOOR), BlockSetType.SPRUCE) {
            @Override
            public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
                throw new IllegalStateException("broken shape");
            }
        };

        customMissingPropertyTrapdoor = new TrapDoorBlock(BlockBehaviour.Properties.copy(Blocks.SPRUCE_TRAPDOOR), BlockSetType.SPRUCE) {
            {
                BlockState bareState = new StateDefinition.Builder<Block, BlockState>(this)
                        .create(Block::defaultBlockState, BlockState::new)
                        .any();
                this.registerDefaultState(bareState);
            }
        };

        modStandardTrapdoorA = new TrapDoorBlock(BlockBehaviour.Properties.copy(Blocks.OAK_TRAPDOOR), BlockSetType.OAK) {
        };

        modStandardTrapdoorB = new TrapDoorBlock(BlockBehaviour.Properties.copy(Blocks.SPRUCE_TRAPDOOR), BlockSetType.SPRUCE) {
        };

        nonOccludingFullShapeBlock = new Block(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS).noOcclusion());
        nonOccludingFullShapeBlock.getStateDefinition().getPossibleStates().forEach(BlockBehaviour.BlockStateBase::initCache);
    }

    @AfterEach
    void cleanup() {
        SolidTrapdoorClassifier.resetEvaluatorForTest();
    }

    private static BlockState closedTrapdoor(Block block, Half half) {
        return block.defaultBlockState()
                .setValue(TrapDoorBlock.OPEN, false)
                .setValue(TrapDoorBlock.HALF, half);
    }

    private static BlockState openTrapdoor(Block block, Direction facing) {
        return block.defaultBlockState()
                .setValue(TrapDoorBlock.OPEN, true)
                .setValue(TrapDoorBlock.FACING, facing);
    }

    @Test
    void geometryValidatorAcceptsStandardTrapdoorsAndRejectsNonStandard() {
        BlockState[] spruceStates = SolidTrapdoorClassifier.resolveStandardTrapdoorStates(Blocks.SPRUCE_TRAPDOOR);
        assertNotNull(spruceStates);
        assertEquals(6, spruceStates.length);

        assertNotNull(SolidTrapdoorClassifier.resolveStandardTrapdoorStates(Blocks.OAK_TRAPDOOR));
        assertNotNull(SolidTrapdoorClassifier.resolveStandardTrapdoorStates(modStandardTrapdoorA));
        assertNotNull(SolidTrapdoorClassifier.resolveStandardTrapdoorStates(modStandardTrapdoorB));
        assertNull(SolidTrapdoorClassifier.resolveStandardTrapdoorStates(Blocks.OAK_PLANKS));
        assertNull(SolidTrapdoorClassifier.resolveStandardTrapdoorStates(customThickTrapdoor));
        assertNull(SolidTrapdoorClassifier.resolveStandardTrapdoorStates(customMultiShapeTrapdoor));
        assertNull(SolidTrapdoorClassifier.resolveStandardTrapdoorStates(customEmptyShapeTrapdoor));
        assertNull(SolidTrapdoorClassifier.resolveStandardTrapdoorStates(customThrowingShapeTrapdoor));
        assertNull(SolidTrapdoorClassifier.resolveStandardTrapdoorStates(customMissingPropertyTrapdoor));

        assertTrue(SolidTrapdoorClassifier.isStandardShapeTrapdoor(Blocks.OAK_TRAPDOOR));
        assertTrue(SolidTrapdoorClassifier.isStandardShapeTrapdoor(modStandardTrapdoorA));
        assertFalse(SolidTrapdoorClassifier.isStandardShapeTrapdoor(Blocks.OAK_PLANKS));
        assertFalse(SolidTrapdoorClassifier.isStandardShapeTrapdoor(customThickTrapdoor));
        assertFalse(SolidTrapdoorClassifier.isStandardShapeTrapdoor(customMultiShapeTrapdoor));
        assertFalse(SolidTrapdoorClassifier.isStandardShapeTrapdoor(customEmptyShapeTrapdoor));
        assertFalse(SolidTrapdoorClassifier.isStandardShapeTrapdoor(customThrowingShapeTrapdoor));
        assertFalse(SolidTrapdoorClassifier.isStandardShapeTrapdoor(customMissingPropertyTrapdoor));
    }

    @Test
    void backToBackSolidTrapdoorLargeFacesCulledAcrossAllSixDirections() {
        SolidTrapdoorClassifier.setEvaluatorForTest(block -> block == Blocks.SPRUCE_TRAPDOOR || block == Blocks.DARK_OAK_TRAPDOOR);

        // Closed DOWN / UP
        assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.DOWN,
                closedTrapdoor(Blocks.DARK_OAK_TRAPDOOR, Half.TOP), true, true));

        assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.TOP),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP,
                closedTrapdoor(Blocks.DARK_OAK_TRAPDOOR, Half.BOTTOM), true, true));

        // Open NORTH / SOUTH / WEST / EAST (flush side is facing.getOpposite())
        assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                true, openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.NORTH),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.SOUTH,
                openTrapdoor(Blocks.DARK_OAK_TRAPDOOR, Direction.SOUTH), true, true));

        assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                true, openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.SOUTH),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                openTrapdoor(Blocks.DARK_OAK_TRAPDOOR, Direction.NORTH), true, true));

        assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                true, openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.WEST),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.EAST,
                openTrapdoor(Blocks.DARK_OAK_TRAPDOOR, Direction.EAST), true, true));

        assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                true, openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.EAST),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.WEST,
                openTrapdoor(Blocks.DARK_OAK_TRAPDOOR, Direction.WEST), true, true));
    }

    @Test
    void backToBackNegativeCasesAreNotCulled() {
        SolidTrapdoorClassifier.setEvaluatorForTest(block -> block == Blocks.SPRUCE_TRAPDOOR);

        // Misaligned / same-facing / same-half / mixed open-closed / inner face
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.DOWN,
                closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.BOTTOM), true, true));

        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.NORTH),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.SOUTH,
                openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.NORTH), true, true));

        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.NORTH),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.SOUTH), true, true));

        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.NORTH),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.SOUTH,
                closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.BOTTOM), true, true));

        // Hollow neighbor (OAK_TRAPDOOR returns false) must never cull large face
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.DOWN,
                closedTrapdoor(Blocks.OAK_TRAPDOOR, Half.TOP), true, true));

        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(Blocks.OAK_TRAPDOOR, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.DOWN,
                closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.TOP), true, true));

        // Config disabled must preserve original
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.DOWN,
                closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.TOP), true, false));
    }

    @Test
    void coveredFullBlockFacesCulledAcrossAllSixDirectionsAndNonMatchingKept() {
        SolidTrapdoorClassifier.setEvaluatorForTest(block -> block == Blocks.SPRUCE_TRAPDOOR);
        BlockState fullBlock = Blocks.OAK_PLANKS.defaultBlockState();

        // All 6 directions with flush solid trapdoor
        assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                true, fullBlock, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP,
                closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.BOTTOM), true, true));

        assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                true, fullBlock, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.DOWN,
                closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.TOP), true, true));

        assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                true, fullBlock, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.NORTH), true, true));

        assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                true, fullBlock, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.SOUTH,
                openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.SOUTH), true, true));

        assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                true, fullBlock, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.WEST,
                openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.WEST), true, true));

        assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                true, fullBlock, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.EAST,
                openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.EAST), true, true));

        // Far-side trapdoor must NOT cull
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, fullBlock, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP,
                closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.TOP), true, true));

        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, fullBlock, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.SOUTH), true, true));

        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, fullBlock, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.BOTTOM), true, true));

        // Hollow trapdoor must NOT cull neighbor face
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, fullBlock, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                openTrapdoor(Blocks.OAK_TRAPDOOR, Direction.NORTH), true, true));

        // Non-occluding or non-full face blocks must NOT cull
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, Blocks.GLASS.defaultBlockState(), EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP,
                closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.BOTTOM), true, true));

        BlockState bottomSlab = Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, bottomSlab, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                openTrapdoor(Blocks.SPRUCE_TRAPDOOR, Direction.NORTH), true, true));

        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, Blocks.DIRT_PATH.defaultBlockState(), EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP,
                closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.BOTTOM), true, true));

        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, nonOccludingFullShapeBlock.defaultBlockState(), EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP,
                closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.BOTTOM), true, true));

        // Config disabled must preserve original
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, fullBlock, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP,
                closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.BOTTOM), true, false));
    }

    @Test
    void renderLayerPromotionHandlesCutoutOverridesAndNonTargets() {
        BlockState spruce = closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.BOTTOM);
        BlockState planks = Blocks.OAK_PLANKS.defaultBlockState();

        ChunkRenderTypeSet cutoutOnly = ChunkRenderTypeSet.of(RenderType.cutout());
        ChunkRenderTypeSet cutoutMippedOnly = ChunkRenderTypeSet.of(RenderType.cutoutMipped());
        ChunkRenderTypeSet bothCutouts = ChunkRenderTypeSet.of(RenderType.cutout(), RenderType.cutoutMipped());
        ChunkRenderTypeSet translucentOnly = ChunkRenderTypeSet.of(RenderType.translucent());
        ChunkRenderTypeSet cutoutAndTranslucent = ChunkRenderTypeSet.of(RenderType.cutout(), RenderType.translucent());
        ChunkRenderTypeSet solidOnly = ChunkRenderTypeSet.of(RenderType.solid());

        ChunkRenderTypeSet promoted1 = SolidTrapdoorRenderLayers.resolve(cutoutOnly, spruce, true, b -> true, b -> false);
        ChunkRenderTypeSet promoted2 = SolidTrapdoorRenderLayers.resolve(cutoutMippedOnly, spruce, true, b -> true, b -> false);
        ChunkRenderTypeSet promoted3 = SolidTrapdoorRenderLayers.resolve(bothCutouts, spruce, true, b -> true, b -> false);

        assertTrue(promoted1.contains(RenderType.solid()));
        assertFalse(promoted1.contains(RenderType.cutout()));
        assertEquals(1, promoted1.asList().size());
        assertSame(promoted1, promoted2);
        assertSame(promoted1, promoted3);

        // Non-cutout / mixed / already solid remain untouched
        assertSame(translucentOnly, SolidTrapdoorRenderLayers.resolve(translucentOnly, spruce, true, b -> true, b -> false));
        assertSame(cutoutAndTranslucent, SolidTrapdoorRenderLayers.resolve(cutoutAndTranslucent, spruce, true, b -> true, b -> false));
        assertSame(solidOnly, SolidTrapdoorRenderLayers.resolve(solidOnly, spruce, true, b -> true, b -> false));

        // Shader override / hollow / non-trapdoor / disabled config remain untouched
        assertSame(cutoutOnly, SolidTrapdoorRenderLayers.resolve(cutoutOnly, spruce, true, b -> true, b -> true));
        assertSame(cutoutOnly, SolidTrapdoorRenderLayers.resolve(cutoutOnly, spruce, true, b -> false, b -> false));
        assertSame(cutoutOnly, SolidTrapdoorRenderLayers.resolve(cutoutOnly, planks, true, b -> true, b -> false));
        assertSame(cutoutOnly, SolidTrapdoorRenderLayers.resolve(cutoutOnly, spruce, false, b -> true, b -> false));
    }

    @Test
    void classifierCachesPerGenerationAndRebuildsAfterInvalidation() {
        AtomicBoolean spruceIsSolid = new AtomicBoolean(true);
        AtomicInteger calls = new AtomicInteger(0);

        SolidTrapdoorClassifier.setEvaluatorForTest(block -> {
            calls.incrementAndGet();
            return block == Blocks.SPRUCE_TRAPDOOR && spruceIsSolid.get();
        });

        int gen1 = SolidTrapdoorClassifier.generation();
        assertTrue(SolidTrapdoorClassifier.isSolidStandardTrapdoor(Blocks.SPRUCE_TRAPDOOR));
        assertTrue(SolidTrapdoorClassifier.isSolidStandardTrapdoor(Blocks.SPRUCE_TRAPDOOR));
        assertFalse(SolidTrapdoorClassifier.isSolidStandardTrapdoor(Blocks.OAK_TRAPDOOR));
        assertFalse(SolidTrapdoorClassifier.isSolidStandardTrapdoor(Blocks.OAK_PLANKS));
        assertEquals(2, calls.get());
        assertEquals(2, SolidTrapdoorClassifier.cacheSize());

        // Simulate resource pack / shaderpack reload changing spruce trapdoor to hollow
        spruceIsSolid.set(false);
        SolidTrapdoorClassifier.invalidate();
        assertTrue(SolidTrapdoorClassifier.generation() > gen1);
        assertEquals(0, SolidTrapdoorClassifier.cacheSize());

        assertFalse(SolidTrapdoorClassifier.isSolidStandardTrapdoor(Blocks.SPRUCE_TRAPDOOR));
        assertEquals(3, calls.get());

        // Narrow-edge vanilla trapdoor culling still works when solidLargeFaceEnabled is false
        assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(Blocks.OAK_TRAPDOOR, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                closedTrapdoor(Blocks.OAK_TRAPDOOR, Half.BOTTOM), true, false));

        // Cache capacity stays bounded at MAX_CACHE_SIZE (512)
        SolidTrapdoorClassifier.setEvaluatorForTest(block -> true);
        for (int i = 0; i < 520; i++) {
            Block trapdoor = new TrapDoorBlock(BlockBehaviour.Properties.copy(Blocks.SPRUCE_TRAPDOOR), BlockSetType.SPRUCE);
            assertTrue(SolidTrapdoorClassifier.isSolidStandardTrapdoor(trapdoor));
        }
        assertEquals(SolidTrapdoorClassifier.MAX_CACHE_SIZE, SolidTrapdoorClassifier.cacheSize());
        assertEquals(SolidTrapdoorClassifier.MAX_CACHE_SIZE, SolidTrapdoorClassifier.shapeCacheSize());

        SolidTrapdoorClassifier.invalidate();
        assertEquals(0, SolidTrapdoorClassifier.cacheSize());
        assertEquals(0, SolidTrapdoorClassifier.shapeCacheSize());
    }

    @Test
    void modStandardTrapdoorNarrowEdgesCulledWithStrictSameBlockAndStateMatch() {
        // Closed mod trapdoor culls all 4 horizontal edge directions when same block & same HALF
        for (Direction edgeDir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
            assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                    true, closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM),
                    EmptyBlockGetter.INSTANCE, BlockPos.ZERO, edgeDir,
                    closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM), true, false));
            assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                    true, closedTrapdoor(modStandardTrapdoorA, Half.TOP),
                    EmptyBlockGetter.INSTANCE, BlockPos.ZERO, edgeDir,
                    closedTrapdoor(modStandardTrapdoorA, Half.TOP), true, false));
        }
        // Closed non-edge directions (UP/DOWN) must NOT cull via narrow edge
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP,
                closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM), true, false));
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.DOWN,
                closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM), true, false));

        // Open mod trapdoor (FACING=NORTH) culls perpendicular edge directions (UP/DOWN/WEST/EAST)
        for (Direction edgeDir : new Direction[]{Direction.UP, Direction.DOWN, Direction.WEST, Direction.EAST}) {
            assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                    true, openTrapdoor(modStandardTrapdoorA, Direction.NORTH),
                    EmptyBlockGetter.INSTANCE, BlockPos.ZERO, edgeDir,
                    openTrapdoor(modStandardTrapdoorA, Direction.NORTH), true, false));
        }
        // Open facing axis directions (NORTH/SOUTH) must NOT cull via narrow edge
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, openTrapdoor(modStandardTrapdoorA, Direction.NORTH),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                openTrapdoor(modStandardTrapdoorA, Direction.NORTH), true, false));
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, openTrapdoor(modStandardTrapdoorA, Direction.NORTH),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.SOUTH,
                openTrapdoor(modStandardTrapdoorA, Direction.NORTH), true, false));

        // Different block (modA vs modB, spruce vs oak) must NOT cull narrow edge
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                closedTrapdoor(modStandardTrapdoorB, Half.BOTTOM), true, false));
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(Blocks.SPRUCE_TRAPDOOR, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                closedTrapdoor(Blocks.OAK_TRAPDOOR, Half.BOTTOM), true, false));

        // Mismatched OPEN / HALF / FACING must NOT cull
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                openTrapdoor(modStandardTrapdoorA, Direction.NORTH), true, false));
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                closedTrapdoor(modStandardTrapdoorA, Half.TOP), true, false));
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, openTrapdoor(modStandardTrapdoorA, Direction.NORTH),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP,
                openTrapdoor(modStandardTrapdoorA, Direction.SOUTH), true, false));
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, openTrapdoor(modStandardTrapdoorA, Direction.NORTH),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP,
                openTrapdoor(modStandardTrapdoorA, Direction.EAST), true, false));

        // Config rollback (narrowEdgeEnabled = false) preserves original
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM), false, false));
    }

    @Test
    void nonStandardModTrapdoorsFallbackSafelyWithoutExceptionsOrCulling() {
        for (Block bad : new Block[]{
                customThickTrapdoor,
                customMultiShapeTrapdoor,
                customEmptyShapeTrapdoor,
                customThrowingShapeTrapdoor
        }) {
            assertFalse(SolidTrapdoorClassifier.isStandardShapeTrapdoor(bad));
            assertFalse(SolidTrapdoorClassifier.isSolidStandardTrapdoor(bad));
            assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                    true, closedTrapdoor(bad, Half.BOTTOM),
                    EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                    closedTrapdoor(bad, Half.BOTTOM), true, true));
        }

        // Missing OPEN/HALF/FACING properties safely fall back to false without throwing
        assertFalse(SolidTrapdoorClassifier.isStandardShapeTrapdoor(customMissingPropertyTrapdoor));
        assertFalse(SolidTrapdoorClassifier.isSolidStandardTrapdoor(customMissingPropertyTrapdoor));
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, customMissingPropertyTrapdoor.defaultBlockState(),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                customMissingPropertyTrapdoor.defaultBlockState(), true, true));
    }

    @Test
    void hollowModTrapdoorGetsNarrowEdgeCullingWithoutSolidPromotionOrLargeFaceCulling() {
        // modStandardTrapdoorA has standard 3/16 shape, but texture check returns false (hollow)
        SolidTrapdoorClassifier.setEvaluatorForTest(block -> block == modStandardTrapdoorB);

        assertTrue(SolidTrapdoorClassifier.isStandardShapeTrapdoor(modStandardTrapdoorA));
        assertFalse(SolidTrapdoorClassifier.isSolidStandardTrapdoor(modStandardTrapdoorA));

        // 1) Narrow 3px shared edge IS culled
        assertFalse(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.NORTH,
                closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM), true, true));

        // 2) Back-to-back 16x16 large face is NOT culled
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.DOWN,
                closedTrapdoor(modStandardTrapdoorA, Half.TOP), true, true));

        // 3) Covered full neighbor block face is NOT culled
        assertTrue(SolidTrapdoorOcclusion.shouldDrawSide(
                true, Blocks.OAK_PLANKS.defaultBlockState(),
                EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP,
                closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM), true, true));

        // 4) RenderType is NOT promoted to RenderType.solid()
        ChunkRenderTypeSet cutoutOnly = ChunkRenderTypeSet.of(RenderType.cutout());
        assertSame(cutoutOnly, SolidTrapdoorRenderLayers.resolve(
                cutoutOnly,
                closedTrapdoor(modStandardTrapdoorA, Half.BOTTOM),
                true,
                SolidTrapdoorClassifier::isSolidStandardTrapdoor,
                b -> false
        ));
    }
}
