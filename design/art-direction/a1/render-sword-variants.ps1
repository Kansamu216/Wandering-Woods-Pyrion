Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

Add-Type -AssemblyName System.Drawing

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
$outputDirectory = Join-Path $projectRoot 'design/art-direction/a1'
New-Item -ItemType Directory -Path $outputDirectory -Force | Out-Null

function New-Grid {
    param([int]$Size)
    $grid = [System.Collections.Generic.List[char[]]]::new()
    for ($rowIndex = 0; $rowIndex -lt $Size; $rowIndex++) {
        $row = [char[]]('.' * $Size)
        $grid.Add($row)
    }
    return $grid
}

function Set-GridPixel {
    param(
        [Parameter(Mandatory)][System.Collections.Generic.List[char[]]]$Grid,
        [Parameter(Mandatory)][int]$Column,
        [Parameter(Mandatory)][int]$Row
    )
    if ($Row -ge 0 -and $Row -lt $Grid.Count -and $Column -ge 0 -and $Column -lt $Grid[$Row].Length) {
        $Grid[$Row][$Column] = '#'
    }
}

function Set-GridRange {
    param(
        [Parameter(Mandatory)][System.Collections.Generic.List[char[]]]$Grid,
        [Parameter(Mandatory)][int]$Row,
        [Parameter(Mandatory)][int]$StartColumn,
        [Parameter(Mandatory)][int]$EndColumn
    )
    for ($columnIndex = $StartColumn; $columnIndex -le $EndColumn; $columnIndex++) {
        Set-GridPixel -Grid $Grid -Column $columnIndex -Row $Row
    }
}

function Convert-GridToStrings {
    param([Parameter(Mandatory)][System.Collections.Generic.List[char[]]]$Grid)
    return @($Grid | ForEach-Object { -join $_ })
}

function Add-Blade {
    param(
        [Parameter(Mandatory)][System.Collections.Generic.List[char[]]]$Grid,
        [Parameter(Mandatory)][hashtable]$Rows
    )
    foreach ($rowIndex in $Rows.Keys) {
        Set-GridRange -Grid $Grid -Row $rowIndex -StartColumn $Rows[$rowIndex][0] -EndColumn $Rows[$rowIndex][1]
    }
}

function New-WorkshopSwordGrid {
    $grid = New-Grid 24

    Add-Blade -Grid $grid -Rows @{
        1 = @(21, 21)
        2 = @(20, 21)
        3 = @(19, 21)
        4 = @(18, 21)
        5 = @(17, 20)
        6 = @(16, 20)
        7 = @(15, 19)
        8 = @(14, 19)
        9 = @(13, 18)
        10 = @(12, 18)
        11 = @(11, 17)
        12 = @(10, 16)
        13 = @(9, 15)
        14 = @(8, 14)
    }

    # Angular guard runs across the blade axis.
    Set-GridRange -Grid $grid -Row 12 -StartColumn 5 -EndColumn 10
    Set-GridRange -Grid $grid -Row 13 -StartColumn 4 -EndColumn 11
    Set-GridRange -Grid $grid -Row 14 -StartColumn 4 -EndColumn 12
    Set-GridRange -Grid $grid -Row 15 -StartColumn 5 -EndColumn 13
    Set-GridRange -Grid $grid -Row 16 -StartColumn 6 -EndColumn 14
    Set-GridRange -Grid $grid -Row 17 -StartColumn 8 -EndColumn 15

    # Grip continues down-left along the sword axis.
    Set-GridRange -Grid $grid -Row 15 -StartColumn 5 -EndColumn 8
    Set-GridRange -Grid $grid -Row 16 -StartColumn 4 -EndColumn 7
    Set-GridRange -Grid $grid -Row 17 -StartColumn 3 -EndColumn 6
    Set-GridRange -Grid $grid -Row 18 -StartColumn 3 -EndColumn 5
    Set-GridRange -Grid $grid -Row 19 -StartColumn 2 -EndColumn 5
    Set-GridRange -Grid $grid -Row 20 -StartColumn 2 -EndColumn 4

    # Compact pommel.
    Set-GridRange -Grid $grid -Row 20 -StartColumn 1 -EndColumn 5
    Set-GridRange -Grid $grid -Row 21 -StartColumn 0 -EndColumn 5
    Set-GridRange -Grid $grid -Row 22 -StartColumn 1 -EndColumn 6
    Set-GridRange -Grid $grid -Row 23 -StartColumn 2 -EndColumn 5

    return Convert-GridToStrings $grid
}

