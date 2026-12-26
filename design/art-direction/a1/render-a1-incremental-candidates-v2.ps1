Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

Add-Type -AssemblyName System.Drawing

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
$textureRoot = Join-Path $projectRoot 'src/main/resources/assets/pyrion/textures'
$candidateRoot = Join-Path $PSScriptRoot 'incremental-candidates-v2'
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
    if ($sourcePixel.A -eq 0) {
        throw "Attempted to recolor a transparent pixel at ($Column,$Row)."
    }
    $Bitmap.SetPixel($Column, $Row, (Convert-HexToColor $Hex))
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

function Apply-OreCandidates {
    $ore = New-Candidate 'block/pyrion_ore.png'
    $ore1 = New-Candidate 'block/pyrion_ore_1.png'
    $ore2 = New-Candidate 'block/pyrion_ore_2.png'
    $rich = New-Candidate 'block/rich_pyrion_ore.png'
    $rich1 = New-Candidate 'block/rich_pyrion_ore_1.png'
    $rich2 = New-Candidate 'block/rich_pyrion_ore_2.png'
    try {
        # Add a restrained warm facet to each existing vein while preserving the stone field.
        Set-TexturePixel $ore 12 1 '#DDA04C'
        Set-TexturePixel $ore 11 2 '#C67A43'
        Set-TexturePixel $ore 12 3 '#C67A43'
        Set-TexturePixel $ore 7 5 '#DDA04C'

        Set-TexturePixel $ore1 3 2 '#DDA04C'
        Set-TexturePixel $ore1 11 3 '#C67A43'
        Set-TexturePixel $ore1 10 5 '#C67A43'
        Set-TexturePixel $ore1 6 11 '#DDA04C'

        Set-TexturePixel $ore2 13 1 '#DDA04C'
        Set-TexturePixel $ore2 7 5 '#DDA04C'
        Set-TexturePixel $ore2 3 8 '#DDA04C'
        Set-TexturePixel $ore2 4 10 '#C67A43'

        Set-TexturePixel $rich 5 2 '#DDA04C'
        Set-TexturePixel $rich 4 3 '#C67A43'
        Set-TexturePixel $rich 9 6 '#DDA04C'
        Set-TexturePixel $rich 13 11 '#DDA04C'

        Set-TexturePixel $rich1 2 1 '#DDA04C'
        Set-TexturePixel $rich1 7 1 '#DDA04C'
        Set-TexturePixel $rich1 9 5 '#C67A43'
        Set-TexturePixel $rich1 10 11 '#DDA04C'

        Set-TexturePixel $rich2 6 1 '#DDA04C'
        Set-TexturePixel $rich2 5 2 '#DDA04C'
        Set-TexturePixel $rich2 3 6 '#DDA04C'
        Set-TexturePixel $rich2 12 6 '#DDA04C'

        Save-Candidate $ore 'block/pyrion_ore.png'
        Save-Candidate $ore1 'block/pyrion_ore_1.png'
        Save-Candidate $ore2 'block/pyrion_ore_2.png'
        Save-Candidate $rich 'block/rich_pyrion_ore.png'
        Save-Candidate $rich1 'block/rich_pyrion_ore_1.png'
        Save-Candidate $rich2 'block/rich_pyrion_ore_2.png'
    }
    finally {
        $ore.Dispose()
        $ore1.Dispose()
        $ore2.Dispose()
        $rich.Dispose()
        $rich1.Dispose()
        $rich2.Dispose()
    }
}

function Apply-BarkCandidates {
    $furrow = New-Candidate 'block/cloudcrown_log_furrow.png'
    $ridge = New-Candidate 'block/cloudcrown_log_ridge.png'
    $split = New-Candidate 'block/cloudcrown_log_split.png'
    $lichen = New-Candidate 'block/cloudcrown_log_lichen.png'
    try {
        # Give each bark variant one or two deliberate cut highlights.
        Set-TexturePixel $furrow 3 0 '#886643'
        Set-TexturePixel $furrow 7 7 '#886643'
        Set-TexturePixel $furrow 13 14 '#886643'

        Set-TexturePixel $ridge 9 10 '#886643'
        Set-TexturePixel $ridge 12 13 '#886643'

        Set-TexturePixel $split 3 2 '#886643'
        Set-TexturePixel $split 12 14 '#886643'

        # Extend the existing lichen cluster by two hand-cut pixels.
        Set-TexturePixel $lichen 10 2 '#606A29'
        Set-TexturePixel $lichen 11 3 '#606A29'

        Save-Candidate $furrow 'block/cloudcrown_log_furrow.png'
        Save-Candidate $ridge 'block/cloudcrown_log_ridge.png'
        Save-Candidate $split 'block/cloudcrown_log_split.png'
        Save-Candidate $lichen 'block/cloudcrown_log_lichen.png'
    }
    finally {
        $furrow.Dispose()
        $ridge.Dispose()
        $split.Dispose()
        $lichen.Dispose()
    }
}

