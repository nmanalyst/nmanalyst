package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.GateScanTable;
import cz.caver.nma.NMACombinationDataset;
import cz.caver.nma.NMAController;
import cz.caver.nma.StorableCombineNMAChart;
import cz.caver.nma.StorableGateScanProvenance;
import cz.caver.nma.StorableGateScanRow;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The sign guard: a gate-scan table's labels are signed, and it records each of its modes' signs, so modes with other
 * signs do not read it. modeSignature: one integer per mode, the 1-based row of its largest component, negative when that
 * component is negative. Only the sign at the stored row is compared, so a file's rounding cannot trip it. An old table has
 * none and never fails; it takes its signature in memory from the modes beside it, so a later Compute Modes is caught.
 */
public class ModeSignatureGuardTest {

    private static final int[] MODES = {7, 8, 9, 10, 11, 12};
    private static Structure structure;
    private static NMAResult result;
    private static Tunnel tunnel;
    private static NMACombination combination;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
        structure = NetworkFixture.open(NetworkFixture.t3r(), "guard");
        result = NetworkFixture.modes(structure);
        tunnel = NetworkFixture.tunnel(structure, "tun_guard", new ArrayList<>(Arrays.asList(new Vector4f(1f, 2f, 3f, 1f))));
        LinkedHashSet<NMA> modes = new LinkedHashSet<>();
        for (int m : MODES) {
            modes.add(NetworkFixture.mode(result, m));
        }
        combination = new NMACombination(1, structure, modes, null);
        List<Float> phases = new ArrayList<>();
        for (int i = 0; i < MODES.length; i++) {
            phases.add(1f);
        }
        combination.setPhases(phases);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    @Before
    public void noLines() {
        RoundTrip.log.lines.clear();
    }

    private static StorableGateScanProvenance provenance() {
        StorableGateScanProvenance p = new StorableGateScanProvenance();
        p.structure = structure.getName();
        p.tunnelName = tunnel.getName();
        p.tunnelCaverId = tunnel.getId();
        List<Integer> modes = new ArrayList<>();
        for (int m : MODES) {
            modes.add(m);
        }
        p.modes = modes;
        p.gateSphereIndex = 0;
        p.refBaseR = 0.5;
        return p;
    }

    /** The signature of the modes by the design: the row of the largest component, signed. */
    private static List<Integer> signature() {
        List<Integer> s = new ArrayList<>();
        for (int m : MODES) {
            List<Vector3f> vectors = NetworkFixture.mode(result, m).getModeArrayList();
            int row = 0;
            float largest = 0;
            float sign = 1;
            for (int a = 0; a < vectors.size(); a++) {
                float[] xyz = {vectors.get(a).x, vectors.get(a).y, vectors.get(a).z};
                for (int k = 0; k < 3; k++) {
                    if (Math.abs(xyz[k]) > largest) {
                        largest = Math.abs(xyz[k]);
                        row = a * 3 + k + 1;
                        sign = Math.signum(xyz[k]);
                    }
                }
            }
            s.add((int) (row * sign));
        }
        return s;
    }

    private static Field signatureField() {
        try {
            return StorableGateScanProvenance.class.getDeclaredField("modeSignature");
        } catch (NoSuchFieldException ex) {
            return null;
        }
    }

    private static boolean matches(StorableGateScanProvenance p) throws Exception {
        GateScanTable table = new GateScanTable(p, Collections.<StorableGateScanRow>emptyList());
        Method m = NMACombinationDataset.class.getDeclaredMethod("provenanceMatches", GateScanTable.class, Structure.class, Tunnel.class, NMACombination.class);
        m.setAccessible(true);
        return (Boolean) m.invoke(null, table, structure, tunnel, combination);
    }

    @Test
    public void aTableMetByItsOwnModesStaysValid() throws Exception {
        StorableGateScanProvenance p = provenance();
        Field f = signatureField();
        if (f != null) {
            f.set(p, signature());
        }
        assertTrue(matches(p));
    }

