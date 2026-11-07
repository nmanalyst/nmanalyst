package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.ShownTrajectory;
import cz.caver.nma.workspace.TrajectoryReopenRecordTest.Frames;
import cz.caver.nma.workspace.TrajectoryReopenRecordTest.Saved;
import java.util.concurrent.Future;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Each answer to the large-trajectory question at a workspace load does what it did (T27): Load shows the saved frames,
 * Recompute rebuilds the trajectory from its record, Skip shows none. outp's saved trajectory, the question's
 * thresholds lowered in the test session.
 */
public class TrajectoryLargeQuestionAnswersTest {

    @BeforeClass
    public static void install() throws Exception {
        LargeQuestion.install();
    }

    @After
    public void close() throws Exception {
        LargeQuestion.restoreTheThresholds();
        LargeQuestion.endLoad();
        for (Structure s : new java.util.ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        RoundTrip.clearSession();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        LargeQuestion.uninstall();
    }

    /** The load answered as given; returns the structure once the trajectory's processing and the workers ended. */
    private static Structure loadAnswering(String answer) throws Exception {
        Saved saved = LargeQuestion.saved();
        LargeQuestion.lowerTheThresholds();
        LargeQuestion.answer = answer;
        int asked = LargeQuestion.ASKED.size();
        String exit = "processTrajectory EXIT: " + saved.name;
        int exits = TrajectoryReopenRecordTest.lines(exit);
        int restores = TrajectoryReopenRecordTest.lines("Processing testListSel state for");
        Future<Boolean> load = LargeQuestion.startLoad(saved.cws);
        LargeQuestion.assertLoaded(load);
        TrajectoryReopenRecordTest.waitForLines(exit, exits + 1);
        TrajectoryReopenRecordTest.waitForLines("Processing testListSel state for", restores + 1);
        TrajectoryReopenRecordTest.waitForWorkers();
        assertEquals("the question was asked once", asked + 1, LargeQuestion.ASKED.size());
        Structure s = LargeQuestion.structure(saved.name);
        assertNotNull("the structure came back", s);
        return s;
    }

    @Test
    public void loadShowsTheSavedFrames() throws Exception {
        Saved saved = LargeQuestion.saved();
        Structure s = loadAnswering(LargeQuestion.LOAD);
        Frames reopened = TrajectoryReopenRecordTest.frames(s);
        LargeQuestion.record("Load: frames " + reopened.count + ", labels [" + reopened.labels + "], bit-equal "
                + TrajectoryReopenRecordTest.bitEqual(saved.shown, reopened));
        assertTrue("the saved frames, bit for bit", TrajectoryReopenRecordTest.bitEqual(saved.shown, reopened));
        assertEquals("labels as shown", "7", reopened.labels);
    }

    @Test
    public void recomputeRebuildsFromTheRecord() throws Exception {
        Saved saved = LargeQuestion.saved();
        String rebuilt = saved.name + " rebuilt from its record";
        int r0 = TrajectoryReopenRecordTest.lines(rebuilt);
        Structure s = loadAnswering(LargeQuestion.RECOMPUTE);
        Frames reopened = TrajectoryReopenRecordTest.frames(s);
        double largest = TrajectoryReopenRecordTest.largest(saved.shown, reopened);
        LargeQuestion.record(String.format("Recompute: rebuilt %d, frames %d, labels [%s], largest displacement %.3e A",
                TrajectoryReopenRecordTest.lines(rebuilt) - r0, reopened.count, reopened.labels, largest));
        assertEquals("rebuilt from its record", r0 + 1, TrajectoryReopenRecordTest.lines(rebuilt));
        assertEquals("frames", saved.shown.count, reopened.count);
        assertTrue("within the record: " + largest, largest <= ShownTrajectory.REOPEN_TOLERANCE);
        assertEquals("labels as shown", "7", reopened.labels);
    }

    @Test
    public void skipShowsNone() throws Exception {
        Saved saved = LargeQuestion.saved();
        String skipped = "User chose to skip trajectory loading for large structure: " + saved.name;
        int k0 = TrajectoryReopenRecordTest.lines(skipped);
        Structure s = loadAnswering(LargeQuestion.SKIP);
        LargeQuestion.record("Skip: frames " + s.getSnapshotCount() + ", skip lines "
                + (TrajectoryReopenRecordTest.lines(skipped) - k0) + ", labels ["
                + NetworkFixture.nma.getActiveTrajectoryModes(s) + "]");
        assertEquals("no trajectory", 1, s.getSnapshotCount());
        assertEquals("the line says the user skipped it", k0 + 1, TrajectoryReopenRecordTest.lines(skipped));
    }
}
