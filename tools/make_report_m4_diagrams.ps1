# Builds report\AVP_M4_Report_generated.docx (landscape, with the three diagrams) and exports a PDF with Word.
# Never touches a file you edited by hand. ASCII-only source: special characters use {tokens} (see Esc in report_helpers.ps1).
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\report_helpers.ps1"
$out = Join-Path $root 'AVP_M4_Report_generated.docx'
$img = Join-Path $root 'img_m4'

Add-Type -AssemblyName System.Drawing
$figs = [ordered]@{}
$figDim = @{}
foreach ($n in 'statemachine', 'sequence', 'activity') {
  $f = Join-Path $img "$n.png"
  if (Test-Path $f) {
    $figs[$n] = $f
    $im = [System.Drawing.Image]::FromFile($f); $figDim[$n] = @($im.Width, $im.Height); $im.Dispose()
  }
}
function Build-DocRels {
  $x = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/><Relationship Id="rIdNum" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering" Target="numbering.xml"/>'
  foreach ($k in $figs.Keys) { $x += '<Relationship Id="rId_' + $k + '" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/' + $k + '.png"/>' }
  return $x + '</Relationships>'
}
function Figure([string]$key, [string]$placeholder, [double]$widthIn) {
  if ($figs.Contains($key)) { return (Img ('rId_' + $key) $key $figDim[$key][0] $figDim[$key][1] $widthIn) }
  return (P ('[' + $placeholder + ']') '' 0 $true '<w:jc w:val="center"/>')
}
$body = New-Object System.Text.StringBuilder
function Add([string]$x) { [void]$body.Append($x) }
function PageBreak { return '<w:p><w:r><w:br w:type="page"/></w:r></w:p>' }

Add (P 'AVP Project {-} Milestone 4 Report: behaviour and timing budget' 'Title')
Add (P '2IN70 Software Engineering for Autonomous Systems {.} Behaviour modelling and timing budget {.} 4 December 2026' 'Subtitle')
Add (P 'Pair: Siddharth Rajopadhye (2566052) and Julia Berkvens (161308)' '' 0 $false '<w:spacing w:after="120"/>')
Add (P 'This report accompanies the one-page summary and the Monday presentation. It builds on the Milestone 2 requirements, the Milestone 3 safety goals and the Milestone 3 activity diagram. All diagrams are exported from our Rhapsody SysML model.')

# ------------------------------------------------------------ 1 state machine
Add (P '1. Mission state machine' 'Heading1')
Add (Figure 'statemachine' 'Figure 1: mission state machine of AVP_System. Insert the export from Rhapsody here.' 6.7)
Add (P 'Figure 1 {-} Mission state machine of AVP_System (statechart on the block). Initial states are defined in the model but not drawn by the export.' 'Caption')
$st = @(
  @('Idle', 'Waiting at the drop-off or pick-up zone; no mission.', 'hazardLights(off)'),
  @('MissionActive', 'Composite state for the whole mission; the MRM triggers leave from it.', '-'),
  @('HandOver > Authenticating, CheckingSurroundings', 'Driver hands over; the start command is authenticated and the area within 1 m is checked.', 'authenticateStartCommand(); checkAreaWithin1m()'),
  @('Parking > AwaitingRoute, DrivingToSpace, Docking', 'Route requested from the garage, driven at 10 km/h, parked within 0.10 m.', 'requestRoute(); driveRoute(); reportPosition(1 s); parkWithin0.10m()'),
  @('Parked', 'Vehicle holds its space until a retrieve command arrives.', 'holdStationary(); reportStatus()'),
  @('Retrieval > Planning, DrivingToPickup, WaitingForZone', 'Route to the pick-up zone; waits if the zone is occupied.', 'requestRoute(); driveRoute(); holdStationary()'),
  @('HandBack', 'Car is in the pick-up zone, the driver is told it is ready.', 'notifyDriver(carReady)'),
  @('MRM > Braking, MinimalRiskCondition', 'Minimal risk manoeuvre: brake to standstill, then hold the minimal risk condition.', 'brakeToStandstill(); hazardLights(on); holdStationary(); notifyOperatorAndDriver()')
)
Add (Tbl @(4300, 5200, 5178) @('State (substates)', 'Meaning', 'Entry actions') $st)
Add (P 'MRM triggers from the HARA. Each one is a transition from the composite state MissionActive to MRM, so the vehicle can reach the MRM from every state of the mission.' 'Heading2')
$mrm = @(
  @('evPersonDetected', 'd_person <= d_stop', 'H1 / SG1', 'FSR-1.1'),
  @('evLinkTimeout', 'silence > 2 s*', 'H2 / SG2', 'FSR-2.1'),
  @('evSpeedExceeded', 'v > 10 km/h for 0.2 s*', 'H5 / SG4', 'FSR-4.1'),
  @('evPerceptionFault', '(none)', 'H1 / SG1', 'FSR-1.2'),
  @('evLeftODD', 'locError > 0.20 m*', 'Milestone 2, ODD-03', 'ODD-03')
)
Add (Tbl @(3400, 4000, 3600, 3678) @('Trigger event', 'Guard', 'Hazard / safety goal', 'Requirement') $mrm)
Add (P '**Minimal risk condition.** MinimalRiskCondition is the end state of the MRM: the vehicle is at standstill (speed == 0), hazard lights are on, and operator and driver are notified. The only way out is the event evOperatorRelease with the guard operatorAuthorised, which aborts the mission and leads back to Idle. Values marked * are placeholders.')