    @Test
    public void anOldTableWithNoSignatureStaysValid() throws Exception {
        assertTrue(matches(provenance()));
    }

    @Test
    public void aTableMetByModesWithOtherSignsIsStale() throws Exception {
        Field f = signatureField();
        assertNotNull("StorableGateScanProvenance has no modeSignature", f);
        StorableGateScanProvenance p = provenance();
        List<Integer> other = signature();
        other.set(4, -other.get(4));
        f.set(p, other);
        assertFalse("modes with one sign reversed read the table", matches(p));
    }

    /** It says so, once, however many times the chart reads it: a repaint reads it on every column. */
    @Test
    public void itSaysSoOnce() throws Exception {
        Field f = signatureField();
        assertNotNull("StorableGateScanProvenance has no modeSignature", f);
        StorableGateScanProvenance p = provenance();
        List<Integer> other = signature();
        other.set(0, -other.get(0));
        f.set(p, other);
        GateScanTable table = new GateScanTable(p, Collections.<StorableGateScanRow>emptyList());
        Method m = NMACombinationDataset.class.getDeclaredMethod("provenanceMatches", GateScanTable.class, Structure.class, Tunnel.class, NMACombination.class);
        m.setAccessible(true);
        for (int i = 0; i < 5; i++) {
            m.invoke(null, table, structure, tunnel, combination);
        }
        long lines = RoundTrip.log.lines.stream().filter(l -> l.contains("gate-scan") && l.contains("sign")).count();
        assertEquals(RoundTrip.log.lines.toString(), 1, lines);
    }

    /** Stored in the workspace after every older field, as the workspace's field order wants a new one. */
    @Test
    public void theSignatureIsStoredLastInTheFieldOrder() throws Exception {
        Method read = cz.caver.nma.CnmvColumnOrderWorkspaceTest.class.getDeclaredMethod("generatedFieldOrder", String.class);
        read.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<String> order = (List<String>) read.invoke(null, "7b58a98a-052b-405f-83d6-0529efc72dc0");
        assertNotNull("no generated field order for the provenance", order);
        assertEquals("modeSignature", order.get(order.size() - 1));
    }

    /** The batch's way to stamp it, by the design above. */
    @Test
    public void aScanStampsTheSignatureOfItsModes() throws Exception {
        Method stamp;
        try {
            stamp = StorableGateScanProvenance.class.getDeclaredMethod("signatureOf", java.util.Collection.class);
        } catch (NoSuchMethodException ex) {
            fail("StorableGateScanProvenance has no signatureOf");
            return;
        }
        stamp.setAccessible(true);
        List<NMA> modes = new ArrayList<>();
        for (int m : MODES) {
            modes.add(NetworkFixture.mode(result, m));
        }
        assertEquals(signature(), stamp.invoke(null, modes));
    }

    /** An old table restored beside the modes takes their signature in memory, so a later computation is caught. */
    @Test
    public void anOldTableTakesItsSignatureFromTheModesBesideIt() throws Exception {
        StorableCombineNMAChart chart = new StorableCombineNMAChart();
        chart.gateScanProvenance = provenance();
        chart.gateScanRows = new ArrayList<>(Arrays.asList(new StorableGateScanRow()));
        Method restore = NMAController.class.getDeclaredMethod("restoreGateScanTable", StorableCombineNMAChart.class, Structure.class, Tunnel.class);
        restore.setAccessible(true);
        restore.invoke(NetworkFixture.nma, chart, structure, tunnel);
        GateScanTable restored = NetworkFixture.nma.getGateScanTableByStruct(structure);
        assertNotNull("the table was not restored", restored);
        Field f = signatureField();
        assertNotNull("StorableGateScanProvenance has no modeSignature", f);
        assertEquals(signature(), f.get(restored.getProvenance()));
    }

    /** The guard's reason lines (apply 97 B2-1): they name the gate-scan table and a sign. */
    private static List<String> reasonLines() {
        List<String> lines = new ArrayList<>();
        for (String l : RoundTrip.log.lines) {
            if (l.contains("gate-scan") && l.contains("sign")) {
                lines.add(l);
            }
        }
        return lines;
    }

