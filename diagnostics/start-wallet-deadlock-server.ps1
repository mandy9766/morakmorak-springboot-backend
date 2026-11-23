$ErrorActionPreference = 'Stop'
$serverProject = Split-Path $PSScriptRoot -Parent
if (Get-NetTCPConnection -State Listen -LocalPort 18082 -ErrorAction SilentlyContinue) {
    throw 'Port 18082 is already in use. Stop the previous reproduction server first.'
}
# Gradle 서버 실행과 테스트 실행의 작업 잠금이 겹치지 않도록 별도 캐시를 사용한다.
Push-Location $serverProject
$serverConsoleEncoding = [Console]::OutputEncoding
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
try {
    & .\gradlew.bat walletDeadlockServer --console=plain --project-cache-dir .gradle/wallet-server -I diagnostics/wallet-settlement-reproduction.init.gradle
} finally { [Console]::OutputEncoding = $serverConsoleEncoding; Pop-Location }
