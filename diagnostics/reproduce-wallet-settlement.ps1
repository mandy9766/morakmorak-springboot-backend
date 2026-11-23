$ErrorActionPreference = 'Stop'
$reproductionProject = Split-Path $PSScriptRoot -Parent
$reproductionOutput = Join-Path $reproductionProject ('build\wallet-settlement-reproduction-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Path $reproductionOutput -Force | Out-Null
[IO.File]::WriteAllText((Join-Path $reproductionProject 'build\wallet-settlement-reproduction-current.txt'), $reproductionOutput)
$previousEnabled = $env:MORAK_WALLET_DEADLOCK_REPRODUCE
$previousOutput = $env:WALLET_DEADLOCK_REPRODUCTION_OUTPUT
$env:MORAK_WALLET_DEADLOCK_REPRODUCE = 'true'
$env:WALLET_DEADLOCK_REPRODUCTION_OUTPUT = $reproductionOutput
Write-Host 'Reconstructed legacy settlement. The success assertion is expected to FAIL on a real MySQL deadlock.'
Write-Host "Evidence: $reproductionOutput"
Push-Location $reproductionProject
try {
    & .\gradlew.bat walletSettlementReproduction --console=plain -I diagnostics/wallet-settlement-reproduction.init.gradle |
        Tee-Object -FilePath (Join-Path $reproductionOutput 'test-console.log')
    # Preserve Gradle's failure output. A 1213/40001 in mysql-error.txt confirms the intended reproduction.
} finally {
    Pop-Location
    $env:MORAK_WALLET_DEADLOCK_REPRODUCE = $previousEnabled
    $env:WALLET_DEADLOCK_REPRODUCTION_OUTPUT = $previousOutput
}
