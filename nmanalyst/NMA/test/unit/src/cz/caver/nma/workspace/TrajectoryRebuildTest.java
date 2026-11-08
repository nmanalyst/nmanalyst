package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.dynamics.DynamicsController;
import cz.caver.nma.NMAConfiguration;
import cz.caver.nma.NMAController;
import cz.caver.nma.ShownTrajectory;
import cz.caver.nma.StorableNMATrajectory;
import cz.caver.nma.computation.ComputationHandle;
import cz.caver.nma.computation.ComputationRegistry;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.workspace.TrajectoryReopenRecordTest.Frames;
import cz.caver.nma.workspace.TrajectoryReopenRecordTest.Saved;
import cz.caver.nma.workspace.TrajectoryReopenRecordTest.Show;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static cz.caver.nma.workspace.TrajectoryReopenRecordTest.bitEqual;
import static cz.caver.nma.workspace.TrajectoryReopenRecordTest.frames;
import static cz.caver.nma.workspace.TrajectoryReopenRecordTest.largest;
import static cz.caver.nma.workspace.TrajectoryReopenRecordTest.lines;
import static cz.caver.nma.workspace.TrajectoryReopenRecordTest.waitForLines;
import static cz.caver.nma.workspace.TrajectoryReopenRecordTest.waitForWorkers;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * A reopen whose frames were not saved rebuilds the trajectory from its record (T16, parts 3 to 5): the screen's own
 * sweep with the record's modes, signs, amplitude, chains, side-chain span and frame count, on the structure's
 * reference, shown only if it matches the record's sample within 0.001 A, as a trajectory request like the screen's
 * (stopped as they are). Each case shows a trajectory on outp and saves it with the atom limit lowered in the test
 * session, so that its frames are not saved, then reopens it in a fresh session. With NMA_REBUILD_KEEP naming a
 * folder, case a keeps its saved files and the frames it showed there, for a reopen on another JVM.
 */
public class TrajectoryRebuildTest {

    private static final String REBUILT = "rebuilt from its record";
    private static final String NOT_SHOWN = "not shown on reopen";
    private static final String RUN_END = "Runnable execution finished";
    private static final String THRESHOLD = "TRAJECTORY_ATOM_THRESHOLD";
    private static NMAController nma;
    /** A small saved workspace, for d's load trigger. */
    private static File smallWorkspace;
    /** d's file: a signed trajectory saved above the limit, made once. */
    private static Saved held;

    /** The trajectory dialogs (the skipped-frames message), closed by a daemon and counted. */
    private static final List<String> DIALOGS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static Thread closer;

