Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

Add-Type -AssemblyName System.Drawing

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
$textureRoot = Join-Path $projectRoot 'src/main/resources/assets/pyrion/textures'
$candidateRoot = Join-Path $PSScriptRoot 'incremental-candidates'
New-Item -ItemType Directory -Path $candidateRoot -Force | Out-Null

function Convert-HexToColor {
    param([Parameter(Mandatory)][string]$Hex)
    $value = $Hex.TrimStart('#')
    return [System.Drawing.Color]::FromArgb(
        255,
        [Convert]::ToInt32($value.Substring(0, 2), 16),
        [Convert]::ToInt32($value.Substring(2, 2), 16),
        [Convert]::ToInt32($value.Substring(4, 2), 16)
    )
}

function Get-TextureBitmap {
    param([Parameter(Mandatory)][string]$RelativePath)
    return New-Object System.Drawing.Bitmap((Join-Path $textureRoot $RelativePath))
}

function Set-TexturePixel {
    param(
        [Parameter(Mandatory)][System.Drawing.Bitmap]$Bitmap,
        [Parameter(Mandatory)][int]$Column,
        [Parameter(Mandatory)][int]$Row,
        [Parameter(Mandatory)][string]$Hex
    )
    $sourcePixel = $Bitmap.GetPixel($Column, $Row)
    if ($sourcePixel.A -gt 0) {
        $Bitmap.SetPixel($Column, $Row, (Convert-HexToColor $Hex))
    }
}

function Save-Candidate {
    param(
        [Parameter(Mandatory)][System.Drawing.Bitmap]$Bitmap,
        [Parameter(Mandatory)][string]$RelativePath
    )
    $absolutePath = Join-Path $candidateRoot $RelativePath
    New-Item -ItemType Directory -Path (Split-Path -Parent $absolutePath) -Force | Out-Null
    $Bitmap.Save($absolutePath, [System.Drawing.Imaging.ImageFormat]::Png)
}

function Copy-UnmodifiedCandidate {
    param([Parameter(Mandatory)][string]$RelativePath)
    $sourcePath = Join-Path $textureRoot $RelativePath
    $candidatePath = Join-Path $candidateRoot $RelativePath
    New-Item -ItemType Directory -Path (Split-Path -Parent $candidatePath) -Force | Out-Null
    Copy-Item -LiteralPath $sourcePath -Destination $candidatePath -Force
}

function New-Candidate {
    param([Parameter(Mandatory)][string]$RelativePath)
    $source = Get-TextureBitmap $RelativePath
    try {
        return New-Object System.Drawing.Bitmap($source)
    }
    finally {
        $source.Dispose()
    }
}

function Apply-CrystalCandidate {
    $bitmap = New-Candidate 'item/pyrion_crystal.png'
    try {
        # Keep the crimson body and add a few warm Pyrion facets in the existing shape.
        Set-TexturePixel $bitmap 8 2 '#FFDD54'
        Set-TexturePixel $bitmap 7 3 '#DDA04C'
        Set-TexturePixel $bitmap 5 4 '#C67A43'
        Set-TexturePixel $bitmap 5 7 '#DDA04C'
        Set-TexturePixel $bitmap 6 10 '#DDA04C'
        Set-TexturePixel $bitmap 5 12 '#8C5542'
        Set-TexturePixel $bitmap 6 13 '#DDA04C'
        Save-Candidate $bitmap 'item/pyrion_crystal.png'
    }
    finally {
        $bitmap.Dispose()
    }
}

function Apply-SwordCandidate {
    $bitmap = New-Candidate 'item/pyrion_steel_sword.png'
    try {
        # Preserve the original sword silhouette and add a small forge signature.
        Set-TexturePixel $bitmap 8 5 '#C0D0BC'
        Set-TexturePixel $bitmap 6 8 '#DDA04C'
        Set-TexturePixel $bitmap 4 8 '#C67A43'
        Set-TexturePixel $bitmap 4 10 '#6F4834'
        Set-TexturePixel $bitmap 5 10 '#DDA04C'
        Set-TexturePixel $bitmap 4 12 '#6F4834'
        Save-Candidate $bitmap 'item/pyrion_steel_sword.png'
    }
    finally {
        $bitmap.Dispose()
    }
}

