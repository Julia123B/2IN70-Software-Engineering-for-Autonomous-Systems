# Builds report\AVP_M2_Progress_Report.docx (no Word needed). ASCII-only source: special characters use {tokens}.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

$root = 'C:\Users\rajop\Documents\AVP_project\report'
$out  = Join-Path $root 'AVP_M2_Progress_Report_generated.docx'
$img  = Join-Path $root 'img'

function Esc([string]$s) {
  $s = $s.Replace('&','&amp;').Replace('<','&lt;').Replace('>','&gt;')
  $s = $s.Replace('{D}',[string][char]0x2020).Replace('{LQ}',[string][char]0x00AB).Replace('{RQ}',[string][char]0x00BB)
  $s = $s.Replace('{2}',[string][char]0x00B2).Replace('{-}',[string][char]0x2013).Replace('{x}',[string][char]0x00D7)
  $s = $s.Replace('{~}',[string][char]0x2248).Replace('{.}',[string][char]0x00B7).Replace('{>}',[string][char]0x2192)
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

# ----------------------------------------------------------------------------------- content
$body = New-Object System.Text.StringBuilder
function Add([string]$x) { [void]$body.Append($x) }

Add (P 'AVP Project {-} Milestone 2 Progress Report' 'Title')
Add (P '2IN70 Software Engineering for Autonomous Systems {.} Automated Valet Parking {.} 20 November 2026' 'Subtitle')
Add (P 'Pair: Siddharth and Julia [add surnames and student numbers]' '' 0 $false '<w:spacing w:after="120"/>')
Add (P '**Problem statement (unchanged from Week 1):** Drivers spend considerable time searching for free parking spaces in garages, while those garages hold fewer vehicles than their floor area could accommodate.')
Add (P 'This report follows the five points of the assignment in order. All diagrams are exported from our Rhapsody SysML model.')

# 1 context
Add (P '1. Refined system context' 'Heading1')
Add (Img 'rIdImg1' 'AVP system context' 1056 576 6.77)
Add (P 'Figure 1 {-} Context diagram (block definition diagram AVP_System_Context). Arrows are SysML flows; the label names the items carried.' 'Caption')
Add (P 'The AVP system is one block, **AVP_System**: the in-vehicle automated driving function. The smartphone app and the cloud backend are not part of it. Five external parties are modelled as actors and exchange items with the block; the table lists every exchanged item.')
$ctx = @(
  @('Driver (via smartphone app)', 'park_request, retrieve_request, authentication', 'status, eta, car_ready_notification'),
  @('Garage infrastructure', 'assigned_spot, garage_map, barrier_state, occupancy_sensor_data', 'vehicle_position, spot_status, barrier_open_request'),
  @('Cloud backend', 'booking_command, mission_command, map_update, user_account_check', 'vehicle_status, event_log, fault_report'),
  @('Other road users (pedestrians, manual cars)', 'presence_and_motion (sensed)', 'light_indicator_signals, yielding_behaviour'),
  @('Environment (lanes, ramps, lighting, obstacles)', 'road_surface, layout, visibility (sensed)', '{-}')
)
Add (Tbl @(2700, 3700, 3346) @('External party', 'Into AVP', 'Out of AVP') $ctx)
Add (P '**Modelling note.** We first wanted associations named after the main exchange. In Rhapsody 9.0 the name field of an association is disabled, so each exchange is a SysML flow that carries named item flows. This also shows the exchanged items directly on the diagram.')

# 2 use cases
Add (P '2. Use cases' 'Heading1')
Add (Img 'rIdImg2' 'AVP use case diagram' 602 502 5.2)
Add (P 'Figure 2 {-} Use case diagram (AVP_Usecasediagram).' 'Caption')
$uc = @(
  @('UC-01', 'Park_Vehicle', 'Driver, Garage infrastructure', 'Driver: hand over the car at the drop-off zone and have it parked in a space the garage assigned, without searching.'),
  @('UC-02', 'Retrieve_Vehicle', 'Driver, Garage infrastructure', 'Driver: ask for the car and find it waiting in the pick-up zone with little waiting time.'),
  @('UC-03', 'Show_Mission_Status', 'Driver ({LQ}include{RQ} in UC-01 and UC-02)', 'Driver: see where the car is and what it is doing during a mission, so the service can be trusted.'),
  @('UC-04', 'Supervise_AVP_Zone', 'Garage operator', 'Garage operator: see the state of the AVP cars in the zone and keep operation safe and smooth.'),
  @('UC-05', 'Stop_Safely', 'Other road user, Garage infrastructure ({LQ}extend{RQ} UC-01 and UC-02)', 'Other road user: the car stops safely when a person or obstacle is in its path, or when it leaves its operating conditions.')
)
Add (Tbl @(800, 2000, 2700, 4246) @('ID', 'Use case', 'Actors', 'Actor goal') $uc)

# 3 requirements
Add (P '3. Requirements' 'Heading1')
Add (P 'We use the EARS patterns: ubiquitous, event-driven (When ...), state-driven (While ...) and unwanted behaviour (If ..., then ...). SAF-01, SAF-02 and SAF-03 are unwanted-behaviour requirements. FUN-01, FUN-02, FUN-03 and SAF-01 are goal-level parents; the other requirements are their children or stand alone. Priority: M = must, S = should. Verification: T = test, A = analysis, I = inspection, D = demonstration. Values marked {D} are placeholders that we still have to agree on.')
$reqs = @(
  @('FUN-01', 'The AVP system shall park the vehicle in a free space assigned by the garage.', 'Goal level: the garage assigns the space, so the driver loses no search time.', 'M', 'D'),
  @('FUN-01.1', 'When the driver confirms hand-over at the drop-off zone, the AVP system shall start the parking mission within 5 s.{D}', 'The driver''s time starts at hand-over.', 'M', 'T'),
  @('FUN-01.2', 'When the garage infrastructure assigns a space, the AVP system shall drive the vehicle to the assigned space.', 'The garage assigns the space, so the driver loses no search time.', 'M', 'D'),
  @('FUN-01.3', 'When the vehicle has stopped in the assigned space, the AVP system shall hold the vehicle stationary until the next mission starts.', 'Tight spacing leaves no room for rollaway.', 'M', 'T'),
  @('FUN-02', 'The AVP system shall return the vehicle to the driver on request.', 'Goal level: short wait for the driver.', 'M', 'D'),
  @('FUN-02.1', 'When the driver requests retrieval, the AVP system shall start the retrieval mission within 5 s.{D}', 'Short wait for the driver.', 'M', 'T'),
  @('FUN-02.2', 'When the vehicle has stopped in the pick-up zone, the AVP system shall notify the driver within 2 s.{D}', 'The driver knows when to walk to the car.', 'S', 'T'),
  @('FUN-03', 'The AVP system shall keep the driver informed about the mission.', 'Goal level: trust and clear status (driver''s concern).', 'S', 'D'),
  @('FUN-03.1', 'While a mission is active, the AVP system shall report the vehicle position to the driver''s app every 1 s.{D}', 'Trust and clear status (driver''s concern).', 'S', 'T'),
  @('FUN-04.1', 'While the vehicle is in the AVP zone, the AVP system shall report its position and state to the garage infrastructure every 1 s.{D}', 'Operator supervision; the garage needs positions to coordinate dense parking.', 'M', 'T'),
  @('PER-01', 'The AVP system shall bring the vehicle to the assigned space within 5 min{D} of mission start in 95%{D} of parking missions.', 'Short time from hand-over to parked.', 'M', 'T'),
  @('ODD-01', 'The AVP system shall limit vehicle speed to 10 km/h.{D}', 'Bounds the stopping distance and the test space.', 'M', 'T'),
  @('SAF-01', 'If a pedestrian is detected in the vehicle''s path, then the AVP system shall bring the vehicle to standstill before contact.', 'Goal level, hazard H1: collision with a pedestrian in the AVP zone.', 'M', 'T'),
  @('SAF-01.1', 'The AVP system shall detect pedestrians of at least 1.0 m height up to 5 m{D} ahead of the vehicle with a detection rate of at least 99%.{D}', 'Needed to stop in time (derivation below).', 'M', 'T'),
  @('SAF-01.2', 'When a pedestrian is detected in the vehicle''s path, the AVP system shall brake with at least 3 m/s{2}{D} within 0.5 s.{D}', 'Response time and braking force for the stopping distance.', 'M', 'T'),
  @('SAF-02', 'If the connection to the garage infrastructure is lost for more than 2 s,{D} then the AVP system shall bring the vehicle to standstill.', 'Hazard H2: dense parking depends on garage coordination.', 'M', 'T'),
  @('SAF-03', 'If the distance to an adjacent vehicle falls below 0.10 m{D} during a manoeuvre, then the AVP system shall stop the vehicle.', 'Hazard H3: dense layout makes contact with parked cars likely.', 'M', 'T')
)
Add (Tbl @(1000, 4300, 3446, 500, 500) @('ID', 'Requirement (EARS)', 'Rationale', 'Prio', 'Ver') $reqs)
Add (P '**Derivation of SAF-01.1.** The speed limit of ODD-01 (10 km/h = 2.78 m/s) and the response of SAF-01.2 give the detection range. Reaction distance: 2.78 m/s {x} 0.5 s = 1.39 m. Braking distance: 2.78{2} / (2 {x} 3 m/s{2}) = 1.29 m. Total {~} 2.7 m, so 5 m gives a margin of about 1.9. If ODD-01 or SAF-01.2 changes, this range changes with it. H1{-}H3 are hazards from our hazard list: pedestrian collision in the AVP zone, loss of the garage connection, and collision with a parked vehicle.')
Add (SectBreak $false)

# 4 requirement diagram (landscape)
Add (P '4. Requirement diagram' 'Heading1')
Add (Img 'rIdImg3' 'AVP requirement diagram' 1232 544 9.6)
Add (P 'Figure 3 {-} Requirement diagram (AVP_Req_ParkRetrieve). Crossed-circle lines are containment (parent contains child); dashed arrows are {LQ}refine{RQ} from a use case to the requirements it refines.' 'Caption')
$ref = @(
  @('UC-01 Park_Vehicle', 'FUN-01 (and its children FUN-01.1, FUN-01.2, FUN-01.3), PER-01'),
  @('UC-02 Retrieve_Vehicle', 'FUN-02 (and its children FUN-02.1, FUN-02.2)'),
  @('UC-03 Show_Mission_Status', 'FUN-03 (and its child FUN-03.1)'),
  @('UC-04 Supervise_AVP_Zone', 'FUN-04.1'),
  @('UC-05 Stop_Safely', 'SAF-01 (and its children SAF-01.1, SAF-01.2), SAF-02, SAF-03')
)
Add (Tbl @(4000, 10678) @('Use case', '{LQ}refine{RQ} links to requirements') $ref)
Add (P 'ODD-01 applies to the whole system and therefore has no {LQ}refine{RQ} link. The requirement text, rationale, priority and verification method are stored in each requirement in the model (specification and description fields).')
Add (SectBreak $true)

# 5 choices + open questions
Add (P '5. Main choices and open questions' 'Heading1')
Add (P 'Main choices' 'Heading2')
Add (Bullet '**System boundary.** AVP is the in-vehicle automated driving function. The smartphone app and the cloud backend are outside it; the driver reaches AVP through the app and the cloud, and the garage operator reaches it through the garage infrastructure.')
Add (Bullet '**The garage assigns the parking space.** This removes the driver''s search time (the problem statement) and keeps spot planning outside our scope.')
Add (Bullet '**Speed limit of 10 km/h in the garage.** This is an assumption that bounds the stopping distance and gives the 5 m detection range in SAF-01.1.')
Add (Bullet '**Unwanted-behaviour requirements for safety.** SAF-01, SAF-02 and SAF-03 follow from hazards H1{-}H3 and describe what the car does when something goes wrong.')
Add (Bullet '**Exchanges as SysML flows.** Association names are disabled in Rhapsody 9.0, so item flows carry the exchanged items (see section 1).')
Add (P 'Open questions' 'Heading2')
Add (Bullet 'Is 10 km/h the right speed limit for the ODD, and are outdoor parking lots or cyclists in scope? We assumed indoor garages and no cyclists.')
Add (Bullet 'Several numbers are placeholders ({D}): response times, the detection range and rate, braking, the 95% mission share. We plan to agree them as a pair and revisit them with the safety and timing work.')
Add (Bullet 'Our draft list has 8 more requirements (FUN-03.2, FUN-05, PER-02, PER-03, PER-04, ODD-02, ODD-03, SEC-01) that are not yet in the model.')
Add (Bullet 'The garage operator is an actor in UC-04 but not in the context diagram, because the operator reaches AVP through the garage infrastructure. Is that consistent enough, or should the operator appear in the context as well?')
Add (Bullet 'Rationale, priority and verification are stored in the description of each requirement. Does the course template have separate fields for them?')
Add (Bullet 'Still to do in the diagrams: draw the AVP system boundary box in the use case diagram and tidy the arrow layout.')

$sectFinal = '<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1000" w:right="1080" w:bottom="1000" w:left="1080" w:header="567" w:footer="567" w:gutter="0"/></w:sectPr>'

$ns = 'xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture"'
$documentXml = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:document ' + $ns + '><w:body>' + $body.ToString() + $sectFinal + '</w:body></w:document>'

$stylesXml = @'
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
<w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri" w:cs="Calibri" w:eastAsia="Calibri"/><w:sz w:val="21"/><w:szCs w:val="21"/><w:lang w:val="en-GB"/></w:rPr></w:rPrDefault><w:pPrDefault><w:pPr><w:spacing w:after="120" w:line="264" w:lineRule="auto"/></w:pPr></w:pPrDefault></w:docDefaults>
<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/><w:qFormat/></w:style>
<w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:spacing w:before="0" w:after="60"/></w:pPr><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri"/><w:b/><w:color w:val="1F3864"/><w:sz w:val="44"/><w:szCs w:val="44"/></w:rPr></w:style>
<w:style w:type="paragraph" w:styleId="Subtitle"><w:name w:val="Subtitle"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:spacing w:after="120"/></w:pPr><w:rPr><w:color w:val="595959"/><w:sz w:val="22"/><w:szCs w:val="22"/></w:rPr></w:style>
<w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:keepNext/><w:keepLines/><w:spacing w:before="280" w:after="100"/><w:outlineLvl w:val="0"/></w:pPr><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri"/><w:b/><w:color w:val="1F3864"/><w:sz w:val="30"/><w:szCs w:val="30"/></w:rPr></w:style>
<w:style w:type="paragraph" w:styleId="Heading2"><w:name w:val="heading 2"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:keepNext/><w:keepLines/><w:spacing w:before="160" w:after="60"/><w:outlineLvl w:val="1"/></w:pPr><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri"/><w:b/><w:color w:val="2F5496"/><w:sz w:val="24"/><w:szCs w:val="24"/></w:rPr></w:style>
<w:style w:type="paragraph" w:styleId="Caption"><w:name w:val="caption"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:spacing w:before="0" w:after="160"/><w:jc w:val="center"/></w:pPr><w:rPr><w:i/><w:color w:val="404040"/><w:sz w:val="18"/><w:szCs w:val="18"/></w:rPr></w:style>
<w:style w:type="paragraph" w:styleId="TableText"><w:name w:val="Table Text"/><w:basedOn w:val="Normal"/><w:qFormat/><w:pPr><w:spacing w:before="0" w:after="0" w:line="240" w:lineRule="auto"/></w:pPr><w:rPr><w:sz w:val="18"/><w:szCs w:val="18"/></w:rPr></w:style>
<w:style w:type="paragraph" w:styleId="ListParagraph"><w:name w:val="List Paragraph"/><w:basedOn w:val="Normal"/><w:qFormat/><w:pPr><w:spacing w:after="80"/><w:ind w:left="540"/></w:pPr></w:style>
</w:styles>
'@

$numberingXml = @'
<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
<w:abstractNum w:abstractNumId="0"><w:multiLevelType w:val="hybridMultilevel"/><w:lvl w:ilvl="0"><w:start w:val="1"/><w:numFmt w:val="bullet"/><w:lvlText w:val="&#8226;"/><w:lvlJc w:val="left"/><w:pPr><w:ind w:left="540" w:hanging="270"/></w:pPr><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri"/></w:rPr></w:lvl></w:abstractNum>
<w:num w:numId="1"><w:abstractNumId w:val="0"/></w:num>
</w:numbering>
'@

$contentTypes = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Default Extension="png" ContentType="image/png"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/><Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/><Override PartName="/word/numbering.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.numbering+xml"/><Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/></Types>'
$rootRels = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/></Relationships>'
$docRels = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/><Relationship Id="rIdNum" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering" Target="numbering.xml"/><Relationship Id="rIdImg1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/context.png"/><Relationship Id="rIdImg2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/usecases.png"/><Relationship Id="rIdImg3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/requirements.png"/></Relationships>'
$core = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"><dc:title>AVP Project - Milestone 2 Progress Report</dc:title><dcterms:created xsi:type="dcterms:W3CDTF">2026-11-20T12:00:00Z</dcterms:created></cp:coreProperties>'

# well-formedness check of every XML part before packaging
foreach ($pair in @(@('document', $documentXml), @('styles', $stylesXml), @('numbering', $numberingXml), @('content types', $contentTypes), @('doc rels', $docRels))) {
  try { $null = [xml]$pair[1] } catch { throw "XML not well-formed in $($pair[0]): $($_.Exception.Message)" }
}

if (Test-Path $out) { Remove-Item $out -Force }
$enc = New-Object System.Text.UTF8Encoding($false)
$zip = [System.IO.Compression.ZipFile]::Open($out, 'Create')
function AddText($name, $text) {
  $e = $zip.CreateEntry($name)
  $s = $e.Open(); $w = New-Object System.IO.StreamWriter($s, $enc); $w.Write($text); $w.Dispose()
}
AddText '[Content_Types].xml' $contentTypes
AddText '_rels/.rels' $rootRels
AddText 'docProps/core.xml' $core
AddText 'word/document.xml' $documentXml
AddText 'word/styles.xml' $stylesXml
AddText 'word/numbering.xml' $numberingXml
AddText 'word/_rels/document.xml.rels' $docRels
foreach ($n in 'context', 'usecases', 'requirements') {
  [void][System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, (Join-Path $img "${n}_hi.png"), "word/media/$n.png")
}
$zip.Dispose()
"Wrote $out ($((Get-Item $out).Length) bytes)"
