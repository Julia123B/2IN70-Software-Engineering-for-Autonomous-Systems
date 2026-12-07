# Builds report\AVP_M4_Summary_generated.docx (one page) and exports a PDF with Word (COM). Never touches a file you edited by hand.
# ASCII-only source: special characters use {tokens} (see Esc in report_helpers.ps1).
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\report_helpers.ps1"
$out = Join-Path $root 'AVP_M4_Summary_generated.docx'
$figs = [ordered]@{}
function Build-DocRels {
  return '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/><Relationship Id="rIdNum" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering" Target="numbering.xml"/></Relationships>'
}
$body = New-Object System.Text.StringBuilder
function Add([string]$x) { [void]$body.Append($x) }
$S = 18   # body text 9 pt

Add (P 'AVP Project - Milestone 4 summary: behaviour and timing budget' 'Title')
Add (P '2IN70 Software Engineering for Autonomous Systems | Siddharth Rajopadhye (2566052) and Julia Berkvens (161308) | 4 December 2026' 'Subtitle')

Add (P '1. Emergency-stop timing budget (worst case, 10 km/h = 2.78 m/s)' 'Heading2')
$tb = @(
  @('Sensing', '60 ms', 'Camera at 20 Hz: one full period of data age (50 ms) plus 10 ms readout. Assumption A1 (sensor not chosen yet).'),
  @('Perception', '100 ms', 'Worst-case execution time of the pedestrian detector. Assumption A2, to be measured on the target ECU.'),
  @('Decision', '30 ms', '50 Hz safety task: up to 20 ms wait for the next activation plus 10 ms run. Assumption A3.'),
  @('Communication', '10 ms', 'One CAN brake request: frame time of about 0.26 ms at 500 kbit/s plus queueing, rounded up. Assumption A4.'),
  @('Braking', '150 ms', 'Brake build-up until the deceleration is reached. Assumption A5, to be confirmed with the brake supplier.'),
  @('**Total**', '**350 ms**', 'Sum of the worst cases above.')
)
Add (Tbl @(1700, 1000, 7046) @('Stage', 'Worst case', 'Source or assumption') $tb)
Add (P '**Distances.** Reaction: 2.78 m/s x 0.35 s = 0.97 m. Braking at a = 3 m/s^2 (SAF-01.2): 2.78^2 / (2 x 3) = 1.29 m. Stopping distance d_stop = 2.26 m.' '' $S)
Add (P '**Checks and margins.** (1) SAF-01.2 asks for braking within 0.5 s: the chain needs 0.35 s, margin 0.15 s (30 %). (2) SAF-01.1 gives a 5 m detection range; keeping 0.5 m clearance to the person (test TC-SIM-01) leaves 4.5 m: d_stop = 2.26 m, **margin 2.24 m (50 %)**. Sensitivity: with a 300 ms brake build-up the chain is 0.50 s (limit of SAF-01.2, margin 0) and d_stop = 2.67 m, still inside 4.5 m. The speed (ODD-01), a, the range and the clearance are values from our requirements; the lecture slides were not used as a source.' '' $S)

Add (P '2. Main modelling choices' 'Heading2')
Add (Bullet '**State machine** on AVP_System. The composite state MissionActive holds HandOver, Parking, Parked, Retrieval and HandBack. Five MRM triggers from the HARA leave MissionActive, so the MRM is reachable from every state of the mission: person detected [d_person <= d_stop], link timeout [silence > 2 s], speed exceeded [v > 10 km/h for 0.2 s], perception fault, left the ODD [locError > 0.20 m]. The MRM ends in MinimalRiskCondition (standstill, hazard lights on, operator and driver notified); only an operator release leads back to Idle.')
Add (Bullet '**Sequence diagram** for Retrieve vehicle with lifelines app, cloud, vehicle and garage infrastructure: a loop for status updates, an alt for pickup zone free or occupied, and the duration constraint {<= 5 s} (FUN-02.1). The messages to the vehicle are the events evRetrieveCommand, evRouteAssigned, evZoneFree and evZoneOccupied, which are also events in the state machine.')
Add (Bullet '**Activity diagram** for Park vehicle, refined: a fork/join for the parallel work, object flows for Route and SlotId, and an interruptible region around driving and parking with an interrupt flow to the MRM. All vehicle actions match a state or entry action of the state machine.')

Add (P '3. Open questions' 'Heading2')
Add (Bullet 'MRM triggers also fire in stationary states (HandOver, Parked). Is going to Braking there acceptable, or should the guard require movement?')
Add (Bullet 'The five partitions (driver, app, cloud, infrastructure, vehicle) exist in the model, but the lane graphics could not be drawn with our tools; each action text starts with its partition. Is that acceptable?')
Add (Bullet 'All timing values are assumptions. Which of A1 to A5 should we replace by a datasheet value first? We think A2 (detector WCET) and A5 (brake build-up).')

Add (P '4. AI-use statement' 'Heading2')
Add (P 'Tool: Claude Code (Anthropic Claude Sonnet 5.5). Used for: scripting the state machine, sequence diagram and activity diagram into Rhapsody through its Java API, calculating the timing budget, and drafting this summary. Checked by: the generated diagrams were exported and inspected, and the budget arithmetic was recomputed. [Fill in what you checked yourselves, and which parts you can reproduce without the tool.]' '' $S)

# portrait copy of the packaging step (the shared one ends in a landscape section)
$pkg = (Get-Content "$PSScriptRoot\report_package.ps1" -Raw) -replace 'w:w="16838" w:h="11906" w:orient="landscape"', 'w:w="11906" w:h="16838"' -replace 'w:top="1000" w:right="1080" w:bottom="1000" w:left="1080"', 'w:top="680" w:right="900" w:bottom="620" w:left="900"' -replace '<w:sz w:val="21"/><w:szCs w:val="21"/>', '<w:sz w:val="18"/><w:szCs w:val="18"/>' -replace 'w:val="44"', 'w:val="30"' -replace 'w:val="30"/><w:szCs w:val="30"/></w:rPr></w:style>?
<w:style w:type="paragraph" w:styleId="Heading2"', 'w:val="24"/><w:szCs w:val="24"/></w:rPr></w:style><w:style w:type="paragraph" w:styleId="Heading2"'
$tmp = Join-Path $env:TEMP 'pkg_portrait_m4.ps1'
[System.IO.File]::WriteAllText($tmp, $pkg, (New-Object System.Text.UTF8Encoding($false)))
. $tmp

# export PDF with Word and report the page count
$pdf = [System.IO.Path]::ChangeExtension($out, '.pdf')
$w = New-Object -ComObject Word.Application
$w.Visible = $false
try {
  $d = $w.Documents.Open($out, $false, $true)
  $pages = $d.ComputeStatistics(2)
  $d.ExportAsFixedFormat($pdf, 17)
  $d.Close($false)
  "Pages: $pages   PDF: $pdf"
} finally { $w.Quit() }
