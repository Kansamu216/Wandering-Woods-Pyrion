param([Parameter(Mandatory=$true)][string]$OutputRoot)
$ErrorActionPreference='Stop'
$root=Join-Path $PSScriptRoot '../../build/review/audio'
New-Item -Path $root -ItemType Directory -Force | Out-Null
foreach ($entry in @(@('daily','日常音效第二版'),@('field','五区探索第三版'))) {
    $file=Get-ChildItem -LiteralPath (Join-Path $OutputRoot $entry[1]) -Filter '*.zip' -File
    if (@($file).Count -ne 1) { throw "Expected a single $($entry[0]) deliverable" }
    $target=Join-Path $root $entry[0]
    [IO.Compression.ZipFile]::ExtractToDirectory($file.FullName,$target,$true)
    Get-FileHash -LiteralPath $file.FullName | Format-List
}