function New-CrystalSpineSwordGrid {
    $grid = New-Grid 24

    Add-Blade -Grid $grid -Rows @{
        1 = @(21, 21)
        2 = @(20, 21)
        3 = @(19, 21)
        4 = @(18, 20)
        5 = @(17, 20)
        6 = @(16, 19)
        7 = @(15, 19)
        8 = @(14, 18)
        9 = @(13, 18)
        10 = @(12, 17)
        11 = @(11, 17)
        12 = @(10, 16)
        13 = @(9, 15)
        14 = @(8, 14)
    }

    # Raised spine blocks give the blade a deliberate stepped rhythm.
    Set-GridPixel -Grid $grid -Column 18 -Row 5
    Set-GridPixel -Grid $grid -Column 17 -Row 7
    Set-GridPixel -Grid $grid -Column 16 -Row 9
    Set-GridPixel -Grid $grid -Column 15 -Row 11
    Set-GridPixel -Grid $grid -Column 14 -Row 13

    # Split guard with a pointed lower shoulder.
    Set-GridRange -Grid $grid -Row 13 -StartColumn 4 -EndColumn 8
    Set-GridRange -Grid $grid -Row 14 -StartColumn 3 -EndColumn 10
    Set-GridRange -Grid $grid -Row 15 -StartColumn 4 -EndColumn 12
    Set-GridRange -Grid $grid -Row 16 -StartColumn 6 -EndColumn 14
    Set-GridRange -Grid $grid -Row 17 -StartColumn 8 -EndColumn 14

    # Wrapped grip and faceted pommel.
    Set-GridRange -Grid $grid -Row 15 -StartColumn 5 -EndColumn 8
    Set-GridRange -Grid $grid -Row 16 -StartColumn 4 -EndColumn 7
    Set-GridRange -Grid $grid -Row 17 -StartColumn 3 -EndColumn 6
    Set-GridRange -Grid $grid -Row 18 -StartColumn 3 -EndColumn 5
    Set-GridRange -Grid $grid -Row 19 -StartColumn 2 -EndColumn 5
    Set-GridRange -Grid $grid -Row 20 -StartColumn 2 -EndColumn 4
    Set-GridRange -Grid $grid -Row 20 -StartColumn 1 -EndColumn 5
    Set-GridRange -Grid $grid -Row 21 -StartColumn 0 -EndColumn 5
    Set-GridRange -Grid $grid -Row 22 -StartColumn 1 -EndColumn 6
    Set-GridRange -Grid $grid -Row 23 -StartColumn 2 -EndColumn 5

    return Convert-GridToStrings $grid
}

function New-HeavyForgeBladeGrid {
    $grid = New-Grid 24

    Add-Blade -Grid $grid -Rows @{
        1 = @(20, 21)
        2 = @(19, 21)
        3 = @(18, 21)
        4 = @(17, 21)
        5 = @(16, 20)
        6 = @(15, 20)
        7 = @(14, 19)
        8 = @(13, 19)
        9 = @(12, 18)
        10 = @(11, 18)
        11 = @(10, 17)
        12 = @(9, 16)
        13 = @(8, 15)
        14 = @(7, 14)
        15 = @(6, 13)
    }

    # Heavy guard and a squared blade root.
    Set-GridRange -Grid $grid -Row 14 -StartColumn 4 -EndColumn 8
    Set-GridRange -Grid $grid -Row 14 -StartColumn 12 -EndColumn 16
    Set-GridRange -Grid $grid -Row 15 -StartColumn 3 -EndColumn 9
    Set-GridRange -Grid $grid -Row 15 -StartColumn 11 -EndColumn 17
    Set-GridRange -Grid $grid -Row 16 -StartColumn 5 -EndColumn 15
    Set-GridRange -Grid $grid -Row 17 -StartColumn 7 -EndColumn 13

    # Short reinforced grip and large pommel.
    Set-GridRange -Grid $grid -Row 16 -StartColumn 7 -EndColumn 10
    Set-GridRange -Grid $grid -Row 17 -StartColumn 6 -EndColumn 9
    Set-GridRange -Grid $grid -Row 18 -StartColumn 5 -EndColumn 8
    Set-GridRange -Grid $grid -Row 19 -StartColumn 4 -EndColumn 7
    Set-GridRange -Grid $grid -Row 20 -StartColumn 3 -EndColumn 6
    Set-GridRange -Grid $grid -Row 21 -StartColumn 2 -EndColumn 6
    Set-GridRange -Grid $grid -Row 22 -StartColumn 2 -EndColumn 7
    Set-GridRange -Grid $grid -Row 23 -StartColumn 3 -EndColumn 6

    return Convert-GridToStrings $grid
}

