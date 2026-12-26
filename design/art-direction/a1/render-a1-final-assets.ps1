Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

Add-Type -AssemblyName System.Drawing

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
$resourceRoot = Join-Path $projectRoot 'src/main/resources/assets/pyrion'
$outputDirectory = Join-Path $projectRoot 'design/art-direction/a1'
New-Item -ItemType Directory -Path $outputDirectory -Force | Out-Null

$palette = @{
    K = [System.Drawing.Color]::FromArgb(255, 19, 42, 42)      # 林影
    D = [System.Drawing.Color]::FromArgb(255, 23, 56, 52)      # 深林
    M = [System.Drawing.Color]::FromArgb(255, 40, 83, 69)      # 苔影
    G = [System.Drawing.Color]::FromArgb(255, 57, 115, 86)     # 苔绿
    L = [System.Drawing.Color]::FromArgb(255, 139, 174, 81)    # 叶青
    B = [System.Drawing.Color]::FromArgb(255, 90, 60, 50)      # 树皮
    W = [System.Drawing.Color]::FromArgb(255, 154, 104, 74)    # 树皮亮面
    C = [System.Drawing.Color]::FromArgb(255, 140, 85, 66)     # 氧化铜
    A = [System.Drawing.Color]::FromArgb(255, 198, 122, 67)    # 铜亮面
    O = [System.Drawing.Color]::FromArgb(255, 221, 160, 76)    # 燃素
    Y = [System.Drawing.Color]::FromArgb(255, 255, 221, 84)    # 燃素高光
    H = [System.Drawing.Color]::FromArgb(255, 255, 241, 168)   # 余辉
    T = [System.Drawing.Color]::FromArgb(255, 74, 56, 52)      # 土层
    P = [System.Drawing.Color]::FromArgb(255, 117, 106, 99)    # 石灰
    Q = [System.Drawing.Color]::FromArgb(255, 27, 37, 37)      # 黑铁
    S = [System.Drawing.Color]::FromArgb(255, 126, 140, 134)   # 燃素钢
    I = [System.Drawing.Color]::FromArgb(255, 192, 208, 188)   # 燃素钢亮面
    R = [System.Drawing.Color]::FromArgb(255, 48, 42, 39)      # 握柄暗色
    X = [System.Drawing.Color]::FromArgb(255, 111, 72, 52)    # 握柄包裹
    N = [System.Drawing.Color]::FromArgb(255, 65, 52, 43)      # 岩石暗部
    U = [System.Drawing.Color]::FromArgb(255, 87, 78, 68)      # 岩石面
}

function New-Canvas {
    param([int]$Size = 16)
    $canvas = [System.Collections.Generic.List[char[]]]::new()
    for ($rowIndex = 0; $rowIndex -lt $Size; $rowIndex++) {
        $canvas.Add([char[]]('.' * $Size))
    }
    return $canvas
}

function Set-Cell {
    param(
        [Parameter(Mandatory)][System.Collections.Generic.List[char[]]]$Canvas,
        [Parameter(Mandatory)][int]$Column,
        [Parameter(Mandatory)][int]$Row,
        [Parameter(Mandatory)][char]$Code
    )
    if ($Row -ge 0 -and $Row -lt $Canvas.Count -and $Column -ge 0 -and $Column -lt $Canvas[$Row].Length) {
        $Canvas[$Row][$Column] = $Code
    }
}

function Set-Range {
    param(
        [Parameter(Mandatory)][System.Collections.Generic.List[char[]]]$Canvas,
        [Parameter(Mandatory)][int]$Row,
        [Parameter(Mandatory)][int]$StartColumn,
        [Parameter(Mandatory)][int]$EndColumn,
        [Parameter(Mandatory)][char]$Code
    )
    for ($columnIndex = $StartColumn; $columnIndex -le $EndColumn; $columnIndex++) {
        Set-Cell -Canvas $Canvas -Column $columnIndex -Row $Row -Code $Code
    }
}

function Fill-Canvas {
    param(
        [Parameter(Mandatory)][System.Collections.Generic.List[char[]]]$Canvas,
        [Parameter(Mandatory)][char]$Code
    )
    for ($rowIndex = 0; $rowIndex -lt $Canvas.Count; $rowIndex++) {
        Set-Range -Canvas $Canvas -Row $rowIndex -StartColumn 0 -EndColumn ($Canvas[$rowIndex].Length - 1) -Code $Code
    }
}

