param(
  [string]$Out = (Join-Path $PSScriptRoot "../../build/art-preview"),
  [string]$Repo = (Join-Path $PSScriptRoot "../..")
)
Add-Type -AssemblyName System.Drawing
New-Item -ItemType Directory -Force -Path $Out | Out-Null
$font = New-Object System.Drawing.Font('Arial',11,[System.Drawing.FontStyle]::Bold)
$small = New-Object System.Drawing.Font('Arial',8,[System.Drawing.FontStyle]::Regular)
$white = [System.Drawing.Brushes]::White
$bg = [System.Drawing.Color]::FromArgb(11,16,23)
$palette = @{
 dark = [System.Drawing.Color]::FromArgb(47,55,67)
 body = [System.Drawing.Color]::FromArgb(111,74,57)
 iron = [System.Drawing.Color]::FromArgb(114,126,139)
 cyan = [System.Drawing.Color]::FromArgb(44,190,210)
 violet = [System.Drawing.Color]::FromArgb(164,78,210)
 ember = [System.Drawing.Color]::FromArgb(227,128,47)
 pearl = [System.Drawing.Color]::FromArgb(205,220,218)
 gold = [System.Drawing.Color]::FromArgb(225,179,74)
 blue = [System.Drawing.Color]::FromArgb(43,88,135)
 red = [System.Drawing.Color]::FromArgb(198,65,58)
 green = [System.Drawing.Color]::FromArgb(74,138,91)
}
function MixColor($c,[double]$factor) {
  $r=[Math]::Max(0,[Math]::Min(255,[int]($c.R*$factor))); $g=[Math]::Max(0,[Math]::Min(255,[int]($c.G*$factor))); $b=[Math]::Max(0,[Math]::Min(255,[int]($c.B*$factor)))
  return [System.Drawing.Color]::FromArgb($r,$g,$b)
}
function Project([double]$x,[double]$y,[double]$z,[string]$view,[double]$ox,[double]$oy,[double]$s) {
  if($view -eq 'front'){ return @(($ox + ($x*$s)), ($oy - ($y*$s))) }
  if($view -eq 'side'){ return @(($ox + ($z*$s)), ($oy - ($y*$s))) }
  if($view -eq 'top'){ return @(($ox + ($x*$s)), ($oy + ($z*$s))) }
  return @(($ox + (($x-$z)*$s*.86)), ($oy + (($x+$z)*$s*.43) - ($y*$s)))
}
function Poly($g,$pts,$color){$points=New-Object 'System.Drawing.Point[]' $pts.Count;for($i=0;$i -lt $pts.Count;$i++){$points[$i]=New-Object System.Drawing.Point([int]$pts[$i][0],[int]$pts[$i][1])};$b=New-Object System.Drawing.SolidBrush($color);$g.FillPolygon($b,$points);$g.DrawPolygon([System.Drawing.Pens]::Black,$points);$b.Dispose()}
function DrawPart($g,$part,[string]$view,[double]$ox,[double]$oy,[double]$s) {
  $x=$part.x;$y=$part.y;$z=$part.z;$w=$part.w;$h=$part.h;$d=$part.d;$c=$palette[$part.m]
  if($view -eq 'front'){
    $a=Project $x $y $z $view $ox $oy $s; $b=Project ($x+$w) ($y+$h) $z $view $ox $oy $s
    $r=[Math]::Min($a[0],$b[0]);$t=[Math]::Min($a[1],$b[1]);$ww=[Math]::Abs($b[0]-$a[0]);$hh=[Math]::Abs($b[1]-$a[1]);$brush=New-Object System.Drawing.SolidBrush($c);$g.FillRectangle($brush,$r,$t,$ww,$hh);$g.DrawRectangle([System.Drawing.Pens]::Black,$r,$t,$ww,$hh);$brush.Dispose();return
  }
  if($view -eq 'side'){
    $a=Project $x $y $z $view $ox $oy $s; $b=Project $x ($y+$h) ($z+$d) $view $ox $oy $s
    $r=[Math]::Min($a[0],$b[0]);$t=[Math]::Min($a[1],$b[1]);$ww=[Math]::Abs($b[0]-$a[0]);$hh=[Math]::Abs($b[1]-$a[1]);$brush=New-Object System.Drawing.SolidBrush($c);$g.FillRectangle($brush,$r,$t,$ww,$hh);$g.DrawRectangle([System.Drawing.Pens]::Black,$r,$t,$ww,$hh);$brush.Dispose();return
  }
  if($view -eq 'top'){
    $a=Project $x $y $z $view $ox $oy $s; $b=Project ($x+$w) $y ($z+$d) $view $ox $oy $s
    $r=[Math]::Min($a[0],$b[0]);$t=[Math]::Min($a[1],$b[1]);$ww=[Math]::Abs($b[0]-$a[0]);$hh=[Math]::Abs($b[1]-$a[1]);$brush=New-Object System.Drawing.SolidBrush((MixColor $c 1.18));$g.FillRectangle($brush,$r,$t,$ww,$hh);$g.DrawRectangle([System.Drawing.Pens]::Black,$r,$t,$ww,$hh);$brush.Dispose();return
  }
  $p000=Project $x $y $z $view $ox $oy $s; $p100=Project ($x+$w) $y $z $view $ox $oy $s; $p110=Project ($x+$w) ($y+$h) $z $view $ox $oy $s; $p010=Project $x ($y+$h) $z $view $ox $oy $s
  $p001=Project $x $y ($z+$d) $view $ox $oy $s; $p101=Project ($x+$w) $y ($z+$d) $view $ox $oy $s; $p111=Project ($x+$w) ($y+$h) ($z+$d) $view $ox $oy $s; $p011=Project $x ($y+$h) ($z+$d) $view $ox $oy $s
  Poly $g @($p010,$p110,$p111,$p011) (MixColor $c 1.22)
  Poly $g @($p100,$p101,$p111,$p110) (MixColor $c .82)
  Poly $g @($p001,$p011,$p111,$p101) (MixColor $c .98)
}
function Part([string]$m,[double]$x,[double]$y,[double]$z,[double]$w,[double]$h,[double]$d){ return [pscustomobject]@{m=$m;x=$x;y=$y;z=$z;w=$w;h=$h;d=$d} }
function DrawPanel($g,[double]$x,[double]$y,[double]$w,[double]$h,$title,$parts,[string]$view,[double]$scale) {
  $g.DrawRectangle([System.Drawing.Pens]::DimGray,$x,$y,$w,$h)
  $g.DrawString($title,$font,$white,$x+10,$y+8)
  $cx=$x+$w/2; $cy=$y+$h-34
  if($view -eq 'front' -or $view -eq 'side'){$cy=$y+$h-28}
  if($view -eq 'top'){$cy=$y+88}
  foreach($part in $parts){ DrawPart $g $part $view $cx $cy $scale }
  $g.DrawString($view.ToUpperInvariant(),$small,$white,$x+$w-44,$y+$h-18)
}
function New-LossaParts {
  $p=@();$p+=Part 'dark' -3 0 -2 6 7 4;$p+=Part 'iron' -2 7 -2 4 4 4;$p+=Part 'gold' -1 10 -2 2 2 4;$p+=Part 'pearl' -1.5 11 -1.8 3 3 3;$p+=Part 'violet' -.75 10.5 -3 1.5 1.5 1
  $p+=Part 'body' -4 2 -1 1.5 5 2;$p+=Part 'body' 2.5 2 -1 1.5 5 2;$p+=Part 'iron' -4.5 1 -1 1 2 2;$p+=Part 'iron' 3.5 1 -1 1 2 2
  $p+=Part 'blue' -3 -5 1.8 6 5 1;$p+=Part 'blue' -4 -3 2.8 1 4 1;$p+=Part 'blue' 3 -3 2.8 1 4 1
  $p+=Part 'dark' -2.2 -5 -1 4.4 1.3 2;$p+=Part 'cyan' -1.1 -4.7 -2.1 2.2 .6 .4
  $p+=Part 'gold' -4 9 -2 1 4 1;$p+=Part 'gold' 3 9 -2 1 4 1;$p+=Part 'pearl' -3.2 9.2 -2.6 .8 3 1;$p+=Part 'pearl' 2.4 9.2 -2.6 .8 3 1
  $p+=Part 'violet' -1.4 -7 -2 2.8 1.2 2;$p+=Part 'cyan' -3.8 -3 -2.2 .7 3 .7;$p+=Part 'cyan' 3.1 -3 -2.2 .7 3 .7
  return $p
}
function New-EelParts {
  $p=@();$p+=Part 'dark' -4 3 -5 8 5 9;$p+=Part 'blue' -3.4 1 -12 6 3 7;$p+=Part 'pearl' -2.8 4 -2 5.6 2 5;$p+=Part 'violet' -1 -1 -14 2 2 1.5;$p+=Part 'cyan' -5 5 -8 1 2 1;$p+=Part 'cyan' 4 5 -8 1 2 1
  $p+=Part 'gold' -5 7 -5 1 5 2;$p+=Part 'gold' 4 7 -5 1 5 2;$p+=Part 'pearl' -6 4 -1 1 5 6;$p+=Part 'pearl' 5 4 -1 1 5 6
  $p+=Part 'blue' -4 0 4 8 5 8;$p+=Part 'blue' -3 -1 11 6 4 7;$p+=Part 'dark' -2 -2 18 4 4 6;$p+=Part 'cyan' -1 2 22 2 2 2
  $p+=Part 'violet' -5 7 -3 1 3 2;$p+=Part 'violet' 4 7 -3 1 3 2;$p+=Part 'gold' -4 10 8 1 3 4;$p+=Part 'gold' 3 10 8 1 3 4
  return $p
}
function New-SpiritParts {
  $p=@();$p+=Part 'dark' -2.6 0 -1.8 5.2 5 3.6;$p+=Part 'blue' -3 5 -2.5 6 6 5;$p+=Part 'pearl' -2.3 11 -2.2 4.6 4 4.2;$p+=Part 'gold' -1.2 8 -4 2.4 2.4 1;$p+=Part 'violet' -.75 8.4 -4.5 1.5 1.5 .5
  $p+=Part 'cyan' -4 4 -1 1.4 5 2;$p+=Part 'cyan' 2.6 4 -1 1.4 5 2;$p+=Part 'gold' -4.4 8 -1 1.2 2 2;$p+=Part 'gold' 3.2 8 -1 1.2 2 2
  $p+=Part 'violet' -5 3 1.5 1 7 1;$p+=Part 'violet' 4 3 1.5 1 7 1;$p+=Part 'pearl' -4 -1 1.5 1 5 1;$p+=Part 'pearl' 3 -1 1.5 1 5 1
  for($i=0;$i -lt 8;$i++){ $a=$i*45; $x=[math]::Sin($a*[math]::PI/180)*4.2; $z=[math]::Cos($a*[math]::PI/180)*3.2; $petalMat=if($i%2 -eq 0){'blue'}else{'pearl'}; $p+=Part $petalMat ($x-1) 0 $z 2 2 1 }
  return $p
}
function RenderEntity($name,$parts,$file) {
  $bmp=New-Object System.Drawing.Bitmap(1800,1040,[System.Drawing.Imaging.PixelFormat]::Format32bppArgb);$g=[System.Drawing.Graphics]::FromImage($bmp);$g.Clear($bg);$g.SmoothingMode=[System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
  $g.DrawString($name + ' | game-view model preview',$font,$white,24,18);$g.DrawString('Proxy geometry follows the current model hierarchy. It is intended for silhouette and material review before final UV polish.',$small,$white,24,42)
  $views=@('front','side','top','iso');$titles=@('Front','Side','Top','In-game angle')
  for($i=0;$i -lt 4;$i++){ $col=$i%2;$row=[math]::Floor($i/2);$x=24+$col*880;$y=78+$row*470;$scale=if($views[$i] -eq 'iso'){11}else{13};DrawPanel $g $x $y 840 420 $titles[$i] $parts $views[$i] $scale }
  $g.Dispose();$bmp.Save((Join-Path $Out $file),[System.Drawing.Imaging.ImageFormat]::Png);$bmp.Dispose()
}
RenderEntity 'Lossa guard' (New-LossaParts) 'lossa_guard_gameviews.png'
RenderEntity 'Rift eel' (New-EelParts) 'rift_eel_gameviews.png'
RenderEntity 'Tide spirit' (New-SpiritParts) 'tide_spirit_gameviews.png'

$prototype = [ordered]@{version=1;status='ISOLATED_PROTOTYPE';coordinate_rule='north_is_operator_side';structures=@(
  [ordered]@{id='wandering_forge';size=@(3,3,3);anchor='center_core';palette='dark_iron_copper_ember';layers=@('load_bearing','function','energy','connection_state');parts=@(
    [ordered]@{role='load_bearing';mat='dark';box=@(0,0,0,48,8,48)},[ordered]@{role='function';mat='body';box=@(8,8,8,40,24,40)},[ordered]@{role='energy';mat='ember';box=@(20,12,20,28,36,28)},[ordered]@{role='connection_state';mat='cyan';box=@(0,16,20,8,24,28)},[ordered]@{role='connection_state';mat='violet';box=@(40,16,20,48,24,28)} )},
  [ordered]@{id='tide_pump_group';size=@(3,2,3);anchor='double_arc_pump_core';palette='deep_blue_cyan_dark_copper';layers=@('load_bearing','function','energy','connection_state');parts=@(
    [ordered]@{role='load_bearing';mat='dark';box=@(0,0,0,48,8,32)},[ordered]@{role='function';mat='blue';box=@(8,8,4,40,28,28)},[ordered]@{role='energy';mat='cyan';box=@(18,14,10,30,34,22)},[ordered]@{role='connection_state';mat='violet';box=@(0,14,12,8,22,20)},[ordered]@{role='connection_state';mat='ember';box=@(40,14,12,48,22,20)} )},
  [ordered]@{id='driven_charge_rack';size=@(3,2,3);anchor='right_offset_power_window';palette='cold_iron_wood_brass_cyan';layers=@('load_bearing','function','energy','connection_state');parts=@(
    [ordered]@{role='load_bearing';mat='body';box=@(0,0,0,48,8,32)},[ordered]@{role='function';mat='iron';box=@(8,8,5,40,30,26)},[ordered]@{role='energy';mat='cyan';box=@(32,14,8,40,26,20)},[ordered]@{role='connection_state';mat='violet';box=@(4,12,2,12,20,6)},[ordered]@{role='connection_state';mat='ember';box=@(40,20,5,46,24,22)} )}
)}
$prototype | ConvertTo-Json -Depth 10 | Set-Content -Encoding UTF8 (Join-Path $Out 'phase2_isolated_forge_prototype.json')
$structures=$prototype.structures
function RenderForgeStructure($s,$file) {
  $parts=@();foreach($q in $s.parts){$b=$q.box;$parts+=Part $q.mat $b[0] $b[1] $b[2] (($b[3]-$b[0])) (($b[4]-$b[1])) (($b[5]-$b[2]))}
  $one=New-Object System.Drawing.Bitmap(1500,900,[System.Drawing.Imaging.PixelFormat]::Format32bppArgb);$og=[System.Drawing.Graphics]::FromImage($one);$og.Clear($bg);$og.SmoothingMode=[System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
  $og.DrawString($s.id + ' | isolated prototype',$font,$white,24,18);$og.DrawString('Front, side, top and in-game angle views',$small,$white,24,42)
  $views=@('front','side','top','iso');$titles=@('Front','Side','Top','In-game angle');for($j=0;$j -lt 4;$j++){ $cx=24+($j%2)*740;$cy=78+[math]::Floor($j/2)*390;$scale=if($views[$j] -eq 'iso'){8.2}else{9};DrawPanel $og $cx $cy 700 350 $titles[$j] $parts $views[$j] $scale }
  $og.Dispose();$one.Save((Join-Path $Out $file),[System.Drawing.Imaging.ImageFormat]::Png);$one.Dispose()
}
RenderForgeStructure $structures[0] 'forge_wandering_forge_gameviews.png'
RenderForgeStructure $structures[1] 'forge_tide_pump_group_gameviews.png'
RenderForgeStructure $structures[2] 'forge_driven_charge_rack_gameviews.png'
$bmp=New-Object System.Drawing.Bitmap(2200,1250,[System.Drawing.Imaging.PixelFormat]::Format32bppArgb);$g=[System.Drawing.Graphics]::FromImage($bmp);$g.Clear($bg);$g.SmoothingMode=[System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.DrawString('Isolated forge prototype | game-view previews',$font,$white,24,18);$g.DrawString('Three structures with front, side, top and in-game angle views. This prototype is separate from main-mod JSON and registration.', $small,$white,24,42)
for($i=0;$i -lt $structures.Count;$i++){
  $s=$structures[$i];$parts=@();foreach($q in $s.parts){$b=$q.box;$parts+=Part $q.mat $b[0] $b[1] $b[2] (($b[3]-$b[0])) (($b[4]-$b[1])) (($b[5]-$b[2]))}
  $baseX=24+($i%2)*1080;$baseY=78+[math]::Floor($i/2)*555;$g.DrawString($s.id,$font,$white,$baseX,$baseY)
  $views=@('front','side','top','iso');$titles=@('Front','Side','Top','In-game angle');for($j=0;$j -lt 4;$j++){ $cx=$baseX+($j%2)*520;$cy=$baseY+28+[math]::Floor($j/2)*250;$scale=if($views[$j] -eq 'iso'){5.6}else{6.2};DrawPanel $g $cx $cy 490 215 $titles[$j] $parts $views[$j] $scale }
}
$g.Dispose();$bmp.Save((Join-Path $Out 'forge_isolated_prototype_gameviews.png'),[System.Drawing.Imaging.ImageFormat]::Png);$bmp.Dispose()
Write-Output 'Wrote game-view previews and isolated forge prototype.'

