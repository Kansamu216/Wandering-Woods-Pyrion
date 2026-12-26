# Use from the developer tree only. All game directories live under build/review/p0.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateRange(1,9999999)][int]$Id,
    [ValidateRange(0,9999999)][int]$From = 0,
    [ValidateSet('none','probe','enter','return','death','arena-start','arena-win','arena-claim','arena-rematch')]
    [string]$Trip = 'none'
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
Push-Location $root
try {
    $name="p0-$Id"
    $base='build/review/p0'
    $target="$base/$name"
    if (Test-Path -LiteralPath $target) { throw 'Select a new test ID. Existing tests are never reused.' }
    if ($Trip -ne 'none' -and !$From) { throw 'A trip requires a completed test copy.' }
    if ($From) {
        $src="$base/p0-$From"
        if (!(Select-String -LiteralPath "$src.log" -Pattern '^P0_PASS ' -Quiet) -or
            !(Select-String -LiteralPath "$src.log" -Pattern '^BUILD SUCCESSFUL' -Quiet)) { throw 'Source run did not close successfully.' }
        $save="$src/saves/P0-Survival"
        if (!(Test-Path -LiteralPath "$save/level.dat" -PathType Leaf)) { throw 'Test save missing.' }
        foreach ($path in @($src, "$src/saves", $save, "$src/machine-pos.txt")) {
            if ((Get-Item -LiteralPath $path).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Unexpected link in source path.' }
        }
        if (Get-ChildItem -LiteralPath $save -Recurse -Force -Attributes ReparsePoint) { throw 'Unexpected linked file.' }
        New-Item -ItemType Directory -Path "$target/saves" | Out-Null
        Copy-Item -LiteralPath $save -Destination "$target/saves/P0-Survival" -Recurse
        Copy-Item -LiteralPath "$src/machine-pos.txt" -Destination $target
    } else {
        New-Item -ItemType Directory -Path $target | Out-Null
    }
    $log="$target.log"
    $restore=($From -ne 0).ToString().ToLowerInvariant()
    & .\gradlew.bat --offline --no-configuration-cache -I tools/playtest/client.init.gradle "-PplaytestId=$name" "-PrestorePlaytest=$restore" "-Ptrip=$Trip" build runClient *> $log
    $rc=$LASTEXITCODE
    Select-String -LiteralPath $log -Pattern '^P0_|^BUILD ' | ForEach-Object { $_.Line }
    if ($rc -or !(Select-String -LiteralPath $log -Pattern '^P0_PASS ' -Quiet) -or
        (Select-String -LiteralPath $log -Pattern '^P0_(FAIL|PROBE_FAILED)' -Quiet)) { throw "Client check failed. See $log" }
    if ($Trip -eq 'probe' -and !(Select-String -LiteralPath $log -Pattern '^P0_UNLOAD ' -Quiet)) { throw 'Missing shutdown probe' }
} finally { Pop-Location }
