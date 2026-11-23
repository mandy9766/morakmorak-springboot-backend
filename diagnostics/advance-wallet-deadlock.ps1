$ErrorActionPreference = 'Stop'
$taskProject = Split-Path $PSScriptRoot -Parent
$taskRoot = [IO.File]::ReadAllText((Join-Path $taskProject 'build\wallet-deadlock-current.txt')).Trim()
$taskStatus = Get-Content (Join-Path $taskRoot 'control.json') -Raw -Encoding UTF8 | ConvertFrom-Json
if ($taskStatus.id -notmatch '^[a-zA-Z0-9-]+$') { throw 'No valid active run' }
$taskSignal = switch ($taskStatus.phase) {
    'shared-locks' { 'advance-shared.signal' }
    'upgrade-wait' { 'advance-upgrade.signal' }
    'ready' { 'execute.signal' }
    default { throw "No paused step at phase $($taskStatus.phase)" }
}
[IO.File]::WriteAllText((Join-Path (Join-Path $taskRoot $taskStatus.id) $taskSignal), [datetimeoffset]::UtcNow.ToString('o'))
Write-Host "Advance requested from $($taskStatus.phase)."
