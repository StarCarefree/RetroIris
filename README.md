<div align="center">
  <img src="src/main/resources/icon.png" alt="RetroIris Logo" width="128" />
  <h1>RetroIris</h1>
  <p><a href="README.md">English</a> | <a href="README_ZH.md">简体中文</a></p>
</div>

RetroIris is a client-side rendering enhancement mod for **Minecraft 1.20.1 (Forge)** that brings modern Iris/Sodium backports, shader features, bug fixes, and extra rendering pipeline optimizations to **Oculus** and **Embeddium**.

## Requirements

- **Minecraft**: `1.20.1`
- **Forge**: `47+` *(client-side only; not required on servers)*
- **Recommended / Supported Rendering Mods** *(each module activates automatically only when its corresponding mod is installed)*:
  - **Oculus `1.7.0+`** (e.g., `1.8.0`, post package migration to `net.irisshaders.iris`; Oculus `1.6.x` and earlier are not supported)
  - **Embeddium `0.3.31+`**
- **Optional Integration**:
  - **Distant Horizons `3.3.0+`** (for DH terrain block texture atlas shader support)

## What's Included

### Shader Features & Quality of Life
- **Expanded Shader Capabilities**:
  - Expanded limits: up to **32 color buffers** (`colortex`) and **12 storage buffers** (SSBO).
  - **15 modern Iris uniforms** backported with corresponding preprocessor macros.
  - **4 missing entity IDs** backported (`current_player`, `end_crystal_beam`, `name_tag`, `dragon_death_rays`).
  - Shader-controlled toggling for vanilla **sky, stars, weather, and weather particles**.
  - **Distant Horizons 3.3.0+** block texture atlas shader support.
- **Custom Dimension Auto-Matching**: Automatically falls back unmapped custom dimensions to Nether/End shaders based on dimension effects.
- **UI & Workflow Conveniences**:
  - Press `F1` on the shader pack screen to toggle GUI visibility.
  - Shorter tooltip hover delay (`10` ticks).
  - Drag and drop `.txt` shader settings directly onto the shader pack selection screen.
  - Embed shader settings into PNG screenshots via steganography and drag-and-drop PNGs to import them.
  - Live `shaders/realtime.properties` uniform tweaking without reloading the shader pipeline.

### Bug Fixes
Nearly 20 shader and rendering fixes, including:
- High-coordinate `at_midBlock` overflow fix.
- Accurate held block light levels via `BlockStateTag` properties.
- Block atlas mipmap preservation when custom textures resolve atlases.
- `O(1)` folder shader pack validation for faster pack scanning.
- AMD GPU VRAM detection fallback (`GL_ATI_meminfo`).
- Suppression of blank `IdMap` entry log spam and crash protection for missing mod block tags in `block.properties`.
- Graceful downgrade from Fabulous graphics mode to Fancy instead of throwing errors.
- Shadow mipmap sampler fixes, degenerate terrain quad tangent fallback, `depthtex2` exposure in `gbuffers`, non-level entity render type guards, and shader UI scroll/submenu state preservation.

### Performance Optimizations
- **Oculus**:
  - GLSL early discard optimization (hoisting safe cutout alpha discards and shadow water vertex discards).
  - Lightweight depth prepass (Z-prepass) for forward-lit solid and cutout terrain to reduce fragment overdraw, plus zero-contribution reflection early-out in translucent shaders.
  - Hardware backface culling for translucent terrain during the standard shadow pass.
  - Per-frame common uniform caching across passes and parallel shader program loading with fixed AST cache keys.
  - Hardware FMA-accelerated shadow frustum culling, on-demand segmented buffer allocation, and no redundant double rendering on the shader pack screen.
- **Embeddium (Sodium 0.8 Backports & Pipeline Optimizations)**:
  - Fast shadow-pass chunk culling with per-region non-empty bitmasks, shadow frustum classification, and render-list caching.
  - Solid-layer promotion for fully opaque standard trapdoors, hidden 16×16 face culling, and narrow-face occlusion.
  - 2D linear regression upload budget estimation and deferred chunk uploads during the shadow pass.
  - Counting-sort chunk region/section distance ordering and per-pass `RenderRegion` draw batch caching.
  - Hardware `glBlitFramebuffer` fast path and `GlStateManager._viewport` caching.
  - Angle-aware chunk occlusion culling, above-world occlusion fix, quaternion-free particle rendering, unrolled frustum checks, and zero-biome-blend fast path.
  - Optional F3 frame-time percentiles (`p50` / `p98` / `p99.5`), GL sync & native memory safety fixes, and a fix for Embeddium leaving idle vanilla off-heap chunk buffers allocated.
  - Fix Embeddium leaving vanilla `ChunkRenderDispatcher` idle off-heap chunk buffers allocated.

## Configuration & Compatibility

- **Configuration**: `config/retroiris-client.toml` lets you toggle every fix, feature, performance optimization, and experimental option individually (such as distant leaves shadow LOD decimation, disabled by default).
- **Automatic Compatibility Guards**:
  - **IrisAdditions**: Automatically bypasses overlapping modules and macros when both mods are installed.
  - **Euphoria Patcher (`>= 1.10.0`)**: Automatically bypasses overlapping fixes and drag-and-drop/screenshot settings features.
  - **Flerovium**: Automatically bypasses overlapping occlusion culler and particle optimizations.
  - **Chloride**: Keeps hooks non-invasive for clean coexistence.

## License

Licensed under the [Mozilla Public License 2.0 (MPL-2.0)](LICENSE).
