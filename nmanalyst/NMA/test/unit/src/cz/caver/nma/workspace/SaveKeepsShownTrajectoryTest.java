package cz.caver.nma.workspace;

import com.caversoft.loader.LoaderController;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.NMAController;
import cz.caver.nma.ShownTrajectory;
import cz.caver.nma.StubWindowManager;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * What is on screen after the reopen of a shown trajectory saved with the NMA window open, as in the application: mode
 * 7's trajectory shown on outp with its active tunnel, then the window's amplitude slider moved to 12.5 (a), or t3r's
 * trajectory of chains A and B shown, then a structure of one chain selected in the window (b); saved; reopened. By
 * apply 115's design the file keeps the window's amplitude and chains and the record alone decides the rebuild: the
 * reopened structure shows the frames shown before the save, its active tunnel the snapshots shown before the save, and
 * the reopened window trajectory holds the window's values of the save. Lines start with "SAVESHOWN|".
 */
public class SaveKeepsShownTrajectoryTest {

    private static NMATopComponent window;
    private static List<Object> members;

    @BeforeClass
    public static void install() throws Exception {
        BatchEndKeepsTrajectoryTest.install();
        members = TestWorkspace.registerAsTheApplicationDoes(RoundTrip.workspace, LoaderController.class,
                NMAController.class, TunnelController.class);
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
        window = (NMATopComponent) made.get();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        StubWindowManager.NMA_TOP_COMPONENT = null;
        BatchEndWindowTrajectoryTest.retire(window);
        BatchEndKeepsTrajectoryTest.uninstall();
    }

    @After
    public void release() throws Exception {
        StubWindowManager.NMA_TOP_COMPONENT = null;
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        forgetTheTunnels();
        RoundTrip.clearSession();
    }

    /** The tunnel sets made here leave the tunnel controller, as a later reopen would otherwise meet them. */
    @SuppressWarnings("unchecked")
    static void forgetTheTunnels() throws Exception {
        TunnelController tunnels = Lookup.getDefault().lookup(TunnelController.class);
        ((Map<Structure, List<TunnelResult>>) TunnelSetsSharingCaverIdTest.field(tunnels, "tunnelResults")).clear();
        tunnels.getActiveTunnelResults().clear();
        tunnels.clearActiveTunnels();
    }

    /** Every atom's position in every frame, in the structure's atom order (TrajectoryReopenRecordTest's, on this class's controller). */
    static List<Vector3f[]> frames(Structure s) {
        List<Vector3f[]> r = new ArrayList<>();
        int count = s.getSnapshotCount();
        for (com.caversoft.structure.primary.Atom a : s.getAtoms()) {
            Vector3f[] v = new Vector3f[count];
            for (int i = 0; i < count; i++) {
                Vector3f q = a.getPosition(i);
                v[i] = q == null ? null : new Vector3f(q);
            }
            r.add(v);
        }
        return r;
    }

    /** The largest distance between two sets of frames, atom by atom and frame by frame; NaN when they cannot be paired. */
    static double largest(List<Vector3f[]> a, List<Vector3f[]> b) {
        if (a.size() != b.size()) {
            return Double.NaN;
        }
        double largest = 0;
        for (int k = 0; k < a.size(); k++) {
            if (a.get(k).length != b.get(k).length) {
                return Double.NaN;
            }
            for (int f = 0; f < a.get(k).length; f++) {
                Vector3f x = a.get(k)[f], y = b.get(k)[f];
                if (x == null || y == null) {
                    if (x != y) {
                        return Double.NaN;
                    }
                    continue;
                }
                double dx = x.x - y.x, dy = x.y - y.y, dz = x.z - y.z;
                largest = Math.max(largest, Math.sqrt(dx * dx + dy * dy + dz * dz));
            }
        }
        return largest;
    }

    /** A tunnel's snapshots by snapshot id, each its spheres (centre and radius), copied. */
    static Map<Integer, List<Vector4f>> snapshots(Tunnel t) {
        Map<Integer, List<Vector4f>> r = new java.util.TreeMap<>();
        for (TunnelSnapshot ts : new ArrayList<>(t.getTunnelSnapshots())) {
            List<Vector4f> spheres = new ArrayList<>();
            for (Vector4f v : ts.getSpheres()) {
                spheres.add(new Vector4f(v));
            }
            r.put(ts.getSnapshotId(), spheres);
        }
        return r;
    }