function Write-Texture {
    param(
        [Parameter(Mandatory)][System.Collections.Generic.List[char[]]]$Canvas,
        [Parameter(Mandatory)][string]$RelativePath
    )
    $absolutePath = Join-Path $resourceRoot $RelativePath
    New-Item -ItemType Directory -Path (Split-Path -Parent $absolutePath) -Force | Out-Null
    $bitmap = New-Object System.Drawing.Bitmap(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    try {
        for ($rowIndex = 0; $rowIndex -lt 16; $rowIndex++) {
            for ($columnIndex = 0; $columnIndex -lt 16; $columnIndex++) {
                $code = $Canvas[$rowIndex][$columnIndex]
                if ($code -eq '.') {
                    $bitmap.SetPixel($columnIndex, $rowIndex, [System.Drawing.Color]::FromArgb(0, 0, 0, 0))
                }
                else {
                    $bitmap.SetPixel($columnIndex, $rowIndex, $palette[[string]$code])
                }
            }
        }
        $bitmap.Save($absolutePath, [System.Drawing.Imaging.ImageFormat]::Png)
    }
    finally {
        $bitmap.Dispose()
    }
}

function New-PyrionCrystal {
    $canvas = New-Canvas

    # Silhouette of the central shard.
    Set-Cell $canvas 7 1 'K'
    Set-Range $canvas 2 6 8 'K'
    Set-Range $canvas 3 5 9 'K'
    Set-Range $canvas 4 5 9 'K'
    Set-Range $canvas 5 4 10 'K'
    Set-Range $canvas 6 4 10 'K'
    Set-Range $canvas 7 5 10 'K'
    Set-Range $canvas 8 5 9 'K'
    Set-Range $canvas 9 6 9 'K'
    Set-Range $canvas 10 6 8 'K'
    Set-Range $canvas 11 5 9 'K'
    Set-Range $canvas 12 5 9 'K'

    # Side shards.
    Set-Cell $canvas 3 7 'K'
    Set-Range $canvas 8 3 5 'K'
    Set-Range $canvas 9 2 5 'K'
    Set-Range $canvas 10 2 5 'K'
    Set-Range $canvas 11 3 5 'K'
    Set-Range $canvas 12 3 4 'K'
    Set-Range $canvas 13 4 4 'K'

    Set-Cell $canvas 11 5 'K'
    Set-Range $canvas 6 10 12 'K'
    Set-Range $canvas 7 9 12 'K'
    Set-Range $canvas 8 9 13 'K'
    Set-Range $canvas 9 10 13 'K'
    Set-Range $canvas 10 10 12 'K'
    Set-Range $canvas 11 10 12 'K'

    # Crystallized base.
    Set-Range $canvas 12 4 11 'K'
    Set-Range $canvas 13 3 12 'K'
    Set-Range $canvas 14 4 11 'K'

    # Central shard fills.
    Set-Cell $canvas 7 2 'Y'
    Set-Range $canvas 3 6 7 'O'
    Set-Cell $canvas 8 3 'Y'
    Set-Range $canvas 4 6 8 'O'
    Set-Cell $canvas 5 4 'Y'
    Set-Range $canvas 5 5 8 'O'
    Set-Cell $canvas 9 5 'Y'
    Set-Range $canvas 6 5 8 'O'
    Set-Range $canvas 7 6 9 'O'
    Set-Cell $canvas 7 7 'Y'
    Set-Range $canvas 8 6 8 'O'
    Set-Range $canvas 9 7 8 'D'
    Set-Range $canvas 10 7 8 'O'
    Set-Range $canvas 11 6 8 'D'
    Set-Range $canvas 12 6 8 'O'

    # Side shard fills.
    Set-Cell $canvas 3 8 'Y'
    Set-Range $canvas 9 3 4 'O'
    Set-Cell $canvas 10 3 'Y'
    Set-Range $canvas 11 3 4 'O'
    Set-Cell $canvas 12 3 'D'
    Set-Cell $canvas 13 4 'O'

    Set-Cell $canvas 11 6 'Y'
    Set-Range $canvas 7 10 11 'O'
    Set-Range $canvas 8 10 12 'O'
    Set-Cell $canvas 8 10 'Y'
    Set-Range $canvas 9 11 12 'D'
    Set-Range $canvas 10 11 11 'O'

    # Base and a small reflected glint.
    Set-Range $canvas 12 5 10 'D'
    Set-Range $canvas 13 4 11 'O'
    Set-Range $canvas 14 5 10 'C'
    Set-Cell $canvas 13 5 'Y'
    Set-Cell $canvas 13 9 'Y'
    Set-Cell $canvas 12 7 'H'

    return $canvas
}

function New-PyrionOre {
    param([int]$Variant, [bool]$Rich)
    $canvas = New-Canvas
    if ($Rich) {
        Fill-Canvas $canvas 'U'
    }
    else {
        Fill-Canvas $canvas 'N'
    }

    $rockCodes = if ($Rich) { @('P', 'U', 'N') } else { @('N', 'U', 'T') }
    $mottles = @(
        @(0, 0, 2, 1, 0),
        @(4, 1, 2, 2, 1),
        @(10, 0, 3, 1, 2),
        @(13, 3, 2, 2, 0),
        @(1, 5, 2, 2, 1),
        @(5, 6, 3, 1, 2),
        @(11, 6, 2, 2, 0),
        @(14, 8, 2, 3, 1),
        @(0, 10, 3, 2, 2),
        @(5, 11, 2, 3, 0),
        @(10, 10, 3, 2, 1),
        @(13, 13, 3, 2, 2)
    )
    foreach ($mottle in $mottles) {
        $mottleCode = [char]$rockCodes[$mottle[4]]
        for ($rowIndex = $mottle[1]; $rowIndex -lt ($mottle[1] + $mottle[3]); $rowIndex++) {
            Set-Range -Canvas $canvas -Row $rowIndex -StartColumn $mottle[0] -EndColumn ($mottle[0] + $mottle[2] - 1) -Code $mottleCode
        }
    }

    $clusterSets = @(
        @(@(2, 2), @(3, 2), @(3, 3), @(4, 3)),
        @(@(9, 3), @(10, 3), @(10, 4), @(11, 4)),
        @(@(5, 8), @(6, 8), @(6, 9), @(7, 9), @(7, 10)),
        @(@(12, 10), @(13, 10), @(12, 11), @(13, 11)),
        @(@(2, 13), @(3, 13), @(3, 12))
    )
    $selectedClusters = if ($Variant -eq 0) { $clusterSets[0..3] } elseif ($Variant -eq 1) { $clusterSets[1..4] } else { $clusterSets[0, 2, 4] }
    foreach ($cluster in $selectedClusters) {
        foreach ($point in $cluster) {
            Set-Cell $canvas $point[0] $point[1] 'K'
        }
        $firstPoint = $cluster[0]
        Set-Cell $canvas ($firstPoint[0] + 1) $firstPoint[1] 'O'
        if ($cluster.Count -gt 2) {
            $lastPoint = $cluster[$cluster.Count - 1]
            Set-Cell $canvas $lastPoint[0] $lastPoint[1] 'Y'
        }
    }
    return $canvas
}

function New-Sword {
    $canvas = New-Canvas

    # Dark outer silhouette.
    Set-Cell $canvas 12 1 'Q'
    Set-Range $canvas 2 11 12 'Q'
    Set-Range $canvas 3 10 12 'Q'
    Set-Range $canvas 4 9 11 'Q'
    Set-Range $canvas 5 8 11 'Q'
    Set-Range $canvas 6 7 10 'Q'
    Set-Range $canvas 7 6 10 'Q'
    Set-Range $canvas 8 5 9 'Q'
    Set-Range $canvas 9 4 8 'Q'
    Set-Range $canvas 10 3 7 'Q'

    # Blade face, with a warm spine inset.
    Set-Cell $canvas 12 2 'I'
    Set-Range $canvas 3 11 11 'S'
    Set-Cell $canvas 12 3 'I'
    Set-Range $canvas 4 10 10 'S'
    Set-Cell $canvas 10 4 'I'
    Set-Range $canvas 5 9 10 'S'
    Set-Cell $canvas 9 5 'I'
    Set-Range $canvas 6 8 9 'S'
    Set-Cell $canvas 8 6 'I'
    Set-Range $canvas 7 7 9 'S'
    Set-Cell $canvas 7 7 'I'
    Set-Range $canvas 8 6 8 'S'
    Set-Cell $canvas 6 8 'I'
    Set-Range $canvas 9 5 7 'S'
    Set-Cell $canvas 5 9 'I'
    Set-Range $canvas 10 4 6 'S'
    Set-Cell $canvas 4 10 'I'
    Set-Cell $canvas 5 8 'O'
    Set-Cell $canvas 6 7 'Y'
    Set-Cell $canvas 7 6 'O'

    # Angular copper guard.
    Set-Range $canvas 9 2 7 'Q'
    Set-Range $canvas 10 2 8 'Q'
    Set-Range $canvas 11 3 8 'Q'
    Set-Range $canvas 9 3 6 'A'
    Set-Range $canvas 10 3 7 'C'
    Set-Range $canvas 11 4 7 'A'
    Set-Cell $canvas 10 5 'Y'

    # Grip continues down-left.
    Set-Cell $canvas 11 3 'R'
    Set-Range $canvas 12 2 4 'R'
    Set-Range $canvas 13 1 3 'R'
    Set-Range $canvas 14 1 2 'R'
    Set-Range $canvas 15 0 2 'Q'
    Set-Cell $canvas 12 3 'X'
    Set-Cell $canvas 13 2 'X'
    Set-Cell $canvas 14 1 'X'
    Set-Range $canvas 15 1 2 'A'

    return $canvas
}

function New-CloudcrownLog {
    param([string]$Variant)
    $canvas = New-Canvas
    Fill-Canvas $canvas 'B'

    # Broad hand-cut vertical grain.
    Set-Range $canvas 0 1 2 'W'
    Set-Range $canvas 1 1 2 'W'
    Set-Range $canvas 2 2 3 'W'
    Set-Range $canvas 3 2 3 'W'
    Set-Range $canvas 4 3 4 'W'
    Set-Range $canvas 5 3 4 'W'
    Set-Range $canvas 6 4 4 'W'
    Set-Range $canvas 7 4 5 'W'
    Set-Range $canvas 8 4 5 'W'
    Set-Range $canvas 9 3 4 'W'
    Set-Range $canvas 10 3 4 'W'
    Set-Range $canvas 11 2 3 'W'
    Set-Range $canvas 12 2 3 'W'
    Set-Range $canvas 13 1 2 'W'
    Set-Range $canvas 14 1 2 'W'
    Set-Range $canvas 15 0 1 'W'

    Set-Range $canvas 0 6 6 'T'
    Set-Range $canvas 1 6 6 'T'
    Set-Range $canvas 2 7 7 'T'
    Set-Range $canvas 3 7 7 'T'
    Set-Range $canvas 4 8 8 'T'
    Set-Range $canvas 5 8 8 'T'
    Set-Range $canvas 6 8 9 'T'
    Set-Range $canvas 7 8 9 'T'
    Set-Range $canvas 8 7 8 'T'
    Set-Range $canvas 9 7 8 'T'
    Set-Range $canvas 10 6 7 'T'
    Set-Range $canvas 11 6 7 'T'
    Set-Range $canvas 12 5 6 'T'
    Set-Range $canvas 13 5 6 'T'
    Set-Range $canvas 14 4 5 'T'
    Set-Range $canvas 15 4 5 'T'

    if ($Variant -eq 'furrow') {
        Set-Range $canvas 0 11 12 'K'
        Set-Range $canvas 1 11 12 'K'
        Set-Range $canvas 2 10 11 'K'
        Set-Range $canvas 3 10 11 'K'
        Set-Range $canvas 4 9 10 'K'
        Set-Range $canvas 5 9 10 'K'
        Set-Range $canvas 6 8 9 'K'
        Set-Range $canvas 7 8 9 'K'
        Set-Range $canvas 8 9 10 'K'
        Set-Range $canvas 9 9 10 'K'
        Set-Range $canvas 10 10 11 'K'
        Set-Range $canvas 11 10 11 'K'
        Set-Range $canvas 12 11 12 'K'
        Set-Range $canvas 13 11 12 'K'
        Set-Range $canvas 14 12 13 'K'
        Set-Range $canvas 15 12 13 'K'
    }
    elseif ($Variant -eq 'ridge') {
        Set-Range $canvas 0 5 6 'A'
        Set-Range $canvas 1 5 6 'A'
        Set-Range $canvas 2 5 6 'A'
        Set-Range $canvas 3 5 6 'A'
        Set-Range $canvas 4 5 6 'A'
        Set-Range $canvas 5 5 6 'A'
        Set-Range $canvas 6 5 6 'A'
        Set-Range $canvas 7 5 6 'A'
        Set-Range $canvas 8 5 6 'A'
        Set-Range $canvas 9 5 6 'A'
        Set-Range $canvas 10 5 6 'A'
        Set-Range $canvas 11 5 6 'A'
        Set-Range $canvas 12 5 6 'A'
        Set-Range $canvas 13 5 6 'A'
        Set-Range $canvas 14 5 6 'A'
        Set-Range $canvas 15 5 6 'A'
    }
    elseif ($Variant -eq 'split') {
        Set-Cell $canvas 9 0 'K'
        Set-Cell $canvas 9 1 'K'
        Set-Cell $canvas 8 2 'K'
        Set-Cell $canvas 8 3 'K'
        Set-Cell $canvas 7 4 'K'
        Set-Cell $canvas 7 5 'K'
        Set-Cell $canvas 6 6 'K'
        Set-Cell $canvas 6 7 'K'
        Set-Cell $canvas 5 8 'K'
        Set-Cell $canvas 5 9 'K'
        Set-Cell $canvas 4 10 'K'
        Set-Cell $canvas 4 11 'K'
        Set-Cell $canvas 3 12 'K'
        Set-Cell $canvas 3 13 'K'
        Set-Cell $canvas 2 14 'K'
        Set-Cell $canvas 2 15 'K'
    }
    elseif ($Variant -eq 'lichen') {
        Set-Cell $canvas 1 2 'G'
        Set-Cell $canvas 2 2 'L'
        Set-Cell $canvas 2 3 'G'
        Set-Cell $canvas 12 5 'M'
        Set-Cell $canvas 13 5 'G'
        Set-Cell $canvas 12 6 'L'
        Set-Cell $canvas 13 6 'G'
        Set-Cell $canvas 10 12 'M'
        Set-Cell $canvas 11 12 'G'
        Set-Cell $canvas 10 13 'G'
    }

    return $canvas
}

function New-CloudcrownLogTop {
    $canvas = New-Canvas
    Fill-Canvas $canvas 'B'
    Set-Range $canvas 1 5 10 'W'
    Set-Range $canvas 2 4 11 'W'
    Set-Range $canvas 3 3 12 'W'
    Set-Range $canvas 4 2 5 'W'
    Set-Range $canvas 4 10 13 'W'
    Set-Range $canvas 5 2 4 'W'
    Set-Range $canvas 5 11 13 'W'
    Set-Range $canvas 6 1 3 'W'
    Set-Range $canvas 6 12 14 'W'
    Set-Range $canvas 7 1 2 'W'
    Set-Range $canvas 7 13 14 'W'
    Set-Range $canvas 8 1 2 'W'
    Set-Range $canvas 8 13 14 'W'
    Set-Range $canvas 9 1 3 'W'
    Set-Range $canvas 9 12 14 'W'
    Set-Range $canvas 10 2 4 'W'
    Set-Range $canvas 10 11 13 'W'
    Set-Range $canvas 11 2 5 'W'
    Set-Range $canvas 11 10 13 'W'
    Set-Range $canvas 12 3 12 'W'
    Set-Range $canvas 13 4 11 'W'
    Set-Range $canvas 14 5 10 'W'

    Set-Range $canvas 4 6 9 'T'
    Set-Range $canvas 5 5 10 'T'
    Set-Range $canvas 6 4 11 'T'
    Set-Range $canvas 7 4 11 'T'
    Set-Range $canvas 8 4 11 'T'
    Set-Range $canvas 9 5 10 'T'
    Set-Range $canvas 10 6 9 'T'
    Set-Range $canvas 6 6 9 'B'
    Set-Range $canvas 7 5 10 'B'
    Set-Range $canvas 8 5 10 'B'
    Set-Range $canvas 9 6 9 'B'
    Set-Range $canvas 7 7 8 'A'
    Set-Cell $canvas 7 7 'C'
    Set-Cell $canvas 8 8 'C'
    return $canvas
}

function New-CloudcrownPlanks {
    $canvas = New-Canvas
    Fill-Canvas $canvas 'W'
    Set-Range $canvas 0 0 15 'B'
    Set-Range $canvas 1 0 15 'B'
    Set-Range $canvas 5 0 15 'B'
    Set-Range $canvas 6 0 15 'B'
    Set-Range $canvas 10 0 15 'B'
    Set-Range $canvas 11 0 15 'B'
    Set-Range $canvas 15 0 15 'B'
    Set-Cell $canvas 3 2 'T'
    Set-Cell $canvas 4 2 'T'
    Set-Cell $canvas 11 2 'T'
    Set-Cell $canvas 12 2 'T'
    Set-Cell $canvas 2 8 'T'
    Set-Cell $canvas 3 8 'T'
    Set-Cell $canvas 9 8 'T'
    Set-Cell $canvas 10 8 'T'
    Set-Cell $canvas 5 13 'T'
    Set-Cell $canvas 6 13 'T'
    Set-Cell $canvas 13 13 'T'
    Set-Cell $canvas 14 13 'T'
    return $canvas
}

function New-CloudcrownLeaves {
    param([string]$Variant)
    $canvas = New-Canvas

    # Irregular cutout mass with a cold forest base.
    $mass = @(
        @(4, 1, 7, 2),
        @(2, 3, 11, 3),
        @(1, 6, 13, 5),
        @(2, 11, 11, 3),
        @(4, 14, 7, 1)
    )
    foreach ($rowBlock in $mass) {
        for ($rowIndex = $rowBlock[1]; $rowIndex -lt ($rowBlock[1] + $rowBlock[3]); $rowIndex++) {
            Set-Range -Canvas $canvas -Row $rowIndex -StartColumn $rowBlock[0] -EndColumn ($rowBlock[0] + $rowBlock[2] - 1) -Code 'D'
        }
    }

    # Leaf clusters.
    Set-Range $canvas 2 5 7 'G'
    Set-Range $canvas 3 3 5 'M'
    Set-Range $canvas 3 8 10 'G'
    Set-Range $canvas 4 4 6 'L'
    Set-Range $canvas 4 10 12 'M'
    Set-Range $canvas 5 2 4 'G'
    Set-Range $canvas 5 6 8 'M'
    Set-Range $canvas 6 5 7 'L'
    Set-Range $canvas 6 9 11 'G'
    Set-Range $canvas 7 2 4 'M'
    Set-Range $canvas 7 7 9 'G'
    Set-Range $canvas 8 10 12 'L'
    Set-Range $canvas 9 4 6 'G'
    Set-Range $canvas 9 8 10 'M'
    Set-Range $canvas 10 2 4 'L'
    Set-Range $canvas 10 6 8 'G'
    Set-Range $canvas 11 9 11 'M'
    Set-Range $canvas 12 4 6 'G'
    Set-Range $canvas 12 7 9 'L'
    Set-Range $canvas 13 5 7 'M'

    if ($Variant -eq 'bud') {
        Set-Cell $canvas 6 3 'O'
        Set-Cell $canvas 7 3 'Y'
        Set-Cell $canvas 11 6 'O'
        Set-Cell $canvas 12 6 'Y'
        Set-Cell $canvas 4 10 'O'
        Set-Cell $canvas 5 10 'Y'
    }
    elseif ($Variant -eq 'shade') {
        Set-Range $canvas 3 3 12 'M'
        Set-Range $canvas 8 2 13 'M'
        Set-Cell $canvas 5 4 'G'
        Set-Cell $canvas 10 9 'G'
    }
    elseif ($Variant -eq 'spray') {
        Set-Cell $canvas 2 1 'G'
        Set-Cell $canvas 3 1 'L'
        Set-Cell $canvas 12 2 'G'
        Set-Cell $canvas 13 2 'L'
        Set-Cell $canvas 1 8 'G'
        Set-Cell $canvas 2 8 'L'
        Set-Cell $canvas 13 11 'G'
        Set-Cell $canvas 14 11 'L'
    }

    # Small negative spaces preserve a blocky leaf silhouette.
    Set-Cell $canvas 1 3 '.'
    Set-Cell $canvas 14 4 '.'
    Set-Cell $canvas 0 7 '.'
    Set-Cell $canvas 15 8 '.'
    Set-Cell $canvas 2 13 '.'
    Set-Cell $canvas 13 14 '.'
    return $canvas
}

function New-CloudcrownSapling {
    $canvas = New-Canvas
    Set-Cell $canvas 7 1 'G'
    Set-Range $canvas 2 6 8 'G'
    Set-Range $canvas 3 5 9 'M'
    Set-Range $canvas 4 4 10 'G'
    Set-Cell $canvas 5 4 'L'
    Set-Cell $canvas 5 9 'L'
    Set-Range $canvas 6 7 8 'B'
    Set-Range $canvas 7 6 9 'B'
    Set-Range $canvas 8 6 9 'W'
    Set-Range $canvas 9 7 8 'B'
    Set-Range $canvas 10 6 9 'B'
    Set-Range $canvas 11 5 10 'W'
    Set-Range $canvas 12 5 10 'B'
    Set-Range $canvas 13 4 11 'B'
    Set-Range $canvas 14 3 12 'B'
    Set-Range $canvas 15 5 10 'T'
    return $canvas
}

function New-GoldenSodTop {
    $canvas = New-Canvas
    Fill-Canvas $canvas 'O'
    Set-Range $canvas 0 0 15 'Y'
    Set-Range $canvas 1 1 4 'Y'
    Set-Range $canvas 1 9 12 'A'
    Set-Range $canvas 2 3 5 'A'
    Set-Range $canvas 2 11 14 'Y'
    Set-Range $canvas 3 0 1 'A'
    Set-Range $canvas 3 6 8 'Y'
    Set-Range $canvas 4 4 6 'A'
    Set-Range $canvas 4 13 15 'A'
    Set-Range $canvas 5 1 3 'Y'
    Set-Range $canvas 5 8 10 'A'
    Set-Range $canvas 6 5 7 'Y'
    Set-Range $canvas 6 12 14 'Y'
    Set-Range $canvas 7 2 4 'A'
    Set-Range $canvas 7 9 11 'Y'
    Set-Range $canvas 8 0 2 'Y'
    Set-Range $canvas 8 6 8 'A'
    Set-Range $canvas 9 11 13 'Y'
    Set-Range $canvas 10 3 5 'A'
    Set-Range $canvas 10 8 10 'Y'
    Set-Range $canvas 11 13 15 'A'
    Set-Range $canvas 12 1 3 'Y'
    Set-Range $canvas 12 6 8 'A'
    Set-Range $canvas 13 10 12 'Y'
    Set-Range $canvas 14 4 6 'A'
    Set-Range $canvas 14 14 15 'Y'
    Set-Range $canvas 15 0 15 'A'
    Set-Cell $canvas 5 5 'H'
    Set-Cell $canvas 10 10 'H'
    Set-Cell $canvas 13 2 'H'
    return $canvas
}

function New-GoldenSodSide {
    $canvas = New-Canvas
    Fill-Canvas $canvas 'T'
    Set-Range $canvas 0 0 15 'O'
    Set-Range $canvas 1 0 15 'Y'
    Set-Range $canvas 2 1 3 'A'
    Set-Range $canvas 2 6 8 'O'
    Set-Range $canvas 2 12 14 'A'
    Set-Range $canvas 3 0 2 'O'
    Set-Range $canvas 3 5 6 'Y'
    Set-Range $canvas 3 10 12 'O'
    Set-Range $canvas 4 2 4 'B'
    Set-Range $canvas 4 8 9 'B'
    Set-Range $canvas 4 13 15 'B'
    Set-Range $canvas 5 0 1 'B'
    Set-Range $canvas 5 5 7 'T'
    Set-Range $canvas 5 11 13 'B'
    Set-Range $canvas 6 3 5 'B'
    Set-Range $canvas 6 9 10 'U'
    Set-Range $canvas 6 14 15 'B'
    Set-Range $canvas 7 1 3 'T'
    Set-Range $canvas 7 7 9 'B'
    Set-Range $canvas 7 12 14 'U'
    Set-Range $canvas 8 4 5 'B'
    Set-Range $canvas 8 10 12 'T'
    Set-Range $canvas 8 15 15 'B'
    Set-Range $canvas 9 0 2 'U'
    Set-Range $canvas 9 6 8 'B'
    Set-Range $canvas 9 13 14 'T'
    Set-Range $canvas 10 2 4 'T'
    Set-Range $canvas 10 9 10 'U'
    Set-Range $canvas 10 14 15 'B'
    Set-Range $canvas 11 1 2 'B'
    Set-Range $canvas 11 6 8 'T'
    Set-Range $canvas 11 12 14 'U'
    Set-Range $canvas 12 3 5 'B'
    Set-Range $canvas 12 9 11 'T'
    Set-Range $canvas 13 0 1 'U'
    Set-Range $canvas 13 6 7 'B'
    Set-Range $canvas 13 13 15 'T'
    Set-Range $canvas 14 2 4 'T'
    Set-Range $canvas 14 9 11 'B'
    Set-Range $canvas 15 5 7 'U'
    Set-Range $canvas 15 12 14 'T'
    return $canvas
}

Write-Texture -Canvas (New-PyrionCrystal) -RelativePath 'textures/item/pyrion_crystal.png'
Write-Texture -Canvas (New-PyrionOre -Variant 0 -Rich $false) -RelativePath 'textures/block/pyrion_ore.png'
Write-Texture -Canvas (New-PyrionOre -Variant 1 -Rich $false) -RelativePath 'textures/block/pyrion_ore_1.png'
Write-Texture -Canvas (New-PyrionOre -Variant 2 -Rich $false) -RelativePath 'textures/block/pyrion_ore_2.png'
Write-Texture -Canvas (New-PyrionOre -Variant 0 -Rich $true) -RelativePath 'textures/block/rich_pyrion_ore.png'
Write-Texture -Canvas (New-PyrionOre -Variant 1 -Rich $true) -RelativePath 'textures/block/rich_pyrion_ore_1.png'
Write-Texture -Canvas (New-PyrionOre -Variant 2 -Rich $true) -RelativePath 'textures/block/rich_pyrion_ore_2.png'
Write-Texture -Canvas (New-Sword) -RelativePath 'textures/item/pyrion_steel_sword.png'

Write-Texture -Canvas (New-CloudcrownLog -Variant 'base') -RelativePath 'textures/block/cloudcrown_log.png'
Write-Texture -Canvas (New-CloudcrownLogTop) -RelativePath 'textures/block/cloudcrown_log_top.png'
Write-Texture -Canvas (New-CloudcrownLog -Variant 'furrow') -RelativePath 'textures/block/cloudcrown_log_furrow.png'
Write-Texture -Canvas (New-CloudcrownLog -Variant 'ridge') -RelativePath 'textures/block/cloudcrown_log_ridge.png'
Write-Texture -Canvas (New-CloudcrownLog -Variant 'split') -RelativePath 'textures/block/cloudcrown_log_split.png'
Write-Texture -Canvas (New-CloudcrownLog -Variant 'lichen') -RelativePath 'textures/block/cloudcrown_log_lichen.png'
Write-Texture -Canvas (New-CloudcrownPlanks) -RelativePath 'textures/block/cloudcrown_planks.png'
Write-Texture -Canvas (New-CloudcrownLeaves -Variant 'base') -RelativePath 'textures/block/cloudcrown_leaves.png'
Write-Texture -Canvas (New-CloudcrownLeaves -Variant 'bud') -RelativePath 'textures/block/cloudcrown_leaves_bud.png'
Write-Texture -Canvas (New-CloudcrownLeaves -Variant 'shade') -RelativePath 'textures/block/cloudcrown_leaves_shade.png'
Write-Texture -Canvas (New-CloudcrownLeaves -Variant 'spray') -RelativePath 'textures/block/cloudcrown_leaves_spray.png'
$saplingCanvas = New-CloudcrownSapling
Write-Texture -Canvas $saplingCanvas -RelativePath 'textures/block/cloudcrown_sapling.png'
Write-Texture -Canvas $saplingCanvas -RelativePath 'textures/item/cloudcrown_sapling.png'

Write-Texture -Canvas (New-GoldenSodTop) -RelativePath 'textures/block/golden_sod.png'
Write-Texture -Canvas (New-GoldenSodSide) -RelativePath 'textures/block/golden_sod_side.png'

@'
# A1 成品素材说明

本批次已经将四个 A1 代表资产落实为可写回模组的 16×16 手工像素纹理。

## 燃素晶体

- `textures/item/pyrion_crystal.png`
- `textures/block/pyrion_ore*.png`
- `textures/block/rich_pyrion_ore*.png`

中央晶柱、侧晶簇、底部结晶座使用暖橙色阶。矿石使用深色岩面和成组燃素矿脉，富燃素矿石提高了晶脉密度。

## 燃素钢剑

- `textures/item/pyrion_steel_sword.png`

剑身保持斜向连续结构。刃身使用冷灰钢色，刃根加入燃素脊线，护手使用旧铜，握柄使用深色包裹材质。

## 云冠树

- `textures/block/cloudcrown_log*.png`
- `textures/block/cloudcrown_planks.png`
- `textures/block/cloudcrown_leaves*.png`
- `textures/block/cloudcrown_sapling.png`
- `textures/item/cloudcrown_sapling.png`

树皮保留纵向切削痕和五种变体。叶片使用冷青绿分组，花芽变体只保留少量燃素金色点。

## 金色草皮

- `textures/block/golden_sod.png`
- `textures/block/golden_sod_side.png`

顶面以金色草叶和暗部斑块形成铺设节奏。侧面保留金色草层、根系和土层的上下关系。

本批次没有修改注册名、方块状态、物品模型、手持模型和玩法逻辑。旧纹理归档在 `previous-assets`，当前成品仍需要进入游戏客户端做背包、手持、放置、夜间和远景审阅。
'@ | Set-Content -Encoding UTF8 (Join-Path $outputDirectory 'A1_FINAL_ASSET_NOTES.md')

Write-Output "Wrote A1 final texture candidates to $resourceRoot"