# ------------------------------------------------------------ 2 sequence
Add (P '2. Sequence diagram: Retrieve vehicle' 'Heading1')
Add (Figure 'sequence' 'Figure 2: sequence diagram for Retrieve vehicle. Insert the export from Rhapsody here.' 6.4)
Add (P 'Figure 2 {-} Sequence diagram for Retrieve_Vehicle with the lifelines app, cloud, vehicle and garageInfrastructure.' 'Caption')
$seq = @(
  @('loop', 'Status updates: while the mission is active the vehicle reports position and state to the cloud every 1 s, and the cloud forwards them to the app (FUN-03.1).'),
  @('alt', 'The pick-up zone is free (evZoneFree), or it is occupied (evZoneOccupied): the vehicle waits, reports "waiting for zone" and continues when evZoneFree arrives.'),
  @('duration constraint', '{<= 5 s} from the retrieve request to the moment the vehicle starts its mission (FUN-02.1).')
)
Add (Tbl @(3000, 11678) @('Element', 'Meaning') $seq)
Add (P 'Messages the vehicle receives and where they appear in the state machine' 'Heading2')
$cons1 = @(
  @('evRetrieveCommand', 'Parked -> Retrieval'),
  @('evRouteAssigned', 'AwaitingRoute -> DrivingToSpace (parking) and Planning -> DrivingToPickup (retrieval)'),
  @('evZoneOccupied', 'DrivingToPickup -> WaitingForZone'),
  @('evZoneFree', 'WaitingForZone -> DrivingToPickup')
)
Add (Tbl @(4000, 10678) @('Message to the vehicle', 'Event and transition in the state machine') $cons1)

# ------------------------------------------------------------ 3 activity
Add (P '3. Activity diagram: Park vehicle (refined)' 'Heading1')
Add (Figure 'activity' 'Figure 3: refined activity diagram for Park vehicle. Insert the export from Rhapsody here.' 7.8)
Add (P 'Figure 3 {-} Refined activity diagram for Park_Vehicle: fork/join, object flows Route and SlotId, and an interruptible region for the MRM.' 'Caption')
$act = @(
  @('Partitions', 'Driver, App, Cloud, Infrastructure and Vehicle are defined as partitions in the model. The lane graphics could not be drawn with our tools, so each action starts with its partition name.'),
  @('Fork / join', 'After the area check the infrastructure assigns a space and computes the route while the cloud opens the status stream to the app. Both finish before the vehicle drives.'),
  @('Object flows', 'Route and SlotId flow from the infrastructure action to the driving action. Both object nodes still have the default type int.'),
  @('Interruptible region', 'Driving and parking form an interruptible region. An MRM trigger leaves the region to the MRM actions (brake to standstill, hazard lights on, notify operator and driver).'),
  @('Alternative flows', 'Not authenticated: the cloud rejects the request. Person within 1 m: the vehicle does not start and notifies the driver.')
)
Add (Tbl @(3000, 11678) @('Feature', 'In the diagram') $act)
Add (P 'Vehicle actions and where they appear in the state machine' 'Heading2')
$cons2 = @(
  @('Check that nobody is within 1 m', 'State CheckingSurroundings (entry action checkAreaWithin1m())'),
  @('Do not start, notify driver', 'Transition CheckingSurroundings -> Idle on evAreaChecked [!areaFree] / notifyDriver(blocked)'),
  @('Drive route, report position every 1 s', 'States DrivingToSpace and DrivingToPickup (entry action driveRoute(); reportPosition(1 s))'),
  @('Park within 0.10 m, hold the vehicle', 'State Docking (parkWithin0.10m()), transition to Parked on evDocked [lateralError <= 0.10 m], state Parked (holdStationary())'),
  @('MRM: brake to standstill, hazard lights on', 'State MRM > Braking (entry action brakeToStandstill(); hazardLights(on))')
)
Add (Tbl @(5000, 9678) @('Vehicle action in the activity diagram', 'State, event or action in the state machine') $cons2)

