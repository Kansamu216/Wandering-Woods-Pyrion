[CmdletBinding()]
param()

Set-StrictMode -Version Latest

Add-Type -AssemblyName System.Drawing

$projectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$pixelRoot = Join-Path $projectRoot 'branding/pixel'
$exportRoot = Join-Path $projectRoot 'branding/exports'
$resourceRoot = Join-Path $projectRoot 'src/main/resources'

New-Item -ItemType Directory -Path $pixelRoot, $exportRoot, $resourceRoot -Force | Out-Null

$palette = [ordered]@{
    shadow = '#091719'
    deep   = '#102B2C'
    teal   = '#1D6B67'
    glow   = '#53D6BE'
    moss   = '#4C7546'
    moss2  = '#86A84B'
    wood   = '#4B3027'
    wood2  = '#825333'
    copper = '#A85D35'
    brass  = '#D18A45'
    ember  = '#E84A24'
    light  = '#FFD36A'
    stone  = '#8C8A73'
    paper  = '#E5D6A6'
}

$cells = @{}

function Set-PixelCell {
    param(
        [int]$X,
        [int]$Y,
        [string]$Color
    )

    if ($X -lt 0 -or $X -ge 32 -or $Y -lt 0 -or $Y -ge 32) {
        return
    }

    $cells["$X,$Y"] = $Color
}

function Set-PixelRect {
    param(
        [int]$X,
        [int]$Y,
        [int]$Width,
        [int]$Height,
        [string]$Color
    )

    for ($currentY = $Y; $currentY -lt ($Y + $Height); $currentY++) {
        for ($currentX = $X; $currentX -lt ($X + $Width); $currentX++) {
            Set-PixelCell -X $currentX -Y $currentY -Color $Color
        }
    }
}

function Add-Arch {
    Set-PixelRect 7 5 18 2 $palette.copper
    Set-PixelRect 5 7 22 2 $palette.wood2
    Set-PixelRect 4 9 5 14 $palette.wood
    Set-PixelRect 23 9 5 14 $palette.wood
    Set-PixelRect 6 8 3 3 $palette.wood2
    Set-PixelRect 23 8 3 3 $palette.wood2
    Set-PixelRect 8 6 4 2 $palette.brass
    Set-PixelRect 20 6 4 2 $palette.brass
    Set-PixelRect 5 21 5 3 $palette.wood2
    Set-PixelRect 22 21 5 3 $palette.wood2

    Set-PixelRect 9 9 14 2 $palette.shadow
    Set-PixelRect 9 11 2 11 $palette.shadow
    Set-PixelRect 21 11 2 11 $palette.shadow
    Set-PixelRect 11 11 10 12 $palette.deep

    Set-PixelRect 4 12 2 3 $palette.moss
    Set-PixelRect 3 15 3 2 $palette.moss2
    Set-PixelRect 5 18 2 3 $palette.moss
    Set-PixelRect 26 12 2 3 $palette.moss
    Set-PixelRect 26 15 3 2 $palette.moss2
    Set-PixelRect 25 18 2 3 $palette.moss
}

function Add-Crystal {
    Set-PixelRect 14 13 4 1 $palette.ember
    Set-PixelRect 13 14 6 2 $palette.ember
    Set-PixelRect 12 16 8 3 $palette.ember
    Set-PixelRect 13 19 6 3 $palette.ember
    Set-PixelRect 14 22 4 1 $palette.ember
    Set-PixelRect 15 13 2 1 $palette.light
    Set-PixelRect 14 14 3 2 $palette.light
    Set-PixelRect 14 16 2 3 $palette.brass
    Set-PixelRect 15 19 2 2 $palette.light
    Set-PixelCell 12 17 $palette.ember
    Set-PixelCell 19 17 $palette.ember

    Set-PixelRect 12 23 8 2 $palette.copper
    Set-PixelRect 10 25 12 2 $palette.brass
    Set-PixelRect 11 27 10 1 $palette.copper
    Set-PixelRect 13 25 6 1 $palette.light
}

