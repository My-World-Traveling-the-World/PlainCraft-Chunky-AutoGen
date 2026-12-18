# 已知问题与维护说明

## 1. 仓库结构与历史遗留

- **`src/main/java/` 下存在过期资源文件**：`src/main/java/fabric.mod.json`（硬编码旧版本号 `0.7.39-huge-tree-wal-recovery`）、`src/main/java/*.mixins.json`、`src/main/java/META-INF/MANIFEST.MF` 与 `src/main/java/data/biomeswevegone/worldgen/configured_feature/swamp_grass_block_delta.json` 为早期反编译恢复遗留文件。真实生效的资源位于 `src/main/resources/`。**维护时请勿误改 `src/main/java/` 下的过期副本。**
- **额外本地分支**：仓库除 `main` 外保留了两个历史恢复分支 `recover/full-build` 与 `recover/source-rebuild`，仅作溯源参考，日常开发请基于 `main`。

## 2. 源码与构建限制

- **Mixin 未生成 refmap（`-proc:none`）**：`build.gradle` 中配置了 `options.compilerArgs << '-proc:none'`，原因是恢复源码的 Mixin 字符串中仍包含 intermediary 方法名（如 `method_39804`、`class_4486` 等），开启 Mixin 注解处理器会在 Mojang 映射下中止编译。
- **Mod Menu 开关保存缺陷**：`PlainCraftChunkyAutoGenModMenu.java` 中「补齐玩家视距与远景接缝」（`forceLoadExistingChunks`）开关的 `setSaveConsumer` 误写入了 `enabled` 变量槽位（`var2[0]`）而非 `forceLoadExistingChunks`（`var17[0]`）。在代码修复前，如需修改 `forceLoadExistingChunks`，请直接编辑 `config/plaincraft-chunky-autogen.properties`。
- **`update-mod.ps1` 硬编码本地路径**：根目录 `update-mod.ps1` 为历史单类热补丁脚本，内部硬编码了开发者本机的 JDK 路径、实例 mods 目录与 loom-cache jar 路径。正式构建请统一使用 Gradle 离线构建命令并传入 `-PinstanceModsDir=<目录>`。
- **依赖目录要求**：离线构建需要相邻目录 `../plaincraft-worldgen-api/api/build/contract/roadweaver-api-contract-named.jar` 存在，且需要提供 `Chunky-Fabric-1.4.23.jar`、`sodium-fabric-0.8.13+mc1.21.1.jar`、`modmenu-11.0.4.jar`、`cloth-config-15.0.140-fabric.jar` 供 `gradle/compat-inputs.gradle` 转换为 named 编译输入。
