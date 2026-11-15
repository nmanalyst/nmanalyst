package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import cz.caver.nma.StubWindowManager;
import cz.caver.nma.computation.ComputationHandle;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector3f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

/**
 * New normal modes that differ from the shown ones drop what the old modes gave: the structure shows its base frame alone,
 * no label, its tunnel follows (apply 122, T51). A sign-scan batch's end afterwards puts nothing of the old modes back; a
 * batch run after the drop leaves the structure and its tunnel as the drop left them; and the drop of one structure's
 * modes leaves another structure untouched while the NMA window shows that other one. On outp with the case study's
 * tunnel active; the new modes come through the Compute path after one stored mode is turned the other way in place
 * (ChartStopTest t5's way). Lines start with "DROPOLD|".
 */
public class DropOldModesTrajectoryTest {

    private static NMATopComponent window;

    @BeforeClass
    public static void install() throws Exception {
        BatchEndKeepsTrajectoryTest.install();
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
        System.out.println("DROPOLD|" + line);
    }

    static String label(Structure s) throws Exception {
        return BatchEndKeepsTrajectoryTest.label(s);
    }

    /** New modes for the structure, other than its shown ones (mode 8 turned the other way first), through Compute. */
    static void newModes(BatchEndKeepsTrajectoryTest.Prepared p) throws Exception {
        NMA eight = NetworkFixture.mode(p.result, 8);
        for (Vector3f v : eight.getModeArrayList()) {
            v.negate();
        }
        for (Vector3f v : eight.getVibrationalArrayList()) {
            v.negate();
        }
        int fixes = BatchEndKeepsTrajectoryTest.lines("fixTunnelSnapshotOnTrajectory started for " + p.s.getName());
        CompletableFuture<NMAResult> published = new CompletableFuture<>();
        NetworkFixture.nma.computeNormalModesAsync(p.s, published::complete).get(300, TimeUnit.SECONDS);
        p.result = published.get(60, TimeUnit.SECONDS);
        long until = System.currentTimeMillis() + 60_000;
        while (System.currentTimeMillis() < until
                && BatchEndKeepsTrajectoryTest.lines("fixTunnelSnapshotOnTrajectory started for " + p.s.getName()) == fixes) {
            Thread.sleep(50);
        }
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        Thread.sleep(1000);
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    /** P3-2: a batch running when the new modes come; its worker ends after the drop: nothing of the old modes comes back. */
    @Test
    public void aBatchEndingAfterTheDropPutsNothingOfTheOldModesBack() throws Exception {
        NMAController nma = NetworkFixture.nma;
        BatchEndKeepsTrajectoryTest.Prepared p = BatchEndWindowTrajectoryTest.prepared("outp");
        assertNotNull(BatchEndKeepsTrajectoryTest.trajectory(p, 7, 300_000) ? p : null);
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        String shown = p.state();
        ComputationHandle batch = nma.startSignScanWork(p.s);
        newModes(p);
        int framesDropped = p.s.getSnapshotCount();
        String dropped = p.state();
        String labelDropped = label(p.s);
        nma.endSignScanWork(p.s, batch);
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        String after = p.state();
        String labelAfter = label(p.s);
        record("batch: mode 7 shown " + shown + "; after the drop " + dropped + " label " + labelDropped
                + "; after the batch's end " + after + " label " + labelAfter + "; as the drop left it " + after.equals(dropped));
        assertEquals("the drop leaves one frame", 1, framesDropped);
        assertEquals("after the batch's end, structure and tunnel as the drop left them", dropped, after);
        assertEquals("no label after the batch's end", "null", labelAfter);
    }

    /** P3-11: the window open; a batch started and ended after the drop leaves structure and tunnel as the drop left them. */
    @Test
    public void aBatchAfterTheDropLeavesWhatTheDropLeft() throws Exception {
        NMAController nma = NetworkFixture.nma;
        BatchEndKeepsTrajectoryTest.Prepared p = BatchEndWindowTrajectoryTest.prepared("outp");
        assertNotNull(BatchEndKeepsTrajectoryTest.trajectory(p, 7, 300_000) ? p : null);
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        StubWindowManager.NMA_TOP_COMPONENT = window;
        newModes(p);
        String dropped = p.state();
        ComputationHandle batch = nma.startSignScanWork(p.s);
        nma.endSignScanWork(p.s, batch);
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        String after = p.state();
        record("window, a batch after the drop: after the drop " + dropped + "; after the batch " + after + "; as the drop left it "
                + after.equals(dropped));
        assertEquals("after a batch run after the drop, structure and tunnel as the drop left them", dropped, after);
    }

    /** P3-12: the window shows another structure when the first's new modes come: the other one is untouched. */
    @Test
    public void theDropLeavesTheStructureTheWindowShows() throws Exception {
        BatchEndKeepsTrajectoryTest.Prepared p1 = BatchEndWindowTrajectoryTest.prepared("outp");
        assertNotNull(BatchEndKeepsTrajectoryTest.trajectory(p1, 7, 300_000) ? p1 : null);
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        BatchEndKeepsTrajectoryTest.Prepared p2 = BatchEndWindowTrajectoryTest.prepared("outp_two");
        assertNotNull(BatchEndKeepsTrajectoryTest.trajectory(p2, 9, 300_000) ? p2 : null);
        BatchEndKeepsTrajectoryTest.waitQuiet(60_000);
        String before2 = p2.state();
        RoundTrip.structures.setActiveStructure(p2.s);
        StubWindowManager.NMA_TOP_COMPONENT = window;
        newModes(p1);
        String after1 = p1.state();
        String after2 = p2.state();
        record("two structures, the window on the second: first after its drop " + after1 + "; second before " + before2
                + ", after " + after2 + "; untouched " + after2.equals(before2));
        assertEquals("the first shows its base frame alone", 1, p1.s.getSnapshotCount());
        assertEquals("the second structure and its tunnel are untouched", before2, after2);
    }
}
