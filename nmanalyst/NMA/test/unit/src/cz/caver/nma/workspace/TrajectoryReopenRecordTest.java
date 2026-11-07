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
import java.nio.ByteBuffer;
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
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        nma = NetworkFixture.nma;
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

    /**
     * Selects other modes (a combination of 9 and 10) and moves the amplitude slider, without computing. A combination,
     * not a single mode: a test session's load cannot restore a single mode (the restore step stops at the tunnel
     * coloring, NMAController's fireActiveNMAsChangedEvent, which a test session never sets).
     */
    private static void otherSelection(Structure s, NMAResult result) throws Exception {
        noActiveMode(s);
        nma.setActiveCombinationByStruct(s, new NMACombination(-1, s, new LinkedHashSet<>(Arrays.asList(
                NetworkFixture.mode(result, 9), NetworkFixture.mode(result, 10))), java.awt.Color.GRAY), false, false);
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
        assertEquals("the selection is the selection", "9,10", selection(again));
        assertNotNull("the record came back", record);
        assertEquals("the record's snapshot id", field(saved.record, "initialSnapshotId"), field(record, "initialSnapshotId"));
        assertEquals("the snapshot id is the record's", ((Integer) field(record, "initialSnapshotId")).intValue(), snapshotId);
        assertEquals("the record's amplitude is the sweep's", field(saved.record, "amplitude"), field(record, "amplitude"));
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
        // i (a single-mode selection) is left out: a test session's load cannot restore a single mode (see otherSelection)
        String[][] cases = {{"ii", "7,8"}, {"iii", "7,8"}};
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
}
