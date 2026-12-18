# 系统集成总览

`plaincraft-chunky-autogen` 在 PlainCraft 世界生成体系中承担**服务端预生成总控与资源让渡枢纽**角色，通过 `roadweaver_api` 标准契约与直接/桥接机制和周边模组协作。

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
