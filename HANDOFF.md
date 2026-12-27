# Chunky AutoGen 开发交接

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
