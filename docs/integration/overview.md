# 系统集成总览

`plaincraft-chunky-autogen` 在 PlainCraft 世界生成体系中承担**服务端预生成总控与资源让渡枢纽**角色，通过 `roadweaver_api` 标准契约与直接/桥接机制和周边模组协作。

## 预生成入口

| 入口 | 执行方 | 用途 |
| --- | --- | --- |
| `/chunky` 原生命令 | Chunky | 选择范围、生成区块、保存进度和恢复任务。 |
| 手动菜单、`/plaincraftchunky`、`/chunky wall`、`/chunky line` | Chunky AutoGen 调用 Chunky | 圆形、长城群系和两条巨构走廊。`/greatwall chunky` 共用长城任务。自动触发由 `enabled` 控制，关闭后仍可手动提交。 |
| `/plaincraftchunktime` | Chunky AutoGen 内置 `ChunkyTimeFreeze` | 控制预生成期间的昼夜循环。 |
| `/vss chunky` | VSS 自有队列 | 为远景生成真实区块列，受 VSS 的 `enableChunkGeneration` 控制，单独查询进度。 |

AutoGen 通过 `PlanningReadinessApi` 向道路请求选区就绪。长城提供已发布的群系区块，巨构直线使用当前位置和目标中心。道路后端支持 `CorridorPlanning` 时，先按清单预热河网，再逐区检查道路，最后复核两侧村庄。每个阶段跨刻收取异步结果，完成后交给原生任务。具体覆盖规则见[配置与命令指南](../guide/configuration.md#道路和河流会规划到哪里)。

## 协同架构图

```mermaid
flowchart LR
    AutoTune["plaincraft-autotune\n(preLaunch 硬件调优)"] -->|"写配置 + ChunkyRuntimeApi.reloadSettings()"| AutoGen["plaincraft-chunky-autogen"]
    AutoGen -->|"RoadLoadSignals (chunky-autogen / chunky-teleport)"| RW["roadweaver_api"]
    AutoGen -->|"ChunkyRuntime (hasActiveTasks / reloadSettings)"| RW
    HyperSpeed["plaincraft_hyperspeed_lod_cruise"] -->|"CruiseSignalsApi"| RW
    RW -->|"读 CruiseSignalsApi"| AutoGen
    AutoGen -->|"查询 active() 暂停普通准入"| Twilight["plaincraft_twilight_teleport_intent_filter"]
    AutoGen -->|"调度 / 并发限制"| Chunky["Chunky & C2ME OpenCL"]
    AutoGen -->|"背压 & 线程地板"| Voxy["Voxy & 巨树 / 地表规则"]
```

---

## 与各模组的集成关系

| 对接对象 | 通信方式 | 核心作用 |
| --- | --- | --- |
| **`roadweaver_api`** | 编译期契约 + 运行期注册表 | 通过 `RoadWeaverLoadSignals`（`ownerId="chunky-autogen"`, `PREGENERATION`）和 `ChunkyTeleportLoadSignals`（`ownerId="chunky-teleport"`, `TELEPORT`）向 RoadWeaver / C2ME QoS / Streams 暴露负载与线程建议。 |
| **`plaincraft-autotune`** | `ChunkyRuntimeApi` + `config/plaincraft-chunky-autogen.properties` | AutoTune 在启动期写入硬件档位参数并调用 `ChunkyRuntimeApi.reloadSettings()` 热刷新；Mod Menu 保存时同步回写 `plaincraft-autotune.json`。 |
| **`plaincraft_hyperspeed_lod_cruise`** | `CruiseSignalsApi`（25ms 缓存） | 巡航期间读取 `cpuProtectionActive()` 与 `sodiumBuilderThreadLimit()`，让区块预生成主动退让 CPU/Sodium 构建线程。 |
| **`plaincraft_twilight_teleport_intent_filter`** | 反射探测 `TeleportDestinationPrewarmer.active()`（及 `GatewayPrewarmManager.active()`） | 检测到传送目的地预热激活时，`ChunkyRuntimeSafety` 通过传送准入令牌暂停普通 Chunky semaphore 准入（带超时熔断），优先保障目的地 7×7 区块加载。 |
| **`Chunky` / `C2ME` / `Voxy`** | 命令行下发 + Mixin 背压与批处理控制 | 控制 Chunky 并发上限、C2ME OpenCL 批处理与任务队列、Voxy ingest/save 背压与后台线程数。 |
| **`plaincraft_chunky_time_freeze`** | 已合入（`breaks` 声明） | 原独立昼夜冻结模组已并入 `ChunkyTimeFreeze`，禁止与旧包共存。 |
