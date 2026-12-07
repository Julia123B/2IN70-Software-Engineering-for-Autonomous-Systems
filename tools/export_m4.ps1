# Exports the Milestone 4 diagrams (state machine, sequence, activity) from the open Rhapsody model to report\img_m4:
# EMF from Rhapsody, rendered to 3x PNG with GDI+.
$R = "C:\Program Files (x86)\IBM\Rhapsody\9.0"
$S = Join-Path $env:TEMP 'avp_out'
New-Item -ItemType Directory -Force $S | Out-Null
$dir = 'C:\Users\rajop\Documents\AVP_project\report\img_m4'
New-Item -ItemType Directory -Force $dir | Out-Null
$o = & "$R\jdk\bin\javac.exe" -encoding UTF-8 -cp "$R\Share\JavaAPI\rhapsody.jar" -d $S "$PSScriptRoot\AvpM2.java" 2>&1 | Out-String
if ($LASTEXITCODE -ne 0) { $o; throw 'compile failed' }
& "$R\jdk\bin\java.exe" "-DexportDir=$dir" "-Djava.library.path=$R\Share\JavaAPI" -cp "$S;$R\Share\JavaAPI\rhapsody.jar" AvpM2 export4 | Select-String 'FAIL|OK'
Add-Type -AssemblyName System.Drawing
foreach ($n in 'statemachine', 'sequence', 'activity') {
  $e = "$dir\$n.emf"
  if (-not (Test-Path $e)) { "no $n.emf"; continue }
  $m = New-Object System.Drawing.Imaging.Metafile($e)
  $bw = [int]($m.Width * 3 * 96 / $m.HorizontalResolution); $bh = [int]($m.Height * 3 * 96 / $m.VerticalResolution)
  $bmp = New-Object System.Drawing.Bitmap($bw, $bh); $bmp.SetResolution(288, 288)
  $g = [System.Drawing.Graphics]::FromImage($bmp); $g.Clear([System.Drawing.Color]::White)
  $g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAliasGridFit'; $g.InterpolationMode = 'HighQualityBicubic'
  $g.DrawImage($m, 0, 0, $bw, $bh); $g.Dispose(); $m.Dispose()
  $bmp.Save("$dir\$n.png", [System.Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose()
  "$n.png  ${bw}x${bh}"
}
