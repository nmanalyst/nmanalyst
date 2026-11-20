package cz.caver.nma.workspace;

import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.Structure;
import cz.caver.nma.CorrelationSticksFlow;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.util.CorrelationPathCache;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

/**
 * The correlations a structure shows (the sticks' map, the matrix's dataset, the controls' reading) are always those of
 * its present normal modes, compared value for value with a fresh computation of those modes on a structure that never
 * had any. a: the same modes computed again keep the correlations. b: modes imported from a copy of the structure
 * stretched by 10 % along x (the same residues and chains, other modes) take the old correlations off the screen, and a
 * press computes the imported modes' ones. c: a saved workspace with correlations, opened again. d: computed modes'
 * correlations in the cache on disk, then a new copy of the structure with imported modes. e: the other way round. f: a
 * workspace saved with imported modes and their correlations, opened again. g: the matrix shown in the Correlation Chart,
 * filtered by a selection, when modes are imported: the chart's matrix and its filter are taken off. Lines start
 * with "FOLLOW|".
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class CorrelationsFollowModesTest {

    private static final List<String> CHAINS = Collections.singletonList("A");
    private static final List<Structure> OPENED = new ArrayList<>();
    private static int copies;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        try {
            SwingUtilities.invokeAndWait(() -> RoundTrip.structures.clearActiveStructures());
            for (Structure s : OPENED) {
                if (RoundTrip.structures.getStructures().contains(s)) {
                    NetworkFixture.close(s);
                }
            }
            RoundTrip.clearSession();
        } finally {
            NetworkFixture.uninstall();
        }
    }

    private static String key(Residue r) {
        return r.getChain().getIdentifier() + ":" + r.getSequenceNumber();
    }

    /** A dataset's values by residue pair. */
    private static Map<String, Float> values(CorrelationDataset dataset) {
        Map<String, Float> m = new HashMap<>();
        if (dataset != null) {
            for (CorrelationDataItem item : dataset.getDataItems()) {
                m.put(key(item.getRowResidue().getResidue()) + "|" + key(item.getColumnResidue().getResidue()), item.getCorrelation());
            }
        }
        return m;
    }

    /** The sticks' map's values by residue pair (empty when there is none). */
    private static Map<String, Float> sticks(Structure s) {
        Map<String, Float> m = new HashMap<>();
        Map<Residue, Map<Residue, Double>> map = NetworkFixture.nma.getCorrMapByStruct(s);
        if (map != null) {
            map.forEach((a, row) -> row.forEach((b, v) -> m.put(key(a) + "|" + key(b), v.floatValue())));
        }
        return m;
    }

    /** The matrix's dataset: the one the controller holds for the structure's present modes and chains. */
    private static Map<String, Float> matrix(Structure s) throws Exception {
        NMAResult latest = NetworkFixture.nma.getLatestCompletedNMAResultByStructure(s).orElse(null);
        if (latest == null) {
            return Collections.emptyMap();
        }
        Method m = NMAController.class.getDeclaredMethod("getNMAsCorrelationChartResult", NMAs.class, Structure.class, List.class);
        m.setAccessible(true);
        Object chart = m.invoke(NetworkFixture.nma, latest.getNMAs(), s, CHAINS);
        return values(chart == null ? null : NetworkFixture.nma.getPrecomputedCorrelationDatasetMap().get(chart));
    }

    /** How many pairs of the shown values differ from the fresh ones (a pair missing on either side counts). */
    private static int differ(Map<String, Float> shown, Map<String, Float> fresh) {
        int n = 0;
        Set<String> all = new HashSet<>(shown.keySet());
        all.addAll(fresh.keySet());
        for (String k : all) {
            Float a = shown.get(k);
            Float b = fresh.get(k);
            if (a == null || b == null || Float.compare(a, b) != 0) {
                n++;
            }
        }
        return n;
    }

    private static void drain() throws Exception {
        for (int i = 0; i < 5; i++) {
            SwingUtilities.invokeAndWait(() -> {
            });
        }
    }

    private static void waitQuiet(Structure s) throws Exception {
        long end = System.currentTimeMillis() + 180_000L;
        while (System.currentTimeMillis() < end && NetworkFixture.nma.isCorrelationComputationActive(s)) {
            Thread.sleep(200);
        }
        drain();
        Thread.sleep(500);
        drain();
    }

    /** The structure made the only active one, as a user selects it, then the sticks controls pressed for it. */
    private static void press(Structure s, boolean on) throws Exception {
        Set<Structure> one = Collections.singleton(s);
        SwingUtilities.invokeAndWait(() -> {
            RoundTrip.structures.clearActiveStructures();
            RoundTrip.structures.setActiveStructure(s);
            new CorrelationSticksFlow(NetworkFixture.nma).apply(one, on, () -> {
            });
        });
        waitQuiet(s);
    }

    /** What the screen reads for the structure: the sticks' toggle, the controls' reading, the sticks, the matrix. */
    private static String screen(Structure s) throws Exception {
        boolean[] read = new boolean[2];
        SwingUtilities.invokeAndWait(() -> {
            read[0] = NetworkFixture.nma.isCorrelationToggleOn(s);
            read[1] = NetworkFixture.nma.shouldCorrelationToggleShowOn(Collections.singleton(s));
        });
        return "sticks toggle on " + read[0] + ", controls pressed " + read[1] + ", sticks pairs " + sticks(s).size()
                + ", matrix pairs " + matrix(s).size();
    }

    /** 1T3R chain A under the name, active, with computed modes and its correlations computed by a press. */
    private static Structure withCorrelations(String name) throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
        OPENED.add(s);
        NetworkFixture.modes(s);
        press(s, true);
        assertTrue(name + ": the press computed correlations", !sticks(s).isEmpty());
        return s;
    }

    /** Modes read from a file onto the structure, as the NMA window's import does. */
    private static NMAResult importInto(Structure s, File modes) throws Exception {
        NMAResult[] loaded = new NMAResult[1];
        CountDownLatch done = new CountDownLatch(1);
        NetworkFixture.nma.loadNormalModesAsync(s, modes, r -> {
            loaded[0] = r;
            done.countDown();
        });
        assertTrue("the import of " + modes.getName() + " ended", done.await(180, TimeUnit.SECONDS));
        assertNotNull("the import of " + modes.getName() + " gave a result", loaded[0]);
        NetworkFixture.latest().put(s, loaded[0]);
        return loaded[0];
    }

    /**
     * A fresh computation of the correlations of the structure's present modes: on a new copy of 1T3R that never had
     * any, the modes written to a file and read onto it, so that no dataset or cache the controller keeps is used.
     */
    private static Map<String, Float> fresh(Structure s) throws Exception {
        NMAResult latest = NetworkFixture.nma.getLatestCompletedNMAResultByStructure(s).orElse(null);
        assertNotNull("the structure's present modes", latest);
        String name = "follow_fresh_" + (++copies);
        File modes = new File(RoundTrip.folder("follow/" + name), name + "_nma.dat");
        cz.caver.nma.NMAExport.exportNMAResult(latest, modes);
        Structure copy = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
        try {
            return values(NetworkFixture.correlations(importInto(copy, modes), CHAINS));
        } finally {
            NetworkFixture.close(copy);
        }
    }

    /** A copy of 1T3R stretched by 10 % along x (same residues, same chains, other modes), its modes written to a file. */
    private static File stretchedModes(String name) throws Exception {
        File dir = RoundTrip.folder("follow/" + name);
        File pdb = new File(dir, name + ".pdb");
        List<String> out = new ArrayList<>();
        for (String line : Files.readAllLines(NetworkFixture.t3r().toPath(), StandardCharsets.ISO_8859_1)) {
            if ((line.startsWith("ATOM  ") || line.startsWith("HETATM")) && line.length() >= 54) {
                double x = Double.parseDouble(line.substring(30, 38).trim()) * 1.10;
                double y = Double.parseDouble(line.substring(38, 46).trim());
                double z = Double.parseDouble(line.substring(46, 54).trim());
                line = line.substring(0, 30) + String.format(Locale.ROOT, "%8.3f%8.3f%8.3f", x, y, z) + line.substring(54);
            }
            out.add(line);
        }
        Files.write(pdb.toPath(), out, StandardCharsets.ISO_8859_1);
        Structure copy = NetworkFixture.open(pdb, name, "A");
        File modes = new File(dir, name + "_nma.dat");
        try {
            cz.caver.nma.NMAExport.exportNMAResult(NetworkFixture.modes(copy), modes);
        } finally {
            NetworkFixture.close(copy);
        }
        return modes;
    }

    /** The session saved to the file and opened again as File, Load Workspace does; the structure of that name after it. */
    private static Structure saveAndOpen(String name, File cws) throws Exception {
        RoundTrip.isolate();
        RoundTrip.workspace.addWorkspaceListener(NetworkFixture.nma);
        RoundTrip.workspace.addWorkspaceDataListener(NetworkFixture.nma);
        try {
            assertTrue(name + ": the workspace was saved", RoundTrip.workspace.save(cws, true, true));
        } finally {
            RoundTrip.workspace.removeWorkspaceListener(NetworkFixture.nma);
            RoundTrip.workspace.removeWorkspaceDataListener(NetworkFixture.nma);
        }
        RoundTrip.clearSession();
        RoundTrip.asAFreshStart();
        RoundTrip.isolate();
        NMAController nma = NetworkFixture.nma;
        RoundTrip.structures.addStructureListener(nma);
        RoundTrip.workspace.addWorkspaceListener(nma);
        RoundTrip.workspace.addWorkspaceDataListener(nma);
        RoundTrip.workspace.addWorkspaceStateListener(nma);
        boolean loaded;
        try {
            ExecutorService loader = Executors.newSingleThreadExecutor();
            try {
                loaded = loader.submit(() -> RoundTrip.workspace.load(cws)).get(300, TimeUnit.SECONDS);
            } finally {
                loader.shutdown();
            }
        } finally {
            RoundTrip.structures.removeStructureListener(nma);
            RoundTrip.workspace.removeWorkspaceListener(nma);
            RoundTrip.workspace.removeWorkspaceDataListener(nma);
            RoundTrip.workspace.removeWorkspaceStateListener(nma);
        }
        assertTrue(name + ": the workspace opened", loaded);
        Structure again = RoundTrip.structure(name);
        assertNotNull(name + ": the structure is back", again);
        OPENED.add(again);
        long end = System.currentTimeMillis() + 120_000L;
        while (System.currentTimeMillis() < end && sticks(again).isEmpty()) {
            Thread.sleep(250);
        }
        drain();
        return again;
    }

    /** a: the same modes computed again: the correlations shown are those of the present modes. */
    @Test
    public void a_theSameModesAgainKeepTheirCorrelations() throws Exception {
        Structure s = withCorrelations("follow_a");
        Map<String, Float> before = sticks(s);
        NetworkFixture.modes(s);
        drain();
        Map<String, Float> fresh = fresh(s);
        int st = differ(sticks(s), fresh);
        int mx = differ(matrix(s), fresh);
        System.out.println("FOLLOW|a|pairs " + fresh.size() + "; differ from a fresh computation: sticks " + st + ", matrix " + mx
                + "; the old correlations differ from the fresh ones in " + differ(before, fresh));
        assertEquals("a: the sticks' correlations after the same modes again", 0, st);
        assertEquals("a: the matrix's correlations after the same modes again", 0, mx);
        press(s, false);
    }

    /** b: modes that differ, imported while the sticks show: the old correlations leave the screen; a press computes the new. */
    @Test
    public void b_importedModesTakeTheOldCorrelationsOffAndAPressComputesTheirs() throws Exception {
        File modes = stretchedModes("follow_b_stretched");
        Structure s = withCorrelations("follow_b");
        Map<String, Float> old = sticks(s);
        System.out.println("FOLLOW|b|before the import: " + screen(s));
        NMAResult imported = importInto(s, modes);
        waitQuiet(s);
        NMAResult latest = NetworkFixture.nma.getLatestCompletedNMAResultByStructure(s).orElse(null);
        String after = screen(s);
        boolean toggleOn = NetworkFixture.nma.isCorrelationToggleOn(s);
        Map<String, Float> sticksNow = sticks(s);
        Map<String, Float> matrixNow = matrix(s);
        Map<String, Float> fresh = fresh(s);
        System.out.println("FOLLOW|b|after the import: " + after + "; the present modes are the imported " + (latest == imported)
                + "; the imported modes' correlations differ from the old ones in " + differ(old, fresh) + " of " + fresh.size());
        assertTrue("b: the imported modes give other correlations (the case's premise)", differ(old, fresh) > 0);
        assertTrue("b: after the import no sticks are drawn", sticksNow.isEmpty());
        assertTrue("b: after the import the matrix shows no correlations", matrixNow.isEmpty());
        assertFalse("b: after the import the sticks are switched off", toggleOn);
        assertFalse("b: after the import the controls read up", after.contains("controls pressed true"));
        press(s, true);
        int st = differ(sticks(s), fresh);
        int mx = differ(matrix(s), fresh);
        System.out.println("FOLLOW|b|after the next press: " + screen(s) + "; differ from a fresh computation: sticks " + st + ", matrix " + mx
                + "; from the old modes' correlations: sticks " + differ(sticks(s), old));
        assertEquals("b: the next press shows the imported modes' correlations (sticks)", 0, st);
        assertEquals("b: the next press shows the imported modes' correlations (matrix)", 0, mx);
        press(s, false);
    }

    /** c: a saved workspace with correlations, opened again: the correlations shown are those of its modes. */
    @Test
    public void c_aSavedWorkspaceOpensWithItsCorrelations() throws Exception {
        Structure s = withCorrelations("follow_c");
        Map<String, Float> saved = sticks(s);
        Structure again = saveAndOpen("follow_c", new File(RoundTrip.folder("follow/c"), "follow_c.cws"));
        Map<String, Float> fresh = fresh(again);
        int st = differ(sticks(again), fresh);
        int mx = differ(matrix(again), fresh);
        System.out.println("FOLLOW|c|pairs " + fresh.size() + "; differ from a fresh computation: sticks " + st + ", matrix " + mx
                + "; saved pairs " + saved.size());
        assertEquals("c: the reopened sticks' correlations", 0, st);
        assertEquals("c: the reopened matrix's correlations", 0, mx);
        press(again, false);
    }

    /** d: computed modes' correlations in the cache on disk; a new copy of the structure with imported modes gets theirs. */
    @Test
    public void d_aNewCopyWithImportedModesGetsTheirCorrelationsNotTheDiskCaches() throws Exception {
        File modes = stretchedModes("follow_d_stretched");
        Structure s = withCorrelations("follow_d");
        Map<String, Float> computed = sticks(s);
        Structure again = saveAndOpen("follow_d", new File(RoundTrip.folder("follow/d"), "follow_d.cws"));
        press(again, false);
        NetworkFixture.close(again);
        Structure copy = NetworkFixture.open(NetworkFixture.t3r(), "follow_d", "A");
        OPENED.add(copy);
        String cached = CorrelationPathCache.getCachedPath(copy, CHAINS);
        importInto(copy, modes);
        waitQuiet(copy);
        press(copy, true);
        Map<String, Float> fresh = fresh(copy);
        int st = differ(sticks(copy), fresh);
        int mx = differ(matrix(copy), fresh);
        System.out.println("FOLLOW|d|the disk cache answers for the copy: " + (cached != null) + "; pairs " + fresh.size()
                + "; differ from a fresh computation of the imported modes: sticks " + st + ", matrix " + mx
                + "; the computed modes' correlations differ from them in " + differ(computed, fresh));
        assertTrue("d: the imported modes give other correlations (the case's premise)", differ(computed, fresh) > 0);
        assertEquals("d: the copy's sticks show the imported modes' correlations", 0, st);
        assertEquals("d: the copy's matrix shows the imported modes' correlations", 0, mx);
        press(copy, false);
    }

    /** e: imported modes' correlations first; a new copy of the structure with computed modes gets the computed ones. */
    @Test
    public void e_aNewCopyWithComputedModesGetsTheirCorrelations() throws Exception {
        File modes = stretchedModes("follow_e_stretched");
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "follow_e", "A");
        OPENED.add(s);
        importInto(s, modes);
        waitQuiet(s);
        press(s, true);
        Map<String, Float> importedCorr = sticks(s);
        assertTrue("e: the press computed the imported modes' correlations", !importedCorr.isEmpty());
        Structure again = saveAndOpen("follow_e", new File(RoundTrip.folder("follow/e"), "follow_e.cws"));
        press(again, false);
        NetworkFixture.close(again);
        Structure copy = NetworkFixture.open(NetworkFixture.t3r(), "follow_e", "A");
        OPENED.add(copy);
        String cached = CorrelationPathCache.getCachedPath(copy, CHAINS);
        NetworkFixture.modes(copy);
        press(copy, true);
        Map<String, Float> fresh = fresh(copy);
        int st = differ(sticks(copy), fresh);
        int mx = differ(matrix(copy), fresh);
        System.out.println("FOLLOW|e|the disk cache answers for the copy: " + (cached != null) + "; pairs " + fresh.size()
                + "; differ from a fresh computation of the computed modes: sticks " + st + ", matrix " + mx
                + "; the imported modes' correlations differ from them in " + differ(importedCorr, fresh));
        assertTrue("e: the computed modes give other correlations (the case's premise)", differ(importedCorr, fresh) > 0);
        assertEquals("e: the copy's sticks show the computed modes' correlations", 0, st);
        assertEquals("e: the copy's matrix shows the computed modes' correlations", 0, mx);
        press(copy, false);
    }

    /** f: a workspace saved with imported modes and their correlations, opened again: those correlations. */
    @Test
    public void f_aWorkspaceWithImportedModesOpensWithTheirCorrelations() throws Exception {
        File modes = stretchedModes("follow_f_stretched");
        Structure s = withCorrelations("follow_f");
        importInto(s, modes);
        waitQuiet(s);
        press(s, true);
        Map<String, Float> importedCorr = sticks(s);
        Structure again = saveAndOpen("follow_f", new File(RoundTrip.folder("follow/f"), "follow_f.cws"));
        Map<String, Float> fresh = fresh(again);
        int st = differ(sticks(again), fresh);
        int mx = differ(matrix(again), fresh);
        System.out.println("FOLLOW|f|pairs " + fresh.size() + "; differ from a fresh computation: sticks " + st + ", matrix " + mx
                + "; the saved (imported modes') correlations differ from it in " + differ(importedCorr, fresh));
        assertEquals("f: the reopened sticks' correlations", 0, st);
        assertEquals("f: the reopened matrix's correlations", 0, mx);
        press(again, false);
    }

    /** g: modes imported while the structure's matrix is shown, filtered: the chart's matrix and its filter are taken off. */
    @Test
    public void g_importedModesTakeTheShownMatrixAndItsFilterOff() throws Exception {
        File modes = stretchedModes("follow_g_stretched");
        Structure s = withCorrelations("follow_g");
        NMAResult present = NetworkFixture.nma.getLatestCompletedNMAResultByStructure(s).orElse(null);
        CorrelationDataset shown = NetworkFixture.nma.getPrecomputedCorrelationDatasetByStruct(present.getNMAs(), s, CHAINS);
        // the Correlation Chart shows the structure's matrix (as a press publishes it) and the Matrix selection filter is on
        SwingUtilities.invokeAndWait(() -> {
            NetworkFixture.nma.setCorrelationDataset(shown);
            NetworkFixture.nma.getIsCorrelationMatrixFilteredMapByStruct().put(s, true);
        });
        assertNotNull("g: the chart shows the structure's matrix (the case's premise)", NetworkFixture.nma.getDataset(NMADataType.CORRELATION));
        importInto(s, modes);
        waitQuiet(s);
        Object after = NetworkFixture.nma.getDataset(NMADataType.CORRELATION);
        Boolean filtered = NetworkFixture.nma.getIsCorrelationMatrixFilteredMapByStruct().get(s);
        System.out.println("FOLLOW|g|after the import: the chart's matrix " + (after == null ? "none" : after == shown ? "the old one" : "another")
                + ", filter " + filtered + "; " + screen(s));
        assertNotSame("g: after the import the chart does not show the old modes' matrix", shown, after);
        assertTrue("g: after the import the chart shows no matrix", after == null);
        assertFalse("g: after the import the matrix is not filtered", Boolean.TRUE.equals(filtered));
        press(s, false);
    }
}
