param([Parameter(Mandatory=$true)][string]$Directory,[Parameter(Mandatory=$true)][string]$Stage,[int]$Rounds=5,[int]$FrontendPort=15173)
$ErrorActionPreference='Stop'
$taskRoot=(Resolve-Path -LiteralPath $Directory).Path
$taskEnvironment=Get-Content -LiteralPath (Join-Path $taskRoot 'environment.json') -Raw -Encoding UTF8 | ConvertFrom-Json
$taskFile=Join-Path $taskRoot 'http-timing.jsonl'
$taskTargets=@(
    @{name='frontend-document';url="http://127.0.0.1:$FrontendPort/"},
    @{name='frontend-proxy-api';url="http://127.0.0.1:$FrontendPort/api/posts?page=0&size=10&sort=LATEST"},
    @{name='direct-backend-api';url="$($taskEnvironment.baseUrl)/api/posts?page=0&size=10&sort=LATEST"}
)
for ($taskRound=1;$taskRound -le $Rounds;$taskRound++) {
    foreach ($taskTarget in $taskTargets) {
        $taskAt=[datetimeoffset]::UtcNow.ToString('o')
        $taskMetrics=curl.exe --silent --show-error --output NUL --max-time 45 --write-out '%{json}' $taskTarget.url | ConvertFrom-Json
        [pscustomobject]@{at=$taskAt;stage=$Stage;round=$taskRound;target=$taskTarget.name;metrics=$taskMetrics} | ConvertTo-Json -Depth 8 -Compress | Add-Content -LiteralPath $taskFile -Encoding UTF8
        [pscustomobject]@{stage=$Stage;target=$taskTarget.name;status=$taskMetrics.http_code;connectMs=1000*$taskMetrics.time_connect;ttfbMs=1000*$taskMetrics.time_starttransfer;totalMs=1000*$taskMetrics.time_total} | ConvertTo-Json -Compress
    }
    Start-Sleep -Milliseconds 300
}
