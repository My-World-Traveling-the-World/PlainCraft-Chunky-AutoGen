# 配置与命令指南

## 1. 相关配置文件

| 文件路径 | 作用 |
| --- | --- |
| `config/plaincraft-chunky-autogen.properties` | 主配置文件，控制自动任务、自适应并发、Voxy 背压、OpenCL 与压缩级别 |
| `config/plaincraft-chunky-time-freeze.properties` | 昼夜冻结崩溃恢复标记文件（仅在冻结期间存在） |
| `<world>/plaincraft-chunky-autogen-startup.properties` | 存档级开局任务完成标记；删除该文件可让该存档重新执行一次开局预生成 |

> **说明**：当整合包同时安装 `plaincraft-autotune` 时，AutoTune 在 `preLaunch` 阶段会依据硬件档位同步并覆写部分自适应参数；在 Mod Menu 中保存本模组配置时，也会反向镜像写入 `config/plaincraft-autotune.json` 的相关字段。

---

## 2. 核心配置项与默认值

### 自动预生成调度（`PlainCraftChunkyAutoGen`）

| 键名 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 是否开启自动定时与传送预生成 |
| `profile` | `playable` | 预设模式标识（`playable` / `balanced` / `aggressive`） |
| `radiusChunks` | `64` | 常规自动任务半径（单位：区块，`64` 区块 = `1024` 方块） |
| `startupAggressive` | `true` | 每个世界是否启用一次开局预生成 |
| `startupRadiusChunks` | `64` | 开局任务半径（区块） |
| `startupWorkingCount` | `96` | 开局任务初始目标工作数（`0` 为使用 Chunky 默认） |
| `steadyWorkingCount` | `64` | 常规任务目标工作数 |
| `intervalMinutes` | `30` | 自动巡检间隔（分钟，范围 `1..1440`） |
| `startupDelaySeconds` | `45` | 进服后延迟启动开局任务秒数（范围 `1..3600`） |
| `emptyPlayerRetrySeconds` | `2` | 暂无玩家在线时的重试间隔（秒，范围 `1..60`） |
| `movementThresholdChunks` | `32` | 玩家位移不足该区块数时跳过重建 |
| `teleportAutoTaskEnabled` | `true` | 跨维度或单 tick 远距离传送后是否自动建立预生成任务 |
| `teleportRadiusChunks` | `64` | 传送触发任务半径（区块） |
| `teleportWorkingCount` | `64` | 传送触发任务工作数（`0` 则沿用 `steadyWorkingCount`） |
| `teleportCooldownMinutes` | `0` | 传送自动任务冷却时间（分钟） |
| `teleportDistanceThresholdChunks` | `48` | 同维度远距离传送触发阈值（区块） |
| `shape` / `pattern` | `circle` / `concentric` | 传递给 Chunky 的形状与扫描模式 |
| `cancelBeforeStart` | `true` | 建立新任务前是否先取消旧 Chunky 任务 |
| `forceLoadExistingChunks` | `true` | 自动确保 `config/chunky/config.json` 开启 `forceLoadExistingChunks` |
| `bossBarDisplayMode` | `always` | Chunky 顶部进度条显示模式：`always` / `inventory` / `hidden` |
| `chunkyEscPausedFpsLimit` | `1` | 仅 Chunky 运行且打开 ESC 菜单时生效；`0` 不限，默认 `1` |
| `chunkyNbtCompressionLevel` | `1` | 区块写盘 zlib 压缩级别（`0..9`；`0` 不压缩，`1` 速度优先，`6` 原版默认） |

### 自适应并发与 OpenCL（`AdaptiveChunkController`）

