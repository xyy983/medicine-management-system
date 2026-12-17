param(
    [int]$Port = 5173,
    [ValidateSet("ssh", "cloudflare")]
    [string]$Provider = "ssh"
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
    Write-Host "[Medicine] 等待前端服务($Port)就绪..." -ForegroundColor DarkGray
    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Milliseconds 500
        if (Get-ListeningPid -CheckPort $Port) { break }
    }
}

Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host " 正在创建免费公网 HTTPS 演示隧道 -> http://localhost:$Port" -ForegroundColor Green
Write-Host " 稍后下方出现 https://xxxx.lhr.life 链接或二维码后：" -ForegroundColor White
Write-Host " 直接复制链接发给组员，手机/电脑浏览器均可打开！（保持此窗口不关）" -ForegroundColor White
Write-Host " 演示账号: admin / pharmacist / cashier (密码均 123456)" -ForegroundColor Gray
Write-Host " 按 Ctrl+C 即可随时关闭公网访问" -ForegroundColor Gray
Write-Host "============================================================" -ForegroundColor Green
Write-Host ""

if ($Provider -eq "ssh") {
    $sshCmd = Get-Command ssh -ErrorAction SilentlyContinue
    if (-not $sshCmd) {
        Write-Host "[错误] 未找到 Windows 自带 ssh.exe，可改用: .\share-public.ps1 -Provider cloudflare" -ForegroundColor Red
        exit 1
    }
    # 通过 localhost.run 免费 SSH 隧道映射公网 HTTPS（免注册、不依赖 HTTP 代理、自动输出访问链接与二维码）
    & $sshCmd.Source -o StrictHostKeyChecking=accept-new -o ServerAliveInterval=30 -R "80:localhost:$Port" nokey@localhost.run
    exit $LASTEXITCODE
}

# 备选：Cloudflare Quick Tunnel（自动适配本机系统代理 + HTTP2）
$cfCmd = Get-Command cloudflared -ErrorAction SilentlyContinue
$cfExe = if ($cfCmd) { $cfCmd.Source } else { "$env:ProgramFiles\cloudflared\cloudflared.exe" }
if (-not (Test-Path $cfExe)) {
    Write-Host "[错误] 未找到 cloudflared，请先安装或使用默认 SSH 模式。" -ForegroundColor Red
    exit 1
}

try {
    $ieProxy = Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Internet Settings' -ErrorAction SilentlyContinue
    if ($ieProxy -and $ieProxy.ProxyEnable -eq 1 -and $ieProxy.ProxyServer) {
        $proxyAddr = $ieProxy.ProxyServer.Trim()
        if ($proxyAddr -notmatch '^https?://') { $proxyAddr = "http://$proxyAddr" }
        $env:HTTPS_PROXY = $proxyAddr
        $env:HTTP_PROXY = $proxyAddr
        $env:NO_PROXY = "localhost,127.0.0.1"
        Write-Host "[Medicine] 已自动适配本机系统代理: $proxyAddr" -ForegroundColor Cyan
    }
} catch {}

& $cfExe tunnel --protocol http2 --url "http://localhost:$Port"
