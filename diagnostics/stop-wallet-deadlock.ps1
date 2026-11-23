$ErrorActionPreference = 'Stop'
$taskProject = Split-Path $PSScriptRoot -Parent
$taskRoot = [IO.File]::ReadAllText((Join-Path $taskProject 'build\wallet-deadlock-current.txt')).Trim()
$taskStatus = Get-Content (Join-Path $taskRoot 'control.json') -Raw -Encoding UTF8 | ConvertFrom-Json
if ($taskStatus.phase -notin @('idle','complete','finished')) { throw 'Advance and finish the active run before stopping the session' }
[IO.File]::WriteAllText((Join-Path $taskRoot 'command.tmp'), (@{ id='finish-' + [guid]::NewGuid().ToString('N'); action='finish' } | ConvertTo-Json))
Move-Item -LiteralPath (Join-Path $taskRoot 'command.tmp') -Destination (Join-Path $taskRoot 'command.json') -Force
Write-Host 'Finish requested; the test will close its own MySQL container.'