| 键名 | 默认值 | 说明 |
| --- | --- | --- |
| `adaptiveChunkyEnabled` | `true` | 启用 FPS/MSPT/堆占用驱动的并发调节 |
| `adaptiveChunkyMinWorkingCount` | `4` | 并发下限（范围 `1..64`） |
| `adaptiveChunkyMinimumTargetFps` | `60.0` | 目标保底帧率（`20..240`） |
| `adaptiveChunkyPreserveFpsPercent` | `80.0` | 相对空闲基准帧率的保留百分比（`50..100`） |
| `adaptiveChunkyTargetTickMillis` | `40.0` | 目标服务端 Tick 耗时上限（ms） |
| `adaptiveChunkyCriticalTickMillis` | `50.0` | 临界退让 Tick 耗时阈值（ms） |
| `adaptiveChunkyFullSpeedWhenUnfocused` | `true` | 窗口失焦时是否允许全速预生成 |
| `chunkyTurboModeEnabled` | `true` | 失焦或主菜单/暂停时启用低帧率 Turbo 模式 |
| `chunkyTurboTargetFps` | `15` | Turbo 模式帧率上限（`5..60`） |
| `chunkyTurboPauseHugeTreeLiving` | `true` | 预生成加速期间暂停巨树生物力学更新 |
| `adaptiveChunkyAdjustmentMillis` | `250` | 调节采样间隔（ms） |
| `adaptiveChunkyIncreaseMillis` | `500` | 并发爬升步进间隔（ms，范围 `100..10000`） |
| `adaptiveChunkyStartupInitialWorkingCount` | `4` | 开局爬坡初始并发 |
| `adaptiveChunkyStartupRampMillis` | `5000` | 开局爬坡间隔（ms） |
| `adaptiveOpenclEnabled` | `true` | 启用 OpenCL 并发自适应 |
| `adaptiveOpenclMinTasks` / `MaxTasks` / `InitialTasks` | `1` / `8` / `4` | OpenCL 并发范围与初始值 |
| `adaptiveTargetHeapPercent` / `Critical` / `Healthy` | `80.0` / `90.0` / `72.0` | 堆内存压力目标、临界降载与恢复阈值 |
| `playerChunkPriorityEnabled` | `true` | 玩家移动/交互优先让路开关 |
| `playerChunkPriorityMovingCap` | `4` | 玩家移动时后台并发上限 |

---

## 3. 游戏内命令与操作界面

### 命令列表

长城选区来自本次主世界已发布的墙段和楼体，按群系外扩后取区块并集。无限墙只处理执行时已发布的部分。现有任务结束后再启动长城选区。区块检查包含跳过的已完整区块，实际生成数可能更少。长城命令会启用逐块已生成检查，普通选择仍读取 Chunky 的 `forceLoadExistingChunks`。每个存档复用一个 `plaincraft-wall-*.csv`，停服恢复时需要这张坐标表。

| 命令 | 权限 | 说明 |
| --- | --- | --- |
| `/greatwall chunky` | 2 | 取长城群系选区，预检实际命中的道路区域后交给 Chunky |
| `/greatwall chunky status` | 2 | 显示预检区域或已检查区块数 |
| `/greatwall chunky cancel` | 2 | 取消当前长城选区，保留已生成的地形 |
| `/plaincraftchunky start <radiusChunks> <workingCount>` | 权限等级 2 的玩家 | 以玩家当前位置为中心立即启动 Chunky 任务（半径 `1..8192`，工作数 `0..2048`） |
| `/plaincraftchunky cancel` | 权限等级 2 | 执行 `chunky cancel` 与 `chunky confirm` 并重置状态 |
| `/plaincraftchunky enable` / `disable` | 权限等级 2 | 动态开启/关闭自动预生成调度 |
| `/plaincraftchunky status` | 权限等级 2 | 查看当前自动任务与调度摘要 |
| `/plaincraftchunktime status` | 默认 | 查看昼夜规则、自动冻结开关与当前 Chunky 任务状态 |
| `/plaincraftchunktime on` / `off` | 权限等级 2 | 手动开启或冻结 `doDaylightCycle` |
| `/plaincraftchunktime auto on` / `auto off` | 权限等级 2 | 开启/关闭自动冻结；关闭时会立即恢复由本模组暂停的昼夜循环 |

### 客户端快捷界面与 Mod Menu

- **手动控制界面**：按默认热键 **`P`** 打开 `PlainCraftChunkyManualScreen`，可切换「开启/关闭」、输入区块半径，并循环选择预设档位（`温和=64`、`极速=128`、`激进=192`）。
- **Mod Menu**：在 Mod Menu 中点击本模组或 `Chunky` 图标可进入 Cloth Config 图形设置页。
