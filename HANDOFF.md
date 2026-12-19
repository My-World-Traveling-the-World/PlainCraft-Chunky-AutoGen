# Chunky AutoGen 开发交接

## 2026-12-18 · B02、B13

修复补齐开关误写总开关，清理源码目录内六份历史资源。JDK 21 离线构建通过。模拟配置界面调用实际读写逻辑，四种总开关与补齐组合均能重读，另与 AutoTune 核对两组相反的镜像值和启动调优。实机需复查 Mod Menu 保存以及上游 Chunky 的实际任务行为。

## 2026-11-26 · 0.7.47

- 合入旧时间冻结补丁。沿用公共任务状态、原命令和异常退出恢复标记。关闭自动冻结、任务结束或正常停服时恢复由本功能暂停的昼夜循环。修改规则的命令需要管理员权限。
- 自动冻结默认开启。`/plaincraftchunktime auto off` 可在当前游戏会话关闭，`auto on` 恢复，`/plaincraftchunktime status` 查看状态。
- JDK 21 与 Gradle 8.8 执行 `build --offline --daemon --console=plain --dependency-verification=off` 成功。编译契约来自独立的 `plaincraft-worldgen-api`。构建时用 `-PinstanceModsDir=<目录>` 指定原始 Chunky、Sodium、Mod Menu 与 Cloth Config 发行件。Gradle 自动生成 named 编译件。
- 隔离服务端加载 Chunky、C2ME、OpenCL 和巨树 0.1.4。测试驱动任务状态，验证自动冻结和恢复、关闭自动模式立即恢复、手动关闭昼夜循环继续保留。另验旧独立时间冻结包与新版共装时被加载器拒绝。日志位于相邻巨树仓库 `build/region-smoke/fixed-id_pqg1a` 与 `both-y9ippaob`。完整整合包及真实长任务待验证。
- 已部署至 `<minecraft-instance>`。回退时从 `<instance-backup>` 恢复 AutoGen 0.7.46 和独立时间冻结 0.1.1，并移出 0.7.47。
