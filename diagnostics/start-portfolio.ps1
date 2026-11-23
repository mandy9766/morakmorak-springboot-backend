param([int]$FrontendPort = 15174, [switch]$SkipWarmup, [switch]$Console, [string]$AttachDirectory, [int]$ServerLauncherPid)
$ErrorActionPreference = 'Stop'
$taskProject = Split-Path $PSScriptRoot -Parent
$taskK6 = Join-Path $taskProject 'build\tools\k6-v2.3.0-windows-amd64\k6.exe'
if (-not (Test-Path -LiteralPath $taskK6)) { throw "Portable k6 missing: run diagnostics/install-portfolio-k6.ps1 first" }
if (Get-NetTCPConnection -State Listen -LocalPort $FrontendPort -ErrorAction SilentlyContinue) { throw "Frontend port $FrontendPort is occupied" }
if ($AttachDirectory) {
    $taskOutput = (Resolve-Path -LiteralPath $AttachDirectory).Path
    $taskServer = Get-Process -Id $ServerLauncherPid
} else {
    $taskOutput = Join-Path $taskProject ('build\portfolio-' + [datetimeoffset]::Now.ToString('yyyyMMdd-HHmmss'))
    New-Item -ItemType Directory -Path $taskOutput -Force | Out-Null
    [IO.File]::WriteAllText((Join-Path $taskProject 'build\portfolio-current.txt'), $taskOutput)
    $env:NANUM_PORTFOLIO_CAPTURE = 'true'
    $env:PORTFOLIO_OUTPUT = $taskOutput
    if ($Console) {
        $taskHelperArguments = @('-NoProfile', '-File', ('"' + $PSCommandPath + '"'), '-AttachDirectory', ('"' + $taskOutput + '"'), '-ServerLauncherPid', "$PID", '-FrontendPort', "$FrontendPort")
        if ($SkipWarmup) { $taskHelperArguments += '-SkipWarmup' }
        $taskHelper = Start-Process -FilePath (Get-Process -Id $PID).Path -ArgumentList $taskHelperArguments -WorkingDirectory $taskProject -WindowStyle Hidden -RedirectStandardOutput (Join-Path $taskOutput 'startup.log') -RedirectStandardError (Join-Path $taskOutput 'startup-error.log') -PassThru
        Write-Host "Capture server runs in THIS terminal. Frontend: http://127.0.0.1:$FrontendPort"
        Write-Host "Frontend setup and warmup progress: $taskOutput\startup.log"
        Push-Location $taskProject
        try {
            & .\gradlew.bat test --tests '*AuctionPortfolioCaptureTest' --console=plain --rerun-tasks -I diagnostics/portfolio-test.init.gradle |
                Tee-Object -FilePath (Join-Path $taskOutput 'server.log')
            if ($LASTEXITCODE -ne 0) { throw "Capture server exited with code $LASTEXITCODE" }
        } finally { Pop-Location }
        return
    }
    $taskServer = Start-Process -FilePath $env:ComSpec -ArgumentList '/d /c gradlew.bat test --tests "*AuctionPortfolioCaptureTest" --console=plain --rerun-tasks -I diagnostics/portfolio-test.init.gradle' -WorkingDirectory $taskProject -WindowStyle Hidden -RedirectStandardOutput (Join-Path $taskOutput 'server.log') -RedirectStandardError (Join-Path $taskOutput 'server-error.log') -PassThru
}
$taskDeadline = [datetime]::UtcNow.AddMinutes(4)
Write-Host "Preparing isolated server. Logs: $taskOutput\server.log"
while (-not (Test-Path -LiteralPath (Join-Path $taskOutput 'control.json'))) {
    if ($taskServer.HasExited) { Get-Content (Join-Path $taskOutput 'server.log') -Tail 50; throw 'Capture server exited' }
    if ([datetime]::UtcNow -gt $taskDeadline) { throw "Startup timed out; inspect $taskOutput\server.log" }
    Start-Sleep -Milliseconds 500
}
$taskEnvironment = Get-Content (Join-Path $taskOutput 'environment.json') -Raw -Encoding UTF8 | ConvertFrom-Json
$taskOutputJs = $taskOutput.Replace('\', '/')
$taskConfig = @"
import base from '../../frontend/app/vite.config.ts';
import renderProbe from '../../diagnostics/render-probe.vite.mjs';
const proxy = { target: '$($taskEnvironment.baseUrl)', headers: { origin: 'http://localhost:5173' } };
export default {
  ...base,
  plugins: [...base.plugins, renderProbe({ outputDirectory: '$taskOutputJs' })],
  server: { ...base.server, host: '127.0.0.1', port: $FrontendPort, strictPort: true,
    proxy: { '/api': {...proxy}, '/static': {...proxy}, '/ws-stomp': {...proxy, ws: true} } }
};
"@
[IO.File]::WriteAllText((Join-Path $taskOutput 'vite.config.mjs'), $taskConfig)
$taskFrontend = Start-Process -FilePath (Get-Command node.exe).Source -ArgumentList @('node_modules/vite/bin/vite.js', '--config', ('"' + (Join-Path $taskOutput 'vite.config.mjs') + '"')) -WorkingDirectory (Join-Path $taskProject 'frontend\app') -WindowStyle Hidden -RedirectStandardOutput (Join-Path $taskOutput 'frontend.log') -RedirectStandardError (Join-Path $taskOutput 'frontend-error.log') -PassThru
[pscustomobject]@{ serverLauncherPid = $taskServer.Id; frontendPid = $taskFrontend.Id; frontendUrl = "http://127.0.0.1:$FrontendPort" } | ConvertTo-Json | Set-Content (Join-Path $taskOutput 'processes.json') -Encoding UTF8
if (-not $SkipWarmup) {
    & (Join-Path $PSScriptRoot 'run-portfolio.ps1') -Directory $taskOutput -Mode baseline -Kind warmup
    & (Join-Path $PSScriptRoot 'run-portfolio.ps1') -Directory $taskOutput -Mode redis -Kind warmup
}
Write-Host "READY: http://127.0.0.1:$FrontendPort"
Write-Host "Output: $taskOutput"
Write-Host 'DBeaver connection:'
Get-Content (Join-Path $taskOutput 'dbeaver-connection.json')
Write-Host 'No 200-VU/60-second measurement has been started.'