function Apply-CloudcrownCandidates {
    $log = New-Candidate 'block/cloudcrown_log.png'
    $top = New-Candidate 'block/cloudcrown_log_top.png'
    $leaves = New-Candidate 'block/cloudcrown_leaves.png'
    $buds = New-Candidate 'block/cloudcrown_leaves_bud.png'
    $shade = New-Candidate 'block/cloudcrown_leaves_shade.png'
    $spray = New-Candidate 'block/cloudcrown_leaves_spray.png'
    $sapling = New-Candidate 'item/cloudcrown_sapling.png'
    try {
        # Bark keeps the same vertical grain, with a small hand-cut ridge.
        Set-TexturePixel $log 5 4 '#9A684A'
        Set-TexturePixel $log 6 4 '#9A684A'
        Set-TexturePixel $log 5 5 '#5A3C32'
        Set-TexturePixel $log 10 11 '#9A684A'

        # The end grain receives one warmer ring highlight and a darker off-center core.
        Set-TexturePixel $top 6 5 '#C67A43'
        Set-TexturePixel $top 9 10 '#4A3834'
        Set-TexturePixel $top 10 9 '#4A3834'

        # Leaves stay green and cutout-heavy, with a few cool shadow pixels.
        Set-TexturePixel $leaves 3 2 '#285345'
        Set-TexturePixel $leaves 11 6 '#285345'
        Set-TexturePixel $leaves 8 10 '#397356'

        # Bud and spray variants gain a small gold marker at their existing edges.
        Set-TexturePixel $buds 6 3 '#DDA04C'
        Set-TexturePixel $buds 11 6 '#FFDD54'
        Set-TexturePixel $spray 2 1 '#8BAE51'
        Set-TexturePixel $spray 13 11 '#8BAE51'

        # Shade variant gets one colder low-light cluster.
        Set-TexturePixel $shade 5 4 '#173834'
        Set-TexturePixel $shade 10 9 '#173834'

        # Sapling keeps its silhouette and receives one warm leaf tip.
        Set-TexturePixel $sapling 9 4 '#DDA04C'

        Save-Candidate $log 'block/cloudcrown_log.png'
        Save-Candidate $top 'block/cloudcrown_log_top.png'
        Save-Candidate $leaves 'block/cloudcrown_leaves.png'
        Save-Candidate $buds 'block/cloudcrown_leaves_bud.png'
        Save-Candidate $shade 'block/cloudcrown_leaves_shade.png'
        Save-Candidate $spray 'block/cloudcrown_leaves_spray.png'
        Save-Candidate $sapling 'item/cloudcrown_sapling.png'
    }
    finally {
        $log.Dispose()
        $top.Dispose()
        $leaves.Dispose()
        $buds.Dispose()
        $shade.Dispose()
        $spray.Dispose()
        $sapling.Dispose()
    }
}

function Apply-GoldenSodCandidates {
    $top = New-Candidate 'block/golden_sod.png'
    $side = New-Candidate 'block/golden_sod_side.png'
    try {
        # Keep the original golden field and add a few deliberate warm grass blades.
        Set-TexturePixel $top 2 1 '#FFDD54'
        Set-TexturePixel $top 9 4 '#C67A43'
        Set-TexturePixel $top 5 8 '#FFDD54'
        Set-TexturePixel $top 12 11 '#C67A43'
        Set-TexturePixel $top 3 14 '#FFDD54'

        # Preserve the soil band and make the grass edge slightly less uniform.
        Set-TexturePixel $side 2 0 '#FFDD54'
        Set-TexturePixel $side 7 1 '#DDA04C'
        Set-TexturePixel $side 12 1 '#FFDD54'
        Set-TexturePixel $side 5 2 '#C67A43'

        Save-Candidate $top 'block/golden_sod.png'
        Save-Candidate $side 'block/golden_sod_side.png'
    }
    finally {
        $top.Dispose()
        $side.Dispose()
    }
}

