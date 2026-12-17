param(
    [int]$Port = 5173
)

$ErrorActionPreference = "Stop"
$RootDir = Split-Path -Parent $MyInvocation.MyCommand.Path

function Get-ListeningPid {
    param([int]$CheckPort)
    $conn = Get-NetTCPConnection -LocalPort $CheckPort -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($conn) { return [int]$conn.OwningProcess }
    return $null
}

# 1. 确保本地前后端已启动
$hasBackend = Get-ListeningPid -CheckPort 8080
$hasFrontend = Get-ListeningPid -CheckPort $Port
if (-not $hasBackend -or -not $hasFrontend) {
    Write-Host "[Medicine] 检测到本地服务未完全启动，正在自动启动前后端..." -ForegroundColor Yellow
    & (Join-Path $RootDir "start-dev.ps1") -NoBrowser
    Write-Host "[Medicine] 等待前端服务(5173)就绪..." -ForegroundColor DarkGray
    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Milliseconds 500
        if (Get-ListeningPid -CheckPort $Port) { break }
    }
}

# 2. 查找 cloudflared（优先 PATH，其次常见安装路径）
$cfCmd = Get-Command cloudflared -ErrorAction SilentlyContinue
$cfExe = if ($cfCmd) { $cfCmd.Source } else { $null }
if (-not $cfExe) {
    $candidates = @(
        "$env:ProgramFiles\cloudflared\cloudflared.exe",
        "${env:ProgramFiles(x86)}\cloudflared\cloudflared.exe",
        "$env:LOCALAPPDATA\Microsoft\WinGet\Links\cloudflared.exe"
    )
    foreach ($c in $candidates) {
        if (Test-Path $c) { $cfExe = $c; break }
    }
}

# 3. 未安装则尝试使用 winget 一键自动安装
if (-not $cfExe) {
    Write-Host "[Medicine] 未检测到 cloudflared，正在尝试通过 winget 自动安装..." -ForegroundColor Cyan
    if (Get-Command winget -ErrorAction SilentlyContinue) {
        winget install --id Cloudflare.cloudflared --accept-source-agreements --accept-package-agreements
        $env:Path = [System.Environment]::GetEnvironmentVariable("Path", "Machine") + ";" + [System.Environment]::GetEnvironmentVariable("Path", "User")
        $cfCmd = Get-Command cloudflared -ErrorAction SilentlyContinue
        if ($cfCmd) { $cfExe = $cfCmd.Source }
        elseif (Test-Path "$env:ProgramFiles\cloudflared\cloudflared.exe") { $cfExe = "$env:ProgramFiles\cloudflared\cloudflared.exe" }
    }
}

if (-not $cfExe) {
    Write-Host ""
    Write-Host "[提示] 自动安装 cloudflared 未成功，请手动任选一种方式：" -ForegroundColor Red
    Write-Host "  1) 打开管理员终端运行: winget install Cloudflare.cloudflared" -ForegroundColor Yellow
    Write-Host "  2) 或下载国内免配置工具 cpolar (https://www.cpolar.com) 穿透本地 5173 端口" -ForegroundColor Yellow
    exit 1
}

Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host " 正在创建免费公网 HTTPS 演示隧道 -> http://localhost:$Port" -ForegroundColor Green
Write-Host " 稍后下方出现 https://xxxx.trycloudflare.com 链接后：" -ForegroundColor White
Write-Host " 直接复制发给组员，手机/电脑浏览器均可打开！（保持此窗口不关）" -ForegroundColor White
Write-Host " 演示账号: admin / pharmacist / cashier (密码均 123456)" -ForegroundColor Gray
Write-Host " 按 Ctrl+C 即可随时关闭公网访问" -ForegroundColor Gray
Write-Host "============================================================" -ForegroundColor Green
Write-Host ""

& $cfExe tunnel --url "http://localhost:$Port"
