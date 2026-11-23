$ErrorActionPreference = 'Stop'
$testProject = Split-Path $PSScriptRoot -Parent
$health = Invoke-WebRequest -Uri 'http://127.0.0.1:18082/health' -UseBasicParsing -TimeoutSec 3
if ($health.Content.Trim() -ne 'UP') { throw 'Start the wallet reproduction server first.' }
$previousServerTest = $env:MORAK_WALLET_SERVER_TEST
$env:MORAK_WALLET_SERVER_TEST = 'true'
Push-Location $testProject
$testConsoleEncoding = [Console]::OutputEncoding
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
try {
    & .\gradlew.bat walletSettlementServerTest --console=plain -I diagnostics/wallet-settlement-reproduction.init.gradle
} finally {
    Pop-Location
    [Console]::OutputEncoding = $testConsoleEncoding
    $env:MORAK_WALLET_SERVER_TEST = $previousServerTest
}
