$ErrorActionPreference = 'Stop'
$taskToolDir = Join-Path (Split-Path $PSScriptRoot -Parent) 'build\tools'
New-Item -ItemType Directory -Path $taskToolDir -Force | Out-Null
$taskRelease = 'https://github.com/grafana/k6/releases/download/v2.3.0'
Invoke-WebRequest "$taskRelease/k6-v2.3.0-windows-amd64.zip" -OutFile (Join-Path $taskToolDir 'k6.zip')
Invoke-WebRequest "$taskRelease/k6-v2.3.0-checksums.txt" -OutFile (Join-Path $taskToolDir 'k6-checksums.txt')
$taskExpected = ((Get-Content (Join-Path $taskToolDir 'k6-checksums.txt') | Where-Object { $_ -match '\s+k6-v2\.3\.0-windows-amd64\.zip$' }) -split '\s+')[0]
if (-not $taskExpected -or (Get-FileHash (Join-Path $taskToolDir 'k6.zip') -Algorithm SHA256).Hash -ne $taskExpected) { throw 'k6 checksum mismatch' }
Expand-Archive -LiteralPath (Join-Path $taskToolDir 'k6.zip') -DestinationPath $taskToolDir -Force
& (Join-Path $taskToolDir 'k6-v2.3.0-windows-amd64\k6.exe') version
