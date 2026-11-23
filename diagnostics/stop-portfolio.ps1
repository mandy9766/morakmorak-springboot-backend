param([string]$Directory)
$ErrorActionPreference = 'Stop'
$taskProject = Split-Path $PSScriptRoot -Parent
if (-not $Directory) { $Directory = [IO.File]::ReadAllText((Join-Path $taskProject 'build\portfolio-current.txt')).Trim() }
$taskRoot = (Resolve-Path -LiteralPath $Directory).Path
$taskControl = Get-Content (Join-Path $taskRoot 'control.json') -Raw -Encoding UTF8 | ConvertFrom-Json
if ($taskControl.phase -notin @('idle', 'complete', 'finished')) { throw 'Wait for the current load run to finish before stopping' }
[IO.File]::WriteAllText((Join-Path $taskRoot 'command.tmp'), (@{ id = 'finish-' + [guid]::NewGuid().ToString('N'); action = 'finish' } | ConvertTo-Json))
Move-Item -LiteralPath (Join-Path $taskRoot 'command.tmp') -Destination (Join-Path $taskRoot 'command.json') -Force
$taskProcesses = Get-Content (Join-Path $taskRoot 'processes.json') -Raw -Encoding UTF8 | ConvertFrom-Json
$taskFrontend = Get-CimInstance Win32_Process -Filter "ProcessId=$($taskProcesses.frontendPid)"
if ($taskFrontend -and $taskFrontend.CommandLine.Contains((Join-Path $taskRoot 'vite.config.mjs'))) { Stop-Process -Id $taskProcesses.frontendPid }
Write-Host 'Finish requested. The test server will close its own MySQL/Redis containers.'
