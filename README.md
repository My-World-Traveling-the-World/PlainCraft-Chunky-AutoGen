<div align="center">

# 🗺️ 云游四海 · Chunky 智能预生成与流式调度

### PlainCraft Chunky AutoGen

基于玩家移动、传送与硬件压力的 Chunky 自动预生成、C2ME/OpenCL 并发协调、Voxy 背压控制与巨树/地表流式优化模组。

![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-62B47A?style=flat-square)
![Fabric Loader](https://img.shields.io/badge/Fabric_Loader-%3E%3D0.16.0-DBD0B4?style=flat-square)
![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square)
![Mod ID](https://img.shields.io/badge/Mod_ID-plaincraft--chunky--autogen-4A90E2?style=flat-square)
![Version](https://img.shields.io/badge/Version-0.7.54--chunky--runtime-7B68EE?style=flat-square)
![Environment](https://img.shields.io/badge/Environment-Client_%26_Server-2EA44F?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)
[![GitHub Stars](https://img.shields.io/github/stars/My-World-Traveling-the-World/PlainCraft-Chunky-AutoGen?style=flat-square)](https://github.com/My-World-Traveling-the-World/PlainCraft-Chunky-AutoGen/stargazers)
[![GitHub Issues](https://img.shields.io/github/issues/My-World-Traveling-the-World/PlainCraft-Chunky-AutoGen?style=flat-square)](https://github.com/My-World-Traveling-the-World/PlainCraft-Chunky-AutoGen/issues)

[文档中心](docs/README.md) · [配置与命令指南](docs/guide/configuration.md) · [系统集成总览](docs/integration/overview.md) · [已知问题与维护](docs/maintenance/known-issues.md) · [交接记录](HANDOFF.md)

</div>

---

## 核心功能与状态

### ✅ 已实现

- **巨树区域读取兼容**。巨树自带区域读取补丁时，由巨树判断邻块状态并读取结构引用。AutoGen 继续负责精查计时、高度和状态缓存。早期巨树版本可沿用 AutoGen 的读取路径。
- **自动与触发式 Chunky 预生成**：根据 `startupDelaySeconds`、玩家移动距离（`movementThresholdChunks`）和维度切换/远距离传送（`teleportAutoTaskEnabled`）自动创建并管理 Chunky 圆形/同心圆预生成任务，且每个存档仅执行一次开局任务（通过 `<world>/plaincraft-chunky-autogen-startup.properties` 标记）。
- **自适应并发与帧率/Tick 保护**：`AdaptiveChunkController` 结合客户端 FPS、服务端 MSPT、JVM 堆占用与窗口焦点动态调节 Chunky `workingCount` 与 OpenCL 并发；支持 ESC 暂停降帧加速与 Turbo 模式。
- **Voxy 背压与线程调优**：监控 Voxy ingest/save 延迟与积压，动态调节后台线程地板与背压阈值，避免主线程/渲染线程脉冲卡顿。
- **昼夜循环自动冻结（已合入 `ChunkyTimeFreeze`）**：通过 `ChunkyRuntimeApi.hasActiveTasks()` 轮询预生成任务状态，仅在原本开启 `doDaylightCycle` 时自动暂停昼夜循环，任务结束或异常退出恢复后自动归还；互斥替代旧独立包 `plaincraft_chunky_time_freeze`。
- **手动预生成菜单**。默认按 **`P`** 打开，支持当前位置圆形、全部已发布长城群系、黄金树直线和圣名之城直线。预检显示就绪区域数，生成时显示已检查区块数及剩余数量。关闭菜单后任务继续运行。
- **沿线河网与村庄接路**。配套 RoadWeaver 按长城、黄金树和圣名之城的实际选区预热河网，区域检查后再分段尝试为两侧孤村接路。长城两侧分别处理。详见[覆盖规则](docs/guide/configuration.md#道路和河流会规划到哪里)。
- **区块 NBT 快速压缩**：通过 `NbtIoFastCompressionMixin` 使用可配置的 zlib 压缩级别（默认 `1`，兼顾写入速度与体积）。
- **巨树与地表 rule 编译优化**：内置巨树检测缓存、写批处理、区域索引、BWG `swamp_grass_block_delta` 配置修正及地表序列编译加速 Mixin。
- **RoadWeaver 标准契约对接**：注册 `chunky-autogen` 与 `chunky-teleport` 两路 `RoadLoadSignals`，并通过 `ChunkyRuntime` 契约向 AutoTune 等消费者暴露 `hasActiveTasks()` / `reloadSettings()`，同时消费 `CruiseSignalsApi`。

### 🧪 实验性

- **C2ME OpenCL 批处理与内存门控**：`C2MEOpenCLBatchPolicy`、`C2meRuntimeLimiter`、`VoxyFinalDrainCoordinator` 等高压调度策略会随工作负载与物理内存自动调节。

### ⚠️ 已知限制

- 依赖外部独立契约模组 `roadweaver_api`（`>=1.4.0`）、`chunky`、`plaincraft-lithostitched-biome-optimizer` 与 `c2me-opts-accel-opencl`；缺少上述依赖将无法通过 Fabric Loader 启动校验。
- 本仓库构建时 `compileJava` 启用了 `-proc:none`（暂未生成 mixin refmap），且部分源码保留了反编译恢复后的 intermediary 残留。资源统一存放在 `src/main/resources/`，详见 [已知问题与维护](docs/maintenance/known-issues.md)。

---

## 环境与依赖

| 项目 | 要求 / 说明 |
| --- | --- |
| 运行端 | **客户端 & 服务端通用**（`environment: *`）；UI 与快捷键仅在客户端加载 |
| Minecraft / Loader | Minecraft `1.21.1` / Fabric Loader `>=0.16.0`（构建目标 `0.19.3`）/ Java `21` |
| 必需依赖（`depends`） | `roadweaver_api >=1.4.0`、`fabric-lifecycle-events-v1`、`fabric-networking-api-v1`、`chunky`、`plaincraft-lithostitched-biome-optimizer`、`c2me-opts-accel-opencl` |
| 互斥冲突（`breaks`） | `plaincraft_chunky_time_freeze`（已合入本模组 `ChunkyTimeFreeze`） |
| 建议配合（`suggests`） | `modmenu`、`cloth-config`、`voxy`、`voxyworldgenv2` |

---

## 常用命令与快捷键

- **巨构直线预生成**。在主世界用 `/chunky line erdtree` 预生成到黄金树，用 `/chunky line city` 预生成到圣名之城。以执行时玩家所在区块和目标中心区块连线，左右各 10 个区块，含中线共 21 个区块宽。用 `/chunky line status` 查看进度，`/chunky line cancel` 只取消本次直线任务。需要权限等级 2。
- **长城群系**。在主世界用 `/chunky wall` 预生成当前已发布的全部长城群系，用 `/chunky wall status` 查看进度，用 `/chunky wall cancel` 取消。需要权限等级 2。原来的 `/greatwall chunky` 同样可用。
- **客户端快捷键**。默认键 `P`，已改键的客户端沿用玩家绑定。选择「当前位置」可以直接输入半径或使用 `−`、`+` 微调。其他三个目标从主世界的已发布布局读取范围。需要权限等级 2，联机请两端同时更新。
- **预生成控制命令**（权限等级 2）
  - `/plaincraftchunky start <radiusChunks> <workingCount>`（需由玩家执行）
  - `/plaincraftchunky cancel`
  - `/plaincraftchunky enable` / `/plaincraftchunky disable`
  - `/plaincraftchunky status`
- **昼夜冻结控制命令**：
  - `/plaincraftchunktime status`
  - `/plaincraftchunktime on` / `/plaincraftchunktime off`（权限等级 2）
  - `/plaincraftchunktime auto on` / `/plaincraftchunktime auto off`（权限等级 2）

操作、计数口径和道路与河流的规划范围见 [配置与命令指南](docs/guide/configuration.md)。

---

## 构建说明

1. 先在同级目录 `../plaincraft-worldgen-api` 构建 RoadWeaver 契约 jar：`api/build/contract/roadweaver-api-contract-named.jar`。
2. 通过 `-PinstanceModsDir=<目录>` 提供上游运行件目录（需包含唯一匹配的 `*Chunky-Fabric-1.4.23.jar`、`*sodium-fabric-0.8.13+mc1.21.1.jar`、`*modmenu-11.0.4.jar`、`cloth-config-15.0.140-fabric.jar`），或放入 `libs/upstream/`。
3. 执行构建（示例使用 Gradle 离线构建）：

```powershell
.\gradlew.bat build --offline --console=plain -PinstanceModsDir=<minecraft-instance>/mods
```

---

## 许可证

遵循 `src/main/resources/fabric.mod.json` 声明：**`MIT`**。
---

## 🧩 云游四海生态

本项目属于 **[云游四海（PlainCraft）](https://github.com/My-World-Traveling-the-World)** Minecraft 1.21.1 Fabric 开源模组生态：

- 🌏 **[云游四海组织主页](https://github.com/My-World-Traveling-the-World)** — 全生态 44 个公开模组/组件索引与世界生成架构总览
- 🔌 **[PlainCraft-Worldgen-API](https://github.com/My-World-Traveling-the-World/PlainCraft-Worldgen-API)** — 公共世界生成与负载协同前置契约（`roadweaver_api`）
- 🌊 **[Streams-Reflowing](https://github.com/My-World-Traveling-the-World/Streams-Reflowing)** → 🏯 **[PlainCraft-Great-Wall](https://github.com/My-World-Traveling-the-World/PlainCraft-Great-Wall)** → 🛤️ **[Roadweaver-Remastered](https://github.com/My-World-Traveling-the-World/Roadweaver-Remastered)** — 主世界严格串行生成核心三部曲
