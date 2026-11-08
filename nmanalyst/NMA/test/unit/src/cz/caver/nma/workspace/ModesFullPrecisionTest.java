package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.NMAExport;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.AfterClass;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;

/**
 * Modes at full precision (apply 117, T33): the modes file holds text that reads back to the same numbers, so a save and
 * reopen gives the session's modes bit for bit (every eigenvalue, every component of every mode), and the fluctuations
 * computed from the reopened modes equal the session's to the last digit, mode by mode and residue by residue. The real
 * writer and reader; the reopen is a new structure from the same file under the same name, as a workspace's load makes
 * it (as NetworkSaveReopenTest).
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class ModesFullPrecisionTest {

    private static final String NAME = "fullprec_t3r";
    private static NMAResult session;
    private static NMAResult reopened;
    private static Structure again;
    private static File modesFile;
    /** The session's fluctuations, by mode and residue, computed before its structure is closed. */
    private static Map<String, Double> sessionFluctuations;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
        Structure first = NetworkFixture.open(NetworkFixture.t3r(), NAME, "A");
        try {
            session = NetworkFixture.modes(first);
            modesFile = new File(RoundTrip.folder("fullprec"), NAME + "_nma.dat");
            NMAExport.exportNMAResult(session, modesFile);
            NetworkFixture.nma.computeFluctuationsSequentially(first, session);
            sessionFluctuations = byModeAndResidue(NetworkFixture.nma.getFluctMapRawByMode(first));
        } finally {
            NetworkFixture.close(first);
        }
        again = NetworkFixture.open(NetworkFixture.t3r(), NAME, "A");
        final NMAResult[] loaded = new NMAResult[1];
        CountDownLatch done = new CountDownLatch(1);
        NetworkFixture.nma.loadNormalModesAsync(again, modesFile, r -> {
            loaded[0] = r;
            done.countDown();
        });
        assertTrue("the reopen did not end", done.await(180, TimeUnit.SECONDS));
        assertNotNull("the reopen gave no result", loaded[0]);
        reopened = loaded[0];
        NetworkFixture.latest().put(again, reopened);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        if (again != null) {
            NetworkFixture.close(again);
        }
        NetworkFixture.uninstall();
    }

    @Test
    public void aTheReopenedModesAreTheSessionsBitForBit() {
        List<Double> e0 = session.getNMAs().getEigenvalues();
        List<Double> e1 = reopened.getNMAs().getEigenvalues();
        assertEquals("eigenvalues", e0.size(), e1.size());
        int eigenDiffer = 0;
        double eigenLargest = 0;
        for (int i = 0; i < e0.size(); i++) {
            if (Double.doubleToLongBits(e0.get(i)) != Double.doubleToLongBits(e1.get(i))) {
                eigenDiffer++;
                eigenLargest = Math.max(eigenLargest, Math.abs(e0.get(i) - e1.get(i)));
            }
        }
        List<NMA> m0 = session.getNMAs().getNMAList();
        List<NMA> m1 = reopened.getNMAs().getNMAList();
        assertEquals("modes", m0.size(), m1.size());
        long components = 0;
        long differ = 0;
        double largest = 0;
        for (int m = 0; m < m0.size(); m++) {
            NMA a = m0.get(m);
            NMA b = m1.get(m);
            assertEquals("mode " + m + " rows", a.getModeArraySize(), b.getModeArraySize());
            for (int j = 0; j < a.getModeArraySize(); j++) {
                float[][] pair = {{a.getX(j), a.getY(j), a.getZ(j)}, {b.getX(j), b.getY(j), b.getZ(j)}};
                for (int c = 0; c < 3; c++) {
                    components++;
                    if (Float.floatToIntBits(pair[0][c]) != Float.floatToIntBits(pair[1][c])) {
                        differ++;
                        largest = Math.max(largest, Math.abs(pair[0][c] - pair[1][c]));
                    }
                }
            }
        }
        record(String.format("modes file %d bytes; eigenvalues %d, not bit-equal %d (largest %.3e); components %d, not"
                + " bit-equal %d (largest %.3e)", modesFile.length(), e0.size(), eigenDiffer, eigenLargest, components,
                differ, largest));
        assertEquals("eigenvalues not bit-equal to the session's", 0, eigenDiffer);
        assertEquals("components not bit-equal to the session's", 0, differ);
    }

    @Test
    public void bTheFluctuationsFromTheReopenedModesAreTheSessionsToTheLastDigit() throws Exception {
        NetworkFixture.nma.computeFluctuationsSequentially(again, reopened);
        Map<String, Double> f0 = sessionFluctuations;
        Map<String, Double> f1 = byModeAndResidue(NetworkFixture.nma.getFluctMapRawByMode(again));
        assertTrue("the session's fluctuations", !f0.isEmpty());
        int differ = 0;
        int missing = 0;
        double largestRelative = 0;
        for (Map.Entry<String, Double> e : f0.entrySet()) {
            Double other = f1.get(e.getKey());
            if (other == null) {
                missing++;
            } else if (Double.doubleToLongBits(other) != Double.doubleToLongBits(e.getValue())) {
                differ++;
                largestRelative = Math.max(largestRelative, Math.abs(other - e.getValue())
                        / Math.max(Math.abs(e.getValue()), Double.MIN_NORMAL));
            }
        }
        record(String.format("fluctuations by mode and residue: %d values (reopened %d), missing %d, not bit-equal %d"
                + " (largest relative difference %.3e)", f0.size(), f1.size(), missing, differ, largestRelative));
        assertEquals("missing", 0, missing);
        assertEquals("the same values", f0.size(), f1.size());
        assertEquals("fluctuations not equal to the session's to the last digit", 0, differ);
    }

    @Test
    public void cASavedWorkspaceReopensWithTheSessionsModes() throws Exception {
        String name = "fullprec_ws";
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), name, "A");
        NMAResult computed;
        File cws = new File(RoundTrip.folder("fullprec_ws"), name + ".cws");
        try {
            computed = NetworkFixture.modes(s);
            LoadsAtOnce.listen();
            try {
                assertTrue("saved", RoundTrip.workspace.save(cws, true, true));
            } finally {
                LoadsAtOnce.unlisten();
            }
        } finally {
            NetworkFixture.close(s);
            RoundTrip.clearSession();
        }
        String keep = System.getenv("NMA_FULLPREC_KEEP");
        if (keep != null && !keep.isEmpty()) {
            java.nio.file.Files.copy(cws.toPath(), new File(keep, name + ".cws").toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        LoadsAtOnce.fresh();
        int restores = LoadsAtOnce.lines("Processing testListSel state for");
        NMAResult back;
        try {
            java.util.concurrent.ExecutorService loader = java.util.concurrent.Executors.newSingleThreadExecutor();
            try {
                assertTrue("reopened", loader.submit(() -> RoundTrip.workspace.load(cws)).get(600, TimeUnit.SECONDS));
            } finally {
                loader.shutdown();
            }
            LoadsAtOnce.waitUntil(() -> LoadsAtOnce.lines("Processing testListSel state for") > restores, 120);
            Structure loaded = RoundTrip.structure(name);
            assertNotNull("its structure", loaded);
            LoadsAtOnce.waitUntil(() -> NetworkFixture.nma.getLatestCompletedNMAResultByStructure(loaded).isPresent(),
                    120);
            back = NetworkFixture.nma.getLatestCompletedNMAResultByStructure(loaded).orElse(null);
            assertNotNull("its modes", back);
        } finally {
            LoadsAtOnce.closeAll();
        }
        long differ = 0;
        long values = 0;
        List<Double> e0 = computed.getNMAs().getEigenvalues();
        List<Double> e1 = back.getNMAs().getEigenvalues();
        assertEquals("eigenvalues", e0.size(), e1.size());
        for (int i = 0; i < e0.size(); i++) {
            values++;
            differ += Double.doubleToLongBits(e0.get(i)) != Double.doubleToLongBits(e1.get(i)) ? 1 : 0;
        }
        List<NMA> m0 = computed.getNMAs().getNMAList();
        List<NMA> m1 = back.getNMAs().getNMAList();
        assertEquals("modes", m0.size(), m1.size());
        for (int m = 0; m < m0.size(); m++) {
            for (int j = 0; j < m0.get(m).getModeArraySize(); j++) {
                values += 3;
                differ += Float.floatToIntBits(m0.get(m).getX(j)) != Float.floatToIntBits(m1.get(m).getX(j)) ? 1 : 0;
                differ += Float.floatToIntBits(m0.get(m).getY(j)) != Float.floatToIntBits(m1.get(m).getY(j)) ? 1 : 0;
                differ += Float.floatToIntBits(m0.get(m).getZ(j)) != Float.floatToIntBits(m1.get(m).getZ(j)) ? 1 : 0;
            }
        }
        record("workspace " + cws.length() + " bytes saved and reopened: " + values + " values, not bit-equal " + differ
                + (keep != null && !keep.isEmpty() ? "; kept for the old-build check" : ""));
        assertEquals("values not bit-equal to the session's after the workspace's save and reopen", 0, differ);
    }

    /**
     * The check of the file-open panel (Loading.readAaLine, NMAFileStructureJPanel) takes the new file, whose
     * eigenvalues below 1e-3 are written with an exponent (Double.toString), and an old six-decimal file as before.
     */
    @Test
    public void dTheFileOpenPanelsCheckTakesTheNewFileAndTheOld() throws Exception {
        String eigenvalueLine = new String(java.nio.file.Files.readAllBytes(modesFile.toPath()), "UTF-8").split("\n")[4];
        boolean exponent = eigenvalueLine.contains("E");
        String newFile;
        try {
            cz.caver.nma.Loading.readAaLine(modesFile, again);
            newFile = "taken";
        } catch (Exception e) {
            newFile = "refused (" + e.getMessage() + ")";
        }
        File old = new File(NetworkFixture.suite(), "NMA/test/1cqw_nma.dat");
        Structure cqw = NetworkFixture.open(NetworkFixture.cqw(), "fullprec_1cqw");
        String oldFile;
        try {
            cz.caver.nma.Loading.readAaLine(old, cqw);
            oldFile = "taken";
        } catch (Exception e) {
            oldFile = "refused (" + e.getMessage() + ")";
        } finally {
            NetworkFixture.close(cqw);
        }
        record("the file-open panel's check: the new file (eigenvalue line with an exponent " + exponent + ") " + newFile
                + "; the old six-decimal file " + oldFile);
        assertEquals("the new file", "taken", newFile);
        assertEquals("the old file", "taken", oldFile);
    }

    /** Each raw fluctuation keyed by its mode's number and its residue (chain and number). */
    private static Map<String, Double> byModeAndResidue(Map<NMA, Map<Residue, Double>> raw) {
        Map<String, Double> m = new HashMap<>();
        for (Map.Entry<NMA, Map<Residue, Double>> mode : new ArrayList<>(raw.entrySet())) {
            for (Map.Entry<Residue, Double> r : mode.getValue().entrySet()) {
                m.put(mode.getKey().getNumber() + "|" + r.getKey().getChain().getIdentifier() + ":"
                        + r.getKey().getSequenceNumber(), r.getValue());
            }
        }
        return m;
    }

    private static void record(String line) {
        System.out.println("FULLPREC|" + line);
    }
}