    /** The largest difference of a sphere's centre or radius between two tunnels' snapshots; NaN when they cannot be paired. */
    static double largestSphere(Map<Integer, List<Vector4f>> a, Map<Integer, List<Vector4f>> b) {
        if (!a.keySet().equals(b.keySet())) {
            return Double.NaN;
        }
        double largest = 0;
        for (Integer id : a.keySet()) {
            List<Vector4f> x = a.get(id), y = b.get(id);
            if (x.size() != y.size()) {
                return Double.NaN;
            }
            for (int i = 0; i < x.size(); i++) {
                Vector4f u = x.get(i), v = y.get(i);
                double dx = u.x - v.x, dy = u.y - v.y, dz = u.z - v.z;
                largest = Math.max(largest, Math.max(Math.sqrt(dx * dx + dy * dy + dz * dz), Math.abs(u.w - v.w)));
            }
        }
        return largest;
    }

    static void record(String line) {
        System.out.println("SAVESHOWN|" + line);
    }

    static ShownTrajectory shown(Structure s) throws Exception {
        Field f = NMAController.class.getDeclaredField("shownTrajectoryByStruct");
        f.setAccessible(true);
        return (ShownTrajectory) ((Map<?, ?>) f.get(NetworkFixture.nma)).get(s);
    }

    @SuppressWarnings("unchecked")
    static boolean withMembers(java.util.concurrent.Callable<Boolean> step) throws Exception {
        RoundTrip.isolate();
        RoundTrip.workspace.removeWorkspaceListener(RoundTrip.loader);
        RoundTrip.workspace.removeWorkspaceDataListener(RoundTrip.loader);
        ((List<com.caversoft.tunnel.controller.TunnelListener>) TunnelSetsSharingCaverIdTest.field(
                Lookup.getDefault().lookup(TunnelController.class), "tunnelEventListeners")).removeIf(l -> l != NetworkFixture.nma);
        TestWorkspace.registerMembers(RoundTrip.workspace, members);
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        try {
            return step.call();
        } finally {
            RoundTrip.structures.removeStructureListener(NetworkFixture.nma);
            RoundTrip.isolate();
            RoundTrip.workspace.addWorkspaceListener(RoundTrip.loader);
            RoundTrip.workspace.addWorkspaceDataListener(RoundTrip.loader);
        }
    }

