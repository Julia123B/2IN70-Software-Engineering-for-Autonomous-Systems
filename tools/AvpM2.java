import com.telelogic.rhapsody.core.*;
import java.util.*;

/**
 * Milestone 2 helper: fills the OPEN Rhapsody model with
 *  - 5 use cases (with actor goals as descriptions), include/extend, actor associations, use case diagram
 *  - 17 EARS requirements (ID, text, rationale, priority, verification), containment
 *  - "refine" dependencies from use cases to requirements
 *  - nodes and arrows on an existing requirements diagram
 *
 * Every step is wrapped in try/catch and logged, so one failure does not stop the rest.
 * Safe to re-run: existing elements are found by name and reused.
 * NOT tested against Rhapsody 9.0 yet (written from the bundled API docs).
 */
public class AvpM2 {

    // ---- names that must exist in the open model (from your tree) ----
    static final String UC_PKG = "Use_Cases";
    static final String REQ_PKG = "Requirements";
    static final String REQ_DIAGRAM = "AVP_Req_ParkRetrieve"; // Julia's requirements diagram
    static final String UC_DIAGRAM = "AVP_UseCases_M2";

    static IRPApplication app;
    static IRPProject prj;
    static int ok = 0, fail = 0;

    static void log(String s) { System.out.println(s); }
    static void good(String s) { ok++; log("  OK    " + s); }
    static void bad(String s, Throwable t) { fail++; log("  FAIL  " + s + "  -> " + t); }

    static IRPModelElement find(IRPModelElement root, String name, String meta) {
        try { return root.findNestedElementRecursive(name, meta); } catch (Throwable t) { return null; }
    }

    // ------------------------------------------------------------------ use cases
    static String[][] UCS = {
        // name, actor goal (description)
        {"Park_Vehicle", "Actor goal (Driver): hand over the car at the drop-off zone and have it parked in a space assigned by the garage, without searching for one."},
        {"Retrieve_Vehicle", "Actor goal (Driver): request the car and find it waiting in the pick-up zone with little waiting time."},
        {"Show_Mission_Status", "Actor goal (Driver): see where the car is and what it is doing during a mission, so the driver can trust the service."},
        {"Supervise_AVP_Zone", "Actor goal (Garage operator): see the state of AVP cars in the zone and keep operation safe and smooth."},
        {"Stop_Safely", "Actor goal (Other road user, Garage infrastructure): the car stops safely when a person or obstacle is in its path, or when the ODD is left."}
    };

    // actor name in model -> use cases it takes part in
    static String[][] ASSOC = {
        {"Driver", "Park_Vehicle", "Retrieve_Vehicle", "Show_Mission_Status"},
        {"Pedestrain", "Park_Vehicle", "Retrieve_Vehicle", "Stop_Safely"},   // "Pedestrain" = Garage_Infrastructure (renamed later)
        {"Other driver", "Stop_Safely"},                                       // = Other_Road_User
        {"Garage operator", "Supervise_AVP_Zone"}
    };

    // {from, to, stereotype}
    static String[][] UC_DEPS = {
        {"Park_Vehicle", "Show_Mission_Status", "include"},
        {"Retrieve_Vehicle", "Show_Mission_Status", "include"},
        {"Stop_Safely", "Park_Vehicle", "extend"},
        {"Stop_Safely", "Retrieve_Vehicle", "extend"}
    };

    // Top-level only (NOT recursive): a recursive search can match a read-only package of the
    // same name inside the SysML profile.
    static IRPPackage topPackage(String name) {
        try {
            IRPModelElement e = prj.findNestedElement(name, "Package");
            if (e != null) log("  using package " + e.getFullPathName());
            return (IRPPackage) e;
        } catch (Throwable t) { return null; }
    }

    static IRPStereotype stereo(String... candidates) {
        for (String c : candidates) {
            IRPModelElement e = find(prj, c, "Stereotype");
            if (e != null) return (IRPStereotype) e;
        }
        return null;
    }

    static void useCases() {
        log("== Use cases");
        IRPPackage pkg = topPackage(UC_PKG);
        if (pkg == null) { log("  Package " + UC_PKG + " not found, skipping use cases"); return; }

        Map<String, IRPUseCase> uc = new LinkedHashMap<String, IRPUseCase>();
        for (String[] u : UCS) {
            try {
                IRPUseCase x = (IRPUseCase) find(pkg, u[0], "UseCase");
                if (x == null) x = pkg.addUseCase(u[0]);
                x.setDescription(u[1]);
                uc.put(u[0], x);
                good("use case " + u[0]);
            } catch (Throwable t) { bad("use case " + u[0], t); }
        }

        // include / extend as dependencies
        Map<String, IRPDependency> deps = new LinkedHashMap<String, IRPDependency>();
        for (String[] d : UC_DEPS) {
            try {
                IRPDependency dep = uc.get(d[0]).addDependencyTo(uc.get(d[1]));
                IRPStereotype st = stereo(d[2], cap(d[2]));
                if (st != null) dep.setStereotype(st); else log("  WARN  no stereotype '" + d[2] + "' found; dependency left plain");
                deps.put(d[0] + ">" + d[1], dep);
                good(d[2] + " " + d[0] + " -> " + d[1]);
            } catch (Throwable t) { bad(d[2] + " " + d[0] + " -> " + d[1], t); }
        }

        // diagram
        IRPUseCaseDiagram dia;
        try {
            dia = (IRPUseCaseDiagram) find(pkg, UC_DIAGRAM, "UseCaseDiagram");
            if (dia == null) dia = pkg.addUseCaseDiagram(UC_DIAGRAM);
        } catch (Throwable t) { bad("use case diagram", t); return; }

        Map<String, IRPGraphNode> node = new HashMap<String, IRPGraphNode>();
        Map<String, int[]> box = new HashMap<String, int[]>();
        try { dia.addNewNodeByType("System Border", 210, 20, 320, 640); good("system border"); }
        catch (Throwable t) { bad("system border (draw AVP boundary by hand)", t); }

        int y = 70;
        for (String[] u : UCS) {
            addNode(dia, node, box, u[0], uc.get(u[0]), 270, y, 200, 70);
            y += 120;
        }
        String[] aNames = {"Driver", "Garage operator", "Pedestrain", "Other driver"};
        int[][] aPos = {{30, 120}, {30, 420}, {580, 160}, {580, 420}};
        for (int i = 0; i < aNames.length; i++) {
            IRPModelElement a = find(prj, aNames[i], "Actor");
            if (a == null) { log("  WARN  actor '" + aNames[i] + "' not found"); continue; }
            addNode(dia, node, box, aNames[i], a, aPos[i][0], aPos[i][1], 70, 110);
        }

        // associations actor - use case
        for (String[] a : ASSOC) {
            IRPModelElement actor = find(prj, a[0], "Actor");
            for (int i = 1; i < a.length; i++) {
                try {
                    IRPRelation rel = ((IRPClassifier) actor).addRelationTo(uc.get(a[i]), "", "Association", "1", "", "Association", "1", "");
                    edge(dia, rel, node, box, a[0], a[i]);
                    good("association " + a[0] + " - " + a[i]);
                } catch (Throwable t) { bad("association " + a[0] + " - " + a[i] + " (draw by hand)", t); }
            }
        }
        // include / extend arrows
        for (String[] d : UC_DEPS) {
            IRPDependency dep = deps.get(d[0] + ">" + d[1]);
            if (dep == null) continue;
            try { edge(dia, dep, node, box, d[0], d[1]); good("arrow " + d[2] + " " + d[0] + " -> " + d[1]); }
            catch (Throwable t) { bad("arrow " + d[2] + " " + d[0] + " -> " + d[1], t); }
        }
    }

