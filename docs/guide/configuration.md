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
| `chunkyTurboModeEnabled` | `true` | 预生成期间联动区块与 OpenCL 并发，失焦或暂停时限制游戏帧率 |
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

Turbo 每 100 毫秒检查堆压力，区块回交或远景队列释放额度时唤醒提交线程。以 28 个在途区块和 16 个设备名额为例，压力 1、2、3 档的基础额度依次为 21/12、14/8、4/2。手动命令、菜单选区和开局任务读取 AutoTune 发布的回收后堆占用整数百分比。

回收后占用至多 75% 时，1、2 档均可使用 28 个在途区块，恢复间隔从 1 秒缩短至 250 毫秒。占用升至 77% 后退出该档。占用至多 81% 时，1、2 档可分别使用 28、21 个在途区块，达到 83% 或进入紧急档时收回额外额度。额外额度仅用于区块提交，OpenCL 按原压力档分配。定时与传送触发的后台任务还会考虑前台帧率。暂停或失焦时沿用 Turbo 画面帧率限制。

### 长时间预生成

每次申请新任务都会检查瞬时堆占用。普通模式和 Turbo 共用暂停线。8 GiB 及以下的堆缺少 AutoTune 信号时，按一秒内的堆占用低点与 GC 耗时判断压力。

| Java 最大堆 | 暂停新提交 | 逐档恢复 |
| --- | --- | --- |
| < 10 GiB | ≥ 93% | < 89% |
| 10 至不足 12 GiB | ≥ 94% | < 90% |
| 12 至不足 14 GiB | ≥ 95% | < 91% |
| ≥ 14 GiB | ≥ 96% | < 92% |

堆用量距离暂停线不足两个百分点并持续 250 毫秒时，先降低提交速率。暂停时允许在途区块和 OpenCL 计算完成，同时持续检查并排空远景队列。持续暂停满两秒且在途归零后，每轮释放一次可重建的冷缓存，本地菜单显示「等待内存回收」。已暂停的任务只有在瞬时用量降至两条线之间、且 AutoTune 确认上次回收后占用低于恢复线时，才允许每两秒试投一块。达到暂停线时，试投也会停止。Voxy 启用 Sodium 线程共享后，专用线程数由 Voxy 按可借用的构建线程计算。

### 内存诊断

任务开始、每分钟和结束时记录堆占用、GC 次数与耗时。多个维度同时运行时共用一轮基线，下一轮重新计数。`Java cache estimates` 按可用模组列出 Chunky AutoGen、Voxy、VSS、长城、河流和道路的主要 Java 缓存估算，括号里是相对本轮起点的变化，单位为 MiB。统计范围限于各模组登记的数据结构，显存、堆外内存和临时对象另计。

以下 JVM 参数默认关闭。两者同时开启时优先使用堆转储。

- `-Dplaincraft.chunky.heapHistogramOnPressure=true` 在连续两次高压采样之间发生 GC 后，每进程采集一次 HotSpot `-all` 对象直方图。记录前八类对象、各包浅层占用和地形对象数量。统计包含尚未回收的对象，遍历堆时线程会短暂停顿。
- `-Dplaincraft.chunky.heapDumpOnPressure=true` 在采样占用达到 97%、已用堆至多 8 GiB 且可用空间至少为已用堆的 1.2 倍时，向 `plaincraft-dumps` 写入一次堆转储，供分析对象引用链。

---

## 3. 游戏内命令与操作界面

### 命令列表

巨构直线以玩家执行命令时所在的主世界区块为起点，读取当前存档已发布的黄金树或圣名之城中心区块作为终点。移动、传送及重新进档都沿用提交时的选区。目标尚未发布或已在中心区块时，命令会提示原因。`/plaincraftchunky line` 也支持下表的四个子命令。

带宽为中线加左右各 10 个区块，共 336 格。斜线按区块中心到直线的垂直距离选取，两端在起点与终点处垂直截断。预检只申请沿线命中的 32×32 区块区域，Chunky 按坐标表逐块检查，跳过已完整的区块。检查总数包含跳过的区块。等已有任务完成，或处理好已暂停的任务后再提交。恢复时保留对应的 `plaincraft-line-*.csv`。

长城选区来自本次主世界已发布的墙段和楼体，按群系外扩后取区块并集。无限墙只处理执行时已发布的部分。现有任务结束后再启动长城选区。区块检查包含跳过的已完整区块，实际生成数可能更少。长城命令会启用逐块已生成检查，普通选择仍读取 Chunky 的 `forceLoadExistingChunks`。每个存档复用一个 `plaincraft-wall-*.csv`，停服恢复时需要这张坐标表。

长城和巨构直线续跑依赖原表的坐标顺序。若状态提示坐标表校验失败，恢复本档对应的原始 CSV 后重新进档。手动暂停的任务用 `/chunky continue` 继续。旧队列首次通过校验后会记录有序坐标摘要。

