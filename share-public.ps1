param(
    [int]$Port = 5173,
    [ValidateSet("auto", "cpolar", "cloudflare", "ssh")]
    [string]$Provider = "auto",
    [switch]$UseDevServer
)

$ErrorActionPreference = "Stop"
$RootDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$FrontendDir = Join-Path $RootDir "frontend"
$DistIndex = Join-Path $FrontendDir "dist\index.html"
$CaddyExe = "D:\AI_project\caddy\caddy.exe"
$Caddyfile = Join-Path $RootDir "Caddyfile"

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

# 1. 确保后端(8080)已启动
if (-not (Get-ListeningPid -CheckPort 8080)) {
    Write-Host "[Medicine] 检测到后端未启动，正在自动启动后端(8080)..." -ForegroundColor Yellow
    & (Join-Path $RootDir "start-dev.ps1") -NoBrowser
}

# 2. 优先使用 Caddy + 生产压缩包(dist + gzip) 提速 10 倍，避免 Vite dev 几百个小请求在公网隧道排队卡顿
$TargetPort = $Port
if (-not $UseDevServer -and (Test-Path $CaddyExe) -and (Test-Path $Caddyfile)) {
    if (-not (Test-Path $DistIndex)) {
        Write-Host "[Medicine] 正在构建前端生产压缩包 (npm run build)..." -ForegroundColor Cyan
        Push-Location $FrontendDir
        try {
            npm run build
        } finally {
            Pop-Location
        }
    }
    if (-not (Get-ListeningPid -CheckPort 5174)) {
        Write-Host "[Medicine] 正在启动 Caddy 极速静态托管 + Gzip 压缩 (:5174 -> /api:8080)..." -ForegroundColor Cyan
        $caddyCmd = "title Medicine Caddy Fast Proxy (5174) && cd /d `"$RootDir`" && `"$CaddyExe`" run --config `"$Caddyfile`""
        Start-Process -FilePath "cmd.exe" -ArgumentList "/k", $caddyCmd -WorkingDirectory $RootDir | Out-Null
        for ($i = 0; $i -lt 20; $i++) {
            Start-Sleep -Milliseconds 300
            if (Get-ListeningPid -CheckPort 5174) { break }
        }
    }
    if (Get-ListeningPid -CheckPort 5174) {
        $TargetPort = 5174
        Write-Host "[Medicine] 已启用极速模式：Caddy Gzip 压缩静态托管 (端口 5174)" -ForegroundColor Green
    }
} elseif (-not (Get-ListeningPid -CheckPort $Port)) {
    Write-Host "[Medicine] 等待前端开发服务器($Port)就绪..." -ForegroundColor DarkGray
    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Milliseconds 500
        if (Get-ListeningPid -CheckPort $Port) { break }
    }
}

$cpolarExe = Find-CpolarExe
if ($Provider -eq "auto") {
    if ($cpolarExe) { $Provider = "cpolar" } else { $Provider = "cloudflare" }
}

if ($Provider -eq "cpolar") {
    if (-not $cpolarExe) {
        Write-Host "[提示] 未检测到 cpolar，请先到官网 https://www.cpolar.com 下载安装 Windows 版。" -ForegroundColor Red
        exit 1
    }
    Write-Host ""
    Write-Host "============================================================" -ForegroundColor Green
    Write-Host " 正在启动国内极速公网隧道 (cpolar cn_top) -> http://localhost:$TargetPort" -ForegroundColor Green
    Write-Host " 复制下方 Forwarding 里的 https://xxxx.cpolar.top 发给组员即可" -ForegroundColor White
    Write-Host " 小提示：关闭本机海外代理/TUN 可进一步降低延迟" -ForegroundColor Yellow
    Write-Host " 演示账号: admin / pharmacist / cashier (密码均 123456)" -ForegroundColor Gray
    Write-Host " 按 Ctrl+C 即可随时关闭公网访问" -ForegroundColor Gray
    Write-Host "============================================================" -ForegroundColor Green
    Write-Host ""
    & $cpolarExe http -region=cn_top $TargetPort
    exit $LASTEXITCODE
}

if ($Provider -eq "ssh") {
    $sshCmd = Get-Command ssh -ErrorAction SilentlyContinue
    if (-not $sshCmd) {
        Write-Host "[错误] 未找到 Windows 自带 ssh.exe。" -ForegroundColor Red
        exit 1
    }
    & $sshCmd.Source -o StrictHostKeyChecking=accept-new -o ServerAliveInterval=30 -R "80:localhost:$TargetPort" nokey@localhost.run
    exit $LASTEXITCODE
}

$cfCmd = Get-Command cloudflared -ErrorAction SilentlyContinue
$cfExe = if ($cfCmd) { $cfCmd.Source } else { "$env:ProgramFiles\cloudflared\cloudflared.exe" }
if (-not (Test-Path $cfExe)) {
    Write-Host "[错误] 未找到 cloudflared，也未安装 cpolar。" -ForegroundColor Red
    exit 1
}
& $cfExe tunnel --protocol http2 --url "http://localhost:$TargetPort"
