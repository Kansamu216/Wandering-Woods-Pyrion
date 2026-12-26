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

function New-CrystalGrid {
    $grid = New-Grid 24

    $central = @{
        1 = @(11, 12)
        2 = @(10, 13)
        3 = @(10, 13)
        4 = @(9, 14)
        5 = @(9, 14)
        6 = @(8, 15)
        7 = @(8, 15)
        8 = @(8, 15)
        9 = @(9, 14)
        10 = @(9, 14)
        11 = @(10, 13)
        12 = @(10, 13)
        13 = @(9, 14)
        14 = @(9, 14)
        15 = @(10, 13)
        16 = @(10, 13)
        17 = @(11, 12)
    }
    foreach ($rowIndex in $central.Keys) {
        Set-GridRange -Grid $grid -Row $rowIndex -StartColumn $central[$rowIndex][0] -EndColumn $central[$rowIndex][1]
    }

    $leftShard = @{
        8 = @(3, 5)
        9 = @(3, 6)
        10 = @(2, 6)
        11 = @(2, 7)
        12 = @(2, 7)
        13 = @(3, 6)
        14 = @(3, 6)
        15 = @(4, 5)
    }
    foreach ($rowIndex in $leftShard.Keys) {
        Set-GridRange -Grid $grid -Row $rowIndex -StartColumn $leftShard[$rowIndex][0] -EndColumn $leftShard[$rowIndex][1]
    }

    $rightShard = @{
        9 = @(18, 20)
        10 = @(17, 20)
        11 = @(17, 21)
        12 = @(17, 21)
        13 = @(18, 21)
        14 = @(18, 20)
        15 = @(19, 20)
    }
    foreach ($rowIndex in $rightShard.Keys) {
        Set-GridRange -Grid $grid -Row $rowIndex -StartColumn $rightShard[$rowIndex][0] -EndColumn $rightShard[$rowIndex][1]
    }

    Set-GridRange -Grid $grid -Row 17 -StartColumn 5 -EndColumn 7
    Set-GridRange -Grid $grid -Row 18 -StartColumn 4 -EndColumn 8
    Set-GridRange -Grid $grid -Row 19 -StartColumn 4 -EndColumn 19
    Set-GridRange -Grid $grid -Row 20 -StartColumn 5 -EndColumn 18
    Set-GridRange -Grid $grid -Row 21 -StartColumn 8 -EndColumn 16
    return Convert-GridToStrings $grid
}