    /** Turns a mode's vector the other way, in place (twice gives it back). */
    private static void negate(NMA mode) {
        for (Vector3f v : mode.getModeArrayList()) {
            v.negate();
        }
    }

    /**
     * B2-1: a table stamped with its modes, then the same modes with one vector negated, as a recomputation on another
     * platform gave them: the table is not read, and one reason line names the structure and the mode.
     */
    @Test
    public void aStampedTableBesideANegatedModeIsNotShown() throws Exception {
        Field f = signatureField();
        assertNotNull("StorableGateScanProvenance has no modeSignature", f);
        StorableGateScanProvenance p = provenance();
        f.set(p, signature());
        NMA turned = NetworkFixture.mode(result, 10);
        negate(turned);
        try {
            assertFalse("the table read beside mode 10 with the other sign", matches(p));
            List<String> lines = reasonLines();
            assertEquals(lines.toString(), 1, lines.size());
            assertTrue("the line names the structure and mode 10: " + lines.get(0),
                    lines.get(0).contains(structure.getName()) && lines.get(0).contains("[10]"));
        } finally {
            negate(turned);
        }
    }

    /**
     * B2-1: only signs are compared, so the same modes at six decimals, as a workspace's modes file holds them, still
     * read the table, and nothing is said. Guards the design; no fault before the guard to be red for.
     */
    @Test
    public void modesAtSixDecimalsStillReadTheTable() throws Exception {
        Field f = signatureField();
        assertNotNull("StorableGateScanProvenance has no modeSignature", f);
        StorableGateScanProvenance p = provenance();
        f.set(p, signature());
        List<float[]> saved = new ArrayList<>();
        for (int m : MODES) {
            for (Vector3f v : NetworkFixture.mode(result, m).getModeArrayList()) {
                saved.add(new float[]{v.x, v.y, v.z});
                v.x = Float.parseFloat(String.format(java.util.Locale.ROOT, "%.6f", v.x));
                v.y = Float.parseFloat(String.format(java.util.Locale.ROOT, "%.6f", v.y));
                v.z = Float.parseFloat(String.format(java.util.Locale.ROOT, "%.6f", v.z));
            }
        }
        try {
            assertTrue("six-decimal modes do not read the table", matches(p));
            assertEquals(reasonLines().toString(), 0, reasonLines().size());
        } finally {
            int i = 0;
            for (int m : MODES) {
                for (Vector3f v : NetworkFixture.mode(result, m).getModeArrayList()) {
                    float[] xyz = saved.get(i++);
                    v.set(xyz[0], xyz[1], xyz[2]);
                }
            }
        }
    }

    /**
     * B2-1: a table from a workspace saved before the guard (no signature) is restored beside the modes it was made
     * with: it reads as today, and nothing is said. Guards the change; no fault before the guard to be red for.
     */
    @Test
    public void anOldTableIsReadAsToday() throws Exception {
        StorableCombineNMAChart chart = new StorableCombineNMAChart();
        chart.gateScanProvenance = provenance();
        chart.gateScanRows = new ArrayList<>(Arrays.asList(new StorableGateScanRow()));
        Method restore = NMAController.class.getDeclaredMethod("restoreGateScanTable", StorableCombineNMAChart.class, Structure.class, Tunnel.class);
        restore.setAccessible(true);
        restore.invoke(NetworkFixture.nma, chart, structure, tunnel);
        GateScanTable restored = NetworkFixture.nma.getGateScanTableByStruct(structure);
        assertNotNull("the table was not restored", restored);
        Method m = NMACombinationDataset.class.getDeclaredMethod("provenanceMatches", GateScanTable.class, Structure.class, Tunnel.class, NMACombination.class);
        m.setAccessible(true);
        assertTrue("an old table does not read beside its own modes", (Boolean) m.invoke(null, restored, structure, tunnel, combination));
        assertEquals(reasonLines().toString(), 0, reasonLines().size());
    }
}
