param([Parameter(Mandatory=$true)][string]$Directory)
$ErrorActionPreference='Stop'
$taskRoot=(Resolve-Path -LiteralPath $Directory).Path
$taskEnvironment=Get-Content -LiteralPath (Join-Path $taskRoot 'environment.json') -Raw -Encoding UTF8 | ConvertFrom-Json
$taskFile=Join-Path $taskRoot 'windows-process.csv'
'at,phase,workingSetBytes,privateMemoryBytes,cpuSeconds,osThreadCount' | Set-Content -LiteralPath $taskFile -Encoding UTF8
$taskDeadline=[datetime]::UtcNow.AddMinutes(15)
while ([datetime]::UtcNow -lt $taskDeadline) {
    $taskProcess=Get-Process -Id $taskEnvironment.serverPid -ErrorAction SilentlyContinue
    if (-not $taskProcess) { break }
    try { $taskControl=Get-Content -LiteralPath (Join-Path $taskRoot 'control.json') -Raw -Encoding UTF8 | ConvertFrom-Json } catch { continue }
    $taskAt=[datetimeoffset]::UtcNow.ToString('o')
    '{0},{1},{2},{3},{4},{5}' -f $taskAt,$taskControl.phase,$taskProcess.WorkingSet64,$taskProcess.PrivateMemorySize64,$taskProcess.CPU,$taskProcess.Threads.Count | Add-Content -LiteralPath $taskFile -Encoding UTF8
    $taskStats=@(docker stats --no-stream --format '{{json .}}' $taskEnvironment.mysqlContainerId $taskEnvironment.redisContainerId | ForEach-Object { $_ | ConvertFrom-Json })
    [pscustomobject]@{at=$taskAt;phase=$taskControl.phase;containers=$taskStats} | ConvertTo-Json -Compress -Depth 5 | Add-Content -LiteralPath (Join-Path $taskRoot 'docker-stats.jsonl') -Encoding UTF8
    if (Test-Path -LiteralPath (Join-Path $taskRoot 'finish.signal')) { break }
    Start-Sleep -Milliseconds 500
}