function New-SwordGrid {
    $grid = New-Grid 24

    # Broad single-edged blade with a stepped spine and a readable blade root.
    $blade = @{
        1 = @(21, 21)
        2 = @(20, 21)
        3 = @(19, 21)
        4 = @(18, 21)
        5 = @(17, 20)
        6 = @(16, 20)
        7 = @(15, 20)
        8 = @(14, 19)
        9 = @(13, 19)
        10 = @(12, 18)
        11 = @(11, 18)
        12 = @(10, 17)
        13 = @(9, 17)
        14 = @(8, 16)
        15 = @(7, 15)
    }
    foreach ($rowIndex in $blade.Keys) {
        Set-GridRange -Grid $grid -Row $rowIndex -StartColumn $blade[$rowIndex][0] -EndColumn $blade[$rowIndex][1]
    }

    # Split guard with raised shoulders around the blade root.
    Set-GridRange -Grid $grid -Row 15 -StartColumn 5 -EndColumn 9
    Set-GridRange -Grid $grid -Row 15 -StartColumn 14 -EndColumn 18
    Set-GridRange -Grid $grid -Row 16 -StartColumn 4 -EndColumn 10
    Set-GridRange -Grid $grid -Row 16 -StartColumn 13 -EndColumn 19
    Set-GridRange -Grid $grid -Row 17 -StartColumn 7 -EndColumn 15

    # Wrapped grip and a distinct metal pommel.
    Set-GridRange -Grid $grid -Row 17 -StartColumn 9 -EndColumn 12
    Set-GridRange -Grid $grid -Row 18 -StartColumn 9 -EndColumn 12
    Set-GridRange -Grid $grid -Row 19 -StartColumn 9 -EndColumn 12
    Set-GridRange -Grid $grid -Row 20 -StartColumn 8 -EndColumn 12
    Set-GridRange -Grid $grid -Row 21 -StartColumn 8 -EndColumn 13
    Set-GridRange -Grid $grid -Row 22 -StartColumn 7 -EndColumn 14
    Set-GridRange -Grid $grid -Row 23 -StartColumn 8 -EndColumn 13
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

$crystalGrid = New-CrystalGrid
$swordGrid = New-SwordGrid
$bitmap = New-Object System.Drawing.Bitmap(1320, 760)
$graphics = [System.Drawing.Graphics]::FromImage($bitmap)
$graphics.Clear([System.Drawing.Color]::White)
$graphics.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAlias
$titleFont = New-Font 30 ([System.Drawing.FontStyle]::Bold)
$captionFont = New-Font 20 ([System.Drawing.FontStyle]::Bold)
$noteFont = New-Font 14
$labelFont = New-Font 13 ([System.Drawing.FontStyle]::Bold)
$blackBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::Black)
$grayBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(90, 90, 90))
$linePen = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(210, 210, 210), 2)
try {
    $graphics.DrawString('A1 细化轮廓稿', $titleFont, $blackBrush, 48, 28)
    $graphics.DrawString('燃素晶体与燃素钢剑，提升为可直接进入游戏内图标设计的结构稿', $noteFont, $grayBrush, 50, 78)

    $graphics.DrawRectangle($linePen, 48, 132, 560, 560)
    $graphics.DrawRectangle($linePen, 656, 132, 616, 560)
    $graphics.DrawString('01  燃素晶体', $captionFont, $blackBrush, 78, 158)
    $graphics.DrawString('主晶柱、左侧晶簇、右侧晶簇、底部结晶座', $noteFont, $grayBrush, 80, 200)
    Draw-PixelGrid -Graphics $graphics -Grid $crystalGrid -OriginX 118 -OriginY 248 -CellSize 16
    $graphics.DrawString('24×24 结构稿', $noteFont, $grayBrush, 118, 650)

    $graphics.DrawString('02  燃素钢剑', $captionFont, $blackBrush, 686, 158)
    $graphics.DrawString('宽刃、刃根、分叉护手、握柄、尾钉', $noteFont, $grayBrush, 688, 200)
    Draw-PixelGrid -Graphics $graphics -Grid $swordGrid -OriginX 738 -OriginY 248 -CellSize 16
    $graphics.DrawString('24×24 结构稿', $noteFont, $grayBrush, 738, 650)

    $bitmap.Save((Join-Path $outputDirectory 'a1-detail-silhouette-sheet.png'), [System.Drawing.Imaging.ImageFormat]::Png)
}
finally {
    $titleFont.Dispose()
    $captionFont.Dispose()
    $noteFont.Dispose()
    $labelFont.Dispose()
    $blackBrush.Dispose()
    $grayBrush.Dispose()
    $linePen.Dispose()
    $graphics.Dispose()
    $bitmap.Dispose()
}

@'
# A1 细化轮廓稿说明

本稿将燃素晶体和燃素钢剑提升到 24×24 的结构草案，用于确认游戏内物品图标的识别度。

燃素晶体包含主晶柱、左右侧晶簇和底部结晶座。燃素钢剑包含剑刃、刃根、护手、握柄和尾钉。

这仍然是黑白轮廓稿，未覆盖最终纹理。轮廓通过后再进入颜色分层和材质细节。
'@ | Set-Content -Encoding UTF8 (Join-Path $outputDirectory 'A1_DETAIL_DRAFT_NOTES.md')

Write-Output "Wrote detailed A1 silhouette draft to $outputDirectory"