    /** Saved with the window as it is, closed, reopened with the window closed; the load's trajectory line for the structure. */
    static String saveAndReopen(String tag, String name) throws Exception {
        File cws = new File(RoundTrip.folder("saveshown/" + tag), tag + ".cws");
        int atSave = RoundTrip.log.lines.size();
        boolean saved = withMembers(() -> RoundTrip.workspace.save(cws, true, true));
        StubWindowManager.NMA_TOP_COMPONENT = null;
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        forgetTheTunnels();
        RoundTrip.clearSession();
        int from = RoundTrip.log.lines.size();
        String exit = "processTrajectory EXIT: " + name;
        int exits = AllStructureTunnelsTrajectoryTest.lines(exit);
        int nmaLoaded = AllStructureTunnelsTrajectoryTest.lines("(NMA load part) completed successfully");
        boolean loaded = withMembers(() -> {
            ExecutorService loader = Executors.newSingleThreadExecutor();
            try {
                return loader.submit(() -> RoundTrip.workspace.load(cws)).get(300, TimeUnit.SECONDS);
            } finally {
                loader.shutdown();
            }
        });
        String wanted = "processTrajectory: Associated/Created ModeTrajectory for " + name + " ";
        long end = System.currentTimeMillis() + 240_000;
        while (System.currentTimeMillis() < end && (AllStructureTunnelsTrajectoryTest.lines("(NMA load part) completed successfully") < nmaLoaded + 1
                || AllStructureTunnelsTrajectoryTest.lines(wanted) == 0)) {
            Thread.sleep(50);
        }
        // the load returns before its trajectory's processing ends on its own thread
        while (System.currentTimeMillis() < end && AllStructureTunnelsTrajectoryTest.lines(exit) < exits + 1) {
            Thread.sleep(50);
        }
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        assertTrue(tag + ": saved " + saved + ", reopened " + loaded, saved && loaded);
        String line = null;
        for (String l : new ArrayList<>(RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size()))) {
            if (l.contains(wanted)) {
                line = l.substring(l.indexOf("processTrajectory:"));
            }
        }
        int shownLines = 0;
        for (String l : new ArrayList<>(RoundTrip.log.lines.subList(atSave, RoundTrip.log.lines.size()))) {
            if ((l.contains("rajector") || (l.startsWith("ERROR") && !l.startsWith("ERROR|at ")) || l.startsWith("WARN"))
                    && !l.contains("JUMP_DIAG") && !l.contains("TRAJ_FRAME") && shownLines++ < 60) {
                record(tag + "|log| " + l);
            }
        }
        return line;
    }

    /** t3r, both chains, its modes and a trajectory set as the application makes them, selected; no tunnel. */
    static BatchEndKeepsTrajectoryTest.Prepared t3r() throws Exception {
        BatchEndKeepsTrajectoryTest.Prepared p = new BatchEndKeepsTrajectoryTest.Prepared();
        p.s = NetworkFixture.open(NetworkFixture.t3r(), "t3r");
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, p.s));
        p.result = NetworkFixture.modes(p.s);
        List<String> names = NetworkFixture.chosenChains(p.s);
        NetworkFixture.nma.getInitialPositionMapByStruct(p.s, 0);
        NetworkFixture.nma.setActiveChainListByStruct(p.s, p.s.getChains().stream().filter(c -> names.contains(c.getIdentifier()))
                .collect(java.util.stream.Collectors.toList()));
        NetworkFixture.nma.addActiveModeTrajectorySet(p.s, new cz.caver.nma.model.ModeTrajectory.Builder(p.s, null).chains(p.s.getChains()
                .stream().filter(c -> names.contains(c.getIdentifier())).collect(java.util.stream.Collectors.toList())).amplitude(5f).build());
        BatchEndWindowTrajectoryTest.select(p.s);
        return p;
    }

    /**
     * The case: mode 7 shown on the structure, then the window changed by the step given, saved and reopened. After the
     * reopen: the structure's frames are those shown before the save, within ShownTrajectory.REOPEN_TOLERANCE (0.001 A:
     * the reopen shows saved frames or rebuilds them from the record, and a rebuild's arithmetic may differ in the last
     * float bits; the design's own match rule); the active tunnel's snapshots are those shown before the save, within
     * the same tolerance; the base frame is the one shown; the reopened window trajectory holds the window's amplitude
     * and chains of the save.
     */
    void reopenedAsShown(String tag, BatchEndKeepsTrajectoryTest.Prepared p, Runnable windowStep) throws Exception {
        assertTrue(BatchEndKeepsTrajectoryTest.trajectory(p, 7, 300_000));
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        ShownTrajectory was = shown(p.s);
        assertTrue(tag + ": a record of the shown trajectory", was != null);
        int baseBefore = NetworkFixture.nma.getActiveInitialStructureSnapshotIdByStruct(p.s);
        List<Vector3f[]> framesBefore = frames(p.s);
        int countBefore = p.s.getSnapshotCount();
        Map<Integer, List<Vector4f>> tunnelBefore = p.tunnel == null ? null : snapshots(p.tunnel);
        StubWindowManager.NMA_TOP_COMPONENT = window;
        windowStep.run();
        BatchEndKeepsTrajectoryTest.waitQuiet(30_000);
        ModeTrajectory atSave = NetworkFixture.nma.getTopCompModeTrajectory(p.s);
        float windowAmplitude = atSave.getAmplitude();
        List<String> windowChains = new ArrayList<>();
        atSave.getChains().forEach(c -> windowChains.add(c.getIdentifier()));
        record(tag + "|shown: amplitude " + was.amplitude + ", chains " + was.chains + ", range " + was.trajRangeNegPos
                + ", base frame " + baseBefore + ", frames " + countBefore + ", tunnel " + (tunnelBefore == null ? "none"
                : tunnelBefore.size() + " snapshots " + tunnelBefore.keySet()) + "|the window's trajectory at the save: amplitude "
                + windowAmplitude + ", chains " + windowChains + ", of " + atSave.getStructure().getName());
        String line = saveAndReopen(tag, p.s.getName());
        Structure back = RoundTrip.structure(p.s.getName());
        assertTrue(tag + ": the structure came back", back != null);
        int baseAfter = NetworkFixture.nma.getActiveInitialStructureSnapshotIdByStruct(back);
        List<Vector3f[]> framesAfter = frames(back);
        double largestFrames = largest(framesBefore, framesAfter);
        // the tunnel that was active, found by name in the reopened structure's sets (a reopen in a test makes none active)
        Tunnel tunnelBack = p.tunnel == null ? null : byName(back, p.tunnel.getName());
        Tunnel activeBack = NetworkFixture.nma.getActiveTunnelByStruct(back);
        Map<Integer, List<Vector4f>> tunnelAfter = tunnelBack == null ? null : snapshots(tunnelBack);
        double largestTunnel = tunnelBefore == null || tunnelAfter == null ? Double.NaN : largestSphere(tunnelBefore, tunnelAfter);
        ModeTrajectory loaded = NetworkFixture.nma.getLatestActiveModeTrajectoryByStruct(back);
        List<String> loadedChains = new ArrayList<>();
        if (loaded != null) {
            loaded.getChains().forEach(c -> loadedChains.add(c.getIdentifier()));
        }
        record(tag + "|reopened: " + line + "; base frame " + baseAfter + "; frames " + back.getSnapshotCount()
                + ", largest displacement " + largestFrames + " A; tunnel " + (tunnelBack == null ? "none" : tunnelBack.getName()
                + " " + tunnelAfter.size() + " snapshots " + tunnelAfter.keySet() + ", largest sphere difference " + largestTunnel
                + " A, the active one after the reopen " + (activeBack == null ? "none" : activeBack.getName())) + "; the loaded window trajectory: amplitude " + (loaded == null ? "none" : loaded.getAmplitude())
                + ", chains " + loadedChains);
        assertTrue(tag + ": the reopened trajectory's line", line != null);
        assertEquals(tag + ": the reopened base frame", baseBefore, baseAfter);
        assertEquals(tag + ": the frames shown before the save, as many", countBefore, back.getSnapshotCount());
        assertTrue(tag + ": the frames shown before the save, largest displacement " + largestFrames + " A",
                largestFrames <= ShownTrajectory.REOPEN_TOLERANCE);
        if (tunnelBefore != null) {
            assertTrue(tag + ": the active tunnel came back", tunnelBack != null && p.tunnel.getName().equals(tunnelBack.getName()));
            assertEquals(tag + ": the active tunnel's snapshots shown before the save", tunnelBefore.keySet(), tunnelAfter.keySet());
            assertTrue(tag + ": the active tunnel's spheres shown before the save, largest difference " + largestTunnel + " A",
                    largestTunnel <= ShownTrajectory.REOPEN_TOLERANCE);
        }
        assertTrue(tag + ": the loaded window trajectory", loaded != null);
        assertEquals(tag + ": the loaded window trajectory holds the window's amplitude of the save", windowAmplitude,
                loaded.getAmplitude(), 0f);
        assertEquals(tag + ": the loaded window trajectory holds the window's chains of the save", windowChains, loadedChains);
    }

    /** The tunnel of that name in the structure's tunnel sets, or null. */
    static Tunnel byName(Structure s, String name) {
        List<TunnelResult> rs = Lookup.getDefault().lookup(TunnelController.class).getTunnelResults(s);
        for (TunnelResult r : rs == null ? new ArrayList<TunnelResult>() : rs) {
            for (Tunnel t : r.getTunnels()) {
                if (name.equals(t.getName())) {
                    return t;
                }
            }
        }
        return null;
    }

    /** outp prepared as BatchEndWindowTrajectoryTest's, its tunnel set put in the tunnel controller so that it is saved. */
    static BatchEndKeepsTrajectoryTest.Prepared outpWithItsTunnelSet() throws Exception {
        BatchEndKeepsTrajectoryTest.Prepared p = BatchEndWindowTrajectoryTest.prepared("outp");
        TunnelController tunnels = Lookup.getDefault().lookup(TunnelController.class);
        TunnelResult set = p.tunnel.getTunnelResult();
        set.setName("SET#1");
        tunnels.addTunnelResult(p.s, set);
        tunnels.addActiveTunnelResult(set);
        tunnels.addActiveTunnel(p.tunnel);
        NetworkFixture.nma.setActiveTunnel(p.tunnel, true);
        return p;
    }

    @Test
    public void a_theSliderMovedAfterTheTrajectory() throws Exception {
        reopenedAsShown("a", outpWithItsTunnelSet(), () -> {
            try {
                Field f = NMATopComponent.class.getDeclaredField("nmaSlider");
                f.setAccessible(true);
                JSlider slider = (JSlider) f.get(window);
                SwingUtilities.invokeAndWait(() -> slider.setValue(25));
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    /** t3r's two chains shown, then a structure of one chain (t3r's chain A alone) selected in the window; t3r has no tunnel. */
    @Test
    public void b_anotherStructureSelected() throws Exception {
        reopenedAsShown("b", t3r(), () -> {
            try {
                Structure other = NetworkFixture.open(NetworkFixture.onlyChain(NetworkFixture.t3r(), "saveshown_other", 'A'),
                        "saveshown_other");
                NMAResult r = NetworkFixture.modes(other);
                NetworkFixture.nma.setActiveChainListByStruct(other, new ArrayList<>(other.getChains()));
                BatchEndWindowTrajectoryTest.select(other);
                record("b|the other structure's chains " + Arrays.toString(other.getChains().stream()
                        .map(c -> c.getIdentifier()).toArray()) + "; its modes " + (r != null));
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }
}
