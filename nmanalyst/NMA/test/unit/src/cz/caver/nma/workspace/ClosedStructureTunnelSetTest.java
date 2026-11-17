package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.nma.NMAController;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector4f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;
import org.openide.util.Lookup;

import static org.junit.Assert.assertTrue;

/**
 * A structure with a tunnel set is closed by the calls the structure list makes (StructurePanel: removeStructure for one,
 * removeStructures for a selection), with the tunnel controller listening to the structure controller as in the
 * application; then a save and a reopen. a: the only structure closed. b: one of two closed, the other stays open with
 * its own set. In both, the tunnel controller holds no set of a closed structure at the save and the reopen succeeds.
 * c (control, the test harness's own wiring): as b, the tunnel controller not told of the close; it keeps the closed
 * structure's set, the save writes that set with no structure, and the reopen fails ("Failed to load workspace: null",
 * TunnelController.load). A repair of that load in the tunnel module turns c red, and c is then restated. Lines start
 * with "CLOSED|".
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class ClosedStructureTunnelSetTest {

    private static TunnelController tunnels;
    private static NMAController nma;

    @BeforeClass
    public static void install() throws Exception {
        TunnelSetsSharingCaverIdTest.install();
        tunnels = Lookup.getDefault().lookup(TunnelController.class);
        nma = NetworkFixture.nma;
    }

    @AfterClass
    public static void uninstall() throws Exception {
        clean();
        TunnelSetsSharingCaverIdTest.uninstall();
    }

    static void clean() throws Exception {
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        TunnelSetsSharingCaverIdTest.forgetTheTunnels();
        tunnels.clearActiveTunnels();
        RoundTrip.clearSession();
    }

    static Structure withASet(String name, int id) throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), name);
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(s).getTunnelSnapshotById(0).getSpheres();
        Tunnel t = TunnelSetsSharingCaverIdTest.tunnelOf("tun_cl_025_1", study);
        TunnelResult set = TunnelSetsSharingCaverIdTest.setOf(s, id, "SET#" + id, t);
        tunnels.addTunnelResult(s, set);
        tunnels.addActiveTunnelResult(set);
        return s;
    }

    /** The structure list's close: removeStructure for one structure, removeStructures for a selection. */
    static void closeAsTheList(List<Structure> which, boolean tunnelsHear) throws Exception {
        for (Structure x : which) {
            NetworkFixture.latest().remove(x);
        }
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(nma);
        if (tunnelsHear) {
            RoundTrip.structures.addStructureListener(tunnels);
        }
        try {
            SwingUtilities.invokeAndWait(() -> {
                if (which.size() == 1 && tunnelsHear && which.get(0).getName().endsWith("_a")) {
                    RoundTrip.structures.removeStructure(which.get(0));
                } else {
                    RoundTrip.structures.removeStructures(new ArrayList<>(which));
                }
            });
        } finally {
            RoundTrip.structures.removeStructureListener(tunnels);
            RoundTrip.structures.removeStructureListener(nma);
            RoundTrip.isolate();
        }
    }

    /** The tunnel controller's sets whose structure is no longer open, by structure name. */
    @SuppressWarnings("unchecked")
    static List<String> heldForClosed() throws Exception {
        List<String> out = new ArrayList<>();
        Map<Structure, List<TunnelResult>> map
                = (Map<Structure, List<TunnelResult>>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelResults");
        for (Map.Entry<Structure, List<TunnelResult>> e : new ArrayList<>(map.entrySet())) {
            if (!RoundTrip.structures.getStructures().contains(e.getKey())) {
                List<String> names = new ArrayList<>();
                for (TunnelResult r : e.getValue()) {
                    names.add(r.getName());
                }
                out.add(e.getKey().getName() + " " + names);
            }
        }
        return out;
    }

    /** Saves, empties the session as an open does, reopens; "held | saved | reopened | lines" for the report. */
    static String saveAndReopen(String tag, String kept) throws Exception {
        List<String> held = heldForClosed();
        File cws = new File(RoundTrip.folder("closedset/" + tag), tag + ".cws");
        boolean saved = TunnelSetsSharingCaverIdTest.withMembers(() -> RoundTrip.workspace.save(cws, true, true));
        TunnelSetsSharingCaverIdTest.forgetTheTunnels();
        tunnels.clearActiveTunnels();
        RoundTrip.clearSession();
        int from = RoundTrip.log.lines.size();
        boolean loaded = TunnelSetsSharingCaverIdTest.withMembers(() -> {
            ExecutorService loader = Executors.newSingleThreadExecutor();
            try {
                return loader.submit(() -> RoundTrip.workspace.load(cws)).get(300, TimeUnit.SECONDS);
            } finally {
                loader.shutdown();
            }
        });
        Thread.sleep(2000);
        int failed = 0;
        int npe = 0;
        for (String l : new ArrayList<>(RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size()))) {
            failed += l.contains("Failed to load workspace") ? 1 : 0;
            npe += l.contains("NullPointerException") ? 1 : 0;
        }
        String back = "-";
        if (kept != null) {
            Structure k = RoundTrip.structure(kept);
            List<String> sets = new ArrayList<>();
            List<TunnelResult> rs = k == null ? null : tunnels.getTunnelResults(k);
            for (TunnelResult r : rs == null ? Collections.<TunnelResult>emptyList() : rs) {
                sets.add(r.getName());
            }
            back = kept + (k == null ? " not back" : " back with " + sets);
        }
        String line = tag + ": at the save the tunnel controller holds sets of closed structures " + held + "; saved "
                + saved + "; file " + cws.length() + " bytes; reopened " + loaded + "; lines 'Failed to load workspace' "
                + failed + ", NullPointerException " + npe + "; " + back;
        System.out.println("CLOSED|" + line);
        return (held.isEmpty() ? "none held" : "held") + "|" + saved + "|" + loaded + "|" + line;
    }

    @Test
    public void a_theOnlyStructureClosedFromTheList() throws Exception {
        clean();
        Structure s = withASet("outp_a", 1);
        closeAsTheList(Collections.singletonList(s), true);
        String r = saveAndReopen("a", null);
        assertTrue("a: " + r, r.startsWith("none held|") && r.split("\\|")[2].equals("true"));
    }

    @Test
    public void b_oneOfTwoClosedTheOtherStaysOpen() throws Exception {
        clean();
        Structure s = withASet("outp_b", 1);
        withASet("outp_b_kept", 2);
        closeAsTheList(Collections.singletonList(s), true);
        String r = saveAndReopen("b", "outp_b_kept");
        assertTrue("b: " + r, r.startsWith("none held|true|true|") && r.contains("outp_b_kept back with [SET#2]"));
    }

    @Test
    public void c_controlTheTunnelControllerNotTold() throws Exception {
        clean();
        Structure s = withASet("outp_c", 1);
        withASet("outp_c_kept", 2);
        closeAsTheList(Collections.singletonList(s), false);
        String r = saveAndReopen("c", "outp_c_kept");
        // the control shows that the test sees the fault when the close does not reach the tunnel controller
        assertTrue("c (control): " + r, r.startsWith("held|true|false|"));
    }
}
