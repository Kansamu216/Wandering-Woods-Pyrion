param(
    [Parameter(Mandatory)][ValidatePattern('^(direct|fly|force|native|plain|tide|scout|movie|duet|rig|gpu|gpudry|gpupair|gpufight|mill|millown|millcreate|millhall|milldry|millpair|milllive|millfallback|millpyrion|millboth|millxlive|millxpyrion|millxbase|millxwalk|millxref)[0-9]+$')][string]$Scene,
    [string]$Ffmpeg='',
    [string]$PackRoot='D:/Pyrion-Engine/build/p1-packs',
    [string]$PyrionJar='',
    [ValidateSet('Complementary','BSL','Photon','MakeUp')][string]$Shader='Complementary',
    [ValidateRange(1,120)][int]$Laps=1,
    [ValidateSet('plain','sealed')][string]$ArtTrial
)
$ErrorActionPreference='Stop'
Push-Location -LiteralPath "$PSScriptRoot/../.."
try {
    $withPyrion=$Scene -match '^mill(pyrion|both|xpyrion|xbase|xwalk)'
    $withCompat=$Scene -notmatch '^mill(fallback|pyrion|xpyrion|xbase|xwalk)'
    if ($withPyrion) {
        if ($PyrionJar -notmatch '^(?:[a-z]:[\\/]|[\\/]{2}).+\.jar$' -or !(Test-Path -LiteralPath $PyrionJar -PathType Leaf)) {
            throw "$Scene requires -PyrionJar with an absolute path to an existing .jar"
        }
    }
    if ($withCompat) {
        $compat=@(Get-ChildItem -LiteralPath "$PackRoot/optional" -File -Filter 'iris-flywheel-compat-*.jar')
        if ($compat.Count -ne 1) { throw "Expected one iris-flywheel-compat jar in $PackRoot/optional" }
    }
    $d="build/renderlab/$Scene"
    New-Item -ItemType Directory -Path $d | Out-Null
    @'
onboardAccessibility:false
pauseOnLostFocus:false
enableVsync:false
maxFps:260
tutorialStep:none
renderDistance:5
simulationDistance:5
guiScale:2
soundCategory_master:0.0
'@ | Set-Content "$d/options.txt" -Encoding Ascii
    Copy-Item -LiteralPath "$PackRoot/config","$PackRoot/shaderpacks" -Destination $d -Recurse
    if ($Scene -match '^millx(walk|ref)') {
        $Laps | Set-Content "$d/laps.txt" -Encoding Ascii
        if ($Shader -ne 'Complementary') {
            $zips=@(Get-ChildItem -LiteralPath "$PackRoot/extra" -Filter "$Shader*.zip" -File)
            if ($zips.Count -ne 1) { throw "Expected one $Shader zip in extra" }
            $zip=$zips[0].Name
            Copy-Item -LiteralPath $zips[0].FullName -Destination "$d/shaderpacks"
            (Get-Content "$d/config/iris.properties") -replace '^shaderPack=.*$',"shaderPack=$zip" | Set-Content "$d/config/iris.properties" -Encoding Ascii
            if($Shader -eq 'Photon') { 'BLOCK_ENTITY_SHADOWS=true' | Set-Content "$d/shaderpacks/$zip.txt" -Encoding Ascii }
        }
    }
    New-Item -ItemType Directory -Path "$d/mods" | Out-Null
    # Keep the four shader comparisons on the same Iris + Sodium baseline.
    $comparison=$Scene -match '^mill(live|fallback|pyrion|both|x)'
    Get-ChildItem -LiteralPath "$PackRoot/mods" | Where-Object {
        !$comparison -or $_.Name -match '^(iris|sodium)-neoforge-.*\.jar$'
    } | Copy-Item -Destination "$d/mods" -Recurse
    if ($withCompat) {
        Copy-Item -LiteralPath $compat[0].FullName -Destination "$d/mods"
    }
    if ($withPyrion) {
        $target=Join-Path "$d/mods" (Split-Path -Leaf $PyrionJar)
        if (Test-Path -LiteralPath $target) { throw "Backend jar name collision at $target" }
        Copy-Item -LiteralPath $PyrionJar -Destination $target
    }
    'earlyWindowControl = false' | Set-Content "$d/config/fml.toml" -Encoding Ascii
    'renderQuality = "ULTRA"' | Set-Content "$d/config/pyrion-client.toml" -Encoding Ascii
    if ($Scene -match '^force') {
        'golemRender = "INSTANCED"' | Add-Content "$d/config/pyrion-client.toml" -Encoding Ascii
    }
    if ($Scene -match '^(native|plain|gpudry|milldry)') {
        (Get-Content "$d/config/iris.properties") -replace '^enableShaders=true','enableShaders=false' | Set-Content "$d/config/iris.properties" -Encoding Ascii
    }
    $trialArgs = @()
    if ($ArtTrial) { $trialArgs += "-PartTrial=$ArtTrial" }
    & .\gradlew.bat --offline --no-configuration-cache -PtestWithCreate "-PrenderLab=$Scene" "-PlabFfmpeg=$Ffmpeg" @trialArgs runClient *> "build/renderlab/$Scene.log"
    if ($Scene -match '^duet' -and $LASTEXITCODE -eq 0 -and (Select-String -Path "$d.log" -Pattern 'COMBAT_READY' -Quiet)) { return }
    if ($LASTEXITCODE -ne 0 -or !(Test-Path -LiteralPath "$d/captures/DONE.txt")) {
        Get-Content "build/renderlab/$Scene.log" -Tail 12
        throw "Incomplete run $Scene"
    }
    Write-Output "Completed $d/captures"
} finally {
    Pop-Location
}
