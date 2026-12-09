package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.StubWindowManager;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

/**
 * The work a user asks for after a chain set was taken back (1T3R, chains A and B): the NMA window's Compute Modes for
 * [A, B], then [A], then [A, B] again (its kept modes taken back), then the work on the taken-back modes. The window is
 * the one the controller finds, as in the application, so each work builds its trajectory from the window's chains.
 */
public class ChainTakeBackWorkTest {

    private static NMAController nma;
    /** SEVERE records of the run (a failed work logs one with its exception), message and exception joined. */
    private static final List<String> SEVERE = new CopyOnWriteArrayList<>();
    private static final Handler RECORDER = new Handler() {
        @Override
        public void publish(LogRecord r) {
            if (r.getLevel().intValue() >= Level.SEVERE.intValue()) {
                SEVERE.add(r.getMessage() + (r.getThrown() != null ? ": " + r.getThrown() : ""));
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };
    private static Thread closer;
    private static final List<String> DIALOGS = new CopyOnWriteArrayList<>();
    private static Thread.UncaughtExceptionHandler previousHandler;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        nma = NetworkFixture.nma;
        Logger.getLogger("").addHandler(RECORDER);
        previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        // the window's 3D calls fail in a test JVM (no rendered structure): printed, not counted
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            System.err.println("uncaught in " + t.getName() + ": " + e);
        });
        closer = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    for (java.awt.Window w : java.awt.Window.getWindows()) {
                        if (w instanceof java.awt.Dialog && w.isShowing()) {
                            String title = ((java.awt.Dialog) w).getTitle();
                            DIALOGS.add(title);
                            if ("NMA Computation".equals(title)) {
                                SwingUtilities.invokeAndWait(() -> ModalDriver.press((java.awt.Dialog) w, "Yes"));
                            } else {
                                SwingUtilities.invokeAndWait(w::dispose);
                            }
                        }
                    }
                    Thread.sleep(50);
                } catch (InterruptedException stop) {
                    return;
                } catch (Exception again) {
                    // look again
                }
            }
        }, "take-back-dialog-closer");
        closer.setDaemon(true);
        closer.start();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        if (closer != null) {
            closer.interrupt();
        }
        Logger.getLogger("").removeHandler(RECORDER);
        Thread.setDefaultUncaughtExceptionHandler(previousHandler);
        FluctuationWindows.closeAll();
        nma.setDataset(NMADataType.NMA, null);
        nma.setDataset(NMADataType.COMBINE, null);
        NetworkFixture.uninstall();
    }

    @After
    public void closeWhatTheCaseMade() throws Exception {
        StubWindowManager.NMA_TOP_COMPONENT_OPENED = false;
        StubWindowManager.NMA_TOP_COMPONENT = null;
        ChartStopTest.waitForCharts();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        ChartStopTest.waitForCharts();
        if (tunnelSetMade) {
            // the tunnel set a save case made leaves the tunnel controller (ChartsNotSavedLineTest's way)
            com.caversoft.tunnel.controller.TunnelController tunnels = Lookup.getDefault().lookup(com.caversoft.tunnel.controller.TunnelController.class);
            ((java.util.Map<?, ?>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelResults")).clear();
            tunnels.getActiveTunnelResults().clear();
            tunnels.clearActiveTunnels();
            tunnelSetMade = false;
        }
        nma.setDataset(NMADataType.NMA, null);
        nma.setDataset(NMADataType.COMBINE, null);
        RoundTrip.clearSession();
        SEVERE.clear();
        DIALOGS.clear();
    }

    // ---------------------------------------------------------------- A, the gate ranking

    /**
     * A1: [A, B] computed by the window, then [A], then [A, B] taken back; modes 7 to 12 combined, the SNMV and CNMV
     * charted; Rank by Gate Opening: the ranking ends with its table, no "context is stale" failure.
     */
    @Test
    public void a1GateRankingAfterAChainSetTakenBack() throws Exception {
        NMATopComponent w = window();
        try {
            Structure s = open1t3r("takeback_a1");
            Tunnel t = takenBack(w, s, "a1");
            String ranked = rank(s, t);
            print("a1", s, ranked);
            assertEquals("the ranking after the take-back (" + ranked + ")", "stamped, no stale context, no failure",
                    verdict(ranked));
        } finally {
            retire(w);
        }
    }

    /**
     * A2, a single-chain user: outp (a case-study conformer, chain A), Compute Modes, Compute Modes again with the same
     * chain (its kept modes taken back), modes 7 to 12 charted, Rank by Gate Opening.
     */
    @Test
    public void a2OneChainComputedAgainThenRanked() throws Exception {
        NMATopComponent w = window();
        try {
            Structure s = openOutp("takeback_a2");
            computeModesInTheWindow(w, s, 0);
            trajectoryChainsFollowNewModes(w, s);
            Tunnel t = caseStudyTunnel(s);
            charted(s, t, NetworkFixture.latest().get(s));
            NMAResult first = NetworkFixture.latest().get(s);
            int computed = lines("Computed initial chain list for structure " + s.getName());
            computeModesInTheWindow(w, s, 0);
            assertSame("the kept modes taken back, nothing computed", first, NetworkFixture.latest().get(s));
            assertEquals("no computation", computed, lines("Computed initial chain list for structure " + s.getName()));
            charted(s, t, first);
            String ranked = rank(s, t);
            print("a2 the same chain again", s, ranked);
            assertEquals("the ranking (" + ranked + ")", "stamped, no stale context, no failure", verdict(ranked));
        } finally {
            retire(w);
        }
    }

    /**
     * A2 after a reopen: outp's modes for chain A computed by the window, the workspace saved and a copy reopened (in the
     * test home); Compute Modes again with chain A, modes 7 to 12 charted, Rank by Gate Opening.
     */
    @Test
    public void a2OneChainReopenedThenRanked() throws Exception {
        NMATopComponent w = window();
        try {
            String name = "takeback_a2r";
            Structure s = openOutp(name);
            computeModesInTheWindow(w, s, 0);
            trajectoryChainsFollowNewModes(w, s);
            java.io.File cws = new java.io.File(RoundTrip.folder("takeback_a2r"), "a2r.cws");
            RoundTrip.isolate();
            RoundTrip.workspace.addWorkspaceListener(nma);
            RoundTrip.workspace.addWorkspaceDataListener(nma);
            boolean saved;
            try {
                saved = RoundTrip.workspace.save(cws, true, true);
            } finally {
                RoundTrip.workspace.removeWorkspaceListener(nma);
                RoundTrip.workspace.removeWorkspaceDataListener(nma);
            }
            NetworkFixture.close(s);
            RoundTrip.clearSession();
            int nmaLoaded = lines("(NMA load part) completed successfully");
            boolean loaded = reopen(cws);
            waitUntil(() -> lines("(NMA load part) completed successfully") > nmaLoaded, 180);
            ChartStopTest.waitForCharts();
            flushScreen();
            Structure r = RoundTrip.structure(name);
            assertTrue("saved " + saved + ", reopened " + loaded + ", the structure back " + (r != null), saved && loaded && r != null);
            Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                    .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, r));
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(r));
            flushScreen();
            int computed = lines("Computed initial chain list for structure " + name);
            computeModesInTheWindow(w, r, 0);
            boolean fresh = lines("Computed initial chain list for structure " + name) > computed;
            if (fresh) {
                trajectoryChainsFollowNewModes(w, r);
            }
            nma.getInitialPositionMapByStruct(r, 0);
            Tunnel t = caseStudyTunnel(r);
            charted(r, t, NetworkFixture.latest().get(r));
            String ranked = rank(r, t);
            print("a2 reopened, Compute Modes " + (fresh ? "computed" : "took the kept modes"), r, ranked);
            assertEquals("the ranking (" + ranked + ")", "stamped, no stale context, no failure", verdict(ranked));
        } finally {
            retire(w);
        }
    }

    // ---------------------------------------------------------------- B, the save after a take-back

    /**
     * B (apply 253's G2): [A] computed and charted, [A, B] computed, its kept modes taken back and charted, [A] taken back
     * again, the workspace saved: the file holds [A]'s SNMV and no [A, B] chart (the CNMV cached is [A, B]'s alone).
     */
    @Test
    public void b1SaveAfterGoingBackToOneChainHoldsNoOtherSetsChart() throws Exception {
        String written = savedAfterTakeBacks("takeback_b1", true);
        assertEquals("the charts the save wrote (" + written + ")", "SNMV of A|no CNMV", written);
    }

    /**
     * B, the reverse: [A] computed, [A, B] computed and charted, [A]'s kept modes taken back and charted, [A, B] taken
     * back again, the workspace saved: the file holds [A, B]'s SNMV and no [A] chart (the CNMV cached is [A]'s alone).
     */
    @Test
    public void b2SaveAfterGoingBackToBothChainsHoldsNoOtherSetsChart() throws Exception {
        String written = savedAfterTakeBacks("takeback_b2", false);
        assertEquals("the charts the save wrote (" + written + ")", "SNMV of A+B|no CNMV", written);
    }

    /**
     * The journey to the save: with endOnA, [A, B] computed, [A] computed and charted, [A, B] taken back and charted, [A]
     * taken back; without, the chain sets the other way round. Then the workspace saved (a new file in the test home);
     * returns which chain set's SNMV and CNMV charts the file holds.
     */
    private static String savedAfterTakeBacks(String name, boolean endOnA) throws Exception {
        NMATopComponent w = window();
        try {
            Structure s = open1t3r(name);
            Integer[] first = endOnA ? new Integer[]{0, 1} : new Integer[]{0};
            Integer[] second = endOnA ? new Integer[]{0} : new Integer[]{0, 1};
            computeModesInTheWindow(w, s, first);
            NMAResult firstModes = NetworkFixture.latest().get(s);
            trajectoryChainsFollowNewModes(w, s);
            Tunnel t = savedTunnel(s);
            computeModesInTheWindow(w, s, second);
            NMAResult secondModes = NetworkFixture.latest().get(s);
            trajectoryChainsFollowNewModes(w, s);
            charted(s, t, secondModes);
            computeModesInTheWindow(w, s, first);
            assertSame("the first set's kept modes taken back", firstModes, NetworkFixture.latest().get(s));
            charted(s, t, firstModes);
            computeModesInTheWindow(w, s, second);
            assertSame("the second set's kept modes taken back", secondModes, NetworkFixture.latest().get(s));
            print(name + " before the save", s, "cached " + cachedSets(s));
            java.io.File cws = new java.io.File(RoundTrip.folder(name), name + ".cws");
            assertTrue("the workspace was saved", saveWithMembers(cws));
            String written = writtenCharts(s, cws);
            print(name + " saved", s, written);
            return written;
        } finally {
            retire(w);
        }
    }

    /**
     * B with a ticked chain that has no node (the review's finding 1): 1T3R with inhibitor 017 in a chain of its own (X),
     * chains A and X ticked, Compute Modes: the modes are on chain A's nodes; the SNMV and CNMV charted; the workspace
     * saved: the file holds both charts (a chart of the latest modes is never left out).
     */
    @Test
    public void b3SaveWithATickedChainOfNoNodeHoldsItsCharts() throws Exception {
        java.io.File pdb = ligandChainCopy();
        NMATopComponent w = window();
        try {
            Structure s = NetworkFixture.open(pdb, "takeback_b3", "A");
            Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                    .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, s));
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(s));
            int x = -1;
            for (int i = 0; i < s.getChains().size(); i++) {
                x = "X".equals(s.getChains().get(i).getIdentifier()) ? i : x;
            }
            assertTrue("the copy has a chain X", x >= 0);
            computeModesInTheWindow(w, s, 0, x);
            NMAResult modes = NetworkFixture.latest().get(s);
            assertNotNull("modes computed", modes);
            Tunnel t = savedTunnel(s);
            charted(s, t, modes);
            print("takeback_b3 before the save", s, "boxes ticked A, X; modes " + label(modes.getNMAs().getComputedForChainList())
                    + "; computed-for " + label(nma.getTempComputedForChainListByStruct(s)) + "; cached " + cachedSets(s));
            java.io.File cws = new java.io.File(RoundTrip.folder("takeback_b3"), "takeback_b3.cws");
            assertTrue("the workspace was saved", saveWithMembers(cws));
            String written = writtenCharts(s, cws);
            print("takeback_b3 saved", s, written);
            assertTrue("the save holds the SNMV and the CNMV of the latest modes (" + written + ")",
                    written.startsWith("SNMV of ") && written.contains("|CNMV of ") && !written.contains("unknown"));
        } finally {
            retire(w);
        }
    }

    /**
     * b3 with the modes' fluctuation half not run (as when it is stopped): the computed-for chains stay chain A's nodes
     * while the modes name A and X; the SNMV and CNMV charted; saved: the file holds both charts.
     */
    @Test
    public void b4SaveWithATickedChainOfNoNodeAndNoFluctuationsHoldsItsCharts() throws Exception {
        java.io.File pdb = ligandChainCopy();
        Structure s = NetworkFixture.open(pdb, "takeback_b4", "A");
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, s));
        SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(s));
        int x = -1;
        for (int i = 0; i < s.getChains().size(); i++) {
            x = "X".equals(s.getChains().get(i).getIdentifier()) ? i : x;
        }
        assertTrue("the copy has a chain X", x >= 0);
        ChainChoiceUnchangedTest.boxes(s, 0, x);
        assertTrue("Compute Modes computed", ChainChoiceUnchangedTest.computeModes(s));
        NMAResult modes = NetworkFixture.latest().get(s);
        nma.getInitialPositionMapByStruct(s, 0);
        Tunnel t = savedTunnel(s);
        charted(s, t, modes);
        print("takeback_b4 before the save", s, "boxes ticked A, X; modes " + label(modes.getNMAs().getComputedForChainList())
                + "; computed-for " + label(nma.getTempComputedForChainListByStruct(s)) + "; cached " + cachedSets(s));
        java.io.File cws = new java.io.File(RoundTrip.folder("takeback_b4"), "takeback_b4.cws");
        assertTrue("the workspace was saved", saveWithMembers(cws));
        String written = writtenCharts(s, cws);
        print("takeback_b4 saved", s, written);
        assertTrue("the save holds the SNMV and the CNMV of the latest modes (" + written + ")",
                written.startsWith("SNMV of ") && written.contains("|CNMV of ") && !written.contains("unknown"));
    }

    /** A copy of 1T3R in the test home with inhibitor 017's lines in a chain of their own, X (no node there). */
    private static java.io.File ligandChainCopy() throws Exception {
        List<String> out = new ArrayList<>();
        try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(
                new java.io.FileInputStream(NetworkFixture.t3r()), "US-ASCII"))) {
            for (String l; (l = in.readLine()) != null;) {
                boolean ligand = l.startsWith("HETATM") && l.length() > 21 && "017".equals(l.substring(17, 20));
                out.add(ligand ? l.substring(0, 21) + "X" + l.substring(22) : l);
            }
        }
        java.io.File f = new java.io.File(RoundTrip.folder("takeback_b3_pdb"), "1t3r_x.pdb");
        java.nio.file.Files.write(f.toPath(), out, java.nio.charset.StandardCharsets.US_ASCII);
        return f;
    }

    private static List<Object> members;
    private static boolean tunnelSetMade;

    /** 1T3R's site tunnel in a tunnel set of the tunnel controller (a save writes its charts), made active. */
    private static Tunnel savedTunnel(Structure s) throws Exception {
        List<Vector4f> spheres = siteTunnel(s).getTunnelSnapshotById(0).getSpheres();
        Tunnel t = AllStructureTunnelsTrajectoryTest.tunnelOf(1, "tun_cl_001_1", new ArrayList<>(spheres));
        com.caversoft.tunnel.model.TunnelResult set = AllStructureTunnelsTrajectoryTest.setOf(s, 1, t);
        com.caversoft.tunnel.controller.TunnelController tunnels = Lookup.getDefault().lookup(com.caversoft.tunnel.controller.TunnelController.class);
        tunnelSetMade = true;
        tunnels.addTunnelResult(s, set);
        tunnels.addActiveTunnelResult(set);
        SwingUtilities.invokeAndWait(() -> {
            nma.setActiveTunnel(t, true);
            tunnels.clearActiveTunnels();
            tunnels.addActiveTunnel(t);
        });
        flushScreen();
        return t;
    }

    /** The save as the application registers its members (ChartsNotSavedLineTest's way). */
    @SuppressWarnings("unchecked")
    private static boolean saveWithMembers(java.io.File cws) throws Exception {
        if (members == null) {
            members = TestWorkspace.registerAsTheApplicationDoes(RoundTrip.workspace, com.caversoft.loader.LoaderController.class,
                    NMAController.class, com.caversoft.tunnel.controller.TunnelController.class);
        }
        com.caversoft.tunnel.controller.TunnelController tunnels = Lookup.getDefault().lookup(com.caversoft.tunnel.controller.TunnelController.class);
        RoundTrip.isolate();
        RoundTrip.workspace.removeWorkspaceListener(RoundTrip.loader);
        RoundTrip.workspace.removeWorkspaceDataListener(RoundTrip.loader);
        ((List<com.caversoft.tunnel.controller.TunnelListener>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelEventListeners"))
                .removeIf(l -> l != nma);
        TestWorkspace.registerMembers(RoundTrip.workspace, members);
        try {
            return RoundTrip.workspace.save(cws, true, true);
        } finally {
            RoundTrip.isolate();
            RoundTrip.workspace.addWorkspaceListener(RoundTrip.loader);
            RoundTrip.workspace.addWorkspaceDataListener(RoundTrip.loader);
        }
    }

    /** The chain sets of the structure's cached SNMV and CNMV charts, e.g. "SNMV A, A+B; CNMV A+B". */
    private static String cachedSets(Structure s) throws Exception {
        return "SNMV " + String.join(", ", byChains(s, false).keySet()) + "; CNMV " + String.join(", ", byChains(s, true).keySet());
    }

    /** The structure's cached charts of one kind by their chain set ("A", "A+B"), each written by the save's own export. */
    @SuppressWarnings("unchecked")
    private static java.util.Map<String, byte[]> byChains(Structure s, boolean combined) throws Exception {
        Object cache = field(nma, "chartCacheManager");
        Method map = cache.getClass().getMethod(combined ? "getCnmvDatasetsMap" : "getSnmvDatasetsMap");
        map.setAccessible(true);
        java.util.Map<cz.caver.nma.model.TunnelChartResult, ?> charts = (java.util.Map<cz.caver.nma.model.TunnelChartResult, ?>) map.invoke(cache);
        java.util.Map<String, byte[]> out = new java.util.TreeMap<>();
        java.io.File folder = RoundTrip.folder("takeback_exports");
        int n = 0;
        for (java.util.Map.Entry<cz.caver.nma.model.TunnelChartResult, ?> e : new ArrayList<>(charts.entrySet())) {
            if (!s.equals(e.getKey().getStructure())) {
                continue;
            }
            java.io.File f = new java.io.File(folder, s.getName() + (combined ? "_c" : "_s") + (n++) + ".dat");
            if (combined) {
                cz.caver.nma.CombineNMAChartExport.saveCombineNMAChart(f.getAbsolutePath(), (cz.caver.nma.NMADataset) e.getValue(), "");
            } else {
                cz.caver.nma.SingleNMAChartExport.saveSingleNMAChart(f.getAbsolutePath(), (cz.caver.nma.NMADataset) e.getValue(), "");
            }
            out.put(label(e.getKey().getChainIds()), java.nio.file.Files.readAllBytes(f.toPath()));
        }
        return out;
    }

    /** Which chain set's SNMV and CNMV the saved file holds: "SNMV of A|no CNMV", "unknown" when no cached chart matches. */
    private static String writtenCharts(Structure s, java.io.File cws) throws Exception {
        java.util.Map<String, byte[]> entries = new java.util.TreeMap<>();
        entries(java.nio.file.Files.readAllBytes(cws.toPath()), "", entries);
        StringBuilder out = new StringBuilder();
        for (boolean combined : new boolean[]{false, true}) {
            String kind = combined ? "CNMV" : "SNMV";
            String marker = s.getName() + (combined ? "_combine-nma" : "_single-nma");
            java.util.Map<String, byte[]> cached = byChains(s, combined);
            List<String> found = new ArrayList<>();
            for (java.util.Map.Entry<String, byte[]> e : entries.entrySet()) {
                String file = e.getKey().substring(e.getKey().lastIndexOf('/') + 1);
                if (file.startsWith(marker) && file.endsWith(".dat")) {
                    String which = "unknown";
                    for (java.util.Map.Entry<String, byte[]> c : cached.entrySet()) {
                        which = java.util.Arrays.equals(c.getValue(), e.getValue()) ? c.getKey() : which;
                    }
                    found.add(kind + " of " + which);
                }
            }
            out.append(out.length() == 0 ? "" : "|").append(found.isEmpty() ? "no " + kind : String.join(", ", found));
        }
        return out.toString();
    }

    /** Every entry of a zip, and of the zips inside it, by its path. */
    private static void entries(byte[] zip, String prefix, java.util.Map<String, byte[]> out) throws Exception {
        try (java.util.zip.ZipInputStream in = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            for (java.util.zip.ZipEntry e; (e = in.getNextEntry()) != null;) {
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[65536];
                for (int n; (n = in.read(buffer)) > 0;) {
                    bytes.write(buffer, 0, n);
                }
                byte[] b = bytes.toByteArray();
                if (b.length > 4 && b[0] == 'P' && b[1] == 'K' && b[2] == 3 && b[3] == 4) {
                    // a zip inside (the workspace's data part)
                    entries(b, prefix + e.getName() + "!", out);
                } else {
                    out.put(prefix + e.getName(), bytes.toByteArray());
                }
            }
        }
    }

    // ---------------------------------------------------------------- C, the columns of a kept CNMV the refresh shows

    /**
     * C (apply 252's review b4): [A, B] computed; [A] computed, its CNMV on the site tunnel; [A, B] taken back, its CNMV
     * on a second tunnel; [A] taken back, its modes 7 to 12 combined, the site tunnel made active again: the refresh shows
     * [A]'s kept CNMV, and the structure's column list is that chart's own columns (it was [A, B]'s chart's).
     */
    @Test
    public void c1KeptCnmvShownByTheRefreshHasItsOwnColumns() throws Exception {
        NMATopComponent w = window();
        try {
            Structure s = open1t3r("takeback_c1");
            computeModesInTheWindow(w, s, 0, 1);
            NMAResult ab = NetworkFixture.latest().get(s);
            trajectoryChainsFollowNewModes(w, s);
            Tunnel site = siteTunnel(s);
            List<Vector4f> part = new ArrayList<>();
            for (Vector4f v : site.getTunnelSnapshotById(0).getSpheres().subList(0, 6)) {
                part.add(new Vector4f(v));
            }
            Tunnel second = NetworkFixture.tunnel(s, "tun_1t3r_second", part);
            second.setTunnelResult(site.getTunnelResult());
            SwingUtilities.invokeAndWait(() -> nma.setActiveTunnel(site, true));
            computeModesInTheWindow(w, s, 0);
            NMAResult a = NetworkFixture.latest().get(s);
            trajectoryChainsFollowNewModes(w, s);
            cnmvOf(s, site, a);
            Object keptA = nma.getDataset(NMADataType.COMBINE);
            assertNotNull("[A]'s CNMV shown", keptA);
            computeModesInTheWindow(w, s, 0, 1);
            SwingUtilities.invokeAndWait(() -> nma.setActiveTunnel(second, true));
            ChartStopTest.waitForCharts();
            cnmvOf(s, second, ab);
            Object shownAB = nma.getDataset(NMADataType.COMBINE);
            assertTrue("[A, B]'s CNMV shown on the second tunnel", shownAB != null && shownAB != keptA);
            computeModesInTheWindow(w, s, 0);
            assertSame("[A]'s kept modes taken back", a, NetworkFixture.latest().get(s));
            sixOf(s, a);
            ChartStopTest.waitForCharts();
            SwingUtilities.invokeAndWait(() -> nma.setActiveTunnel(site, true));
            ChartStopTest.waitForCharts();
            flushScreen();
            Object shown = nma.getDataset(NMADataType.COMBINE);
            List<cz.caver.nma.model.NMACombination> columns = NMAController.getNMACombinationListByStruct(s);
            String outcome = "shown " + (shown == keptA ? "[A]'s kept CNMV" : shown == null ? "none" : shown == shownAB ? "[A, B]'s" : "another")
                    + "|columns " + (columns == null ? "none, 0" : (sameColumns(columns, shown) ? "its own"
                            : sameColumns(columns, shownAB) ? "[A, B]'s chart's" : "not its own") + ", " + columns.size());
            print("c1", s, outcome);
            assertEquals("the refreshed CNMV and its columns (" + outcome + ")", "shown [A]'s kept CNMV|columns its own",
                    outcome.substring(0, outcome.lastIndexOf(',')));
        } finally {
            retire(w);
        }
    }

    /** Modes 7 to 12 of the given modes combined, then the CNMV window's Compute on the tunnel, to its end. */
    private static void cnmvOf(Structure s, Tunnel t, NMAResult modes) throws Exception {
        sixOf(s, modes);
        nma.setCnmvChartAmplitude(ChartStopTest.CNMV_AMPLITUDE);
        nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        nma.testModeExploration(s, true);
        ChartStopTest.settle(nma.computeCompositionChart_2(modes, t));
    }

    private static void sixOf(Structure s, NMAResult modes) {
        nma.removeActiveCombination(s, true);
        List<NMA> six = new ArrayList<>();
        for (int m = 7; m <= 12; m++) {
            six.add(NetworkFixture.mode(modes, m));
        }
        nma.addModeInActiveCombinationOrCreate(s, six);
    }

    /** Whether the column list is the chart's columns: its items' combinations, each once, in order, the same objects. */
    private static boolean sameColumns(List<cz.caver.nma.model.NMACombination> columns, Object chart) {
        if (!(chart instanceof cz.caver.nma.NMADataset)) {
            return false;
        }
        List<Object> own = new ArrayList<>();
        java.util.Set<Object> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (Object item : ((cz.caver.nma.NMADataset) chart).getDataItems()) {
            Object c = item instanceof cz.caver.nma.NMADataItem ? ((cz.caver.nma.NMADataItem) item).getModeCombination() : null;
            if (c != null && seen.add(c)) {
                own.add(c);
            }
        }
        if (own.size() != columns.size()) {
            return false;
        }
        for (int i = 0; i < own.size(); i++) {
            if (own.get(i) != columns.get(i)) {
                return false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- A4, the other works built on the trajectory chains

    /** A4: after the take-back, the NMA window's Compute Trajectories on modes 7 to 12: no failure, on [A, B]'s C-alpha atoms. */
    @Test
    public void a4ComputeTrajectoriesAfterAChainSetTakenBack() throws Exception {
        NMATopComponent w = window();
        try {
            Structure s = open1t3r("takeback_a4t");
            takenBack(w, s, "a4t");
            int severe = SEVERE.size();
            int provenance = lines("[CONFORMER_PROVENANCE] structure=" + s.getName());
            ChartStopTest.settle(nma.computeTraj(s));
            ChartStopTest.waitForCharts();
            flushScreen();
            String outcome = work(s, severe) + "|frames " + s.getSnapshotCount() + "|" + lastProvenance(s, provenance);
            print("a4 Compute Trajectories", s, outcome);
            assertEquals("Compute Trajectories after the take-back (" + outcome + ")", "no failure, swept on 198 of 198 C-alpha atoms",
                    sweptOn(outcome, s));
        } finally {
            retire(w);
        }
    }

    /** A4: after the take-back, a CNMV column selected and the conformer trajectory: no failure, on [A, B]'s C-alpha atoms. */
    @Test
    public void a4ConformerAfterAChainSetTakenBack() throws Exception {
        NMATopComponent w = window();
        try {
            Structure s = open1t3r("takeback_a4c");
            takenBack(w, s, "a4c");
            cz.caver.nma.model.NMACombination combination = nma.getActiveCombinationByStruct(s);
            cz.caver.nma.model.NMACombination column = new cz.caver.nma.model.NMACombination(-1, s,
                    new java.util.LinkedHashSet<>(combination.getNmaSet()), java.awt.Color.GRAY);
            List<Float> phases = new ArrayList<>();
            for (int k = 0; k < combination.getNmaSet().size(); k++) {
                phases.add(k % 2 == 0 ? 1f : -1f);
            }
            column.setPhases(phases);
            nma.setActiveCnmvPhaseSelection(column);
            int severe = SEVERE.size();
            int provenance = lines("[CONFORMER_PROVENANCE] structure=" + s.getName());
            ChartStopTest.settle(nma.computeCombineTrajFromChart());
            ChartStopTest.waitForCharts();
            flushScreen();
            String outcome = work(s, severe) + "|frames " + s.getSnapshotCount() + "|" + lastProvenance(s, provenance);
            print("a4 conformer", s, outcome);
            assertEquals("the conformer after the take-back (" + outcome + ")", "no failure, swept on 198 of 198 C-alpha atoms",
                    sweptOn(outcome, s));
        } finally {
            retire(w);
        }
    }

    /** A4: after the take-back, the phase-scan batch (sign scan) on the selected structure: every combination swept, no failure. */
    @Test
    public void a4SignScanAfterAChainSetTakenBack() throws Exception {
        NMATopComponent w = window();
        try {
            Structure s = open1t3r("takeback_a4s");
            takenBack(w, s, "a4s");
            int severe = SEVERE.size();
            // the batch's lines, on its own logger
            List<String> batchLines = new CopyOnWriteArrayList<>();
            Handler batchLog = new Handler() {
                @Override
                public void publish(LogRecord r) {
                    batchLines.add(String.valueOf(r.getMessage()));
                }

                @Override
                public void flush() {
                }

                @Override
                public void close() {
                }
            };
            Logger.getLogger("NMAnalyst.SignScan").addHandler(batchLog);
            try {
                cz.caver.nma.batch.SignScanBatch.BatchRun run = new cz.caver.nma.batch.SignScanBatch.BatchRun();
                java.io.File root = new java.io.File(RoundTrip.folder("takeback_a4s"), "batch");
                org.openide.util.RequestProcessor.Task task = cz.caver.nma.batch.SignScanBatch.submit(root, null, run);
                assertTrue("the batch ended within ten minutes", task.waitFinished(600_000));
                ChartStopTest.waitForCharts();
            } finally {
                Logger.getLogger("NMAnalyst.SignScan").removeHandler(batchLog);
            }
            String outcome = work(s, severe) + "|begun " + batchLines.stream().filter(l -> l.startsWith("SIGNSCAN_BEGIN structure=" + s.getName() + " ")).count()
                    + "|ended with 32 passed, 0 failed " + batchLines.stream().filter(l -> l.startsWith("SIGNSCAN_END passed=32 failed=0")).count();
            print("a4 sign scan", s, outcome);
            assertEquals("the sign scan after the take-back (" + outcome + ")", "no failure|begun 1|ended with 32 passed, 0 failed 1",
                    outcome);
        } finally {
            retire(w);
        }
    }

    /** A4: after the take-back, Suggest (Combination, Automatic) on the site tunnel: no failure, over [A, B]'s modes. */
    @Test
    public void a4SuggestAfterAChainSetTakenBack() throws Exception {
        NMATopComponent w = window();
        try {
            Structure s = open1t3r("takeback_a4g");
            Tunnel t = takenBack(w, s, "a4g");
            NMAResult ab = NetworkFixture.latest().get(s);
            int severe = SEVERE.size();
            int processing = lines("Composition suggestion: processing");
            nma.setAmplitude2SliderValue(5f);
            nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
            nma.testModeExploration(s, false);
            ChartStopTest.settle(nma.suggestCompositionChartTunnelSecure(ab, t, new cz.caver.nma.computation.SuggestionSettings.Builder()
                    .algorithmMode(cz.caver.nma.computation.SuggestionSettings.AlgorithmMode.AUTOMATIC).build()));
            ChartStopTest.waitForCharts();
            String over = processing < lines("Composition suggestion: processing") ? lastLine("Composition suggestion: processing")
                    : "no processing line";
            String outcome = work(s, severe) + "|" + over.substring(over.indexOf("processing") < 0 ? 0 : over.indexOf("processing"));
            print("a4 Suggest", s, outcome);
            int vibrational = ab.getNMAs().getNMAList().size() - 6;
            assertEquals("the Suggest after the take-back (" + outcome + ")", "no failure|processing " + vibrational + " modes",
                    outcome);
        } finally {
            retire(w);
        }
    }

    /**
     * M2: after the take-back, Suggest's mode overlap (Enhance selected mode, on mode 7) and the minimized trajectory's
     * projection (build_gProj) read [A, B]'s own residue masses: their results equal, bit for bit, those of a session
     * that computed [A, B] alone. Read with the masses of the set computed last ([A]), chain B's nodes fall to the
     * default mass and both differ.
     */
    @Test
    public void m2SuggestOverlapAndProjectionAfterATakeBackReadTheSetsMasses() throws Exception {
        NMATopComponent w = window();
        String back;
        String alone;
        try {
            Structure s = open1t3r("takeback_m2");
            Tunnel t = takenBack(w, s, "m2");
            back = overlapAndProjection(s, t, NetworkFixture.latest().get(s));
            print("m2 [A, B] taken back", s, back);
            NetworkFixture.close(s);
            ChartStopTest.waitForCharts();
            Structure f = open1t3r("takeback_m2f");
            computeModesInTheWindow(w, f, 0, 1);
            NMAResult ab = NetworkFixture.latest().get(f);
            trajectoryChainsFollowNewModes(w, f);
            Tunnel tf = siteTunnel(f);
            SwingUtilities.invokeAndWait(() -> nma.setActiveTunnel(tf, true));
            charted(f, tf, ab);
            alone = overlapAndProjection(f, tf, ab);
            print("m2 [A, B] computed alone", f, alone);
        } finally {
            retire(w);
        }
        assertEquals("Suggest's overlap and the projection after the take-back, against [A, B] computed alone", alone, back);
    }

    /**
     * F4 (apply 256's review): a Suggest Modes (Enhance selected mode, on mode 7) running on [A, B]'s modes while the
     * window takes [A] back keeps no ranking for [A]: afterwards the tunnel's ranking for mode 7 is nothing, or, bit for
     * bit, that of a session that computed [A] alone. The Suggest is held before its loop over the modes (suggest.modes)
     * until the take-back has ended.
     */
    @Test
    public void f4SuggestRunningAcrossATakeBackKeepsNoRankingForTheOtherSet() throws Exception {
        NMATopComponent w = window();
        String kept;
        String alone;
        try {
            Structure s = open1t3r("takeback_f4");
            Tunnel t = takenBack(w, s, "f4");
            NMAResult ab = NetworkFixture.latest().get(s);
            NMA seven = NetworkFixture.mode(ab, 7);
            nma.setActiveModeByStruct(s, seven, false);
            nma.testModeExploration(s, false);
            cz.caver.nma.computation.SafePoints.Hold held = cz.caver.nma.computation.SafePoints.hold("suggest.modes", s.getName());
            java.util.concurrent.Future<Void> run = null;
            boolean ended;
            String before = suggestLines(s);
            int discarded = lines("(another chain set taken back) - results discarded");
            int told = AsyncTrackingTest.RecordingDialogs.MESSAGES.size();
            try {
                run = nma.suggestEnhanceChartTunnelSecure(ab, null, t);
                assertTrue("Suggest Modes on [A, B] reached its loop over the modes", held.awaitReached(120));
                ended = clickComputeModes(w, s, 60, 0);
                if (ended) {
                    // the user picks mode 7 again, now [A]'s, while the Suggest still runs
                    NMAResult takenA = NetworkFixture.latest().get(s);
                    nma.setActiveModeByStruct(s, NetworkFixture.mode(takenA, 7), false);
                }
            } finally {
                held.release();
            }
            assertTrue("the take-back of [A] ended while the Suggest was held", ended);
            try {
                run.get(300, java.util.concurrent.TimeUnit.SECONDS);
            } catch (java.util.concurrent.ExecutionException | java.util.concurrent.CancellationException over) {
                // a run that is discarded may end so
            }
            ChartStopTest.waitForCharts();
            flushScreen();
            NMAResult a = NetworkFixture.latest().get(s);
            assertTrue("[A]'s kept modes are the latest after the take-back", a != null && a != ab
                    && label(a.getNMAs().getComputedForChainList()).equals("A"));
            NMA active = nma.getActiveModeByStruct(s);
            kept = overlaps(nma.getEnhancementResult(s, t.getInternalId(), seven.getNumber()));
            String tells = tellings(told);
            print("f4 kept after the take-back (active mode " + (active == null ? "none" : active.getNumber() + " of "
                    + (active == NetworkFixture.mode(a, 7) ? "[A]" : "another set")) + "; Suggest lines before "
                    + before + ", after " + suggestLines(s) + "; told: " + tells + ")", s, kept);
            assertEquals("the run ended at its check for another chain set's modes, once", discarded + 1,
                    lines("(another chain set taken back) - results discarded"));
            assertTrue("the user is told that the run's result was dropped (" + tells + ")",
                    tells.contains("Modes Changed") || tells.contains("modes changed"));
            NetworkFixture.close(s);
            ChartStopTest.waitForCharts();
            Structure f = open1t3r("takeback_f4a");
            computeModesInTheWindow(w, f, 0);
            NMAResult fa = NetworkFixture.latest().get(f);
            trajectoryChainsFollowNewModes(w, f);
            Tunnel tf = siteTunnel(f);
            SwingUtilities.invokeAndWait(() -> nma.setActiveTunnel(tf, true));
            charted(f, tf, fa);
            NMA sevenAlone = NetworkFixture.mode(fa, 7);
            nma.setActiveModeByStruct(f, sevenAlone, false);
            nma.testModeExploration(f, false);
            nma.suggestEnhanceChartTunnelSecure(fa, null, tf).get(300, java.util.concurrent.TimeUnit.SECONDS);
            ChartStopTest.waitForCharts();
            alone = overlaps(nma.getEnhancementResult(f, tf.getInternalId(), sevenAlone.getNumber()));
            print("f4 [A] computed alone (Suggest lines " + suggestLines(f) + ")", f, alone);
        } finally {
            cz.caver.nma.computation.SafePoints.clear();
            retire(w);
        }
        assertTrue("the control: Suggest Modes on [A] computed alone keeps its ranking", !alone.equals("nothing kept"));
        assertTrue("after the take-back, what is kept for mode 7 (" + kept + ") is nothing or [A] alone's (" + alone + ")",
                kept.equals("nothing kept") || kept.equals(alone));
    }

    /**
     * F4 for the other Suggest (Suggest mode ranking, Automatic as the window's default, on the site tunnel): one running on [A, B]'s modes
     * while the window takes [A] back keeps no ranking for [A]: afterwards the tunnel's ranking is nothing, or, bit for
     * bit, that of a session that computed [A] alone. Held at suggest.tier1 until the take-back has ended.
     */
    @Test
    public void f4bSuggestModeRankingAcrossATakeBackKeepsNoRankingForTheOtherSet() throws Exception {
        NMATopComponent w = window();
        String kept;
        String alone;
        try {
            Structure s = open1t3r("takeback_f4b");
            Tunnel t = takenBack(w, s, "f4b");
            NMAResult ab = NetworkFixture.latest().get(s);
            nma.setAmplitude2SliderValue(5f);
            nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
            nma.testModeExploration(s, false);
            cz.caver.nma.computation.SafePoints.Hold held = cz.caver.nma.computation.SafePoints.hold("suggest.tier1", s.getName());
            java.util.concurrent.Future<Void> run = null;
            boolean ended;
            int discarded = lines("(another chain set taken back) - results discarded");
            int told = AsyncTrackingTest.RecordingDialogs.MESSAGES.size();
            try {
                run = nma.suggestCompositionChartTunnelSecure(ab, t, automatic());
                assertTrue("Suggest mode ranking on [A, B] reached its step after the maps", held.awaitReached(120));
                ended = clickComputeModes(w, s, 60, 0);
            } finally {
                held.release();
            }
            assertTrue("the take-back of [A] ended while the Suggest was held", ended);
            try {
                run.get(300, java.util.concurrent.TimeUnit.SECONDS);
            } catch (java.util.concurrent.ExecutionException | java.util.concurrent.CancellationException over) {
                // a run that is discarded may end so
            }
            ChartStopTest.waitForCharts();
            flushScreen();
            NMAResult a = NetworkFixture.latest().get(s);
            assertTrue("[A]'s kept modes are the latest after the take-back", a != null && a != ab
                    && label(a.getNMAs().getComputedForChainList()).equals("A"));
            kept = ranking(nma.getSuggestionResult(s, t.getInternalId()));
            String tells = tellings(told);
            print("f4b kept after the take-back (told: " + tells + ")", s, kept);
            assertEquals("the run ended at its check for another chain set's modes, once", discarded + 1,
                    lines("(another chain set taken back) - results discarded"));
            assertTrue("the user is told that the run's result was dropped (" + tells + ")",
                    tells.contains("Modes Changed") || tells.contains("modes changed"));
            NetworkFixture.close(s);
            ChartStopTest.waitForCharts();
            Structure f = open1t3r("takeback_f4ba");
            computeModesInTheWindow(w, f, 0);
            NMAResult fa = NetworkFixture.latest().get(f);
            trajectoryChainsFollowNewModes(w, f);
            Tunnel tf = siteTunnel(f);
            SwingUtilities.invokeAndWait(() -> nma.setActiveTunnel(tf, true));
            charted(f, tf, fa);
            nma.setAmplitude2SliderValue(5f);
            nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
            nma.testModeExploration(f, false);
            nma.suggestCompositionChartTunnelSecure(fa, tf, automatic()).get(300, java.util.concurrent.TimeUnit.SECONDS);
            ChartStopTest.waitForCharts();
            alone = ranking(nma.getSuggestionResult(f, tf.getInternalId()));
            print("f4b [A] computed alone", f, alone);
        } finally {
            cz.caver.nma.computation.SafePoints.clear();
            retire(w);
        }
        assertTrue("the control: Suggest mode ranking on [A] computed alone keeps its ranking", !alone.equals("nothing kept"));
        assertTrue("after the take-back, the tunnel's ranking (" + kept + ") is nothing or [A] alone's (" + alone + ")",
                kept.equals("nothing kept") || kept.equals(alone));
    }

    private static cz.caver.nma.computation.SuggestionSettings automatic() {
        return new cz.caver.nma.computation.SuggestionSettings.Builder()
                .algorithmMode(cz.caver.nma.computation.SuggestionSettings.AlgorithmMode.AUTOMATIC).build();
    }

    /** A kept Suggest mode ranking as its modes' numbers and values' bits, digested; or "nothing kept". */
    private static String ranking(cz.caver.nma.SuggestionResult r) throws Exception {
        java.util.Map<NMA, Double> ranked = r == null ? null : r.getRankedModesAsLinkedHashMap();
        if (ranked == null || ranked.isEmpty()) {
            return "nothing kept";
        }
        StringBuilder text = new StringBuilder();
        for (java.util.Map.Entry<NMA, Double> e : ranked.entrySet()) {
            text.append(e.getKey().getNumber()).append(':').append(Double.doubleToLongBits(e.getValue())).append(';');
        }
        return ranked.size() + " modes " + digest(text);
    }

    /** The messages the recording dialog displayer was given since the count given, joined; "none" when none. */
    private static String tellings(int since) {
        List<String> all = AsyncTrackingTest.RecordingDialogs.MESSAGES;
        if (all.size() <= since) {
            return "none";
        }
        return String.join(" / ", all.subList(since, all.size())).replace('\n', ' ');
    }

    /** The Suggest's own log lines so far, counted: stored for this structure, and each way it discards or stops. */
    private static String suggestLines(Structure s) {
        return "stored " + lines("Stored enhancement result for " + s.getName() + ",")
                + " mode-changed " + lines("Active mode changed during enhancement suggestion")
                + " tunnel-changed " + lines("Active tunnel changed during enhancement suggestion")
                + " cancelled " + (lines("Enhancement suggestion cancelled") + lines("Enhancement computation cancelled"))
                + " no-exploration " + lines("Cannot compute enhancement suggestions");
    }

    /** A kept Enhance ranking as its modes' numbers and values' bits, digested; or "nothing kept". */
    private static String overlaps(cz.caver.nma.EnhancementResult r) throws Exception {
        if (r == null || r.getRankedModes() == null || r.getRankedModes().isEmpty()) {
            return "nothing kept";
        }
        StringBuilder text = new StringBuilder();
        for (java.util.Map.Entry<NMA, Double> e : r.getRankedModes().entrySet()) {
            text.append(e.getKey().getNumber()).append(':').append(Double.doubleToLongBits(e.getValue())).append(';');
        }
        return r.getRankedModes().size() + " modes " + digest(text);
    }

    /**
     * Suggest's Enhance on mode 7 (its ranked overlaps, each mode's number and value's bits) and build_gProj on a fixed g
     * and ten fixed vectors over the structure's residues (every value's bits): counts and a digest of each.
     */
    private static String overlapAndProjection(Structure s, Tunnel t, NMAResult modes) throws Exception {
        NMA seven = NetworkFixture.mode(modes, 7);
        nma.setActiveModeByStruct(s, seven, false);
        nma.testModeExploration(s, false);
        nma.suggestEnhanceChartTunnelSecure(modes, null, t).get(300, java.util.concurrent.TimeUnit.SECONDS);
        ChartStopTest.waitForCharts();
        cz.caver.nma.EnhancementResult r = nma.getEnhancementResult(s, t.getInternalId(), seven.getNumber());
        assertTrue("Suggest Modes gave its ranking on " + s.getName(), r != null && !r.getRankedModes().isEmpty());
        StringBuilder overlaps = new StringBuilder();
        if (r != null) {
            for (java.util.Map.Entry<NMA, Double> e : r.getRankedModes().entrySet()) {
                overlaps.append(e.getKey().getNumber()).append(':').append(Double.doubleToLongBits(e.getValue())).append(';');
            }
        }
        int n = 3 * (int) s.getAminoAcidResidues().stream().filter(x -> !x.isEmpty() && !x.isSolvent()).count();
        double[] g = new double[n];
        double[][] vectors = new double[n][10];
        for (int i = 0; i < n; i++) {
            g[i] = Math.sin(i * 0.37) + 1;
            for (int j = 0; j < 10; j++) {
                vectors[i][j] = Math.cos((i + 1) * (j + 1) * 0.013);
            }
        }
        double[][] projection = nma.build_gProj(s, g, vectors);
        StringBuilder bits = new StringBuilder();
        for (double[] row : projection) {
            for (double v : row) {
                bits.append(Double.doubleToLongBits(v)).append(',');
            }
        }
        return "overlap " + (r == null ? "none" : r.getRankedModes().size() + " modes " + digest(overlaps)) + "|projection "
                + projection.length + "x" + (projection.length == 0 ? 0 : projection[0].length) + " " + digest(bits);
    }

    private static String digest(CharSequence text) throws Exception {
        byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest(text.toString().getBytes("UTF-8"));
        StringBuilder hex = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            hex.append(String.format("%02x", d[i]));
        }
        return hex.toString();
    }

    /** "no failure", or the work's first SEVERE record since the given count (its stale context named). */
    private static String work(Structure s, int severe) {
        List<String> failures = new ArrayList<>(SEVERE.subList(severe, SEVERE.size()));
        return failures.isEmpty() ? "no failure" : "failure " + failures.size() + " " + shortened(failures.get(0));
    }

    /** The structure's last [CONFORMER_PROVENANCE] line since the given count: its modes and C-alpha atoms. */
    private static String lastProvenance(Structure s, int before) {
        String fragment = "[CONFORMER_PROVENANCE] structure=" + s.getName();
        if (lines(fragment) <= before) {
            return "no provenance line";
        }
        String line = lastLine(fragment);
        int m = line.indexOf(" modes=");
        int c = line.indexOf(" calphas=");
        return (m < 0 ? "" : line.substring(m + 1, line.indexOf(" M=", m) < 0 ? line.length() : line.indexOf(" M=", m)))
                + (c < 0 ? "" : " " + line.substring(c + 1, line.indexOf(' ', c + 1) < 0 ? line.length() : line.indexOf(' ', c + 1)));
    }

    /** "no failure, swept on N of M C-alpha atoms", from a work's outcome. */
    private static String sweptOn(String outcome, Structure s) {
        int c = outcome.indexOf("calphas=");
        String calphas = c < 0 ? "none" : outcome.substring(c + 8).trim();
        String[] parts = calphas.split("/");
        return outcome.substring(0, outcome.indexOf('|')) + ", swept on " + (parts.length == 2 ? parts[0] + " of " + parts[1] : calphas)
                + " C-alpha atoms";
    }

    private static String lastLine(String fragment) {
        String[] all = RoundTrip.linesWith(fragment).split("\n");
        return all[all.length - 1];
    }

    // ---------------------------------------------------------------- what the cases do, as the application does it

    /** outp (a case-study conformer, one chain) opened, heard by the selection controller, made the selected structure. */
    private static Structure openOutp(String name) throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), name);
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, s));
        SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(s));
        return s;
    }

    /** The case study's tunnel of a conformer, made active on the screen's thread. */
    private static Tunnel caseStudyTunnel(Structure s) throws Exception {
        Tunnel t = ReferenceNetData.caseStudyTunnel(s);
        t.setTunnelResult(new com.caversoft.tunnel.model.TunnelResult());
        SwingUtilities.invokeAndWait(() -> nma.setActiveTunnel(t, true));
        return t;
    }

    /** Reopens a saved workspace as the application does, the NMA controller listening (ChartStopTest's way). */
    private static boolean reopen(java.io.File cws) throws Exception {
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(nma);
        RoundTrip.workspace.addWorkspaceListener(nma);
        RoundTrip.workspace.addWorkspaceDataListener(nma);
        RoundTrip.workspace.addWorkspaceStateListener(nma);
        try {
            java.util.concurrent.ExecutorService loader = java.util.concurrent.Executors.newSingleThreadExecutor();
            try {
                return loader.submit(() -> RoundTrip.workspace.load(cws)).get(300, java.util.concurrent.TimeUnit.SECONDS);
            } finally {
                loader.shutdown();
            }
        } finally {
            RoundTrip.structures.removeStructureListener(nma);
            RoundTrip.workspace.removeWorkspaceListener(nma);
            RoundTrip.workspace.removeWorkspaceDataListener(nma);
            RoundTrip.workspace.removeWorkspaceStateListener(nma);
        }
    }

    /**
     * The journey to a take-back, as a user walks it (apply 253's G4): [A, B] computed by the window, the site tunnel
     * made active, modes 7 to 12 charted (SNMV, CNMV); [A] computed and charted; [A, B] taken back by the window and
     * charted again. Returns the tunnel; [A, B]'s kept modes are the latest.
     */
    private static Tunnel takenBack(NMATopComponent w, Structure s, String which) throws Exception {
        computeModesInTheWindow(w, s, 0, 1);
        NMAResult ab = NetworkFixture.latest().get(s);
        trajectoryChainsFollowNewModes(w, s);
        Tunnel t = siteTunnel(s);
        SwingUtilities.invokeAndWait(() -> nma.setActiveTunnel(t, true));
        charted(s, t, ab);
        print(which + " [A, B] computed and charted", s, "");
        computeModesInTheWindow(w, s, 0);
        NMAResult a = NetworkFixture.latest().get(s);
        assertTrue("[A]'s modes computed", a != null && a != ab);
        trajectoryChainsFollowNewModes(w, s);
        charted(s, t, a);
        print(which + " [A] computed and charted", s, "");
        computeModesInTheWindow(w, s, 0, 1);
        assertSame("[A, B]'s kept modes taken back", ab, NetworkFixture.latest().get(s));
        charted(s, t, ab);
        print(which + " [A, B] taken back and charted", s, "");
        return t;
    }

    /**
     * The window's trajectory chain list after newly computed modes: every chain of the new modes ticked, the window's own
     * step (refreshDefaultSelectionChainList, which its nmaResultAdded makes in the application once the list holds the
     * new modes' chains; a test JVM's window never reaches it, its list having no selection). In the application the
     * trajectory chains follow new modes so (apply 253: a ranking after a fresh [A, B] computation ran, 32 rows).
     */
    private static void trajectoryChainsFollowNewModes(NMATopComponent w, Structure s) throws Exception {
        Method step = NMATopComponent.class.getDeclaredMethod("refreshDefaultSelectionChainList", Structure.class, boolean.class);
        step.setAccessible(true);
        AtomicReference<Exception> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                step.invoke(w, s, false);
            } catch (Exception e) {
                failed.set(e);
            }
        });
        if (failed.get() != null) {
            throw failed.get();
        }
        flushScreen();
        NMAResult latest = NetworkFixture.latest().get(s);
        List<Chain> trajectory = nma.getActiveChainListByStruct(s);
        assertEquals("the trajectory chains follow the new modes",
                label(latest.getNMAs().getComputedForChainList()),
                trajectory == null ? "none" : label(trajectory.stream().map(Chain::getIdentifier).collect(Collectors.toList())));
    }

    /** 1T3R opened with chain A ticked, heard by the selection controller, made the selected structure. */
    private static Structure open1t3r(String name) throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, s));
        SwingUtilities.invokeAndWait(() -> RoundTrip.structures.setActiveStructure(s));
        return s;
    }

    /** Modes 7 to 12 of the given modes combined, then the SNMV window's Compute and the CNMV window's, each to its end. */
    private static void charted(Structure s, Tunnel t, NMAResult modes) throws Exception {
        nma.removeActiveCombination(s, true);
        List<NMA> six = new ArrayList<>();
        for (int m = 7; m <= 12; m++) {
            six.add(NetworkFixture.mode(modes, m));
        }
        nma.addModeInActiveCombinationOrCreate(s, six);
        nma.setAmplitude2SliderValue(ChartStopTest.SNMV_AMPLITUDE);
        nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        nma.testModeExploration(s, false);
        ChartStopTest.settle(nma.computeLocalSpheresChart(modes, t, false, false, false, false, false));
        nma.setCnmvChartAmplitude(ChartStopTest.CNMV_AMPLITUDE);
        nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        nma.testModeExploration(s, true);
        ChartStopTest.settle(nma.computeCompositionChart_2(modes, t));
    }

    /**
     * Rank by Gate Opening on the structure's active combination, as the CNMV window's button submits it, to its end.
     * Returns what it gave: stamped or not, its rows, the "context is stale" lines and the failures it logged.
     */
    private static String rank(Structure s, Tunnel t) throws Exception {
        int stale = lines("ModeTrajectory context is stale");
        int mismatch = lines("Context validation failed");
        int severe = SEVERE.size();
        cz.caver.nma.batch.SignScanBatch.RankingRun run = new cz.caver.nma.batch.SignScanBatch.RankingRun();
        org.openide.util.RequestProcessor.Task task = cz.caver.nma.batch.SignScanBatch.submitRanking(nma, s, t,
                nma.getActiveCombinationByStruct(s), null, run);
        assertTrue("the ranking ended within five minutes", task.waitFinished(300_000));
        ChartStopTest.waitForCharts();
        cz.caver.nma.GateScanTable table = nma.getGateScanTableByStruct(s);
        List<String> failures = new ArrayList<>(SEVERE.subList(severe, SEVERE.size()));
        long staleFailures = failures.stream().filter(f -> f.contains("ModeTrajectory context is stale")).count();
        return (run.isStamped() ? "stamped" : "not stamped") + "|rows " + (table == null ? "none" : table.getRows().size())
                + "|stale " + (lines("ModeTrajectory context is stale") - stale + staleFailures)
                + "|mismatch " + (lines("Context validation failed") - mismatch)
                + "|failures " + failures.size() + (failures.isEmpty() ? "" : " " + shortened(failures.get(0)));
    }

    /** A ranking's outcome read as one sentence: stamped, no stale context and no failure, or what went wrong. */
    private static String verdict(String ranked) {
        boolean stamped = ranked.startsWith("stamped|");
        boolean fresh = ranked.contains("|stale 0|");
        boolean clean = ranked.contains("|failures 0");
        return stamped && fresh && clean ? "stamped, no stale context, no failure"
                : (stamped ? "stamped" : "not stamped") + (fresh ? "" : ", stale context") + (clean ? "" : ", a failure");
    }

    /** The NMA window, made on the screen's thread, and found by the controller as the application finds it. */
    private static NMATopComponent window() throws Exception {
        AtomicReference<Object> made = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                made.set(new NMATopComponent());
            } catch (Throwable t) {
                made.set(t);
            }
        });
        if (made.get() instanceof Throwable) {
            throw new AssertionError("the NMA window could not be made", (Throwable) made.get());
        }
        NMATopComponent w = (NMATopComponent) made.get();
        StubWindowManager.NMA_TOP_COMPONENT = w;
        // opened, as the user's window is: its own opening step on the screen's thread, then isOpened() holds
        StubWindowManager.NMA_TOP_COMPONENT_OPENED = true;
        Method opened = NMATopComponent.class.getDeclaredMethod("componentOpened");
        opened.setAccessible(true);
        AtomicReference<Exception> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                opened.invoke(w);
            } catch (Exception e) {
                failed.set(e);
            }
        });
        if (failed.get() != null) {
            throw failed.get();
        }
        flushScreen();
        return w;
    }

    /** The window closed (its own closing step), no longer found, off the shared controllers, the screen's thread idle. */
    private static void retire(NMATopComponent w) throws Exception {
        try {
            SwingUtilities.invokeAndWait(w::componentClosed);
        } finally {
            StubWindowManager.NMA_TOP_COMPONENT_OPENED = false;
            StubWindowManager.NMA_TOP_COMPONENT = null;
            BatchEndWindowTrajectoryTest.retire(w);
            flushScreen();
        }
    }

    /** When the window's Compute Modes was last clicked (it refuses a click within 500 ms of the last). */
    private static long lastClick;

    /**
     * The chain boxes ticked and the window's Compute Modes clicked, as its button runs it (kept modes taken back, or
     * modes computed, then their fluctuations); returns once its panel is no longer busy and the charts are idle.
     */
    private static void computeModesInTheWindow(NMATopComponent w, Structure s, Integer... ticked) throws Exception {
        clickComputeModes(w, s, 300, ticked);
        assertTrue("the window's Compute Modes ended within 300 s", !((Boolean) field(w, "panelBusy")));
        flushScreen();
        ChartStopTest.waitForCharts();
        flushScreen();
    }

    /**
     * The window's Compute Modes for the ticked chains, clicked as a user clicks it; waits at most the given seconds for
     * the window's own end (not for the charts: F4 holds a Suggest meanwhile). Returns whether the window ended.
     */
    private static boolean clickComputeModes(NMATopComponent w, Structure s, int seconds, Integer... ticked) throws Exception {
        long since = System.currentTimeMillis() - lastClick;
        if (since < 700) {
            Thread.sleep(700 - since);
        }
        lastClick = System.currentTimeMillis();
        java.util.Set<Integer> indices = new java.util.HashSet<>(java.util.Arrays.asList(ticked));
        SwingUtilities.invokeAndWait(() -> nma.setActiveSelectedChainCompSelListIndicesByStruct(s, indices, true));
        Method click = NMATopComponent.class.getDeclaredMethod("computeModesActionPerformed", java.awt.event.ActionEvent.class);
        click.setAccessible(true);
        AtomicReference<Exception> failed = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                click.invoke(w, (Object) null);
            } catch (Exception e) {
                failed.set(e);
            }
        });
        if (failed.get() != null) {
            throw failed.get();
        }
        waitUntil(() -> {
            try {
                return !((Boolean) field(w, "panelBusy"));
            } catch (Exception e) {
                return false;
            }
        }, seconds);
        flushScreen();
        return !((Boolean) field(w, "panelBusy"));
    }

    /** 1T3R's site tunnel: ten spheres of 2 A from the middle of the two Asp 25 CG atoms to that of the two Ile 50 CA atoms. */
    private static Tunnel siteTunnel(Structure s) {
        Vector3f from = midpoint(s, 25, "ASP", "CG");
        Vector3f to = midpoint(s, 50, "ILE", "CA");
        List<Vector4f> spheres = new ArrayList<>();
        for (int k = 0; k < 10; k++) {
            float f = k / 9f;
            spheres.add(new Vector4f(from.x + f * (to.x - from.x), from.y + f * (to.y - from.y), from.z + f * (to.z - from.z), 2f));
        }
        Tunnel t = NetworkFixture.tunnel(s, "tun_1t3r_site", spheres);
        t.setTunnelResult(new com.caversoft.tunnel.model.TunnelResult());
        return t;
    }

    private static Vector3f midpoint(Structure s, int number, String residue, String atom) {
        Vector3f sum = new Vector3f();
        int n = 0;
        for (Chain c : s.getChains()) {
            for (Residue r : c.getResidues()) {
                if (r.getSequenceNumber() == number && residue.equals(r.getIdentifier())) {
                    for (Atom a : r.getAtoms()) {
                        if (atom.equals(a.getName())) {
                            sum.add(a.getPosition(0));
                            n++;
                        }
                    }
                }
            }
        }
        assertTrue(residue + " " + number + " " + atom + " found in two chains (" + n + ")", n == 2);
        sum.scale(1f / n);
        return sum;
    }

    /** One line: the case, the structure's chain state (boxes, latest modes' chains, the window's trajectory chains). */
    private static void print(String which, Structure s, String what) throws Exception {
        NMAResult latest = NetworkFixture.latest().get(s);
        List<Chain> trajectory = nma.getActiveChainListByStruct(s);
        System.out.println("TAKEBACK|" + which + "|" + s.getName() + "|boxes " + label(NetworkFixture.chosenChains(s))
                + "|latest " + (latest == null ? "none" : label(latest.getNMAs().getComputedForChainList()))
                + "|trajectory chains " + (trajectory == null ? "none"
                        : label(trajectory.stream().map(Chain::getIdentifier).collect(Collectors.toList())))
                + "|" + what + "|dialogs " + DIALOGS.size());
    }

    private static String label(Collection<String> chains) {
        return chains == null ? "none" : String.join("+", new TreeSet<>(chains));
    }

    private static String shortened(String text) {
        String one = text.replace('\n', ' ');
        return one.length() > 200 ? one.substring(0, 200) : one;
    }

    private static int lines(String fragment) {
        return ChartStopTest.lines(fragment, null);
    }

    private static void flushScreen() throws Exception {
        for (int i = 0; i < 3; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
        }
    }

    private static void waitUntil(BooleanSupplier condition, int seconds) throws Exception {
        long end = System.currentTimeMillis() + seconds * 1000L;
        while (!condition.getAsBoolean() && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
    }

    private static Object field(Object target, String name) throws Exception {
        Class<?> c = target.getClass();
        while (c != null) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException up) {
                c = c.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }
}
