package cz.caver.nma.workspace;

import cz.caver.nma.computation.SafePoints;
import java.io.File;
import java.util.Arrays;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * After the start-up registration, a load or a save asked while a workspace load runs (apply 116, step 3d): refused at
 * once with a message, the screen thread not held, nothing written or marked saved; the running load ends as alone.
 * The first load is held at NMA's state step. (A console load during a load is WorkspaceConsoleLoadDuringLoadTest's: it
 * hung before the change, so it runs alone.)
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class WorkspaceLoadsAtOnceTest {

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
    public void aFileLoadWhileAnotherRuns() throws Exception {
        LoadsAtOnce.fresh();
        int messages = AsyncTrackingTest.RecordingDialogs.MESSAGES.size();
        int restores = LoadsAtOnce.lines("Processing testListSel state for");
        SafePoints.Hold hold = LoadsAtOnce.heldFileLoad(LoadsAtOnce.one);
        long t0 = System.currentTimeMillis();
        javax.swing.SwingUtilities.invokeAndWait(() -> RoundTrip.workspace.loadAsync(LoadsAtOnce.two));
        long ms = System.currentTimeMillis() - t0;
        boolean told = LoadsAtOnce.waitUntil(() -> AsyncTrackingTest.RecordingDialogs.MESSAGES.stream()
                .skip(messages).anyMatch(m -> m.contains(LoadsAtOnce.REFUSED)), 5);
        hold.release();
        // the running load ends; then whatever was queued
        LoadsAtOnce.waitUntil(() -> LoadsAtOnce.lines("Processing testListSel state for") > restores, 120);
        LoadsAtOnce.waitUntil(() -> LoadsAtOnce.lines("Processing testListSel state for") > restores + 1, 20);
        LoadsAtOnce.waitUntil(() -> LoadsAtOnce.withModes().containsAll(LoadsAtOnce.structures())
                && !LoadsAtOnce.structures().isEmpty(), 60);
        LoadsAtOnce.record("File load while another runs: returned in " + ms + " ms, refused with a message " + told
                + "; then structures " + LoadsAtOnce.structures() + ", with modes " + LoadsAtOnce.withModes()
                + ", load ends " + (LoadsAtOnce.lines("Processing testListSel state for") - restores));
        assertTrue("the screen thread not held: " + ms + " ms", ms < 2000);
        assertTrue("the second load is refused with a message", told);
        assertEquals("the running load ends as alone: its structure only", Arrays.asList(LoadsAtOnce.ONE),
                LoadsAtOnce.structures());
        assertEquals("with its modes", Arrays.asList(LoadsAtOnce.ONE), LoadsAtOnce.withModes());
    }

    @Test
    public void bASaveWhileALoadRuns() throws Exception {
        LoadsAtOnce.fresh();
        int messages = AsyncTrackingTest.RecordingDialogs.MESSAGES.size();
        int restores = LoadsAtOnce.lines("Processing testListSel state for");
        SafePoints.Hold hold = LoadsAtOnce.heldFileLoad(LoadsAtOnce.one);
        File target = new File(RoundTrip.folder("atonce"), "during.cws");
        // Save, as its action runs it: on a worker
        java.util.concurrent.ExecutorService worker = java.util.concurrent.Executors.newSingleThreadExecutor();
        java.util.concurrent.Future<Boolean> save = worker.submit(() -> RoundTrip.workspace.save(target, true, true));
        worker.shutdown();
        Boolean saved = null;
        try {
            saved = save.get(10, java.util.concurrent.TimeUnit.SECONDS);
        } catch (java.util.concurrent.TimeoutException waiting) {
            // the save waits for the load: recorded below
        }
        boolean told = LoadsAtOnce.waitUntil(() -> AsyncTrackingTest.RecordingDialogs.MESSAGES.stream()
                .skip(messages).anyMatch(m -> m.contains(LoadsAtOnce.REFUSED)), 5);
        boolean writtenWhileHeld = target.exists();
        hold.release();
        if (saved == null) {
            saved = save.get(120, java.util.concurrent.TimeUnit.SECONDS);
        }
        LoadsAtOnce.waitUntil(() -> LoadsAtOnce.lines("Processing testListSel state for") > restores, 120);
        LoadsAtOnce.record("a save while a load runs: returned " + saved + " (within 10 s while the load was held: "
                + !writtenWhileHeld + "), written " + target.exists() + " (" + (target.exists() ? target.length() : 0)
                + " bytes), refused with a message " + told + ", marked saved " + RoundTrip.workspace.isSaved()
                + "; then structures " + LoadsAtOnce.structures());
        assertFalse("the save is refused", saved);
        assertFalse("nothing written", target.exists());
        assertTrue("with a message", told);
        assertEquals("the running load ends as alone", Arrays.asList(LoadsAtOnce.ONE), LoadsAtOnce.structures());
    }
}