    static String cap(String s) { return Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    static void addNode(IRPDiagram d, Map<String, IRPGraphNode> node, Map<String, int[]> box,
                        String key, IRPModelElement e, int x, int y, int w, int h) {
        try {
            node.put(key, d.addNewNodeForElement(e, x, y, w, h));
            box.put(key, new int[]{x, y, w, h});
        } catch (Throwable t) { bad("node " + key, t); }
    }

    static void edge(IRPDiagram d, IRPModelElement rel, Map<String, IRPGraphNode> node, Map<String, int[]> box,
                     String from, String to) {
        int[] a = box.get(from), b = box.get(to);
        d.addNewEdgeForElement(rel, node.get(from), a[0] + a[2] / 2, a[1] + a[3] / 2,
                node.get(to), b[0] + b[2] / 2, b[1] + b[3] / 2);
    }

    // ------------------------------------------------------------------ requirements
    // id, parent id or "", text, EARS type, rationale, priority, verification
    static String[][] REQS = {
        {"FUN-01", "", "The AVP system shall park the vehicle in a free space assigned by the garage.", "Ubiquitous", "Goal-level: the garage assigns the space, so the driver loses no search time.", "M", "D"},
        {"FUN-01.1", "FUN-01", "When the driver confirms hand-over at the drop-off zone, the AVP system shall start the parking mission within 5 s.", "Event", "Driver's time starts at hand-over.", "M", "T"},
        {"FUN-01.2", "FUN-01", "When the garage infrastructure assigns a space, the AVP system shall drive the vehicle to the assigned space.", "Event", "Garage assigns the space, so the driver loses no search time.", "M", "D"},
        {"FUN-01.3", "FUN-01", "When the vehicle has stopped in the assigned space, the AVP system shall hold the vehicle stationary until the next mission starts.", "Event", "Tight spacing leaves no room for rollaway.", "M", "T"},
        {"FUN-02", "", "The AVP system shall return the vehicle to the driver on request.", "Ubiquitous", "Goal-level: short wait for the driver at retrieval.", "M", "D"},
        {"FUN-02.1", "FUN-02", "When the driver requests retrieval, the AVP system shall start the retrieval mission within 5 s.", "Event", "Short wait for the driver.", "M", "T"},
        {"FUN-02.2", "FUN-02", "When the vehicle has stopped in the pick-up zone, the AVP system shall notify the driver within 2 s.", "Event", "Driver knows when to walk to the car.", "S", "T"},
        {"FUN-03", "", "The AVP system shall keep the driver informed about the mission.", "Ubiquitous", "Goal-level: trust and clear status (driver's concern).", "S", "D"},
        {"FUN-03.1", "FUN-03", "While a mission is active, the AVP system shall report the vehicle position to the driver's app every 1 s.", "State", "Trust and clear status (driver's concern).", "S", "T"},
        {"FUN-04.1", "", "While the vehicle is in the AVP zone, the AVP system shall report its position and state to the garage infrastructure every 1 s.", "State", "Operator supervision; garage needs positions to coordinate dense parking.", "M", "T"},
        {"PER-01", "", "The AVP system shall bring the vehicle to the assigned space within 5 min of mission start in 95% of parking missions.", "Ubiquitous", "Short hand-over-to-parked time.", "M", "T"},
        {"ODD-01", "", "The AVP system shall limit vehicle speed to 10 km/h.", "Ubiquitous", "Bounds the stopping distance and the test space.", "M", "T"},
        {"SAF-01", "", "If a pedestrian is detected in the vehicle's path, then the AVP system shall bring the vehicle to standstill before contact.", "Unwanted behaviour", "Goal-level, hazard H1: collision with a pedestrian in the AVP zone.", "M", "T"},
        {"SAF-01.1", "SAF-01", "The AVP system shall detect pedestrians of at least 1.0 m height up to 5 m ahead of the vehicle with a detection rate of at least 99%.", "Ubiquitous", "Needed to stop in time: 2.78 m/s x 0.5 s = 1.39 m reaction, 1.29 m braking, about 2.7 m total, so 5 m gives about 1.9x margin.", "M", "T"},
        {"SAF-01.2", "SAF-01", "When a pedestrian is detected in the vehicle's path, the AVP system shall brake with at least 3 m/s2 within 0.5 s.", "Event", "Response time and braking force for the stopping distance.", "M", "T"},
        {"SAF-02", "", "If the connection to the garage infrastructure is lost for more than 2 s, then the AVP system shall bring the vehicle to standstill.", "Unwanted behaviour", "Hazard H2: dense parking depends on garage coordination.", "M", "T"},
        {"SAF-03", "", "If the distance to an adjacent vehicle falls below 0.10 m during a manoeuvre, then the AVP system shall stop the vehicle.", "Unwanted behaviour", "Hazard H3: dense layout makes contact with parked cars likely.", "M", "T"}
    };
    static final String PLACEHOLDER_NOTE = " Numeric values (times, distances, rates) are placeholders to be agreed.";

    // use case -> requirements it refines
    static String[][] REFINE = {
        {"Park_Vehicle", "FUN-01", "PER-01"},
        {"Retrieve_Vehicle", "FUN-02"},
        {"Show_Mission_Status", "FUN-03"},
        {"Supervise_AVP_Zone", "FUN-04.1"},
        {"Stop_Safely", "SAF-01", "SAF-02", "SAF-03"}
    };

    static String rname(String id) { return id.replace('-', '_').replace('.', '_'); }

    static void requirements() {
        log("== Requirements");
        IRPPackage pkg = topPackage(REQ_PKG);
        if (pkg == null) { log("  Package " + REQ_PKG + " not found, skipping requirements"); return; }

        Map<String, IRPModelElement> req = new LinkedHashMap<String, IRPModelElement>();
        for (String[] r : REQS) {
            try {
                String nm = rname(r[0]);
                IRPModelElement e = find(pkg, nm, "Requirement");
                if (e == null) {
                    IRPModelElement parent = r[1].isEmpty() ? null : req.get(r[1]);
                    if (parent != null) {
                        try { e = parent.addNewAggr("Requirement", nm); }  // containment in the model
                        catch (Throwable t) { e = null; }
                    }
                    if (e == null) e = pkg.addNewAggr("Requirement", nm);
                }
                IRPRequirement q = (IRPRequirement) e;
                q.setRequirementID(r[0]);
                q.setSpecification(r[2]);
                e.setDescription("EARS type: " + r[3] + "\nRationale: " + r[4] + "\nPriority: " + r[5]
                        + " (M=Must, S=Should, C=Could)\nVerification: " + r[6] + " (T=test, A=analysis, I=inspection, D=demonstration)"
                        + (r[2].matches(".*\\d.*") ? "\n" + PLACEHOLDER_NOTE.trim() : ""));
                req.put(r[0], e);
                good("requirement " + r[0]);
            } catch (Throwable t) { bad("requirement " + r[0], t); }
        }

        // refine dependencies (use case -> requirement)
        IRPStereotype refine = stereo("refine", "Refine");
        if (refine == null) log("  WARN  no 'refine' stereotype found; dependencies left plain");
        Map<String, IRPDependency> refs = new LinkedHashMap<String, IRPDependency>();
        for (String[] rf : REFINE) {
            IRPModelElement ucE = find(prj, rf[0], "UseCase");
            for (int i = 1; i < rf.length; i++) {
                try {
                    IRPDependency dep = existingDep(ucE, req.get(rf[i]));
                    if (dep == null) dep = ucE.addDependencyTo(req.get(rf[i]));
                    if (refine != null) dep.setStereotype(refine);
                    refs.put(rf[0] + ">" + rf[i], dep);
                    good("refine " + rf[0] + " -> " + rf[i]);
                } catch (Throwable t) { bad("refine " + rf[0] + " -> " + rf[i], t); }
            }
        }

        // diagram
        IRPDiagram dia = (IRPDiagram) find(pkg, REQ_DIAGRAM, "ObjectModelDiagram");
        if (dia == null) {
            log("  WARN  diagram '" + REQ_DIAGRAM + "' not found in " + REQ_PKG
              + ". Create a Requirement Diagram there (right-click package > Add New > Diagrams) and set REQ_DIAGRAM, or draw by hand.");
            return;
        }
        Map<String, IRPGraphNode> node = new HashMap<String, IRPGraphNode>();
        Map<String, int[]> box = new HashMap<String, int[]>();

        // start from an empty diagram: remove every graphic (the model elements stay in the model)
        try {
            IRPCollection all = dia.getGraphicalElements();
            int n = all == null ? 0 : all.getCount();
            if (n > 0) {
                IRPCollection rm = app.createNewCollection();
                for (int i = 1; i <= n; i++) rm.addGraphicalItem((IRPGraphElement) all.getItem(i));
                dia.removeGraphElements(rm);
            }
            good("cleared " + n + " graphics from " + REQ_DIAGRAM);
        } catch (Throwable t) { bad("clear diagram (old nodes may overlap)", t); }

        // layout: use cases on top row, their requirements underneath, children below parents
        // id -> {column, row}; rows: 0 use cases, 1 parents/standalone, 2+ children
        String[][] pos = {
            {"Park_Vehicle", "0", "0"}, {"FUN-01", "0", "1"}, {"FUN-01.1", "0", "2"}, {"FUN-01.2", "0", "3"}, {"FUN-01.3", "0", "4"},
            {"PER-01", "1", "1"},
            {"Retrieve_Vehicle", "2", "0"}, {"FUN-02", "2", "1"}, {"FUN-02.1", "2", "2"}, {"FUN-02.2", "2", "3"},
            {"Show_Mission_Status", "3", "0"}, {"FUN-03", "3", "1"}, {"FUN-03.1", "3", "2"},
            {"Supervise_AVP_Zone", "4", "0"}, {"FUN-04.1", "4", "1"}, {"ODD-01", "4", "2"},
            {"Stop_Safely", "6", "0"}, {"SAF-01", "5", "1"}, {"SAF-01.1", "5", "2"}, {"SAF-01.2", "5", "3"},
            {"SAF-02", "6", "1"}, {"SAF-03", "7", "1"}
        };
        for (String[] p : pos) {
            int x = 20 + Integer.parseInt(p[1]) * 190, yy = 20 + Integer.parseInt(p[2]) * 140;
            boolean isUc = Integer.parseInt(p[2]) == 0;
            IRPModelElement e = isUc ? find(prj, p[0], "UseCase") : req.get(p[0]);
            if (e == null) { log("  WARN  no element for " + p[0]); continue; }
            addNode(dia, node, box, p[0], e, x, yy + (isUc ? 30 : 0), 170, isUc ? 50 : 120);
        }
        // containment arrows
        for (String[] r : REQS) if (!r[1].isEmpty()) {
            try {
                int[] a = box.get(r[1]), b = box.get(r[0]);
                dia.addNewEdgeByType("Containment Arrow", node.get(r[1]), a[0] + a[2] / 2, a[1] + a[3] / 2,
                        node.get(r[0]), b[0] + b[2] / 2, b[1] + b[3] / 2);
                good("containment " + r[1] + " > " + r[0]);
            } catch (Throwable t) { bad("containment " + r[1] + " > " + r[0], t); }
        }
        // refine arrows
        for (Map.Entry<String, IRPDependency> en : refs.entrySet()) {
            String[] ft = en.getKey().split(">");
            try { edge(dia, en.getValue(), node, box, ft[0], ft[1]); good("arrow refine " + en.getKey()); }
            catch (Throwable t) { bad("arrow refine " + en.getKey(), t); }
        }
    }

    static IRPDependency existingDep(IRPModelElement from, IRPModelElement to) {
        try {
            IRPCollection c = from.getDependencies();
            for (int i = 1; i <= c.getCount(); i++) {
                IRPModelElement d = (IRPModelElement) c.getItem(i);
                if (d instanceof IRPDependency) {
                    IRPModelElement t = ((IRPDependency) d).getDependsOn();
                    if (t != null && t.getGUID().equals(to.getGUID())) return (IRPDependency) d;
                }
            }
        } catch (Throwable t) { /* fall through: create a new one */ }
        return null;
    }

    static boolean hasChildren(String id) {
        for (String[] r : REQS) if (r[1].equals(id)) return true;
        return false;
    }

    // ------------------------------------------------------------------ context diagram
    static final String CTX_PKG = "Structure";
    static final String CTX_DIAGRAM = "AVP_System_Context";
    static final String AVP_BLOCK = "AVP_System";

    // actor in model, x, y
    static String[][] CTX = {
        // each actor faces one side of the block (AVP: x 330-630, y 250-590) so arrows run straight
        {"Cloud_Backend", "70", "270"},
        {"Driver", "70", "470"},
        {"Other_road_user", "800", "470"},
        {"Garage_infrastructure", "800", "270"},
        {"Environment", "445", "650"}
    };
    static final java.util.Set<String> VERTICAL = new java.util.HashSet<String>(java.util.Arrays.asList("Environment"));
    // actor | direction (in = actor -> AVP, out = AVP -> actor) | items
    static String[][] CTX_FLOWS = {
        {"Driver", "in", "park_request", "retrieve_request", "authentication"},
        {"Driver", "out", "status", "eta", "car_ready_notification"},
        {"Garage_infrastructure", "in", "assigned_spot", "garage_map", "barrier_state", "occupancy_sensor_data"},
        {"Garage_infrastructure", "out", "vehicle_position", "spot_status", "barrier_open_request"},
        {"Cloud_Backend", "in", "booking_command", "mission_command", "map_update", "user_account_check"},
        {"Cloud_Backend", "out", "vehicle_status", "event_log", "fault_report"},
        {"Other_road_user", "in", "presence_and_motion"},
        {"Other_road_user", "out", "light_indicator_signals", "yielding_behaviour"},
        {"Environment", "in", "road_surface", "layout", "visibility"}
    };

    static void context() {
        log("== Context diagram");
        IRPPackage pkg = topPackage(CTX_PKG);
        if (pkg == null) { log("  Package " + CTX_PKG + " not found"); return; }
        IRPModelElement avp = find(pkg, AVP_BLOCK, "Class");
        IRPDiagram dia = (IRPDiagram) find(pkg, CTX_DIAGRAM, "ObjectModelDiagram");
        if (avp == null || dia == null) { log("  Block " + AVP_BLOCK + " or diagram " + CTX_DIAGRAM + " not found"); return; }

        Map<String, IRPGraphNode> node = new HashMap<String, IRPGraphNode>();
        Map<String, int[]> box = new HashMap<String, int[]>();

        // start from an empty diagram (graphics only; model elements stay), then re-place everything
        try {
            IRPCollection all = dia.getGraphicalElements();
            int n = all == null ? 0 : all.getCount();
            if (n > 0) {
                IRPCollection rm = app.createNewCollection();
                for (int i = 1; i <= n; i++) rm.addGraphicalItem((IRPGraphElement) all.getItem(i));
                dia.removeGraphElements(rm);
            }
            good("cleared " + n + " graphics from " + CTX_DIAGRAM);
        } catch (Throwable t) { bad("clear diagram (old nodes may overlap)", t); }
        addNode(dia, node, box, AVP_BLOCK, avp, 330, 250, 300, 340);

        for (String[] a : CTX) {
            IRPModelElement act = find(prj, a[0], "Actor");
            if (act == null) { log("  WARN  actor '" + a[0] + "' not found"); continue; }
            addNode(dia, node, box, a[0], act, Integer.parseInt(a[1]), Integer.parseInt(a[2]), 70, 110);
        }

        for (String[] f : CTX_FLOWS) {
            String actor = f[0];
            boolean in = f[1].equals("in");
            String fname = in ? actor + "_to_AVP" : "AVP_to_" + actor;
            try {
                IRPModelElement act = find(prj, actor, "Actor");
                IRPFlow flow = (IRPFlow) find(pkg, fname, "Flow");
                boolean isNew = flow == null;
                if (isNew) flow = pkg.addFlows(fname);
                flow.setEnd1(in ? act : avp);
                flow.setEnd2(in ? avp : act);
                for (int i = 2; i < f.length; i++) {
                    IRPModelElement item = find(pkg, f[i], "ItemFlow");
                    if (item == null) item = pkg.addFlowItems(f[i]);
                    if (isNew) flow.addConveyed(item);   // on a rerun the items are already conveyed
                }
                // arrow: straight line facing the block; the "out" flow is offset so the two arrows do not overlap
                int off = in ? -25 : 25;
                String from = in ? actor : AVP_BLOCK, to = in ? AVP_BLOCK : actor;
                int[] a = box.get(from), b = box.get(to), act2 = box.get(actor);
                int ax, ay, bx, by;
                if (VERTICAL.contains(actor)) {
                    int x = act2[0] + act2[2] / 2 + off;
                    ax = x; bx = x; ay = a[1] + a[3] / 2; by = b[1] + b[3] / 2;
                } else {
                    int y = act2[1] + act2[3] / 2 + off;
                    ay = y; by = y; ax = a[0] + a[2] / 2; bx = b[0] + b[2] / 2;
                }
                dia.addNewEdgeForElement(flow, node.get(from), ax, ay, node.get(to), bx, by);
                good("flow " + fname + " (" + (f.length - 2) + " items)");
            } catch (Throwable t) { bad("flow " + fname, t); }
        }
    }

    // ------------------------------------------------------------------ export diagrams for the report
    static final String EXPORT_DIR = System.getProperty("exportDir", "C:\\Users\\rajop\\Documents\\AVP_project\\report\\img");

    static void export() {
        log("== Export diagrams to " + EXPORT_DIR);
        new java.io.File(EXPORT_DIR).mkdirs();
        String[][] items = {
            // package, diagram name, metaclass, output name
            {CTX_PKG, CTX_DIAGRAM, "ObjectModelDiagram", "context"},
            {UC_PKG, "AVP_Usecasediagram", "UseCaseDiagram", "usecases"},
            {REQ_PKG, REQ_DIAGRAM, "ObjectModelDiagram", "requirements"},
            {REQ_PKG, M3_DIAGRAM, "ObjectModelDiagram", "safety"},
            {"Verification", "AVP_ParkVehicle_Activity", "ActivityDiagram", "activity"}
        };
        for (String[] it : items) {
            try {
                IRPPackage p = topPackage(it[0]);
                IRPDiagram d;
                if (it[2].equals("ActivityDiagram")) {
                    IRPFlowchart f = ((IRPClassifier) find(prj, "Park_Vehicle", "UseCase")).getActivityDiagram();
                    d = f == null ? null : (IRPDiagram) f.getFlowchartDiagram();
                } else d = (IRPDiagram) find(p, it[1], it[2]);
                if (d == null) { bad("diagram " + it[1] + " not found", new RuntimeException("missing")); continue; }
                try { d.getPicture(EXPORT_DIR + "\\" + it[3] + ".emf"); good("vector export " + it[3] + ".emf"); }
                catch (Throwable t) { bad("vector export " + it[3], t); }
                String base = EXPORT_DIR + "\\" + it[3] + "_raw";
                IRPCollection files = d.getPictureAs(base, "BMP", 0, null);
                int n = files == null ? 0 : files.getCount();
                if (n == 0) { bad("export " + it[1], new RuntimeException("no files returned")); continue; }
                for (int i = 1; i <= n; i++) {
                    String f = String.valueOf(files.getItem(i));
                    java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(new java.io.File(f));
                    String out = EXPORT_DIR + "\\" + it[3] + (n > 1 ? "_" + i : "") + ".png";
                    javax.imageio.ImageIO.write(img, "png", new java.io.File(out));
                    good("exported " + it[1] + " -> " + out + " (" + img.getWidth() + "x" + img.getHeight() + ")");
                }
            } catch (Throwable t) { bad("export " + it[1], t); }
        }
    }

    // ------------------------------------------------------------------ Milestone 3: safety goals, FSRs, tests
    // id, text (spec), description (ASIL, hazard, rating)
    static String[][] SGS = {
        {"SG1", "Avoid collisions with persons during driverless driving.", "ASIL B. Safe state: standstill, hazard lights on. From H1: S2, E3, C3."},
        {"SG2", "Bring the vehicle to a stop when coordination with the garage is lost.", "ASIL A. Safe state: standstill, hazard lights on, operator notified. From H2: S1, E4, C2."},
        {"SG3", "Avoid unintended vehicle motion while a person is close to the vehicle.", "ASIL A. Safe state: vehicle stays at standstill. From H4: S2, E3, C2."},
        {"SG4", "Do not exceed the speed limit of 10 km/h.", "ASIL C. Safe state: standstill (brake to a stop). From H5: S3, E3, C3. The speed value is a placeholder."}
    };
    // id, parent SG, ASIL, text
    static String[][] FSRS = {
        {"FSR-1.1", "SG1", "B", "If a person is detected in the planned path within the stopping distance, then the AVP system shall brake to standstill before contact."},
        {"FSR-1.2", "SG1", "B", "If the perception function reports no valid detection (sensor fault or blinded sensor), then the AVP system shall bring the vehicle to standstill."},
        {"FSR-2.1", "SG2", "A", "If the connection to the garage infrastructure is lost for more than 2 s, then the AVP system shall bring the vehicle to standstill."},
        {"FSR-2.2", "SG2", "A", "While the vehicle has stopped because of a lost connection, the AVP system shall keep it stationary with the hazard lights on until the operator releases it."},
        {"FSR-3.1", "SG3", "A", "When a mission is about to start, the AVP system shall start moving only if no person is detected within 1 m of the vehicle."},
        {"FSR-3.2", "SG3", "A", "The AVP system shall accept a start command only from an authenticated user after the hand-over has been confirmed."},
        {"FSR-4.1", "SG4", "C", "If the measured speed exceeds 10 km/h for more than 0.2 s, then an independent speed monitor shall bring the vehicle to standstill."},
        {"FSR-4.2", "SG4", "C", "The AVP system shall limit the commanded speed to 10 km/h."}
    };
    // safety goal -> Milestone 2 requirement ids / use case names it relates to ("trace")
    static String[][] SG_TRACE = {
        {"SG1", "SAF-01", "Stop_Safely"}, {"SG2", "SAF-02", "Stop_Safely"}, {"SG3", "FUN-01.1", "Park_Vehicle"}, {"SG4", "ODD-01"}
    };
    // Milestone 2 node positions on the requirements diagram: id -> {x, y, w, h}
    static int[] m2box(String key) {
        String[][] pos = {
            {"Park_Vehicle", "0", "0"}, {"FUN-01.1", "0", "2"}, {"Stop_Safely", "6", "0"}, {"SAF-01", "5", "1"}, {"SAF-02", "6", "1"}, {"ODD-01", "4", "2"}
        };
        for (String[] p : pos) if (p[0].equals(key)) {
            int row = Integer.parseInt(p[2]);
            return new int[]{20 + Integer.parseInt(p[1]) * 190, 20 + row * 140 + (row == 0 ? 30 : 0), 170, row == 0 ? 50 : 120};
        }
        return null;
    }

    static boolean onDiagram(IRPDiagram d, IRPModelElement e) {
        try { IRPCollection c = d.getCorrespondingGraphicElements(e); return c != null && c.getCount() > 0; }
        catch (Throwable t) { return false; }
    }
    static IRPGraphNode existingNode(IRPDiagram d, IRPModelElement e) {
        try { IRPCollection c = d.getCorrespondingGraphicElements(e); return (IRPGraphNode) c.getItem(1); }
        catch (Throwable t) { return null; }
    }
    static IRPModelElement reqEl(IRPPackage pkg, String id) { return find(pkg, rname(id), "Requirement"); }

    static Map<String, IRPModelElement> safetyEls = new LinkedHashMap<String, IRPModelElement>();

    static void safety() {
        log("== Safety goals and functional safety requirements");
        IRPPackage pkg = topPackage(REQ_PKG);
        if (pkg == null) return;
        IRPStereotype derive = stereo("deriveReqt"), trace = stereo("trace");
        if (derive == null || trace == null) log("  WARN  deriveReqt or trace stereotype missing");

        for (String[] s : SGS) {
            try {
                IRPModelElement e = find(pkg, s[0], "Requirement");
                if (e == null) e = pkg.addNewAggr("Requirement", s[0]);
                ((IRPRequirement) e).setRequirementID(s[0]);
                ((IRPRequirement) e).setSpecification(s[1]);
                e.setDescription("Safety goal. " + s[2]);
                safetyEls.put(s[0], e);
                good("safety goal " + s[0]);
            } catch (Throwable t) { bad("safety goal " + s[0], t); }
        }
        Map<String, IRPDependency> derives = new LinkedHashMap<String, IRPDependency>();
        for (String[] f : FSRS) {
            try {
                String nm = rname(f[0]);
                IRPModelElement e = find(pkg, nm, "Requirement");
                if (e == null) e = pkg.addNewAggr("Requirement", nm);
                ((IRPRequirement) e).setRequirementID(f[0]);
                ((IRPRequirement) e).setSpecification(f[3]);
                e.setDescription("Functional safety requirement derived from " + f[1] + ". ASIL " + f[2] + " (inherited from the safety goal). Numeric values are placeholders.");
                safetyEls.put(f[0], e);
                good("FSR " + f[0]);
                IRPModelElement sg = safetyEls.get(f[1]);
                IRPDependency dep = existingDep(e, sg);
                if (dep == null) dep = e.addDependencyTo(sg);
                if (derive != null) dep.setStereotype(derive);
                derives.put(f[0], dep);
                good("deriveReqt " + f[0] + " -> " + f[1]);
            } catch (Throwable t) { bad("FSR " + f[0], t); }
        }
        // trace: safety goal -> Milestone 2 requirement or use case
        Map<String, IRPDependency> traces = new LinkedHashMap<String, IRPDependency>();
        for (String[] tr : SG_TRACE) {
            for (int i = 1; i < tr.length; i++) {
                try {
                    IRPModelElement target = tr[i].matches("[A-Z]{3}-.*") ? reqEl(pkg, tr[i]) : find(prj, tr[i], "UseCase");
                    IRPModelElement sg = safetyEls.get(tr[0]);
                    IRPDependency dep = existingDep(sg, target);
                    if (dep == null) dep = sg.addDependencyTo(target);
                    if (trace != null) dep.setStereotype(trace);
                    traces.put(tr[0] + ">" + tr[i], dep);
                    good("trace " + tr[0] + " -> " + tr[i]);
                } catch (Throwable t) { bad("trace " + tr[0] + " -> " + tr[i], t); }
            }
        }

        if (true) return; // diagram part moved to m3diagram()
        IRPDiagram dia = (IRPDiagram) find(pkg, REQ_DIAGRAM, "ObjectModelDiagram");
        if (dia == null) { log("  WARN  diagram " + REQ_DIAGRAM + " not found"); return; }
        if (onDiagram(dia, safetyEls.get("SG1"))) { log("  safety nodes already on the diagram, skipping diagram part"); return; }
        Map<String, IRPGraphNode> node = new HashMap<String, IRPGraphNode>();
        Map<String, int[]> box = new HashMap<String, int[]>();
        int band = 0;
        for (String[] s : SGS) {
            int y = 20 + band * 180;
            addNode(dia, node, box, s[0], safetyEls.get(s[0]), 1600, y, 170, 120);
            int j = 0;
            for (String[] f : FSRS) if (f[1].equals(s[0])) {
                addNode(dia, node, box, f[0], safetyEls.get(f[0]), 1830 + j * 190, y, 170, 120);
                j++;
            }
            band++;
        }
        for (Map.Entry<String, IRPDependency> en : derives.entrySet()) {
            String sg = null; for (String[] f : FSRS) if (f[0].equals(en.getKey())) sg = f[1];
            try { edge(dia, en.getValue(), node, box, en.getKey(), sg); good("arrow deriveReqt " + en.getKey()); }
            catch (Throwable t) { bad("arrow deriveReqt " + en.getKey(), t); }
        }
        for (Map.Entry<String, IRPDependency> en : traces.entrySet()) {
            String[] ft = en.getKey().split(">");
            try {
                IRPModelElement target = ft[1].matches("[A-Z]{3}-.*") ? reqEl(pkg, ft[1]) : find(prj, ft[1], "UseCase");
                IRPGraphNode tn = existingNode(dia, target);
                int[] tb = m2box(ft[1]);
                if (tn == null || tb == null) { log("  WARN  no M2 node for " + ft[1] + ", draw the trace arrow by hand"); continue; }
                int[] a = box.get(ft[0]);
                dia.addNewEdgeForElement(en.getValue(), node.get(ft[0]), a[0] + a[2] / 2, a[1] + a[3] / 2, tn, tb[0] + tb[2] / 2, tb[1] + tb[3] / 2);
                good("arrow trace " + en.getKey());
            } catch (Throwable t) { bad("arrow trace " + en.getKey(), t); }
        }
    }

    // test cases: id, verifies, preconditions, stimulus, expected, environment
    static String[][] TCS = {
        {"TC-UT-01", "FSR-4.2", "unit test", "Speed limiter function built alone; limit parameter 10 km/h.", "Feed commanded speeds of 0, 8, 10, 12 and 30 km/h into the function.", "Output equals the input up to 10 km/h; for 12 and 30 km/h the output is 10.0 km/h (tolerance 0.1 km/h). No output above 10.1 km/h.", "Unit test on the development PC (host build), run automatically in the build pipeline."},
        {"TC-IT-01", "FSR-2.1", "integration test", "Driving function, communication module and brake controller integrated; vehicle model drives at 10 km/h; garage heartbeat every 0.5 s.", "Stop the garage heartbeat at t = 0.", "Brake command after 2.0 s of silence; standstill within 3.5 s of the last heartbeat; hazard lights on; event logged; operator notified within 2 s.", "Software integration test with a simulated link (SiL); repeated with 100 ms and 1 s link delay."},
        {"TC-HIL-01", "FSR-1.2", "hardware-in-the-loop test", "Target ECU with sensor and brake interfaces on the HiL bench; simulated lane, vehicle at 10 km/h; camera signal valid.", "Inject a camera signal loss (frozen image) for 0.5 s.", "Perception flags the data as invalid within 0.2 s; vehicle at standstill within 1.5 s; fault stored in the log.", "HiL bench with fault injection: real ECU, simulated environment."},
        {"TC-SIM-01", "FSR-1.1", "scenario-based simulation", "Simulated garage lane, AVP at 10 km/h, dry floor, lighting 50 to 300 lux.", "A 1.2 m pedestrian steps out from behind a pillar at 6 m; vary pedestrian speed from 0.5 to 2.0 m/s and the lighting; 500 runs.", "No collision in 500 runs; minimum distance to the pedestrian at least 0.5 m in every run.", "Scenario-based simulation (SiL) with a parameter sweep; critical runs are repeated on HiL and on the test track."},
        {"TC-ACC-01", "FSR-3.1", "acceptance test on a test track", "Test track with garage mock-up, dry floor, 50 lux; vehicle at standstill in the drop-off zone; authenticated hand-over.", "Place a 1.2 m dummy 0.5 m beside the vehicle, then confirm the hand-over; after 10 s remove the dummy.", "Vehicle does not move while the dummy is there; the app shows 'path blocked' within 2 s; after removal the vehicle starts within 5 s (FUN-01.1).", "Acceptance test with the real vehicle on the test track, after SiL and HiL."}
    };

    static void tests() {
        log("== Test cases");
        IRPPackage vpkg = topPackage("Verification");
        IRPPackage rpkg = topPackage(REQ_PKG);
        if (vpkg == null || rpkg == null) return;
        IRPStereotype tcSt = stereo("testCase"), verify = stereo("verify");
        if (tcSt == null || verify == null) log("  WARN  testCase or verify stereotype missing");
        IRPClass suite;
        try {
            suite = (IRPClass) find(vpkg, "AVP_TestSuite", "Class");
            if (suite == null) suite = vpkg.addClass("AVP_TestSuite");
            good("test suite block AVP_TestSuite");
        } catch (Throwable t) { bad("test suite", t); return; }

        Map<String, IRPModelElement> tcEl = new LinkedHashMap<String, IRPModelElement>();
        for (String[] tc : TCS) {
            try {
                String nm = rname(tc[0]);
                IRPOperation op = (IRPOperation) find(suite, nm, "Operation");
                if (op == null) op = suite.addOperation(nm);
                if (tcSt != null) op.setStereotype(tcSt);
                op.setDescription("Test case " + tc[0] + " (" + tc[2] + "). Verifies " + tc[1] + ".\nPreconditions: " + tc[3] + "\nStimulus: " + tc[4] + "\nExpected result: " + tc[5] + "\nEnvironment and method: " + tc[6]);
                tcEl.put(tc[0], op);
                good("test case " + tc[0]);
                IRPModelElement req = reqEl(rpkg, tc[1]);
                IRPDependency dep = existingDep(op, req);
                if (dep == null) dep = op.addDependencyTo(req);
                if (verify != null) dep.setStereotype(verify);
                good("verify " + tc[0] + " -> " + tc[1]);
            } catch (Throwable t) { bad("test case " + tc[0], t); }
        }

        if (true) return; // diagram part moved to m3diagram()
        IRPDiagram dia = (IRPDiagram) find(rpkg, REQ_DIAGRAM, "ObjectModelDiagram");
        if (dia == null) return;
        if (tcEl.isEmpty() || onDiagram(dia, tcEl.values().iterator().next())) { log("  test nodes already on the diagram (or none), skipping diagram part"); return; }
        int[] ty = {20, 150, 290, 440, 600};
        // FSR boxes as placed by safety(): band per SG, column per FSR within the SG
        Map<String, int[]> fsrBox = new HashMap<String, int[]>();
        int band = 0;
        for (String[] s : SGS) {
            int j = 0;
            for (String[] f : FSRS) if (f[1].equals(s[0])) { fsrBox.put(f[0], new int[]{1830 + j * 190, 20 + band * 180, 170, 120}); j++; }
            band++;
        }
        int k = 0;
        for (String[] tc : TCS) {
            try {
                IRPModelElement op = tcEl.get(tc[0]);
                IRPGraphNode n = dia.addNewNodeForElement(op, 2250, ty[k], 200, 100);
                IRPModelElement req = reqEl(rpkg, tc[1]);
                IRPGraphNode rn = existingNode(dia, req);
                IRPDependency dep = existingDep(op, req);
                int[] b = fsrBox.get(tc[1]);
                if (rn != null && dep != null && b != null)
                    dia.addNewEdgeForElement(dep, n, 2350, ty[k] + 50, rn, b[0] + b[2] / 2, b[1] + b[3] / 2);
                good("diagram: " + tc[0] + " and its verify arrow");
            } catch (Throwable t) { bad("diagram " + tc[0], t); }
            k++;
        }
    }

    // ------------------------------------------------------------------ Milestone 3 requirement diagram (separate diagram)
    static final String M3_DIAGRAM = "AVP_Safety_Requirements";

    static void removeGraphics(IRPDiagram d, IRPModelElement e) {
        try {
            IRPCollection c = d.getCorrespondingGraphicElements(e);
            if (c == null || c.getCount() == 0) return;
            IRPCollection rm = app.createNewCollection();
            for (int i = 1; i <= c.getCount(); i++) rm.addGraphicalItem((IRPGraphElement) c.getItem(i));
            d.removeGraphElements(rm);
        } catch (Throwable t) { /* nothing to remove */ }
    }

    static void m3diagram() {
        log("== Milestone 3 requirement diagram");
        IRPPackage pkg = topPackage(REQ_PKG), vpkg = topPackage("Verification");
        IRPModelElement suite = find(vpkg, "AVP_TestSuite", "Class");
        IRPDiagram m2 = (IRPDiagram) find(pkg, REQ_DIAGRAM, "ObjectModelDiagram");

        // 1. take the safety boxes off the Milestone 2 diagram again (model elements stay)
        List<IRPModelElement> mine = new ArrayList<IRPModelElement>();
        for (String[] s : SGS) mine.add(find(pkg, s[0], "Requirement"));
        for (String[] f : FSRS) mine.add(find(pkg, rname(f[0]), "Requirement"));
        for (String[] tc : TCS) mine.add(find(suite, rname(tc[0]), "Operation"));
        if (m2 != null) { for (IRPModelElement e : mine) if (e != null) removeGraphics(m2, e); good("safety boxes removed from " + REQ_DIAGRAM); }

        // 2. create or reuse the new diagram, then start it empty
        IRPDiagram dia;
        try {
            dia = (IRPDiagram) find(pkg, M3_DIAGRAM, "ObjectModelDiagram");
            if (dia == null) {
                dia = pkg.addObjectModelDiagram(M3_DIAGRAM);
                IRPStereotype st = stereo("Requirements Diagram");
                if (st != null) dia.setStereotype(st); else log("  WARN  no 'Requirements Diagram' stereotype");
            }
            IRPCollection all = dia.getGraphicalElements();
            int n = all == null ? 0 : all.getCount();
            if (n > 0) {
                IRPCollection rm = app.createNewCollection();
                for (int i = 1; i <= n; i++) rm.addGraphicalItem((IRPGraphElement) all.getItem(i));
                dia.removeGraphElements(rm);
            }
            good("diagram " + M3_DIAGRAM + " ready");
        } catch (Throwable t) { bad("create diagram", t); return; }

        Map<String, IRPGraphNode> node = new HashMap<String, IRPGraphNode>();
        Map<String, int[]> box = new HashMap<String, int[]>();
        // Milestone 2 elements that the safety goals relate to (top row)
        Object[][] targets = {
            {"SAF-01", 20}, {"Stop_Safely", 300}, {"SAF-02", 500}, {"Park_Vehicle", 780}, {"FUN-01.1", 960}, {"ODD-01", 1255}
        };
        for (Object[] t : targets) {
            String key = (String) t[0];
            boolean isReq = key.matches("[A-Z]{3}-.*");
            IRPModelElement e = isReq ? reqEl(pkg, key) : find(prj, key, "UseCase");
            if (e != null) addNode(dia, node, box, key, e, (Integer) t[1], 20, 170, isReq ? 120 : 50);
        }
        int[] fsrCol = new int[FSRS.length];
        int k = 0;
        for (String[] s : SGS) {
            addNode(dia, node, box, s[0], find(pkg, s[0], "Requirement"), 115 + k * 380, 220, 170, 120);
            k++;
        }
        for (int i = 0; i < FSRS.length; i++)
            addNode(dia, node, box, FSRS[i][0], find(pkg, rname(FSRS[i][0]), "Requirement"), 20 + i * 190, 400, 170, 120);
        for (String[] tc : TCS) {
            int[] fb = box.get(tc[1]);
            addNode(dia, node, box, tc[0], find(suite, rname(tc[0]), "Operation"), fb[0], 590, 170, 90);
        }

        // arrows: deriveReqt FSR->SG, trace SG->M2, verify TC->FSR
        for (String[] f : FSRS) {
            try {
                IRPDependency d = existingDep(find(pkg, rname(f[0]), "Requirement"), find(pkg, f[1], "Requirement"));
                edge(dia, d, node, box, f[0], f[1]); good("arrow deriveReqt " + f[0] + " -> " + f[1]);
            } catch (Throwable t) { bad("arrow deriveReqt " + f[0], t); }
        }
        for (String[] tr : SG_TRACE) {
            for (int i = 1; i < tr.length; i++) {
                try {
                    boolean isReq = tr[i].matches("[A-Z]{3}-.*");
                    IRPModelElement target = isReq ? reqEl(pkg, tr[i]) : find(prj, tr[i], "UseCase");
                    IRPDependency d = existingDep(find(pkg, tr[0], "Requirement"), target);
                    edge(dia, d, node, box, tr[0], tr[i]); good("arrow trace " + tr[0] + " -> " + tr[i]);
                } catch (Throwable t) { bad("arrow trace " + tr[0] + " -> " + tr[i], t); }
            }
        }
        for (String[] tc : TCS) {
            try {
                IRPDependency d = existingDep(find(suite, rname(tc[0]), "Operation"), reqEl(pkg, tc[1]));
                edge(dia, d, node, box, tc[0], tc[1]); good("arrow verify " + tc[0] + " -> " + tc[1]);
            } catch (Throwable t) { bad("arrow verify " + tc[0], t); }
        }
    }

    // ------------------------------------------------------------------ Milestone 3 activity diagram: Park vehicle
    static boolean FORCE = false;
    static final String ACT_MARK = "[build tag m4]";
    static String ident(String s) {
        String r = s.replaceAll("[^A-Za-z0-9]+", "_").replaceAll("^_+|_+$", "");
        return r.length() > 60 ? r.substring(0, 60) : r;
    }
    static IRPFlowchart actFc;
    static IRPState actRoot;
    static Map<String, IRPStateVertex> actV = new LinkedHashMap<String, IRPStateVertex>();
    static Map<String, IRPGraphNode> actN = new HashMap<String, IRPGraphNode>();
    static Map<String, int[]> actB = new HashMap<String, int[]>();

    static void actAction(String key, String text, int x, int y) {
        try {
            IRPState s = actRoot.addState(ident(text));
            try { s.setEntryAction(text); } catch (Throwable t0) { bad("action text " + key, t0); }
            actV.put(key, s);
            actN.put(key, actFc.addNewNodeForElement(s, x, y, 190, 55));
            actB.put(key, new int[]{x, y, 190, 55});
            good("action " + key);
        } catch (Throwable t) { bad("action " + key, t); }
    }
    static void actCond(String key, int x, int y) {
        try {
            IRPConnector c = actRoot.addConnector("Condition");
            try { c.setName(key.toLowerCase()); } catch (Throwable tn) { }
            actV.put(key, c);
            actN.put(key, actFc.addNewNodeForElement(c, x, y, 35, 35));
            actB.put(key, new int[]{x, y, 35, 35});
            good("decision/merge " + key);
        } catch (Throwable t) { bad("decision/merge " + key, t); }
    }
    static void actFinal(String key, int x, int y) {
        try {
            IRPState f = actRoot.addActivityFinal();
            actV.put(key, f);
            actN.put(key, actFc.addNewNodeForElement(f, x, y, 30, 30));
            actB.put(key, new int[]{x, y, 30, 30});
            good("final " + key);
        } catch (Throwable t) { bad("final " + key, t); }
    }
    static void actFlow(String from, String to, String guard) {
        try {
            IRPTransition tr = actV.get(from).addTransition(actV.get(to));
            if (guard != null) tr.setItsGuard(guard);
            int[] a = actB.get(from), b = actB.get(to);
            actFc.addNewEdgeForElement(tr, actN.get(from), a[0] + a[2] / 2, a[1] + a[3] / 2, actN.get(to), b[0] + b[2] / 2, b[1] + b[3] / 2);
            good("flow " + from + " -> " + to + (guard == null ? "" : " [" + guard + "]"));
        } catch (Throwable t) { bad("flow " + from + " -> " + to, t); }
    }

    static void actConn(String key, String type, int x, int y, int w, int h) {
        try {
            IRPConnector c = actRoot.addConnector(type);
            try { c.setName(key.toLowerCase()); } catch (Throwable tn) { }
            actV.put(key, c);
            actN.put(key, actFc.addNewNodeForElement(c, x, y, w, h));
            actB.put(key, new int[]{x, y, w, h});
            good(type + " " + key);
        } catch (Throwable t) { bad(type + " " + key, t); }
    }
    static void actObject(String key, String name, int x, int y) {
        try {
            IRPObjectNode o = actFc.addObjectNode(ident(name), actRoot);
            actV.put(key, o);
            actN.put(key, actFc.addNewNodeForElement(o, x, y, 110, 45));
            actB.put(key, new int[]{x, y, 110, 45});
            good("object node " + key);
        } catch (Throwable t) { bad("object node " + key, t); }
    }
    static IRPState actRegion;
    static void actInRegion(String key, String text, int x, int y) {
        try {
            IRPState s = (actRegion != null ? actRegion : actRoot).addState(ident(text));
            try { s.setEntryAction(text); } catch (Throwable t0) { }
            actV.put(key, s);
            actN.put(key, actFc.addNewNodeForElement(s, x, y, 190, 55));
            actB.put(key, new int[]{x, y, 190, 55});
            good("action in region " + key);
        } catch (Throwable t) { bad("action in region " + key, t); }
    }

    static void activity() {
        log("== Activity diagram: Park vehicle (refined)");
        IRPModelElement uc = find(prj, "Park_Vehicle", "UseCase");
        if (uc == null) { log("  use case Park_Vehicle not found"); return; }
        IRPClassifier cl = (IRPClassifier) uc;
        try {
            IRPFlowchart old = cl.getActivityDiagram();
            if (old != null) {
                String d = old.getDescription();
                if (FORCE || (d != null && d.contains(ACT_MARK))) { old.deleteFromProject(); good("removed the earlier script-made activity diagram"); }
                else { log("  Park_Vehicle already has an activity diagram that this script did not make; not touching it"); return; }
            }
            actFc = cl.addActivityDiagram();
            actFc.setDescription("Activity diagram for Park vehicle, refined. " + ACT_MARK);
            good("activity diagram created on Park_Vehicle");
        } catch (Throwable t) { bad("create activity diagram", t); return; }
        actRoot = actFc.getRootState();
        actV.clear(); actN.clear(); actB.clear(); actRegion = null;

        // five partitions (lane graphics cannot be drawn through the API; every action text starts with its partition)
        String[][] lanes = {{"Driver", "Driver"}, {"App", null}, {"Cloud", "Cloud_Backend"}, {"Infrastructure", "Garage_infrastructure"}, {"Vehicle", "AVP_System"}};
        for (String[] l : lanes) {
            try {
                IRPSwimlane sl = actFc.addSwimlane(ident(l[0]));
                if (l[1] != null) {
                    IRPModelElement rep = find(prj, l[1], l[1].equals("AVP_System") ? "Class" : "Actor");
                    if (rep != null) sl.setRepresents(rep);
                }
                good("partition " + l[0]);
            } catch (Throwable t) { bad("partition " + l[0], t); }
        }

        // columns: Driver 40, App 260, Cloud 480, Infrastructure 700, Vehicle 920 (+ MRM column 1250)
        actAction("D1", "Driver: confirm hand-over in the app", 40, 40);
        actAction("AP1", "App: send start request", 260, 40);
        actAction("C1", "Cloud: authenticate request, create mission", 480, 40);
        actConn("Q1", "Condition", 560, 125, 35, 35);
        actAction("C0", "Cloud: reject request", 700, 115);
        actFinal("Frej", 780, 195);
        actAction("V1", "Vehicle: check that nobody is within 1 m", 920, 120);
        actConn("Q2", "Condition", 1000, 205, 35, 35);
        actAction("V0", "Vehicle: do not start, notify driver", 1250, 195);
        actFinal("Fblk", 1330, 275);
        actConn("FK", "Fork", 1000, 290, 120, 12);
        actAction("G1", "Infrastructure: assign free space, compute route", 700, 330);
        actObject("O1", "Route", 760, 420);
        actObject("O2", "SlotId", 900, 420);
        actAction("C2", "Cloud: open status stream to the app", 480, 330);
        actConn("JN", "Join", 1000, 520, 120, 12);
        actRegion = null;
        try {
            actRegion = actRoot.addState("MRM_InterruptibleRegion");
            String[] types = {"InterruptibleRegion", "InterruptibleActivityRegion", "ActivityRegion", "Region"};
            String ok = null;
            for (String ty : types) { try { actRegion.setStateType(ty); ok = ty; break; } catch (Throwable te) { } }
            log("  region state type accepted: " + (ok == null ? "none (plain composite state)" : ok));
            actV.put("REG", actRegion);
            actN.put("REG", actFc.addNewNodeForElement(actRegion, 880, 560, 440, 270));
            actB.put("REG", new int[]{880, 560, 440, 270});
            good("interruptible region node");
        } catch (Throwable t) { bad("interruptible region", t); actRegion = null; }
        actInRegion("V2", "Vehicle: drive route, report position every 1 s", 920, 620);
        actInRegion("V4", "Vehicle: park within 0.10 m, hold the vehicle", 920, 730);
        actRegion = null;
        actAction("M1", "Vehicle: MRM, brake to standstill, hazard lights on", 1400, 620);
        actAction("M2", "Cloud: notify operator and driver", 1400, 730);
        actFinal("Fmrm", 1480, 830);
        actAction("G2", "Infrastructure: mark space as occupied", 700, 880);
        actAction("AP5", "App: show vehicle parked", 260, 880);
        actFinal("Fok", 340, 960);

        try { ((IRPState) actV.get("D1")).createDefaultTransition(actRoot); good("initial flow to D1"); }
        catch (Throwable t) { bad("initial flow", t); }

        actFlow("D1", "AP1", null);
        actFlow("AP1", "C1", null);
        actFlow("C1", "Q1", null);
        actFlow("Q1", "C0", "not authenticated");
        actFlow("C0", "Frej", null);
        actFlow("Q1", "V1", "authenticated");
        actFlow("V1", "Q2", null);
        actFlow("Q2", "V0", "person within 1 m");
        actFlow("V0", "Fblk", null);
        actFlow("Q2", "FK", "area free");
        actFlow("FK", "G1", null);
        actFlow("FK", "C2", null);
        actFlow("G1", "O1", "object flow");
        actFlow("G1", "O2", "object flow");
        actFlow("O1", "V2", "route");
        actFlow("O2", "V2", "slot ID");
        actFlow("C2", "JN", null);
        actFlow("JN", "V2", null);
        actFlow("V2", "V4", null);
        actFlow("V4", "G2", null);
        actFlow("G2", "AP5", null);
        actFlow("AP5", "Fok", null);
        // interrupting edge from the region to the MRM
        actFlow("REG", "M1", "MRM trigger (interrupt)");
        actFlow("M1", "M2", null);
        actFlow("M2", "Fmrm", null);
    }

    static void lanetest() {
        log("== Lane graphics test on the existing activity diagram");
        try {
            IRPFlowchart fc = ((IRPClassifier) find(prj, "Park_Vehicle", "UseCase")).getActivityDiagram();
            IRPDiagram d = (IRPDiagram) fc.getFlowchartDiagram();
            IRPCollection sls = fc.getSwimlanes();
            log("  swimlane elements: " + (sls == null ? 0 : sls.getCount()));
            String[] types = {"Swimlane", "PartitionLine", "SwimlaneFrame", "Swimlane Frame", "Partition"};
            for (String ty : types) {
                try { IRPGraphNode n = d.addNewNodeByType(ty, 420, 20, 10, 1000); good("diagram.addNewNodeByType " + ty + " -> " + (n == null ? "null" : "node")); }
                catch (Throwable t) { bad("diagram.addNewNodeByType " + ty, t); }
            }
            for (int i = 1; sls != null && i <= sls.getCount(); i++) {
                IRPModelElement sl = (IRPModelElement) sls.getItem(i);
                try { IRPGraphNode n = d.addNewNodeForElement(sl, 20 + (i - 1) * 400, 20, 400, 1000); good("diagram.addNewNodeForElement lane " + sl.getName()); }
                catch (Throwable t) { bad("diagram.addNewNodeForElement lane " + sl.getName(), t); }
            }
            IRPCollection g = d.getGraphicalElements();
            log("  graphics now on diagram: " + (g == null ? 0 : g.getCount()));
        } catch (Throwable t) { bad("lane test", t); }
    }

    // ------------------------------------------------------------------ Milestone 4: mission state machine
    static final String SM_MARK = "[build tag m4]";
    static IRPStatechart smSc;
    static IRPPackage smPkg;
    static Map<String, IRPState> smS = new LinkedHashMap<String, IRPState>();
    static Map<String, IRPGraphNode> smN = new HashMap<String, IRPGraphNode>();
    static Map<String, int[]> smB = new HashMap<String, int[]>();
    static Map<String, IRPEvent> smE = new HashMap<String, IRPEvent>();

    static IRPEvent smEvent(String name) {
        IRPEvent e = smE.get(name);
        if (e != null) return e;
        try {
            IRPModelElement f = find(smPkg, name, "Event");
            e = f != null ? (IRPEvent) f : smPkg.addEvent(name);
            smE.put(name, e);
        } catch (Throwable t) { bad("event " + name, t); }
        return e;
    }
    static void smState(String key, String parentKey, String name, String entry, int x, int y, int w, int h) {
        try {
            IRPState parent = parentKey == null ? smSc.getRootState() : smS.get(parentKey);
            IRPState s = parent.addState(name);
            if (entry != null) s.setEntryAction(entry);
            smS.put(key, s);
            smN.put(key, smSc.addNewNodeForElement(s, x, y, w, h));
            smB.put(key, new int[]{x, y, w, h});
            good("state " + key);
        } catch (Throwable t) { bad("state " + key, t); }
    }
    static void smDefault(String key, String parentKey) {
        try {
            IRPState parent = parentKey == null ? smSc.getRootState() : smS.get(parentKey);
            smS.get(key).createDefaultTransition(parent);
            good("initial -> " + key);
        } catch (Throwable t) { bad("initial -> " + key, t); }
    }
    static void smTrans(String from, String to, String event, String guard, String action, int[] fromPt, int[] toPt) {
        try {
            IRPTransition tr = smS.get(from).addTransition(smS.get(to));
            if (event != null) { smEvent(event); tr.setItsTrigger(event); }
            if (guard != null) tr.setItsGuard(guard);
            if (action != null) tr.setItsAction(action);
            int[] a = smB.get(from), b = smB.get(to);
            int ax = fromPt != null ? fromPt[0] : a[0] + a[2] / 2, ay = fromPt != null ? fromPt[1] : a[1] + a[3] / 2;
            int bx = toPt != null ? toPt[0] : b[0] + b[2] / 2, by = toPt != null ? toPt[1] : b[1] + b[3] / 2;
            smSc.addNewEdgeForElement(tr, smN.get(from), ax, ay, smN.get(to), bx, by);
            good("transition " + from + " -> " + to + (event == null ? "" : " " + event));
        } catch (Throwable t) { bad("transition " + from + " -> " + to, t); }
    }

    static void statemachine() {
        log("== Mission state machine");
        smPkg = topPackage("Structure");
        IRPClass cls = (IRPClass) find(smPkg, "AVP_System", "Class");
        if (cls == null) { log("  AVP_System not found"); return; }
        try {
            IRPStatechart old = cls.getStatechart();
            if (old != null) {
                String d = old.getDescription();
                if (FORCE || (d != null && d.contains(SM_MARK))) { old.deleteFromProject(); good("removed the earlier script-made statechart"); }
                else { log("  AVP_System already has a statechart that this script did not make; not touching it"); return; }
            }
            smSc = cls.addStatechart();
            smSc.setDescription("Mission state machine. " + SM_MARK);
            good("statechart created on AVP_System");
        } catch (Throwable t) { bad("create statechart", t); return; }

        // states: layout in diagram pixels
        smState("Idle", null, "Idle", "hazardLights(off)", 30, 330, 130, 70);
        smState("MissionActive", null, "MissionActive", null, 210, 40, 1480, 700);
        smState("HandOver", "MissionActive", "HandOver", null, 230, 90, 300, 330);
        smState("Authenticating", "HandOver", "Authenticating", "authenticateStartCommand()", 250, 140, 250, 70);
        smState("CheckingSurroundings", "HandOver", "CheckingSurroundings", "checkAreaWithin1m()", 250, 260, 250, 70);
        smState("Parking", "MissionActive", "Parking", null, 700, 90, 480, 330);
        smState("AwaitingRoute", "Parking", "AwaitingRoute", "requestRoute()", 720, 140, 200, 70);
        smState("DrivingToSpace", "Parking", "DrivingToSpace", "driveRoute(); reportPosition(1 s)", 720, 280, 200, 70);
        smState("Docking", "Parking", "Docking", "parkWithin0.10m()", 950, 200, 200, 70);
        smState("Parked", "MissionActive", "Parked", "holdStationary(); reportStatus()", 700, 470, 200, 70);
        smState("Retrieval", "MissionActive", "Retrieval", null, 1230, 90, 440, 330);
        smState("Planning", "Retrieval", "Planning", "requestRoute()", 1250, 140, 190, 70);
        smState("DrivingToPickup", "Retrieval", "DrivingToPickup", "driveRoute(); reportPosition(1 s)", 1250, 280, 190, 70);
        smState("WaitingForZone", "Retrieval", "WaitingForZone", "holdStationary()", 1460, 200, 190, 70);
        smState("HandBack", "MissionActive", "HandBack", "notifyDriver(carReady)", 1230, 470, 200, 70);
        smState("MRM", null, "MRM", null, 210, 790, 1480, 230);
        smState("Braking", "MRM", "Braking", "brakeToStandstill(); hazardLights(on)", 240, 850, 330, 80);
        smState("MinimalRiskCondition", "MRM", "MinimalRiskCondition", "holdStationary(); notifyOperatorAndDriver()", 700, 850, 420, 80);

        // initial states
        smDefault("Idle", null);
        smDefault("Authenticating", "HandOver");
        smDefault("AwaitingRoute", "Parking");
        smDefault("Planning", "Retrieval");
        smDefault("Braking", "MRM");

        // mission flow (arrow end points are spread out so the labels do not overlap)
        smTrans("Idle", "HandOver", "evHandOverConfirmed", null, null, new int[]{160, 340}, new int[]{230, 200});
        smTrans("Authenticating", "CheckingSurroundings", "evAuthOk", null, null, null, null);
        smTrans("HandOver", "Idle", "evAuthFailed", null, "notifyDriver(rejected)", new int[]{230, 300}, new int[]{160, 365});
        smTrans("CheckingSurroundings", "Parking", "evAreaChecked", "areaFree", null, new int[]{500, 295}, new int[]{700, 295});
        smTrans("CheckingSurroundings", "Idle", "evAreaChecked", "!areaFree", "notifyDriver(blocked)", new int[]{250, 320}, new int[]{160, 390});
        smTrans("AwaitingRoute", "DrivingToSpace", "evRouteAssigned", null, null, null, null);
        smTrans("DrivingToSpace", "Docking", "evSpaceReached", null, null, null, null);
        smTrans("Docking", "Parked", "evDocked", "lateralError <= 0.10 m", "markSpaceOccupied()", null, null);
        smTrans("Parked", "Retrieval", "evRetrieveCommand", null, null, new int[]{900, 500}, new int[]{1230, 400});
        smTrans("Planning", "DrivingToPickup", "evRouteAssigned", null, null, null, null);
        smTrans("DrivingToPickup", "WaitingForZone", "evZoneOccupied", null, null, null, null);
        smTrans("WaitingForZone", "DrivingToPickup", "evZoneFree", null, null, null, null);
        smTrans("DrivingToPickup", "HandBack", "evPickupReached", "zoneFree", null, null, null);
        smTrans("HandBack", "Idle", "evDriverCollected", null, null, null, null);

        // minimal risk manoeuvre: triggers from the HARA, taken from the composite MissionActive (so from every state of the mission)
        smTrans("MissionActive", "MRM", "evPersonDetected", "d_person <= d_stop", null, new int[]{300, 740}, new int[]{300, 800});
        smTrans("MissionActive", "MRM", "evLinkTimeout", "silence > 2 s", null, new int[]{590, 740}, new int[]{590, 800});
        smTrans("MissionActive", "MRM", "evSpeedExceeded", "v > 10 km/h for 0.2 s", null, new int[]{880, 740}, new int[]{880, 800});
        smTrans("MissionActive", "MRM", "evPerceptionFault", null, null, new int[]{1220, 740}, new int[]{1220, 800});
        smTrans("MissionActive", "MRM", "evLeftODD", "locError > 0.20 m", null, new int[]{1470, 740}, new int[]{1470, 800});
        smTrans("Braking", "MinimalRiskCondition", "evStandstill", "speed == 0", null, null, null);
        smTrans("MRM", "Idle", "evOperatorRelease", "operatorAuthorised", "missionAborted()", new int[]{230, 900}, null);
    }

    // ------------------------------------------------------------------ Milestone 4: Retrieve vehicle sequence diagram
    static IRPOperation seqOp(IRPClass cls, String name) {
        IRPModelElement f = find(cls, name, "Operation");
        return f != null ? (IRPOperation) f : cls.addOperation(name);
    }

    static void sequence() {
        log("== Sequence diagram: Retrieve vehicle");
        IRPPackage bpkg = topPackage("Behavior");
        IRPPackage spkg = topPackage("Structure");
        if (bpkg == null || spkg == null) return;
        IRPClass vehicle = (IRPClass) find(spkg, "AVP_System", "Class");
        smPkg = spkg;
        IRPStereotype block = stereo("Block");
        IRPClass app, cloud, garage;
        try {
            String[] names = {"App", "Cloud", "GarageInfrastructure"};
            IRPClass[] cs = new IRPClass[3];
            for (int i = 0; i < 3; i++) {
                IRPModelElement f = find(bpkg, names[i], "Class");
                cs[i] = f != null ? (IRPClass) f : bpkg.addClass(names[i]);
                if (block != null) try { cs[i].setStereotype(block); } catch (Throwable t0) { }
            }
            app = cs[0]; cloud = cs[1]; garage = cs[2];
            good("blocks App, Cloud, GarageInfrastructure");
        } catch (Throwable t) { bad("lifeline blocks", t); return; }

        IRPSequenceDiagram sd;
        try {
            IRPModelElement old = find(bpkg, SEQ_NAME, "SequenceDiagram");
            if (old != null) { if (FORCE) { old.deleteFromProject(); good("removed the earlier sequence diagram"); } else { log("  sequence diagram exists; use force to rebuild"); return; } }
            sd = bpkg.addSequenceDiagram(SEQ_NAME);
            good("sequence diagram created");
        } catch (Throwable t) { bad("create sequence diagram", t); return; }
        IRPCollaboration c = sd.getLogicalCollaboration();

        IRPClassifierRole lApp, lCloud, lVeh, lGar;
        try {
            lApp = c.addClassifierRole("app", app);
            lCloud = c.addClassifierRole("cloud", cloud);
            lVeh = c.addClassifierRole("vehicle", vehicle);
            lGar = c.addClassifierRole("garageInfrastructure", garage);
            good("lifelines app, cloud, vehicle, garageInfrastructure");
        } catch (Throwable t) { bad("lifelines", t); return; }

        IRPMessage m1 = null, m3 = null;
        try {
            m1 = c.addMessage(seqOp(cloud, "retrieveRequest"), "vehicleId", lApp, lCloud);
            c.addMessage(smEvent("evRetrieveCommand"), "pickupZone", lCloud, lVeh);
            m3 = c.addMessage(seqOp(garage, "requestRoute"), "pickupZone", lVeh, lGar);
            c.addMessage(smEvent("evRouteAssigned"), "route, slotId", lGar, lVeh);
            good("request and route messages");
        } catch (Throwable t) { bad("request and route messages", t); }

        // duration constraint: FUN-02.1, mission starts within 5 s of the request
        try { c.addDurationConstraint("{<= 5 s}", m1, m3); good("duration constraint {<= 5 s}"); }
        catch (Throwable t) { bad("duration constraint", t); }

        // loop: status updates
        try {
            c.addMessage(seqOp(cloud, "missionStatus"), "position, state", lVeh, lCloud);
            c.addMessage(seqOp(app, "statusUpdate"), "position, state", lCloud, lApp);
            good("status update messages");
        } catch (Throwable t) { bad("status messages", t); }

        // alt: pickup zone free or occupied
        try {
            c.addMessage(smEvent("evZoneFree"), "", lGar, lVeh);
            c.addMessage(smEvent("evZoneOccupied"), "", lGar, lVeh);
            c.addMessage(seqOp(cloud, "missionStatus"), "waitingForZone", lVeh, lCloud);
            c.addMessage(smEvent("evZoneFree"), "", lGar, lVeh);
            good("zone free / occupied messages");
        } catch (Throwable t) { bad("zone messages", t); }

        try {
            c.addMessage(seqOp(cloud, "carReady"), "pickupZone", lVeh, lCloud);
            c.addMessage(seqOp(app, "carReadyNotification"), "", lCloud, lApp);
            good("car ready messages");
        } catch (Throwable t) { bad("car ready messages", t); }

        // combined fragments
        try {
            IRPInteractionOperator loop = c.addInteractionOperator();
            loop.setInteractionType("loop");
            good("loop operator created, type " + loop.getInteractionType());
            IRPInteractionOperator alt = c.addInteractionOperator();
            alt.setInteractionType("alt");
            good("alt operator created, type " + alt.getInteractionType() + ", operands " + alt.getInteractionOperands().getCount());
        } catch (Throwable t) { bad("combined fragments", t); }
        IRPCollection ms = c.getMessages();
        log("  messages in the diagram: " + (ms == null ? 0 : ms.getCount()));

        // ---- graphics: lifelines, then one arrow per message in creation order
        IRPClassifierRole[] roles = {lApp, lCloud, lVeh, lGar};
        List<String> roleNames = Arrays.asList("app", "cloud", "vehicle", "garageInfrastructure");
        int[] lx = {80, 380, 680, 980};
        Map<String, IRPGraphNode> ln = new HashMap<String, IRPGraphNode>();
        for (int i = 0; i < roles.length; i++) {
            try { ln.put(roles[i].getName(), sd.addNewNodeForElement(roles[i], lx[i], 30, 140, 900)); good("lifeline graphic " + roles[i].getName()); }
            catch (Throwable t) { bad("lifeline graphic " + roles[i].getName(), t); }
        }
        int y = 150;
        List<Integer> ys = new ArrayList<Integer>();
        for (int i = 1; ms != null && i <= ms.getCount(); i++) {
            IRPMessage m = (IRPMessage) ms.getItem(i);
            try {
                String type = m.getMessageType();
                IRPClassifierRole s = m.getSource(), t = m.getTarget();
                if (s == null || t == null) { ys.add(y); continue; }
                IRPGraphNode sn = ln.get(s.getName()), tn = ln.get(t.getName());
                int sx = lx[roleNames.indexOf(s.getName())] + 70;
                int tx = lx[roleNames.indexOf(t.getName())] + 70;
                if ("DURATION_CONST".equals(type)) {
                    // bracket on the app lifeline from the first message to the third (y of message 1 and 3)
                    sd.addNewEdgeForElement(m, sn, sx - 30, ys.get(0) + 25, tn, tx - 30, ys.get(2));
                    ys.add(y);
                    good("duration constraint graphic");
                    continue;
                }
                sd.addNewEdgeForElement(m, sn, sx, y, tn, tx, y);
                ys.add(y);
                good("message graphic " + i + " " + m.getName());
                y += 55;
            } catch (Throwable t2) { bad("message graphic " + i, t2); }
        }
        // ---- combined fragments: frames around the right messages (y positions from the list above)
        try {
            IRPCollection ops = c.getInteractionOperators();
            for (int i = 1; ops != null && i <= ops.getCount(); i++) {
                IRPInteractionOperator op = (IRPInteractionOperator) ops.getItem(i);
                String type = op.getInteractionType();
                int top, bottom;
                if ("loop".equals(type)) { top = ys.get(5) - 40; bottom = ys.get(6) + 20; }       // status messages
                else { top = ys.get(7) - 30; bottom = ys.get(10) + 30; }                          // zone messages
                try { sd.addNewNodeForElement(op, 40, top, 1230, bottom - top); good("fragment frame " + type + " y " + top + ".." + bottom); }
                catch (Throwable t3) { bad("fragment frame " + type, t3); }
                if ("alt".equals(type)) {
                    try { int split = (ys.get(7) + ys.get(8)) / 2; sd.addNewNodeByType("Interaction Operand", 40, split, 1230, 10); good("second operand divider for alt at y " + split); }
                    catch (Throwable t5) { bad("second operand for alt", t5); }
                }
                IRPCollection od = op.getInteractionOperands();
                log("  " + type + " operands in model: " + (od == null ? 0 : od.getCount()));
                if (od != null && od.getCount() > 0) {
                    try { String[] gt = "loop".equals(type) ? new String[]{"every 1 s while the mission is active"} : new String[]{"pickup zone free", "else: pickup zone occupied"}; for (int k = 1; k <= od.getCount() && k <= gt.length; k++) ((IRPInteractionOperand) od.getItem(k)).setInteractionConstraint(gt[k - 1]); good("guard texts " + type); }
                    catch (Throwable t4) { bad("guard text " + type, t4); }
                }
            }
        } catch (Throwable t) { bad("fragments", t); }
    }

    // ------------------------------------------------------------------ Milestone 4 export (EMF only; export_m4.ps1 renders PNGs)
    static void export4() {
        String dir = System.getProperty("exportDir", "C:\\Users\\rajop\\Documents\\AVP_project\\report\\img_m4");
        new java.io.File(dir).mkdirs();
        log("== Export Milestone 4 diagrams to " + dir);
        try {
            IRPClass cls = (IRPClass) find(topPackage("Structure"), "AVP_System", "Class");
            IRPStatechart sc = cls.getStatechart();
            sc.getStatechartDiagram().getPicture(dir + "\\statemachine.emf"); good("statemachine.emf");
        } catch (Throwable t) { bad("export statemachine", t); }
        try {
            IRPDiagram d = (IRPDiagram) find(topPackage("Behavior"), SEQ_NAME, "SequenceDiagram");
            if (d == null) throw new RuntimeException("sequence diagram not found");
            d.getPicture(dir + "\\sequence.emf"); good("sequence.emf");
        } catch (Throwable t) { bad("export sequence", t); }
        try {
            IRPFlowchart f = ((IRPClassifier) find(prj, "Park_Vehicle", "UseCase")).getActivityDiagram();
            ((IRPDiagram) f.getFlowchartDiagram()).getPicture(dir + "\\activity.emf"); good("activity.emf");
        } catch (Throwable t) { bad("export activity", t); }
    }
    static final String SEQ_NAME = "AVP_Retrieve_Vehicle_Sequence";

    // swap the marker text on the two script-made diagrams in place (no rebuild)
    static void retag() {
        log("== Retag diagrams");
        try {
            IRPClass cls = (IRPClass) find(topPackage("Structure"), "AVP_System", "Class");
            IRPStatechart sc = cls.getStatechart();
            sc.setDescription("Mission state machine. " + SM_MARK); good("statechart description");
        } catch (Throwable t) { bad("retag statechart", t); }
        try {
            IRPFlowchart f = ((IRPClassifier) find(prj, "Park_Vehicle", "UseCase")).getActivityDiagram();
            f.setDescription("Activity diagram for Park vehicle, refined. " + ACT_MARK); good("activity description");
        } catch (Throwable t) { bad("retag activity", t); }
    }

    // ------------------------------------------------------------------ probe (read-only)
    static void probe() {
        log("== Probe stereotypes");
        String[] names = {"deriveReqt", "verify", "trace", "refine", "TestCase", "testCase", "Requirement", "satisfy", "copy", "SafetyGoal"};
        for (String n : names) {
            try {
                IRPModelElement e = find(prj, n, "Stereotype");
                if (e == null) { log("  none: " + n); continue; }
                IRPStereotype s = (IRPStereotype) e;
                log("  " + n + "  metaclass=" + s.getOfMetaClass() + "  path=" + s.getFullPathName());
            } catch (Throwable t) { bad("probe " + n, t); }
        }
        try {
            IRPPackage rp = topPackage(REQ_PKG);
            IRPModelElement d = find(rp, REQ_DIAGRAM, "ObjectModelDiagram");
            log("  M2 diagram stereotype: " + (d.getStereotype() == null ? "none" : d.getStereotype().getName() + " / " + d.getStereotype().getFullPathName()));
            log("  M2 diagram metaclass: " + d.getMetaClass());
            IRPCollection all2 = prj.getNestedElementsByMetaClass("Stereotype", 1);
            for (int i = 1; all2 != null && i <= all2.getCount(); i++) {
                IRPStereotype s = (IRPStereotype) all2.getItem(i);
                if (s.getOfMetaClass() != null && s.getOfMetaClass().contains("Diagram") && s.getName().toLowerCase().contains("req"))
                    log("    diagram stereotype: " + s.getName() + " (" + s.getOfMetaClass() + ") " + s.getFullPathName());
            }
        } catch (Throwable t) { bad("probe diagram stereotype", t); }
        // every stereotype whose name mentions test
        try {
            IRPCollection all = prj.getNestedElementsByMetaClass("Stereotype", 1);
            log("  stereotypes in project (recursive): " + (all == null ? 0 : all.getCount()));
            for (int i = 1; all != null && i <= all.getCount(); i++) {
                IRPStereotype s = (IRPStereotype) all.getItem(i);
                String nm = s.getName();
                if (nm.toLowerCase().contains("test") || nm.toLowerCase().contains("verif") || nm.toLowerCase().contains("deriv"))
                    log("    " + nm + "  metaclass=" + s.getOfMetaClass());
            }
        } catch (Throwable t) { bad("list stereotypes", t); }
    }

    // ------------------------------------------------------------------ main
    public static void main(String[] args) {
        app = RhapsodyAppServer.getActiveRhapsodyApplication();
        if (app == null) { log("No running Rhapsody found. Start Rhapsody and open Project.rpyx first."); return; }
        prj = app.activeProject();
        if (prj == null) { log("Rhapsody is running but no project is open. Open Project.rpyx first."); return; }
        log("Active project: " + prj.getName());
        // no argument = context + requirements. "usecases" must be asked for explicitly
        // (Julia's use cases already exist, so running it would duplicate them).
        FORCE = Arrays.asList(args).contains("force");
        boolean doCtx = args.length == 0 || Arrays.asList(args).contains("context");
        boolean doUc = Arrays.asList(args).contains("usecases");
        boolean doReq = args.length == 0 || Arrays.asList(args).contains("requirements");
        if (Arrays.asList(args).contains("probe")) { probe(); }
        if (Arrays.asList(args).contains("retag")) { retag(); }
        if (Arrays.asList(args).contains("save")) { try { app.saveAll(); good("model saved (saveAll)"); } catch (Throwable ts) { bad("save", ts); } }
        if (Arrays.asList(args).contains("safety")) { safety(); }
        if (Arrays.asList(args).contains("tests")) { tests(); }
        if (Arrays.asList(args).contains("m3diagram")) { m3diagram(); }
        if (Arrays.asList(args).contains("activity")) { activity(); }
        if (Arrays.asList(args).contains("lanetest")) { lanetest(); }
        if (Arrays.asList(args).contains("statemachine")) { statemachine(); }
        if (Arrays.asList(args).contains("export4")) { export4(); }
        if (Arrays.asList(args).contains("sequence")) { sequence(); }
        if (Arrays.asList(args).contains("export")) { export(); }
        if (doCtx && !Arrays.asList(args).contains("export")) context();
        if (doUc) useCases();
        if (doReq) requirements();
        log("\nDone. " + ok + " OK, " + fail + " failed. Save the model in Rhapsody (File > Save) and check the diagrams.");
        try { RhapsodyAppServer.CloseSession(); } catch (Throwable t) { /* ignore */ }
    }
}
