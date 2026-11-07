package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import cz.caver.nma.NMAConfiguration;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector3f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * A saved workspace records the trajectory that was shown (ShownTrajectory); a reopen shows saved frames only when
 * they match that record, with the labels as shown; a reopen that would rebuild a trajectory shows none and says why
 * (T7, T16, T17). Each case shows a trajectory on outp, saves, and reopens it in a fresh session.
 */
public class TrajectoryReopenRecordTest {

    private static final String RUN_END = "Runnable execution finished";
    private static final String CHART_END = "Chart-based computation runnable finished";
    private static final String NOT_SHOWN = "not shown on reopen";
    private static final String RESTORED = "Processing testListSel state for";
    private static NMAController nma;

    @BeforeClass
    public static void install() throws Exception {
        // the tunnel coloring the load's restore step reaches (NMAController looks it up when built)
        // the load's restore step colours as it restores a mode selection
        NetworkFixture.installColouring(AsyncTrackingTest.RecordingDialogs.class);
        nma = NetworkFixture.nma;
    }

    /** Whatever a case opened is closed after it, failed or not, so that one case cannot hold up the next. */
    @After
    public void closeWhatWasOpened() throws Exception {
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
        System.out.println("REOPEN|" + line);
    }

    /** The frames shown: every amino-acid atom's position in every frame, in the structure's atom order. */
    private static final class Frames {

        int count;
        String labels;
        final List<String> names = new ArrayList<>();
        final List<Vector3f[]> positions = new ArrayList<>();
    }

    private static Frames frames(Structure s) {
        Frames r = new Frames();
        r.count = s.getSnapshotCount();
        r.labels = nma.getActiveTrajectoryModes(s);
        for (Atom a : s.getAtoms()) {
            if (a.getResidue() == null || !a.getResidue().isAminoAcid()) {
                continue;
            }
            Vector3f[] v = new Vector3f[r.count];
            for (int i = 0; i < r.count; i++) {
                Vector3f p = a.getPosition(i);
                v[i] = p == null ? null : new Vector3f(p);
            }
            r.names.add(a.getResidue().getId() + ":" + a.getName());
            r.positions.add(v);
        }
        return r;
    }

