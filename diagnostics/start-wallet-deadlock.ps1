param([switch]$VerifyOnly, [ValidateRange(1,20)][int]$Repeats = 3)
$ErrorActionPreference = 'Stop'
$taskProject = Split-Path $PSScriptRoot -Parent
if (Get-NetTCPConnection -State Listen -LocalPort 13308 -ErrorAction SilentlyContinue) { throw 'MySQL port 13308 is already occupied; finish the previous wallet session first' }
$taskOutput = Join-Path $taskProject ('build\wallet-deadlock-' + [datetimeoffset]::Now.ToString('yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Path $taskOutput -Force | Out-Null
[IO.File]::WriteAllText((Join-Path $taskProject 'build\wallet-deadlock-current.txt'), $taskOutput)
$env:MORAK_WALLET_DEADLOCK_CAPTURE = 'true'
$env:WALLET_DEADLOCK_OUTPUT = $taskOutput
$env:WALLET_DEADLOCK_VERIFY_ONLY = $VerifyOnly.IsPresent.ToString().ToLowerInvariant()
$env:WALLET_DEADLOCK_REPEATS = "$Repeats"
Write-Host "MySQL: 127.0.0.1:13308 / morak / root / diagnostic"
Write-Host "Evidence: $taskOutput"
Write-Host 'This terminal shows the real test output and native MySQL exceptions.'
Push-Location $taskProject
try {
    & .\gradlew.bat walletDeadlockCapture --console=plain -I diagnostics/wallet-deadlock-test.init.gradle |
        Tee-Object -FilePath (Join-Path $taskOutput 'test.log')
    if ($LASTEXITCODE -ne 0) { throw "Wallet diagnostic failed with exit code $LASTEXITCODE; see $taskOutput" }
} finally { Pop-Location }
