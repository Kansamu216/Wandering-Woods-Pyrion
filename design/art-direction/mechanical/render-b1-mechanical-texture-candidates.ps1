Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

Add-Type -AssemblyName System.Drawing

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
$textureRoot = Join-Path $projectRoot 'src/main/resources/assets/pyrion/textures'
$candidateRoot = Join-Path $PSScriptRoot 'b1-candidates'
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
    return [System.Drawing.Bitmap]::new((Join-Path $textureRoot $RelativePath))
}

function New-EmptyTexture {
    return [System.Drawing.Bitmap]::new(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
}

function Set-TexturePixel {
    param(
        [Parameter(Mandatory)][System.Drawing.Bitmap]$Bitmap,
        [Parameter(Mandatory)][int]$Column,
        [Parameter(Mandatory)][int]$Row,
        [Parameter(Mandatory)][string]$Hex
    )
    $Bitmap.SetPixel($Column, $Row, (Convert-HexToColor $Hex))
}

function Fill-Texture {
    param(
        [Parameter(Mandatory)][System.Drawing.Bitmap]$Bitmap,
        [Parameter(Mandatory)][string]$Hex
    )
    $color = Convert-HexToColor $Hex
    for ($row = 0; $row -lt $Bitmap.Height; $row++) {
        for ($column = 0; $column -lt $Bitmap.Width; $column++) {
            $Bitmap.SetPixel($column, $row, $color)
        }
    }
}

function Set-TextureRect {
    param(
        [Parameter(Mandatory)][System.Drawing.Bitmap]$Bitmap,
        [Parameter(Mandatory)][int]$Left,
        [Parameter(Mandatory)][int]$Top,
        [Parameter(Mandatory)][int]$Width,
        [Parameter(Mandatory)][int]$Height,
        [Parameter(Mandatory)][string]$Hex
    )
    for ($row = $Top; $row -lt ($Top + $Height); $row++) {
        for ($column = $Left; $column -lt ($Left + $Width); $column++) {
            Set-TexturePixel $Bitmap $column $row $Hex
        }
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

function New-Candidate {
    param([Parameter(Mandatory)][string]$RelativePath)
    $source = Get-TextureBitmap $RelativePath
    try {
        return [System.Drawing.Bitmap]::new($source)
    }
    finally {
        $source.Dispose()
    }
}

function Apply-SharedForgeCandidates {
    $basalt = New-Candidate 'block/forge/basalt.png'
    $indigo = New-Candidate 'block/forge/indigo.png'
    $pewter = New-Candidate 'block/forge/pewter.png'
    $steelEdge = New-Candidate 'block/forge/steel_edge.png'
    $hearth = New-Candidate 'block/forge/hearth.png'
    $copper = New-Candidate 'block/forge/copper.png'
    $pipeUnion = New-Candidate 'block/forge/pipe_union.png'
    try {
        # Preserve the existing pixel language and add restrained mechanical wear.
        foreach ($point in @(
            @{ X = 2; Y = 3; Color = '#171A2A' },
            @{ X = 11; Y = 5; Color = '#566078' },
            @{ X = 5; Y = 12; Color = '#171A2A' },
            @{ X = 13; Y = 13; Color = '#566078' }
        )) {
            Set-TexturePixel $basalt $point.X $point.Y $point.Color
        }

        foreach ($point in @(
            @{ X = 3; Y = 2; Color = '#566078' },
            @{ X = 12; Y = 4; Color = '#171A2A' },
            @{ X = 4; Y = 11; Color = '#566078' },
            @{ X = 13; Y = 13; Color = '#171A2A' }
        )) {
            Set-TexturePixel $indigo $point.X $point.Y $point.Color
        }

        foreach ($point in @(
            @{ X = 2; Y = 2; Color = '#B6C0C9' },
            @{ X = 11; Y = 4; Color = '#424955' },
            @{ X = 5; Y = 12; Color = '#B6C0C9' },
            @{ X = 13; Y = 13; Color = '#424955' }
        )) {
            Set-TexturePixel $pewter $point.X $point.Y $point.Color
        }

        foreach ($point in @(
            @{ X = 1; Y = 1; Color = '#A3B0BE' },
            @{ X = 12; Y = 3; Color = '#2E3440' },
            @{ X = 3; Y = 12; Color = '#A3B0BE' },
            @{ X = 14; Y = 14; Color = '#2E3440' }
        )) {
            Set-TexturePixel $steelEdge $point.X $point.Y $point.Color
        }

        foreach ($point in @(
            @{ X = 3; Y = 4; Color = '#7A2F2A' },
            @{ X = 12; Y = 5; Color = '#B6472F' },
            @{ X = 5; Y = 11; Color = '#7A2F2A' },
            @{ X = 13; Y = 13; Color = '#B6472F' }
        )) {
            Set-TexturePixel $hearth $point.X $point.Y $point.Color
        }

        foreach ($point in @(
            @{ X = 2; Y = 2; Color = '#D49A60' },
            @{ X = 11; Y = 4; Color = '#55382A' },
            @{ X = 5; Y = 12; Color = '#D49A60' },
            @{ X = 13; Y = 13; Color = '#55382A' }
        )) {
            Set-TexturePixel $copper $point.X $point.Y $point.Color
        }

        Set-TexturePixel $pipeUnion 4 4 '#DDA04C'
        Set-TexturePixel $pipeUnion 11 11 '#55382A'

        Save-Candidate $basalt 'block/forge/basalt.png'
        Save-Candidate $indigo 'block/forge/indigo.png'
        Save-Candidate $pewter 'block/forge/pewter.png'
        Save-Candidate $steelEdge 'block/forge/steel_edge.png'
        Save-Candidate $hearth 'block/forge/hearth.png'
        Save-Candidate $copper 'block/forge/copper.png'
        Save-Candidate $pipeUnion 'block/forge/pipe_union.png'
    }
    finally {
        $basalt.Dispose()
        $indigo.Dispose()
        $pewter.Dispose()
        $steelEdge.Dispose()
        $hearth.Dispose()
        $copper.Dispose()
        $pipeUnion.Dispose()
    }
}

function Apply-TankCandidates {
    $shell = New-EmptyTexture
    $panel = New-EmptyTexture
    $gauge = New-EmptyTexture
    $glass = New-EmptyTexture
    $wood = New-Candidate 'block/tank_wood.png'
    try {
        # Dark outer shell with cold steel framing and one restrained warm indicator.
        Fill-Texture $shell '#182234'
        Set-TextureRect $shell 1 1 14 14 '#26344A'
        Set-TextureRect $shell 2 2 12 1 '#485B72'
        Set-TextureRect $shell 2 13 12 1 '#101725'
        Set-TextureRect $shell 2 3 1 10 '#485B72'
        Set-TextureRect $shell 13 3 1 10 '#101725'
        Set-TextureRect $shell 6 6 4 4 '#111827'
        Set-TextureRect $shell 7 7 2 2 '#DDA04C'
        Set-TexturePixel $shell 6 6 '#8C4A2F'
        Set-TexturePixel $shell 9 9 '#FFDD54'

        # Panel face with a dark frame, cold plate and two copper fasteners.
        Fill-Texture $panel '#111827'
        Set-TextureRect $panel 1 1 14 14 '#33465A'
        Set-TextureRect $panel 2 2 12 2 '#8C5A3C'
        Set-TextureRect $panel 2 12 12 2 '#51372E'
        Set-TextureRect $panel 2 4 12 8 '#26344A'
        Set-TextureRect $panel 4 6 8 1 '#485B72'
        Set-TextureRect $panel 4 9 8 1 '#101725'
        Set-TexturePixel $panel 3 3 '#D49A60'
        Set-TexturePixel $panel 12 3 '#D49A60'

        # Gauge face with an obvious vertical reading line.
        Fill-Texture $gauge '#111827'
        Set-TextureRect $gauge 1 1 14 14 '#3A4D61'
        Set-TextureRect $gauge 3 2 10 1 '#8C5A3C'
        Set-TextureRect $gauge 3 13 10 1 '#51372E'
        Set-TextureRect $gauge 6 4 4 8 '#0C1724'
        Set-TextureRect $gauge 7 5 2 6 '#8AA9A9'
        Set-TexturePixel $gauge 7 5 '#D8E7DA'
        Set-TexturePixel $gauge 8 10 '#DDA04C'

        # Dark glass with a cool green-blue window and two pixel reflections.
        Fill-Texture $glass '#0B121E'
        Set-TextureRect $glass 1 1 14 14 '#16283A'
        Set-TextureRect $glass 3 3 10 10 '#355B61'
        Set-TextureRect $glass 4 4 8 8 '#4F7E76'
        Set-TexturePixel $glass 5 5 '#BDCEC0'
        Set-TexturePixel $glass 6 5 '#BDCEC0'
        Set-TexturePixel $glass 10 10 '#7CA99A'
        Set-TexturePixel $glass 11 10 '#7CA99A'

        # Add a small warm grain signature to the existing dark wood.
        foreach ($point in @(
            @{ X = 2; Y = 2; Color = '#8A6142' },
            @{ X = 10; Y = 4; Color = '#2A211B' },
            @{ X = 5; Y = 9; Color = '#8A6142' },
            @{ X = 13; Y = 13; Color = '#2A211B' }
        )) {
            Set-TexturePixel $wood $point.X $point.Y $point.Color
        }

        Save-Candidate $shell 'block/tank_shell.png'
        Save-Candidate $panel 'block/tank_panel.png'
        Save-Candidate $gauge 'block/tank_gauge.png'
        Save-Candidate $glass 'block/tank_glass.png'
        Save-Candidate $wood 'block/tank_wood.png'
    }
    finally {
        $shell.Dispose()
        $panel.Dispose()
        $gauge.Dispose()
        $glass.Dispose()
        $wood.Dispose()
    }
}

Apply-SharedForgeCandidates
Apply-TankCandidates

$items = @(
    @{ Title = '玄武岩外壳'; Path = 'block/forge/basalt.png' },
    @{ Title = '深靛结构'; Path = 'block/forge/indigo.png' },
    @{ Title = '冷灰钢件'; Path = 'block/forge/pewter.png' },
    @{ Title = '钢边高光'; Path = 'block/forge/steel_edge.png' },
    @{ Title = '炉心暗红'; Path = 'block/forge/hearth.png' },
    @{ Title = '旧铜连接件'; Path = 'block/forge/copper.png' },
    @{ Title = '管道接头'; Path = 'block/forge/pipe_union.png' },
    @{ Title = '储罐外壳'; Path = 'block/tank_shell.png' },
    @{ Title = '储罐面板'; Path = 'block/tank_panel.png' },
    @{ Title = '储罐仪表'; Path = 'block/tank_gauge.png' },
    @{ Title = '储罐观察窗'; Path = 'block/tank_glass.png' },
    @{ Title = '储罐木框'; Path = 'block/tank_wood.png' }
)

$cellWidth = 300
$cellHeight = 250
$columns = 4
$rows = [math]::Ceiling($items.Count / $columns)
$canvas = New-Object System.Drawing.Bitmap ($cellWidth * $columns), (120 + $cellHeight * $rows)
$graphics = [System.Drawing.Graphics]::FromImage($canvas)
$graphics.Clear([System.Drawing.Color]::White)
$graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
$graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
$titleFont = New-Object System.Drawing.Font('Microsoft YaHei', 20, [System.Drawing.FontStyle]::Bold)
$panelFont = New-Object System.Drawing.Font('Microsoft YaHei', 12, [System.Drawing.FontStyle]::Bold)
$labelFont = New-Object System.Drawing.Font('Microsoft YaHei', 10)
$blackBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::Black)
$borderPen = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(210, 210, 210), 1)
try {
    $graphics.DrawString('B1 机械材质候选对照', $titleFont, $blackBrush, 22, 18)
    $graphics.DrawString('参考深色外壳、冷色钢边、旧铜连接件和燃素核心的分层关系', $labelFont, $blackBrush, 24, 52)
    for ($i = 0; $i -lt $items.Count; $i++) {
        $column = $i % $columns
        $row = [math]::Floor($i / $columns)
        $x = 20 + $column * $cellWidth
        $y = 94 + $row * $cellHeight
        $graphics.DrawRectangle($borderPen, $x, $y, $cellWidth - 18, $cellHeight - 20)
        $graphics.DrawString($items[$i].Title, $panelFont, $blackBrush, $x + 12, $y + 12)
        $graphics.DrawString('当前', $labelFont, $blackBrush, $x + 70, $y + 46)
        $graphics.DrawString('候选', $labelFont, $blackBrush, $x + 205, $y + 46)
        $source = [System.Drawing.Image]::FromFile((Join-Path $textureRoot $items[$i].Path))
        $candidate = [System.Drawing.Image]::FromFile((Join-Path $candidateRoot $items[$i].Path))
        try {
            $graphics.DrawImage($source, $x + 28, $y + 72, 112, 112)
            $graphics.DrawImage($candidate, $x + 168, $y + 72, 112, 112)
        }
        finally {
            $source.Dispose()
            $candidate.Dispose()
        }
    }
    $canvas.Save((Join-Path $PSScriptRoot 'b1-mechanical-texture-review-sheet.png'), [System.Drawing.Imaging.ImageFormat]::Png)
}
finally {
    $borderPen.Dispose()
    $blackBrush.Dispose()
    $labelFont.Dispose()
    $panelFont.Dispose()
    $titleFont.Dispose()
    $graphics.Dispose()
    $canvas.Dispose()
}

Write-Output "Wrote B1 mechanical texture candidates to $candidateRoot"