# ------------------------------------------------------------ 4 timing
Add (P '4. Emergency-stop timing budget' 'Heading1')
Add (P 'Chain: sensing, perception, decision, communication, braking, at the ODD speed of 10 km/h (2.78 m/s). Every value is a worst case. A sampled sensor adds up to one full period of data age. We did not use the lecture slides as a source, so every stage value is marked as an assumption (A1 to A5).')
$tb = @(
  @('Sensing', '60 ms', 'Camera at 20 Hz: one full period of data age (50 ms) plus 10 ms readout. Assumption A1: the sensor is not chosen yet.'),
  @('Perception', '100 ms', 'Worst-case execution time of the pedestrian detector. Assumption A2: to be measured on the target ECU.'),
  @('Decision', '30 ms', '50 Hz safety task: up to 20 ms wait for the next activation plus 10 ms run. Assumption A3.'),
  @('Communication', '10 ms', 'One CAN brake request: frame time of about 0.26 ms at 500 kbit/s plus queueing, rounded up. Assumption A4.'),
  @('Braking', '150 ms', 'Brake build-up until the deceleration is reached. Assumption A5: to be confirmed with the brake supplier.'),
  @('**Total**', '**350 ms**', 'Sum of the worst cases.')
)
Add (Tbl @(2600, 1500, 10578) @('Stage', 'Worst case', 'Source or assumption') $tb)
Add (P 'Stopping distance: d = v x t_react + v^2 / (2a), with v = 2.78 m/s (ODD-01), t_react = 0.35 s and a = 3 m/s^2 (SAF-01.2). Reaction distance 2.78 x 0.35 = 0.97 m. Braking distance 2.78^2 / (2 x 3) = 1.29 m. **d_stop = 2.26 m.**')
$chk = @(
  @('SAF-01.2: braking starts within 0.5 s', '0.50 s', '0.35 s', '0.15 s (30 %)'),
  @('SAF-01.1 with 0.5 m clearance (test TC-SIM-01): stop within 5 m - 0.5 m', '4.50 m', '2.26 m', '2.24 m (50 %)')
)
Add (Tbl @(7000, 2200, 2200, 3278) @('Requirement check', 'Limit', 'Result', 'Margin') $chk)
$sens = @(
  @('Baseline (table above)', '0.35 s', '2.26 m', 'Both checks met.'),
  @('Brake build-up 300 ms instead of 150 ms', '0.50 s', '2.67 m', 'SAF-01.2 exactly at its limit (margin 0); distance check met.'),
  @('Braking only 2 m/s^2 instead of 3 m/s^2', '0.35 s', '2.90 m', 'Distance check met, but SAF-01.2 requires at least 3 m/s^2.')
)
Add (Tbl @(5600, 1800, 1800, 5478) @('Sensitivity', 'Chain', 'd_stop', 'Result') $sens)

# ------------------------------------------------------------ 5 review questions
Add (P '5. Checks against the review questions' 'Heading1')
$rev = @(
  @('Can the vehicle reach the MRM from every state in which it moves, and is the minimal risk condition well defined?', 'Yes. All five MRM triggers leave the composite state MissionActive, which contains every moving state. MinimalRiskCondition is defined as standstill, hazard lights on, operator and driver notified, with exit only by operator release.'),
  @('Do the sequence and activity diagrams match the state machine?', 'The messages the vehicle receives and the vehicle actions each map to an event, state or action (two tables above).'),
  @('Is the timing budget worst-case, with every number sourced or marked as an assumption?', 'Worst case per stage, including a full sensor period of data age. All stage values are marked as assumptions; the speed, deceleration, range and clearance come from our requirements.'),
  @('Does the result meet the requirement, and is the margin stated?', 'Yes: 0.15 s (30 %) against SAF-01.2 and 2.24 m (50 %) against the 4.5 m available stopping distance.')
)
Add (Tbl @(5800, 8878) @('Question', 'Answer') $rev)

# ------------------------------------------------------------ 6 choices, questions, AI
Add (P '6. Main choices and open questions' 'Heading1')
Add (P 'Main choices' 'Heading2')
Add (Bullet '**One composite state for the whole mission.** MissionActive lets one group of MRM transitions cover every state, instead of one transition per moving state.')
Add (Bullet '**Shared event names.** The sequence diagram and the state machine use the same events, so the consistency check is a lookup.')
Add (Bullet '**Worst-case chain with explicit assumptions.** Each stage has a number and a stated basis, so it can be replaced by a datasheet value later.')
Add (P 'Open questions' 'Heading2')
Add (Bullet 'MRM triggers also fire in stationary states (HandOver, Parked). Is going to Braking there acceptable, or should the guard require movement?')
Add (Bullet 'The lane graphics of the five partitions could not be drawn with our tools. Is a partition prefix in every action text acceptable?')
Add (Bullet 'Which assumption should we replace by a datasheet value first? We think A2 (detector worst-case time) and A5 (brake build-up).')
Add (Bullet 'The object nodes Route and SlotId still have the default type int. Which type should they get?')
Add (P 'AI-use statement' 'Heading2')
Add (P 'Tool: Claude Code (Anthropic Claude Sonnet 5.5). Used for: scripting the state machine, the sequence diagram and the activity diagram into Rhapsody through its Java API, calculating the timing budget, and drafting this report and the summary. Checked by: the generated diagrams were exported and inspected, and the budget arithmetic was recomputed. [Fill in what we checked ourselves, and which parts we can reproduce without the tool.]')

. "$PSScriptRoot\report_package.ps1"

# export a PDF with Word and report the page count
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
