# TiuTiu 一键测试
# 需要: Python 3.11 + paramiko(可选)、JDK 22、android-34 platform、org.json
param(
    [string]$Base   = "https://natity.org",
    [string]$Python = "C:\Users\YAN\AppData\Local\Programs\Python\Python311\python.exe",
    [string]$Jdk    = "C:\Program Files\Java\jdk-22",
    [string]$Sdk    = "E:\android-sdk"
)

$ErrorActionPreference = "Continue"
$env:CHAT_BASE = $Base
$fail = 0

function Run-Step($name, $block) {
    Write-Host ""
    Write-Host "===== $name =====" -ForegroundColor Cyan
    & $block
    if ($LASTEXITCODE -ne 0) {
        Write-Host "  -> 失败 ($name)" -ForegroundColor Red
        $script:fail++
    }
}

Run-Step "接口自测 (28)" {
    & $Python "E:\ChatApp\server\selftest.py"
}

Run-Step "边界测试 (22)" {
    & $Python "E:\ChatApp\server\selftest2.py"
}

Run-Step "客户端契约 (43)" {
    & $Python "E:\ChatApp\server\contract_test.py"
}

Run-Step "并发压测" {
    & $Python "E:\ChatApp\server\stresstest.py"
}

Run-Step "客户端解析层 (35)" {
    $test = "E:\ChatApp\test"
    $androidJar = Join-Path $Sdk "platforms\android-34\android.jar"
    $jsonJar = Join-Path $test "lib\json-20240303.jar"
    if (-not (Test-Path $jsonJar)) {
        Write-Host "  缺少 org.json，跳过"
        return 0
    }
    & "$Jdk\bin\javac.exe" -encoding UTF-8 -nowarn -cp "$androidJar;$jsonJar" -d "$test\classes" `
        "E:\ChatApp\android\src\org\natity\chat\Models.java" `
        "E:\ChatApp\android\src\org\natity\chat\Ui.java" 2>$null
    & "$Jdk\bin\javac.exe" -nowarn -d "$test\stubs-classes" `
        "$test\stubs\android\os\Looper.java" "$test\stubs\android\os\Handler.java" 2>$null
    & "$Jdk\bin\javac.exe" -encoding UTF-8 -nowarn -cp "$test\classes;$jsonJar" -d "$test\test-classes" `
        "$test\ModelsTest.java" 2>$null
    $cp = "$test\test-classes;$test\classes;$test\stubs-classes;$jsonJar;$androidJar"
    & "$Jdk\bin\java.exe" -cp $cp ModelsTest "$test\fixtures"
}

Write-Host ""
if ($fail -eq 0) {
    Write-Host "全部测试通过 ✅" -ForegroundColor Green
} else {
    Write-Host "$fail 组测试失败 ❌" -ForegroundColor Red
    exit 1
}