function Add-VinesAndLights {
    Set-PixelRect 7 10 1 5 $palette.moss2
    Set-PixelRect 8 13 1 5 $palette.moss
    Set-PixelRect 24 10 1 5 $palette.moss2
    Set-PixelRect 23 13 1 5 $palette.moss
    Set-PixelRect 7 18 2 2 $palette.moss2
    Set-PixelRect 23 18 2 2 $palette.moss2

    Set-PixelRect 7 22 2 2 $palette.glow
    Set-PixelRect 24 22 2 2 $palette.glow
    Set-PixelCell 8 24 $palette.glow
    Set-PixelCell 23 24 $palette.glow
    Set-PixelRect 3 25 2 2 $palette.glow
    Set-PixelRect 27 25 2 2 $palette.glow
    Set-PixelCell 2 27 $palette.teal
    Set-PixelCell 29 27 $palette.teal
}

function Add-Frame {
    Set-PixelRect 2 2 28 1 $palette.copper
    Set-PixelRect 2 29 28 1 $palette.copper
    Set-PixelRect 2 2 1 28 $palette.copper
    Set-PixelRect 29 2 1 28 $palette.copper
    Set-PixelCell 3 3 $palette.brass
    Set-PixelCell 28 3 $palette.brass
    Set-PixelCell 3 28 $palette.brass
    Set-PixelCell 28 28 $palette.brass
}

function Build-Cells {
    param([switch]$Opaque)

    $cells.Clear()
    if ($Opaque) {
        Set-PixelRect 0 0 32 32 $palette.deep
        Set-PixelRect 1 1 30 30 $palette.shadow
    }

    Add-Frame
    Add-Arch
    Add-Crystal
    Add-VinesAndLights
}

function Get-Color {
    param([string]$Name)
    $hex = if ($Name.StartsWith('#')) { $Name } else { $palette[$Name] }
    return [System.Drawing.ColorTranslator]::FromHtml($hex)
}

