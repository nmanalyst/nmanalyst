package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMAResult;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * A structure with a tunnel set is closed by the calls the structure list makes (StructurePanel: removeStructure for one,
 * removeStructures for a selection), with the tunnel controller listening to the structure controller as in the
 * application; then a save and a reopen. a: the only structure closed. b: one of two closed, the other stays open with
 * its own set. In both, the tunnel controller holds no set of a closed structure at the save and the reopen succeeds.
 * c (the test harness's own wiring): as b, the tunnel controller not told of the close; it keeps the closed structure's
 * set and the save writes that set with no structure. The reopen opens: that set is not loaded, one WARN line and one
 * status line say so, and the other structure is back with its own set. d: two structures, each with its normal modes,
 * its two charts and a set, one set without its structure as in c; after the open, the other structure's sets, active
 * tunnel, charts and spheres are those of the same workspace saved without the lost set; a save after that open reopens
 * with no line about a lost set and the same again. Lines start with "CLOSED|".
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class ClosedStructureTunnelSetTest {

    /** The line the tunnel module's load writes, once per set, for a set whose structure is not in the file. */
    static final String LOST = "was not loaded: its structure is not in the workspace file.";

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

    /** As withASet, with the structure's normal modes, an active combination and its SNMV and CNMV charts on the set's tunnel. */
    static Structure chartedWithASet(String name, int id) throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), name);
        // the selection controller hears the structure, as in the application (the CNMV restore's selections)
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, s));
        NMAResult result = NetworkFixture.modes(s);
        nma.getInitialPositionMapByStruct(s, 0);
        RoundTrip.structures.setActiveStructure(s);
        nma.addModeInActiveCombinationOrCreate(s, TunnelSetsSharingCaverIdTest.six(result));
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(s).getTunnelSnapshotById(0).getSpheres();
        Tunnel t = TunnelSetsSharingCaverIdTest.tunnelOf("tun_cl_025_1", study);
        TunnelResult set = TunnelSetsSharingCaverIdTest.setOf(s, id, "SET#" + id, t);
        tunnels.addTunnelResult(s, set);
        tunnels.addActiveTunnelResult(set);
        TunnelSetsSharingCaverIdTest.compute(s, result, t);
        tunnels.addActiveTunnel(t);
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

    /** The tunnel controller forgets the sets of the structures no longer open (as its structureRemoved does). */
    @SuppressWarnings("unchecked")
    static void forgetClosedSets() throws Exception {
        Map<Structure, List<TunnelResult>> map
                = (Map<Structure, List<TunnelResult>>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelResults");
        for (Structure x : new ArrayList<>(map.keySet())) {
            if (!RoundTrip.structures.getStructures().contains(x)) {
                tunnels.getActiveTunnelResults().removeAll(map.get(x));
                map.remove(x);
            }
        }
    }

    /** Each open structure closed with NMA told (its charts and results go), as before d's opens. */
    static void closeAll() throws Exception {
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
    }

    /** What one open gave: the load's result and lines, and the status lines set during it. */
    static final class Opened {
        boolean loaded;
        int nmaBefore;
        int failed;
        int npe;
        List<String> lost = new ArrayList<>();
        List<String> status = new java.util.concurrent.CopyOnWriteArrayList<>();

        String lines() {
            return "reopened " + loaded + "; lines 'Failed to load workspace' " + failed + ", NullPointerException " + npe
                    + ", lost-set lines " + lost.size() + " " + lost + "; status lines saying so "
                    + status.stream().filter(x -> x != null && x.contains(LOST)).count();
        }
    }

    /** Empties the session as an open does, then opens the file with the application's members; the structures stay open. */
    static Opened open(File cws) throws Exception {
        TunnelSetsSharingCaverIdTest.forgetTheTunnels();
        tunnels.clearActiveTunnels();
        RoundTrip.clearSession();
        Opened o = new Opened();
        o.nmaBefore = TunnelSetsSharingCaverIdTest.lines("(NMA load part) completed successfully");
        int from = RoundTrip.log.lines.size();
        javax.swing.event.ChangeListener said = e -> o.status.add(org.openide.awt.StatusDisplayer.getDefault().getStatusText());
        org.openide.awt.StatusDisplayer.getDefault().addChangeListener(said);
        try {
            o.loaded = TunnelSetsSharingCaverIdTest.withMembers(() -> {
                ExecutorService loader = Executors.newSingleThreadExecutor();
                try {
                    return loader.submit(() -> RoundTrip.workspace.load(cws)).get(300, TimeUnit.SECONDS);
                } finally {
                    loader.shutdown();
                }
            });
            Thread.sleep(2000);
        } finally {
            org.openide.awt.StatusDisplayer.getDefault().removeChangeListener(said);
        }
        for (String l : new ArrayList<>(RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size()))) {
            o.failed += l.contains("Failed to load workspace") ? 1 : 0;
            o.npe += l.contains("NullPointerException") ? 1 : 0;
            if (l.contains(LOST)) {
                o.lost.add(l);
            }
        }
        return o;
    }

    /** Saves, empties the session as an open does, reopens; "held | saved | reopened | lines" for the report. */
    static String saveAndReopen(String tag, String kept) throws Exception {
        List<String> held = heldForClosed();
        File cws = new File(RoundTrip.folder("closedset/" + tag), tag + ".cws");
        boolean saved = TunnelSetsSharingCaverIdTest.withMembers(() -> RoundTrip.workspace.save(cws, true, true));
        Opened o = open(cws);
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
                + saved + "; file " + cws.length() + " bytes; " + o.lines() + "; " + back;
        System.out.println("CLOSED|" + line);
        return (held.isEmpty() ? "none held" : "held") + "|" + saved + "|" + o.loaded + "|" + line;
    }

    /**
     * After the open (its NMA load part's line, then the charts), the named structure as NMA and the tunnel controller
     * have it, every tunnel by its set's name, its name and its spheres: its sets, each set's active tunnels, NMA's
     * active tunnel, its SNMV and CNMV charts.
     */
    static String state(Opened o, String name) throws Exception {
        long end = System.currentTimeMillis() + 240_000;
        while (System.currentTimeMillis() < end && TunnelSetsSharingCaverIdTest.lines("(NMA load part) completed successfully") <= o.nmaBefore) {
            Thread.sleep(50);
        }
        ChartStopTest.waitForCharts();
        Thread.sleep(2000);
        ChartStopTest.waitForCharts();
        SwingUtilities.invokeAndWait(() -> {
        });
        Structure s = RoundTrip.structure(name);
        if (s == null) {
            return name + " not open";
        }
        List<String> structures = new ArrayList<>();
        for (Structure x : RoundTrip.structures.getStructures()) {
            structures.add(x.getName());
        }
        Collections.sort(structures);
        List<String> sets = new ArrayList<>();
        for (TunnelResult tr : tunnels.getTunnelResults(s) == null ? Collections.<TunnelResult>emptyList() : tunnels.getTunnelResults(s)) {
            for (Tunnel t : tr.getTunnels()) {
                sets.add(TunnelSetsSharingCaverIdTest.describe(t));
            }
        }
        List<String> active = new ArrayList<>();
        for (TunnelResult tr : tunnels.getTunnelResults(s) == null ? Collections.<TunnelResult>emptyList() : tunnels.getTunnelResults(s)) {
            active.add(tr.getName() + (tunnels.getActiveTunnelResults().contains(tr) ? " active" : " not active"));
            for (Tunnel t : tunnels.getActiveTunnels(tr)) {
                active.add(TunnelSetsSharingCaverIdTest.describe(t));
            }
        }
        return "structures " + structures + " | sets " + sets + " | active tunnels " + active + " | NMA active "
                + TunnelSetsSharingCaverIdTest.describe(nma.getActiveTunnelByStruct(s)) + " | SNMV "
                + TunnelSetsSharingCaverIdTest.charts(s, false) + " | CNMV " + TunnelSetsSharingCaverIdTest.charts(s, true);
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
    public void c_aSetWithoutItsStructureIsNotLoadedAndSaidOnce() throws Exception {
        clean();
        Structure s = withASet("outp_c", 1);
        withASet("outp_c_kept", 2);
        closeAsTheList(Collections.singletonList(s), false);
        String r = saveAndReopen("c", "outp_c_kept");
        // the tunnel controller not told of the close keeps the closed structure's set, the save writes it with no
        // structure; the open leaves that set out, says so once, and opens the rest
        assertTrue("c: " + r, r.startsWith("held|true|true|") && r.contains("'Failed to load workspace' 0, NullPointerException 0, lost-set lines 1 ")
                && r.contains("Tunnel set SET#1 " + LOST) && r.contains("status lines saying so 1")
                && r.contains("outp_c_kept back with [SET#2]"));
    }

    @Test
    public void d_theRestOpensAsSavedWithoutTheLostSet() throws Exception {
        clean();
        Structure lost = chartedWithASet("outp_d_lost", 1);
        chartedWithASet("outp_d_kept", 2);
        Structure keptBefore = RoundTrip.structure("outp_d_kept");
        System.out.println("CLOSED|d: before the close: kept NMA active " + TunnelSetsSharingCaverIdTest.describe(nma.getActiveTunnelByStruct(keptBefore))
                + " | SNMV " + TunnelSetsSharingCaverIdTest.charts(keptBefore, false) + " | CNMV " + TunnelSetsSharingCaverIdTest.charts(keptBefore, true));
        closeAsTheList(Collections.singletonList(lost), false);
        System.out.println("CLOSED|d: after the close: kept NMA active " + TunnelSetsSharingCaverIdTest.describe(nma.getActiveTunnelByStruct(keptBefore))
                + " | SNMV " + TunnelSetsSharingCaverIdTest.charts(keptBefore, false) + " | CNMV " + TunnelSetsSharingCaverIdTest.charts(keptBefore, true));
        File folder = RoundTrip.folder("closedset/d");
        File withLost = new File(folder, "d_with_the_lost_set.cws");
        assertTrue("d: saved with the lost set (held " + heldForClosed() + ")",
                TunnelSetsSharingCaverIdTest.withMembers(() -> RoundTrip.workspace.save(withLost, true, true)));
        // the same session saved without that set: the tunnel controller forgets it, as its structureRemoved does
        forgetClosedSets();
        File without = new File(folder, "d_without_the_lost_set.cws");
        assertTrue("d: saved without the lost set (held " + heldForClosed() + ")",
                TunnelSetsSharingCaverIdTest.withMembers(() -> RoundTrip.workspace.save(without, true, true)));

        closeAll();
        Opened reference = open(without);
        assertTrue("d: the workspace saved without the lost set opens: " + reference.lines(), reference.loaded && reference.failed == 0);
        String expected = state(reference, "outp_d_kept");
        System.out.println("CLOSED|d: saved without the lost set, opened: " + reference.lines() + " | " + expected);

        closeAll();
        Opened o = open(withLost);
        System.out.println("CLOSED|d: saved with the lost set, opened: " + o.lines());
        assertTrue("d: opened: " + o.lines(), o.loaded && o.failed == 0 && o.npe == 0);
        String got = state(o, "outp_d_kept");
        System.out.println("CLOSED|d: saved with the lost set, the rest: " + got);
        assertEquals("d: one line, naming the lost set: " + o.lost, 1, o.lost.size());
        assertTrue("d: the line names the lost set: " + o.lost, o.lost.get(0).contains("Tunnel set SET#1 " + LOST));
        assertEquals("d: one status line saying so: " + o.status, 1, o.status.stream().filter(x -> x != null && x.contains(LOST)).count());
        assertEquals("d: the rest as from the workspace saved without the lost set", expected, got);

        // a save after that open, then a reopen: nothing about a lost set, the rest the same again
        File after = new File(folder, "d_saved_after_the_open.cws");
        assertTrue("d: saved after the open", TunnelSetsSharingCaverIdTest.withMembers(() -> RoundTrip.workspace.save(after, true, true)));
        closeAll();
        Opened again = open(after);
        assertTrue("d: reopened after the save: " + again.lines(), again.loaded && again.failed == 0 && again.npe == 0 && again.lost.isEmpty());
        String gotAgain = state(again, "outp_d_kept");
        System.out.println("CLOSED|d: saved after that open, reopened: " + again.lines() + " | " + gotAgain);
        assertEquals("d: the rest the same again", expected, gotAgain);
        clean();
    }
}