| 命令 | 权限 | 说明 |
| --- | --- | --- |
| `/chunky line erdtree` | 权限等级 2 的玩家 | 从当前位置直线预生成到黄金树中心 |
| `/chunky line city` | 权限等级 2 的玩家 | 从当前位置直线预生成到圣名之城中心 |
| `/chunky line status` | 2 | 查看目标、预检区域或已检查区块数 |
| `/chunky line cancel` | 2 | 取消当前巨构直线预检或生成，保留已生成地形 |
| `/chunky wall` | 2 | 预生成已发布的全部长城群系，预检实际命中的区域 |
| `/chunky wall status` | 2 | 显示预检区域或已检查区块数 |
| `/chunky wall cancel` | 2 | 取消当前长城选区，保留已生成的地形 |
| `/plaincraftchunky start <radiusChunks> <workingCount>` | 权限等级 2 的玩家 | 以玩家当前位置为圆心申请预生成，半径 `1..8192` 区块，菜单传入 `0` 使用服务端自动并发 |
| `/plaincraftchunky cancel` | 权限等级 2 | 撤回当前选区预检或停止对应的生成任务，等待在途区块完成。没有协调选区时交由原生 Chunky 取消 |
| `/plaincraftchunky enable` / `disable` | 权限等级 2 | 动态开启/关闭自动预生成调度 |
| `/plaincraftchunky status` | 权限等级 2 | 查看当前自动任务与调度摘要 |
| `/plaincraftchunktime status` | 默认 | 查看昼夜规则、自动冻结开关与当前 Chunky 任务状态 |
| `/plaincraftchunktime on` / `off` | 权限等级 2 | 手动开启或冻结 `doDaylightCycle` |
| `/plaincraftchunktime auto on` / `auto off` | 权限等级 2 | 开启/关闭自动冻结；关闭时会立即恢复由本模组暂停的昼夜循环 |

安装长城后，`/greatwall chunky` 和 `/plaincraftchunky wall` 也支持启动、`status`、`cancel`。如果其他模组已注册 `/chunky wall`，请使用这两个入口之一。

### 手动预生成菜单

默认按 `P` 打开。实际按键以游戏键位设置为准。联机时两端使用 0.7.50 和公共 API 1.4.0，沿用 0.7.49 的菜单协议。服务端校验权限等级 2。菜单中的插画用于辨认目标，坐标、距离、可用范围和进度来自当前游戏。

| 选择 | 操作 |
| --- | --- |
| 当前位置 | 默认选中。以玩家为圆心，半径取 `radiusChunks`，可用 `−`、`+` 调节或直接输入。手动圆形与自动调度的 `shape` 分开生效 |
| 万里长城 | 读取已发布的全部群系区块数量，点击开始时重新取本次选区 |
| 黄金树、圣名之城 | 查看水平距离。点击开始时从玩家所在区块向目标中心取直线，两侧各 10 区块 |

点击「开始预生成」提交一项任务。预检显示已就绪区域数，生成后显示已检查区块数、总数和剩余数量。已完整而跳过的区块也计入已检查数量。关闭菜单后仍会继续运行，重新打开可查看当前进度。取消需要二次确认，服务端核对任务编号后才执行，已生成区块保留。

通过 Mod Menu 中的本模组或 `Chunky` 图标可进入 Cloth Config 设置页。

### 道路和河流会规划到哪里

1. **Chunky 区块**。长城取群系并集，巨构直线按垂直距离取带状选区。两者都使用原生 CSV 迭代器，外接方形只用于边界裁剪。坐标表缺失或数量不符时会停止这一项。
2. **就绪预检**。坐标按 32×32 区块分区，负坐标向下取整。只请求清单命中的区域，已就绪区域可以复用。弯折长城离线样例命中 17 个区域，外接矩形覆盖 81 个。长斜线 `(-1250,800) → (1250,-800)` 命中 189 个区域，外接矩形覆盖 4,160 个。
3. **先预热河网**。配套道路后端实现 `CorridorPlanning` 时，区域预检前先按长城或巨构清单覆盖沿线河流板块，包含无路无村区段。每个命中的 2×2 区块格只用一个采样中心，查询 64 格邻域。水系走向和施工高度由河流模组决定，`maxRiverPlanY` 默认 140。
4. **道路与补采**。首次规划时最多 4 个连续区域共享预测和地形求解。各区按原窗口选边、裁剪、补边，再去重。每边留 32 区块接边，候选搜索可向外延伸。逐区提交道路 XZ 列，补采 64 格河流邻域。路线折返保留再次进入本区的各段，改线或撤稿刷新索引。
5. **两侧接路**。长城和巨构选区完成区域检查后，按局部走向分段，从沿线已发现的村庄中每侧各取最近一座。孤村优先连接已有路网，其次尝试邻村。长城按同侧补接，保留群系和墙体保护。距离、地形和结构条件允许时才会提交计划。预检通过后由原生 Chunky 加载区块。
6. **进度与恢复**。菜单计数按区域累计。区域失败独立重试，持续 `UNKNOWN` 时记录降级后放行。预检异常会停止该选区。恢复时保留原有 CSV。圆形选区沿用区域检查，按 Chunky 1.4.23 的半径加半个区块覆盖边界。
