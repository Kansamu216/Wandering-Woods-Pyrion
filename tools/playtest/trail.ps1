# Only creates isolated worlds. Run from the development tree with a new numeric ID.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateRange(1,9999999)][int]$Id,
    [string]$CombatJar,
    [switch]$Standalone,
    [ValidateSet('steel','driven','reinforced')][string]$Gear = 'steel',
    [ValidateSet('read','orbit','brace')][string]$Pattern = 'read',
    [switch]$MissFirstCircuit,
    [ValidateRange(0,60)][int]$EelReaction = 0
)
$ErrorActionPreference = 'Stop'
if ($Standalone -and $CombatJar) { throw 'Choose either the joint or standalone test.' }
if (!$Standalone) {
    if (!$CombatJar) { $CombatJar = Join-Path $PSScriptRoot '../../../Pyrion-Combat/build/libs/pyrion-combat-0.1.0-alpha.8.jar' }
    $CombatJar = (Resolve-Path -LiteralPath $CombatJar).Path
}
Push-Location (Join-Path $PSScriptRoot '../..')
try {
    $base = 'build/review/p0'
    New-Item -ItemType Directory -Force -Path $base | Out-Null
    $name = "p0-$Id"
    $log = "$base/$name.log"
    if ((Test-Path -LiteralPath "$base/$name") -or (Test-Path -LiteralPath $log)) { throw 'Use a new ID.' }
    $params = @('--offline','--no-configuration-cache','-I','tools/playtest/client.init.gradle',"-PplaytestId=$name",'-Ptrip=trail')
    $params += @("-PtrailGear=$($Gear.ToLowerInvariant())", "-PeelReaction=$EelReaction")
    $params += "-PtrailPattern=$($Pattern.ToLowerInvariant())"
    if ($MissFirstCircuit) { $params += '-PmissFirstCircuit=true' }
    if ($CombatJar) { $params += "-PcombatJar=$CombatJar" }
    & .\gradlew.bat @params build runClient *> $log
    $result = $LASTEXITCODE
    $records = @(Select-String -LiteralPath $log -Pattern '^TRAIL |^BUILD ' | ForEach-Object { $_.Line })
    $records -match '^TRAIL (EMPTY|COMBAT|RENEW|WIN |LOOT|return:|FAIL|PASS)|^BUILD '
    if ($result -or ($records -match '^TRAIL FAIL')) { throw "Client failed. See $log" }
    foreach ($marker in @('^TRAIL EMPTY','^TRAIL LOOT 4','^TRAIL return: conch','^TRAIL PASS','^BUILD SUCCESSFUL')) {
        if (!($records -match $marker)) { throw "Incomplete run, missing $marker. See $log" }
    }
    if ($Gear -ne 'steel') {
        if (@($records -match "^TRAIL LOADOUT trial=[0-4] gear=$Gear after=true ").Count -ne 5) {
            throw "Missing loadout checks. See $log"
        }
        foreach ($boss in @('STAG','FORGE','MARLIN','GUARD','EEL')) {
            if (!($records -match "^TRAIL BLADE boss=$boss gear=$Gear ")) { throw "Missing $boss weapon check. See $log" }
        }
    }
    if (!($records -match '^TRAIL RESTORED ')) { throw "Missing reload. See $log" }
    foreach ($boss in @('STAG','FORGE','MARLIN','GUARD','EEL')) {
        if (!($records -match "^TRAIL WIN ${boss}_WIN ")) { throw "Missing victory over $boss. See $log" }
    }
    if ($CombatJar -and !($records -match '^TRAIL COMBAT .*flags=15 ')) { throw "Missing combat handshake. See $log" }
} finally { Pop-Location }
