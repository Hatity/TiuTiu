#!/usr/bin/env pwsh
# 管理端 APK 构建：与客户端同一套代码，包名改为 org.natity.chat.admin
# 内置全部客户端能力 + 管理后台（建号 / 封禁 / 举报处理）
param(
    [string]$Sdk    = "E:\android-sdk",
    [string]$Proj   = "E:\ChatApp\android",
    [string]$Out    = "E:\ChatApp\build-admin",
    [string]$Jdk    = "C:\Program Files\Java\jdk-22",
    [string]$Python = "C:\Users\YAN\.dsh\dsh-runtimes\dsh-primary-runtime\dependencies\python\python.exe"
)

$ErrorActionPreference = "Stop"

$bt         = Join-Path $Sdk "build-tools\35.0.0"
$platform   = Join-Path $Sdk "platforms\android-34"
$androidJar = Join-Path $platform "android.jar"
$aapt2      = Join-Path $bt "aapt2.exe"
$zipalign   = Join-Path $bt "zipalign.exe"
$d8Jar      = Join-Path $bt "lib\d8.jar"
$signJar    = Join-Path $bt "lib\apksigner.jar"
$java       = Join-Path $Jdk "bin\java.exe"
$javac      = Join-Path $Jdk "bin\javac.exe"

Remove-Item $Out -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $Out | Out-Null
$gen     = Join-Path $Out "gen"
$classes = Join-Path $Out "classes"
$dexDir  = Join-Path $Out "dex"
$srcCopy = Join-Path $Out "src"
New-Item -ItemType Directory -Force $gen, $classes, $dexDir, $srcCopy | Out-Null

# 复制源码并改包名
Copy-Item (Join-Path $Proj "src\*") $srcCopy -Recurse -Force
Get-ChildItem $srcCopy -Filter *.java -Recurse | ForEach-Object {
    $t = Get-Content $_.FullName -Raw -Encoding UTF8
    $t = $t -replace 'package org\.natity\.chat;', 'package org.natity.chat.admin;'
    [IO.File]::WriteAllText($_.FullName, $t, (New-Object Text.UTF8Encoding($false)))
}

# 管理端 manifest
$mf = Get-Content (Join-Path $Proj "AndroidManifest.xml") -Raw -Encoding UTF8
$mf = $mf -replace 'package="org\.natity\.chat"', 'package="org.natity.chat.admin"'
$mf = $mf -replace 'android:versionName="[^"]*"', 'android:versionName="4.1.0"'
$mf = $mf -replace 'android:label="[^"]*"', 'android:label="TiuTiu 管理端"'
$mfPath = Join-Path $Out "AndroidManifest.xml"
[IO.File]::WriteAllText($mfPath, $mf, (New-Object Text.UTF8Encoding($false)))

# 管理端打开 AdminBuild 开关
$ab = Join-Path $srcCopy "org\natity\chat\AdminBuild.java"
if (Test-Path $ab) {
    $x = Get-Content $ab -Raw -Encoding UTF8
    $x = $x -replace 'ADMIN = false', 'ADMIN = true'
    [IO.File]::WriteAllText($ab, $x, (New-Object Text.UTF8Encoding($false)))
}

# ---- 精简素材（与管理端无关的大图不打包）----
$stage = Join-Path $Out "assets"
Remove-Item $stage -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force (Join-Path $stage "onboarding"), (Join-Path $stage "stickers"), (Join-Path $stage "sounds"), (Join-Path $stage "help") | Out-Null
$srcAssets = Join-Path $Proj "assets"
1..3 | ForEach-Object {
    $n = "slide{0:00}.png" -f $_
    Copy-Item (Join-Path $srcAssets "onboarding\$n") (Join-Path $stage "onboarding\$n") -Force
}
0..11 | ForEach-Object {
    $n = "st{0:000}.png" -f $_
    Copy-Item (Join-Path $srcAssets "stickers\$n") (Join-Path $stage "stickers\$n") -Force
}
Copy-Item (Join-Path $srcAssets "sounds\*") (Join-Path $stage "sounds") -Force
Copy-Item (Join-Path $srcAssets "help\*") (Join-Path $stage "help") -Force
Write-Host "[1/6] aapt2 compile"
& $aapt2 compile --dir (Join-Path $Proj "res") -o (Join-Path $Out "res.zip")
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile 失败" }

Write-Host "[2/6] aapt2 link"
$baseApk = Join-Path $Out "base.apk"
& $aapt2 link -o $baseApk -I $androidJar --manifest $mfPath -R (Join-Path $Out "res.zip") `
    --java $gen -A $stage --auto-add-overlay `
    --min-sdk-version 24 --target-sdk-version 34
if ($LASTEXITCODE -ne 0) { throw "aapt2 link 失败" }

Write-Host "[3/6] javac"
$files = @()
$files += (Get-ChildItem (Join-Path $gen "org\natity\chat\admin") -Filter "R.java" -Recurse | ForEach-Object { $_.FullName })
$files += (Get-ChildItem $srcCopy -Filter "*.java" -Recurse | ForEach-Object { $_.FullName })
& $javac -encoding UTF-8 --release 11 -nowarn -cp $androidJar -d $classes @files
if ($LASTEXITCODE -ne 0) { throw "javac 失败" }

Write-Host "[4/6] d8"
$classFiles = Get-ChildItem $classes -Filter "*.class" -Recurse | ForEach-Object { $_.FullName }
& $java -cp $d8Jar com.android.tools.r8.D8 --lib $androidJar --min-api 24 --release --output $dexDir @classFiles
if ($LASTEXITCODE -ne 0) { throw "d8 失败" }

Write-Host "[5/6] 打包 + zipalign"
Copy-Item $baseApk (Join-Path $Out "unsigned.apk") -Force
& $Python -c "import zipfile,sys; z=zipfile.ZipFile(sys.argv[1],'a',zipfile.ZIP_DEFLATED); z.write(sys.argv[2],'classes.dex'); z.close()" `
    (Join-Path $Out "unsigned.apk") (Join-Path $dexDir "classes.dex")
& $zipalign -f 4 (Join-Path $Out "unsigned.apk") (Join-Path $Out "aligned.apk")
if ($LASTEXITCODE -ne 0) { throw "zipalign 失败" }

Write-Host "[6/6] 签名"
$ks = "E:\ChatApp\keys\tiutiu.jks"
$final = Join-Path $Out "TiuTiuAdmin.apk"
& $java -jar $signJar sign --ks $ks --ks-pass pass:tiutiu2026 --key-pass pass:tiutiu2026 `
    --out $final (Join-Path $Out "aligned.apk")
if ($LASTEXITCODE -ne 0) { throw "签名失败" }

& $java -jar $signJar verify --print-certs $final | Select-Object -First 2
$size = [math]::Round((Get-Item $final).Length / 1KB, 1)
Write-Host ""
Write-Host "构建完成: $final  ($size KB)"
