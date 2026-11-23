param(
    [Parameter(Mandatory=$true)][ValidateSet('baseline','ordered','fixed')][string]$Mode,
    [switch]$Capture,
    [string]$Directory
)
$ErrorActionPreference = 'Stop'
$taskProject = Split-Path $PSScriptRoot -Parent
if (-not $Directory) { $Directory = [IO.File]::ReadAllText((Join-Path $taskProject 'build\wallet-deadlock-current.txt')).Trim() }
$taskRoot = (Resolve-Path -LiteralPath $Directory).Path
$taskStatus = Get-Content (Join-Path $taskRoot 'control.json') -Raw -Encoding UTF8 | ConvertFrom-Json
if ($taskStatus.phase -notin @('idle','complete')) { throw "Session is $($taskStatus.phase); finish the current run first" }
$taskRun = "$Mode-$([datetimeoffset]::Now.ToString('yyyyMMdd-HHmmss-fff'))"
$taskCommand = @{ id=$taskRun; action='run'; mode=$Mode; capture=$Capture.IsPresent }
[IO.File]::WriteAllText((Join-Path $taskRoot 'command.tmp'), ($taskCommand | ConvertTo-Json))
Move-Item -LiteralPath (Join-Path $taskRoot 'command.tmp') -Destination (Join-Path $taskRoot 'command.json') -Force
$taskDeadline = [datetime]::UtcNow.AddMinutes(15)
$taskLastPhase = ''
do {
    if ([datetime]::UtcNow -gt $taskDeadline) { throw 'Wallet run timed out' }
    Start-Sleep -Milliseconds 200
    $taskStatus = Get-Content (Join-Path $taskRoot 'control.json') -Raw -Encoding UTF8 | ConvertFrom-Json
    if ($taskStatus.id -ne $taskRun) { continue }
    if ($taskStatus.phase -ne $taskLastPhase) {
        $taskLastPhase = $taskStatus.phase
        Write-Host "$Mode : $taskLastPhase"
        switch ($taskLastPhase) {
            'shared-locks' { Write-Host 'Both transactions hold S locks. Inspect wallet data_locks, then advance-wallet-deadlock.ps1.' }
            'upgrade-wait' { Write-Host 'T1 is waiting for X while both hold S. Inspect, then advance-wallet-deadlock.ps1 to trigger the real deadlock.' }
            'ready' { Write-Host 'Fixed service calls are ready. Run advance-wallet-deadlock.ps1 to execute.' }
        }
    }
    if ($taskStatus.phase -eq 'error') { throw (Get-Content (Join-Path $taskRoot 'failure.json') -Raw -Encoding UTF8) }
} until ($taskStatus.id -eq $taskRun -and $taskStatus.phase -eq 'complete')
Get-Content (Join-Path $taskRoot "$taskRun\summary.json") -Raw -Encoding UTF8
Write-Host "Evidence saved: $taskRoot\$taskRun"
