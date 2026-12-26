param(
    [Parameter(Mandatory)][string]$PyrionJar,
    [ValidateRange(1,9999)][int]$Start=62
)
$ErrorActionPreference = 'Stop'
Push-Location -LiteralPath "$PSScriptRoot/../.."
try {
    foreach ($variant in 'plain','sealed','sealed','plain') {
        $name = "millpyrion$Start"
        $Start++
        $logPath = Join-Path $PWD "build/renderlab/$name.log"
        if (Test-Path "build/renderlab/$name") {throw "Use a new scene number for $name"}
        $job = Start-ThreadJob -ArgumentList $logPath -ScriptBlock {
            param($logPath)
            $limit = [DateTime]::UtcNow.AddMinutes(3)
            while ([DateTime]::UtcNow -lt $limit) {
                if (Test-Path -LiteralPath $logPath) {
                    $hit = Select-String -LiteralPath $logPath -Pattern '^\[ART\] \w+ mod uptime=\d+ heap=\d+ pid=(\d+)' | Select-Object -First 1
                    if ($hit) {break}
                }
                Start-Sleep -Milliseconds 500
            }
            if (!$hit) {throw 'Client PID missing'}
            $clientId = [int]$hit.Matches[0].Groups[1].Value
            $process = Get-Process -Id $clientId -ErrorAction Stop
            $birth = $process.StartTime
            $file = [IO.Path]::ChangeExtension($logPath,'rss.csv')
            'ms,rss,peak' | Set-Content -LiteralPath $file -Encoding ascii
            while (!$process.HasExited) {
                $process.Refresh()
                $ms = [long]([DateTime]::Now-$birth).TotalMilliseconds
                "$ms,$($process.WorkingSet64),$($process.PeakWorkingSet64)" | Add-Content -LiteralPath $file -Encoding ascii
                Start-Sleep -Milliseconds 500
            }
        }
        try {
            & "$PSScriptRoot/run.ps1" -Scene $name -ArtTrial $variant -PyrionJar $PyrionJar
            Wait-Job -Job $job -Timeout 5 | Out-Null
            Receive-Job -Job $job -ErrorAction Stop
            if (!(Test-Path "build/renderlab/$name.rss.csv")) { throw 'Missing process samples' }
        } finally {
            Remove-Job -Job $job -Force
        }
    }
} finally { Pop-Location }
