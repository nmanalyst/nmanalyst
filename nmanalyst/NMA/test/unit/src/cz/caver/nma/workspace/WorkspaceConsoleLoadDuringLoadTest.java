package cz.caver.nma.workspace;

import cz.caver.nma.computation.SafePoints;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * After the start-up registration, a console load (load on the screen thread) while a File load runs (apply 116, step
 * 3d). Before the change the two deadlocked (T18's test b of apply 115): the console load waited on the screen thread for
 * a structure the File load was reading, which waited for the screen thread. Now the console load is refused at once with
 * a message, and the File load ends as alone. A hang test: it runs alone.
 */
public class WorkspaceConsoleLoadDuringLoadTest {

    @BeforeClass
    public static void install() throws Exception {
        LoadsAtOnce.install();
    }

    @After
    public void close() throws Exception {
        LoadsAtOnce.closeAll();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    @Test
    public void aConsoleLoadWhileAFileLoadRunsIsRefusedAtOnce() throws Exception {
        LoadsAtOnce.fresh();
        int messages = AsyncTrackingTest.RecordingDialogs.MESSAGES.size();
        int restores = LoadsAtOnce.lines("Processing testListSel state for");
        SafePoints.Hold hold = LoadsAtOnce.heldFileLoad(LoadsAtOnce.one);
        CountDownLatch returned = new CountDownLatch(1);
        boolean[] consoleLoaded = new boolean[1];
        long t0 = System.currentTimeMillis();
        javax.swing.SwingUtilities.invokeLater(() -> {
            consoleLoaded[0] = RoundTrip.workspace.load(LoadsAtOnce.two);
            returned.countDown();
        });
        boolean back = returned.await(10, TimeUnit.SECONDS);
        long ms = System.currentTimeMillis() - t0;
        hold.release();
        if (!back) {
            back = returned.await(60, TimeUnit.SECONDS);
        }
        if (!back) {
            LoadsAtOnce.record("HANG: the console load did not return within 70 s; stacks follow");
            LargeQuestion.printStacks();
            fail("the console load during a File load hangs");
        }
        boolean told = LoadsAtOnce.waitUntil(() -> AsyncTrackingTest.RecordingDialogs.MESSAGES.stream()
                .skip(messages).anyMatch(m -> m.contains(LoadsAtOnce.REFUSED)), 5);
        LoadsAtOnce.waitUntil(() -> LoadsAtOnce.lines("Processing testListSel state for") > restores, 120);
        LoadsAtOnce.waitUntil(() -> LoadsAtOnce.withModes().containsAll(LoadsAtOnce.structures())
                && !LoadsAtOnce.structures().isEmpty(), 60);
        LoadsAtOnce.record("console load while a File load runs: returned " + consoleLoaded[0] + " in " + ms
                + " ms, refused with a message " + told + "; then structures " + LoadsAtOnce.structures()
                + ", with modes " + LoadsAtOnce.withModes());
        assertTrue("the screen thread not held: " + ms + " ms", ms < 2000);
        assertFalse("the console load is refused", consoleLoaded[0]);
        assertTrue("with a message", told);
        assertEquals("the File load ends as alone", Arrays.asList(LoadsAtOnce.ONE), LoadsAtOnce.structures());
        assertEquals("with its modes", Arrays.asList(LoadsAtOnce.ONE), LoadsAtOnce.withModes());
    }
}
