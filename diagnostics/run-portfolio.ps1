param(
    [ValidateSet('baseline', 'redis')][Parameter(Mandatory=$true)][string]$Mode,
    [ValidateSet('warmup', 'smoke', 'measure')][string]$Kind = 'measure',
    [string]$Directory,
    [switch]$PrepareOnly
)
$ErrorActionPreference = 'Stop'
$taskProject = Split-Path $PSScriptRoot -Parent
if (-not $Directory) { $Directory = [IO.File]::ReadAllText((Join-Path $taskProject 'build\portfolio-current.txt')).Trim() }
$taskRoot = (Resolve-Path -LiteralPath $Directory).Path
$taskK6 = Join-Path $taskProject 'build\tools\k6-v2.3.0-windows-amd64\k6.exe'
$taskState = Get-Content (Join-Path $taskRoot 'control.json') -Raw -Encoding UTF8 | ConvertFrom-Json
if ($taskState.phase -notin @('idle', 'complete', 'ready')) { throw "Server is $($taskState.phase); complete the current run or start a fresh session" }
if ($Kind -eq 'measure') {
    foreach ($taskWarmupMode in @('baseline', 'redis')) {
        if (-not (Test-Path (Join-Path $taskRoot "$taskWarmupMode-warmup-ok.json"))) { throw "Run $taskWarmupMode warmup first" }
    }
}
$taskVus = switch ($Kind) { warmup { 30 } smoke { 4 } measure { 200 } }
$taskSeconds = switch ($Kind) { warmup { 5 } smoke { 3 } measure { 60 } }
$taskRun = "$Mode-$Kind-$([datetimeoffset]::Now.ToString('yyyyMMdd-HHmmss-fff'))"
$taskRunDir = Join-Path $taskRoot $taskRun

function Send-PortfolioCommand([string]$Action, [string]$CommandId, [string]$ExpectedPhase) {
    $taskCommand = @{ id = $CommandId; action = $Action; mode = $Mode } | ConvertTo-Json
    [IO.File]::WriteAllText((Join-Path $taskRoot 'command.tmp'), $taskCommand)
    Move-Item -LiteralPath (Join-Path $taskRoot 'command.tmp') -Destination (Join-Path $taskRoot 'command.json') -Force
    $taskUntil = [datetime]::UtcNow.AddSeconds(90)
    do {
        Start-Sleep -Milliseconds 200
        $taskStatus = Get-Content (Join-Path $taskRoot 'control.json') -Raw -Encoding UTF8 | ConvertFrom-Json
        if ($taskStatus.phase -eq 'error') { throw (Get-Content (Join-Path $taskRoot 'failure.json') -Raw) }
        if ([datetime]::UtcNow -gt $taskUntil) { throw "Server acknowledgement timed out for $Action" }
    } until ($taskStatus.id -eq $CommandId -and $taskStatus.phase -eq $ExpectedPhase)
}

if ($taskState.phase -eq 'ready') {
    $taskRun = $taskState.id
    if ($taskRun -notmatch '^[a-zA-Z0-9-]+$') { throw 'Invalid prepared run id' }
    $taskRunDir = Join-Path $taskRoot $taskRun
    $taskPrepared = Get-Content (Join-Path $taskRunDir 'run.json') -Raw -Encoding UTF8 | ConvertFrom-Json
    if ($taskState.mode -ne $Mode -or $taskPrepared.mode -ne $Mode -or $taskPrepared.kind -ne $Kind -or $taskPrepared.status -ne 'prepared') { throw 'The prepared mode/kind differs from this command, or load has already started' }
    if ($taskPrepared.loadScriptSha256 -ne (Get-FileHash (Join-Path $taskProject 'k6\portfolio-bid-and-list.js')).Hash) { throw 'Load script changed after preparation' }
    $taskManifest = [ordered]@{}
    foreach ($taskProperty in $taskPrepared.psobject.Properties) { $taskManifest[$taskProperty.Name] = $taskProperty.Value }
} else {
    Send-PortfolioCommand 'prepare' $taskRun 'ready'
    $taskManifest = [ordered]@{
        run = $taskRun; mode = $Mode; kind = $Kind; measured = ($Kind -eq 'measure'); status = 'prepared'
        bidVus = $taskVus; readerVus = 2; durationSeconds = $taskSeconds; readerThinkTimeMs = 100
        poolMax = 10; initialChecksumsVerified = $true; preparedAt = [datetimeoffset]::UtcNow.ToString('o')
        loadScriptSha256 = (Get-FileHash (Join-Path $taskProject 'k6\portfolio-bid-and-list.js')).Hash
        k6 = (& $taskK6 version | Out-String).Trim()
    }
}
$taskManifest | ConvertTo-Json | Set-Content (Join-Path $taskRunDir 'run.json') -Encoding UTF8
if ($PrepareOnly) {
    Write-Host "PREPARED $Mode / $Kind : initial database restored, Redis gate set, Hikari max=10. Load NOT started."
    Write-Host "Run the same command without -PrepareOnly to start: $taskRunDir"
    return
}
$taskManifest['startedAt'] = [datetimeoffset]::UtcNow.ToString('o')
$taskManifest['status'] = 'running'
$taskManifest | ConvertTo-Json | Set-Content (Join-Path $taskRunDir 'run.json') -Encoding UTF8
Write-Host "START $Mode / $Kind : bids=$taskVus VU, lists=2 VU, ${taskSeconds}s"
& $taskK6 run --address '127.0.0.1:0' --no-usage-report --out "csv=$(Join-Path $taskRunDir 'metrics.csv')" -e "FIXTURE_PATH=$(Join-Path $taskRoot 'fixture.json')" -e "BID_VUS=$taskVus" -e 'READER_VUS=2' -e "DURATION=${taskSeconds}s" -e "SUMMARY_PATH=$(Join-Path $taskRunDir 'k6-summary.json')" (Join-Path $taskProject 'k6\portfolio-bid-and-list.js') 2>&1 | Tee-Object -FilePath (Join-Path $taskRunDir 'k6.log')
$taskExit = $LASTEXITCODE
$taskManifest['finishedAt'] = [datetimeoffset]::UtcNow.ToString('o')
$taskManifest['k6ExitCode'] = $taskExit
$taskManifest['status'] = 'finished'
$taskManifest | ConvertTo-Json | Set-Content (Join-Path $taskRunDir 'run.json') -Encoding UTF8
Send-PortfolioCommand 'complete' "$taskRun-complete" 'complete'
& node (Join-Path $PSScriptRoot 'summarize-portfolio.mjs') $taskRunDir
if ($LASTEXITCODE -ne 0) { throw 'Summary validation failed' }
if ($taskExit -ne 0) { throw "k6 failed with exit code $taskExit; artifacts retained at $taskRunDir" }
if ($Kind -eq 'warmup') { $taskManifest | ConvertTo-Json | Set-Content (Join-Path $taskRoot "$Mode-warmup-ok.json") -Encoding UTF8 }
Write-Host "COMPLETE: $taskRunDir"
