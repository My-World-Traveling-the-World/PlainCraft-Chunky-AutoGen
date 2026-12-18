# chunky-autogen 源码恢复状态（2026-11-03 复跑）

## 一句话结论

**档位 ②→①（按类增量补丁可用）**：`src/main/java` 已是一棵 169 个 `.java` 的官方名（Mojang）源码树，
git 历史 `73 → 0` 编译错误、全量 build 通过；本次复跑把流水线换成 **CFR 优先 + Vineflower 单文件兜底**，
并量化了两版质量。**本次会话无法在仓库目录里跑编译/反编译落盘**（沙箱只允许文件工具写入），
所以「全量 `gradlew build`」这一步没能复验，卡点见 §4。

## 1. 基准件（所有等价性判断的锚点）

| 项 | 值 |
|---|---|
| 文件 | `plaincraft-chunky-autogen-0.7.39-huge-tree-wal-recovery.jar`（部署件，文件名带 `.bak`） |
| 大小 | 577,206 B（308 个条目，1072432 B 解压） |
| SHA-256 | `61f6668315489e5bb651411ca70020ed7a283c86c3b6c648fa88c0d2a447e836` |
| fabric.mod.json | `1.21.1`，入口 `local.plaincraftchunkyautogen.PlainCraftChunkyAutoGen` |

**注意漂移**：实例 mods 里现在部署的是 `plaincraft-chunky-autogen-0.7.41-vss-telemetry-source.jar`
（638,447 B），0.7.39 只剩 `.bak`。本文一切以 0.7.39 为准。

## 2. 映射名体系（先定这个，再动源码）

```
tiny 2 0 official intermediary named        ← 三列，named 是第 3 列
c fgo net/minecraft/class_310 net/minecraft/client/Minecraft
```
`named` 列是 **Mojang 官方名**（`net/minecraft/client/Minecraft`、`net/minecraft/world/level/Level`），
映射表里查不到 `MinecraftClient` → `build.gradle` 必须 `loom.officialMojangMappings()`（现已是）。
源码侧实测：`net.minecraft.world.level.ChunkPos` 6 文件、`class_` 残留 36 文件、`method_` 残留 38 文件
（残留集中在 mixin 字符串里，属可接受的局部残留）。

## 3. 反编译器对比（同一 named jar）

| 反编译器 | .java | 行数 | 空 record | 正常 record | intermediary 残留 | 裸类型 |
|---|---:|---:|---:|---:|---:|---:|
| Vineflower 1.10.1（旧恢复目录 `<recovery-workdir>/src-recovered`） | 169 | — | — | — | 198 | 57 |
| **CFR 0.152（本次）** | 163 | 22,865 | **0** | 52 | 219 | **0** |

CFR 侧 `javac` 只剩 **24 个错误，全在一个文件**：`HugeTreeWriteBatch.java:332`，
CFR 把一段控制流退化成 `** GOTO lbl18` 伪码（解析级，javac 到此就停）。
换用 Vineflower 版的同名文件后进入类型检查级，暴露 100+（javac 上限）真实错误。

## 4. 卡点与绕法

| # | 卡点 | 现象 | 绕法 |
|---|---|---|---|
| 1 | 仓库目录对子进程只读 | `java`/`cmake` 写 `build/`、CFR 写输出目录均 `Permission denied`（WinError 5），只有文件工具能写 | 在可写副本里跑流水线，产物再落回仓库；或让有写权限的终端跑 `<recovery-workdir>/redo-decompile.ps1` |
| 2 | tiny-remapper 写不出输出 jar | 输出只有 22 B 空 jar，`the jar file named.jar can't be written` | 复用已有 `<recovery-workdir>/chunky-named.jar`；或在普通终端重跑 remap（同一条命令） |
| 3 | 库清单 CRLF | `Illegal char <\r> at index 110` | `tr -d '\r'` 后再进 classpath |
| 4 | 中文路径进 JVM 参数 | 路径被按 ACP 解码成 `<garbled-workspace-path>` → 输入文件读不到 | `cd` 到 ASCII 工作目录，用相对路径传参 |
| 5 | 上游 mod jar 是 intermediary | 成片 `Component cannot be converted to class_2561` | 用 `libs/compileonly-named/` 里的 named 化 jar（已做） |
| 6 | `SurfaceRule` protected / access widener | `has protected access in SurfaceRules` 4 处 | 走 `src/main/resources/*.accesswidener`，不要在源码里改成 public |

## 5. 按类增量补丁流程（默认交付口径）

```
① 在 src/main/java 里改目标类
② javac -proc:none -cp "<部署 jar>;<named MC jar>;<libs>;<compileonly-named/*>" -d out <该类>
③ jar uf 部署 jar，只覆盖 out/ 下对应的 .class
④ 校验 fabric.mod.json 版本号 + jar 大小/class 数
```
javac 只要求被改类能编译，其余类从 jar 当二进制依赖 —— 这条路不依赖整树 0 错误。
