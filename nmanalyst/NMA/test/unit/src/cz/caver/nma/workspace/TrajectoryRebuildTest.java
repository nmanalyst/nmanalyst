package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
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

    @BeforeClass
    public static void install() throws Exception {
        TrajectoryReopenRecordTest.install();
        nma = NetworkFixture.nma;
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
