# chunky-autogen 源码恢复状态（2026-10-31）

## 一句话结论

**反编译流水线已经建好并跑通**（`_recover/redo-decompile.ps1`，随时可重跑），
反编译出来的树比原来那份干净 **3.6 倍**（72 错误 vs 259 错误），
**但还不能一次 `gradlew build` 通过** —— 剩下 72 个错误卡在两个不可自动消除的地方，见 §3。

**实际能用的改法**：单类补丁流程（§4），这也正是用户说的「后面用增量就行」。

## 1. 现状对比

| 项 | 原 CFR 树（`src/`，git 里那份） | 新 Vineflower 树（`_recover/src-recovered/`） |
|---|---|---|
| java 文件 | 162 | 169 |
| 命名 | **混合** intermediary + official | 全部 official Mojang（`net.minecraft.world.level.ChunkPos`） |
| intermediary 残留 | 大量 | 198 |
| `gradlew compileJava` 错误 | **259** | **72** |
| 能否用于阅读参考 | 勉强 | 可以 |

新树不是靠手工改的，是流水线产出的：**remap（intermediary→named）→ Vineflower 反编译**。
工具全在本地 gradle 缓存里，不用联网。

## 2. 怎么重新生成

```powershell
pwsh -File D:\云游四海-Mod源码\plaincraft-chunky-autogen\_recover\redo-decompile.ps1
```

脚本会：找部署中的 jar → 用 tiny-remapper（+ASM+mapping-io+slf4j+guava）remap →
用 Vineflower（带完整 classpath）反编译 → 输出到 `_recover/src-recovered/` → 报告残留数。

**关键：反编译必须带 `-e=<classpath>`**（MC named jar + 全部库 + 上游 mod）。
不带的话残留从 198 涨到 220，泛型与类型解析都会变差。

**另一个坑**：`tiny-remapper-0.13.0.jar` **不是 fat jar**，直接 `java -jar` 会报
`NoClassDefFoundError: org/objectweb/asm/ClassVisitor`。必须自己凑
`asm / asm-tree / asm-analysis / asm-commons / asm-util` + `mapping-io` + `slf4j-api` + `guava` + `commons-compress`。

## 3. 剩下 72 个错误，卡在哪

| 类 | 数量 | 能不能自动修 | 说明 |
|---|---:|---|---|
| `找不到符号 class_NNNN` | 14 | 半自动 | remap 没解析到的类型；已有映射表可批量替换（我做了一次 90 处替换，但**部分文件里新旧混用反而新增错误**，需要按文件粒度重做，只替换「整文件都没有残留」的那些） |
| `Component 无法转换为 class_N` | 10 | 同上 | 上一条的副作用 |
| `Object 无法转换为 Path/Entry/String/short[]` | 19 | 手工 | **Vineflower 不给 `new ArrayList(...)` 推钻石泛型**，留下 57 处裸类型声明。Signature 属性是完整的（确认过），是反编译器的固有限制 |
| `SurfaceRule 在 SurfaceRules 中具有 protected 访问权限` | 6 | 手工 | 原源码用反射/access widener 绕过的，反编译丢掉了这层 |
| `NONE 是 HugeTreeRegionPrewarmer$Direction 中的 private` | 3 | 手工 | 同上，枚举私有常量 |
| `FileSignature 在 DetailedDetectionStateIndex 中 private` | 2 | 手工 | 同上 |
| `Proxy 无法转换为 ChunkGenerator` | 2 | 手工 | 动态代理返回类型擦除 |
| 其它 | 16 | 手工 | 逐个看 |

**结论**：不是「再努一把就过了」，而是 **每个残留类别都需要人工判断该处原本的语义**
（哪些是 decompiler 丢失的泛型、哪些是原本就用反射绕过的访问限制）。
保守估计还要 3~5 小时，且不保证能收敛到 0。

## 4. 实际能用的改法：单类补丁（已验证可行）

0.7.39 就是这么做的（任务清单里有记录）：**不编译整棵树，只编译改动的那一个类**。

```
① 从 _recover/src-recovered/ 找到要改的类，复制出来改
② javac 单文件，classpath = 部署中的 jar + MC named jar + 全部库 + 上游 mod
   （base jar 提供所有其它类的符号，所以这个类自己的依赖都能解析）
③ jar uf 把编译出的 .class 覆盖进部署 jar
④ 更新 fabric.mod.json 的版本号 + 三处 SHA 核对 + 部署
```

**为什么可行**：javac 只需要「被改类」能编译，其它类从 jar 里当二进制依赖。

**注意**：单类补丁只能改**已有的类**。要新增类或改 `fabric.mod.json` 之外的元数据，
还是得走全量构建 —— 那时才需要把 §3 的错误清完。

## 5. 已经做掉的事

- ✅ 反编译流水线（remap + decompile + 残留统计），脚本化、可重跑
- ✅ `build.gradle` 里 sodium 依赖路径从 `0.8.12` 修正到实际存在的 `0.8.13`
  （不修的话配置阶段就失败，根本走不到 compileJava）
- ✅ 新树产出到 `_recover/src-recovered/`（169 文件，官方名）
- ✅ 中间产物 `_recover/chunky-named.jar`（remapped，599,660 B）保留，便于只重跑反编译

## 6. 已排除的路线

| 路线 | 为什么不行 |
|---|---|
| 直接修原 CFR 树（259 错误） | CFR 输出的泛型/lambda/switch 问题更严重，逐条修等于重写 |
| 换 decompiler | 本地只有 CFR 与 Vineflower；Vineflower 已是这批里最好的 |
| 从上游找原始源码 | `local/plaincraftchunkyautogen` 是我们自己的包，上游没有 |
| 用 `--explicit-generics` 等 Vineflower 开关 | 试过 `-dgs=1`（默认已开）与 `--explicit-generics`，裸类型数量都是 57，无改善 |
