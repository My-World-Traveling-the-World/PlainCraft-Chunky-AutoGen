# 把部署中的 jar 反编译成可读源码树
#
# 用途：这个工程的源码树是从已发布 jar 反编译重建的（原始源码已丢）。
#       任何时候需要重新生成一份，跑这个脚本即可。
#
# 产出：_recover/src-recovered/  （169 个 .java，官方 Mojang 名字）
#
# 已知限制（2026-10-31 实测）：
#   反编译出来的树**不能直接 gradlew build** —— 有两个不可自动消除的问题：
#   ① Vineflower 不会为 `new ArrayList(...)` 推钻石泛型，会留 57 处裸类型，
#      其中约 19 处会变成 "Object 无法转换为 X" 编译错误
#   ② 约 198 处 class_NNNN / method_NNNN 残留（remap 解析不到的类型）
#   所以这个树用于**阅读与参考**，改动用「单类补丁」流程（见 RECOVERY.md）

$ErrorActionPreference = 'Stop'

$Project = Split-Path $PSScriptRoot -Parent
$Recover = Join-Path $Project '_recover'
$Mods = 'D:\minecraft\Plain Craft Launcher 2\.minecraft\versions\【云游四海】WAYFARING\mods'
$Mappings = 'C:\Users\18364\.gradle\caches\fabric-loom\1.21.1\loom.mappings.1_21_1.layered+hash.2198-v2\mappings.tiny'
$Java = 'C:\Program Files\Java\jdk-21\bin\java.exe'
$LibList = 'D:\云游四海-Mod源码\.analysis_tmp\litho-classpath.txt'

New-Item -ItemType Directory -Path $Recover -Force | Out-Null

# ── 1. 找到工具 ───────────────────────────────────────────────────────
function Find-Jar([string]$pattern) {
    $hit = Get-ChildItem "$env:USERPROFILE\.gradle\caches" -Recurse -File -Filter $pattern -EA SilentlyContinue |
        Where-Object { $_.Name -notmatch 'sources|javadoc' } |
        Sort-Object Length -Descending | Select-Object -First 1
    if (-not $hit) { throw "找不到 $pattern（gradle 缓存里没有）" }
    return $hit.FullName
}

$tinyRemapper = Find-Jar 'tiny-remapper-0.13.0.jar'
$vineflower = Find-Jar 'vineflower-1.10.1.jar'
$asmJars = Get-ChildItem "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1\org.ow2.asm" -Recurse -File -Filter '*-9.10.1.jar' -EA SilentlyContinue |
    ForEach-Object { $_.FullName }
# tiny-remapper 不是 fat jar，必须自己凑 ASM + mapping-io + slf4j + guava + commons-compress
$toolDeps = @()
foreach ($n in @('mapping-io', 'slf4j-api', 'guava', 'commons-compress')) {
    $toolDeps += Find-Jar "$n-*.jar"
}
$toolCp = (@($tinyRemapper) + @($asmJars) + $toolDeps) -join ';'

# ── 2. 输入 jar ───────────────────────────────────────────────────────
$inputJar = (Get-ChildItem $Mods -File -Filter '*chunky-autogen*' |
    Where-Object { $_.Name -notmatch '\.bak$' } |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1).FullName
if (-not $inputJar) { throw '客户端 mods 里找不到 plaincraft-chunky-autogen' }
Write-Host "输入 jar: $(Split-Path $inputJar -Leaf)"

# ── 3. classpath（本体 = intermediary 命名空间；反编译用 = named）──────
$libs = @()
if (Test-Path $LibList) { $libs = @(Get-Content $LibList -Encoding utf8) }
else { Write-Warning "缺 $LibList（实例版本 JSON 里抽出的库 jar 列表），反编译质量会下降" }

$intermediary = 'D:\minecraft\Plain Craft Launcher 2\.minecraft\versions\【云游四海】WAYFARING\.fabric\remappedJars\minecraft-1.21.1-0.19.3\client-intermediary.jar'
$named = (Get-ChildItem "$env:USERPROFILE\.gradle\caches\fabric-loom\minecraftMaven\net\minecraft\minecraft-merged" -Recurse -File -Filter '*.jar' |
    Where-Object { $_.Name -notmatch 'sources' } |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1).FullName

$upstream = @()
foreach ($pat in @('Chunky-Fabric', 'sodium-fabric', 'modmenu', 'cloth-config', 'c2me-fabric', 'fabric-api')) {
    $h = Get-ChildItem $Mods -File -Filter "*$pat*" -EA SilentlyContinue |
        Where-Object { $_.Name -notmatch '\.bak$' } | Select-Object -First 1
    if ($h) { $upstream += $h.FullName }
}

# ── 4. remap：intermediary → named ────────────────────────────────────
$remapped = Join-Path $Recover 'chunky-named.jar'
Write-Host 'remap: intermediary -> named ...'
$remapCp = @($intermediary) + $libs + $upstream
& $Java -cp $toolCp net.fabricmc.tinyremapper.Main $inputJar $remapped $Mappings intermediary named @remapCp
if ($LASTEXITCODE -ne 0) { throw 'tiny-remapper 失败' }
Write-Host ("  -> {0:N0} B" -f (Get-Item $remapped).Length)

# ── 5. decompile ──────────────────────────────────────────────────────
$outDir = Join-Path $Recover 'src-recovered'
if (Test-Path $outDir) { Remove-Item $outDir -Recurse -Force }
New-Item -ItemType Directory -Path $outDir -Force | Out-Null

Write-Host 'decompile: Vineflower ...'
$args = @('-Xmx4G', '-jar', $vineflower, '-dgs=1')
foreach ($p in (@($named) + $libs + $upstream)) { $args += "-e=$p" }
$args += @($remapped, $outDir)
& $Java @args
if ($LASTEXITCODE -ne 0) { throw 'Vineflower 失败' }

$files = @(Get-ChildItem $outDir -Recurse -File -Filter '*.java')
Write-Host ("  -> {0} 个 .java" -f $files.Count)

# ── 6. 报告残留 ───────────────────────────────────────────────────────
$remnants = 0
$rawTypes = 0
foreach ($f in $files) {
    $t = [IO.File]::ReadAllText($f.FullName, [Text.Encoding]::UTF8)
    $remnants += ([regex]::Matches($t, '\b(class_\d+|method_\d+|field_\w+)\b')).Count
    $rawTypes += ([regex]::Matches($t, '\b(ArrayList|HashMap|LinkedHashMap|List|Map|Set|Collection|Iterator)\s+var\d+\b')).Count
}
Write-Host ''
Write-Host "intermediary 残留: $remnants（越小越好；2026-10-31 基线 198）"
Write-Host "裸类型声明:        $rawTypes（Vineflower 的 `new ArrayList(...)` 不推钻石泛型，2026-10-31 基线 57）"
Write-Host ''
Write-Host "产物目录: $outDir"
