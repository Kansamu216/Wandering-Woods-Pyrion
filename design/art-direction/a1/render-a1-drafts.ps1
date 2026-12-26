Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

Add-Type -AssemblyName System.Drawing

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
$outputDirectory = Join-Path $projectRoot 'design/art-direction/a1'
New-Item -ItemType Directory -Path $outputDirectory -Force | Out-Null

$silhouettes = [ordered]@{
    '01-pyrion-crystal' = @(
        '................',
        '.......##.......',
        '......####......',
        '......####......',
        '.....######.....',
        '.....######.....',
        '....########....',
        '....#####.##....',
        '....######......',
        '....####........',
        '.....##.........',
        '...####.........',
        '...##...........',
        '................',
        '................',
        '................'
    )
    '02-pyrion-steel-sword' = @(
        '..............##',
        '............####',
        '..........####..',
        '........####....',
        '......####......',
        '....####........',
        '...####.........',
        '...###..........',
        '..###...........',
        '..##............',
        '..##............',
        '.###............',
        '.###............',
        '..#.............',
        '.##.............',
        '###.............'
    )
    '03-cloudcrown-tree' = @(
        '................',
        '.....#######....',
        '...###########..',
        '..#############.',
        '.###############',
        '...############.',
        '....##########..',
        '......######....',
        '......####......',
        '.....######.....',
        '.....######.....',
        '......####......',
        '......####......',
        '.....#####......',
        '....#######.....',
        '................'
    )
    '04-golden-sod' = @(
        '................',
        '......####......',
        '.....######.....',
        '...###.####.....',
        '..############..',
        '################',
        '################',
        '################',
        '##............##',
        '##..####..##..##',
        '##..####..##..##',
        '##............##',
        '################',
        '################',
        '################',
        '################'
    )
}

$palette = @(
    [pscustomobject]@{ Name = '林影'; Hex = '#132A2A'; Role = '最深背景与轮廓边缘' }
    [pscustomobject]@{ Name = '深林'; Hex = '#173834'; Role = '森林阴影与冷色底' }
    [pscustomobject]@{ Name = '苔影'; Hex = '#285345'; Role = '苔藓阴影与叶片暗部' }
    [pscustomobject]@{ Name = '苔绿'; Hex = '#397356'; Role = '森林中间色' }
    [pscustomobject]@{ Name = '叶青'; Hex = '#8BAE51'; Role = '叶片与草皮亮部' }
    [pscustomobject]@{ Name = '树皮'; Hex = '#5A3C32'; Role = '木材基础色' }
    [pscustomobject]@{ Name = '树皮亮面'; Hex = '#9A684A'; Role = '切面与磨损木材' }
    [pscustomobject]@{ Name = '氧化铜'; Hex = '#8C5542'; Role = '旧铜与机械阴影' }
    [pscustomobject]@{ Name = '铜亮面'; Hex = '#C67A43'; Role = '铜件与暖色反光' }
    [pscustomobject]@{ Name = '燃素'; Hex = '#DDA04C'; Role = '燃素主体色' }
    [pscustomobject]@{ Name = '燃素高光'; Hex = '#FFDD54'; Role = '燃素高光与稀有提示' }
    [pscustomobject]@{ Name = '余辉'; Hex = '#FFF1A8'; Role = '极少量发光边缘' }
    [pscustomobject]@{ Name = '土层'; Hex = '#4A3834'; Role = '草皮侧面与潮湿土壤' }
    [pscustomobject]@{ Name = '石灰'; Hex = '#756A63'; Role = '石材与机械中性面' }
)

function Convert-HexToColor {
    param([Parameter(Mandatory)][string]$Hex)
    return [System.Drawing.ColorTranslator]::FromHtml($Hex)
}

function Draw-PixelGrid {
    param(
        [Parameter(Mandatory)][System.Drawing.Graphics]$Graphics,
        [Parameter(Mandatory)][string[]]$Grid,
        [Parameter(Mandatory)][int]$OriginX,
        [Parameter(Mandatory)][int]$OriginY,
        [Parameter(Mandatory)][int]$CellSize
    )

    $gridPen = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(225, 225, 225), 1)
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

