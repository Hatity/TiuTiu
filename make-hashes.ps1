# 生成下载文件的校验信息（唯一数据源）
# 用法：powershell -ExecutionPolicy Bypass -File make-hashes.ps1
# 产物：dist\hashes.json、dist\*.sha256，随后由 deploy 脚本上传

$ErrorActionPreference = "Stop"
$dist = "E:\ChatApp\dist"

$files = @(
    @{ file = "TiuTiu.apk";       meta = "apk.json";   kind = "apk"   },
    @{ file = "TiuTiu.exe";       meta = "exe.json";   kind = "exe"   },
    @{ file = "TiuTiuAdmin.apk";  meta = "admin.json"; kind = "admin" }
)

$result = [ordered]@{ generated = (Get-Date).ToString("yyyy-MM-ddTHH:mm:ss") }

foreach ($f in $files) {
    $path = Join-Path $dist $f.file
    if (-not (Test-Path $path)) {
        Write-Host ("跳过（不存在）: " + $f.file) -ForegroundColor Yellow
        continue
    }
    $bytes = [System.IO.File]::ReadAllBytes($path)
    $sha = [System.Security.Cryptography.SHA256]::Create()
    $hash = ($sha.ComputeHash($bytes) | ForEach-Object { $_.ToString("x2") }) -join ""
    $sha.Dispose()

    $size = $bytes.Length
    $sizeH = if ($size -ge 1MB) { "{0:N2} MB" -f ($size / 1MB) } else { "{0:N0} KB" -f ($size / 1KB) }

    $version = ""
    $vPath = Join-Path $dist "versions.json"
    if (Test-Path $vPath) {
        $vj = Get-Content $vPath -Raw | ConvertFrom-Json
        $prop = $vj.PSObject.Properties[$f.kind]
        if ($prop -and $prop.Value) { $version = $prop.Value }
    }

    $result[$f.kind] = [ordered]@{
        name    = $f.file
        version = $version
        size    = $size
        size_h  = $sizeH
        sha256  = $hash
    }

    # 标准 sha256 校验文件：<hash>  <filename>
    $line = "$hash  $($f.file)`n"
    [System.IO.File]::WriteAllText((Join-Path $dist ($f.file + ".sha256")), $line, (New-Object System.Text.UTF8Encoding($false)))

    Write-Host ("OK  " + $f.file + "  " + $sizeH + "  " + $hash.Substring(0, 16) + "…") -ForegroundColor Green
}

$json = $result | ConvertTo-Json -Depth 5
[System.IO.File]::WriteAllText((Join-Path $dist "hashes.json"), $json, (New-Object System.Text.UTF8Encoding($false)))
Write-Host ""
Write-Host ("已生成: " + (Join-Path $dist "hashes.json"))
