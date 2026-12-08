# TiuTiu APK 构建脚本（aapt2 + javac + d8 + apksigner，无需 Gradle）
param(
    [string]$Sdk    = "E:\android-sdk",
    [string]$Proj   = "E:\ChatApp\android",
    [string]$Out    = "E:\ChatApp\build-lite",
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
$keytool    = Join-Path $Jdk "bin\keytool.exe"

foreach ($p in @($androidJar, $aapt2, $zipalign, $d8Jar, $signJar, $java, $javac, $keytool, $Python)) {
    if (-not (Test-Path $p)) { throw "缺少工具: $p" }
}

Remove-Item $Out -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $Out | Out-Null
$gen     = Join-Path $Out "gen"
$classes = Join-Path $Out "classes"
$dexDir  = Join-Path $Out "dex"
New-Item -ItemType Directory -Force $gen, $classes, $dexDir | Out-Null


# ---- 精简素材：3 张引导图 + 12 张表情 + 音效 + 帮助 ----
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
Write-Host "[0/6] 精简素材已准备"
Write-Host "[1/6] aapt2 compile 资源"
& $aapt2 compile --dir (Join-Path $Proj "res") -o (Join-Path $Out "res.zip")
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile 失败" }

Write-Host "[2/6] aapt2 link 生成 R.java 与基础 APK"
$baseApk = Join-Path $Out "base.apk"
& $aapt2 link -o $baseApk `
    -I $androidJar `
    --manifest (Join-Path $Proj "AndroidManifest.xml") `
    -R (Join-Path $Out "res.zip") `
    --java $gen `
    -A $stage `
    --auto-add-overlay `
    --min-sdk-version 24 --target-sdk-version 34
if ($LASTEXITCODE -ne 0) { throw "aapt2 link 失败" }

Write-Host "[3/6] javac 编译 Java 源码 (release 11)"
$files = @()
$files += (Get-ChildItem (Join-Path $gen "org\natity\chat") -Filter "R.java" -Recurse | ForEach-Object { $_.FullName })
$files += (Get-ChildItem (Join-Path $Proj "src") -Filter "*.java" -Recurse | ForEach-Object { $_.FullName })
& $javac -encoding UTF-8 --release 11 -nowarn -cp $androidJar -d $classes @files
if ($LASTEXITCODE -ne 0) { throw "javac 失败" }

Write-Host "[4/6] d8 生成 dex"
$classFiles = Get-ChildItem $classes -Filter "*.class" -Recurse | ForEach-Object { $_.FullName }
& $java -cp $d8Jar com.android.tools.r8.D8 --lib $androidJar --min-api 24 --release --output $dexDir @classFiles
if ($LASTEXITCODE -ne 0) { throw "d8 失败" }

Write-Host "[5/6] 打包 classes.dex 并 zipalign"
Copy-Item $baseApk (Join-Path $Out "unsigned.apk") -Force
& $Python -c "import zipfile,sys; z=zipfile.ZipFile(sys.argv[1],'a',zipfile.ZIP_DEFLATED); z.write(sys.argv[2],'classes.dex'); z.close()" `
    (Join-Path $Out "unsigned.apk") (Join-Path $dexDir "classes.dex")
if ($LASTEXITCODE -ne 0) { throw "写入 dex 失败" }

& $zipalign -f 4 (Join-Path $Out "unsigned.apk") (Join-Path $Out "aligned.apk")
if ($LASTEXITCODE -ne 0) { throw "zipalign 失败" }

Write-Host "[6/6] 签名"
$keyDir = "E:\ChatApp\keys"
New-Item -ItemType Directory -Force $keyDir | Out-Null
$ks = Join-Path $keyDir "tiutiu.jks"
if (-not (Test-Path $ks)) {
    & $keytool -genkeypair -v -keystore $ks -alias tiutiu `
        -keyalg RSA -keysize 2048 -validity 10000 `
        -storepass tiutiu2026 -keypass tiutiu2026 `
        -dname "CN=TiuTiu, OU=Natity, O=Natity, L=CN, C=CN" | Out-Null
}
$final = Join-Path $Out "TiuTiu-lite.apk"
& $java -jar $signJar sign --ks $ks --ks-pass pass:tiutiu2026 --key-pass pass:tiutiu2026 `
    --out $final (Join-Path $Out "aligned.apk")
if ($LASTEXITCODE -ne 0) { throw "签名失败" }

& $java -jar $signJar verify --print-certs $final | Select-Object -First 3

$size = [math]::Round((Get-Item $final).Length / 1MB, 2)
Write-Host ""
Write-Host "构建完成: $final  ($size MB)"
