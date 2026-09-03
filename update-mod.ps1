param(
    [Parameter(Mandatory=$true)]
    [string[]]$Sources,
    [string]$OutputJar = ""
)

# 方案 A 单类更新：编译指定源文件，更新进成品 jar。
# 不改动未指定的类，只打补丁你改动的部分。默认输出到 build/out 副本。

$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
$javac = Join-Path $env:JAVA_HOME "bin\javac.exe"
$jar = Join-Path $env:JAVA_HOME "bin\jar.exe"
$proj = Split-Path $MyInvocation.MyCommand.Path -Parent
$srcRoot = Join-Path $proj "src\main\java"
$mods = "D:\minecraft\Plain Craft Launcher 2\.minecraft\versions\【云游四海】WAYFARING\mods"
$mcj = "D:\minecraft\修补mod\源码-可编译版\chunky-autogen-0.7.16.0.3.4.3.19.10.64\.gradle\loom-cache\minecraftMaven\net\minecraft\minecraft-merged-1f41cc418e\1.21.1-loom.mappings.1_21_1.layered+hash.40359-v2\minecraft-merged-1f41cc418e-1.21.1-loom.mappings.1_21_1.layered+hash.40359-v2.jar"
$gson = "D:\minecraft\Plain Craft Launcher 2\.minecraft\libraries\com\google\code\gson\gson\2.10.1\gson-2.10.1.jar"
$loader = "D:\minecraft\Plain Craft Launcher 2\.minecraft\libraries\net\fabricmc\fabric-loader\0.19.3\fabric-loader-0.19.3.jar"
$cloth = Join-Path $mods "cloth-config-15.0.140-fabric.jar"
$modmenu = Join-Path $mods "[模组菜单] modmenu-11.0.4.jar"
$chunky = Join-Path $mods "[预生成区块] Chunky-Fabric-1.4.23.jar"
$voxy = Join-Path $mods "[voxy]兼容新版钠voxy-0.2.15-beta_sodium.jar"
$c2me = Join-Path $mods "c2me-fabric-opts-accel-opencl-mc1.21.1-0.4.0-alpha.0.27.jar"
$litho = Join-Path $mods "[C^2M 引擎] [群系CPU优化]plaincraft-lithostitched-biome-optimizer-0.1.6.4-local.jar"
$streams = Join-Path $mods "StreamsReflowing-1.21.1-fabric-2.12.8.jar"
$tans = Join-Path $mods "[巨树移植]tanshugetrees-fabric-rebuild-0.1.1-local.jar"

$classpath = @($mcj, $gson, $loader, $cloth, $modmenu, $chunky, $voxy, $c2me, $litho, $streams, $tans) -join ";"
$classesDir = Join-Path $proj "build\patch-classes"
New-Item -ItemType Directory -Force -Path $classesDir | Out-Null

Write-Host "== 编译源文件 =="
$absSources = $Sources | ForEach-Object {
    if ([System.IO.Path]::IsPathRooted($_)) { $_ } else { Join-Path $srcRoot $_ }
}
& $javac -encoding UTF-8 -cp $classpath -d $classesDir $absSources
if ($LASTEXITCODE -ne 0) { throw "javac 编译失败" }

if ([string]::IsNullOrWhiteSpace($OutputJar)) {
    $clientJar = Join-Path $mods "plaincraft-chunky-autogen-0.7.16.0.3.4.3.19.10.64-auto-hardware-local.jar"
    $outDir = Join-Path $proj "build\out"
    New-Item -ItemType Directory -Force -Path $outDir | Out-Null
    $OutputJar = Join-Path $outDir (Split-Path $clientJar -Leaf)
    Copy-Item -LiteralPath $clientJar -Destination $OutputJar -Force
    Write-Host "== 未指定 -OutputJar，已输出到副本: $OutputJar =="
}

Write-Host "== 更新成品 jar: $OutputJar =="
& $jar uf $OutputJar -C $classesDir .
if ($LASTEXITCODE -ne 0) { throw "jar 更新失败" }
Write-Host "== 完成 =="
