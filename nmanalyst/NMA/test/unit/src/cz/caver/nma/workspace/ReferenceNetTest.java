package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import java.io.File;
import java.io.FileInputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assume.assumeNotNull;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The safety net: what the case study's structures give today, from the nodes to the frames. A later change leaves these
 * bits as they are on each JDK, or moves them only as measured (Route A, once: the hashes are then one per item, and this
 * data file records that). The hashes are bit by bit, per architecture; the slices are the same values a reader can check.
 * An architecture the file does not name is checked by its slices alone.
 */
public class ReferenceNetTest {

    private static final Properties DATA = new Properties();
    private static final Map<String, Map<String, String>> COMPUTED = new HashMap<>();

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
        try (FileInputStream in = new FileInputStream(ReferenceNetData.dataFile())) {
            DATA.load(in);
        }
    }

    @AfterClass
    public static void uninstall() throws Exception {
        COMPUTED.clear();
        NetworkFixture.uninstall();
    }

    private static Map<String, String> of(String name) throws Exception {
        Map<String, String> v = COMPUTED.get(name);
        if (v == null) {
            File file = name.equals("outp") ? NetworkFixture.outp() : name.equals("1Z8O") ? NetworkFixture.z8o() : name.equals("1cqw") ? NetworkFixture.cqw() : NetworkFixture.t3r();
            Structure s = NetworkFixture.open(file, name);
            v = ReferenceNetData.compute(s, name.equals("outp"));
            COMPUTED.put(name, v);
            NetworkFixture.close(s);
        }
        return v;
    }

    /** The one value of an item, after Route A, or this architecture's; null when neither is recorded. */
    private static String stored(String name, String item) {
        String key = name + "." + item;
        String any = DATA.getProperty(key + ".any");
        return any != null ? any : DATA.getProperty(ReferenceNetData.BY_ARCHITECTURE.contains(item) ? key + "." + ReferenceNetData.architecture() : key);
    }

    private static void assertBits(String name, String... items) throws Exception {
        for (String item : items) {
            String wanted = stored(name, item);
            if (ReferenceNetData.BY_ARCHITECTURE.contains(item)) {
                assumeNotNull(wanted);
            }
            assertNotNull(name + "." + item + " is not recorded", wanted);
            assertEquals(name + "." + item, wanted, of(name).get(item));
        }
    }

    /** Comma-separated numbers, each within the tolerance. */
    private static void assertSlice(String name, String item, double tolerance) throws Exception {
        String wanted = stored(name, item);
        assertNotNull(name + "." + item + " is not recorded", wanted);
        List<String> a = Arrays.asList(wanted.split(","));
        List<String> b = Arrays.asList(of(name).get(item).split(","));
        assertEquals(name + "." + item, a.size(), b.size());
        for (int i = 0; i < a.size(); i++) {
            assertEquals(name + "." + item + " at " + i, Double.parseDouble(a.get(i)), Double.parseDouble(b.get(i)), tolerance);
        }
    }

    private static void nodes(String name) throws Exception {
        assertBits(name, "nodes_count", "nodes_list", "masses", "distances");
    }

    private static void forceConstantsAndHessian(String name) throws Exception {
        assertBits(name, "force_constants", "hessian");
    }

    private static void eigenvalues(String name) throws Exception {
        assertSlice(name, "eigenvalues_first20", 2e-6);
        assertBits(name, "eigenvalues");
    }

    private static void modes(String name) throws Exception {
        assertSlice(name, "modes_abs_slice", 2e-6);
        assertBits(name, "modes", "modes_abs");
    }

    private static void fluctuations(String name) throws Exception {
        assertSlice(name, "fluct_7_33_slice", 2e-6);
        assertSlice(name, "fluct_7_106_slice", 2e-6);
        assertBits(name, "fluct_7_33", "fluct_7_106");
    }

    private static void correlations(String name) throws Exception {
        assertBits(name, "corr_count");
        assertEquals(name + " slice", stored(name, "corr_slice").replaceAll(":[-0-9.]+(,|$)", "$1"), of(name).get("corr_slice").replaceAll(":[-0-9.]+(,|$)", "$1"));
        assertBits(name, "corr_sorted");
    }

    private static void sticks(String name) throws Exception {
        assertSlice(name, "stick_thresholds", 2e-6);
        assertBits(name, "sticks_count", "sticks_some");
    }

    @Test
    public void outpNodes() throws Exception {
        nodes("outp");
    }

    @Test
    public void outpForceConstantsAndHessian() throws Exception {
        forceConstantsAndHessian("outp");
    }

    @Test
    public void outpEigenvalues() throws Exception {
        eigenvalues("outp");
    }

    @Test
    public void outpModes() throws Exception {
        modes("outp");
    }

    @Test
    public void outpFluctuations() throws Exception {
        fluctuations("outp");
    }

    @Test
    public void outpCorrelations() throws Exception {
        correlations("outp");
    }

    @Test
    public void outpSticks() throws Exception {
        sticks("outp");
    }

    /** The order and the size of the top twenty: a mode's sign does not enter. */
    @Test
    public void outpRankingTop20() throws Exception {
        assertEquals(stored("outp", "ranking_top20"), of("outp").get("ranking_top20"));
    }

    @Test
    public void outpFrames() throws Exception {
        assertBits("outp", "frames_mode11", "frames_comb");
    }

    @Test
    public void outpGateScanRowsUnchanged() throws Exception {
        assertBits("outp", "gate_rows");
    }

    @Test
    public void z8oNodes() throws Exception {
        nodes("1Z8O");
    }

    @Test
    public void z8oForceConstantsAndHessian() throws Exception {
        forceConstantsAndHessian("1Z8O");
    }

    @Test
    public void z8oEigenvalues() throws Exception {
        eigenvalues("1Z8O");
    }

    @Test
    public void z8oModes() throws Exception {
        modes("1Z8O");
    }

    @Test
    public void z8oFluctuations() throws Exception {
        fluctuations("1Z8O");
    }

    @Test
    public void z8oCorrelations() throws Exception {
        correlations("1Z8O");
    }

    @Test
    public void z8oSticks() throws Exception {
        sticks("1Z8O");
    }

    @Test
    public void cqwNodes() throws Exception {
        nodes("1cqw");
    }

    @Test
    public void cqwForceConstantsAndHessian() throws Exception {
        forceConstantsAndHessian("1cqw");
    }

    @Test
    public void cqwEigenvalues() throws Exception {
        eigenvalues("1cqw");
    }

    @Test
    public void cqwModes() throws Exception {
        modes("1cqw");
    }

    @Test
    public void cqwFluctuations() throws Exception {
        fluctuations("1cqw");
    }

    @Test
    public void cqwCorrelations() throws Exception {
        correlations("1cqw");
    }

    @Test
    public void cqwSticks() throws Exception {
        sticks("1cqw");
    }

    @Test
    public void t3rNodes() throws Exception {
        nodes("1t3r");
    }

    @Test
    public void t3rForceConstantsAndHessian() throws Exception {
        forceConstantsAndHessian("1t3r");
    }

    @Test
    public void t3rEigenvalues() throws Exception {
        eigenvalues("1t3r");
    }

    @Test
    public void t3rModes() throws Exception {
        modes("1t3r");
    }

    @Test
    public void t3rFluctuations() throws Exception {
        fluctuations("1t3r");
    }

    @Test
    public void t3rCorrelations() throws Exception {
        correlations("1t3r");
    }

    @Test
    public void t3rSticks() throws Exception {
        sticks("1t3r");
    }
}