function Save-SilhouetteSheet {
    $bitmap = New-Object System.Drawing.Bitmap(1360, 650)
    $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
    $graphics.Clear([System.Drawing.Color]::White)
    $graphics.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAlias
    $titleFont = New-Font 28 ([System.Drawing.FontStyle]::Bold)
    $captionFont = New-Font 18 ([System.Drawing.FontStyle]::Bold)
    $noteFont = New-Font 13
    $blackBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::Black)
    $grayBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(95, 95, 95))
    try {
        $graphics.DrawString('A1 黑白轮廓稿', $titleFont, $blackBrush, 48, 28)
        $graphics.DrawString('手工像素方向，先确认轮廓与识别度，再进入上色和建模', $noteFont, $grayBrush, 50, 76)
        $panelWidth = 310
        $panelTop = 132
        $cellSize = 18
        $panelIndex = 0
        foreach ($entry in $silhouettes.GetEnumerator()) {
            $panelLeft = 44 + $panelIndex * $panelWidth
            $panelPen = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(215, 215, 215), 2)
            try {
                $graphics.DrawRectangle($panelPen, $panelLeft, $panelTop, 270, 405)
            }
            finally {
                $panelPen.Dispose()
            }
            $caption = switch ($entry.Key) {
                '01-pyrion-crystal' { '01  燃素晶体' }
                '02-pyrion-steel-sword' { '02  燃素钢剑' }
                '03-cloudcrown-tree' { '03  云冠树' }
                '04-golden-sod' { '04  金色草皮' }
            }
            $graphics.DrawString($caption, $captionFont, $blackBrush, $panelLeft + 18, $panelTop + 18)
            Draw-PixelGrid -Graphics $graphics -Grid $entry.Value -OriginX ($panelLeft + 35) -OriginY ($panelTop + 70) -CellSize $cellSize
            $graphics.DrawString('16×16 轮廓草案', $noteFont, $grayBrush, $panelLeft + 18, $panelTop + 370)
            $panelIndex++
        }
        $bitmap.Save((Join-Path $outputDirectory 'a1-silhouette-sheet.png'), [System.Drawing.Imaging.ImageFormat]::Png)
    }
    finally {
        $titleFont.Dispose()
        $captionFont.Dispose()
        $noteFont.Dispose()
        $blackBrush.Dispose()
        $grayBrush.Dispose()
        $graphics.Dispose()
        $bitmap.Dispose()
    }
}

function Save-PaletteBoard {
    $bitmap = New-Object System.Drawing.Bitmap(1360, 760)
    $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
    $graphics.Clear([System.Drawing.Color]::FromArgb(245, 242, 235))
    $graphics.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAlias
    $titleFont = New-Font 28 ([System.Drawing.FontStyle]::Bold)
    $nameFont = New-Font 16 ([System.Drawing.FontStyle]::Bold)
    $hexFont = New-Font 12
    $roleFont = New-Font 12
    $darkBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(30, 29, 27))
    $mutedBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(95, 89, 80))
    try {
        $graphics.DrawString('A1 配色板', $titleFont, $darkBrush, 48, 28)
        $graphics.DrawString('限制颜色数量，保持森林冷色与燃素暖光的明确关系', $roleFont, $mutedBrush, 50, 76)
        $swatchWidth = 286
        $swatchHeight = 118
        $startX = 48
        $startY = 132
        for ($index = 0; $index -lt $palette.Count; $index++) {
            $column = $index % 4
            $row = [math]::Floor($index / 4)
            $left = $startX + $column * ($swatchWidth + 18)
            $top = $startY + $row * ($swatchHeight + 18)
            $color = Convert-HexToColor $palette[$index].Hex
            $brush = New-Object System.Drawing.SolidBrush($color)
            $border = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(210, 204, 194), 1)
            try {
                $graphics.FillRectangle($brush, $left, $top, $swatchWidth, 62)
                $graphics.DrawRectangle($border, $left, $top, $swatchWidth, 62)
            }
            finally {
                $brush.Dispose()
                $border.Dispose()
            }
            $textColor = if ($color.GetBrightness() -lt 0.48) { [System.Drawing.Color]::White } else { [System.Drawing.Color]::FromArgb(30, 29, 27) }
            $textBrush = New-Object System.Drawing.SolidBrush($textColor)
            try {
                $graphics.DrawString($palette[$index].Name, $nameFont, $textBrush, $left + 12, $top + 10)
                $graphics.DrawString($palette[$index].Hex, $hexFont, $textBrush, $left + 12, $top + 37)
            }
            finally {
                $textBrush.Dispose()
            }
            $graphics.DrawString($palette[$index].Role, $roleFont, $darkBrush, $left, $top + 72)
        }
        $graphics.DrawString('使用原则', $nameFont, $darkBrush, 48, 628)
        $graphics.DrawString('每个资产先选基础色、阴影色、亮面色和少量高光。燃素高光与余辉只出现在功能区域和叙事重点。', $roleFont, $mutedBrush, 48, 665)
        $bitmap.Save((Join-Path $outputDirectory 'a1-palette-board.png'), [System.Drawing.Imaging.ImageFormat]::Png)
    }
    finally {
        $titleFont.Dispose()
        $nameFont.Dispose()
        $hexFont.Dispose()
        $roleFont.Dispose()
        $darkBrush.Dispose()
        $mutedBrush.Dispose()
        $graphics.Dispose()
        $bitmap.Dispose()
    }
}

Save-SilhouetteSheet
Save-PaletteBoard

$palette | ConvertTo-Json -Depth 3 | Set-Content -Encoding UTF8 (Join-Path $outputDirectory 'a1-palette.json')

@'
# A1 草案说明

这两张图是美术重制的第一轮黑白轮廓稿和限制配色板。轮廓稿用于确认形状识别度，配色板用于确认森林冷色、木材中性色和燃素暖光之间的关系。

当前草案没有覆盖游戏内最终纹理。下一步需要根据评审意见调整轮廓，再把通过的轮廓分别落实到方块、物品、模型和游戏内截图。
'@ | Set-Content -Encoding UTF8 (Join-Path $outputDirectory 'A1_DRAFT_NOTES.md')

Write-Output "Wrote A1 drafts to $outputDirectory"