    private static double dist(Vector3f a, Vector3f b) {
        double dx = a.x - b.x, dy = a.y - b.y, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** The largest displacement between two sets of frames, frame by frame (NaN when they cannot be paired). */
    private static double largest(Frames a, Frames b) {
        if (a.count != b.count || !a.names.equals(b.names)) {
            return Double.NaN;
        }
        double largest = 0;
        for (int k = 0; k < a.names.size(); k++) {
            for (int f = 0; f < a.count; f++) {
                largest = Math.max(largest, dist(a.positions.get(k)[f], b.positions.get(k)[f]));
            }
        }
        return largest;
    }

    /** Whether two sets of frames hold the same floats, bit for bit. */
    private static boolean bitEqual(Frames a, Frames b) {
        if (a.count != b.count || !a.names.equals(b.names)) {
            return false;
        }
        for (int k = 0; k < a.names.size(); k++) {
            for (int f = 0; f < a.count; f++) {
                Vector3f p = a.positions.get(k)[f], q = b.positions.get(k)[f];
                if (Float.floatToIntBits(p.x) != Float.floatToIntBits(q.x)
                        || Float.floatToIntBits(p.y) != Float.floatToIntBits(q.y)
                        || Float.floatToIntBits(p.z) != Float.floatToIntBits(q.z)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int lines(String fragment) {
        String all = RoundTrip.linesWith(fragment);
        return all.isEmpty() ? 0 : all.split("\n").length;
    }

    private static void waitForLines(String fragment, int count) throws Exception {
        long end = System.currentTimeMillis() + 300_000;
        while (lines(fragment) < count && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertTrue("the run did not end: " + fragment, lines(fragment) >= count);
    }

    private static Collection<?> runningEntries() throws Exception {
        Field f = NMAController.class.getDeclaredField("activeTrajectoryTasks");
        f.setAccessible(true);
        return ((Map<?, ?>) f.get(nma)).keySet();
    }

    private static void waitForWorkers() throws Exception {
        long end = System.currentTimeMillis() + 120_000;
        while (System.currentTimeMillis() < end && !runningEntries().isEmpty()) {
            Thread.sleep(20);
        }
        SwingUtilities.invokeAndWait(() -> {
        });
        SwingUtilities.invokeAndWait(() -> {
        });
    }

    private static boolean save(File target) throws Exception {
        RoundTrip.isolate();
        RoundTrip.workspace.addWorkspaceListener(nma);
        RoundTrip.workspace.addWorkspaceDataListener(nma);
        try {
            return RoundTrip.workspace.save(target, true, true);
        } finally {
            RoundTrip.workspace.removeWorkspaceListener(nma);
            RoundTrip.workspace.removeWorkspaceDataListener(nma);
        }
    }

    /** Loads a workspace in a fresh session and waits for its trajectory's processing and the labels' restore. */
    private static Structure reopen(File cws, String name) throws Exception {
        RoundTrip.clearSession();
        RoundTrip.asAFreshStart();
        RoundTrip.isolate();
        RoundTrip.structures.addStructureListener(nma);
        RoundTrip.workspace.addWorkspaceListener(nma);
        RoundTrip.workspace.addWorkspaceDataListener(nma);
        RoundTrip.workspace.addWorkspaceStateListener(nma);
        String exit = "processTrajectory EXIT: " + name;
        int exits = lines(exit);
        int restores = lines(RESTORED);
        boolean loaded;
        try {
            ExecutorService loader = Executors.newSingleThreadExecutor();
            try {
                loaded = loader.submit(() -> RoundTrip.workspace.load(cws)).get(600, TimeUnit.SECONDS);
            } finally {
                loader.shutdown();
            }
        } finally {
            RoundTrip.structures.removeStructureListener(nma);
            RoundTrip.workspace.removeWorkspaceListener(nma);
            RoundTrip.workspace.removeWorkspaceDataListener(nma);
            RoundTrip.workspace.removeWorkspaceStateListener(nma);
        }
        assertTrue("the workspace did not load: " + cws.getName(), loaded);
        // the load returns before its trajectory's processing ends on its own thread
        waitForLines(exit, exits + 1);
        // then the load's last EDT step, which restores the selection and the labels
        waitForLines(RESTORED, restores + 1);
        waitForWorkers();
        Structure again = RoundTrip.structure(name);
        assertNotNull("the structure came back: " + name, again);
        String why = RoundTrip.linesWith(name + " " + NOT_SHOWN).trim();
        if (!why.isEmpty()) {
            record(name + " log: " + why.substring(why.lastIndexOf('\n') + 1));
        }
        return again;
    }

    /** The record of what the structure's trajectory shows, or null (none in a tree without records). */
    private static Object shownRecord(Structure s) throws Exception {
        try {
            Method m = NMAController.class.getMethod("getShownTrajectory", Structure.class);
            return m.invoke(nma, s);
        } catch (NoSuchMethodException none) {
            return null;
        }
    }

    private static Object field(Object record, String name) throws Exception {
        return record.getClass().getField(name).get(record);
    }

    private static float[] sample(Object record) throws Exception {
        return (float[]) record.getClass().getMethod("getSample").invoke(record);
    }

    /** The bytes of the saved workspace's state (its gzipped XStream stream), to find the names it holds. */
    private static String state(File cws) throws Exception {
        try (ZipFile zip = new ZipFile(cws)) {
            ZipEntry entry = zip.getEntry("state");
            assertNotNull("the workspace has a state", entry);
            try (InputStream in = new GZIPInputStream(zip.getInputStream(entry))) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[65536];
                int n;
                while ((n = in.read(buffer)) > 0) {
                    out.write(buffer, 0, n);
                }
                return new String(out.toByteArray(), StandardCharsets.ISO_8859_1);
            }
        }
    }

    private interface Show {

        void show(Structure s, NMAResult result) throws Exception;
    }

    /** What a case left: the frames and labels shown, the record, the reference positions, the saved file. */
    private static final class Saved {

        Frames shown;
        Object record;
        Frames reference;
        File cws;
        String name;
    }

    private static Saved showAndSave(String tag, Show show, Show afterShown) throws Exception {
        String name = "reopen_" + tag;
        Structure s = NetworkFixture.open(NetworkFixture.outp(), name);
        NMAResult result = NetworkFixture.modes(s);
        List<String> names = NetworkFixture.chosenChains(s);
        List<com.caversoft.structure.primary.Chain> chains = s.getChains().stream()
                .filter(ch -> names.contains(ch.getIdentifier())).collect(Collectors.toList());
        nma.getInitialPositionMapByStruct(s, 0);
        ModeTrajectory trajectory = new ModeTrajectory.Builder(s, null).chains(chains).amplitude(5f).build();
        nma.addActiveModeTrajectorySet(s, trajectory);
        Saved saved = new Saved();
        saved.name = name;
        saved.reference = frames(s);
        show.show(s, result);
        saved.shown = frames(s);
        saved.record = shownRecord(s);
        if (saved.record != null) {
            record(tag + " record: atoms per frame " + s.getAtomPositions().getSnapshot(0).size() + ", sample values "
                    + sample(saved.record).length + ", frames " + field(saved.record, "frameCount") + ", step "
                    + field(saved.record, "sampleStep"));
        }
        if (afterShown != null) {
            afterShown.show(s, result);
        }
        saved.cws = new File(RoundTrip.folder("reopen-record/" + tag), tag + ".cws");
        assertTrue("saved", save(saved.cws));
        record(tag + " shown: frames=" + saved.shown.count + " labels=[" + saved.shown.labels + "] record="
                + (saved.record != null) + " bytes=" + saved.cws.length());
        NetworkFixture.close(s);
        return saved;
    }

    private static void oneMode(Structure s, NMAResult result) throws Exception {
        int ends = lines(RUN_END);
        nma.setActiveModeByStruct(s, NetworkFixture.mode(result, 7), false);
        nma.computeTraj(s);
        waitForLines(RUN_END, ends + 1);
        waitForWorkers();
    }

    private static void column(Structure s, NMAResult result, float[] phases) throws Exception {
        RoundTrip.structures.setActiveStructure(s);
        nma.addModeInActiveCombinationOrCreate(s, Arrays.asList(NetworkFixture.mode(result, 7), NetworkFixture.mode(result, 8)));
        NMACombination combination = nma.getActiveCombinationByStruct(s);
        NMACombination column = new NMACombination(-1, s, new LinkedHashSet<>(combination.getNmaSet()), java.awt.Color.GRAY);
        column.setPhases(new ArrayList<>(Arrays.asList(phases[0], phases[1])));
        nma.setActiveCnmvPhaseSelection(column);
    }

    private static void noActiveMode(Structure s) throws Exception {
        Field f = NMAController.class.getDeclaredField("activeModeStructMap");
        f.setAccessible(true);
        ((Map<?, ?>) f.get(nma)).remove(s);
    }

    private static void signedPanel(Structure s, NMAResult result) throws Exception {
        column(s, result, new float[]{1f, -1f});
        noActiveMode(s);
        int ends = lines(RUN_END);
        nma.computeTraj(s);
        waitForLines(RUN_END, ends + 1);
        waitForWorkers();
    }

    private static void cnmv(Structure s, NMAResult result) throws Exception {
        column(s, result, new float[]{1f, -1f});
        int ends = lines(CHART_END);
        assertTrue(nma.computeCombineTrajFromChart() != null);
        waitForLines(CHART_END, ends + 1);
        waitForWorkers();
    }

    /** Selects another mode (9) and moves the amplitude slider, without computing. */
    private static void otherSelection(Structure s, NMAResult result) throws Exception {
        nma.setActiveModeByStruct(s, NetworkFixture.mode(result, 9), false);
        ModeTrajectory latest = nma.getLatestActiveModeTrajectoryByStruct(s);
        if (latest != null) {
            latest.setAmplitude(9f);
        }
    }

    /** The panel with no structure selected: it gives the save no ModeTrajectory for the structure. */
    private static void noPanelStructure(Structure s, NMAResult result) throws Exception {
        otherSelection(s, result);
        Field f = NMAController.class.getDeclaredField("activeModeTrajectoryStructSetMap");
        f.setAccessible(true);
        ((Map<?, ?>) f.get(nma)).remove(s);
        assertNull("no ModeTrajectory for the save", nma.getTopCompModeTrajectory(s));
    }

    /** The selection: the single mode's number, or the combination's numbers in order. */
    private static String selection(Structure s) {
        if (nma.getActiveModeByStruct(s) != null) {
            return "mode " + (nma.getActiveModeByStruct(s).getNumber() + 1);
        }
        NMACombination c = nma.getActiveCombinationByStruct(s);
        return c == null ? "none" : c.getNmaSet().stream().map(m -> String.valueOf(m.getNumber() + 1))
                .collect(Collectors.joining(","));
    }

    /** Case a: the reopen shows the frames shown, their labels, the selection as selected, the record's snapshot id. */
    private static void reopensAsShown(String tag, Show show, Show afterShown, String labels) throws Exception {
        Saved saved = showAndSave(tag, show, afterShown);
        assertEquals("labels shown", labels, saved.shown.labels);
        Structure again = reopen(saved.cws, saved.name);
        Frames reopened = frames(again);
        double largest = largest(saved.shown, reopened);
        Object record = shownRecord(again);
        int snapshotId = nma.getActiveInitialStructureSnapshotIdByStruct(again);
        double fromReference = Double.NaN;
        if (snapshotId < reopened.count) {
            fromReference = 0;
            for (int k = 0; k < reopened.names.size(); k++) {
                fromReference = Math.max(fromReference,
                        dist(reopened.positions.get(k)[snapshotId], saved.reference.positions.get(k)[0]));
            }
        }
        record(tag + String.format(" reopened: frames=%d labels=[%s] largest displacement=%.4f A record=%s"
                + " snapshot id=%d (record %s) its frame from the NMA's positions=%.4f A selection=%s",
                reopened.count, reopened.labels, largest, record != null, snapshotId,
                record == null ? "-" : String.valueOf(field(record, "initialSnapshotId")), fromReference,
                selection(again)));
        assertEquals("frames", saved.shown.count, reopened.count);
        assertTrue("largest displacement " + largest, largest < 0.00005);
        assertEquals("labels as shown", labels, reopened.labels);
        assertEquals("the selection is the selection", "mode 9", selection(again));
        assertNotNull("the record came back", record);
        assertEquals("the record's snapshot id", field(saved.record, "initialSnapshotId"), field(record, "initialSnapshotId"));
        assertEquals("the snapshot id is the record's", ((Integer) field(record, "initialSnapshotId")).intValue(), snapshotId);
        assertEquals("the record's amplitude is the sweep's", field(saved.record, "amplitude"), field(record, "amplitude"));
        assertTrue("the record came back whole: its sample", Arrays.equals(sample(saved.record), sample(record)));
        assertTrue("the snapshot id's frame is the NMA's positions: " + fromReference, fromReference <= 0.001);
        NetworkFixture.close(again);
        RoundTrip.clearSession();
    }

    @Test
    public void aOneModeReopensAsShown() throws Exception {
        reopensAsShown("a1", TrajectoryReopenRecordTest::oneMode, TrajectoryReopenRecordTest::otherSelection, "7");
    }

    @Test
    public void aSignedPanelReopensAsShown() throws Exception {
        reopensAsShown("a2", TrajectoryReopenRecordTest::signedPanel, TrajectoryReopenRecordTest::otherSelection, "7,-8");
    }

    @Test
    public void aCnmvReopensAsShown() throws Exception {
        reopensAsShown("a3", TrajectoryReopenRecordTest::cnmv, TrajectoryReopenRecordTest::otherSelection, "7,-8");
    }

    @Test
    public void bNoStructureSelectedReopensAsShown() throws Exception {
        reopensAsShown("b", TrajectoryReopenRecordTest::signedPanel, TrajectoryReopenRecordTest::noPanelStructure, "7,-8");
    }

    /** What a reopen that shows no trajectory leaves: one frame, no labels, a line saying why, the phases kept. */
    private static void showsNone(String tag, Structure again, int notShownBefore, String why) {
        String lines = RoundTrip.linesWith(NOT_SHOWN);
        record(tag + " reopened: frames=" + again.getSnapshotCount() + " labels=[" + nma.getActiveTrajectoryModes(again)
                + "] phases=" + (nma.getActiveCombinationByStruct(again) == null ? "none"
                : String.valueOf(nma.getActiveCombinationByStruct(again).getPhases()))
                + " not-shown lines=" + (lines(NOT_SHOWN) - notShownBefore));
        assertEquals("no trajectory shown", 1, again.getSnapshotCount());
        assertNull("no labels", nma.getActiveTrajectoryModes(again));
        assertTrue("a line says why", lines(NOT_SHOWN) > notShownBefore && lines.contains(why));
    }

    /** B2b-6a's saves (made at a62e3ea95, before records), from the fixtures, copied into the test home. */
    private static File oldSave(String tag) throws Exception {
        File fixture = new File(System.getProperty("user.home"), "nmanalyst/b2b6a-saved/" + tag + ".cws");
        if (!fixture.isFile()) {
            record("f " + tag + ": SKIPPED, no fixture " + fixture);
            Assume.assumeTrue("the fixture b2b6a-saved is absent", false);
        }
        File copy = new File(RoundTrip.folder("reopen-record/old"), tag + ".cws");
        Files.copy(fixture.toPath(), copy.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        return copy;
    }

    @Test
    public void fOldFilesWithSavedFramesOpenAsBefore() throws Exception {
        String[][] cases = {{"i", "7"}, {"ii", "7,8"}, {"iii", "7,8"}};
        for (String[] c : cases) {
            File cws = oldSave(c[0]);
            Structure again = reopen(cws, "reopen_" + c[0]);
            Frames reopened = frames(again);
            record("f " + c[0] + " reopened: frames=" + reopened.count + " labels=[" + reopened.labels + "]");
            assertEquals("frames", 17, reopened.count);
            assertEquals("labels as before", c[1], reopened.labels);
            NetworkFixture.close(again);
            RoundTrip.clearSession();
        }
    }

    @Test
    public void cAboveTheAtomLimitShowsNone() throws Exception {
        NMAConfiguration configuration = NMAConfiguration.getDefault();
        Object threshold = configuration.getParameter("TRAJECTORY_ATOM_THRESHOLD");
        configuration.setParameter("TRAJECTORY_ATOM_THRESHOLD", 1000);
        try {
            Saved saved = showAndSave("c", TrajectoryReopenRecordTest::signedPanel, null);
            String state = state(saved.cws);
            record("c saved: record=" + state.contains("shownSample") + " frames=" + state.contains("atomPositionsData"));
            assertTrue("the record is saved", state.contains("shownSample"));
            int before = lines(NOT_SHOWN);
            Structure again = reopen(saved.cws, saved.name);
            showsNone("c", again, before, "reopen_c not shown on reopen: its frames were not saved");
            assertEquals("the phases are kept", Arrays.asList(1f, -1f), nma.getActiveCombinationByStruct(again).getPhases());
            NetworkFixture.close(again);
        } finally {
            configuration.setParameter("TRAJECTORY_ATOM_THRESHOLD", threshold);
            RoundTrip.clearSession();
        }
    }

    /** The memory-error fallback called directly, the structure itself selected: nothing shown, no wait, no error. */
    @Test
    public void dFallbackShowsNone() throws Exception {
        String name = "reopen_d";
        Structure s = NetworkFixture.open(NetworkFixture.outp(), name);
        NMAResult result = NetworkFixture.modes(s);
        List<String> names = NetworkFixture.chosenChains(s);
        List<com.caversoft.structure.primary.Chain> chains = s.getChains().stream()
                .filter(ch -> names.contains(ch.getIdentifier())).collect(Collectors.toList());
        nma.getInitialPositionMapByStruct(s, 0);
        ModeTrajectory trajectory = new ModeTrajectory.Builder(s, null).chains(chains).amplitude(5f).build();
        nma.addActiveModeTrajectorySet(s, trajectory);
        signedPanel(s, result);
        Frames shown = frames(s);
        RoundTrip.structures.setActiveStructure(s);
        cz.caver.nma.StorableNMATrajectory storable = new cz.caver.nma.StorableNMATrajectory(trajectory.getAmplitude(),
                trajectory.getTrajRangeNegPos(), names, "", s.getSnapshotCount(),
                nma.getActiveInitialStructureSnapshotIdByStruct(s), nma.getActiveTrajectoryModeNumbers(s));
        Method schedule = NMAController.class.getDeclaredMethod("scheduleTrajectoryRecomputation",
                Structure.class, cz.caver.nma.StorableNMATrajectory.class);
        schedule.setAccessible(true);
        String done = "Trajectory recomputation completed for: " + name;
        String failed = "Failed to compute trajectory for " + name;
        String error = "Error recomputing trajectory for " + name;
        String notShown = name + " " + NOT_SHOWN;
        int d0 = lines(done), f0 = lines(failed), e0 = lines(error), n0 = lines(notShown);
        int timeouts0 = lines("Timed out waiting for structure update");
        schedule.invoke(nma, s, storable);
        long end = System.currentTimeMillis() + 180_000;
        while (lines(done) == d0 && lines(failed) == f0 && lines(error) == e0 && lines(notShown) == n0
                && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        waitForWorkers();
        Frames after = frames(s);
        List<Float> phases = nma.getActiveCombinationByStruct(s).getPhases();
        record("d fallback: completed=" + (lines(done) - d0) + " failed=" + (lines(failed) - f0) + " error="
                + (lines(error) - e0) + " not shown=" + (lines(notShown) - n0) + " timeouts(10 s wait)="
                + (lines("Timed out waiting for structure update") - timeouts0) + " frames bit-equal=" + bitEqual(shown, after)
                + " phases=" + phases);
        assertEquals("the fallback says why", n0 + 1, lines(notShown));
        assertEquals("no recompute", d0, lines(done));
        assertEquals("no failure", f0, lines(failed));
        assertEquals("no error", e0, lines(error));
        assertEquals("no 10 s wait", timeouts0, lines("Timed out waiting for structure update"));
        assertTrue("nothing written", bitEqual(shown, after));
        assertEquals("the phases are kept", Arrays.asList(1f, -1f), phases);
        NetworkFixture.close(s);
        RoundTrip.clearSession();
    }

    /** The record's sample moved by delta at one sampled atom of one frame, as a file whose frames differ by it. */
    private static void shiftRecord(Structure s, float delta) throws Exception {
        Object record = shownRecord(s);
        assertNotNull("a record to shift", record);
        Class<?> type = record.getClass();
        float[] sample = sample(record);
        int atoms = s.getAtomPositions().getSnapshot(0).size();
        int step = (Integer) field(record, "sampleStep");
        int sampled = (atoms + step - 1) / step;
        sample[(3 * sampled + 7) * 3] += delta;   // frame 3, the 8th sampled atom, its x
        Object shifted = type.getConstructors()[0].newInstance(field(record, "button"), field(record, "modes"),
                field(record, "signs"), field(record, "amplitude"), field(record, "trajRangeNegPos"), field(record, "chains"),
                field(record, "sideChainSpan"), field(record, "coefficients"), field(record, "nmaResultId"),
                field(record, "initialSnapshotId"), field(record, "sampleStep"), field(record, "frameCount"), sample);
        Field map = NMAController.class.getDeclaredField("shownTrajectoryByStruct");
        map.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<Structure, Object> records = (Map<Structure, Object>) map.get(nma);
        records.put(s, shifted);
    }

    @Test
    public void eFramesOffTheRecordShowNone() throws Exception {
        Saved saved = showAndSave("e1", TrajectoryReopenRecordTest::oneMode, (s, r) -> {
            otherSelection(s, r);
            shiftRecord(s, 0.01f);
        });
        int before = lines(NOT_SHOWN);
        Structure again = reopen(saved.cws, saved.name);
        showsNone("e1", again, before, "reopen_e1 not shown on reopen: its saved frames differ from the record");
        assertTrue("the line names the frame", RoundTrip.linesWith(NOT_SHOWN).contains("at frame 3"));
        NetworkFixture.close(again);
        RoundTrip.clearSession();
    }

    @Test
    public void eFramesWithinTheRecordShow() throws Exception {
        Saved saved = showAndSave("e2", TrajectoryReopenRecordTest::oneMode, (s, r) -> {
            otherSelection(s, r);
            shiftRecord(s, 0.0001f);
        });
        Structure again = reopen(saved.cws, saved.name);
        Frames reopened = frames(again);
        double largest = largest(saved.shown, reopened);
        record("e2 reopened: frames=" + reopened.count + " labels=[" + reopened.labels + "] largest=" + largest);
        assertTrue("the frames are shown", largest < 0.00005);
        assertEquals("labels", "7", reopened.labels);
        NetworkFixture.close(again);
        RoundTrip.clearSession();
    }

    @Test
    public void fOldFilesThatWouldRebuildShowNone() throws Exception {
        for (String tag : new String[]{"iv", "ivc", "ivs"}) {
            File cws = oldSave(tag);
            int before = lines(NOT_SHOWN);
            Structure again = reopen(cws, "reopen_" + tag);
            showsNone("f " + tag, again, before, "reopen_" + tag + " not shown on reopen: its frames were not saved");
            NetworkFixture.close(again);
            RoundTrip.clearSession();
        }
    }

    @Test
    public void gCompressionIsLossless() throws Exception {
        NMAConfiguration configuration = NMAConfiguration.getDefault();
        Object setting = configuration.getParameter(NMAConfiguration.PARAM_COMPRESS_TRAJECTORIES);
        File on = new File(RoundTrip.folder("reopen-record/g"), "g_on.cws");
        File off = new File(RoundTrip.folder("reopen-record/g"), "g_off.cws");
        Frames shown;
        try {
            Saved first = showAndSave("g", TrajectoryReopenRecordTest::oneMode, (s, r) -> {
                otherSelection(s, r);
                assertTrue("saved with the setting as it stands", save(on));
                configuration.setParameter(NMAConfiguration.PARAM_COMPRESS_TRAJECTORIES, Boolean.FALSE);
                assertTrue("saved with compression off", save(off));
            });
            shown = first.shown;
        } finally {
            configuration.setParameter(NMAConfiguration.PARAM_COMPRESS_TRAJECTORIES, setting);
        }
        String stateOn = state(on), stateOff = state(off);
        record("g default setting=" + setting + " on: bytes=" + on.length() + " compressed="
                + stateOn.contains("compressedAtomPositionsData") + " off: bytes=" + off.length()
                + " compressed=" + stateOff.contains("compressedAtomPositionsData"));
        assertEquals("the default is stored under its name", Boolean.TRUE, setting);
        assertTrue("compressed by default", stateOn.contains("compressedAtomPositionsData"));
        assertFalse("compressed by default", stateOn.contains("atomPositionsData"));
        assertTrue("not compressed when off", stateOff.contains("atomPositionsData"));
        Frames reopenedOn = frames(reopen(on, "reopen_g"));
        NetworkFixture.close(RoundTrip.structure("reopen_g"));
        Frames reopenedOff = frames(reopen(off, "reopen_g"));
        NetworkFixture.close(RoundTrip.structure("reopen_g"));
        record("g reopened: on frames=" + reopenedOn.count + " off frames=" + reopenedOff.count + " on bit-equal to shown=" + bitEqual(shown, reopenedOn) + " off bit-equal to shown="
                + bitEqual(shown, reopenedOff) + " on bit-equal to off=" + bitEqual(reopenedOn, reopenedOff));
        assertTrue("compressed: the frames shown, bit for bit", bitEqual(shown, reopenedOn));
        assertTrue("uncompressed: the frames shown, bit for bit", bitEqual(shown, reopenedOff));
        assertTrue("on and off: the same frames, bit for bit", bitEqual(reopenedOn, reopenedOff));
        RoundTrip.clearSession();
    }
}
