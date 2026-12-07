# Builds report\AVP_M2_Progress_Report.docx (no Word needed). ASCII-only source: special characters use {tokens}.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

$root = 'C:\Users\rajop\Documents\AVP_project\report'
$out  = Join-Path $root 'AVP_M2_Progress_Report_generated.docx'
$img  = Join-Path $root 'img'

function Esc([string]$s) {
  $s = $s.Replace('&','&amp;').Replace('<','&lt;').Replace('>','&gt;')
  $s = $s.Replace('{D}','*').Replace('{LQ}',[string][char]0x00AB).Replace('{RQ}',[string][char]0x00BB)
  $s = $s.Replace('{2}','^2').Replace('{-}','-').Replace('{x}','x')
  $s = $s.Replace('{~}','about').Replace('{.}','|').Replace('{>}','->')
  return $s
}

# runs: **bold** toggles bold
function Runs([string]$text, [int]$sz = 0, [bool]$italic = $false) {
  $parts = $text -split '\*\*'
  $sb = New-Object System.Text.StringBuilder
  for ($k = 0; $k -lt $parts.Count; $k++) {
    if ($parts[$k] -eq '') { continue }
    $rpr = ''
    if ($k % 2 -eq 1) { $rpr += '<w:b/>' }
    if ($italic) { $rpr += '<w:i/>' }
    if ($sz -gt 0) { $rpr += "<w:sz w:val=`"$sz`"/><w:szCs w:val=`"$sz`"/>" }
    if ($rpr) { $rpr = "<w:rPr>$rpr</w:rPr>" }
    [void]$sb.Append("<w:r>$rpr<w:t xml:space=`"preserve`">" + (Esc $parts[$k]) + '</w:t></w:r>')
  }
  return $sb.ToString()
}

function P([string]$text, [string]$style = '', [int]$sz = 0, [bool]$italic = $false, [string]$extra = '') {
  $ppr = ''
  if ($style) { $ppr += "<w:pStyle w:val=`"$style`"/>" }
  $ppr += $extra
  if ($ppr) { $ppr = "<w:pPr>$ppr</w:pPr>" }
  return "<w:p>$ppr" + (Runs $text $sz $italic) + '</w:p>'
}

function Bullet([string]$text) {
  return '<w:p><w:pPr><w:pStyle w:val="ListParagraph"/><w:numPr><w:ilvl w:val="0"/><w:numId w:val="1"/></w:numPr></w:pPr>' + (Runs $text) + '</w:p>'
}

function Cell([string]$text, [int]$w, [bool]$header = $false) {
  $shd = ''
  if ($header) { $shd = '<w:shd w:val="clear" w:color="auto" w:fill="DCE6F2"/>' }
  $style = 'TableText'
  $content = ''
  foreach ($line in ($text -split '\|\|')) {
    $t = $line
    if ($header) { $t = "**$line**" }
    $content += '<w:p><w:pPr><w:pStyle w:val="' + $style + '"/></w:pPr>' + (Runs $t) + '</w:p>'
  }
  return "<w:tc><w:tcPr><w:tcW w:w=`"$w`" w:type=`"dxa`"/>$shd</w:tcPr>$content</w:tc>"
}

function Tbl([int[]]$widths, [string[]]$head, $rows) {
  $total = ($widths | Measure-Object -Sum).Sum
  $b = '<w:top w:val="single" w:sz="4" w:space="0" w:color="9AA5B1"/><w:left w:val="single" w:sz="4" w:space="0" w:color="9AA5B1"/><w:bottom w:val="single" w:sz="4" w:space="0" w:color="9AA5B1"/><w:right w:val="single" w:sz="4" w:space="0" w:color="9AA5B1"/><w:insideH w:val="single" w:sz="4" w:space="0" w:color="9AA5B1"/><w:insideV w:val="single" w:sz="4" w:space="0" w:color="9AA5B1"/>'
  $x = "<w:tbl><w:tblPr><w:tblW w:w=`"$total`" w:type=`"dxa`"/><w:tblBorders>$b</w:tblBorders><w:tblLayout w:type=`"fixed`"/><w:tblCellMar><w:top w:w=`"50`" w:type=`"dxa`"/><w:left w:w=`"90`" w:type=`"dxa`"/><w:bottom w:w=`"50`" w:type=`"dxa`"/><w:right w:w=`"90`" w:type=`"dxa`"/></w:tblCellMar></w:tblPr><w:tblGrid>"
  foreach ($w in $widths) { $x += "<w:gridCol w:w=`"$w`"/>" }
  $x += '</w:tblGrid><w:tr><w:trPr><w:cantSplit/><w:tblHeader/></w:trPr>'
  for ($i = 0; $i -lt $head.Count; $i++) { $x += Cell $head[$i] $widths[$i] $true }
  $x += '</w:tr>'
  foreach ($r in $rows) {
    $x += '<w:tr><w:trPr><w:cantSplit/></w:trPr>'
    for ($i = 0; $i -lt $r.Count; $i++) { $x += Cell $r[$i] $widths[$i] $false }
    $x += '</w:tr>'
  }
  $x += '</w:tbl><w:p><w:pPr><w:spacing w:after="60"/></w:pPr></w:p>'
  return $x
}

$script:imgId = 0
function Img([string]$rid, [string]$name, [int]$pxW, [int]$pxH, [double]$widthIn) {
  $script:imgId++
  $cx = [int64]($widthIn * 914400)
  $cy = [int64]($widthIn * 914400 * $pxH / $pxW)
  $id = $script:imgId
  return '<w:p><w:pPr><w:keepNext/><w:spacing w:before="60" w:after="60"/><w:jc w:val="center"/></w:pPr><w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0"><wp:extent cx="' + $cx + '" cy="' + $cy + '"/><wp:docPr id="' + $id + '" name="' + $name + '" descr="' + $name + '"/><wp:cNvGraphicFramePr><a:graphicFrameLocks xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" noChangeAspect="1"/></wp:cNvGraphicFramePr><a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:nvPicPr><pic:cNvPr id="' + $id + '" name="' + $name + '"/><pic:cNvPicPr/></pic:nvPicPr><pic:blipFill><a:blip r:embed="' + $rid + '"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill><pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="' + $cx + '" cy="' + $cy + '"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>'
}

function SectBreak([bool]$landscape) {
  if ($landscape) { $sz = '<w:pgSz w:w="16838" w:h="11906" w:orient="landscape"/>' } else { $sz = '<w:pgSz w:w="11906" w:h="16838"/>' }
  return '<w:p><w:pPr><w:sectPr>' + $sz + '<w:pgMar w:top="1000" w:right="1080" w:bottom="1000" w:left="1080" w:header="567" w:footer="567" w:gutter="0"/></w:sectPr></w:pPr></w:p>'
}

