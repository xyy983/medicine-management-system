param(
    [int]$Port = 5173,
    [ValidateSet("auto", "cpolar", "cloudflare", "ssh")]
    [string]$Provider = "auto"
)

$ErrorActionPreference = "Stop"
$RootDir = Split-Path -Parent $MyInvocation.MyCommand.Path

function Get-ListeningPid {
    param([int]$CheckPort)
    $conn = Get-NetTCPConnection -LocalPort $CheckPort -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($conn) { return [int]$conn.OwningProcess }
    return $null
}

function Find-CpolarExe {
    $cmd = Get-Command cpolar -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    foreach ($p in @(
        "D:\AI_project\cpolar\cpolar.exe",
        "$env:ProgramFiles\cpolar\cpolar.exe",
        "${env:ProgramFiles(x86)}\cpolar\cpolar.exe",
        "C:\cpolar\cpolar.exe"
    )) {
        if (Test-Path $p) { return $p }
    }
    return $null
}

# 1. 确保本地前后端已启动
$hasBackend = Get-ListeningPid -CheckPort 8080
$hasFrontend = Get-ListeningPid -CheckPort $Port
if (-not $hasBackend -or -not $hasFrontend) {
    Write-Host "[Medicine] 检测到本地服务未完全启动，正在自动启动前后端..." -ForegroundColor Yellow
    & (Join-Path $RootDir "start-dev.ps1") -NoBrowser
    Write-Host "[Medicine] 等待前端服务($Port)就绪..." -ForegroundColor DarkGray
    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Milliseconds 500
        if (Get-ListeningPid -CheckPort $Port) { break }
    }
}

$cpolarExe = Find-CpolarExe
if ($Provider -eq "auto") {
    if ($cpolarExe) {
        $Provider = "cpolar"
    } else {
        $Provider = "cloudflare"
    }
}

if ($Provider -eq "cpolar") {
    if (-not $cpolarExe) {
        Write-Host "[提示] 未检测到 cpolar，请先到官网 https://www.cpolar.com 下载安装 Windows 版。" -ForegroundColor Red
        exit 1
    }
    Write-Host ""
    Write-Host "============================================================" -ForegroundColor Green
    Write-Host " 正在启动国内直连公网隧道 (cpolar) -> http://localhost:$Port" -ForegroundColor Green
    Write-Host " 复制下方 Forwarding 里的 https://xxxx.cpolar.top 发给组员即可" -ForegroundColor White
    Write-Host " 组员无需代理，手机/电脑/校园网直连秒开！（保持此窗口不关）" -ForegroundColor White
    Write-Host " 演示账号: admin / pharmacist / cashier (密码均 123456)" -ForegroundColor Gray
    Write-Host " 按 Ctrl+C 即可随时关闭公网访问" -ForegroundColor Gray
    Write-Host "============================================================" -ForegroundColor Green
    Write-Host ""
    & $cpolarExe http -region=cn_top $Port
    exit $LASTEXITCODE
}

if ($Provider -eq "ssh") {
    $sshCmd = Get-Command ssh -ErrorAction SilentlyContinue
    if (-not $sshCmd) {
        Write-Host "[错误] 未找到 Windows 自带 ssh.exe。" -ForegroundColor Red
        exit 1
    }
    & $sshCmd.Source -o StrictHostKeyChecking=accept-new -o ServerAliveInterval=30 -R "80:localhost:$Port" nokey@localhost.run
    exit $LASTEXITCODE
}

# Cloudflare Quick Tunnel
$cfCmd = Get-Command cloudflared -ErrorAction SilentlyContinue
$cfExe = if ($cfCmd) { $cfCmd.Source } else { $null }
if (-not $cfExe) {
    foreach ($p in @(
        "$env:ProgramFiles\cloudflared\cloudflared.exe",
        "${env:ProgramFiles(x86)}\cloudflared\cloudflared.exe"
    )) {
        if (Test-Path $p) { $cfExe = $p; break }
    }
}
if (-not $cfExe) {
    Write-Host "[错误] 未找到 cloudflared，也未安装 cpolar。" -ForegroundColor Red
    exit 1
}

Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host " 正在启动公网隧道 (Cloudflare) -> http://localhost:$Port" -ForegroundColor Green
Write-Host " 提示：如需国内免代理极速访问，建议安装 cpolar 后重新双击本脚本" -ForegroundColor Yellow
Write-Host "============================================================" -ForegroundColor Green
Write-Host ""

& $cfExe tunnel --protocol http2 --url "http://localhost:$Port"
