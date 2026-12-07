# Builds report\AVP_M3_Progress_Report.docx. Text and tables only; figures are inserted if exported PNGs exist in report\img_m3\.
# ASCII-only source: special characters use {tokens} (see Esc in report_helpers.ps1).
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\report_helpers.ps1"
$out = Join-Path $root 'AVP_M3_Progress_Report_generated.docx'   # never the file you edit in Word
$img = Join-Path $root 'img_m3'

# figures that exist
Add-Type -AssemblyName System.Drawing
$figs = [ordered]@{}
$figDim = @{}
foreach ($n in 'requirements', 'activity') {
  $f = Join-Path $img (($(if ($n -eq 'requirements') { 'safety' } else { $n })) + '.png')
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

Add (P 'AVP Project {-} Milestone 3 Progress Report' 'Title')
Add (P '2IN70 Software Engineering for Autonomous Systems {.} Process, safety analysis and tests {.} [date]' 'Subtitle')
Add (P 'Pair: Siddharth and Julia [add surnames and student numbers]' '' 0 $false '<w:spacing w:after="120"/>')
Add (P 'This report follows the five points of the assignment in order. It builds on the Milestone 2 requirements (FUN, PER, SAF, ODD). Values marked {D} are placeholders that we still have to agree on.')

# ---------------------------------------------------------------- 1 process
Add (P '1. Process choice' 'Heading1')
$proc = @(
  @('ISO 26262 and Automotive SPICE', 'Natural fit: plan, hazard analysis, safety goals and one verification step per V level give the traceable work products both ask for.', 'Same V for every release, but the work products must be updated in every iteration; traceability needs discipline.'),
  @('Suppliers (sensors, garage infrastructure, cloud)', 'Interfaces and responsibilities are fixed early in a development interface agreement (ISO 26262-8).', 'Interfaces may change between iterations; needs a frozen interface baseline per release.'),
  @('Over-the-air updates (UN R156)', 'Built for one big release; later updates need an extra process on top.', 'Increments are normal; every update goes through the V again, scoped by impact analysis.'),
  @('Uncertainty in perception (SOTIF)', 'Performance limits of the pedestrian detection appear late, at integration and test track.', 'Early simulation and data iterations show triggering conditions and limits sooner.'),
  @('Cost and risk', 'Slow feedback, expensive late changes.', 'More planning and documentation effort per iteration.')
)
Add (Tbl @(2100, 3823, 3823) @('Aspect', 'Classic V-model', 'V-model with agile iterations') $proc)
Add (P '**Our choice: a V-model with agile iterations.** The V is the backbone: the hazard analysis, safety goals, functional safety concept and architecture are fixed early and baselined, because ISO 26262 and Automotive SPICE need them to be traceable. The perception and planning software is built in short iterations, each checked by scenario-based simulation and regression tests; hardware-in-the-loop and test-track runs happen at release gates. Suppliers get a frozen interface baseline for every release. After start of production the same increments carry over-the-air updates (UN R156), each one re-verified through the V. A pure V-model would find perception limits too late, and a pure agile process would make the safety evidence hard to keep consistent.')
Add (SectBreak $false)

# ---------------------------------------------------------------- 2 HARA
Add (P '2. Mini-HARA' 'Heading1')
Add (P 'Ratings follow ISO 26262-3: S = severity (S0 to S3), E = exposure (E0 to E4), C = controllability (C0 to C3). The vehicle drives without occupants at low speed (ODD-01: 10 km/h{D}) in a garage.')
$hara = @(
  @('H1', 'AVP does not stop for a person in its path', 'Driving to the parking space or pick-up zone, driverless, in a lane that pedestrians also use', '**S2**||Run over at up to 10 km/h: fractures, severe but survivable', '**E3**||People walk in the lanes during a minority of the drives', '**C3**||No driver on board and a quiet car: nobody can take over, the person may not notice it', '**B**', 'SG1'),
  @('H2', 'AVP keeps driving after the link to the garage infrastructure is lost', 'Driving in the AVP zone among other AVP cars, coordination by the garage is gone', '**S1**||Low-speed contact between cars, light injuries at most (persons are covered by H1)', '**E4**||Driving among other AVP cars is the normal case in the zone', '**C2**||Other cars and persons can still avoid a car at 10 km/h', '**A**', 'SG2'),
  @('H3', 'AVP touches a neighbouring parked car', 'Parking manoeuvre in the dense AVP zone with gaps of about 0.10 m{D}', '**S0**||Property damage only, no injuries', '**E4**||Every parking manoeuvre', '**C3**||No one on board to intervene', '**QM**||S0 gives no ASIL', 'none: handled as a quality requirement (SAF-03)'),
  @('H4', 'AVP starts moving while a person is close to the vehicle', 'Hand-over at the drop-off zone: the driver has just left and the mission starts within 5 s{D}', '**S2**||Person pushed or run over at low speed (child, luggage): severe injury possible', '**E3**||A person is next to the car at some of the starts (driver stepping away, passengers)', '**C2**||The person is next to the car and can usually step away or call out; low speed', '**A**', 'SG3'),
  @('H5', 'AVP drives faster than the garage speed limit', 'Driving in a lane with a person in it, speed controller fault (unintended acceleration)', '**S3**||Impact at, for example, 25 km/h: life-threatening injuries possible', '**E3**||A person is in the lane for some of the drives (as H1)', '**C3**||No driver; a person cannot avoid a car that fast', '**C**', 'SG4')
)
Add (Tbl @(550, 2300, 2500, 2250, 2150, 2250, 800, 1878) @('ID', 'Hazardous event', 'Operational situation', 'Severity', 'Exposure', 'Controllability', 'ASIL', 'Safety goal') $hara)
Add (P 'ASIL check against the ISO 26262-3 table: S2/E3/C3 = B, S1/E4/C2 = A, S2/E3/C2 = A, S3/E3/C3 = C, and S0 is always QM.')
$sg = @(
  @('SG1', 'Avoid collisions with persons during driverless driving.', 'B', 'Standstill, hazard lights on', 'H1'),
  @('SG2', 'Bring the vehicle to a stop when coordination with the garage is lost.', 'A', 'Standstill, hazard lights on, operator notified', 'H2'),
  @('SG3', 'Avoid unintended vehicle motion while a person is close to the vehicle.', 'A', 'Vehicle stays at standstill', 'H4'),
  @('SG4', 'Do not exceed the speed limit of 10 km/h{D}.', 'C', 'Standstill (brake to a stop)', 'H5')
)
Add (Tbl @(700, 5878, 900, 5000, 2200) @('Goal', 'Safety goal', 'ASIL', 'Safe state', 'From hazard') $sg)

# ---------------------------------------------------------------- 3 requirement diagram
Add (P '3. Requirement diagram' 'Heading1')
Add (P 'The Milestone 2 requirement diagram stays as it was. The safety part is a second requirement diagram, AVP_Safety_Requirements, which also shows the Milestone 2 requirements and use cases that the safety goals refer to.')
Add (Figure 'requirements' 'Figure 1: updated requirement diagram with safety goals, functional safety requirements and the deriveReqt and trace links. Insert the export from Rhapsody here.' 9.6)
Add (P 'Figure 1 {-} Requirement diagram: safety goals, functional safety requirements (FSR), {LQ}deriveReqt{RQ} from each FSR to its safety goal, and {LQ}trace{RQ} from each safety goal to the Milestone 2 requirement or use case it relates to.' 'Caption')
$fsr = @(
  @('FSR-1.1', 'If a person is detected in the planned path within the stopping distance, then the AVP system shall brake to standstill before contact.', 'B', 'SG1'),
  @('FSR-1.2', 'If the perception function reports no valid detection (sensor fault or blinded sensor), then the AVP system shall bring the vehicle to standstill.', 'B', 'SG1'),
  @('FSR-2.1', 'If the connection to the garage infrastructure is lost for more than 2 s{D}, then the AVP system shall bring the vehicle to standstill.', 'A', 'SG2'),
  @('FSR-2.2', 'While the vehicle has stopped because of a lost connection, the AVP system shall keep it stationary with the hazard lights on until the operator releases it.', 'A', 'SG2'),
  @('FSR-3.1', 'When a mission is about to start, the AVP system shall start moving only if no person is detected within 1 m{D} of the vehicle.', 'A', 'SG3'),
  @('FSR-3.2', 'The AVP system shall accept a start command only from an authenticated user after the hand-over has been confirmed.', 'A', 'SG3'),
  @('FSR-4.1', 'If the measured speed exceeds 10 km/h{D} for more than 0.2 s{D}, then an independent speed monitor shall bring the vehicle to standstill.', 'C', 'SG4'),
  @('FSR-4.2', 'The AVP system shall limit the commanded speed to 10 km/h{D}.', 'C', 'SG4')
)
Add (Tbl @(1000, 9378, 800, 3500) @('ID', 'Functional safety requirement (EARS)', 'ASIL', '{LQ}deriveReqt{RQ} to') $fsr)
$tr = @(
  @('SG1', 'SAF-01 (pedestrian detected: standstill), UC-05 Stop_Safely'),
  @('SG2', 'SAF-02 (connection lost: standstill), UC-05 Stop_Safely'),
  @('SG3', 'FUN-01.1 (start of the parking mission), UC-01 Park_Vehicle'),
  @('SG4', 'ODD-01 (speed limit)')
)
Add (Tbl @(1200, 13478) @('Safety goal', '{LQ}trace{RQ} to Milestone 2 requirement or use case') $tr)

# ---------------------------------------------------------------- 4 tests
Add (P '4. Test cases' 'Heading1')
Add (P 'One test case per testing technique from the lecture. Each one has a {LQ}verify{RQ} link to the requirement it verifies, also in the model. New or changed functions go through SiL first, then HiL, then the test track.')
$tc = @(
  @('TC-UT-01||unit test', 'FSR-4.2', 'Speed limiter function built alone; limit parameter 10 km/h{D}.', 'Feed commanded speeds of 0, 8, 10, 12 and 30 km/h into the function.', 'Output equals the input up to 10 km/h; for 12 and 30 km/h the output is 10.0 km/h (tolerance 0.1 km/h). No output above 10.1 km/h.', 'Unit test on the development PC (host build), run automatically in the build pipeline.'),
  @('TC-IT-01||integration test', 'FSR-2.1', 'Driving function, communication module and brake controller integrated; vehicle model drives at 10 km/h; garage heartbeat every 0.5 s.', 'Stop the garage heartbeat at t = 0.', 'Brake command issued after 2.0 s{D} of silence; standstill within 3.5 s of the last heartbeat; hazard lights on; event logged; operator notified within 2 s.', 'Software integration test with a simulated link (SiL); repeated with 100 ms and 1 s link delay.'),
  @('TC-HIL-01||hardware-in-the-loop test', 'FSR-1.2', 'Target ECU with sensor and brake interfaces on the HiL bench; simulated lane, vehicle at 10 km/h; camera signal valid.', 'Inject a camera signal loss (frozen image) for 0.5 s.', 'Perception flags the data as invalid within 0.2 s{D}; vehicle at standstill within 1.5 s{D}; fault stored in the log.', 'HiL bench with fault injection: real ECU, simulated environment.'),
  @('TC-SIM-01||scenario-based simulation', 'FSR-1.1', 'Simulated garage lane, AVP at 10 km/h, dry floor, lighting 50 to 300 lux.', 'A 1.2 m pedestrian steps out from behind a pillar at 6 m; vary pedestrian speed from 0.5 to 2.0 m/s and the lighting; 500 runs.', 'No collision in 500 runs; minimum distance to the pedestrian at least 0.5 m in every run.', 'Scenario-based simulation (SiL) with a parameter sweep; critical runs are repeated on HiL and on the test track.'),
  @('TC-ACC-01||acceptance test on a test track', 'FSR-3.1', 'Test track with garage mock-up, dry floor, 50 lux; vehicle at standstill in the drop-off zone; authenticated hand-over.', 'Place a 1.2 m dummy 0.5 m beside the vehicle, then confirm the hand-over; after 10 s remove the dummy.', 'Vehicle does not move while the dummy is there; the app shows "path blocked" within 2 s; after removal the vehicle starts within 5 s{D} (FUN-01.1).', 'Acceptance test with the real vehicle on the test track, after SiL and HiL.')
)
Add (Tbl @(1700, 1100, 2700, 2700, 3500, 2978) @('Test case', '{LQ}verify{RQ}', 'Preconditions', 'Stimulus', 'Expected result', 'Environment and method') $tc)

# ---------------------------------------------------------------- 5 activity diagram
Add (P '5. Activity diagram: Park vehicle' 'Heading1')
Add (Figure 'activity' 'Figure 2: activity diagram for the use case Park vehicle with partitions Driver, AVP system and Garage infrastructure. Insert the export from Rhapsody here.' 6.4)
Add (P 'Figure 2 {-} Activity diagram for Park_Vehicle. The three partitions (Driver, AVP system, Garage infrastructure) are defined in the model; the table below lists which actions belong to which partition.' 'Caption')
$part = @(
  @('Driver', 'Confirm hand-over in the app'),
  @('AVP system', 'Authenticate start command; check that nobody is within 1 m of the vehicle; reject command; do not start and notify driver; drive to the space and report position; brake to standstill and wait until the path is clear; go to standstill with hazard lights on, notify operator and driver, abort mission; park within 0.10 m and hold the vehicle; notify driver that the vehicle is parked'),
  @('Garage infrastructure', 'Assign a free space in the AVP zone; mark the space as occupied')
)
Add (Tbl @(3000, 11678) @('Partition', 'Actions') $part)
$act = @(
  @('Normal flow', 'The driver confirms the hand-over; AVP authenticates the command and checks that nobody is close to the car; the garage assigns a space; AVP drives there and reports its position; it parks, holds the vehicle; the garage marks the space as occupied and the driver is notified.'),
  @('Alternative 1: not authenticated', 'The start command is rejected, the vehicle does not move and the driver is notified (FSR-3.2).'),
  @('Alternative 2: person close to the vehicle', 'The mission does not start and the driver is notified; the driver can request a new start when the area is free (FSR-3.1).'),
  @('Unwanted behaviour 1: obstacle in the path', 'AVP brakes to standstill, waits until the path is clear and then continues driving to the space (FSR-1.1).'),
  @('Unwanted behaviour 2: loss of the garage link', 'AVP brings the vehicle to standstill with the hazard lights on, notifies operator and driver, and the mission stays aborted until the operator releases it (FSR-2.1, FSR-2.2).')
)
Add (Tbl @(3600, 11078) @('Flow', 'Description') $act)

# ---------------------------------------------------------------- choices
Add (P 'Main choices and open questions' 'Heading1')
Add (P 'Main choices' 'Heading2')
Add (Bullet '**Process.** V-model with agile iterations, because the safety work products must be traceable while perception needs early feedback.')
Add (Bullet '**Ratings.** We rate people in the lanes as E3 because the ODD says pedestrians are not expected in the AVP zone but possible. H3 (touching a parked car) has no injuries (S0) and is therefore QM.')
Add (Bullet '**Four safety goals** from the four hazards with an ASIL, and eight functional safety requirements; each goal has a safe state of standstill.')
Add (Bullet '**Links.** {LQ}deriveReqt{RQ} from each FSR to its safety goal, {LQ}trace{RQ} from each safety goal to the Milestone 2 requirement or use case, {LQ}verify{RQ} from each test case to its FSR.')
Add (P 'Open questions' 'Heading2')
Add (Bullet 'If people cannot be kept out of the lanes, H1 would be E4 and ASIL C. Is E3 acceptable for the AVP zone?')
Add (Bullet 'We used {LQ}trace{RQ} from a safety goal to the Milestone 2 requirement or use case. Is that the stereotype you expect for this link?')
Add (Bullet 'SAF-03 (distance to a parked car) is now a quality requirement because H3 is QM. Do we keep it in the safety requirements of Milestone 2?')
Add (Bullet 'Numbers marked {D} (speeds, times, distances) are still placeholders.')
Add (P 'Use of AI tools' 'Heading2')
Add (P '[Fill in: what we used AI tools for, and what we built and checked ourselves in Rhapsody.]')

. "$PSScriptRoot\report_package.ps1"
