package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.function.BooleanSupplier;
import javax.swing.SwingUtilities;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * A workspace load waits for the start-up registration of the workspace's types and members (T18). With that
 * registration held by a latch: a command-line load (--workspace: loadAsync from the start-up thread) waits for it, then
 * loads every part; File, Load Workspace (loadAsync on the screen thread), a console load (load on the screen thread)
 * and Save (save on the save action's worker) are refused with a message, the screen thread not held, nothing written
 * or marked saved. Once it ends, both work as before.
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class WorkspaceStartupTest {

    private static final String NAME = "startup_t3r";
    private static final String TEMP = "Created temporary workspace directory";
    private static final String REFUSED = "was refused: the workspace is still being prepared at start-up";
    private static File saved;
    private static CountDownLatch held;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), NAME, "A");
        NetworkFixture.modes(s);
        saved = new File(RoundTrip.folder("startup"), "startup.cws");
        listen();
        try {
            assertTrue("the workspace was saved", RoundTrip.workspace.save(saved, true, true));
        } finally {
            unlisten();
        }
        NetworkFixture.close(s);
        RoundTrip.clearSession();
    }

    @After
    public void release() throws Exception {
        if (held != null) {
            held.countDown();
        }
        held = null;
        // a failed registration is the session's workspace's: taken back for the next test and the next class
        TestWorkspace.clearRegistrationFailure(RoundTrip.workspace);
        unlisten();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        RoundTrip.clearSession();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    private static void record(String line) {
        System.out.println("STARTUP|" + line);
    }

    private static void listen() throws Exception {
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceStateListener(NetworkFixture.nma);
    }

    private static void unlisten() {
        RoundTrip.structures.removeStructureListener(NetworkFixture.nma);
        RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
        RoundTrip.workspace.removeWorkspaceStateListener(NetworkFixture.nma);
    }

    private static int lines(String fragment) {
        String all = RoundTrip.linesWith(fragment);
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    private static boolean waitUntil(BooleanSupplier condition, long seconds) throws InterruptedException {
        long end = System.currentTimeMillis() + seconds * 1000;
        while (!condition.getAsBoolean() && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        return condition.getAsBoolean();
    }

    private static boolean loaded() {
        Structure s = RoundTrip.structure(NAME);
        return s != null && NetworkFixture.nma.getLatestCompletedNMAResultByStructure(s).isPresent();
    }

    /** A fresh session about to load, its start-up registration held (null: a tree without one). */
    private static void startUpHeld() throws Exception {
        RoundTrip.clearSession();
        RoundTrip.asAFreshStart();
        listen();
        held = TestWorkspace.holdRegistration(RoundTrip.workspace);
        record("registration held: " + (held != null));
    }

    @Test
    public void aCommandLineLoadWaitsForTheRegistrationThenLoadsEveryPart() throws Exception {
        startUpHeld();
        int temps = lines(TEMP);
        int restores = lines("Processing testListSel state for");
        // the command line's --workspace: loadAsync from the start-up thread, not the screen thread
        Thread start = new Thread(() -> RoundTrip.workspace.loadAsync(saved), "start-up");
        start.start();
        start.join();
        boolean begun = waitUntil(() -> lines(TEMP) > temps || RoundTrip.structure(NAME) != null, 5);
        record("command line, registration held: the load began within 5 s: " + begun);
        assertFalse("the load waits for the registration", begun);
        if (held != null) {
            held.countDown();
        }
        assertTrue("then it loads", waitUntil(WorkspaceStartupTest::loaded, 120));
        assertTrue("to its last step", waitUntil(() -> lines("Processing testListSel state for") > restores, 120));
        Structure s = RoundTrip.structure(NAME);
        NMAResult result = NetworkFixture.nma.getLatestCompletedNMAResultByStructure(s).get();
        record("command line, registration ended: structure " + s.getName() + " (" + s.getAtomCount() + " atoms), its "
                + result.getNMAs().getNMAList().size() + " modes");
        assertNotNull("every part: the structure", s);
        assertTrue("every part: its normal modes", result.getNMAs().getNMAList().size() > 0);
    }

    /**
     * A registration that throws (apply 116, step 2): every load and save after it is refused at once, with a message
     * saying that the workspace types could not be registered at start-up and that the application should be restarted;
     * the log holds the error; nothing is written or marked saved.
     */
    @Test
    public void cAfterAFailedRegistrationLoadsAndSavesAreRefusedAtOnce() throws Exception {
        startUpHeld();
        int temps = lines(TEMP);
        int messages = AsyncTrackingTest.RecordingDialogs.MESSAGES.size();
        int errors = lines("ERROR|");
        boolean savedBefore = RoundTrip.workspace.isSaved();
        boolean failurePath = TestWorkspace.failRegistration(RoundTrip.workspace,
                new IllegalStateException("a workspace type could not be registered (test)"));
        // the command line's --workspace, from the start-up thread
        long t0 = System.currentTimeMillis();
        Thread start = new Thread(() -> RoundTrip.workspace.loadAsync(saved), "start-up");
        start.start();
        start.join();
        // File, Load Workspace and a console load, on the screen thread
        SwingUtilities.invokeAndWait(() -> RoundTrip.workspace.loadAsync(saved));
        boolean[] consoleLoaded = new boolean[1];
        SwingUtilities.invokeAndWait(() -> consoleLoaded[0] = RoundTrip.workspace.load(saved));
        File target = new File(RoundTrip.folder("startup"), "failed.cws");
        boolean savedNow = RoundTrip.workspace.save(target, true, true);
        boolean refused = waitUntil(() -> AsyncTrackingTest.RecordingDialogs.MESSAGES.size() >= messages + 4, 10);
        long seconds = (System.currentTimeMillis() - t0) / 1000;
        java.util.List<String> said = new ArrayList<>(AsyncTrackingTest.RecordingDialogs.MESSAGES.subList(messages,
                AsyncTrackingTest.RecordingDialogs.MESSAGES.size()));
        long told = said.stream().filter(m -> m.contains("could not be registered at start-up") && m.contains("estart"))
                .count();
        boolean begun = lines(TEMP) > temps || RoundTrip.structure(NAME) != null;
        record(String.format("failed registration (failure path %b): refusals within 10 s %b (%d s), %d of %d say the types"
                + " could not be registered and to restart; console load %b, save %b, file written %b, marked saved %b,"
                + " a load began %b, error lines %d; messages %s", failurePath, refused, seconds, told, said.size(),
                consoleLoaded[0], savedNow, target.exists(), RoundTrip.workspace.isSaved(), begun,
                lines("ERROR|") - errors, said));
        assertTrue("the registration's failure path exists", failurePath);
        assertEquals("four refusals, each saying the types could not be registered and to restart", 4, told);
        assertFalse("no load began", begun);
        assertFalse("the console load is refused", consoleLoaded[0]);
        assertFalse("the save is refused", savedNow);
        assertFalse("nothing written", target.exists());
        assertEquals("nothing marked saved", savedBefore, RoundTrip.workspace.isSaved());
        assertTrue("the log holds the error", lines("ERROR|") > errors
                && RoundTrip.linesWith("could not be registered at start-up").contains("ERROR|"));
    }

    @Test
    public void bLoadAndSaveAreRefusedWhileTheRegistrationRunsThenWorkAsBefore() throws Exception {
        startUpHeld();
        int temps = lines(TEMP);
        int messages = AsyncTrackingTest.RecordingDialogs.MESSAGES.size();
        boolean savedBefore = RoundTrip.workspace.isSaved();
        // File, Load Workspace: loadAsync on the screen thread
        long t0 = System.currentTimeMillis();
        SwingUtilities.invokeAndWait(() -> RoundTrip.workspace.loadAsync(saved));
        long fileLoadMs = System.currentTimeMillis() - t0;
        // a console load: load on the screen thread
        boolean[] consoleLoaded = new boolean[1];
        t0 = System.currentTimeMillis();
        SwingUtilities.invokeAndWait(() -> consoleLoaded[0] = RoundTrip.workspace.load(saved));
        long consoleMs = System.currentTimeMillis() - t0;
        // Save, as its action runs it: save on a worker
        File target = new File(RoundTrip.folder("startup"), "refused.cws");
        boolean savedNow = RoundTrip.workspace.save(target, true, true);
        boolean begun = waitUntil(() -> lines(TEMP) > temps || RoundTrip.structure(NAME) != null, 5);
        waitUntil(() -> AsyncTrackingTest.RecordingDialogs.MESSAGES.size() >= messages + 3, 10);
        long refusals = AsyncTrackingTest.RecordingDialogs.MESSAGES.subList(messages,
                AsyncTrackingTest.RecordingDialogs.MESSAGES.size()).stream().filter(m -> m.contains(REFUSED)).count();
        record(String.format("registration held: File load returned in %d ms, console load %b in %d ms, save %b, file"
                + " written %b, last save cancelled %b, marked saved %b, a load began %b, refusals %d", fileLoadMs,
                consoleLoaded[0], consoleMs, savedNow, target.exists(), RoundTrip.workspace.isLastSaveCancelled(),
                RoundTrip.workspace.isSaved(), begun, refusals));
        assertFalse("no load began", begun);
        assertFalse("the console load is refused", consoleLoaded[0]);
        assertFalse("the save is refused", savedNow);
        assertFalse("nothing written", target.exists());
        assertEquals("nothing marked saved", savedBefore, RoundTrip.workspace.isSaved());
        assertTrue("the save action adds no second message", RoundTrip.workspace.isLastSaveCancelled());
        assertEquals("three refusals, each with its message", 3, refusals);
        assertTrue("the screen thread not held: " + fileLoadMs + " ms, " + consoleMs + " ms",
                fileLoadMs < 2000 && consoleMs < 2000);
        // the registration ends: both work as before
        held.countDown();
        int restores = lines("Processing testListSel state for");
        SwingUtilities.invokeAndWait(() -> RoundTrip.workspace.loadAsync(saved));
        assertTrue("File, Load Workspace loads", waitUntil(WorkspaceStartupTest::loaded, 120));
        assertTrue("to its last step", waitUntil(() -> lines("Processing testListSel state for") > restores, 120));
        assertTrue("Save saves", RoundTrip.workspace.save(target, true, true));
        assertTrue("the file is written", target.isFile());
        record("registration ended: File load loaded, save wrote " + target.length() + " bytes");
    }
}
