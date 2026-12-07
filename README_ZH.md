<div align="center">
  <img src="src/main/resources/icon.png" alt="RetroIris Logo" width="128" />
  <h1>RetroIris</h1>
  <p><a href="README.md">English</a> | <a href="README_ZH.md">简体中文</a></p>
</div>

RetroIris 是一款面向 **Minecraft 1.20.1（Forge）** 的纯客户端渲染增强模组，为 **Oculus** 与 **Embeddium** 带来新版 Iris/Sodium 特性回移、错误修复与额外的光影及区块渲染管线优化。

## 运行要求

- **Minecraft**：`1.20.1`
- **Forge**：`47+` *（仅需安装在客户端，服务端无需安装）*
- **推荐 / 支持的渲染模组** *（各模块仅在检测到对应模组时自动激活）*：
  - **Oculus `1.7.0+`**（如 `1.8.0`，需完成 `net.irisshaders.iris` 包名迁移的版本；不支持 Oculus `1.6.x` 及更早版本）
  - **Embeddium `0.3.31+`**
- **可选联动**：
  - **Distant Horizons `3.3.0+`**（用于支持 DH 远景地形方块贴图图集）

## 核心内容

### 光影特性与易用性增强
- **现代光影能力扩展**：
  - 扩展缓冲区上限：最多支持 **32 个颜色缓冲（`colortex`）** 与 **12 个存储缓冲（SSBO）**。
  - 回移 **15 个新版 Iris Uniform** 及对应的预处理器宏。
  - 补全 **4 个缺失的硬编码实体 ID**（`current_player`、`end_crystal_beam`、`name_tag`、`dragon_death_rays`）。
  - 支持光影包控制开关原版 **天空、星空、天气与雨雪粒子**。
  - 支持 **Distant Horizons 3.3.0+** 方块贴图图集渲染。
- **自定义维度自动匹配**：未显式映射的自定义维度会根据维度效果自动回退至下界或末地光影。
- **界面与工作流便利功能**：
  - 在光影选择界面按 `F1` 隐藏或显示界面。
  - 缩短提示框悬停等待时间（`10` tick）。
  - 支持直接将 `.txt` 光影配置文件拖放至光影选择界面导入。
  - 支持将当前光影设置隐写至 PNG 截图，并可通过拖放截图直接导入设置。
  - 支持通过 `shaders/realtime.properties` 实时调节动态 Uniform，无需重载整套光影管线。

### 错误修复
包含近 20 项光影与渲染修复，涵盖：
- 高坐标下 `at_midBlock` 溢出修复。
- 根据 `BlockStateTag` 准确计算手持方块发光等级。
- 防止自定义纹理读取图集时破坏方块图集 mipmap。
- 文件夹型光影包采用 `O(1)` 校验，加快扫描速度。
- 修复部分 AMD 显卡显存检测过小问题（`GL_ATI_meminfo` 回退）。
- 抑制 `IdMap` 空条目刷屏日志，并防止 `block.properties` 引用缺失模组方块标签时崩溃。
- “极佳（Fabulous）”画质自动平滑降级为“高品质（Fancy）”而非报错。
- 阴影贴图 mipmap 采样修复、退化四边面切线回退、`gbuffers` 阶段暴露 `depthtex2`、非世界渲染阶段实体渲染类型保护，以及光影列表滚动居中与子菜单状态保留。

### 性能优化
- **Oculus 优化**：
  - GLSL 早期丢弃优化（安全前移镂空 Alpha 丢弃与阴影水体顶点丢弃）。
  - 前向光照镂空地形（树叶、草丛等）轻量深度预渲染（Z-Prepass），显著降低片元过度绘制。
  - 标准阴影通道下半透明地形硬件背面剔除。
  - 单帧内跨阶段缓存公共 Uniform，修复 AST 缓存键并启用着色器并行加载。
  - 硬件 FMA 阴影视锥体剔除、按需分配分段缓冲区，并消除光影选择界面的重复渲染。
- **Embeddium 优化（Sodium 0.8 回移与管线增强）**：
  - 基于区域非空位掩码与阴影视锥分类的阴影阶段快速区块剔除。
  - 不透明标准活板门自动提升至实心（`solid`）渲染层，并剔除被遮挡的完整贴合面与相邻窄面。
  - 二维线性回归上传预算估算，并在阴影渲染阶段延后区块网格上传。
  - 基于计数排序的区块区域距离排序，以及按主渲染/阴影阶段分别缓存 `RenderRegion` 绘制批次。
  - `glBlitFramebuffer` 硬件快速拷贝路径与 `GlStateManager._viewport` 状态缓存。
  - 基于角度的区块遮挡剔除、高空俯视遮挡缺口修复、去四元数粒子渲染、展开视锥体检测及零生物群系混合快速路径。
  - 可选在 F3 调试界面显示帧时间分位数（`p50` / `p98` / `p99.5`），并包含多项 GL 同步与原生内存安全修复。
  - 修复 Embeddium 下原版 `ChunkRenderDispatcher` 闲置堆外区块缓冲区未跳过分配的问题，显著回收堆外内存。

## 配置与兼容性

- **配置文件**：`config/retroiris-client.toml` 中可独立开关每一项修复、特性、性能优化及实验性功能（例如远景树叶阴影 LOD 抽稀，默认关闭）。
- **自动兼容避让**：
  - **IrisAdditions**：检测到同时安装时，自动避让重叠模块与宏。
  - **Euphoria Patcher（`>= 1.10.0`）**：自动避让重叠的修复与拖放/截图设置功能。
  - **Flerovium**：自动避让重叠的遮挡剔除与粒子渲染优化。
  - **Chloride**：保持非侵入式钩子，确保和平共存。

## 开源协议

本项目基于 [Mozilla Public License 2.0（MPL-2.0）](LICENSE) 开源。