    @BeforeClass
    public static void install() throws Exception {
        TrajectoryReopenRecordTest.install();
        nma = NetworkFixture.nma;
        closer = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    for (java.awt.Window w : java.awt.Window.getWindows()) {
                        if (w instanceof java.awt.Dialog && w.isShowing() && ((java.awt.Dialog) w).getTitle() != null
                                && ((java.awt.Dialog) w).getTitle().contains("rajector")) {
                            DIALOGS.add(((java.awt.Dialog) w).getTitle());
                            javax.swing.SwingUtilities.invokeAndWait(() -> w.dispose());
                        }
                    }
                    Thread.sleep(50);
                } catch (InterruptedException stop) {
                    return;
                } catch (Exception again) {
                    // look again
                }
            }
        }, "rebuild-dialog-closer");
        closer.setDaemon(true);
        closer.start();
        Structure small = NetworkFixture.open(NetworkFixture.t3r(), "rebuild_small", "A");
        NetworkFixture.modes(small);
        smallWorkspace = new File(RoundTrip.folder("rebuild/small"), "small.cws");
        assertTrue("the small workspace was saved", TrajectoryReopenRecordTest.save(smallWorkspace));
        NetworkFixture.close(small);
        RoundTrip.clearSession();
    }

    /** Whatever a case opened is closed after it, failed or not, so that one case cannot hold up the next. */
    @After
    public void closeWhatWasOpened() throws Exception {
        SafePoints.clear();
        waitForWorkers();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        RoundTrip.clearSession();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        if (closer != null) {
            closer.interrupt();
        }
        TrajectoryReopenRecordTest.uninstall();
    }

    private static void record(String line) {
        System.out.println("REBUILD|" + line);
    }

    /** A trajectory shown and saved with the atom limit lowered, so that the save keeps its record, not its frames. */
    private static Saved savedAboveTheLimit(String tag, Show show, Show afterShown) throws Exception {
        NMAConfiguration configuration = NMAConfiguration.getDefault();
        Object threshold = configuration.getParameter(THRESHOLD);
        configuration.setParameter(THRESHOLD, 1000);
        Saved saved;
        try {
            saved = TrajectoryReopenRecordTest.showAndSave(tag, show, afterShown);
        } finally {
            configuration.setParameter(THRESHOLD, threshold);
        }
        String state = TrajectoryReopenRecordTest.state(saved.cws);
        assertTrue("the record is saved", state.contains("shownSample"));
        assertFalse("the frames are not saved", state.contains("atomPositionsData"));
        RoundTrip.clearSession();
        return saved;
    }

    /** The lines saying the structure's trajectory was not shown on reopen. */
    private static String notShown(String name) {
        return RoundTrip.linesWith(name + " " + NOT_SHOWN).trim();
    }

    /** With NMA_REBUILD_KEEP set: the saved file and the frames shown (every amino-acid atom, every frame) kept. */
    private static void keep(String tag, Saved saved) throws Exception {
        String folder = System.getenv("NMA_REBUILD_KEEP");
        if (folder == null || folder.isEmpty()) {
            return;
        }
        File to = new File(folder);
        assertTrue("the keep folder exists: " + to, to.isDirectory());
        Files.copy(saved.cws.toPath(), new File(to, tag + ".cws").toPath(), StandardCopyOption.REPLACE_EXISTING);
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(new File(to, tag + ".frames")))) {
            Frames f = saved.shown;
            out.writeUTF(saved.name);
            out.writeUTF(f.labels == null ? "" : f.labels);
            out.writeInt(f.count);
            out.writeInt(f.names.size());
            for (int k = 0; k < f.names.size(); k++) {
                out.writeUTF(f.names.get(k));
                for (Vector3f p : f.positions.get(k)) {
                    out.writeFloat(p.x);
                    out.writeFloat(p.y);
                    out.writeFloat(p.z);
                }
            }
        }
        record(tag + " kept in " + to);
    }

    // ---------------------------------------------------------------- a, rebuilt as shown

    /** Case a: the reopen rebuilds the frames shown, checks them against the record, and labels them as shown. */
    private static void rebuildsAsShown(String tag, Show show, String labels) throws Exception {
        Saved saved = savedAboveTheLimit(tag, show, TrajectoryReopenRecordTest::otherSelection);
        assertEquals("labels shown", labels, saved.shown.labels);
        keep(tag, saved);
        int rebuilt = lines(saved.name + " " + REBUILT);
        Structure again = TrajectoryReopenRecordTest.reopen(saved.cws, saved.name);
        Frames reopened = frames(again);
        double largest = largest(saved.shown, reopened);
        ShownTrajectory record = nma.getShownTrajectory(again);
        record(tag + String.format(" rebuilt: frames=%d labels=[%s] largest displacement=%.4f A (%.3e) bit-equal=%b"
                + " record=%b check: %s", reopened.count, reopened.labels, largest, largest,
                bitEqual(saved.shown, reopened), record != null,
                RoundTrip.linesWith(saved.name + " " + REBUILT).trim()));
        assertEquals("not shown: " + notShown(saved.name), "", notShown(saved.name));
        assertEquals("the rebuild's line: one", rebuilt + 1, lines(saved.name + " " + REBUILT));
        assertEquals("frames", saved.shown.count, reopened.count);
        assertTrue("largest displacement " + largest, largest <= ShownTrajectory.REOPEN_TOLERANCE);
        assertEquals("labels as shown", labels, reopened.labels);
        assertNotNull("the rebuild is recorded, for a later save", record);
        ShownTrajectory savedRecord = (ShownTrajectory) saved.record;
        assertEquals("the record's modes", savedRecord.modes, record.modes);
        assertEquals("the record's signs", savedRecord.signs, record.signs);
        assertEquals("the record's amplitude", savedRecord.amplitude, record.amplitude, 0f);
        assertEquals("the record's initial snapshot id", savedRecord.initialSnapshotId, record.initialSnapshotId);
        assertEquals("the snapshot id is the record's", savedRecord.initialSnapshotId,
                nma.getActiveInitialStructureSnapshotIdByStruct(again));
    }

    @Test
    public void aOneModeRebuildsAsShown() throws Exception {
        rebuildsAsShown("a1", TrajectoryReopenRecordTest::oneMode, "7");
    }

    @Test
    public void aSignedPanelRebuildsAsShown() throws Exception {
        rebuildsAsShown("a2", TrajectoryReopenRecordTest::signedPanel, "7,-8");
    }

    @Test
    public void aCnmvRebuildsAsShown() throws Exception {
        rebuildsAsShown("a3", TrajectoryReopenRecordTest::cnmv, "7,-8");
    }

    // ---------------------------------------------------------------- b, the memory-error fallback

    /**
     * Case b: the memory-error fallback called directly on a structure whose record is of another trajectory than the
     * one it shows, another structure or the structure itself selected: it rebuilds the record's trajectory on its own
     * structure, writes nothing into the other, keeps the phases, with no 10 s wait and no error.
     */
    /** A structure of the session that showed a signed trajectory (its record kept), then shows mode 9's. */
    private static final class InSession {

        Structure s;
        List<String> names;
        ModeTrajectory trajectory;
        Frames shown;
        ShownTrajectory record;

        /** A saved trajectory of the signed one shown: its parameters and its record, without its frames. */
        StorableNMATrajectory storable() {
            StorableNMATrajectory storable = new StorableNMATrajectory(trajectory.getAmplitude(),
                    trajectory.getTrajRangeNegPos(), names, "", s.getSnapshotCount(),
                    nma.getActiveInitialStructureSnapshotIdByStruct(s), nma.getActiveTrajectoryModeNumbers(s));
            record.writeTo(storable);
            return storable;
        }
    }

    private static InSession signedThenMode9(String name) throws Exception {
        InSession session = new InSession();
        Structure s = NetworkFixture.open(NetworkFixture.outp(), name);
        session.s = s;
        NMAResult result = NetworkFixture.modes(s);
        session.names = NetworkFixture.chosenChains(s);
        List<com.caversoft.structure.primary.Chain> chains = s.getChains().stream()
                .filter(ch -> session.names.contains(ch.getIdentifier())).collect(Collectors.toList());
        nma.getInitialPositionMapByStruct(s, 0);
        session.trajectory = new ModeTrajectory.Builder(s, null).chains(chains).amplitude(5f).build();
        nma.addActiveModeTrajectorySet(s, session.trajectory);
        TrajectoryReopenRecordTest.signedPanel(s, result);
        session.shown = frames(s);
        session.record = nma.getShownTrajectory(s);
        assertNotNull("a record", session.record);
        // the structure then shows another trajectory (mode 9): a rebuild is the record's
        int ends = lines(RUN_END);
        nma.setActiveModeByStruct(s, NetworkFixture.mode(result, 9), false);
        nma.computeTraj(s);
        waitForLines(RUN_END, ends + 1);
        waitForWorkers();
        assertEquals("another trajectory shown", "9", nma.getActiveTrajectoryModes(s));
        // modes 7 and 8 combined again, signed: phases a rebuild must keep
        nma.addModeInActiveCombinationOrCreate(s, java.util.Arrays.asList(NetworkFixture.mode(result, 7),
                NetworkFixture.mode(result, 8)));
        nma.getActiveCombinationByStruct(s).setPhases(new ArrayList<>(java.util.Arrays.asList(1f, -1f)));
        return session;
    }

    /** Waits until the structure's rebuild is shown or said not to be, and for the workers. */
    private static void waitForTheRebuild(String name, int rebuilt, int notShown) throws Exception {
        long end = System.currentTimeMillis() + 180_000;
        while (lines(name + " " + REBUILT) == rebuilt && lines(name + " " + NOT_SHOWN) == notShown
                && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        waitForWorkers();
    }

    private static void fallbackRebuildsItsOwn(String tag, boolean otherSelected) throws Exception {
        String name = "rebuild_" + tag;
        Structure other = NetworkFixture.open(NetworkFixture.outp(), name + "_other");
        InSession session = signedThenMode9(name);
        Structure s = session.s;
        Frames shown = session.shown;
        NMACombination combination = nma.getActiveCombinationByStruct(s);
        List<Float> phases = combination == null ? null : new ArrayList<>(combination.getPhases());
        Frames otherFrames = frames(other);
        String otherLabels = nma.getActiveTrajectoryModes(other);
        NMACombination otherCombination = nma.getActiveCombinationByStruct(other);
        RoundTrip.structures.setActiveStructure(otherSelected ? other : s);
        StorableNMATrajectory storable = session.storable();
        Method schedule = NMAController.class.getDeclaredMethod("scheduleTrajectoryRecomputation",
                Structure.class, StorableNMATrajectory.class);
        schedule.setAccessible(true);
        String rebuilt = name + " " + REBUILT;
        String notShown = name + " " + NOT_SHOWN;
        int r0 = lines(rebuilt), n0 = lines(notShown);
        int timeouts0 = lines("Timed out waiting for structure update");
        int errors0 = errorLines();
        schedule.invoke(nma, s, storable);
        waitForTheRebuild(name, r0, n0);
        Frames after = frames(s);
        NMACombination combinationAfter = nma.getActiveCombinationByStruct(s);
        List<Float> phasesAfter = combinationAfter == null ? null : combinationAfter.getPhases();
        record(tag + " fallback (" + (otherSelected ? "another structure" : "the structure itself") + " selected):"
                + " rebuilt=" + (lines(rebuilt) - r0) + " not shown=" + (lines(notShown) - n0)
                + String.format(" largest displacement=%.4f A", largest(shown, after))
                + " bit-equal=" + bitEqual(shown, after) + " labels=[" + nma.getActiveTrajectoryModes(s) + "]"
                + " phases " + phases + " -> " + phasesAfter + " other: frames bit-equal="
                + bitEqual(otherFrames, frames(other)) + " labels=[" + nma.getActiveTrajectoryModes(other) + "]"
                + " timeouts(10 s wait)=" + (lines("Timed out waiting for structure update") - timeouts0)
                + " errors=" + (errorLines() - errors0));
        assertEquals("not shown: " + notShown(name), n0, lines(notShown));
        assertEquals("rebuilt", r0 + 1, lines(rebuilt));
        assertEquals("frames", shown.count, after.count);
        assertTrue("the record's trajectory, on its own structure", largest(shown, after)
                <= ShownTrajectory.REOPEN_TOLERANCE);
        assertEquals("its labels", "7,-8", nma.getActiveTrajectoryModes(s));
        assertEquals("the phases before", java.util.Arrays.asList(1f, -1f), phases);
        assertEquals("the phases are kept", phases, phasesAfter);
        assertTrue("nothing written into the other structure", bitEqual(otherFrames, frames(other)));
        assertEquals("the other's labels", otherLabels, nma.getActiveTrajectoryModes(other));
        assertTrue("the other's combination", otherCombination == nma.getActiveCombinationByStruct(other));
        assertNull("the other has no record", nma.getShownTrajectory(other));
        assertEquals("no 10 s wait", timeouts0, lines("Timed out waiting for structure update"));
        assertEquals("no error: " + RoundTrip.linesWith("ERROR|"), errors0, errorLines());
    }

    @Test
    public void bFallbackWithAnotherStructureSelected() throws Exception {
        fallbackRebuildsItsOwn("b1", true);
    }

    @Test
    public void bFallbackWithTheStructureSelected() throws Exception {
        fallbackRebuildsItsOwn("b2", false);
    }

    // ---------------------------------------------------------------- g, saved frames that cannot be read

    /**
     * Case g: a reopened trajectory whose saved frames cannot be read (the file says they are saved, and holds none),
     * reached by the load's own processing: rebuilt from the record, on its structure, with its labels.
     */
    @Test
    public void gUnreadableSavedFramesAreRebuilt() throws Exception {
        String name = "rebuild_g";
        InSession session = signedThenMode9(name);
        StorableNMATrajectory storable = session.storable();
        storable.persistAtomPositions = true;
        Method process = NMAController.class.getDeclaredMethod("processTrajectory", Structure.class,
                StorableNMATrajectory.class);
        process.setAccessible(true);
        String unreadable = "Trajectory data verification failed for: " + name;
        int u0 = lines(unreadable), r0 = lines(name + " " + REBUILT), n0 = lines(name + " " + NOT_SHOWN);
        process.invoke(nma, session.s, storable);
        waitForTheRebuild(name, r0, n0);
        Frames after = frames(session.s);
        record("g unreadable frames: verification failed=" + (lines(unreadable) - u0) + " rebuilt="
                + (lines(name + " " + REBUILT) - r0) + " not shown=" + (lines(name + " " + NOT_SHOWN) - n0)
                + String.format(" largest displacement=%.4f A", largest(session.shown, after)) + " labels=["
                + nma.getActiveTrajectoryModes(session.s) + "]");
        assertEquals("the saved frames cannot be read", u0 + 1, lines(unreadable));
        assertEquals("not shown: " + notShown(name), n0, lines(name + " " + NOT_SHOWN));
        assertEquals("rebuilt", r0 + 1, lines(name + " " + REBUILT));
        assertTrue("the record's trajectory", largest(session.shown, after) <= ShownTrajectory.REOPEN_TOLERANCE);
        assertEquals("its labels", "7,-8", nma.getActiveTrajectoryModes(session.s));
    }

    /**
     * Case g2: a reopened trajectory whose saved frames are there but cannot be read, by the load's first read nor by
     * its retry with the smallest batch (an IOException at each read, the read point trajectory.read-frames): rebuilt
     * from its record and shown, with its labels as shown.
     */
    @Test
    public void gSavedFramesARetryCouldNotReadAreRebuilt() throws Exception {
        Saved saved = TrajectoryReopenRecordTest.showAndSave("g2", TrajectoryReopenRecordTest::oneMode, null);
        RoundTrip.clearSession();
        String retryFailed = "Recovery attempt failed";
        int f0 = lines(retryFailed), r0 = lines(saved.name + " " + REBUILT);
        int n0 = lines(saved.name + " " + NOT_SHOWN);
        SafePoints.failReads("trajectory.read-frames", saved.name,
                new java.io.IOException("the saved frames cannot be read (the test's failure)"));
        Structure again;
        try {
            again = TrajectoryReopenRecordTest.reopen(saved.cws, saved.name);
            waitForTheRebuild(saved.name, r0, n0);
        } finally {
            SafePoints.clear();
        }
        Frames reopened = frames(again);
        double largest = largest(saved.shown, reopened);
        record(String.format("g2 saved frames a retry could not read: retry failed=%d rebuilt=%d not shown=%d frames=%d"
                + " labels=[%s] largest displacement=%.4f A (%.3e)", lines(retryFailed) - f0,
                lines(saved.name + " " + REBUILT) - r0, lines(saved.name + " " + NOT_SHOWN) - n0, reopened.count,
                reopened.labels, largest, largest));
        assertEquals("the first read and the retry failed", f0 + 1, lines(retryFailed));
        assertEquals("not shown: " + notShown(saved.name), n0, lines(saved.name + " " + NOT_SHOWN));
        assertEquals("rebuilt", r0 + 1, lines(saved.name + " " + REBUILT));
        assertEquals("frames", saved.shown.count, reopened.count);
        assertTrue("the frames shown: " + largest, largest <= ShownTrajectory.REOPEN_TOLERANCE);
        assertEquals("labels as shown", "7", reopened.labels);
    }

    // ---------------------------------------------------------------- c, a rebuild off its record

    /** Case c: a record whose sample is 0.01 A off at one sampled atom: the rebuild is not shown, and the log says where. */
    @Test
    public void cARebuildOffItsRecordIsNotShown() throws Exception {
        Saved saved = savedAboveTheLimit("c", TrajectoryReopenRecordTest::oneMode, (s, r) -> {
            TrajectoryReopenRecordTest.otherSelection(s, r);
            TrajectoryReopenRecordTest.shiftRecord(s, 0.01f);
        });
        int rebuilt = lines(saved.name + " " + REBUILT);
        Structure again = TrajectoryReopenRecordTest.reopen(saved.cws, saved.name);
        String why = notShown(saved.name);
        record("c reopened: frames=" + again.getSnapshotCount() + " labels=[" + nma.getActiveTrajectoryModes(again)
                + "] log: " + why);
        assertEquals("no rebuild shown", rebuilt, lines(saved.name + " " + REBUILT));
        assertEquals("no trajectory shown", 1, again.getSnapshotCount());
        assertNull("no labels", nma.getActiveTrajectoryModes(again));
        assertNull("no record", nma.getShownTrajectory(again));
        assertTrue("the line names the rebuild's difference: " + why, why.contains("its rebuild differs from the record"));
        assertTrue("the line names the difference, its frame and atom: " + why,
                why.contains("largest difference 0.0100 A at frame 3, atom index 140"));
    }

    // ---------------------------------------------------------------- d, stops

    /** d's saved file, made once. */
    private static Saved heldSave() throws Exception {
        if (held == null) {
            held = savedAboveTheLimit("d", TrajectoryReopenRecordTest::signedPanel, null);
        }
        return held;
    }

    /**
     * Reopens d's file in a fresh session with the rebuild held at its first coefficient; returns once the load's
     * processing and its last step are done and the rebuild is held (or, as before the rebuild, shows none).
     */
    private static Structure reopenHeld(SafePoints.Hold hold) throws Exception {
        Saved saved = heldSave();
        RoundTrip.clearSession();
        RoundTrip.asAFreshStart();
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(nma);
        RoundTrip.workspace.addWorkspaceListener(nma);
        RoundTrip.workspace.addWorkspaceDataListener(nma);
        RoundTrip.workspace.addWorkspaceStateListener(nma);
        String exit = "processTrajectory EXIT: " + saved.name;
        int exits = lines(exit);
        int restores = lines("Processing testListSel state for");
        int notShown = lines(saved.name + " " + NOT_SHOWN);
        try {
            ExecutorService loader = Executors.newSingleThreadExecutor();
            try {
                assertTrue("the workspace loaded",
                        loader.submit(() -> RoundTrip.workspace.load(saved.cws)).get(600, TimeUnit.SECONDS));
            } finally {
                loader.shutdown();
            }
        } finally {
            RoundTrip.structures.removeStructureListener(nma);
            RoundTrip.workspace.removeWorkspaceListener(nma);
            RoundTrip.workspace.removeWorkspaceDataListener(nma);
            RoundTrip.workspace.removeWorkspaceStateListener(nma);
        }
        waitForLines(exit, exits + 1);
        waitForLines("Processing testListSel state for", restores + 1);
        long end = System.currentTimeMillis() + 120_000;
        while (!hold.awaitReached(0) && lines(saved.name + " " + NOT_SHOWN) == notShown
                && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertTrue("the rebuild is held at its first coefficient; log: " + notShown(saved.name), hold.awaitReached(0));
        Structure again = RoundTrip.structure(saved.name);
        assertNotNull("the structure came back", again);
        return again;
    }

    /** The structure's running trajectory handle (the held rebuild's). */
    private static ComputationHandle runningHandle(Structure s) throws Exception {
        Field f = NMAController.class.getDeclaredField("computationRegistry");
        f.setAccessible(true);
        ComputationHandle found = null;
        for (ComputationHandle h : ((ComputationRegistry) f.get(nma)).getComputationsForStructure(s)) {
            if (h.getType().equals("Trajectory") && !h.isEnded()) {
                assertTrue("one running trajectory handle", found == null);
                found = h;
            }
        }
        assertNotNull("the held rebuild's trajectory handle", found);
        return found;
    }

    /** The trigger, on its own thread; once the held rebuild's token is cancelled, the rebuild is released. */
    private static Object stopWhileHeld(Structure s, SafePoints.Hold hold, Callable<Object> trigger) throws Exception {
        ComputationHandle handle = runningHandle(s);
        ExecutorService thread = Executors.newSingleThreadExecutor();
        try {
            Future<Object> done = thread.submit(trigger);
            long end = System.currentTimeMillis() + 300_000;
            while (!handle.isCancelled() && System.currentTimeMillis() < end) {
                if (done.isDone()) {
                    done.get();
                    assertTrue("the trigger ended without stopping the rebuild", handle.isCancelled());
                }
                Thread.sleep(20);
            }
            assertTrue("the held rebuild's token cancelled by the trigger", handle.isCancelled());
            hold.release();
            return done.get(300, TimeUnit.SECONDS);
        } finally {
            hold.release();
            thread.shutdown();
        }
    }

    /** Case d: the rebuild held, then the trigger: it stops where it was held, its frames are never shown. */
    private static Structure stopsTheRebuild(String trigger, Callable<Object> what) throws Exception {
        String name = heldSave().name;
        SafePoints.Hold hold = SafePoints.hold("sweep.coefficient", name);
        int rebuilt = lines(name + " " + REBUILT);
        int stops = StopWorkTest.stopLines(name, "trajectory");
        Structure again = reopenHeld(hold);
        stopWhileHeld(again, hold, what);
        waitForWorkers();
        record("d " + trigger + ": stopped at " + SafePoints.stoppedAt(name) + ", stop lines "
                + (StopWorkTest.stopLines(name, "trajectory") - stops) + ", rebuilt "
                + (lines(name + " " + REBUILT) - rebuilt) + ", frames " + again.getSnapshotCount() + ", labels ["
                + nma.getActiveTrajectoryModes(again) + "]");
        assertEquals("stopped where it was held", "sweep.coefficient", SafePoints.stoppedAt(name));
        assertEquals("the stop's own line", stops + 1, StopWorkTest.stopLines(name, "trajectory"));
        assertEquals("the rebuild is not shown", rebuilt, lines(name + " " + REBUILT));
        assertTrue("the running-trajectory entry released", !runningEntries().contains(again));
        return again;
    }

    private static java.util.Collection<?> runningEntries() throws Exception {
        Field f = NMAController.class.getDeclaredField("activeTrajectoryTasks");
        f.setAccessible(true);
        return ((java.util.Map<?, ?>) f.get(nma)).keySet();
    }

    @Test
    public void dAModePanelRequestSupersedesTheRebuild() throws Exception {
        String name = heldSave().name;
        int ends = lines(RUN_END);
        Structure again = stopsTheRebuild("mode-panel request", () -> {
            Structure s = RoundTrip.structure(name);
            NMAResult result = nma.getLatestCompletedNMAResultByStructure(s).get();
            nma.setActiveModeByStruct(s, NetworkFixture.mode(result, 9), false);
            nma.computeTraj(s);
            return null;
        });
        waitForLines(RUN_END, ends + 1);
        waitForWorkers();
        assertEquals("the mode panel's trajectory is shown: its labels", "9", nma.getActiveTrajectoryModes(again));
        assertEquals("the mode panel's trajectory is shown: its frames", 17, again.getSnapshotCount());
        assertEquals("its record", java.util.Arrays.asList(9), nma.getShownTrajectory(again).modes);
    }

    @Test
    public void dCancelStopsTheRebuild() throws Exception {
        Structure again = stopsTheRebuild("Cancel", () -> {
            nma.cancelRunningComputations();
            return null;
        });
        assertEquals("nothing applied", 1, again.getSnapshotCount());
        assertNull("no labels", nma.getActiveTrajectoryModes(again));
    }

    @Test
    public void dARemovalStopsTheRebuild() throws Exception {
        Structure again = stopsTheRebuild("removal", () -> {
            NetworkFixture.close(RoundTrip.structure(heldSave().name));
            return null;
        });
        assertEquals("nothing applied", 1, again.getSnapshotCount());
        assertNull("no labels", nma.getActiveTrajectoryModes(again));
    }

    @Test
    public void dAWorkspaceLoadStopsTheRebuild() throws Exception {
        Structure again = stopsTheRebuild("workspace load", () -> {
            RoundTrip.isolate();
            RoundTrip.structures.addStructureListener(nma);
            RoundTrip.workspace.addWorkspaceListener(nma);
            RoundTrip.workspace.addWorkspaceDataListener(nma);
            RoundTrip.workspace.addWorkspaceStateListener(nma);
            try {
                ExecutorService loader = Executors.newSingleThreadExecutor();
                try {
                    return loader.submit(() -> RoundTrip.workspace.load(smallWorkspace)).get(300, TimeUnit.SECONDS);
                } finally {
                    loader.shutdown();
                }
            } finally {
                RoundTrip.structures.removeStructureListener(nma);
                RoundTrip.workspace.removeWorkspaceListener(nma);
                RoundTrip.workspace.removeWorkspaceDataListener(nma);
                RoundTrip.workspace.removeWorkspaceStateListener(nma);
            }
        });
        assertEquals("nothing applied", 1, again.getSnapshotCount());
    }

    @Test
    public void dQuittingStopsTheRebuild() throws Exception {
        Structure again = stopsTheRebuild("quitting", () -> {
            cz.caver.nma.Installer installer = new cz.caver.nma.Installer();
            if (installer.closing()) {
                installer.close();
            }
            return null;
        });
        assertEquals("nothing applied", 1, again.getSnapshotCount());
        assertNull("no labels", nma.getActiveTrajectoryModes(again));
    }

    // ---------------------------------------------------------------- h, the record alone decides

    /**
     * Case h: the record alone decides. Between the show and the reopen, the settings a trajectory request reads change:
     * the panel trajectory's amplitude (saved with the file), then the trajectory side-chain span (set from the mode
     * panel) and the CNMV conformer amplitude. Thermal weighting is not a setting (NMAController.isThermalAmplitudeWeighting
     * returns a constant), and the screen sets no frame count (ModeTrajectory's trajRangeNegPos is final; setTrajRange has
     * no caller). outp has one chain, so its chains cannot differ: h2 does that on 1T3R. The rebuild matches the record,
     * labels as shown, and leaves the changed settings as the reopen found them.
     */
    @Test
    public void hTheRecordAloneDecides() throws Exception {
        int span = ModeTrajectory.getTrajectoryNeighborSpan();
        float conformer = nma.getConformerAmplitude();
        Saved saved = savedAboveTheLimit("h", TrajectoryReopenRecordTest::signedPanel, (s, r) -> {
            // mode 9 selected, the panel trajectory's amplitude 9
            TrajectoryReopenRecordTest.otherSelection(s, r);
        });
        ShownTrajectory savedRecord = (ShownTrajectory) saved.record;
        String chainsLine = saved.name + " takes its record's chains";
        int c0 = lines(chainsLine), r0 = lines(saved.name + " " + REBUILT);
        int otherSpan = span == ModeTrajectory.MAX_NEIGHBOR_SPAN ? ModeTrajectory.MIN_NEIGHBOR_SPAN
                : ModeTrajectory.MAX_NEIGHBOR_SPAN;
        try {
            ModeTrajectory.setTrajectoryNeighborSpan(otherSpan);
            nma.setConformerAmplitude(conformer + 7.5f);
            Structure again = TrajectoryReopenRecordTest.reopen(saved.cws, saved.name);
            Frames reopened = frames(again);
            double largest = largest(saved.shown, reopened);
            ModeTrajectory loaded = nma.getLatestActiveModeTrajectoryByStruct(again);
            record(String.format("h record: span %d, amplitude %.1f, chains %s; changed: span %d, conformer amplitude"
                    + " %.1f, the file's panel amplitude 9.0; rebuilt: frames=%d labels=[%s] largest"
                    + " displacement=%.4f A (%.3e); after: span %d, conformer %.1f, loaded amplitude %.1f, loaded"
                    + " conformer %s, chains line %d: %s", savedRecord.sideChainSpan, savedRecord.amplitude,
                    savedRecord.chains, otherSpan, conformer + 7.5f, reopened.count, reopened.labels, largest, largest,
                    ModeTrajectory.getTrajectoryNeighborSpan(), nma.getConformerAmplitude(), loaded.getAmplitude(),
                    loaded.getConformerAmplitude(), lines(chainsLine) - c0, RoundTrip.linesWith(chainsLine).trim()));
            assertEquals("not shown: " + notShown(saved.name), "", notShown(saved.name));
            assertEquals("rebuilt", r0 + 1, lines(saved.name + " " + REBUILT));
            assertEquals("frames", saved.shown.count, reopened.count);
            assertTrue("largest displacement " + largest, largest <= ShownTrajectory.REOPEN_TOLERANCE);
            assertEquals("labels as shown", "7,-8", reopened.labels);
            assertEquals("the record's chains", savedRecord.chains, nma.getShownTrajectory(again).chains);
            assertEquals("the chains agree: no line", c0, lines(chainsLine));
            assertEquals("the side-chain span stays as the reopen found it", otherSpan,
                    ModeTrajectory.getTrajectoryNeighborSpan());
            assertEquals("the conformer amplitude stays", conformer + 7.5f, nma.getConformerAmplitude(), 0f);
            assertEquals("the loaded panel trajectory keeps the file's amplitude", 9f, loaded.getAmplitude(), 0f);
            assertNull("no conformer amplitude written on it", loaded.getConformerAmplitude());
        } finally {
            ModeTrajectory.setTrajectoryNeighborSpan(span);
            nma.setConformerAmplitude(conformer);
        }
    }

    /**
     * Case h2: the file's chains are not the record's. On 1T3R (two chains), modes and the trajectory of chain A; then the
     * panel trajectory takes both chains, and the save writes them. The reopen loads both, the rebuild takes the record's
     * (chain A, the modes' own), says so in one line, and matches the record.
     */
    @Test
    public void hTheFilesChainsAreNotTheRecords() throws Exception {
        NMAConfiguration configuration = NMAConfiguration.getDefault();
        Object threshold = configuration.getParameter(THRESHOLD);
        String name = "rebuild_h2";
        Frames shown;
        ShownTrajectory savedRecord;
        File cws = new File(RoundTrip.folder("rebuild/h2"), "h2.cws");
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
        NMAResult result = NetworkFixture.modes(s);
        List<com.caversoft.structure.primary.Chain> chainA = s.getChains().stream()
                .filter(c -> "A".equals(c.getIdentifier())).collect(Collectors.toList());
        nma.getInitialPositionMapByStruct(s, 0);
        ModeTrajectory panel = new ModeTrajectory.Builder(s, null).chains(chainA).amplitude(5f).build();
        nma.addActiveModeTrajectorySet(s, panel);
        TrajectoryReopenRecordTest.oneMode(s, result);
        shown = frames(s);
        savedRecord = nma.getShownTrajectory(s);
        assertNotNull("a record", savedRecord);
        assertTrue("1T3R has more chains than A", s.getChains().size() > 1);
        panel.setChains(new ArrayList<>(s.getChains()));
        configuration.setParameter(THRESHOLD, 1000);
        try {
            assertTrue("saved", TrajectoryReopenRecordTest.save(cws));
        } finally {
            configuration.setParameter(THRESHOLD, threshold);
        }
        String state = TrajectoryReopenRecordTest.state(cws);
        assertFalse("the frames are not saved", state.contains("atomPositionsData"));
        NetworkFixture.close(s);
        RoundTrip.clearSession();
        String chainsLine = name + " takes its record's chains";
        int c0 = lines(chainsLine), r0 = lines(name + " " + REBUILT);
        Structure again = TrajectoryReopenRecordTest.reopen(cws, name);
        Frames reopened = frames(again);
        double largest = largest(shown, reopened);
        record(String.format("h2 record chains %s, the file's %s; rebuilt=%d frames=%d labels=[%s] largest"
                + " displacement=%.4f A (%.3e); chains line %d: %s", savedRecord.chains,
                s.getChains().stream().map(c -> c.getIdentifier()).collect(Collectors.toList()),
                lines(name + " " + REBUILT) - r0, reopened.count, reopened.labels, largest, largest,
                lines(chainsLine) - c0, RoundTrip.linesWith(chainsLine).trim()));
        assertEquals("not shown: " + notShown(name), "", notShown(name));
        assertEquals("rebuilt", r0 + 1, lines(name + " " + REBUILT));
        assertEquals("the line saying it takes the record's chains, once", c0 + 1, lines(chainsLine));
        assertEquals("frames", shown.count, reopened.count);
        assertTrue("largest displacement " + largest, largest <= ShownTrajectory.REOPEN_TOLERANCE);
        assertEquals("labels as shown", "7", reopened.labels);
        assertEquals("the rebuilt trajectory's chains are the record's", savedRecord.chains,
                nma.getShownTrajectory(again).chains);
    }

    // ---------------------------------------------------------------- i, saved while the player shows another frame

    /** The chain selection of the structure's loaded modes, as a load leaves it for a new NMA (as check 113 set it). */
    @SuppressWarnings("unchecked")
    private static void chooseTheModesChains(Structure s) throws Exception {
        NMAResult loaded = nma.getLatestCompletedNMAResultByStructure(s).get();
        List<String> chains = loaded.getNMAs().getComputedForChainList();
        List<String> all = new ArrayList<>();
        for (com.caversoft.structure.primary.Chain c : s.getChains()) {
            all.add(c.getIdentifier());
        }
        Field lists = NMAController.class.getDeclaredField("activeChainCompSelListByStruct");
        lists.setAccessible(true);
        ((java.util.Map<Structure, List<String>>) lists.get(nma)).put(s, new ArrayList<>(all));
        java.util.Set<Integer> indices = new java.util.HashSet<>();
        for (int i = 0; i < all.size(); i++) {
            if (chains.contains(all.get(i))) {
                indices.add(i);
            }
        }
        nma.getIsStructAlternateMap().put(s, s.getAllAtoms().size() != s.getAtoms().size());
        nma.setActiveSelectedChainCompSelListIndicesByStruct(s, indices, false);
    }

    /**
     * Case i: a save made while the player shows another frame (paused on frame 11, or playing), with frames not saved
     * (the rebuild) or saved. After the save: the player is stopped, on the frame it showed (T29). After the reopen: the
     * trajectory and labels shown; the screen shows the starting frame (the shared initial snapshot id, T29), which
     * holds the positions the NMA was computed on; a new NMA computed after the reopen reads those positions: its
     * eigenvalues are the first NMA's, bit for bit.
     */
    private static void savedWhileThePlayerShowsAnotherFrame(String tag, boolean playing, boolean framesSaved)
            throws Exception {
        List<List<Double>> first = new ArrayList<>();
        int[] frameAtSave = new int[1];
        Show show = (s, r) -> {
            first.add(new ArrayList<>(r.getNMAs().getEigenvalues()));
            TrajectoryReopenRecordTest.oneMode(s, r);
        };
        Show player = (s, r) -> {
            TrajectoryReopenRecordTest.otherSelection(s, r);
            DynamicsController dynamics = DynamicsController.getDefault();
            javax.swing.SwingUtilities.invokeAndWait(() -> {
                dynamics.setStructure(s);
                if (playing) {
                    dynamics.play();
                } else {
                    dynamics.setCurentFrame(11);
                }
            });
            if (playing) {
                // the player has moved on from its starting frame
                long end = System.currentTimeMillis() + 30_000;
                while (Math.round(s.getCurrentFrame()) == 0 && System.currentTimeMillis() < end) {
                    Thread.sleep(5);
                }
            }
            frameAtSave[0] = Math.round(s.getCurrentFrame());
        };
        Saved saved = framesSaved ? TrajectoryReopenRecordTest.showAndSave(tag, show, player)
                : savedAboveTheLimit(tag, show, player);
        RoundTrip.clearSession();
        int r0 = lines(saved.name + " " + REBUILT);
        Structure again = TrajectoryReopenRecordTest.reopen(saved.cws, saved.name);
        Frames reopened = frames(again);
        double largest = largest(saved.shown, reopened);
        int id = nma.getActiveInitialStructureSnapshotIdByStruct(again);
        double startFromNma = Double.NaN;
        if (id < reopened.count) {
            startFromNma = 0;
            for (int k = 0; k < reopened.names.size(); k++) {
                startFromNma = Math.max(startFromNma, TrajectoryReopenRecordTest.dist(reopened.positions.get(k)[id],
                        saved.reference.positions.get(k)[0]));
            }
        }
        int current = Math.round(again.getCurrentFrame());
        chooseTheModesChains(again);
        NMAResult fresh = nma.compNormalModes(again);
        List<Double> eigen = new ArrayList<>(fresh.getNMAs().getEigenvalues());
        double eigenLargest = Double.NaN;
        if (eigen.size() == first.get(0).size()) {
            eigenLargest = 0;
            for (int i = 0; i < eigen.size(); i++) {
                eigenLargest = Math.max(eigenLargest, Math.abs(eigen.get(i) - first.get(0).get(i)));
            }
        }
        record(String.format("%s (%s, frames %s): saved on frame %d; after the save: frame %.3f, playing %b;"
                + " reopened: frames=%d labels=[%s] rebuilt=%d largest"
                + " displacement=%.4f A (%.3e); starting frame %d from the NMA's positions %.4f A; current frame %d;"
                + " a new NMA: %d eigenvalues, largest difference %.3e, bit-equal %b", tag,
                playing ? "playing" : "paused on 11", framesSaved ? "saved" : "not saved", frameAtSave[0],
                saved.frameAfterSave, saved.playingAfterSave,
                reopened.count, reopened.labels, lines(saved.name + " " + REBUILT) - r0, largest, largest, id,
                startFromNma, current, eigen.size(), eigenLargest, eigen.equals(first.get(0))));
        assertFalse("after the save the player is stopped", saved.playingAfterSave);
        if (playing) {
            // where it was when the save stopped it, not the first frame the player's stop puts it on
            assertTrue("after the save the screen stays on the frame it showed, not the first: " + saved.frameAfterSave,
                    saved.frameAfterSave != 0f);
        } else {
            assertEquals("paused on 11: after the save the screen stays on 11", 11f, saved.frameAfterSave, 0f);
        }
        assertEquals("after the reopen the screen shows the starting frame", id, current);
        assertEquals("not shown: " + notShown(saved.name), "", notShown(saved.name));
        assertEquals("rebuilt only when the frames were not saved", framesSaved ? r0 : r0 + 1,
                lines(saved.name + " " + REBUILT));
        assertEquals("frames", saved.shown.count, reopened.count);
        assertTrue("the frames shown: " + largest, framesSaved ? bitEqual(saved.shown, reopened)
                : largest <= ShownTrajectory.REOPEN_TOLERANCE);
        assertEquals("labels as shown", "7", reopened.labels);
        assertTrue("the starting frame holds the NMA's positions: " + startFromNma, startFromNma <= 0.00005);
        assertTrue("a new NMA reads those positions: " + eigenLargest, eigen.equals(first.get(0)));
    }

    @Test
    public void iSavedPausedOnFrame11Rebuilt() throws Exception {
        savedWhileThePlayerShowsAnotherFrame("i1", false, false);
    }

    @Test
    public void iSavedPausedOnFrame11FramesSaved() throws Exception {
        savedWhileThePlayerShowsAnotherFrame("i2", false, true);
    }

    @Test
    public void iSavedWhilePlayingRebuilt() throws Exception {
        savedWhileThePlayerShowsAnotherFrame("i3", true, false);
    }

    @Test
    public void iSavedWhilePlayingFramesSaved() throws Exception {
        savedWhileThePlayerShowsAnotherFrame("i4", true, true);
    }

    // ---------------------------------------------------------------- k, the margin at the screen's largest amplitude

    /**
     * Case k (apply 115 A3): the margin at the largest amplitude the mode panel allows (25 A: its slider spans -50 to 50
     * in steps of 0.5 A), on outp (3,173 atoms, 407 network nodes: the largest structure the fixtures hold with a saved
     * NMA; 1z8o has 3,168 protein atoms, 402 nodes), for one mode and for a signed pair: the rebuild's largest
     * displacement from the frames shown, and the record's check. Above 0.0002 A (a margin under 5) is a finding.
     */
    private static void marginAtTheLargestAmplitude(String tag, Show show, String labels) throws Exception {
        int dialogs = DIALOGS.size();
        Saved saved = savedAboveTheLimit(tag, (s, r) -> {
            nma.getLatestActiveModeTrajectoryByStruct(s).setAmplitude(25f);
            show.show(s, r);
        }, null);
        ShownTrajectory savedRecord = (ShownTrajectory) saved.record;
        int r0 = lines(saved.name + " " + REBUILT);
        Structure again = TrajectoryReopenRecordTest.reopen(saved.cws, saved.name);
        Frames reopened = frames(again);
        double largest = largest(saved.shown, reopened);
        String check = RoundTrip.linesWith(saved.name + " " + REBUILT).trim();
        record(String.format("k %s: amplitude %.1f, frames %d (skipped-frame dialogs %d), labels [%s]; rebuilt=%d,"
                + " largest displacement from the frames shown %.4f A (%.3e), margin %.1f; check: %s", tag,
                savedRecord.amplitude, savedRecord.frameCount, DIALOGS.size() - dialogs, reopened.labels,
                lines(saved.name + " " + REBUILT) - r0, largest, largest, ShownTrajectory.REOPEN_TOLERANCE / largest,
                check.isEmpty() ? notShown(saved.name) : check.substring(check.lastIndexOf('\n') + 1)));
        assertEquals("the sweep's amplitude", 25f, savedRecord.amplitude, 0f);
        assertEquals("not shown: " + notShown(saved.name), "", notShown(saved.name));
        assertEquals("rebuilt", r0 + 1, lines(saved.name + " " + REBUILT));
        assertEquals("frames", saved.shown.count, reopened.count);
        assertTrue("within the record: " + largest, largest <= ShownTrajectory.REOPEN_TOLERANCE);
        assertEquals("labels as shown", labels, reopened.labels);
    }

    @Test
    public void kOneModeAtTheLargestAmplitude() throws Exception {
        marginAtTheLargestAmplitude("k1", TrajectoryReopenRecordTest::oneMode, "7");
    }

    @Test
    public void kASignedPairAtTheLargestAmplitude() throws Exception {
        marginAtTheLargestAmplitude("k2", TrajectoryReopenRecordTest::signedPanel, "7,-8");
    }

    // ---------------------------------------------------------------- e, f, as before

    /** Case e: B2b-6a's files above the limit, saved before records: no trajectory, and the line says why, as before. */
    @Test
    public void eOldFilesAboveTheLimitShowNone() throws Exception {
        for (String tag : new String[]{"iv", "ivc", "ivs"}) {
            File cws = TrajectoryReopenRecordTest.oldSave(tag);
            int before = lines(NOT_SHOWN);
            int rebuilt = lines(REBUILT);
            Structure again = TrajectoryReopenRecordTest.reopen(cws, "reopen_" + tag);
            TrajectoryReopenRecordTest.showsNone("e " + tag, again, before,
                    "reopen_" + tag + " not shown on reopen: its frames were not saved");
            assertEquals("no rebuild", rebuilt, lines(REBUILT));
            NetworkFixture.close(again);
            RoundTrip.clearSession();
        }
    }

    /** Case f: below the limit, the saved frames are shown through the saved-frames path, as before. */
    @Test
    public void fBelowTheLimitSavedFramesAsBefore() throws Exception {
        Saved saved = TrajectoryReopenRecordTest.showAndSave("f", TrajectoryReopenRecordTest::oneMode,
                TrajectoryReopenRecordTest::otherSelection);
        assertTrue("the frames are saved", TrajectoryReopenRecordTest.state(saved.cws).contains("AtomPositionsData"));
        RoundTrip.clearSession();
        int rebuilt = lines(REBUILT);
        String loading = "Loading persisted trajectory data for (Workspace Load): " + saved.name;
        int loads = lines(loading);
        Structure again = TrajectoryReopenRecordTest.reopen(saved.cws, saved.name);
        Frames reopened = frames(again);
        record("f reopened: frames=" + reopened.count + " labels=[" + reopened.labels + "] saved-frames path="
                + (lines(loading) - loads) + " rebuilt=" + (lines(REBUILT) - rebuilt) + " bit-equal="
                + bitEqual(saved.shown, reopened));
        assertEquals("through the saved-frames path", loads + 1, lines(loading));
        assertEquals("no rebuild", rebuilt, lines(REBUILT));
        assertTrue("the frames shown, bit for bit", bitEqual(saved.shown, reopened));
        assertEquals("labels", "7", reopened.labels);
    }

    private static int errorLines() {
        int n = 0;
        for (String line : RoundTrip.linesWith("rajectory").split("\n")) {
            n += line.startsWith("ERROR|") ? 1 : 0;
        }
        return n;
    }
}