function Draw-ComparisonPanel {
    param(
        [Parameter(Mandatory)][System.Drawing.Graphics]$Graphics,
        [Parameter(Mandatory)][string]$Title,
        [Parameter(Mandatory)][string]$RelativePath,
        [Parameter(Mandatory)][int]$OriginX,
        [Parameter(Mandatory)][int]$OriginY,
        [Parameter(Mandatory)][System.Drawing.Font]$TitleFont,
        [Parameter(Mandatory)][System.Drawing.Font]$LabelFont,
        [Parameter(Mandatory)][System.Drawing.Brush]$BlackBrush,
        [Parameter(Mandatory)][System.Drawing.Pen]$BorderPen
    )
    $sourcePath = Join-Path $textureRoot $RelativePath
    $candidatePath = Join-Path $candidateRoot $RelativePath
    $Graphics.DrawRectangle($BorderPen, $OriginX, $OriginY, 360, 230)
    $Graphics.DrawString($Title, $TitleFont, $BlackBrush, $OriginX + 16, $OriginY + 14)
    $Graphics.DrawString('原版', $LabelFont, $BlackBrush, $OriginX + 62, $OriginY + 50)
    $Graphics.DrawString('增量优化', $LabelFont, $BlackBrush, $OriginX + 224, $OriginY + 50)
    $sourceImage = [System.Drawing.Image]::FromFile($sourcePath)
    $candidateImage = [System.Drawing.Image]::FromFile($candidatePath)
    try {
        $Graphics.DrawImage($sourceImage, $OriginX + 24, $OriginY + 76, 112, 112)
        $Graphics.DrawImage($candidateImage, $OriginX + 186, $OriginY + 76, 112, 112)
    }
    finally {
        $sourceImage.Dispose()
        $candidateImage.Dispose()
    }
}

Apply-CrystalCandidate
Apply-SwordCandidate
Apply-CloudcrownCandidates
Apply-GoldenSodCandidates

foreach ($unchangedPath in @(
    'block/pyrion_ore.png',
    'block/pyrion_ore_1.png',
    'block/pyrion_ore_2.png',
    'block/rich_pyrion_ore.png',
    'block/rich_pyrion_ore_1.png',
    'block/rich_pyrion_ore_2.png',
    'block/cloudcrown_log_furrow.png',
    'block/cloudcrown_log_ridge.png',
    'block/cloudcrown_log_split.png',
    'block/cloudcrown_log_lichen.png',
    'block/cloudcrown_planks.png',
    'block/cloudcrown_sapling.png'
)) {
    Copy-UnmodifiedCandidate $unchangedPath
}

$bitmap = New-Object System.Drawing.Bitmap -ArgumentList 1140, 820
$graphics = [System.Drawing.Graphics]::FromImage($bitmap)
$graphics.Clear([System.Drawing.Color]::White)
$graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
$graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
$titleFont = New-Object System.Drawing.Font('Microsoft YaHei', 24, [System.Drawing.FontStyle]::Bold)
$panelTitleFont = New-Object System.Drawing.Font('Microsoft YaHei', 16, [System.Drawing.FontStyle]::Bold)
$labelFont = New-Object System.Drawing.Font('Microsoft YaHei', 12)
$blackBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::Black)
$borderPen = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(210, 210, 210), 1)
try {
    $graphics.DrawString('A1 增量优化对照', $titleFont, $blackBrush, 28, 18)
    $graphics.DrawString('保持原版轮廓与像素密度，只补少量材质和世界观细节', $labelFont, $blackBrush, 30, 52)
    Draw-ComparisonPanel $graphics '燃素晶体' 'item/pyrion_crystal.png' 28 88 $panelTitleFont $labelFont $blackBrush $borderPen
    Draw-ComparisonPanel $graphics '燃素钢剑' 'item/pyrion_steel_sword.png' 388 88 $panelTitleFont $labelFont $blackBrush $borderPen
    Draw-ComparisonPanel $graphics '云冠木树皮' 'block/cloudcrown_log.png' 748 88 $panelTitleFont $labelFont $blackBrush $borderPen
    Draw-ComparisonPanel $graphics '云冠树叶片' 'block/cloudcrown_leaves.png' 28 338 $panelTitleFont $labelFont $blackBrush $borderPen
    Draw-ComparisonPanel $graphics '云冠树苗' 'item/cloudcrown_sapling.png' 388 338 $panelTitleFont $labelFont $blackBrush $borderPen
    Draw-ComparisonPanel $graphics '金色草皮顶面' 'block/golden_sod.png' 748 338 $panelTitleFont $labelFont $blackBrush $borderPen
    $graphics.DrawString('当前只生成候选图，原版资源没有被覆盖。', $labelFont, $blackBrush, 30, 610)
    $bitmap.Save((Join-Path $PSScriptRoot 'a1-incremental-review-sheet.png'), [System.Drawing.Imaging.ImageFormat]::Png)
}
finally {
    $borderPen.Dispose()
    $blackBrush.Dispose()
    $labelFont.Dispose()
    $panelTitleFont.Dispose()
    $titleFont.Dispose()
    $graphics.Dispose()
    $bitmap.Dispose()
}

Write-Output "Wrote A1 incremental candidates to $candidateRoot"
