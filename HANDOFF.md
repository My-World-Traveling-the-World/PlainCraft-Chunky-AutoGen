# Chunky AutoGen 开发交接

## 2027-01-02　8 GiB 长时间预生成

普通和 Turbo 提交共用硬暂停线，手动和开局任务在内存健康时沿用原并发额度。持续高压时允许已提交区块和 OpenCL 工作排空。暂停满两秒、排空且缺少试投余量时释放一轮派生缓存。内存回落后按档恢复。多维任务以首个开始和最后结束划分 GC 统计周期。[阈值和诊断](docs/guide/configuration.md#长时间预生成)

巨树按字节预算缓存最终切片，8 GiB 堆的上限为 64 MiB。并发请求共用构建，放置异常时释放名额，成功的切片才登记完成。精查范围按 THT 传入的两个 XZ 角点计算，避免把起点 Z 当作终点 X。Trek 高度查询使用有限的弱引用上下文。区块回调回收未消费的 Voxy 摄取标记，关闭存档时清理索引。

离线回放 373 条分钟记录。持续高压的 244 条记录按每 100 毫秒评估，旧版最多放行 7,304 次试投，新版为 0。模拟回收后恢复到 32 个并发名额。真实整包长时间运行的峰值仍待实测。

## 0.7.57　手动预生成与后台任务

`generationPriorityActive()` 供 C2ME 识别世界启动、选区预检与手动任务。Turbo 手动及启动任务只按堆压力降档，保留远景积压等待。普通跑图时 Sodium 构建并发按帧率和堆压力单独收紧。构建任务完成时唤醒一名等待者，另有 25 毫秒的预算恢复复查。

## 0.7.55　跑图时的 Voxy 调度

普通跑图时 `enqueueIngest` 跳过两次调用栈扫描。Chunky 任务运行时，空节过滤和摄取背压共用一次来源判断。注册和关闭按服务互斥，已有队列的提交、完成与积压查询通过并发表直接取状态。采样旧世界的慢队列时，新世界仍可提交。

离线构建 15 项通过。旧版在慢保存服务回放中阻塞到 2 秒测试超时，新版在旧服务恢复前即完成前台提交。Fabric 离线载入验证了 Voxy 0.2.15 的摄取、过滤、保存和 Chunky 任务钩子。实机帧率待跑图复测。

## 0.7.54　出生点区块等待 OpenCL 名额

2027-01-01 新档河流完成后，主线程在初始出生点等待区块。三份含虚拟线程的快照都显示 4 个 `CLServerWorldContext.borrowCommandQueue` 等待者。C2ME 在 02:09:05 读取容量 4，AutoTune 随后将下次启动配置写为 16，Chunky 初始上限为 10。旧逻辑把可用的 4 个名额误算为已有 12 个任务在途，空队列无法开始第一个任务。

现在每个设备在 C2ME 设备锁内记录扣减前的实际容量。没有 Chunky 任务时透传可用名额。预生成时继续按本设备的可用数和自适应上限节流，允许设备耗尽时返回零。C2ME 的 GPU 生成和多线程调度继续启用。

使用当时的配置副本和发行包回放，旧版四次输入 4 均返回 0，新版四次均返回 4。双设备、队列耗尽、预生成限流及结束恢复均通过。Gradle 离线构建的 15 项任务通过。

已部署至 WAYFARING，SHA-256 前 14 位为 `a0223e27471c3f`。离线加载安装组合时已检查 OpenCL 设备上的独立队列字段和借用入口。实机复测应在 `STREAMS_STARTUP_READY` 后看到出生点继续生成，随后进入长城编译和初始道路阶段。

## 0.7.53　巨树精查兼容

已部署到 WAYFARING。客户端回读 SHA-256 前 14 位 `70b336b486f187`，与构建产物相同。

`TreeDetectionRegionMixin` 已接管两次区块状态查询和一次结构引用读取。将这两个旧重定向方法移到 `TreeLegacyRegionReadsMixin`，由 `ChunkyMixinPlugin` 按巨树包内的实际实现选择。保留 `TreeDetailedDetectionTelemetryMixin` 的入口、退出、缓存和计时。

JDK 21 全量构建执行 15 项任务。用当前客户端的 Fabric Loader 离线加载巨树精查类，确认巨树的 `scanStatus`、`scanReferences` 和 AutoGen 的 `beginDetection` 同时生效，旧的两个重定向没有重复注入。走廊派发、河流与长城就绪等待、暂停恢复和取消检查通过。

## 0.7.52　任务 4　长城及巨构 CSV 与暂停游标的一致性

- [x] 0.7.51 的原生 Chunky 1.4.23 回放保留游标 1，把原表 `[0,1,2,64]` 的第二项换为 32，Z 均为 0。恢复后向预检区域外的 `(32,0)` 发出请求，最终计数 4/4。乱序和重复表也被接纳。见本仓 `build/command-check/csv-before.log`。
- [x] 新建选区保存有序 64 位区块键的 SHA-256。恢复时先异步读取 CSV，核对本档文件名、数量、唯一性、边界、实际命中的区域及顺序摘要，再申请河网、道路和村庄复核。派发时核对原生 `CsvChunkIterator` 已装入的实际剩余坐标、边界与游标。校验失败释放预检和独占，保留队列与游标。恢复原表后重新进档，手动暂停的任务用 `/chunky continue` 续跑。
- [x] 兼容旧队列。首次通过可用字段校验时补写摘要。旧格式缺少原始行序证据，首次升级前、同边界同区域内的行序变化无法追溯。旧版手动暂停若只剩原生任务，核对本档文件名、非空 CSV 和游标范围后走原生续跑。
- [x] JDK 21、Gradle 8.8 严格离线 `--offline --dependency-verification=strict --no-parallel --max-workers=2 build --rerun-tasks` 全部 15 项执行通过，见 `build/verify-csv-full.log`。新增 `checkCsv` 使用实际 Chunky 的保存、加载和坐标迭代器，游戏世界由测试替身提供。三类选区各测跨区替换、同区域替换、乱序、重复、缺行和格式错误，均在预检前暂停。恢复原表后从游标 1 依次检查 `[1,2,64]`。另覆盖预检中换表、跨档、旧队列、手动暂停和取消。Java 25 仅用 Fabric Loader 离线转换正式包，未绑定存档时原生续跑发出 0 个请求，原任务游标仍为 1，见 `build/csv-check/probe.log`。
- [x] 本地正式包 `build/libs/plaincraft-chunky-autogen-0.7.52-chunky-runtime.jar` 共 781,381 字节，SHA-256 `0949c8ca74c467c3a2c3b0fd11604d725bd206f742ca556de25c11de79d023c6`。已替换客户端启用的 0.7.51，正式包回读一致。

## 2026-12-30　0.7.51 P2 摄取预留与取消重开

单人新档 A6，圆心 `(1152,704)`，按与 A4 相同的半径扫描 4,225 项，3,313 个实际请求在保存退出后逐坐标核验均为 `minecraft:full`，结束时 `pendingChunkFutures=0`。C2ME 14 线程，OpenCL 280 次提交。Chunky 118 → 103 秒，启动后第 60 秒的抽样在途由 15 提高到 27，摄取额度累计等待 110.718 → 29.420 秒，工作线程累计等待 5.561 → 71.560 秒。等待计时与区块生成重叠。

实测代价需要跟进。按任务时段采样， A4 与 A6 任务时段的刻 P95 分别为 11.40 和 15.96 毫秒，峰值 89.91 和 439.89 毫秒。A6 峰值出现在前 200 刻，首 200 刻的 P95 为 76.77 毫秒。该时段含首次区块与进档后的后台工作，下一轮逐刻记录卡顿时间、等待栈和在途数，单独对照冷启动期的提额策略。

12 月 30 日已部署并回读核对，本次安装包摘要 `93d41b3ed8fa`（SHA-256 前 12 位）。

- [x] 本地 B2 日志 中 122 秒扫描 4,225 项，3,313 次新区块请求，结束 `pendingChunkFutures=0`。提交线程累计 `INGEST=113316ms`、`WORKERS=6071ms`。第 60、120 秒均在途 15 块，第 32、92 秒的 Voxy 队列读数均为零。B2 期间摄取积压峰值 5,481 节，另一次 本地 A4 峰值仅 264 节，仍累计等待摄取额度 110,718 毫秒。提交和生成同时进行，等待时间不能直接折算为可节省的墙钟时间。
- [x] 冷态仍按 `2048 / 136` 预留 15 块。按当前服务每次 Chunky `enqueueIngest` 前后的实际入队差值取样。连续 16 块每块入队 1～34 节、最近 250 毫秒内有新区块样本和成功消化、积压在恢复线内时，保留 2 块全额，后续每块至少半额。与原有回交额度取较大值，受原硬顶 28 约束。重块、长时间停滞、积压、服务更换和新一轮任务撤回轻量区块额度。B2 参数回放在 2,048 节暂停，降到 769 节仍等待。保留既有 C2ME 多线程和 OpenCL 调度。
- [x] 以 B2 配置对 0.7.50 和 0.7.51 两个正式包交错执行旧、新、新、旧。每轮 420 个模拟请求，每个固定延迟 160 毫秒，每块回交 12 节并立即消费。旧包 4,851.7 / 4,872.8 毫秒，峰值 16 块。新包 2,864.7 / 2,847.5 毫秒，峰值 28 块。四轮均完成 5,040 节，余量 0。该回放仅计固定延迟模型下的调度，真实地形结果见本节首段。脚本及记录在本仓 `build/p2-check/bench.py`、`WindowReplay.java`、`replay.log`。
- [x] 取消在初始摄取及保存等待、提交等待和原生信号量等待期间生效。已提交的区块继续排空。按轮次归还额度，晚到回调不能扣减新任务在途数。菜单和命令按实例停止协调任务，覆盖延迟注册和重入，自动任务等独占归还。走廊预检期间更换或卸载后端会终止本次选区，防止绕过河网或村庄复核。
- [x] JDK 21、Gradle 8.8、B2 工作副本编译依赖，`--offline --dependency-verification=strict --no-parallel --max-workers=2 build --rerun-tasks` 执行 13 项，23 秒通过。见 `build/verify-p2-full.log`。`checkSelection` 覆盖弯折长城、62,301 块长斜线、河网 → 道路区域 → 村庄复核 → 派发、换档和取消。Java 25 仅初始化 Fabric Loader 0.20.1 类加载器，核对 Chunky 1.4.23、Voxy 0.2.15 和 C2ME OpenCL 的实际转换。对原生 `GenerationTask.run` 使用模拟世界，启动摄取和保存等待中取消均为 0 提交。挂起 28 个请求时取消，额外提交 0，排空后重开同一选区扫描 4,225 项、请求 3,313 块、在途 0。见本仓 `build/p2-check/check.py`、`probe.log`。
- [x] 本地正式包 `build/libs/plaincraft-chunky-autogen-0.7.51-chunky-runtime.jar` 共 774,829 字节，SHA-256 `93d41b3ed8fa2b3c21b9965a15485cd8099921e9ee0d4cc0c13071a8c4c72d3f`。
- [ ] 新世界同种子、同选区核对 `Voxy 区块回交` 的 `chunks`、`sections`、`peakSparseCredit`，同时记录实际 `full` 数、总耗时、队列峰值、长刻和退出排空。沿线另验无路地带河流、长城转角的两侧村庄和取消后重开。

## 2026-12-30　0.7.50 走廊预检与取消协调

- [x] 长城和巨构使用实际区块清单。配套道路后端依次完成沿线河网、区域道路、两侧村庄复核，然后交给原生 Chunky。恢复时从 CSV 读取原选区并核对数量。开局河流 → 长城 → 道路仍严格串行。
- [x] 修正 Chunky 1.4.23 圆形半径边缘及负小数中心。原点半径 32 区块的预检覆盖由 6 个区域修正为 8 个，含 `(32,-1)` 和 `(-1,32)` 两个边缘区块。
- [x] 菜单和命令共用取消逻辑。取消预检使后续提交失效，已派发任务等待原生结束回调再释放独占。区域短暂 `UNKNOWN` 跨刻重查，持续不可用时记录降级。
- [x] 重新执行 13 个构建任务。选区恢复、取消、排空、负坐标、弯折长城、62,301 区块长斜线及分阶段派发检查通过。WAYFARING 已部署 AutoGen `2a2a117b70f5`、公共 API 1.4.0 `942e4a5364bb` 和配套道路 `cc940d9ca2b4`（SHA-256 前缀）。实际安装包通过 Fabric Loader 离线入口、命令树和走廊方法链接检查。
- [ ] 新世界核对沿线预检耗时、长城转角两侧村庄、无路区河流落块，以及在预检和生成中分别取消后再开下一项。

## 2026-12-30　配套道路扩区优化

- [x] 复核四种菜单选区、昼夜冻结、C2ME 调度与 VSS 独立预生成入口，见[系统集成总览](docs/integration/overview.md)。选区预检仍按实际命中的 32×32 区块区域计数。
- [x] 配套 RoadWeaver 合并相邻首次规划，河流只收本区路线列。八通道、每轮全部完成的离线样例中，弯折墙 17 个区域用 5 次规划，巨构长斜线 189 个区域用 65 次规划。核心矩形并集逐区一致。规则见[配置与命令指南](docs/guide/configuration.md#道路和河流会规划到哪里)。
- [x] AutoGen 0.7.49 离线 `check --rerun-tasks` 全部 10 个构建任务通过，含选区进度、命令权限、恢复与取消。WAYFARING 本轮更新道路主包，AutoGen 包的 SHA-256 前缀为 `764edf6fad7c`。本机客户端 `enabled=false` 关闭自动触发，手动菜单可用。VSS 另有独立队列，当前 `enableChunkGeneration=false`。
- [ ] 实机按 `【Chunky区域道路规划】` 的 `regions`、`phase=PREWARM` 的 `positions` 和河流 `requiredPlates`、`elapsedMs` 核对实际节省量，关注通道收缩、跨区接边及失败重试。

## 2026-12-30　0.7.49 四种选区菜单与长城统一命令

- [x] `/chunky wall`、`/plaincraftchunky wall` 与 `/greatwall chunky` 共用启动、查询和取消逻辑。长城加载时才注册，保留 Chunky 已占用的同名子命令。原有长城群系选区及两条巨构直线共用预检和任务队列。
- [x] JDK 21 严格离线全量构建 `build --rerun-tasks` 共 13 项执行通过，涵盖权限等级 0 至 4、长城可选、名称冲突、选区恢复与任务隔离。见本地 `build/verify-wall-alias.log`。
- [x] 在 `_audit/Chunky菜单预览/Chunky预生成菜单.html` 制作独立交互稿。默认以当前位置为圆心，半径取本次配置样例 32。长城选择全部已发布群系，两处巨构取玩家至中心的直线，左右各 10 个区块。坐标、区块数量、阶段和进度使用示例数据。
- [x] 按确认稿实现手动菜单，九张像素插画和图标随包发布。使用原有按键绑定和服务端自动并发。当前位置默认圆形，长城读取已发布的群系全集，黄金树及圣名之城按执行时的玩家区块直达目标中心。预检与生成分别读取服务端区域和区块计数，关闭窗口可继续，二次取消校验任务编号。
- [x] 严格离线 `build --rerun-tasks` 用时 17 秒，13 个 Gradle 任务全部执行通过。新增按钮命令、五档 GUI 布局、网络编解码、旧页面取消与任务排空回归。本地 `build/verify-menu-release.log`。在 Fabric Loader 0.20.1 离线加载正式包与部署包，核对 Chunky 1.4.23、长城包共存时的原生及扩展命令，见 `build/command-knot/menu-deployed.log`。
- [x] 离线弯折墙选区命中 17/81 个区域，长斜线选区命中 189/4,160 个区域。原生迭代器在模拟世界检查 62,301 块，跳过 31,151 块，提交 31,150 块，三类坐标表从第 1,234 项后恢复。道路和河流的额外搜索范围见[配置与命令指南](docs/guide/configuration.md)。
- [x] 按 Fabric ID 备份并替换 WAYFARING 唯一启用的 AutoGen 0.7.48。新包 `plaincraft-chunky-autogen-0.7.49-chunky-runtime.jar` 共 767,611 字节，构建与客户端回读 SHA-256 均为 `764edf6fad7c4429b078c717e98863a915a8950e10595265d667a438399b3fb1`。
- [ ] 实机核对字体与缩放、关闭再打开、跨区计数、四种目标和取消。

## 2026-12-30　0.7.48 巨构直线预生成

- [x] 在 Chunky 注册命令后接入 `/chunky line erdtree`、`city`、`status`、`cancel`，同步提供 `/plaincraftchunky line`。两套入口均检查权限等级 2。起点取主世界玩家区块，终点分别读取 `plaincraft_erdtree_sanctuary:bounds_v1` 和 `ac_nailong_1:bounds_v1` 发布的中心。两端按垂直截面收尾，宽 21 区块。
- [x] 长城与巨构直线共用 Chunky 原生 CSV 任务。每类选区分文件保存，恢复时按类型和数量校验。只向现有串行预检申请实际命中区域。手动直线与长城互相隔离取消操作，自动开局任务在手动选区预检期间延后重试。
- [x] JDK 21、Gradle 8.8 严格离线全量 `build --rerun-tasks` 共 13 项执行通过。负坐标横线 97 排共 2,037 块，斜线 `(-64,-64) → (64,64)` 命中 15 个区域。覆盖双向一致性、端点、预检、取消、存档恢复与命令权限，见本地 `build/verify-landmark-line.log`。
- [x] 使用 WAYFARING 的 Chunky Fabric 1.4.23 与正式包离线回放，世界接口由测试替身提供。62,301 项逐项一致，模拟已有 31,151 块，仅请求余下 31,150 块。长城、黄金树、圣名之城的坐标表各自保存后从游标 1,234 续读成功。探针位于本地 `build/command-check/LineRuntimeCheck.java`。
- [x] 已备份 0.7.47，替换 WAYFARING 唯一启用的 `plaincraft-chunky-autogen`。0.7.48 正式包 673,449 字节，构建和部署 SHA-256 均为 `bae5e6e5891ef67132189804106bd56ed1e2db06380423938cdfd097380774d2`。
- [ ] 实机核对命令补全、目标中心、沿线扩区、进度和中途重进。隔离服保持暂停。

## 2026-12-29　Q44 Voxy 切换服务后的摄取回压

- [x] `checkIngest` 将旧服务推到 768 节高水位，再切到空闲服务。修复前新服务立即读到 `1.0` 的压力比。在旧服务读取积压的途中切换，旧读数返回并关停旧服务后，新服务仍读到 `767/768`。反例见 `build/verify-voxy-pressure-before.log`。
- [x] `VoxyIngestProgress` 按服务保存积压读数和高压标记。Chunky 和 OpenCL 只取当前服务的压力，紧急排空线程按所属队列的在途数判断，切换后停止续取。上述两种回放中新服务的压力比均为 `0.0`。已用 `javap` 核对正式包的读取路径。
- [x] JDK 21.0.5、Gradle 8.8 使用 WAYFARING 启用的编译依赖，`--offline --dependency-verification=strict --no-parallel --max-workers=2 build --rerun-tasks` 用时 37 秒，13 项执行通过。覆盖摄取、保存、选区预检与恢复、命令权限和访问加宽器校验。日志见 `build/verify-voxy-pressure.log`。
- [x] 本地正式包 `build/libs/plaincraft-chunky-autogen-0.7.47-chunky-runtime.jar` 共 665,163 字节，SHA-256 `f656dafffb52e21072b6b2744046d6e0d09813d8b8a5fc53a796aea55f6d32ae`。 已按 Fabric ID 替换 WAYFARING 启用包，回读 SHA-256 一致。

## 2026-12-29　选区预检与恢复

- [x] 同一选区重复提交时复用已有计划。预检只轮询待就绪区域，保留完整区域清单用于恢复和登记派发。队列满后重新申请，状态查询异常时再次向提供方确认。恢复旧队列时按首次出现顺序去重。长城任务启动失败后释放预检和独占状态。
- [x] `checkSelection` 用同一组 6 个区域重复提交两次，5 个区域已就绪，1 个仍在规划。计入两次提交和后续 80 刻，首轮申请从 8 次降到 6 次，状态查询从 492 次降到 80 次。选区就绪后 6 个区域各登记一次。旧实现复现见 `build/selection-check/readiness-before.log`。
- [x] JDK 21、Gradle 8.8 使用 WAYFARING 启用的编译依赖，`--offline --dependency-verification=strict --no-parallel --max-workers=2 build --rerun-tasks` 共 13 项执行通过，覆盖选区恢复与重试、Voxy 摄取和保存、命令权限及访问加宽器校验。回放使用临时存档和测试替身，详见 `build/verify-selection-readiness.log`。
- [x] 本地正式包 `build/libs/plaincraft-chunky-autogen-0.7.47-chunky-runtime.jar` 共 665,107 字节，SHA-256 `08207f46b80c2d92622de4ef91045d2fda6ff79722be20205b587be3a1322e99`。

## 2026-12-29　Q44 Voxy 分区计时、乱序回交和关服

- [x] 摄取与保存原先每次外层回调结束都移除 `ArrayDeque<Long>`，下次开始又要分配队列、底层数组、装箱时间戳和线程表项。现在每条路径独立使用 `VoxyJobTimer`，每个工作线程复用一份仅含数字的计时栈，深层重入扩容后在最外层返回时释放大数组。回压仍按每次完成的实际耗时更新，缺开始回调时仍交还完成额度。
- [x] JDK 21 固定堆 256 MiB，单线程各预热 10 万次，再分别调用生产调度器的摄取和保存起止回调各 100 万次，重复三轮。用 `ThreadMXBean.getCurrentThreadAllocatedBytes()` 统计线程分配量，两个路径的中位数均由 168,000,000 字节降至 0。单次回调耗时中位数分别从 138.0 降至 106.8 纳秒、133.6 降至 108.6 纳秒。测试仅覆盖计时和调度回调，未加载实际世界或执行 Voxy 工作负载。记录在本地 `build/ingest-check/TimeVoxyJobs.java` 和 `timings-before.log`、`timings-after.log`。
- [x] JDK 21 使用启用的整合包编译输入，`--offline --dependency-verification=strict build --rerun-tasks` 成功。`checkIngest` 增加 32 层重入、线程隔离、摄取和保存交错、零耗时、缺开始回调检查，连同原有高水位、试投、任务切换、注销和区块票归还通过。`checkManualCommands`、`checkSelection`、`test` 与访问加宽器校验通过。详见 `build/verify-voxy-job-timing.log`。
- [x] Voxy 0.2.15 摄取和保存原来只在 `processJob` 正常返回时退栈。现在异常退出也清掉本层计时并原样抛出。摄取仅在 `ConcurrentLinkedDeque.pop()` 成功后认领一项，后续失败单计 `failedAfterClaim`，只结清这一次在途额度和区块票等待。成功吞吐与耗时只采正常返回，批量续取失败独立结算。Voxy 内部已捕获并记录的保存错误仍查其自身日志。
- [x] `checkIngest` 补空队列、已取出失败、区块票单次释放、批量重入和保存异常后计时检查。JDK 21 严格离线 `build --rerun-tasks` 13 项执行通过，见 `build/verify-voxy-exception.log`。JDK 25 仅初始化 Fabric 0.20.1 类加载器，取实装 Voxy `f84619b4…` 与本轮正式包实际转换，直接入口及批量调用入口各验证摄取和保存的出队前后异常，8 种情况均原样抛出、计时深度回到 0、成功数和耗时样本为 0。证据见本地 `build/voxy-check/probe.log`。单独复测上述起止回调，三轮每百万次分配中位数仍为 0 字节，见 `build/ingest-check/timings-final.log`。
- [x] 实装 Voxy 的 `enqueueIngest` 两处和 `rawIngest0` 一处均先 `add` 后 `execute`，消费端 `pop`。`VoxyIngestProgress` 在同一服务的真实入队和领取处按 FIFO 编号，只存同时执行中的序号。每张票冻结服务与入队水位，先前任务仍在执行时，后续成功或失败都无法代其放行。3 秒超时保留。吞吐预支只读取当前服务的成功数。
- [x] `Service.shutdown()` 返回已取消的许可数。服务结束时注销调度状态，将尚未领取的任务计入 `cancelled`，涵盖已入队还未发许可的情况。排空线程已取走的许可及正在执行的序号仍由原任务结算。实装包离线调用 `rawIngest0` 再关闭，7 项许可全部取消，在途 0、成功 0。原类加载探针目录复用。`checkIngest` 增加乱序回交、跨服务、延迟通知及取许可后关服，严格离线构建 13 项执行通过，见 `build/verify-voxy-fifo.log` 和 `build/voxy-check/probe.log`。
- [x] 并发探针挂起先领取的 32 项，后续 10,000 项中一半失败，原区块票等到这 32 项返回后只释放一次。成功 5,032 项，在途 0。另测超时 3,004 毫秒。JDK 21 单线程各跑 3 轮、每轮 100 万项，原生双端队列及加计时和序号后的分配中位数均为 24 字节/项，包含队列节点。只计入队、出队和调度回调，未含游戏任务。见 `build/voxy-check/race.log`、`timing.log`。
- [x] 每个摄取服务各自等待队首，所有服务共享一个检查线程。旧服务的票仍在等候时，新服务可先放票。每次轮询只检查队首并取出已就绪的连续票，保留原服务器执行器与 3 秒超时。
- [x] 摄取和保存关闭时用 `finally` 注销调度状态，原始关闭异常继续向上传递。保存供应器按身份注销，迟到的读数、读取异常和旧服务关闭均不能覆盖新服务。已关闭的保存服务也无法通过迟到提交重新注册。
- [x] JDK 21 严格离线 `build --rerun-tasks` 共 13 项执行通过。`checkIngest` 验证新票先于旧票放行、关闭连续抛错两次只取消一次、保存读数返回前切换服务及关闭后再次提交。并发探针复跑成功 5,032 项、在途 0、放票一次，超时样本 3,006 毫秒。见 `build/verify-voxy-lifecycle.log` 和 `build/voxy-check/race-lifecycle.log`。
- [x] JDK 25 通过 Fabric 类加载器对实装 Voxy 0.2.15 与下列正式包执行离线探针。两个服务各跑 8 次正常关闭、8 次底层服务已停时关闭，每次结束调度状态数均为 0、积压供应器均为空，异常路径保留 `IllegalStateException: Service not live`。使用合成入队数据，保存侧取走许可并清空模拟队列后再关闭。见 `build/voxy-check/probe.log`。
- [x] 本地正式包 `build/libs/plaincraft-chunky-autogen-0.7.47-chunky-runtime.jar` 共 664,803 字节，SHA-256 `77c7f1f8b8e8c729f368ccb22644e051228a192d4698c11514fb01562ed39007`。
- [ ] 实测继续按河流 → 长城 → 道路串行预检，在同选区核对 Voxy 排空、实际区块吞吐和 GC 暂停。

## 2026-12-28　Q44 扩区吞吐

- [x] 每分钟和任务结束记录实际提交数、当前及峰值在途数。按玩家交互、资源压力、并发上限、Voxy 积压、限速和提交竞争分别累计等待次数和线程毫秒。多线程等待可能重叠，整轮耗时单看墙钟。
- [x] 低积压且连续两次观测到回交时，按两次较小值预留一刻额度。停滞或读数超过 100 毫秒撤回额外额度，超过 250 毫秒撤回全部预支。保留高水位暂停和退出排空。
- [x] JDK 21 以当前整合包依赖执行离线 `build`。`checkIngest`、`checkManualCommands`、`checkSelection` 和 `test` 通过，覆盖票据只归还一次、积压退让、替换、退出、命令权限和整片选区重试。
- [x] 19:36 原位替换 WAYFARING 已启用的 `plaincraft-chunky-autogen-0.7.47-chunky-runtime.jar`，657,432 字节。部署后 SHA-256 与构建产物一致，为 `249d32c2b41227a3b2cb076cd97eeec94e4596ff7903288088fcccb65ccfb50c`。
- [ ] 同选区核对真实完成区块数、排空时间及卡顿，分别记录预检和生成阶段。

## 2026-12-28　长城群系预生成

13:01:17 原位部署 `plaincraft-chunky-autogen-0.7.47-chunky-runtime.jar`，653,880 字节，SHA-256 `0940c2357e4493629103ca1ef57b113804cdee3b69a28b462b4a6ea925a2391b`。三包替换前后共 524 个文件，其余 521 个摘要完全一致。工作区 `_audit/R7R10客户端实测-20261228-1054/deployment-130113` 有回执和三个原包。

- [x] 仅在长城已安装时注册 `/greatwall chunky`、`status`、`cancel`。读取主世界已发布的群系区块，按实际命中的区域经由原有就绪队列预检。复用 Chunky 的 CSV 迭代和游标，长城任务单独检查已生成区块。
- [x] `check build` 通过，覆盖权限 0–4、负坐标、队列停服重开和取消。实装 Chunky 1.4.23 离线读取原档 13,057 个坐标逐个相同，游标 42 存取成功。部署包的原版和回调改号版均通过 7 个注入点核对，见 `build/verification-wall-deployed-knot.log`。
- [ ] 主世界实测核对已完整区块跳过量与实际吞吐，复查 Voxy 积压及 VSS 区域文件等待。原档 5,825 块完整、7,232 块待补，只代表执行前的历史基线。隔离服暂停。

## 2026-12-28　同类回调编号排查

10:46:04 已将 `bc8424b` 构建的 `plaincraft-chunky-autogen-0.7.47-chunky-runtime.jar` 原位部署到 WAYFARING，替换 10:10 的启动修复包。回读 645,952 字节，SHA-256 `3ba68224b5a9d7d64b9f8593bae74553be4e84554a58018a1850f8235c570624`。客户端内该模组 ID 只出现一次。本批共替换 3 个启用包，另外 521 个文件逐一核对一致。原包和核对清单位于工作区 `_audit/mixin-targets-20261228/deployment/`。

- `GenerationTask.run` 在 `thenCompose` 和 `whenComplete` 注册回调时接入新区块标记、提交计时和额度归还。上游进度回调抛异常时也执行收尾。
- `FabricWorld.getChunkAtAsync` 保留上游释放区块票的回调和服务器执行器。加载失败或摄取队列已追平时直接调用。存在积压时共用一次轮询，等到提交时记录的水位或 3 秒超时，再送回服务器线程调用一次。旧实现还会额外反射移除同一张票。
- C2ME 的 CPU 准备计时取 `CLDataUtil.worldgen_data_root$createForArea` 的起止点。当前覆盖数据组装过程。
- `check` 与 `build` 完整重跑通过。临时上游副本改号后，10:10 版的标记和释放注入均报 `InvalidInjectionException`，进程仍返回 0。部署后直接从客户端 `mods` 加载新包，原版和改号版均通过 Fabric Knot 转换、新旧区块标记、正常和异常完成回调、五个子命令注册检查。记录见 `build/verify-callback.log` 和 `build/command-knot/callback-deployed-verified*.log`。进档后的实际积压与释放节奏待实测。

## 2026-12-28　Q26 启动崩溃修复

10:05:49 客户端在 `main` 入口加载时退出。新增停服回调后，编译器将命令注册方法从 `lambda$onInitialize$6` 排到 `$7`，`ChunkyOperatorCommandPermissionMixin` 仍指向 `$6`，触发 `InjectionError (0/6)`。已删除这个重定向，注册 `/plaincraftchunky` 时直接对根节点要求权限等级 2。五个子命令共用该限制。

- [x] JDK 21 离线严格校验并执行 `check remapJar --rerun-tasks`。`checkManualCommands` 使用游戏命令源和 Brigadier 验证权限 0～4 以及启动参数两端，`checkIngest` 和 `checkSelection` 通过。见 `build/verify-chunky-command.log`。
- [x] 使用客户端 Java 25、Fabric Loader 0.20.1、Minecraft 1.21.1 和相关依赖，在临时目录执行 Knot 入口加载。故障包复现 `0/6`，修复包与部署后回读的包均通过 Mixin 转换、`onInitialize` 和五个子命令的实际注册。见 `build/command-knot` 下的 `crash.log`、`fixed.log` 和 `deployed.log`。
- [x] 10:10:16 替换 WAYFARING 的 `plaincraft-chunky-autogen-0.7.47-chunky-runtime.jar`，647,288 字节，SHA-256 `0b471555706af968a339d949bdbe3bcebd0f4637e43c4a3014ac4124affbb531`。复核 524 个文件，仅此包变化。故障包与记录在 `_audit/Q26-Q32-20261228/chunky-100549/`。
- [ ] 下次客户端完整启动时核对主菜单、进档和手动预生成。此次故障发生在加载世界之前，两套巨构的 Voxy 远景仍待进档核对。

## 2026-12-28　Q26 换档恢复与空闲查盘

09:51:56 已替换 WAYFARING 当前启用的自动预生成包，SHA-256 与本节正式包一致。原包备份在工作区 `_audit/Q26-Q32-20261228/originals`，核对记录见同目录 `manifest.json`。本次与河流、长城、道路一起替换 4 个文件，另外 520 个文件逐一核对一致。

- [x] 按服务器实例绑定预检和独占状态。停止服务器时释放内存引用与调度标记，原档未完成的队列保留在该存档下。切换存档后，旧任务的成功、停止、取消和迟到的服务器事件均须核对归属。手动取消在命令入口传入当前服务器。
- [x] 主世界就绪后恢复一次。没有队列的存档进入空闲，读取暂时失败时保留文件并间隔两秒重试。已派发且上游已恢复的任务直接续接，尚未派发或找不到对应任务的选区重新申请区域就绪。
- [x] 新增 `checkSelection`，用生产协调器、正式就绪枚举和两个独立临时存档回放同坐标换档、预检恢复、上游任务续接、旧回调晚到、手动取消和同半径重选。连续 1,200 个空闲刻的队列路径查询从 1,200 次降到 1 次。任务完成后再走 1,200 刻，新增查询为零。旧档有队列而新档为空时，查询新档由误报待办改为返回空。
- [ ] R7/R10 在同一客户端先后打开两个主世界，分别在预检和已派发阶段退出。核对原存档续接、换档独占归还、实际完成区块数及跨出开局范围的区域进度。河流完成、长城发布保护、道路完成规划后再派发。

JDK 21、Gradle 8.8 使用启用的 Chunky 1.4.23 等编译输入，离线严格校验并重跑 `check remapJar --rerun-tasks`。已有 `checkIngest` 和新增 `checkSelection` 均通过。反例见 `build/q26-before.log`，全量结果见 `build/verify-q26.log`。已核对正式包的服务器启动、停止和手动取消接线。正式包 `build/libs/plaincraft-chunky-autogen-0.7.47-chunky-runtime.jar` 共 648,383 字节，SHA-256 `dcebe90d4ac64164c92fbe6a421eb3ce74c38be85ce165a107f093a3d2bd1767`。

## 2026-12-28　Q20 按实际消化量调节提交

`VoxyChunkyBackpressure` 每次提交都将已有在途区块和待提交区块一起计算，保留实际摄取并行所需空间。积压低于恢复线时，按最近完成的分区数折算一刻可提前使用的额度，以总容量为上限。样本超过 250 毫秒、首次取样或更换服务时，从零重新计算。高水位等待、零在途超时单块试投和取消继续生效。

JDK 21 重跑 `check remapJar`，`checkIngest` 通过高压、排空、低水位补充、过期、试投、切换实例与退出检查。模拟容量 2,048、每块估算 136 时，冷态最多接纳 15 块。见 `build/verify-q20.log`。新档需让 Chunky 范围越过开局预热边界，记录实际在途、摄取队列峰值、完成速率和长刻。12 月 27 日的 77,069 分区积压用于现场对照。

00:57 替换 WAYFARING 启用包 `plaincraft-chunky-autogen-0.7.47-chunky-runtime.jar`，647,580 字节，回读 SHA-256 `1477a211deb8d36e406304bc54e687f2a106cee9490a515b62cc2e0825b84490`。部署核对见工作区 `_audit/Q11-Q22-20261228/manifest.json`。隔离服暂停。

## 2026-12-27 20:33 档 Q06

半径 120 的圆形任务于 21:14:34 完成 58,081 块，用时 26 分 29 秒。60 个区域都在开局覆盖内。9 次长刻抽样中有 7 次停在集成服的 Voxy 摄取等待，队列一度达 77,069 节。CPU 抽样约 73%，物理内存已使用约 85%。

- [x] `enqueueIngest` 只登记服务和可查询的任务数，已生成区块继续交付。普通与满速任务均在 `GenerationTask.run` 提交下一块之前按在途数和摄取额度让步。积压降到恢复水位再放行，超时且零在途时只试投一块。关闭旧服务时按实例解绑。
- [x] JDK 21 `check remapJar` 与 `checkIngest` 通过。覆盖摄取积压、排空、超时试投、关闭后换队列及旧读数晚到。两组协调器离线回放覆盖跨范围重选、取消、旧任务晚到、同半径任务重开和短任务结束。见 `build/verify-q06-final.log` 和 `build/selection-q06`。
- [x] 22:50 替换并回读客户端启用的 `plaincraft-chunky-autogen-0.7.47-chunky-runtime.jar`，647,084 字节，SHA-256 `a0f5e12e38e0fd6126745b508d57b0c1e5a6f5403c88d1870784dbdeab8a7956`。隔离服暂停。
- [ ] R7/R10 复测冷启动首 200 刻、跨出开局范围和中途取消。记录在途、摄取积压、C2ME 活跃数、总墙钟、长刻与最终排空。核对新增区域先等河流与长城保护发布，再由道路交付就绪状态。

## 2026-12-27 晚间

20:21 已核对客户端启用的 `plaincraft-chunky-autogen-0.7.47-chunky-runtime.jar`，647,220 字节，SHA-256 `8711e9af7b71a57fbcc9798f14c7c9a1cf275c7ba6d586c77622daa1dcaa0b0a`。河流、长城、道路严格串行，隔离服暂停。

- [x] P02 每次派发按主世界的实际 Chunky 任务实例登记。任务开始与服务端轮询共享确认入口，短任务在两刻之间完成也能核对身份。取消后同半径重选、旧任务晚到的成功或停止通知、其他世界任务均已覆盖。

JDK 21 使用客户端启用的 Chunky 1.4.23 作为编译输入，`check remapJar` 通过。Gradle `test` 为 `NO-SOURCE`。生产协调器与替身服务的两组离线回放通过，日志为 `build/selection-p02/TestSelection.log` 与 `build/selection-p02/SelectionOwner.log`。新世界按下方顺序验证真实任务派发与独占交接。

## 2026-12-27 17:08 选区切换实测清单

- [x] 核对取消半径 128 预检、切换半径 100 及 32 时的独占交接、待办数量和通道显示。半径 100 完成 40,401 块，半径 32 完成 4,225 块。原 15 个超范围区域最终就绪，连接失败与采样器关闭详见道路清单。
- [x] `waiting` 按仍待规划的区域计，`unavailable` 单列。未认领和状态未知的区域再请求一次。持续未知时按 API 约定降级，保留未知状态。已派发与就绪分开登记。延迟注册、恢复旧任务、取消和完成时同步预检与独占标记。
- [x] 17:25:11 首次三条世界随机源告警，本轮合计十条，均由蜜蜂 `class_4466$class_4473` 构造触发。将服务端工作线程上的随机源替换覆盖到 `4472`、`4473` 两个目标。主线程和客户端继续使用原随机源。
- [x] 19:29 已核对启用包 `plaincraft-chunky-autogen-0.7.47-chunky-runtime.jar`，646,947 字节，SHA-256 `a31a3caa701bcca99820e9e5c2bdd89eddea185dfddce8016d7492920796feff`。
- [ ] R7/R10 重走半径 128 → 取消 → 100 → 32。记录区域就绪、已派发、实际完成、独占让出和停服续接。对照 C2ME 线程栈。另有 5 条加载物品属性失败日志，出现 `minecraft:knockback_resistance` 和 `minecraft:movement_speed`，待追溯物品来源。

离线 `check remapJar` 通过，本仓 Gradle 单测任务为 `NO-SOURCE`。`build/selection-1708/replay.log` 记录生产协调器搭配替身服务的回放，覆盖重新认领、未知确认、切区、延迟注册、取消、完成和停止。`build/bee-1708-4472` 及 `build/bee-1708-4473` 中两份实际中间映射类经 Fabric Loader 0.20.1 和 Mixin 0.8.7 转换，ASM 校验 16 + 10 个方法，`-Xverify:all` 构造对照共 16 组通过。实机隔离服保持暂停。

## 2026-12-27 并行生成结构中的蜜蜂

16:45 部署并复核启用的 `plaincraft-chunky-autogen-0.7.47-chunky-runtime.jar`，646,784 字节，SHA-256 `17efc7712f86ac37cfce5b40e951cc2a47e65e08ee904a7a3ec6cf30cba06f43`。

14:27 新世界的 10 次 C2ME 随机源报错均经过结构模板实体生成。蜜蜂构造回巢目标时在工作线程调用了服务端世界的 `nextInt(10)`。`BeeHiveGoalRandomMixin` 仅将服务端非所属线程的这一次取值交给当前蜜蜂的随机源。主线程和客户端沿用世界随机源。区块加载仍由游戏和玩家已经启用的生成任务驱动。

`check remapJar` 成功，项目当前没有 Gradle 单测。对 Fabric Loader 0.20.1 的 1.21.1 客户端中间映射类，使用实际发布包配置与 Mixin 0.8.7 离线转换，16 个方法通过 ASM 校验。通过 `-Xverify:all` 执行原版和转换后的真实构造器，外围依赖用桩模拟，8 组对照全部通过。验证记录在 `build/bee-offline-20261227/`。下次随区块加载模板时复查 C2ME 日志和整包混入顺序。

## 2026-12-19 客户端部署

北京时间 10 时 34 分，按维护者授权替换 WAYFARING 实例中已启用的本模组包，部署后完整 SHA-256 与构建产物一致。启用 JAR 总数仍为 524，其他文件的名称、大小及修改时间逐项一致。隔离服暂停，游戏启动和实际运行验证待安排。

| 文件 | 字节 | SHA-256 |
| --- | ---: | --- |
| `plaincraft-chunky-autogen-0.7.47-chunky-runtime.jar` | 645723 | `2D68E3407E9D1557AB2356F6AFBEAC38669A2FCBA5FD2872F3977A44AE4C675A` |

回滚旧包收于工作区 `_audit/client-mod-deploy-20261219-103455/previous-six.zip`，同目录 `manifest.json` 记录六包前后摘要及安装核对。备份位于客户端 `mods` 之外。按当前启用清单更新，保留禁用和缺席项目。

## 2026-12-18 · B02、B13

修复补齐开关误写总开关，清理源码目录内六份历史资源。JDK 21 离线构建通过。模拟配置界面调用实际读写逻辑，四种总开关与补齐组合均能重读，另与 AutoTune 核对两组相反的镜像值和启动调优。实机需复查 Mod Menu 保存以及上游 Chunky 的实际任务行为。

## 2026-11-26 · 0.7.47

- 合入旧时间冻结补丁。沿用公共任务状态、原命令和异常退出恢复标记。关闭自动冻结、任务结束或正常停服时恢复由本功能暂停的昼夜循环。修改规则的命令需要管理员权限。
- 自动冻结默认开启。`/plaincraftchunktime auto off` 可在当前游戏会话关闭，`auto on` 恢复，`/plaincraftchunktime status` 查看状态。
- JDK 21 与 Gradle 8.8 执行 `build --offline --daemon --console=plain --dependency-verification=off` 成功。编译契约来自独立的 `plaincraft-worldgen-api`。构建时用 `-PinstanceModsDir=<目录>` 指定原始 Chunky、Sodium、Mod Menu 与 Cloth Config 发行件。Gradle 自动生成 named 编译件。
- 隔离服务端加载 Chunky、C2ME、OpenCL 和巨树 0.1.4。测试驱动任务状态，验证自动冻结和恢复、关闭自动模式立即恢复、手动关闭昼夜循环继续保留。另验旧独立时间冻结包与新版共装时被加载器拒绝。日志位于相邻巨树仓库 `build/region-smoke/fixed-id_pqg1a` 与 `both-y9ippaob`。完整整合包及真实长任务待验证。
- 已部署至 `<minecraft-instance>`。回退时从 `<instance-backup>` 恢复 AutoGen 0.7.46 和独立时间冻结 0.1.1，并移出 0.7.47。
