package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.GateScanTable;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.StorableGateScanRow;
import cz.caver.nma.SuggestionResult;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The TxtE case study's two rankings, recomputed by the application's own code and held against the stored ones.
 * <p>
 * From the case-study structure (outp) and tunnel (tun_cl_025_1), the normal modes are computed, the modes beyond the
 * six trivial ones are ranked by the Suggest's default (Full side-chain, amplitude 5) and the 32 sign combinations of
 * the six selected modes are ranked by the gate scan. Asserted: the first seven modes are 61, 11, 130, 69, 33, 63, 217
 * (the paper's order, and the stored one, s5_mode_ranking.csv); the six selected are 11, 33, 61, 63, 69, 130; the first
 * two gate rows are the stored comb_p11_m33_m61_p63_p69_m130 and comb_p11_p33_m61_p63_p69_m130, with gate radii
 * 1.939642 and 1.699975 A within 1e-4 A (the application's own table of 5 October 2026, as the Figure 2 Supporting
 * Information workspace holds it; the paper's 1.9396 and 1.7000).
 * <p>
 * Nothing asserted depends on the sign an eigensolver gives a mode. The order is by the size of the score, which turns
 * sign with the mode. A combination is named against the stored modes: a mode whose score today has the other sign than
 * its stored score points the other way, so its sign in the row is turned; the row is then folded as the table folds
 * (mode 11 positive) and named by the table's own key, {@link GateScanTable#canonicalKey(int[], float[])}.
 * <p>
 * The data live in NMA/test/txte_case_study. The public copy keeps the structure and the frozen tunnel_profiles.csv
 * but not s5_mode_ranking.csv, so the class skips there, with one line saying so, as it does without any of the three.
 *
 * @author Pierre Bedoucha
 */
public class CaseStudyRankingPinTest {

    /** The paper's first seven modes, in rank order, and the six selected. */
    private static final List<Integer> FIRST_SEVEN = Arrays.asList(61, 11, 130, 69, 33, 63, 217);
    private static final List<Integer> SELECTED = Arrays.asList(11, 33, 61, 63, 69, 130);

    /** The stored gate table's first two rows (5 October 2026): signed modes in the selection's order, gate radius. */
    private static final int[][] STORED_ROWS = {{11, -33, -61, 63, 69, -130}, {11, 33, -61, 63, 69, -130}};
    private static final double[] STORED_GATES = {1.939642071723938, 1.6999752521514893};
    private static final double GATE_TOLERANCE = 1e-4;

    private static boolean installed;
    private static Structure structure;
    private static NMAResult result;
    private static Tunnel tunnel;

    @BeforeClass
    public static void prepare() throws Exception {
        File data = new File(NetworkFixture.suite(), "NMA/test/txte_case_study/data");
        boolean present = NetworkFixture.outp().isFile() && storedRanking().isFile()
                && new File(data, "frozen/out_20260815230618_outp/analysis/tunnel_profiles.csv").isFile();
        if (!present) {
            System.out.println("CaseStudyRankingPinTest skipped: the TxtE case-study data are not in this tree (" + data + ")");
        }
        Assume.assumeTrue("the TxtE case-study data are not in this tree", present);
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        installed = true;
        structure = NetworkFixture.open(NetworkFixture.outp(), "pin_outp");
        org.openide.util.Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new com.caversoft.structure.controller.StructureEvent(RoundTrip.structures, structure));
        result = NetworkFixture.modes(structure);
        NetworkFixture.nma.getInitialPositionMapByStruct(structure, 0);
        RoundTrip.structures.setActiveStructure(structure);
        tunnel = ReferenceNetData.caseStudyTunnel(structure);
        tunnel.setTunnelResult(new com.caversoft.tunnel.model.TunnelResult());
        NetworkFixture.nma.setActiveTunnel(tunnel, true);
    }

    @AfterClass
    public static void close() throws Exception {
        if (!installed) {
            return;
        }
        SafePoints.clear();
        ChartStopTest.waitForCharts();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        ChartStopTest.waitForCharts();
        NetworkFixture.uninstall();
    }

    @Test
    public void theModeAndGateRankingsAreTheStoredOnes() throws Exception {
        // the Suggest: the application's default settings, over every mode beyond the six trivial ones
        NetworkFixture.nma.setAmplitude2SliderValue(5f);
        NetworkFixture.nma.setModeSliderValue(ChartStopTest.MODE_RANGE);
        NetworkFixture.nma.testModeExploration(structure, false);
        NetworkFixture.nma.suggestCompositionChartTunnelSecure(result, tunnel).get(600, TimeUnit.SECONDS);
        drain();
        SuggestionResult suggestion = NetworkFixture.nma.getSuggestionResult(structure, tunnel.getInternalId());
        assertNotNull("the Suggest ranked the case-study tunnel", suggestion);
        assertEquals("the Suggest ran the Full side-chain tier", SuggestionResult.Tier.FULL_SC, suggestion.getComputationTier());
        List<NMA> ranked = new ArrayList<>(suggestion.getRankedModes().keySet());
        // the application's map is ascending by the size of the score: the first rank is its last entry
        java.util.Collections.reverse(ranked);
        Map<Integer, Double> today = new HashMap<>();
        List<Integer> order = new ArrayList<>();
        for (NMA m : ranked) {
            order.add(m.getNumber() + 1);
            today.put(m.getNumber() + 1, suggestion.getRankedModes().get(m));
        }
        for (int i = 1; i < 7; i++) {
            assertTrue("the ranking is by the size of the score at rank " + (i + 1),
                    Math.abs(today.get(order.get(i - 1))) >= Math.abs(today.get(order.get(i))));
        }
        Map<Integer, Double> stored = readStoredRanking();
        List<Integer> storedOrder = new ArrayList<>(stored.keySet());
        assertEquals("the paper's first seven modes", FIRST_SEVEN, order.subList(0, 7));
        assertEquals("the stored ranking's first seven modes", storedOrder.subList(0, 7), order.subList(0, 7));
        List<Integer> six = new ArrayList<>(order.subList(0, 6));
        java.util.Collections.sort(six);
        assertEquals("the six selected modes", SELECTED, six);

        // the gate ranking of the 32 sign combinations of the six, in the selection's order
        List<NMA> modes = SELECTED.stream().map(m -> NetworkFixture.mode(result, m)).collect(Collectors.toList());
        NetworkFixture.nma.addModeInActiveCombinationOrCreate(structure, modes);
        List<String> names = NetworkFixture.chosenChains(structure);
        List<Chain> chains = structure.getChains().stream().filter(c -> names.contains(c.getIdentifier())).collect(Collectors.toList());
        NetworkFixture.nma.addActiveModeTrajectorySet(structure,
                new ModeTrajectory.Builder(structure, null).chains(chains).amplitude(5f).build());
        Class<?> batch = Class.forName("cz.caver.nma.batch.SignScanBatch");
        Constructor<?> newRun = Class.forName("cz.caver.nma.batch.SignScanBatch$RankingRun").getDeclaredConstructor();
        newRun.setAccessible(true);
        LocaleWritersTest.declared(batch, "computeGateRanking").invoke(null, NetworkFixture.nma, structure, tunnel,
                NetworkFixture.nma.getActiveCombinationByStruct(structure), null, newRun.newInstance());
        drain();
        GateScanTable table = NetworkFixture.nma.getGateScanTableByStruct(structure);
        assertNotNull("the gate ranking made its table", table);
        assertEquals("the gate ranking ranked the 32 sign combinations", 32, table.size());

        // each mode turned to the stored modes' sign: today's score of the other sign than its stored score
        float[] turn = new float[SELECTED.size()];
        for (int i = 0; i < SELECTED.size(); i++) {
            int m = SELECTED.get(i);
            turn[i] = Math.signum(today.get(m)) == Math.signum(stored.get(m)) ? 1f : -1f;
        }
        List<String> failed = new ArrayList<>();
        for (int r = 0; r < 2; r++) {
            StorableGateScanRow row = table.getRows().get(r);
            String found = againstStoredModes(row.phases, turn);
            String expected = GateScanTable.canonicalKey(numbers(STORED_ROWS[r]), signs(STORED_ROWS[r]));
            if (!expected.equals(found)) {
                failed.add("row " + (r + 1) + " is " + found + " (" + row.key + " as computed today), stored " + expected);
            }
            if (row.gateRadius == null || Math.abs(row.gateRadius - STORED_GATES[r]) > GATE_TOLERANCE) {
                failed.add("row " + (r + 1) + "'s gate radius is " + row.gateRadius + " A, stored " + STORED_GATES[r] + " A");
            }
        }
        System.out.println("CaseStudyRankingPinTest: first seven " + order.subList(0, 7) + "; gate rows "
                + table.getRows().get(0).key + " " + table.getRows().get(0).gateRadius + ", "
                + table.getRows().get(1).key + " " + table.getRows().get(1).gateRadius + "; turned " + Arrays.toString(turn));
        assertEquals(new ArrayList<String>(), failed);
    }

    // ---------------------------------------------------------------- the fixture

    private static File storedRanking() {
        return new File(NetworkFixture.suite(), "NMA/test/txte_case_study/data/s5_mode_ranking.csv");
    }

    /** The stored mode ranking (rank,mode,score), mode to its signed score, in rank order. */
    private static Map<Integer, Double> readStoredRanking() throws Exception {
        Map<Integer, Double> stored = new LinkedHashMap<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(storedRanking()), StandardCharsets.UTF_8))) {
            String line = in.readLine();
            assertEquals("the stored ranking's header", "rank,mode,score", line);
            while ((line = in.readLine()) != null) {
                String[] f = line.split(",");
                if (f.length == 3) {
                    stored.put(Integer.parseInt(f[1].trim()), Double.parseDouble(f[2].trim()));
                }
            }
        }
        return stored;
    }

    /** A row's signed modes turned to the stored modes' signs, folded with its first mode positive, as the table names it. */
    private static String againstStoredModes(List<Integer> phases, float[] turn) {
        int[] signed = new int[phases.size()];
        for (int i = 0; i < signed.length; i++) {
            signed[i] = (int) (phases.get(i) * turn[i]);
        }
        if (signed[0] < 0) {
            for (int i = 0; i < signed.length; i++) {
                signed[i] = -signed[i];
            }
        }
        return GateScanTable.canonicalKey(numbers(signed), signs(signed));
    }

    private static int[] numbers(int[] signed) {
        return Arrays.stream(signed).map(Math::abs).toArray();
    }

    private static float[] signs(int[] signed) {
        float[] s = new float[signed.length];
        for (int i = 0; i < s.length; i++) {
            s[i] = Math.signum(signed[i]);
        }
        return s;
    }

    /** The screen's queue, twice, and the charts' workers. */
    private static void drain() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
        });
        ChartStopTest.waitForCharts();
        SwingUtilities.invokeAndWait(() -> {
        });
    }
}
