package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.asymmetric.search.LiningResidues;
import cz.caver.nma.CombineNMAChartExport;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.gui.CombineNMAPlot;
import cz.caver.nma.model.ModeExploration;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.visualization.dataset.IDataset;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * A combination's modes are summed in ascending mode number, each with its own coefficient (round BZ apply 102 B2c-2
 * CONTINUE, T38).
 * <p>
 * The CNMV summed a column's modes in the HashMap order of the modes' internal ids, so the same request could differ in
 * its last bits from one load of a structure to another, or with the order the modes were added. On outp with the case
 * study's tunnel, a CNMV of modes 11, 33, 61 and 69 must give: (a) in each column, the radii of the sum the test computes
 * itself, from its own modes and their signs; (b) on each column a label naming the sign of each mode the column was
 * computed with, in the combination's own order (on screen and in the exported file); (c) the same chart, bit for bit,
 * whichever order the four modes were added in; (d) the same chart, bit for bit, on a second copy of the structure whose
 * modes have other internal ids. And (e) the fluctuation curve sums its modes in one order, whatever order its mode set
 * iterates in.
 *
 * @author Pierre Bedoucha
 */
public class ModeSumOrderTest {

    private static final float AMPLITUDE = 5f;
    private static final int[] ASCENDING = {11, 33, 61, 69};
    private static final int[] SHUFFLED = {69, 33, 11, 61};
    /** A radius (A) within float last bits of another; a mode with another mode's sign moves one by far more. */
    private static final double LAST_BITS = 1e-4;
    /** The least that two columns' expected radii must differ by, somewhere, for (a) and (b) to tell them apart. */
    private static final double POWER = 1e-2;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.nma.setDataset(NMADataType.NMA, null);
        NetworkFixture.nma.setDataset(NMADataType.COMBINE, null);
        NetworkFixture.uninstall();
    }

    @After
    public void close() throws Exception {
        SafePoints.clear();
        ChartStopTest.waitForCharts();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        ChartStopTest.waitForCharts();
    }

    // ---------------------------------------------------------------- the tests

    /** (a) Each column's radii are those of its own modes with its own signs, summed by the test in ascending order. */
    @Test
    public void aEachColumnIsItsOwnModesWithTheirOwnSigns() throws Exception {
        ChartContextTest.Prepared p = prepare("order_a", SHUFFLED);
        IDataset<?> chart = cnmv(p);
        Map<String, double[]> expected = expectedRadii(p, modes(p.result, ASCENDING));
        assertPower(expected);
        List<String> failed = new ArrayList<>();
        double largest = 0;
        for (Map.Entry<NMACombination, double[]> column : columnRadii(p, chart).entrySet()) {
            String signs = signsOf(column.getKey());
            double d = maxDifference(column.getValue(), expected.get(signs));
            largest = Math.max(largest, d);
            if (!(d <= LAST_BITS)) {
                failed.add(signs + ": radii differ from their own modes' sum by up to " + d + " A");
            }
        }
        System.out.println("ORDER a: " + expected.size() + " columns, largest difference from the test's own sum " + largest + " A");
        assertEquals(new ArrayList<String>(), failed);
    }

    /** (b) Each column's label names, on each mode, the sign the column was computed with, in the combination's order. */
    @Test
    public void bEachLabelNamesItsColumnsSigns() throws Exception {
        ChartContextTest.Prepared p = prepare("order_b", SHUFFLED);
        IDataset<?> chart = cnmv(p);
        Map<String, double[]> expected = expectedRadii(p, modes(p.result, ASCENDING));
        assertPower(expected);
        List<String> failed = new ArrayList<>();
        Map<NMACombination, String> computedWith = new IdentityHashMap<>();
        // the CNMV plot, allocated without its constructor: its label formatting reads only the combination
        Field u = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        u.setAccessible(true);
        CombineNMAPlot plot = (CombineNMAPlot) ((sun.misc.Unsafe) u.get(null)).allocateInstance(CombineNMAPlot.class);
        for (Map.Entry<NMACombination, double[]> column : columnRadii(p, chart).entrySet()) {
            // the signs whose expected radii the column holds: the nearest, within last bits
            String nearest = null;
            double best = Double.POSITIVE_INFINITY;
            for (Map.Entry<String, double[]> e : expected.entrySet()) {
                double d = maxDifference(column.getValue(), e.getValue());
                if (d < best) {
                    best = d;
                    nearest = e.getKey();
                }
            }
            computedWith.put(column.getKey(), nearest);
            String label = signsOf(column.getKey());
            if (!(best <= LAST_BITS) || !label.equals(nearest)) {
                failed.add("the column labelled " + label + " holds the radii of " + nearest + " (within " + best + " A)");
            }
            // the label on screen (the chart's readout and column label): the combination's own order, each mode with
            // the sign it was computed with
            String shown = plot.formatCombination(column.getKey());
            String wanted = labelText(SHUFFLED, nearest);
            if (!wanted.equals(shown)) {
                failed.add("the column computed with " + nearest + " is shown as " + shown + ", not " + wanted);
            }
        }
        assertEquals("one column per sign pattern", 16, new HashSet<>(computedWith.values()).size());

        // the exported file: the combination's order in the header, each record's phases its column's signs
        File dat = new File(RoundTrip.folder("mode_sum_order"), "order_b_combine-nma.dat");
        CombineNMAChartExport.saveCombineNMAChart(dat.getPath(), (NMADataset) chart, "order_b");
        List<NMADataItem> items = new ArrayList<>();
        for (Object o : chart.getDataItems()) {
            items.add((NMADataItem) o);
        }
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(dat)))) {
            in.readUTF();
            in.readUTF();
            in.readUTF();
            int columns = in.readInt();
            int spheres = in.readInt();
            int count = in.readInt();
            int[] header = new int[count];
            for (int k = 0; k < count; k++) {
                header[k] = in.readInt() + 1;
            }
            assertEquals("the header names the combination's modes in its order", Arrays.toString(SHUFFLED), Arrays.toString(header));
            assertEquals("records", items.size(), columns * spheres);
            for (int r = 0; r < items.size(); r++) {
                StringBuilder written = new StringBuilder();
                Map<Integer, Character> bySign = new TreeMap<>();
                for (int k = 0; k < count; k++) {
                    bySign.put(header[k], in.readFloat() > 0 ? '+' : '-');
                }
                for (Map.Entry<Integer, Character> e : bySign.entrySet()) {
                    written.append(e.getKey()).append(e.getValue());
                }
                for (int v = 0; v < 4; v++) {
                    in.readDouble();
                }
                String wanted = computedWith.get(items.get(r).getModeCombination());
                if (!written.toString().equals(wanted)) {
                    failed.add("record " + r + " is written with " + written + ", computed with " + wanted);
                    break;
                }
            }
        }
        assertEquals(new ArrayList<String>(), failed);
    }

    /** (c) The four modes added in two orders give one chart, bit for bit. */
    @Test
    public void cTheOrderTheModesWereAddedInChangesNothing() throws Exception {
        ChartContextTest.Prepared p = prepare("order_c", ASCENDING);
        assertNotEquals("the two orders iterate a HashMap of the modes differently (else this test cannot fail)",
                hashOrder(modes(p.result, ASCENDING)), hashOrder(modes(p.result, SHUFFLED)));
        IDataset<?> first = cnmv(p);
        List<String> ascending = rows(first);
        dropCachedCharts(p.structure);
        replaceCombination(p.structure, modes(p.result, SHUFFLED));
        IDataset<?> second = cnmv(p);
        assertTrue("the second order computed its own chart", second != first);
        List<String> shuffled = rows(second);
        printDifference("c", ascending, shuffled);
        assertEquals("the chart of " + Arrays.toString(SHUFFLED) + " against " + Arrays.toString(ASCENDING), ascending, shuffled);
    }

    /** (d) The same request on a second copy of the structure, whose modes have other internal ids, gives one chart. */
    @Test
    public void dTwoCopiesOfTheStructureGiveOneChart() throws Exception {
        ChartContextTest.Prepared a = prepare("order_d_a", ASCENDING);
        List<Integer> orderA = hashOrder(modes(a.result, ASCENDING));
        List<String> rowsA = rows(cnmv(a));
        NetworkFixture.close(a.structure);
        ChartStopTest.waitForCharts();

        // B's modes numbered from an id at which some of the four modes' hash codes pass 2^16 and others do not, as
        // after a long session: a HashMap of B's modes then iterates in another order than A's. The counter is set back
        // after B's modes are made, below B's ids, so later ids stay unique
        Field counter = NMAController.class.getDeclaredField("NMAIdCounter");
        counter.setAccessible(true);
        int before = counter.getInt(NetworkFixture.nma);
        counter.setInt(NetworkFixture.nma, idStraddling(ASCENDING));
        ChartContextTest.Prepared b;
        try {
            b = prepare("order_d_b", ASCENDING);
        } finally {
            counter.setInt(NetworkFixture.nma, before);
        }
        List<Integer> orderB = hashOrder(modes(b.result, ASCENDING));
        System.out.println("ORDER d: A's modes iterate as " + orderA + ", B's as " + orderB);
        assertNotEquals("the two copies' modes iterate a HashMap differently (else this test cannot fail)", orderA, orderB);
        List<String> rowsB = rows(cnmv(b));
        printDifference("d", rowsA, rowsB);
        assertEquals("B's chart against A's", rowsA, rowsB);
    }

    /** (e) The fluctuation curve sums its modes in one order, whatever order its set of modes iterates in. */
    @Test
    public void eTheFluctuationCurveSumsItsModesInOneOrder() throws Exception {
        ChartContextTest.Prepared p = prepare("order_e", ASCENDING);
        cnmv(p);
        Map<NMA, Map<Residue, Double>> raw = NetworkFixture.nma.getFluctMapRawByMode(p.structure);
        Set<NMA> ascending = new LinkedHashSet<>();
        Set<NMA> shuffled = new LinkedHashSet<>();
        for (int[] order : new int[][]{ASCENDING, SHUFFLED}) {
            for (int number : order) {
                for (NMA m : raw.keySet()) {
                    if (m.getNumber() == number - 1) {
                        (order == ASCENDING ? ascending : shuffled).add(m);
                    }
                }
            }
        }
        assertEquals("the raw fluctuations of the four modes", 4, ascending.size());
        Map<String, String> one = curve(p.structure, ascending, raw, -1001);
        Map<String, String> other = curve(p.structure, shuffled, raw, -1002);
        assertTrue("a curve", !one.isEmpty());
        List<String> differ = new ArrayList<>();
        for (Map.Entry<String, String> e : one.entrySet()) {
            if (!e.getValue().equals(other.get(e.getKey()))) {
                differ.add(e.getKey() + " " + e.getValue() + " against " + other.get(e.getKey()));
            }
        }
        System.out.println("ORDER e: " + one.size() + " residues, " + differ.size() + " differ");
        assertEquals("residues whose fluctuation depends on the order of the modes", new ArrayList<String>(),
                differ.subList(0, Math.min(10, differ.size())));
    }

    // ---------------------------------------------------------------- the chart

    /** outp with the case study's tunnel and the modes combined in the order given. */
    private static ChartContextTest.Prepared prepare(String name, int[] order) throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare(name);
        replaceCombination(p.structure, modes(p.result, order));
        return p;
    }

    /**
     * (f, T40) Ties at a Suggest's cut follow the mode numbers, whatever order the structure's modes iterate a HashMap
     * in. Suggest Modes (mode 11 selected) on two copies of outp: in each, the third-ranked mode is given the
     * second-ranked mode's displacement, so their scores are equal at the 2-mode proposal's cut. The first copy's modes
     * take their ids as in a fresh session (from 1), the second's from an id at which the two modes iterate a HashMap
     * the other way. Both rankings and the 2-, 3- and 4-mode proposals are the same on both copies. The Suggest's tier
     * check (TierValidation.compareTopK), with two modes tied at its top-3 cut, likewise gives one result on both.
     */
    @Test
    public void fTiesAtASuggestsCutFollowTheModeNumbers() throws Exception {
        Field counter = NMAController.class.getDeclaredField("NMAIdCounter");
        counter.setAccessible(true);
        int before = counter.getInt(NetworkFixture.nma);
        ChartContextTest.Prepared a;
        counter.setInt(NetworkFixture.nma, 1);
        try {
            a = new ChartContextTest().prepare("tie_f_a");
        } finally {
            counter.setInt(NetworkFixture.nma, Math.max(before, counter.getInt(NetworkFixture.nma)));
        }
        // the plain ranking gives the second- and third-ranked modes
        List<NMA> plain = new ArrayList<>(suggestModes(a, true).keySet());
        int x = plain.get(plain.size() - 2).getNumber();
        int y = plain.get(plain.size() - 3).getNumber();
        tie(a, x, y);
        LinkedHashMap<NMA, Double> rankedA = suggestModes(a, false);
        assertEquals("the two tied modes' scores are equal, bit for bit (else this test cannot fail)",
                Long.toHexString(Double.doubleToLongBits(Math.abs(rankedA.get(byNumber(a, x))))),
                Long.toHexString(Double.doubleToLongBits(Math.abs(rankedA.get(byNumber(a, y))))));
        List<Integer> orderA = numbers(rankedA);
        List<String> proposalsA = proposals(a.structure);
        System.out.println("TIE f: fresh session (ids from 1): modes " + (x + 1) + " (id " + byNumber(a, x).getInternalId()
                + ") and " + (y + 1) + " (id " + byNumber(a, y).getInternalId() + ") tied at " + rankedA.get(byNumber(a, x))
                + " and " + rankedA.get(byNumber(a, y)) + "; ranking tail " + orderA.subList(orderA.size() - 4, orderA.size())
                + "; proposals " + proposalsA + "; a HashMap of the modes iterates " + (pairOrder(a.result.getNMAs().getNMAList(), x, y)
                ? (x + 1) + " first" : (y + 1) + " first"));
        int firstIdA = byNumber(a, 0).getInternalId();
        NetworkFixture.close(a.structure);
        ChartStopTest.waitForCharts();

        // B's modes numbered from an id at which x and y iterate a HashMap the other way
        int start = flippedStart(firstIdA, x, y, plain.size() + 1);
        ChartContextTest.Prepared b;
        counter.setInt(NetworkFixture.nma, start);
        try {
            b = new ChartContextTest().prepare("tie_f_b");
        } finally {
            counter.setInt(NetworkFixture.nma, Math.max(before, counter.getInt(NetworkFixture.nma)));
        }
        tie(b, x, y);
        assertNotEquals("the two copies' tied modes iterate a HashMap differently (else this test cannot fail)",
                pairOrder(a.result.getNMAs().getNMAList(), x, y), pairOrder(b.result.getNMAs().getNMAList(), x, y));
        LinkedHashMap<NMA, Double> rankedB = suggestModes(b, false);
        assertEquals("the second copy's tied scores are equal, bit for bit",
                Long.toHexString(Double.doubleToLongBits(Math.abs(rankedB.get(byNumber(b, x))))),
                Long.toHexString(Double.doubleToLongBits(Math.abs(rankedB.get(byNumber(b, y))))));
        List<Integer> orderB = numbers(rankedB);
        List<String> proposalsB = proposals(b.structure);
        System.out.println("TIE f: second copy (ids from " + start + "): ranking tail " + orderB.subList(orderB.size() - 4, orderB.size())
                + "; proposals " + proposalsB);
        List<String> failed = new ArrayList<>();
        if (!orderA.equals(orderB)) {
            failed.add("Suggest Modes' rankings differ: tail " + orderA.subList(orderA.size() - 4, orderA.size()) + " against "
                    + orderB.subList(orderB.size() - 4, orderB.size()));
        }
        if (!proposalsA.equals(proposalsB)) {
            failed.add("Suggest Modes' proposals differ: " + proposalsA + " against " + proposalsB);
        }
        // the tier check: two modes tied at its top-3 cut, the same scores on both copies' mode objects
        String tierA = null;
        String tierB = null;
        for (int m = 20; m < 200 && tierA == null; m++) {
            int[] four = {7, 8, m, m + 1};
            List<Integer> oa = setOrder(a, four);
            List<Integer> ob = setOrder(b, four);
            if ((oa.indexOf(m) < oa.indexOf(m + 1)) == (ob.indexOf(m) < ob.indexOf(m + 1))) {
                continue;
            }
            tierA = tierCheck(a, four);
            tierB = tierCheck(b, four);
            System.out.println("TIE f: tier check with modes " + Arrays.toString(four) + ": " + tierA + " | " + tierB);
        }
        assertTrue("two modes whose HashSet order differs between the copies (else the tier check cannot fail)", tierA != null);
        if (!tierA.equals(tierB)) {
            failed.add("the tier check differs: " + tierA + " against " + tierB);
        }
        assertEquals("ties at a Suggest's cut", new ArrayList<String>(), failed);
    }

    /**
     * Suggest Modes of the structure (mode 11 selected) to its end: its ranking, ascending by |overlap|. The modes are
     * put in vibrational form first when asked (as an earlier chart leaves them in the application); a conversion
     * remakes every mode's displacement, so it is not asked again once two modes are tied.
     */
    private static LinkedHashMap<NMA, Double> suggestModes(ChartContextTest.Prepared p, boolean convert) throws Exception {
        if (convert) {
            NetworkFixture.nma.ensureModesVibrational(p.result.getNMAs().getNMAList(), p.result.getNMAs());
        }
        NetworkFixture.nma.setActiveModeByStruct(p.structure, NetworkFixture.mode(p.result, 11), false);
        NetworkFixture.nma.testModeExploration(p.structure, false);
        List<String> names = NetworkFixture.chosenChains(p.structure);
        List<com.caversoft.structure.primary.Chain> chains = new ArrayList<>();
        for (com.caversoft.structure.primary.Chain c : p.structure.getChains()) {
            if (names.contains(c.getIdentifier())) {
                chains.add(c);
            }
        }
        NetworkFixture.nma.suggestEnhanceChartTunnelSecure(p.result, chains, p.tunnel).get(300, java.util.concurrent.TimeUnit.SECONDS);
        cz.caver.nma.EnhancementResult r = NetworkFixture.nma.getEnhancementResult(p.structure, p.tunnel.getInternalId(),
                NetworkFixture.mode(p.result, 11).getNumber());
        assertTrue("Suggest Modes gave its ranking", r != null && !r.getRankedModes().isEmpty());
        return new LinkedHashMap<>(r.getRankedModes());
    }

    /** Mode y given mode x's displacement (every atom), so that their overlaps with any mode are equal. */
    private static void tie(ChartContextTest.Prepared p, int x, int y) {
        NetworkFixture.nma.ensureModesVibrational(p.result.getNMAs().getNMAList(), p.result.getNMAs());
        Map<Atom, Vector3f> vx = byNumber(p, x).getVibrationalAtomMap();
        Map<Atom, Vector3f> vy = byNumber(p, y).getVibrationalAtomMap();
        assertTrue("the modes are in vibrational form", vx != null && vy != null && !vx.isEmpty());
        for (Map.Entry<Atom, Vector3f> e : vx.entrySet()) {
            vy.put(e.getKey(), new Vector3f(e.getValue()));
        }
    }

    private static NMA byNumber(ChartContextTest.Prepared p, int number) {
        for (NMA m : p.result.getNMAs().getNMAList()) {
            if (m.getNumber() == number) {
                return m;
            }
        }
        throw new AssertionError("no mode " + number);
    }

    private static List<Integer> numbers(Map<NMA, Double> ranked) {
        List<Integer> n = new ArrayList<>();
        for (NMA m : ranked.keySet()) {
            n.add(m.getNumber() + 1);
        }
        return n;
    }

    /** The structure's Suggest Modes proposals: each combination's modes, in its own order, sorted as text. */
    private static List<String> proposals(Structure s) {
        List<String> out = new ArrayList<>();
        Map<NMACombination, Double> map = NetworkFixture.nma.getNmaCombinationMapByStruct(s);
        if (map != null) {
            for (NMACombination c : map.keySet()) {
                List<Integer> n = new ArrayList<>();
                for (NMA m : c.getNmaSet()) {
                    n.add(m.getNumber() + 1);
                }
                out.add(n + " " + c.getPhases());
            }
        }
        Collections.sort(out);
        return out;
    }

    /** True when x comes before y in a HashMap of the modes 7 and up, filled in their order (as Suggest Modes fills it). */
    private static boolean pairOrder(List<NMA> modes, int x, int y) {
        Map<NMA, Double> m = new HashMap<>();
        for (NMA n : modes.subList(6, modes.size())) {
            m.put(n, 0.0);
        }
        for (NMA n : m.keySet()) {
            if (n.getNumber() == x) {
                return true;
            }
            if (n.getNumber() == y) {
                return false;
            }
        }
        throw new AssertionError("neither mode");
    }

    /**
     * A first mode id from which, the modes numbered from it as the first copy's were, x and y fall in a HashMap of
     * the modes (capacity 2048) in the other order than with the first copy's ids (NMA.hashCode is
     * 79 * (79 * 7 + number) + internal id; the map spreads it as h ^ (h >>> 16)).
     */
    private static int flippedStart(int firstIdA, int x, int y, int count) {
        boolean a = bucketBefore(firstIdA, x, y);
        for (int s = 18000; s < 400000; s += 2) {
            if (bucketBefore(s, x, y) != a) {
                return s;
            }
        }
        throw new AssertionError("no id flips modes " + x + " and " + y);
    }

    private static boolean bucketBefore(int firstId, int x, int y) {
        int bx = bucket(79 * (79 * 7 + x) + firstId + x);
        int by = bucket(79 * (79 * 7 + y) + firstId + y);
        return bx != by ? bx < by : x < y;
    }

    private static int bucket(int h) {
        return (h ^ (h >>> 16)) & 2047;
    }

    /** The order of the modes in a HashSet of them, as the tier check builds its common set. */
    private static List<Integer> setOrder(ChartContextTest.Prepared p, int[] numbers) {
        Set<NMA> set = new HashSet<>();
        for (int n : numbers) {
            set.add(NetworkFixture.mode(p.result, n));
        }
        List<Integer> order = new ArrayList<>();
        for (NMA m : set) {
            order.add(m.getNumber() + 1);
        }
        return order;
    }

    /**
     * The tier check over four modes, the last two tied in Tier 1 at its top-3 cut: Tier 1 0.9, 0.8, 0.5, 0.5; Tier 2
     * 0.9, 0.8, 0.95, 0.1 (which tied mode is in the top 3 changes the correlation).
     */
    private static String tierCheck(ChartContextTest.Prepared p, int[] four) {
        Map<NMA, Double> t1 = new HashMap<>();
        Map<NMA, Double> t2 = new HashMap<>();
        double[] s1 = {0.9, 0.8, 0.5, 0.5};
        double[] s2 = {0.9, 0.8, 0.95, 0.1};
        for (int i = 0; i < 4; i++) {
            NMA m = NetworkFixture.mode(p.result, four[i]);
            t1.put(m, s1[i]);
            t2.put(m, s2[i]);
        }
        cz.caver.nma.computation.TierValidation.ValidationResult v
                = cz.caver.nma.computation.TierValidation.compareTopK(t1, t2, 0.7, 3, 3, 0.1);
        return Long.toHexString(Double.doubleToLongBits(v.spearmanCorrelation)) + " " + v.tier1Reliable + " " + v.modesCompared;
    }

    /** The structure's CNMV at the amplitude, computed and cached. */
    private static IDataset<?> cnmv(ChartContextTest.Prepared p) throws Exception {
        ChartStopTest.settle(ChartContextTest.cnmv(p, AMPLITUDE));
        ChartStopTest.waitForCharts();
        IDataset<?> chart = ChartContextTest.cachedAt(p.structure, AMPLITUDE);
        assertTrue("the CNMV of " + p.structure.getName(), chart != null && !chart.getDataItems().isEmpty());
        return chart;
    }

    /** Each column's radii, by the index of its sphere in the tunnel's reference snapshot. */
    private static Map<NMACombination, double[]> columnRadii(ChartContextTest.Prepared p, IDataset<?> chart) {
        List<Vector4f> spheres = referenceSpheres(p);
        Map<NMACombination, double[]> columns = new IdentityHashMap<>();
        for (Object o : chart.getDataItems()) {
            NMADataItem i = (NMADataItem) o;
            double[] r = columns.computeIfAbsent(i.getModeCombination(), k -> {
                double[] fresh = new double[spheres.size()];
                Arrays.fill(fresh, Double.NaN);
                return fresh;
            });
            r[spheres.indexOf(i.getSphere())] = i.getSphereRadius();
        }
        return columns;
    }

    private static List<Vector4f> referenceSpheres(ChartContextTest.Prepared p) {
        return p.tunnel.getTunnelSnapshotById(NetworkFixture.nma.getActiveInitialTunnelSnapshotIdByTunnel(p.tunnel)).getSpheres();
    }

    /**
     * Each sign pattern's radii, computed by the test: its own lists of the four modes in ascending number and of their
     * coefficients (the sign times the CNMV's amplitude over the square root of the mode count), built mode by mode, given
     * to the request's rebuild exploration as the CNMV gives a column's, on the tunnel's lining atoms as the CNMV takes them.
     */
    private static Map<String, double[]> expectedRadii(ChartContextTest.Prepared p, List<NMA> ascending) throws Exception {
        NMAController nma = NetworkFixture.nma;
        Structure s = p.structure;
        int structureSnapshot = nma.getActiveInitialStructureSnapshotIdByStruct(s);
        int tunnelSnapshot = nma.getActiveInitialTunnelSnapshotIdByTunnel(p.tunnel);
        Set<Residue> residues = new LiningResidues().getResidues(p.tunnel.getStructure(), p.tunnel, tunnelSnapshot);
        HashMap<Atom, Vector3f> lining = new HashMap<>();
        for (Residue res : new ArrayList<>(residues)) {
            if (res.isAminoAcid()) {
                Boolean alternate = nma.getIsStructAlternateMap().get(s);
                List<Atom> atoms = alternate != null && alternate ? new ArrayList<>(res.getAllAtoms()) : new ArrayList<>(res.getAtoms());
                for (Atom at : atoms) {
                    if (Boolean.TRUE.equals(nma.getAtomIsAlternateLocationMatching(at))) {
                        lining.put(at, at.getPosition(structureSnapshot));
                    }
                }
            }
        }
        List<Atom> calphas = nma.getStructureCAlphaAtoms(s, new ArrayList<>(lining.keySet()));
        ModeExploration rebuild = nma.getOrCreateModeExploration(s, false);
        float scaled = (float) (AMPLITUDE / Math.sqrt(ascending.size()));
        Map<String, double[]> expected = new TreeMap<>();
        for (int mask = 0; mask < (1 << ascending.size()); mask++) {
            List<NMA> modes = new ArrayList<>();
            List<Float> coefficients = new ArrayList<>();
            StringBuilder signs = new StringBuilder();
            for (int k = 0; k < ascending.size(); k++) {
                boolean negative = (mask & (1 << k)) != 0;
                modes.add(ascending.get(k));
                coefficients.add(negative ? -scaled : scaled);
                signs.append(ascending.get(k).getNumber() + 1).append(negative ? '-' : '+');
            }
            Map<Atom, Vector3f> deformed = rebuild.localCompSnapshotRebuildSC(calphas, modes, coefficients);
            List<Vector4f> spheres = nma.compSphereVecLocal(p.tunnel, lining, deformed, false, false);
            double[] radii = new double[spheres.size()];
            for (int i = 0; i < radii.length; i++) {
                radii[i] = spheres.get(i).getW();
            }
            expected.put(signs.toString(), radii);
        }
        return expected;
    }

    /** Every two sign patterns' expected radii differ by more than POWER somewhere: a swapped sign cannot pass. */
    private static void assertPower(Map<String, double[]> expected) {
        double weakest = Double.POSITIVE_INFINITY;
        String pair = null;
        List<String> keys = new ArrayList<>(expected.keySet());
        for (int i = 0; i < keys.size(); i++) {
            for (int j = i + 1; j < keys.size(); j++) {
                double d = maxDifference(expected.get(keys.get(i)), expected.get(keys.get(j)));
                if (d < weakest) {
                    weakest = d;
                    pair = keys.get(i) + " and " + keys.get(j);
                }
            }
        }
        System.out.println("ORDER power: the closest two sign patterns, " + pair + ", differ by up to " + weakest + " A");
        assertTrue("the closest two sign patterns, " + pair + ", differ by up to " + weakest + " A only", weakest > POWER);
    }

    private static double maxDifference(double[] a, double[] b) {
        if (a == null || b == null || a.length != b.length) {
            return Double.POSITIVE_INFINITY;
        }
        double m = 0;
        for (int i = 0; i < a.length; i++) {
            double d = Math.abs(a[i] - b[i]);
            m = Double.isNaN(d) ? Double.POSITIVE_INFINITY : Math.max(m, d);
        }
        return m;
    }

    /** A column's label as signs by ascending mode number, e.g. "11+33-61+69-": its modes paired with its phases. */
    private static String signsOf(NMACombination column) {
        Map<Integer, Character> bySign = new TreeMap<>();
        java.util.Iterator<Float> phase = column.getPhases().iterator();
        for (NMA m : column.getNmaSet()) {
            bySign.put(m.getNumber() + 1, phase.next() > 0 ? '+' : '-');
        }
        StringBuilder b = new StringBuilder();
        for (Map.Entry<Integer, Character> e : bySign.entrySet()) {
            b.append(e.getKey()).append(e.getValue());
        }
        return b.toString();
    }

    /** The label text the screen shows for the signs, in the given order: "[69, 33, -11, 61]". */
    private static String labelText(int[] order, String signs) {
        Map<Integer, Character> bySign = new HashMap<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)([+-])").matcher(signs == null ? "" : signs);
        while (m.find()) {
            bySign.put(Integer.parseInt(m.group(1)), m.group(2).charAt(0));
        }
        StringBuilder b = new StringBuilder("[");
        for (int k = 0; k < order.length; k++) {
            b.append(k == 0 ? "" : ", ").append(Character.valueOf('-').equals(bySign.get(order[k])) ? "-" : "").append(order[k]);
        }
        return b.append(']').toString();
    }

    /** The chart's items as rows, sorted: the column's signs by mode number, the sphere, then R, D, O, OTotal and F, as bits. */
    private static List<String> rows(IDataset<?> chart) {
        List<String> rows = new ArrayList<>();
        for (Object o : chart.getDataItems()) {
            NMADataItem i = (NMADataItem) o;
            StringBuilder r = new StringBuilder(signsOf(i.getModeCombination())).append('|');
            r.append(Integer.toHexString(Float.floatToIntBits(i.getSphere().x))).append(',')
                    .append(Integer.toHexString(Float.floatToIntBits(i.getSphere().y))).append(',')
                    .append(Integer.toHexString(Float.floatToIntBits(i.getSphere().z))).append(',')
                    .append(Integer.toHexString(Float.floatToIntBits(i.getSphere().w)));
            for (double v : new double[]{i.getSphereRadius(), i.getSphereRadiusChange(), i.getSphereOverlap(),
                i.getSphereOverlapTotal(), i.getSphereFluctuation()}) {
                r.append('|').append(Long.toHexString(Double.doubleToLongBits(v)));
            }
            rows.add(r.toString());
        }
        Collections.sort(rows);
        return rows;
    }

    /** The rows that differ, at most 10 of each side, and how many. */
    private static void printDifference(String tag, List<String> one, List<String> other) {
        List<String> onlyOne = new ArrayList<>(one);
        onlyOne.removeAll(other);
        List<String> onlyOther = new ArrayList<>(other);
        onlyOther.removeAll(one);
        System.out.println("ORDER " + tag + ": rows " + one.size() + " and " + other.size() + ", " + onlyOne.size()
                + " and " + onlyOther.size() + " differ");
        for (int i = 0; i < Math.min(10, Math.max(onlyOne.size(), onlyOther.size())); i++) {
            System.out.println("ORDER " + tag + " one   " + (i < onlyOne.size() ? onlyOne.get(i) : "-"));
            System.out.println("ORDER " + tag + " other " + (i < onlyOther.size() ? onlyOther.get(i) : "-"));
        }
    }

    // ---------------------------------------------------------------- the fixture

    private static List<NMA> modes(NMAResult result, int[] numbers) {
        List<NMA> modes = new ArrayList<>();
        for (int n : numbers) {
            modes.add(NetworkFixture.mode(result, n));
        }
        return modes;
    }

    /** The structure's active combination made exactly these modes, in this order (a new one, as a new selection makes it). */
    private static void replaceCombination(Structure s, List<NMA> modes) throws Exception {
        Field f = NMAController.class.getDeclaredField("activeCombinationStructMap");
        f.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<Structure, Object> map = (Map<Structure, Object>) f.get(NetworkFixture.nma);
        synchronized (map) {
            map.remove(s);
        }
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(s, modes);
        List<Integer> numbers = new ArrayList<>();
        for (NMA m : NetworkFixture.nma.getActiveCombinationByStruct(s).getNmaSet()) {
            numbers.add(m.getNumber());
        }
        List<Integer> wanted = new ArrayList<>();
        for (NMA m : modes) {
            wanted.add(m.getNumber());
        }
        assertEquals("the combination's modes, in order", wanted, numbers);
    }

    /** The structure's cached SNMV and CNMV charts removed, so that a request computes its chart again. */
    @SuppressWarnings("unchecked")
    private static void dropCachedCharts(Structure s) throws Exception {
        Field f = NMAController.class.getDeclaredField("chartCacheManager");
        f.setAccessible(true);
        Object m = f.get(NetworkFixture.nma);
        for (String name : new String[]{"getSnmvDatasetsMap", "getCnmvDatasetsMap"}) {
            Method get = m.getClass().getDeclaredMethod(name);
            get.setAccessible(true);
            ((Map<cz.caver.nma.model.TunnelChartResult, ?>) get.invoke(m)).keySet().removeIf(k -> s.equals(k.getStructure()));
        }
    }

    /** The mode numbers (1-based) in the order a HashMap of the modes, filled in the given order, iterates them. */
    private static List<Integer> hashOrder(List<NMA> modes) {
        Map<NMA, Boolean> m = new HashMap<>();
        for (NMA n : modes) {
            m.put(n, Boolean.TRUE);
        }
        List<Integer> order = new ArrayList<>();
        for (NMA n : m.keySet()) {
            order.add(n.getNumber() + 1);
        }
        return order;
    }

    /**
     * A first mode id at which, the modes numbered from it in order, the hash code of the higher two of the four modes
     * reaches 2^16 and of the lower two does not (NMA.hashCode is 79 * (79 * 7 + number) + internal id, so with ids
     * following the numbers 43687 + 80 * number + first id; HashMap spreads the high half into the low bits, which moves
     * the higher two to the bucket next to the lower two's). The id is even, so that their bucket comes first.
     */
    private static int idStraddling(int[] ascending) {
        int lower = 21849 - 80 * (ascending[1] - 1);   // at and above it, the second mode's hash code reaches 2^16
        int upper = 21849 - 80 * (ascending[2] - 1);   // the third mode's, likewise
        int id = (lower + upper) / 2;
        return id % 2 == 0 ? id : id + 1;
    }

    /** The fluctuation curve of the modes, summed in the order of the set given, by residue (chain, id) as bits. */
    @SuppressWarnings("unchecked")
    private static Map<String, String> curve(Structure s, Set<NMA> modes, Map<NMA, Map<Residue, Double>> raw, int key) throws Exception {
        Method m = NMAController.class.getDeclaredMethod("getNormalizedFluctuations", Structure.class, Set.class, Map.class, Set.class);
        m.setAccessible(true);
        Set<Integer> cacheKey = Collections.singleton(key);
        Map<Residue, Double> curve = (Map<Residue, Double>) m.invoke(NetworkFixture.nma, s, modes, raw, cacheKey);
        Field f = NMAController.class.getDeclaredField("fluctMapNormalizedCache");
        f.setAccessible(true);
        Map<Structure, Map<Set<Integer>, ?>> cache = (Map<Structure, Map<Set<Integer>, ?>>) f.get(NetworkFixture.nma);
        if (cache.get(s) != null) {
            cache.get(s).remove(cacheKey);
        }
        Map<String, String> byResidue = new LinkedHashMap<>();
        for (Map.Entry<Residue, Double> e : curve.entrySet()) {
            byResidue.put(e.getKey().getChain().getIdentifier() + ":" + e.getKey().getId(),
                    Long.toHexString(Double.doubleToLongBits(e.getValue())));
        }
        return byResidue;
    }
}
