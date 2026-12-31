param(
  [string]$Repo = (Join-Path $PSScriptRoot "../.."),
  [string]$Out = (Join-Path $PSScriptRoot "../../build/art-preview")
)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.Drawing.Common -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $Out | Out-Null
$entityDir = Join-Path $Repo 'src\main\resources\assets\pyrion\textures\entity'
$names = @('lossa_guard','rift_eel','sunfin_marlin','tide_spirit_depth','tide_spirit_surge')
$labels = @{
  'lossa_guard'='Lossa guard'
  'rift_eel'='Rift eel'
  'sunfin_marlin'='Sunfin marlin'
  'tide_spirit_depth'='Tide spirit depth'
  'tide_spirit_surge'='Tide spirit surge'
}
$font = New-Object System.Drawing.Font('Arial',12,[System.Drawing.FontStyle]::Bold)
$small = New-Object System.Drawing.Font('Arial',9,[System.Drawing.FontStyle]::Regular)
$white = [System.Drawing.Brushes]::White
$darkBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(235,18,22,30))
function New-Gray([System.Drawing.Bitmap]$src) {
  $dst = New-Object System.Drawing.Bitmap($src.Width,$src.Height,[System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  $g = [System.Drawing.Graphics]::FromImage($dst)
  $cm = New-Object System.Drawing.Imaging.ColorMatrix
  $cm.Matrix00 = .299; $cm.Matrix01 = .299; $cm.Matrix02 = .299
  $cm.Matrix10 = .587; $cm.Matrix11 = .587; $cm.Matrix12 = .587
  $cm.Matrix20 = .114; $cm.Matrix21 = .114; $cm.Matrix22 = .114
  $ia = New-Object System.Drawing.Imaging.ImageAttributes
  $ia.SetColorMatrix($cm)
  $g.DrawImage($src, [System.Drawing.Rectangle]::new(0,0,$src.Width,$src.Height),0,0,$src.Width,$src.Height,[System.Drawing.GraphicsUnit]::Pixel,$ia)
  $g.Dispose(); $ia.Dispose(); return $dst
}
function Draw-TextureCard($g,$bmp,$x,$y,$scale,$title,$mode) {
  $w = 128*$scale; $h = 128*$scale
  $g.DrawRectangle([System.Drawing.Pens]::DimGray,$x-2,$y-2,$w+4,$h+4)
  $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
  $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
  $g.DrawImage($bmp,$x,$y,$w,$h)
  $g.FillRectangle($darkBrush,$x,$y+$h-24,$w,24)
  $g.DrawString($title,$small,$white,$x+4,$y+$h-21)
  if($mode -eq 'guide') {
    $anchor = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(110,76,219,255))
    $state = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(110,255,177,46))
    $edge = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(95,202,92,255))
    $g.FillRectangle($anchor,$x+40*$scale,$y+34*$scale,48*$scale,42*$scale)
    $g.FillRectangle($state,$x+54*$scale,$y+12*$scale,20*$scale,16*$scale)
    $g.FillRectangle($edge,$x+12*$scale,$y+82*$scale,104*$scale,12*$scale)
    $g.DrawRectangle([System.Drawing.Pens]::White,$x+40*$scale,$y+34*$scale,48*$scale,42*$scale)
    $g.DrawString('source',$small,$white,$x+45*$scale,$y+38*$scale)
    $g.DrawString('state rim',$small,$white,$x+53*$scale,$y+14*$scale)
    $anchor.Dispose();$state.Dispose();$edge.Dispose()
  }
}
$cardW=520; $cardH=245; $sheet=New-Object System.Drawing.Bitmap(1600,780,[System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$g=[System.Drawing.Graphics]::FromImage($sheet); $g.Clear([System.Drawing.Color]::FromArgb(12,16,22)); $g.SmoothingMode=[System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.DrawString('Wandering Woods Phase 2 | Lossa and Tide model pass',$font,$white,24,18)
$g.DrawString('Guide overlays show the proposed source anchor, state rim and silhouette-safe lower edge. They are design overlays, not final UV paint.', $small,$white,24,44)
for($i=0;$i -lt $names.Count;$i++) {
  $row=[math]::Floor($i/2); $col=$i%2; $x=24+$col*780; $y=80+$row*245
  $path=Join-Path $entityDir ($names[$i]+'.png'); $src=[System.Drawing.Bitmap]::new($path); $gray=New-Gray $src
  $g.DrawString($labels[$names[$i]],$font,$white,$x,$y)
  Draw-TextureCard $g $src ($x) ($y+24) 1 $labels[$names[$i]]' / current' 'current'
  Draw-TextureCard $g $gray ($x+260) ($y+24) 1 $labels[$names[$i]]' / grayscale' 'gray'
  $guide=New-Object System.Drawing.Bitmap($src)
  Draw-TextureCard $g $guide ($x+520) ($y+24) 1 $labels[$names[$i]]' / guide overlay' 'guide'
  $src.Dispose();$gray.Dispose();$guide.Dispose()
}
$g.Dispose(); $sheet.Save((Join-Path $Out 'lossa_tide_model_preview.png'),[System.Drawing.Imaging.ImageFormat]::Png); $sheet.Dispose()

$graySheet=New-Object System.Drawing.Bitmap(1200,560,[System.Drawing.Imaging.PixelFormat]::Format32bppArgb); $gg=[System.Drawing.Graphics]::FromImage($graySheet); $gg.Clear([System.Drawing.Color]::FromArgb(28,28,28)); $gg.DrawString('Lossa and Tide grayscale check',$font,$white,20,14)
for($i=0;$i -lt $names.Count;$i++) { $row=[math]::Floor($i/3);$col=$i%3;$x=20+$col*390;$y=50+$row*250;$src=[System.Drawing.Bitmap]::new((Join-Path $entityDir ($names[$i]+'.png')));$gray=New-Gray $src; $gg.InterpolationMode=[System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor;$gg.DrawImage($gray,$x,$y,192,192);$gg.DrawString($labels[$names[$i]],$small,$white,$x,$y+198);$gg.DrawString('Check: anchor dark / state bright / edge readable',$small,$white,$x,$y+214);$src.Dispose();$gray.Dispose()}
$gg.Dispose();$graySheet.Save((Join-Path $Out 'lossa_tide_grayscale_check.png'),[System.Drawing.Imaging.ImageFormat]::Png);$graySheet.Dispose()

$blue=New-Object System.Drawing.Bitmap(1800,1040,[System.Drawing.Imaging.PixelFormat]::Format32bppArgb);$bg=[System.Drawing.Graphics]::FromImage($blue);$bg.Clear([System.Drawing.Color]::FromArgb(10,15,20));$bg.DrawString('Forge multiblock phase 2 | four-layer blueprint',$font,$white,24,18);$bg.DrawString('Concept preview for review. Color roles separate load-bearing, function, energy and connection/state layers.', $small,$white,24,44)
$palette=@{
 dark=[System.Drawing.Color]::FromArgb(70,78,90); body=[System.Drawing.Color]::FromArgb(128,72,48); energy=[System.Drawing.Color]::FromArgb(67,184,206); state=[System.Drawing.Color]::FromArgb(176,83,220); accent=[System.Drawing.Color]::FromArgb(224,135,48)
}
function FillCell($g,$x,$y,$s,$c,$label){$b=New-Object System.Drawing.SolidBrush($c);$g.FillRectangle($b,$x,$y,$s,$s);$g.DrawRectangle([System.Drawing.Pens]::Black,$x,$y,$s,$s);if($label){$g.DrawString($label,$small,[System.Drawing.Brushes]::White,$x+2,$y+2)};$b.Dispose()}
function DrawProjection($g,$ox,$oy,$title,$kind,$gray=$false){
  $g.DrawString($title,$font,$white,$ox,$oy);$cell=28;$gx=$ox;$gy=$oy+28
  for($z=0;$z -lt 3;$z++){for($x=0;$x -lt 3;$x++){ $color=$palette.dark;if($kind -eq 'forge' -and (($x -eq 1 -and $z -eq 1) -or $z -eq 2)){$color=$palette.body};if($kind -eq 'tide' -and (($x -eq 1) -or $z -eq 1)){$color=$palette.energy};if($kind -eq 'rack' -and (($x -eq 0) -or $z -eq 1)){$color=$palette.body};if($x -eq 1 -and $z -eq 1){$color=$palette.accent}; if($gray){$v=[int](($color.R*.299)+($color.G*.587)+($color.B*.114));$color=[System.Drawing.Color]::FromArgb($v,$v,$v)};FillCell $g ($gx+$x*$cell) ($gy+$z*$cell) $cell $color $null}}
  $g.DrawRectangle([System.Drawing.Pens]::White,$gx,$gy,$cell*3,$cell*3)
  $g.DrawString('front',$small,$white,$gx,$gy+90)
}
$kinds=@(@('forge','Wandering forge'),@('tide','Tide pump group'),@('rack','Driven charge rack'))
for($i=0;$i -lt 3;$i++){ $x=34+$i*585;DrawProjection $bg $x 90 $kinds[$i][1] $kinds[$i][0];DrawProjection $bg ($x+170) 90 'grayscale' $kinds[$i][0] $true; $bg.DrawString('anchor = center core',$small,$white,$x,215);$bg.DrawString('energy = cyan / state = violet',$small,$white,$x,232);$bg.DrawString('ports stay on the operator-facing edge',$small,$white,$x,249)}
$bg.DrawString('Layer map',$font,$white,34,335);$bg.DrawString('1 dark base and support frame',$small,$white,34,365);$bg.DrawString('2 working chamber and anvil or pump bed',$small,$white,34,390);$bg.DrawString('3 energy core, shaft or paired arc blade',$small,$white,34,415);$bg.DrawString('4 input, output and readable state points',$small,$white,34,440)
for($i=0;$i -lt 4;$i++){ $c=@($palette.dark,$palette.body,$palette.energy,$palette.state)[$i];$b=New-Object System.Drawing.SolidBrush($c);$bg.FillRectangle($b,360+$i*180,365,130,24);$bg.DrawString(@('base','function','energy','state')[$i],$small,[System.Drawing.Brushes]::White,370+$i*180,370);$b.Dispose() }
$bg.DrawString('Recommended review order',$font,$white,34,520);$bg.DrawString('Silhouette at 16px -> front/side/top separation -> grayscale -> inventory scale -> state point readability', $small,$white,34,550)
$bg.Dispose();$blue.Save((Join-Path $Out 'forge_multiblock_blueprint_preview.png'),[System.Drawing.Imaging.ImageFormat]::Png);$blue.Dispose()
Write-Output "Wrote phase 2 previews to $Out"
