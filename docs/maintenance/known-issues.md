# 已知问题与维护说明

## 1. 仓库结构与历史遗留

- **B13 已清理**。Gradle 仅从 `src/main/resources/` 打包模组元数据、Mixin 配置与世界生成资源。
- **额外本地分支**：仓库除 `main` 外保留了两个历史恢复分支 `recover/full-build` 与 `recover/source-rebuild`，仅作溯源参考，日常开发请基于 `main`。

## 2. 源码与构建限制

- **Mixin 未生成 refmap（`-proc:none`）**：`build.gradle` 中配置了 `options.compilerArgs << '-proc:none'`，原因是恢复源码的 Mixin 字符串中仍包含 intermediary 方法名（如 `method_39804`、`class_4486` 等），开启 Mixin 注解处理器会在 Mojang 映射下中止编译。
- **B02 已修复**。启用自动 Chunky 与补齐已有区块独立保存。关闭补齐后，AutoGen 停止主动开启上游 Chunky 的同名选项。上游已有的设置仍由其自身管理。
- **`update-mod.ps1` 硬编码本地路径**：根目录 `update-mod.ps1` 为历史单类热补丁脚本，内部硬编码了开发者本机的 JDK 路径、实例 mods 目录与 loom-cache jar 路径。正式构建请统一使用 Gradle 离线构建命令并传入 `-PinstanceModsDir=<目录>`。
- **依赖目录要求**：离线构建需要相邻目录 `../plaincraft-worldgen-api/api/build/contract/roadweaver-api-contract-named.jar` 存在，且需要提供 `Chunky-Fabric-1.4.23.jar`、`sodium-fabric-0.8.13+mc1.21.1.jar`、`modmenu-11.0.4.jar`、`cloth-config-15.0.140-fabric.jar` 供 `gradle/compat-inputs.gradle` 转换为 named 编译输入。
