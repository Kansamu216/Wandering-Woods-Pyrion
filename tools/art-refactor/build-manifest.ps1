param(
    [string]$ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path,
    [string]$Output = 'docs/art/ART_MODEL_MANIFEST.json'
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$assets = Join-Path $ProjectRoot 'src/main/resources/assets/pyrion'
$javaRoot = Join-Path $ProjectRoot 'src/main/java/dev/kansamu/pyrion'

function Get-PngInfo([System.IO.FileInfo]$file) {
    $bitmap = [System.Drawing.Bitmap]::new($file.FullName)
    $width = $bitmap.Width
    $height = $bitmap.Height
    $opaque = 0; $transparent = 0; $semi = 0
    for ($y = 0; $y -lt $bitmap.Height; $y++) {
        for ($x = 0; $x -lt $bitmap.Width; $x++) {
            $alpha = $bitmap.GetPixel($x,$y).A
            if ($alpha -eq 0) { $transparent++ }
            elseif ($alpha -eq 255) { $opaque++ }
            else { $semi++ }
        }
    }
    $bitmap.Dispose()
    [pscustomobject]@{
        path = $file.FullName.Substring($ProjectRoot.Length + 1).Replace('\','/')
        width = $width
        height = $height
        opaque = $opaque
        semi = $semi
        transparent = $transparent
    }
}

$modelFiles = Get-ChildItem (Join-Path $assets 'models') -Recurse -File -Filter *.json |
    ForEach-Object {
        [pscustomobject]@{
            path = $_.FullName.Substring($ProjectRoot.Length + 1).Replace('\','/')
            family = if ($_.FullName -match 'models[\\/]block') { 'block' } else { 'item' }
            name = $_.BaseName
        }
    }

$textureFiles = Get-ChildItem (Join-Path $assets 'textures') -Recurse -File -Filter *.png |
    ForEach-Object {
        $info = Get-PngInfo $_
        $relative = $info.path
        $parts = $relative -split '/'
        $familyIndex = [Array]::IndexOf($parts, 'textures') + 1
        $family = if ($familyIndex -ge 0 -and $familyIndex -lt $parts.Length) { $parts[$familyIndex] } else { 'unknown' }
        $info | Add-Member -NotePropertyName family -NotePropertyValue $family
        $info
    }

$javaFiles = Get-ChildItem $javaRoot -File -Filter *.java |
    Where-Object { $_.Name -match 'Model|Renderer|Render|Visual|Armor|Workshop|Assembly|Drive|Sail|Trophy' } |
    ForEach-Object {
        [pscustomobject]@{
            path = $_.FullName.Substring($ProjectRoot.Length + 1).Replace('\','/')
            name = $_.BaseName
            role = if ($_.Name -match 'Model|Armor') { 'entity-model' }
                   elseif ($_.Name -match 'Renderer|Visual') { 'renderer' }
                   else { 'art-support' }
        }
    }

$manifest = [pscustomobject]@{
    generated = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ssK')
    status = 'ART_REFACTOR_IN_PROGRESS'
    rules = @(
        'silhouette-before-detail',
        'four-value-layers',
        'three-to-seven-boss-controllers',
        'multiblock-load-bearing-function-energy-state',
        'create-axis-port-motion-status',
        'glow-must-be-optional'
    )
    java = @($javaFiles)
    models = @($modelFiles)
    textures = @($textureFiles)
}
$target = Join-Path $ProjectRoot $Output
New-Item -ItemType Directory -Force -Path (Split-Path $target) | Out-Null
$manifest | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $target -Encoding UTF8
Write-Output "Wrote $target"
