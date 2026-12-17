param(
    [Parameter(Position = 0)]
    [ValidateSet("start", "stop", "restart")]
    [string]$Action = "start",

    [string]$DbPassword = "",

    [switch]$NoBrowser
)

$ErrorActionPreference = "Stop"
$RootDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$BackendDir = Join-Path $RootDir "backend"
$FrontendDir = Join-Path $RootDir "frontend"

function Get-ListeningPid {
    param([int]$Port)
    $conn = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($conn) { return [int]$conn.OwningProcess }
    return $null
}

function Stop-DevServices {
    Write-Host "[Medicine] 正在停止开发服务..." -ForegroundColor Yellow
    $stoppedAny = $false
    foreach ($item in @(
        @{ Name = "后端 (8080)"; Port = 8080 },
        @{ Name = "前端开发服 (5173)"; Port = 5173 },
        @{ Name = "Caddy 极速静态服 (5174)"; Port = 5174 }
    )) {
        $procId = Get-ListeningPid -Port $item.Port
        if ($procId) {
            try {
                Stop-Process -Id $procId -Force -ErrorAction Stop
                Write-Host "  已停止 $($item.Name)，PID=$procId" -ForegroundColor Green
                $stoppedAny = $true
            } catch {
                Write-Host "  停止 $($item.Name) (PID=$procId) 失败: $($_.Exception.Message)" -ForegroundColor Red
            }
        } else {
            Write-Host "  $($item.Name) 未在运行" -ForegroundColor DarkGray
        }
    }
    if (-not $stoppedAny) {
        Write-Host "[Medicine] 没有需要停止的服务。" -ForegroundColor Cyan
    }
}

function Assert-CommandExists {
    param([string]$CmdName, [string]$Hint)
    if (-not (Get-Command $CmdName -ErrorAction SilentlyContinue)) {
        Write-Host "[错误] 未找到命令 '$CmdName'，请先安装并配置环境变量。$Hint" -ForegroundColor Red
        exit 1
    }
}

if ($Action -eq "stop") {
    Stop-DevServices
    exit 0
}

if ($Action -eq "restart") {
    Stop-DevServices
    Start-Sleep -Seconds 1
}

Assert-CommandExists "mvn" "(Maven)"
Assert-CommandExists "npm" "(Node.js)"

if (-not (Test-Path (Join-Path $FrontendDir "node_modules"))) {
    Write-Host "[Medicine] 首次运行，正在安装前端依赖 (npm install)..." -ForegroundColor Cyan
    Push-Location $FrontendDir
    try {
        npm install
        if ($LASTEXITCODE -ne 0) {
            Write-Host "[错误] 前端依赖安装失败。" -ForegroundColor Red
            exit 1
        }
    } finally {
        Pop-Location
    }
}

$backendPid = Get-ListeningPid -Port 8080
if ($backendPid) {
    Write-Host "[Medicine] 后端端口 8080 已被占用 (PID=$backendPid)，跳过重复启动后端。" -ForegroundColor Yellow
} else {
    Write-Host "[Medicine] 正在新窗口启动后端服务 (Spring Boot :8080)..." -ForegroundColor Cyan
    $backendCmd = "title Medicine Backend (8080) && cd /d `"$BackendDir`""
    if ($DbPassword) {
        $backendCmd = "set `"DB_PASSWORD=$DbPassword`" && $backendCmd"
    }
    $backendCmd = "$backendCmd && mvn spring-boot:run"
    Start-Process -FilePath "cmd.exe" -ArgumentList "/k", $backendCmd -WorkingDirectory $BackendDir | Out-Null
}

$frontendPid = Get-ListeningPid -Port 5173
if ($frontendPid) {
    Write-Host "[Medicine] 前端端口 5173 已被占用 (PID=$frontendPid)，跳过重复启动前端。" -ForegroundColor Yellow
} else {
    Write-Host "[Medicine] 正在新窗口启动前端服务 (Vite :5173)..." -ForegroundColor Cyan
    $frontendCmd = "title Medicine Frontend (5173) && cd /d `"$FrontendDir`" && npm run dev"
    Start-Process -FilePath "cmd.exe" -ArgumentList "/k", $frontendCmd -WorkingDirectory $FrontendDir | Out-Null
}

Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host " 医药管理系统前后端已启动" -ForegroundColor Green
Write-Host " 前端地址: http://localhost:5173" -ForegroundColor White
Write-Host " 后端地址: http://localhost:8080" -ForegroundColor White
Write-Host " 演示账号: admin / pharmacist / cashier (默认密码 123456)" -ForegroundColor Gray
Write-Host " 一键停止: .\start-dev.bat stop" -ForegroundColor Gray
Write-Host "============================================================" -ForegroundColor Green

if (-not $NoBrowser) {
    Write-Host "[Medicine] 等待前端开发服务器就绪..." -ForegroundColor DarkGray
    for ($i = 0; $i -lt 20; $i++) {
        Start-Sleep -Milliseconds 500
        if (Get-ListeningPid -Port 5173) {
            Start-Process "http://localhost:5173"
            break
        }
    }
}