function Apply-PlankCandidate {
    $planks = New-Candidate 'block/cloudcrown_planks.png'
    try {
        # Add small board-specific highlights while keeping all horizontal seams intact.
        Set-TexturePixel $planks 3 1 '#AD7745'
        Set-TexturePixel $planks 7 5 '#AD7745'
        Set-TexturePixel $planks 10 10 '#936137'
        Set-TexturePixel $planks 3 13 '#AD7745'
        Save-Candidate $planks 'block/cloudcrown_planks.png'
    }
    finally {
        $planks.Dispose()
    }
}

function Apply-SaplingCandidate {
    $sapling = New-Candidate 'block/cloudcrown_sapling.png'
    try {
        # Match the approved item sapling treatment with one restrained golden leaf tip.
        Set-TexturePixel $sapling 7 2 '#DDA04C'
        Set-TexturePixel $sapling 11 3 '#8BAE51'
        Save-Candidate $sapling 'block/cloudcrown_sapling.png'
    }
    finally {
        $sapling.Dispose()
    }
}

Apply-OreCandidates
Apply-BarkCandidates
Apply-PlankCandidate
Apply-SaplingCandidate

$items = @(
    @{ Title = '燃素矿石'; Path = 'block/pyrion_ore.png' },
    @{ Title = '燃素矿石变体1'; Path = 'block/pyrion_ore_1.png' },
    @{ Title = '燃素矿石变体2'; Path = 'block/pyrion_ore_2.png' },
    @{ Title = '富燃素矿石'; Path = 'block/rich_pyrion_ore.png' },
    @{ Title = '富燃素矿石变体1'; Path = 'block/rich_pyrion_ore_1.png' },
    @{ Title = '富燃素矿石变体2'; Path = 'block/rich_pyrion_ore_2.png' },
    @{ Title = '云冠木沟纹'; Path = 'block/cloudcrown_log_furrow.png' },
    @{ Title = '云冠木棱纹'; Path = 'block/cloudcrown_log_ridge.png' },
    @{ Title = '云冠木裂纹'; Path = 'block/cloudcrown_log_split.png' },
    @{ Title = '云冠木地衣'; Path = 'block/cloudcrown_log_lichen.png' },
    @{ Title = '云冠木板'; Path = 'block/cloudcrown_planks.png' },
    @{ Title = '云冠树苗方块'; Path = 'block/cloudcrown_sapling.png' }
)

$canvas = New-Object System.Drawing.Bitmap 1280, 980
$graphics = [System.Drawing.Graphics]::FromImage($canvas)
$graphics.Clear([System.Drawing.Color]::White)
$graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
$graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
$titleFont = New-Object System.Drawing.Font('Microsoft YaHei', 22, [System.Drawing.FontStyle]::Bold)
$panelTitleFont = New-Object System.Drawing.Font('Microsoft YaHei', 13, [System.Drawing.FontStyle]::Bold)
$labelFont = New-Object System.Drawing.Font('Microsoft YaHei', 10)
$blackBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::Black)
$borderPen = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(210, 210, 210), 1)
try {
    $graphics.DrawString('A1 剩余变体增量优化对照', $titleFont, $blackBrush, 24, 18)
    $graphics.DrawString('只调整现有不透明像素，保留 16×16 尺寸、透明轮廓和原有变体结构', $labelFont, $blackBrush, 26, 50)

    for ($i = 0; $i -lt $items.Count; $i++) {
        $column = $i % 4
        $row = [math]::Floor($i / 4)
        $x = 24 + $column * 314
        $y = 82 + $row * 292
        $graphics.DrawRectangle($borderPen, $x, $y, 286, 252)
        $graphics.DrawString($items[$i].Title, $panelTitleFont, $blackBrush, $x + 12, $y + 12)
        $graphics.DrawString('当前', $labelFont, $blackBrush, $x + 60, $y + 46)
        $graphics.DrawString('第二批', $labelFont, $blackBrush, $x + 196, $y + 46)
        $sourceImage = [System.Drawing.Image]::FromFile((Join-Path $textureRoot $items[$i].Path))
        $candidateImage = [System.Drawing.Image]::FromFile((Join-Path $candidateRoot $items[$i].Path))
        try {
            $graphics.DrawImage($sourceImage, $x + 28, $y + 72, 112, 112)
            $graphics.DrawImage($candidateImage, $x + 164, $y + 72, 112, 112)
        }
        finally {
            $sourceImage.Dispose()
            $candidateImage.Dispose()
        }
    }

    $canvas.Save((Join-Path $PSScriptRoot 'a1-incremental-review-sheet-v2.png'), [System.Drawing.Imaging.ImageFormat]::Png)
}
finally {
    $borderPen.Dispose()
    $blackBrush.Dispose()
    $labelFont.Dispose()
    $panelTitleFont.Dispose()
    $titleFont.Dispose()
    $graphics.Dispose()
    $canvas.Dispose()
}

Write-Output "Wrote A1 second-pass candidates to $candidateRoot"
