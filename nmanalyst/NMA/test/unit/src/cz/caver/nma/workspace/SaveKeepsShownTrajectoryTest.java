package cz.caver.nma.workspace;

import com.caversoft.loader.LoaderController;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.NMAController;
import cz.caver.nma.ShownTrajectory;
import cz.caver.nma.StubWindowManager;
import cz.caver.nma.gui.NMATopComponent;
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
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * What a save keeps of a shown trajectory, with the NMA window open as in the application: mode 7's trajectory shown on
 * outp, then the window's amplitude slider moved (a), or another structure selected in it (b); saved; reopened. The
 * reopened trajectory's amplitude, chains and base frame must be those that were shown (the record's), not the window's
 * of the moment. Lines start with "SAVESHOWN|".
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
        RoundTrip.clearSession();
    }

    static void record(String line) {
        System.out.println("SAVESHOWN|" + line);
    }

    static ShownTrajectory shown(Structure s) throws Exception {
        Field f = NMAController.class.getDeclaredField("shownTrajectoryByStruct");
        f.setAccessible(true);
        return (ShownTrajectory) ((Map<?, ?>) f.get(NetworkFixture.nma)).get(s);
    }

    static boolean withMembers(java.util.concurrent.Callable<Boolean> step) throws Exception {
        RoundTrip.isolate();
        RoundTrip.workspace.removeWorkspaceListener(RoundTrip.loader);
        RoundTrip.workspace.removeWorkspaceDataListener(RoundTrip.loader);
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
        RoundTrip.clearSession();
        int from = RoundTrip.log.lines.size();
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

    /** The case: mode 7 shown on the structure, then the window changed by the step given, saved and reopened. */
    void reopenedAsShown(String tag, BatchEndKeepsTrajectoryTest.Prepared p, Runnable windowStep) throws Exception {
        assertTrue(BatchEndKeepsTrajectoryTest.trajectory(p, 7, 300_000));
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        ShownTrajectory was = shown(p.s);
        assertTrue(tag + ": a record of the shown trajectory", was != null);
        int baseBefore = NetworkFixture.nma.getActiveInitialStructureSnapshotIdByStruct(p.s);
        StubWindowManager.NMA_TOP_COMPONENT = window;
        windowStep.run();
        BatchEndKeepsTrajectoryTest.waitQuiet(30_000);
        record(tag + "|shown: amplitude " + was.amplitude + ", chains " + was.chains + ", range " + was.trajRangeNegPos
                + ", base frame " + baseBefore + "|the window's trajectory at the save: amplitude "
                + NetworkFixture.nma.getTopCompModeTrajectory(p.s).getAmplitude() + ", of "
                + NetworkFixture.nma.getTopCompModeTrajectory(p.s).getStructure().getName());
        String line = saveAndReopen(tag, p.s.getName());
        Structure back = RoundTrip.structure(p.s.getName());
        int baseAfter = back == null ? -1 : NetworkFixture.nma.getActiveInitialStructureSnapshotIdByStruct(back);
        record(tag + "|reopened: " + line + "; base frame " + baseAfter);
        String wantAmplitude = "with amplitude " + was.amplitude + ",";
        String wantChains = "chains: " + String.join(",", was.chains);
        assertTrue(tag + ": the reopened trajectory's line", line != null);
        assertEquals(tag + ": the reopened base frame", baseBefore, baseAfter);
        assertTrue(tag + ": the reopened amplitude is the shown one (" + was.amplitude + "): " + line, line.contains(wantAmplitude));
        assertTrue(tag + ": the reopened chains are the shown ones (" + was.chains + "): " + line, line.endsWith(wantChains));
    }

    @Test
    public void a_theSliderMovedAfterTheTrajectory() throws Exception {
        reopenedAsShown("a", BatchEndWindowTrajectoryTest.prepared("outp"), () -> {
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

    /** t3r's two chains shown, then a structure of one chain (t3r's chain A alone) selected in the window. */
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
