package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.workspace.TrajectoryReopenRecordTest.Saved;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * The large-trajectory question is asked before the structure's lock is taken (T27). A workspace load reaches the
 * question; at the moment it is due (held there by a latch), the screen thread goes to that structure's lock, as a
 * repaint or an update would. Before the change the load held the structure's write lock while it waited for the screen
 * thread to show the question, and the screen thread waited for that lock: neither went on. Now the question comes, is
 * answered, and the load ends.
 */
public class TrajectoryLargeQuestionLockTest {

    @BeforeClass
    public static void install() throws Exception {
        LargeQuestion.install();
    }

    @After
    public void close() throws Exception {
        SafePoints.clear();
        LargeQuestion.restoreTheThresholds();
        LargeQuestion.endLoad();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        LargeQuestion.uninstall();
    }

    @Test
    public void theQuestionComesWhileTheScreenThreadWaitsOnTheStructuresLock() throws Exception {
        Saved saved = LargeQuestion.saved();
        LargeQuestion.lowerTheThresholds();
        LargeQuestion.answer = LargeQuestion.LOAD;
        int asked = LargeQuestion.ASKED.size();
        SafePoints.Hold hold = SafePoints.hold(LargeQuestion.POINT, saved.name);
        Future<Boolean> load = LargeQuestion.startLoad(saved.cws);
        assertTrue("the load reached the question", hold.awaitReached(300));
        Structure s = LargeQuestion.structure(saved.name);
        assertNotNull("the structure is loaded", s);
        CountDownLatch atTheLock = new CountDownLatch(1);
        CountDownLatch throughTheLock = new CountDownLatch(1);
        // the screen thread goes to the structure's lock (a read, as a repaint's update takes it)
        SwingUtilities.invokeLater(() -> {
            atTheLock.countDown();
            RoundTrip.structures.lockStructureRead(s);
            RoundTrip.structures.unlockStructureRead(s);
            throughTheLock.countDown();
        });
        assertTrue("the screen thread went to the lock", atTheLock.await(60, TimeUnit.SECONDS));
        hold.release();
        boolean came = LargeQuestion.waitUntil(() -> LargeQuestion.ASKED.size() > asked, 60);
        if (!came) {
            LargeQuestion.record("HANG: no question within 60 s; the screen thread through the lock: "
                    + (throughTheLock.getCount() == 0) + "; stacks follow");
            LargeQuestion.printStacks();
            fail("the question never came: the screen thread waits on the lock the load holds while it asks");
        }
        LargeQuestion.assertLoaded(load);
        assertTrue("the screen thread went through the lock", throughTheLock.await(60, TimeUnit.SECONDS));
        String exit = "processTrajectory EXIT: " + saved.name;
        assertTrue("the trajectory's processing ended",
                LargeQuestion.waitUntil(() -> RoundTrip.linesWith(exit).length() > 0, 300));
        TrajectoryReopenRecordTest.waitForWorkers();
        LargeQuestion.record("lock: asked " + (LargeQuestion.ASKED.size() - asked) + ", answered Load; frames "
                + s.getSnapshotCount() + ", labels [" + NetworkFixture.nma.getActiveTrajectoryModes(s) + "]");
        assertEquals("the question was asked once", asked + 1, LargeQuestion.ASKED.size());
        assertEquals("Load: the saved frames", saved.shown.count, s.getSnapshotCount());
        NetworkFixture.close(s);
        RoundTrip.clearSession();
    }
}
