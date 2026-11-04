# 0.7.39 部署 jar → 可读源码树（remap + CFR，Vineflower 作单文件兜底）
# 幂等：只需 _recover/base/plaincraft-chunky-autogen-0.7.39.jar 存在即可重跑。
# 2026-11-03 重写：CFR 优先（空 record 0 / 裸类型 0），Vineflower 只补 CFR 输出 ** GOTO 的那一个类。
$ErrorActionPreference = 'Stop'

$Project = Split-Path $PSScriptRoot -Parent
$Rc      = Join-Path $Project '_recover'
$Work    = Join-Path $Rc 'work'
$Jdk     = 'C:\Program Files\Java\jdk-21'
$Java    = Join-Path $Jdk 'bin\java.exe'
$Map     = 'C:\Users\18364\.gradle\caches\fabric-loom\1.21.1\loom.mappings.1_21_1.layered+hash.2198-v2\mappings.tiny'
$Inter   = 'D:\minecraft\Plain Craft Launcher 2\.minecraft\versions\【云游四海】WAYFARING\.fabric\remappedJars\minecraft-1.21.1-0.19.3\client-intermediary.jar'
$LibList = 'D:\云游四海-Mod源码\.analysis_tmp\litho-classpath.txt'
$Base    = Join-Path $Rc 'base\plaincraft-chunky-autogen-0.7.39.jar'
New-Item -ItemType Directory -Force $Work | Out-Null

function Find-Jar([string]$pattern) {
    Get-ChildItem "$env:USERPROFILE\.gradle\caches" -Recurse -File -Filter $pattern -EA SilentlyContinue |
        Where-Object { $_.Name -notmatch 'sources|javadoc' } | Sort-Object Length -Descending | Select-Object -First 1
}

# 1) 工具：tiny-remapper 优先 fat 包（0.10.3 有 fat，0.13.0 没有，逐个凑 asm/mapping-io/slf4j/guava 会连环 NoClassDefFoundError）
$tr = Find-Jar 'tiny-remapper-*-fat.jar'
if (-not $tr) { throw '找不到 tiny-remapper-*-fat.jar' }
$cfr = Find-Jar 'cfr*.jar'; if (-not $cfr) { $cfr = 'D:\云游四海-Mod源码\streams-reflowing-src\_recover\tools\cfr-0.152.jar' }
$vf  = Find-Jar 'vineflower-*.jar'

# 2) 映射名体系必须先确认：头一行 tiny 2 0 official intermediary named（named 是第 3 列）
$head = Get-Content $Map -TotalCount 1
if ($head -notmatch 'official\s+intermediary\s+named') { throw "映射表列序不是 official/intermediary/named：$head" }
$namedIsMojang = (Select-String -Path $Map -Pattern '^c\t\S+\tnet/minecraft/class_\d+\tnet/minecraft/client/Minecraft$' -Quiet)
if (-not $namedIsMojang) { throw 'named 列不是 Mojang 官方名，改 build.gradle 的 mappings 前先停' }

# 3) 库列表：必须去 CRLF，否则 tiny-remapper 报 Illegal char <\r>
$libs = @(Get-Content $LibList -Encoding utf8 | ForEach-Object { $_.Trim() } | Where-Object { $_ })
# 4) 在 ASCII 工作目录里用相对路径跑 java：中文路径会被 JVM 按 ACP 解码成乱码
Set-Location $Work
Copy-Item $Base 'in.jar' -Force
& $Java -cp $tr.FullName net.fabricmc.tinyremapper.Main 'in.jar' 'named.jar' $Map intermediary named $Inter @libs
if ($LASTEXITCODE -ne 0 -or (Get-Item 'named.jar').Length -lt 1000) { throw 'remap 失败（输出为空 jar，多半是 classpath 或路径编码）' }

# 5) CFR 反编译；--extraclasspath 用整串（不要堆 100+ 个 -e，-e=<path> 必失败）
$namedMc = (Get-ChildItem "$env:USERPROFILE\.gradle\caches\fabric-loom\minecraftMaven\net\minecraft\minecraft-merged\*2198-v2" -Filter '*.jar' |
    Where-Object { $_.Name -notmatch 'sources|backup' } | Select-Object -First 1).FullName
$extra   = (@($namedMc) + $libs + @(Get-ChildItem (Join-Path $Project 'libs\compileonly-named') -Filter '*.jar' | ForEach-Object FullName)) -join ';'
if (Test-Path 'cfr-out') { Remove-Item 'cfr-out' -Recurse -Force }
& $Java -Xmx4G -jar $cfr.FullName 'named.jar' --outputdir 'cfr-out' --extraclasspath $extra
if ($LASTEXITCODE -ne 0) { throw 'CFR 失败' }

# 6) CFR 对个别方法会输出 `** GOTO lblNN` 伪码（解析级错误，整棵树编不动）→ 该文件换 Vineflower 版本
$bad = Select-String -Path 'cfr-out\**\*.java' -Pattern '^\s*\*\* GOTO' -List | ForEach-Object { $_.Path }
if ($bad -and $vf) {
    Write-Host "CFR 伪码文件 $($bad.Count) 个，用 Vineflower 重出这些文件"
    if (Test-Path 'vf-out') { Remove-Item 'vf-out' -Recurse -Force }
    & $Java -Xmx4G -jar $vf.FullName 'named.jar' 'vf-out' --include-classpath
    foreach ($f in $bad) {
        $rel = $f.Substring((Resolve-Path 'cfr-out').Path.Length).TrimStart('\')
        $alt = Join-Path 'vf-out' $rel
        if (Test-Path $alt) { Copy-Item $alt $f -Force; Write-Host "  替换 $rel" }
    }
}

# 7) 质量基线（报告里必须给）
$files = @(Get-ChildItem 'cfr-out' -Recurse -File -Filter '*.java')
$text  = ($files | ForEach-Object { [IO.File]::ReadAllText($_.FullName, [Text.Encoding]::UTF8) }) -join "`n"
$lines = ($text -split "`n").Count
$emptyRec = ([regex]::Matches($text, 'record\s+\w+\s*\(\s*\)')).Count
$remnant  = ([regex]::Matches($text, '\b(?:class|method|field)_\d+\b')).Count
Write-Host ("文件 {0} / 行 {1} / 空 record {2} / intermediary 残留 {3}" -f $files.Count, $lines, $emptyRec, $remnant)

# 8) 发布到 src/main/java：只放 .java，资源留在 src/main/resources（别把 fabric.mod.json 混进 java 目录）
$dst = Join-Path $Project 'src\main\java'
if (Test-Path $dst) { Remove-Item $dst -Recurse -Force }
Copy-Item 'cfr-out' $dst -Recurse
Get-ChildItem $dst -Recurse -File | Where-Object { $_.Extension -ne '.java' } | Remove-Item -Force
Write-Host "输出：$dst"
