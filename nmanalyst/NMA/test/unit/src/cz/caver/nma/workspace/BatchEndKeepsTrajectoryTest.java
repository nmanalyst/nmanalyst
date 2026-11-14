package cz.caver.nma.workspace;

import com.caversoft.sites.Site;
import com.caversoft.sites.SiteSource;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.NMAController;
import cz.caver.nma.computation.ComputationHandle;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMAResult;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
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
 * A sign-scan batch's end puts back what the structure showed at its start, frames and tunnel; a trajectory requested
 * before the batch's start that ended during it is the latest one the user asked for, and stays on screen after the
 * batch's end, structure and tunnel. A trajectory still held when the batch ends is not cancelled by that end and shows
 * itself once it goes on. On outp with the case study's tunnel active: mode 7's trajectory, then mode 9's; each state
 * against the same trajectories computed alone (built from check 132's round-only probe). Lines start with "BATCHEND|".
 */
public class BatchEndKeepsTrajectoryTest {

    private static final String RUN_END = "Runnable execution finished";
    private static NMAController nma;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.installColouring(AsyncTrackingTest.RecordingDialogs.class);
        nma = NetworkFixture.nma;
    }

    @AfterClass
    public static void uninstall() throws Exception {
        SafePoints.clear();
        NetworkFixture.uninstall();
    }

    @After
    public void release() throws Exception {
        SafePoints.clear();
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        RoundTrip.clearSession();
    }

    static void record(String line) {
        System.out.println("BATCHEND|" + line);
    }

    static int lines(String fragment) {
        String all = RoundTrip.linesWith(fragment);
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    static void waitQuiet(long ms) throws Exception {
        Field f = NMAController.class.getDeclaredField("activeTrajectoryTasks");
        f.setAccessible(true);
        Collection<?> running = ((Map<?, ?>) f.get(nma)).keySet();
        long until = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < until && !running.isEmpty()) {
            Thread.sleep(20);
        }
        Thread.sleep(500);
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    static boolean waitForRun(int ends, long ms) throws Exception {
        long end = System.currentTimeMillis() + ms;
        while (lines(RUN_END) < ends + 1 && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        return lines(RUN_END) >= ends + 1;
    }

    static String frames(Structure s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.getAtomPositions().getSnapshotCount(); i++) {
            for (Vector3f v : s.getAtomPositions().getSnapshot(i)) {
                sb.append(String.format(Locale.ROOT, "%.3f %.3f %.3f\n", v.x, v.y, v.z));
            }
            sb.append("--\n");
        }
        return s.getAtomPositions().getSnapshotCount() + " frames " + TunnelSetsSharingCaverIdTest.sha(sb.toString());
    }

    static String tunnel(Tunnel t) {
        List<TunnelSnapshot> snaps = new ArrayList<>(t.getTunnelSnapshots());
        snaps.sort(Comparator.comparingInt(TunnelSnapshot::getSnapshotId));
        StringBuilder sb = new StringBuilder();
        for (TunnelSnapshot ts : snaps) {
            sb.append(ts.getSnapshotId()).append(':');
            for (Vector4f v : ts.getSpheres()) {
                sb.append(String.format(Locale.ROOT, "%.3f %.3f %.3f %.3f;", v.x, v.y, v.z, v.w));
            }
            sb.append('\n');
        }
        return snaps.size() + " snapshots " + TunnelSetsSharingCaverIdTest.sha(sb.toString());
    }

    static final class Prepared {

        Structure s;
        NMAResult result;
        Tunnel tunnel;

        String state() {
            return "structure " + frames(s) + " | tunnel " + tunnel(tunnel);
        }
    }

    static Prepared prepared() throws Exception {
        Prepared p = new Prepared();
        p.s = NetworkFixture.open(NetworkFixture.outp(), "outp");
        Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, p.s));
        p.result = NetworkFixture.modes(p.s);
        List<String> names = NetworkFixture.chosenChains(p.s);
        nma.getInitialPositionMapByStruct(p.s, 0);
        nma.addActiveModeTrajectorySet(p.s, new ModeTrajectory.Builder(p.s, null).chains(p.s.getChains().stream()
                .filter(c -> names.contains(c.getIdentifier())).collect(Collectors.toList())).amplitude(5f).build());
        RoundTrip.structures.setActiveStructure(p.s);
        List<Vector4f> study = ReferenceNetData.caseStudyTunnel(p.s).getTunnelSnapshotById(0).getSpheres();
        TunnelSnapshot snapshot = new TunnelSnapshot(1, 0);
        for (Vector4f v : study) {
            snapshot.addSphere(new Vector4f(v));
        }
        p.tunnel = new Tunnel(60);
        p.tunnel.setName("tun_cl_025_1");
        p.tunnel.addTunnelSnapshot(snapshot);
        TunnelResult set = new TunnelResult(1, new Site(p.s, SiteSource.PDB), new HashSet<String>());
        set.addTunnel(p.tunnel);
        nma.setActiveTunnel(p.tunnel, true);
        return p;
    }

    static boolean trajectory(Prepared p, int mode, long ms) throws Exception {
        int ends = lines(RUN_END);
        nma.setActiveModeByStruct(p.s, NetworkFixture.mode(p.result, mode), false);
        nma.computeTraj(p.s);
        return waitForRun(ends, ms);
    }

    /** Mode 7's trajectory, then mode 9's, computed alone: the states every case is compared with. */
    static String[] alone() throws Exception {
        Prepared ref = prepared();
        assertTrue(trajectory(ref, 7, 300_000));
        waitQuiet(60_000);
        String r7 = ref.state();
        assertTrue(trajectory(ref, 9, 300_000));
        waitQuiet(60_000);
        String r9 = ref.state();
        record("alone: mode 7: " + r7);
        record("alone: then mode 9: " + r9);
        for (Structure x : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(x);
        }
        RoundTrip.clearSession();
        return new String[]{r7, r9};
    }

    @Test
    public void aTrajectoryThatEndedDuringABatchStaysOnScreenAfterItsEnd() throws Exception {
        String[] r = alone();
        Prepared p = prepared();
        assertTrue(trajectory(p, 7, 300_000));
        waitQuiet(60_000);
        SafePoints.Hold hold = SafePoints.hold("trajectory.before-apply", p.s.getName());
        int ends = lines(RUN_END);
        nma.setActiveModeByStruct(p.s, NetworkFixture.mode(p.result, 9), false);
        nma.computeTraj(p.s);
        assertTrue("mode 9's trajectory reached its hold", hold.awaitReached(120));
        ComputationHandle batch = nma.startSignScanWork(p.s);
        hold.release();
        assertTrue("mode 9's trajectory ended", waitForRun(ends, 120_000));
        waitQuiet(60_000);
        String during = p.state();
        nma.endSignScanWork(p.s, batch);
        waitQuiet(60_000);
        String after = p.state();
        record("ended during the batch: " + during + " (mode 9 alone: equal " + during.equals(r[1]) + ")");
        record("after the batch's end: " + after + "; mode 7 alone " + after.equals(r[0]) + ", mode 9 alone " + after.equals(r[1]));
        assertEquals("during the batch, mode 9's trajectory is shown", r[1], during);
        assertEquals("after the batch's end, mode 9's trajectory is still shown, structure and tunnel", r[1], after);
    }

    @Test
    public void aTrajectoryHeldWhenABatchEndsIsNotCancelledAndShowsItself() throws Exception {
        String[] r = alone();
        Prepared q = prepared();
        assertTrue(trajectory(q, 7, 300_000));
        waitQuiet(60_000);
        SafePoints.Hold hold = SafePoints.hold("trajectory.before-apply", q.s.getName());
        int ends = lines(RUN_END);
        int stops = lines("superseded");
        nma.setActiveModeByStruct(q.s, NetworkFixture.mode(q.result, 9), false);
        nma.computeTraj(q.s);
        assertTrue("mode 9's trajectory reached its hold", hold.awaitReached(120));
        ComputationHandle batch = nma.startSignScanWork(q.s);
        nma.endSignScanWork(q.s, batch);
        String atEnd = q.state();
        hold.release();
        assertTrue("mode 9's trajectory ended", waitForRun(ends, 120_000));
        waitQuiet(60_000);
        String after = q.state();
        int superseded = lines("superseded") - stops;
        record("batch started and ended while it was held: " + atEnd);
        record("then the trajectory ended: " + after + "; mode 9 alone " + after.equals(r[1]) + "; supersede lines " + superseded);
        assertEquals("mode 9's trajectory went on to its end and is shown", r[1], after);
        assertEquals("the batch's end cancelled nothing", 0, superseded);
    }

    /** The structure's trajectory label (the modes it names), as the controller keeps it. */
    static String label(Structure s) throws Exception {
        Field f = NMAController.class.getDeclaredField("activeTrajectoryModes");
        f.setAccessible(true);
        return String.valueOf(((Map<?, ?>) f.get(nma)).get(s));
    }

    /** The structure's trajectory still working, stopped as its bar's Cancel stops it (its handle cancelled). */
    static void stopTrajectory(Structure s) throws Exception {
        Field f = NMAController.class.getDeclaredField("trajectoryWorkByStruct");
        f.setAccessible(true);
        Object work = ((Map<?, ?>) f.get(nma)).get(s);
        Field h = work.getClass().getDeclaredField("handle");
        h.setAccessible(true);
        ((ComputationHandle) h.get(work)).cancel();
    }

    /**
     * A trajectory still working when the batch ends (held before it applies), then stopped: the structure and its
     * tunnel show what they showed before the batch (mode 7's trajectory, as its label says), not the batch's last
     * combination under that label.
     */
    @Test
    public void aTrajectoryStoppedAfterTheBatchEndedLeavesWhatWasShownBeforeTheBatch() throws Exception {
        String[] r = alone();
        Prepared p = prepared();
        assertTrue(trajectory(p, 7, 300_000));
        waitQuiet(60_000);
        String before = p.state();
        String labelBefore = label(p.s);
        SafePoints.Hold hold = SafePoints.hold("trajectory.before-apply", p.s.getName());
        int ends = lines(RUN_END);
        nma.setActiveModeByStruct(p.s, NetworkFixture.mode(p.result, 9), false);
        nma.computeTraj(p.s);
        assertTrue("mode 9's trajectory reached its hold", hold.awaitReached(120));
        ComputationHandle batch = nma.startSignScanWork(p.s);
        batchCombination(p);
        Thread.sleep(500);
        SwingUtilities.invokeAndWait(() -> {
        });
        String combination = p.state();
        nma.endSignScanWork(p.s, batch);
        String atEnd = p.state();
        stopTrajectory(p.s);
        hold.release();
        assertTrue("mode 9's trajectory ended", waitForRun(ends, 120_000));
        waitQuiet(60_000);
        String after = p.state();
        String labelAfter = label(p.s);
        record("held: before the batch " + before + " label " + labelBefore + " (mode 7 alone " + before.equals(r[0]) + ")");
        record("held: the batch's combination " + combination + "; at the batch's end " + atEnd);
        record("held: after the stop " + after + " label " + labelAfter + "; before the batch " + after.equals(before)
                + ", the combination " + after.equals(combination) + ", mode 9 alone " + after.equals(r[1]));
        assertEquals("after the stop, structure and tunnel show what they showed before the batch", before, after);
        assertEquals("the label still names what is shown", labelBefore, labelAfter);
    }

    /**
     * As above, then a newer trajectory (mode 10) is requested, which stops mode 9, and is itself stopped before it
     * applies: nothing showed since the batch, so what was shown before it comes back, under its label.
     */
    @Test
    public void aNewerTrajectoryStoppedAfterTheBatchLeavesWhatWasShownBeforeIt() throws Exception {
        alone();
        Prepared p = prepared();
        assertTrue(trajectory(p, 7, 300_000));
        waitQuiet(60_000);
        String before = p.state();
        String labelBefore = label(p.s);
        SafePoints.Hold hold = SafePoints.hold("trajectory.before-apply", p.s.getName());
        int ends = lines(RUN_END);
        nma.setActiveModeByStruct(p.s, NetworkFixture.mode(p.result, 9), false);
        nma.computeTraj(p.s);
        assertTrue("mode 9's trajectory reached its hold", hold.awaitReached(120));
        ComputationHandle batch = nma.startSignScanWork(p.s);
        batchCombination(p);
        Thread.sleep(500);
        SwingUtilities.invokeAndWait(() -> {
        });
        nma.endSignScanWork(p.s, batch);
        nma.setActiveModeByStruct(p.s, NetworkFixture.mode(p.result, 10), false);
        nma.computeTraj(p.s);
        stopTrajectory(p.s);
        hold.release();
        assertTrue("mode 9's run ended", waitForRun(ends, 120_000));
        waitQuiet(60_000);
        String after = p.state();
        String labelAfter = label(p.s);
        record("newer: before the batch " + before + " label " + labelBefore + "; after mode 10's stop " + after + " label "
                + labelAfter + "; before the batch " + after.equals(before));
        assertEquals("after the stops, structure and tunnel show what they showed before the batch", before, after);
        assertEquals("the label still names what is shown", labelBefore, labelAfter);
    }

    /**
     * A first batch ends while mode 9 is held; a second batch starts and ends before mode 9 is stopped: what was shown
     * before the first batch comes back, not the first batch's last combination.
     */
    @Test
    public void aSecondBatchKeepsWhatTheFirstFoundOnScreen() throws Exception {
        alone();
        Prepared p = prepared();
        assertTrue(trajectory(p, 7, 300_000));
        waitQuiet(60_000);
        String before = p.state();
        String labelBefore = label(p.s);
        SafePoints.Hold hold = SafePoints.hold("trajectory.before-apply", p.s.getName());
        int ends = lines(RUN_END);
        nma.setActiveModeByStruct(p.s, NetworkFixture.mode(p.result, 9), false);
        nma.computeTraj(p.s);
        assertTrue("mode 9's trajectory reached its hold", hold.awaitReached(120));
        for (int b = 0; b < 2; b++) {
            ComputationHandle batch = nma.startSignScanWork(p.s);
            batchCombination(p);
            Thread.sleep(500);
            SwingUtilities.invokeAndWait(() -> {
            });
            nma.endSignScanWork(p.s, batch);
        }
        stopTrajectory(p.s);
        hold.release();
        assertTrue("mode 9's trajectory ended", waitForRun(ends, 120_000));
        waitQuiet(60_000);
        String after = p.state();
        String labelAfter = label(p.s);
        record("two batches: before the first " + before + " label " + labelBefore + "; after mode 9's stop " + after + " label "
                + labelAfter + "; before the first batch " + after.equals(before));
        assertEquals("after the stop, structure and tunnel show what they showed before the first batch", before, after);
        assertEquals("the label still names what is shown", labelBefore, labelAfter);
    }

    /**
     * One of the batch's combinations as its steps 8 and 9 make it (SignScanBatch): its frames reach the structure, then
     * the tunnel follows them on the shown trajectory. Here frames 0.5 A from the shown ones.
     */
    static void batchCombination(Prepared p) throws Exception {
        List<List<Vector3f>> frames = new ArrayList<>();
        com.caversoft.structure.tertiary.AtomPositions positions = p.s.getAtomPositions();
        for (int i = 0; i < positions.getSnapshotCount(); i++) {
            List<Vector3f> copy = new ArrayList<>();
            for (Vector3f v : positions.getSnapshot(i)) {
                copy.add(new Vector3f(v.x + 0.5f, v.y, v.z));
            }
            frames.add(copy);
        }
        // as the batch's step 8: off the screen thread, without the structure's write lock (taken only around its sweep)
        cz.caver.nma.util.EDTStructureModifier.applyTrajectoryModifications(p.s,
                new cz.caver.nma.util.EDTStructureModifier.TrajectoryModificationResult(frames, null, 0, true, 0,
                        frames.size(), new ArrayList<String>())).get();
        nma.fixTunnelSnapshotOnTrajectory(nma.getTopCompModeTrajectory(p.s), p.s, false);
    }

    /**
     * A trajectory that ended during a batch, then one more of the batch's combinations: the batch's end shows that
     * trajectory again (its frames and tunnel), not the combination's frames under its name.
     */
    @Test
    public void aCombinationAfterATrajectoryEndedLeavesThatTrajectoryAfterTheEnd() throws Exception {
        String[] r = alone();
        Prepared p = prepared();
        assertTrue(trajectory(p, 7, 300_000));
        waitQuiet(60_000);
        SafePoints.Hold hold = SafePoints.hold("trajectory.before-apply", p.s.getName());
        int ends = lines(RUN_END);
        nma.setActiveModeByStruct(p.s, NetworkFixture.mode(p.result, 9), false);
        nma.computeTraj(p.s);
        assertTrue("mode 9's trajectory reached its hold", hold.awaitReached(120));
        ComputationHandle batch = nma.startSignScanWork(p.s);
        hold.release();
        assertTrue("mode 9's trajectory ended", waitForRun(ends, 120_000));
        waitQuiet(60_000);
        batchCombination(p);
        waitQuiet(60_000);
        String during = p.state();
        nma.endSignScanWork(p.s, batch);
        waitQuiet(60_000);
        String after = p.state();
        record("a combination after mode 9 ended: " + during + " (mode 9 alone: equal " + during.equals(r[1]) + ")");
        record("after the batch's end: " + after + "; mode 7 alone " + after.equals(r[0]) + ", mode 9 alone " + after.equals(r[1]));
        assertEquals("after the batch's end, mode 9's trajectory is shown, structure and tunnel", r[1], after);
    }
}