function Draw-PixelGrid {
    param(
        [Parameter(Mandatory)][System.Drawing.Graphics]$Graphics,
        [Parameter(Mandatory)][string[]]$Grid,
        [Parameter(Mandatory)][int]$OriginX,
        [Parameter(Mandatory)][int]$OriginY,
        [Parameter(Mandatory)][int]$CellSize
    )

    $gridPen = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(222, 222, 222), 1)
    $blackBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::Black)
    try {
        for ($rowIndex = 0; $rowIndex -lt $Grid.Count; $rowIndex++) {
            for ($columnIndex = 0; $columnIndex -lt $Grid[$rowIndex].Length; $columnIndex++) {
                $cellLeft = $OriginX + $columnIndex * $CellSize
                $cellTop = $OriginY + $rowIndex * $CellSize
                $Graphics.DrawRectangle($gridPen, $cellLeft, $cellTop, $CellSize, $CellSize)
                if ($Grid[$rowIndex][$columnIndex] -eq '#') {
                    $Graphics.FillRectangle($blackBrush, $cellLeft + 1, $cellTop + 1, $CellSize - 1, $CellSize - 1)
                }
            }
        }
    }
    finally {
        $gridPen.Dispose()
        $blackBrush.Dispose()
    }
}

function New-Font {
    param(
        [Parameter(Mandatory)][float]$Size,
        [System.Drawing.FontStyle]$Style = [System.Drawing.FontStyle]::Regular
    )
    return New-Object System.Drawing.Font('Microsoft YaHei', $Size, $Style)
}

$variants = @(
    @{
        Code = 'A'
        Title = '工坊长剑'
        Note = '直观、稳重、适合成为基础装备主形'
        Grid = New-WorkshopSwordGrid
    },
    @{
        Code = 'B'
        Title = '燃晶脊剑'
        Note = '刃脊带阶梯节奏，强化燃素识别度'
        Grid = New-CrystalSpineSwordGrid
    },
    @{
        Code = 'C'
        Title = '重锻刃'
        Note = '刀身更厚，强调锻造和机械重量感'
        Grid = New-HeavyForgeBladeGrid
    }
)

$bitmap = New-Object System.Drawing.Bitmap(1320, 760)
$graphics = [System.Drawing.Graphics]::FromImage($bitmap)
$graphics.Clear([System.Drawing.Color]::White)
$graphics.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAlias
$titleFont = New-Font 30 ([System.Drawing.FontStyle]::Bold)
$captionFont = New-Font 21 ([System.Drawing.FontStyle]::Bold)
$noteFont = New-Font 14
$blackBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::Black)
$grayBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(90, 90, 90))
$linePen = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(210, 210, 210), 2)
try {
    $graphics.DrawString('燃素钢剑 · 轮廓方向比较', $titleFont, $blackBrush, 48, 28)
    $graphics.DrawString('三种手工像素结构，先确认剑的身份，再进入配色与材质纹理', $noteFont, $grayBrush, 50, 78)

    $panelWidth = 388
    $origins = @(48, 466, 884)
    for ($variantIndex = 0; $variantIndex -lt $variants.Count; $variantIndex++) {
        $variant = $variants[$variantIndex]
        $originX = $origins[$variantIndex]
        $graphics.DrawRectangle($linePen, $originX, 132, $panelWidth, 560)
        $graphics.DrawString(("{0}  {1}" -f $variant.Code, $variant.Title), $captionFont, $blackBrush, $originX + 28, 158)
        $graphics.DrawString($variant.Note, $noteFont, $grayBrush, $originX + 30, 202)
        Draw-PixelGrid -Graphics $graphics -Grid $variant.Grid -OriginX ($originX + 50) -OriginY 248 -CellSize 14
        $graphics.DrawString('24×24 结构稿', $noteFont, $grayBrush, $originX + 50, 606)
    }

    $bitmap.Save((Join-Path $outputDirectory 'a1-sword-variants-sheet.png'), [System.Drawing.Imaging.ImageFormat]::Png)
}
finally {
    $titleFont.Dispose()
    $captionFont.Dispose()
    $noteFont.Dispose()
    $blackBrush.Dispose()
    $grayBrush.Dispose()
    $linePen.Dispose()
    $graphics.Dispose()
    $bitmap.Dispose()
}

@'
# 燃素钢剑轮廓方向比较

本稿给出三种手工像素轮廓方向，用于先确认燃素钢剑的基本身份和形制。

- A 工坊长剑，直观、稳重，适合作为基础装备主形。
- B 燃晶脊剑，刃脊带阶梯节奏，强化燃素识别度。
- C 重锻刃，刀身更厚，强调锻造和机械重量感。

三种方案都保持斜向剑身和连续握柄，避免出现剑刃、护手、握柄互相割裂的拼接感。
'@ | Set-Content -Encoding UTF8 (Join-Path $outputDirectory 'A1_SWORD_VARIANTS.md')

Write-Output "Wrote sword silhouette variants to $outputDirectory"
