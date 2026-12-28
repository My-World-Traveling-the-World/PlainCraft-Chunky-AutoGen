<div align="center">

# 🗺️ 云游四海 · Chunky 智能预生成与流式调度

### PlainCraft Chunky AutoGen

基于玩家移动、传送与硬件压力的 Chunky 自动预生成、C2ME/OpenCL 并发协调、Voxy 背压控制与巨树/地表流式优化模组。

![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-62B47A?style=flat-square)
![Fabric Loader](https://img.shields.io/badge/Fabric_Loader-%3E%3D0.16.0-DBD0B4?style=flat-square)
![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square)
![Mod ID](https://img.shields.io/badge/Mod_ID-plaincraft--chunky--autogen-4A90E2?style=flat-square)
![Version](https://img.shields.io/badge/Version-0.7.47--chunky--runtime-7B68EE?style=flat-square)
![Environment](https://img.shields.io/badge/Environment-Client_%26_Server-2EA44F?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)
[![GitHub Stars](https://img.shields.io/github/stars/My-World-Traveling-the-World/PlainCraft-Chunky-AutoGen?style=flat-square)](https://github.com/My-World-Traveling-the-World/PlainCraft-Chunky-AutoGen/stargazers)
[![GitHub Issues](https://img.shields.io/github/issues/My-World-Traveling-the-World/PlainCraft-Chunky-AutoGen?style=flat-square)](https://github.com/My-World-Traveling-the-World/PlainCraft-Chunky-AutoGen/issues)

[文档中心](docs/README.md) · [配置与命令指南](docs/guide/configuration.md) · [系统集成总览](docs/integration/overview.md) · [已知问题与维护](docs/maintenance/known-issues.md) · [交接记录](HANDOFF.md)

</div>

---

## 核心功能与状态

### ✅ 已实现

- **自动与触发式 Chunky 预生成**：根据 `startupDelaySeconds`、玩家移动距离（`movementThresholdChunks`）和维度切换/远距离传送（`teleportAutoTaskEnabled`）自动创建并管理 Chunky 圆形/同心圆预生成任务，且每个存档仅执行一次开局任务（通过 `<world>/plaincraft-chunky-autogen-startup.properties` 标记）。
- **自适应并发与帧率/Tick 保护**：`AdaptiveChunkController` 结合客户端 FPS、服务端 MSPT、JVM 堆占用与窗口焦点动态调节 Chunky `workingCount` 与 OpenCL 并发；支持 ESC 暂停降帧加速与 Turbo 模式。
- **Voxy 背压与线程调优**：监控 Voxy ingest/save 延迟与积压，动态调节后台线程地板与背压阈值，避免主线程/渲染线程脉冲卡顿。
- **昼夜循环自动冻结（已合入 `ChunkyTimeFreeze`）**：通过 `ChunkyRuntimeApi.hasActiveTasks()` 轮询预生成任务状态，仅在原本开启 `doDaylightCycle` 时自动暂停昼夜循环，任务结束或异常退出恢复后自动归还；互斥替代旧独立包 `plaincraft_chunky_time_freeze`。
- **手动控制界面与 Mod Menu 配置**：客户端默认按 **`P`** 键打开手动控制面板（`PlainCraftChunkyManualScreen`）；支持 Mod Menu + Cloth Config 图形配置页及 BossBar 进度条显示策略。
- **区块 NBT 快速压缩**：通过 `NbtIoFastCompressionMixin` 使用可配置的 zlib 压缩级别（默认 `1`，兼顾写入速度与体积）。
- **巨树与地表 rule 编译优化**：内置巨树检测缓存、写批处理、区域索引、BWG `swamp_grass_block_delta` 配置修正及地表序列编译加速 Mixin。
- **RoadWeaver 标准契约对接**：注册 `chunky-autogen` 与 `chunky-teleport` 两路 `RoadLoadSignals`，并通过 `ChunkyRuntime` 契约向 AutoTune 等消费者暴露 `hasActiveTasks()` / `reloadSettings()`，同时消费 `CruiseSignalsApi`。

### 🧪 实验性

- **C2ME OpenCL 批处理与内存门控**：`C2MEOpenCLBatchPolicy`、`C2meRuntimeLimiter`、`VoxyFinalDrainCoordinator` 等高压调度策略会随工作负载与物理内存自动调节。

### ⚠️ 已知限制

- 依赖外部独立契约模组 `roadweaver_api`（`>=1`）、`chunky`、`plaincraft-lithostitched-biome-optimizer` 与 `c2me-opts-accel-opencl`；缺少上述依赖将无法通过 Fabric Loader 启动校验。
- 本仓库构建时 `compileJava` 启用了 `-proc:none`（暂未生成 mixin refmap），且部分源码保留了反编译恢复后的 intermediary 残留。资源统一存放在 `src/main/resources/`，详见 [已知问题与维护](docs/maintenance/known-issues.md)。

---

## 环境与依赖

| 项目 | 要求 / 说明 |
| --- | --- |
| 运行端 | **客户端 & 服务端通用**（`environment: *`）；UI 与快捷键仅在客户端加载 |
| Minecraft / Loader | Minecraft `1.21.1` / Fabric Loader `>=0.16.0`（构建目标 `0.19.3`）/ Java `21` |
| 必需依赖（`depends`） | `roadweaver_api >=1`、`fabric-lifecycle-events-v1`、`chunky`、`plaincraft-lithostitched-biome-optimizer`、`c2me-opts-accel-opencl` |
| 互斥冲突（`breaks`） | `plaincraft_chunky_time_freeze`（已合入本模组 `ChunkyTimeFreeze`） |
| 建议配合（`suggests`） | `modmenu`、`cloth-config`、`voxy`、`voxyworldgenv2` |

---

## 常用命令与快捷键

- **长城群系**。配套长城模组发布路线后，在主世界用 `/greatwall chunky` 沿墙预生成，用 `/greatwall chunky status` 看进度，用 `/greatwall chunky cancel` 取消。需要权限等级 2。
- **客户端快捷键**：按 `P`（`key.plaincraft-chunky-autogen.open_manual_screen`，分类 `key.categories.plaincraft`）打开手动预生成控制界面。
- **预生成控制命令**（权限等级 2）
  - `/plaincraftchunky start <radiusChunks> <workingCount>`（需由玩家执行）
  - `/plaincraftchunky cancel`
  - `/plaincraftchunky enable` / `/plaincraftchunky disable`
  - `/plaincraftchunky status`
- **昼夜冻结控制命令**：
  - `/plaincraftchunktime status`
  - `/plaincraftchunktime on` / `/plaincraftchunktime off`（权限等级 2）
  - `/plaincraftchunktime auto on` / `/plaincraftchunktime auto off`（权限等级 2）

完整参数说明请阅读 [配置与命令指南](docs/guide/configuration.md)。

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