function Write-Png {
    param(
        [string]$Path,
        [int]$Scale,
        [switch]$Opaque
    )

    Build-Cells -Opaque:$Opaque
    $baseBitmap = [System.Drawing.Bitmap]::new(32, 32, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $bitmap = [System.Drawing.Bitmap]::new(32 * $Scale, 32 * $Scale, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    try {
        for ($y = 0; $y -lt 32; $y++) {
            for ($x = 0; $x -lt 32; $x++) {
                $key = "$x,$y"
                $color = [System.Drawing.Color]::Transparent
                if ($cells.ContainsKey($key)) {
                    $color = Get-Color $cells[$key]
                }
                $baseBitmap.SetPixel($x, $y, $color)
            }
        }
        $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
        try {
            $graphics.Clear([System.Drawing.Color]::Transparent)
            $graphics.CompositingMode = [System.Drawing.Drawing2D.CompositingMode]::SourceCopy
            $graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
            $graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
            $graphics.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::None
            $graphics.DrawImage($baseBitmap, [System.Drawing.Rectangle]::new(0, 0, 32 * $Scale, 32 * $Scale))
        }
        finally {
            $graphics.Dispose()
        }
        $bitmap.Save($Path, [System.Drawing.Imaging.ImageFormat]::Png)
    }
    finally {
        $baseBitmap.Dispose()
        $bitmap.Dispose()
    }
}

function Write-Svg {
    param(
        [string]$Path,
        [switch]$Opaque
    )

    Build-Cells -Opaque:$Opaque
    $rects = [System.Collections.Generic.List[string]]::new()
    foreach ($entry in $cells.GetEnumerator()) {
        $coordinates = $entry.Key -split ','
        $rects.Add("<rect x=""$($coordinates[0])"" y=""$($coordinates[1])"" width=""1"" height=""1"" fill=""$($entry.Value)""/>")
    }
    $background = if ($Opaque) { '<rect width="32" height="32" fill="#102B2C"/>' } else { '' }
    $svg = @"
<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 32 32" shape-rendering="crispEdges">
  $background
  $($rects -join "`n  ")
</svg>
"@
    Set-Content -LiteralPath $Path -Value $svg -Encoding UTF8
}

function Write-Wordmark {
    param(
        [string]$Path,
        [switch]$Light
    )

    Build-Cells -Opaque
    $mark = [System.Collections.Generic.List[string]]::new()
    foreach ($entry in $cells.GetEnumerator()) {
        $coordinates = $entry.Key -split ','
        $mark.Add("<rect x=""$($coordinates[0])"" y=""$($coordinates[1])"" width=""1"" height=""1"" fill=""$($entry.Value)""/>")
    }
    $foreground = if ($Light) { '#E5D6A6' } else { '#102B2C' }
    $background = if ($Light) { '#102B2C' } else { '#E5D6A6' }
    $svg = @"
<svg xmlns="http://www.w3.org/2000/svg" width="1200" height="320" viewBox="0 0 1200 320">
  <rect width="1200" height="320" fill="$background"/>
  <g transform="translate(48 48) scale(7)" shape-rendering="crispEdges">
    $($mark -join "`n    ")
  </g>
  <text x="320" y="132" fill="$foreground" font-family="Georgia,serif" font-size="45" letter-spacing="8">WANDERING WOODS</text>
  <text x="314" y="235" fill="#E84A24" font-family="Consolas,monospace" font-size="98" font-weight="700" letter-spacing="13">PYRION</text>
</svg>
"@
    Set-Content -LiteralPath $Path -Value $svg -Encoding UTF8
}

function Write-MonoSvg {
    param(
        [string]$Path,
        [string]$Color
    )

    Build-Cells
    $rects = [System.Collections.Generic.List[string]]::new()
    foreach ($entry in $cells.GetEnumerator()) {
        $coordinates = $entry.Key -split ','
        $rects.Add("<rect x=""$($coordinates[0])"" y=""$($coordinates[1])"" width=""1"" height=""1"" fill=""$Color""/>")
    }
    $svg = @"
<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 32 32" shape-rendering="crispEdges">
  $($rects -join "`n  ")
</svg>
"@
    Set-Content -LiteralPath $Path -Value $svg -Encoding UTF8
}

function Write-ChineseWordmark {
    param([string]$Path)

    Build-Cells -Opaque
    $mark = [System.Collections.Generic.List[string]]::new()
    foreach ($entry in $cells.GetEnumerator()) {
        $coordinates = $entry.Key -split ','
        $mark.Add("<rect x=""$($coordinates[0])"" y=""$($coordinates[1])"" width=""1"" height=""1"" fill=""$($entry.Value)""/>")
    }
    $svg = @"
<svg xmlns="http://www.w3.org/2000/svg" width="1200" height="320" viewBox="0 0 1200 320">
  <rect width="1200" height="320" fill="#102B2C"/>
  <g transform="translate(48 48) scale(7)" shape-rendering="crispEdges">
    $($mark -join "`n    ")
  </g>
  <text x="320" y="152" fill="#E5D6A6" font-family="Noto Serif CJK SC, Microsoft YaHei, serif" font-size="70" font-weight="700" letter-spacing="8">漂泊之森：燃素</text>
  <text x="324" y="224" fill="#53D6BE" font-family="Consolas,monospace" font-size="24" letter-spacing="4">WANDERING WOODS: PYRION</text>
</svg>
"@
    Set-Content -LiteralPath $Path -Value $svg -Encoding UTF8
}

function Write-Banner {
    param([string]$Path)

    Build-Cells -Opaque
    $mark = [System.Collections.Generic.List[string]]::new()
    foreach ($entry in $cells.GetEnumerator()) {
        $coordinates = $entry.Key -split ','
        $mark.Add("<rect x=""$($coordinates[0])"" y=""$($coordinates[1])"" width=""1"" height=""1"" fill=""$($palette[$entry.Value])""/>")
    }
    $svg = @"
<svg xmlns="http://www.w3.org/2000/svg" width="1600" height="900" viewBox="0 0 1600 900">
  <rect width="1600" height="900" fill="#091719"/>
  <rect x="0" y="0" width="1600" height="900" fill="#102B2C"/>
  <path d="M0 660H1600V900H0Z" fill="#0B2021"/>
  <path d="M0 520H240V900H0ZM1380 440H1600V900H1380Z" fill="#163A36"/>
  <path d="M120 660H320V900H120ZM1280 600H1500V900H1280Z" fill="#24483B"/>
  <path d="M400 900L650 560H950L1200 900Z" fill="#4B3027"/>
  <path d="M560 900L690 610H910L1040 900Z" fill="#825333"/>
  <path d="M650 900L750 660H850L950 900Z" fill="#8C8A73"/>
  <path d="M700 900L770 690H830L900 900Z" fill="#E5D6A6"/>
  <rect x="1180" y="152" width="260" height="260" fill="#0B2021"/>
  <g transform="translate(1180 152) scale(8)" shape-rendering="crispEdges">
    $($mark -join "`n    ")
  </g>
  <rect x="96" y="144" width="42" height="5" fill="#53D6BE"/>
  <rect x="96" y="164" width="260" height="8" fill="#E84A24"/>
  <text x="96" y="360" fill="#E5D6A6" font-family="Georgia,serif" font-size="64" letter-spacing="10">WANDERING WOODS</text>
  <text x="88" y="505" fill="#FFD36A" font-family="Consolas,monospace" font-size="132" font-weight="700" letter-spacing="17">PYRION</text>
  <text x="102" y="575" fill="#53D6BE" font-family="Consolas,monospace" font-size="24" letter-spacing="4">EXPLORE · FORGE · RETURN</text>
</svg>
"@
    Set-Content -LiteralPath $Path -Value $svg -Encoding UTF8
}

$markSvg = Join-Path $pixelRoot 'pyrion-pixel-mark.svg'
$iconSvg = Join-Path $pixelRoot 'pyrion-pixel-icon.svg'
$wordmarkDark = Join-Path $pixelRoot 'pyrion-wordmark-dark.svg'
$wordmarkLight = Join-Path $pixelRoot 'pyrion-wordmark-light.svg'
$wordmarkZh = Join-Path $pixelRoot 'pyrion-wordmark-zh.svg'
$monoLight = Join-Path $pixelRoot 'pyrion-pixel-mark-mono-light.svg'
$monoDark = Join-Path $pixelRoot 'pyrion-pixel-mark-mono-dark.svg'
$banner = Join-Path $pixelRoot 'pyrion-pixel-banner.svg'

Write-Svg -Path $markSvg
Write-Svg -Path $iconSvg -Opaque
Write-Wordmark -Path $wordmarkDark
Write-Wordmark -Path $wordmarkLight -Light
Write-ChineseWordmark -Path $wordmarkZh
Write-MonoSvg -Path $monoLight -Color '#E5D6A6'
Write-MonoSvg -Path $monoDark -Color '#102B2C'
Write-Banner -Path $banner

Write-Png -Path (Join-Path $exportRoot 'pyrion-pixel-mark-128.png') -Scale 4
Write-Png -Path (Join-Path $exportRoot 'pyrion-pixel-mark-256.png') -Scale 8
Write-Png -Path (Join-Path $exportRoot 'pyrion-pixel-icon-32.png') -Scale 1 -Opaque
Write-Png -Path (Join-Path $exportRoot 'pyrion-pixel-icon-64.png') -Scale 2 -Opaque
Write-Png -Path (Join-Path $exportRoot 'pyrion-pixel-icon-128.png') -Scale 4 -Opaque
Write-Png -Path (Join-Path $exportRoot 'pyrion-pixel-icon-256.png') -Scale 8 -Opaque
Write-Png -Path (Join-Path $exportRoot 'pyrion-pixel-icon-512.png') -Scale 16 -Opaque
Copy-Item -LiteralPath (Join-Path $exportRoot 'pyrion-pixel-icon-128.png') -Destination (Join-Path $resourceRoot 'pyrion.png') -Force

$palette | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $pixelRoot 'palette.json') -Encoding UTF8

Write-Output "Pixel brand assets written to $pixelRoot"
Write-Output "PNG exports written to $exportRoot"
