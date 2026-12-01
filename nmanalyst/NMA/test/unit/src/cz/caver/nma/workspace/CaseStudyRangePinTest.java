package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.SuggestionResult;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.computation.SphereRange;
import cz.caver.nma.computation.SuggestionSettings;
import cz.caver.nma.model.NMA;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * TxtE's outer third, spheres 38 to 55 of the case-study tunnel (the Single Mode Chart's rows; ranges.py's indices, from
 * the heme end of CAVER's profile), ranked by the application's Full side-chain Suggest: the first six are 21, 61, 64,
 * 134, 199 and 217 (checks 195, 196 and 205 offline), 61 first and 134 second, mode 130 not among them; each of the six
 * scores within 1.51e-4 of the offline score by size (check 195's per-sphere half-difference scores, averaged over the 18
 * spheres; S5.2's tolerance). Places 3 to 5 lie within 2e-5 of each other offline, so their order is not pinned.
 * <p>
 * The data live in NMA/test/txte_case_study. The public copy keeps the two files this class reads (the structure
 * data/reference/output(1)_4tpo-2-2.pdb and the frozen tunnel_profiles.csv), so the class runs there too; without them
 * it skips.
 */
public class CaseStudyRangePinTest {

    private static final SphereRange OUTER_THIRD = SphereRange.of(38, 55);
    private static final List<Integer> SIX = Arrays.asList(21, 61, 64, 134, 199, 217);

    /** The offline scores of the six over spheres 38 to 55 (check 195's per_sphere_central_7_1221.npy). */
    private static final Map<Integer, Double> OFFLINE = new LinkedHashMap<>();

    static {
        OFFLINE.put(61, 1.749376613e-01);
        OFFLINE.put(134, 1.457116991e-01);
        OFFLINE.put(199, -1.324906928e-01);
        OFFLINE.put(217, -1.324708955e-01);
        OFFLINE.put(64, 1.323970471e-01);
        OFFLINE.put(21, -1.313812944e-01);
    }

    private static final double TOLERANCE = 1.51e-4;
    private static boolean installed;

    @BeforeClass
    public static void install() throws Exception {
        File data = new File(NetworkFixture.suite(), "NMA/test/txte_case_study/data");
        boolean present = NetworkFixture.outp().isFile()
                && new File(data, "frozen/out_20260815230618_outp/analysis/tunnel_profiles.csv").isFile();
        if (!present) {
            System.out.println("CaseStudyRangePinTest skipped: the TxtE case-study data are not in this tree (" + data + ")");
        }
        Assume.assumeTrue("the TxtE case-study data are not in this tree", present);
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        installed = true;
    }

    @AfterClass
    public static void uninstall() throws Exception {
        if (installed) {
            NetworkFixture.uninstall();
        }
    }

    @After
    public void close() throws Exception {
        if (!installed) {
            return;
        }
        SafePoints.clear();
        ChartStopTest.waitForCharts();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
        ChartStopTest.waitForCharts();
    }

    @Test
    public void theOuterThirdsFirstSixAreThePaperControlsSix() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("pin_outer");
        assertEquals("the case study's tunnel", 56, SuggestSphereRangeTest.spheres(p.tunnel));
        SuggestionResult r = SuggestSphereRangeTest.suggest(p, SuggestSphereRangeTest.with(SuggestionSettings.fullSidechain(), OUTER_THIRD));
        assertEquals(SuggestionResult.Tier.FULL_SC, r.getComputationTier());
        assertEquals(OUTER_THIRD, r.getSphereRange());
        List<NMA> ranked = new ArrayList<>(r.getRankedModes().keySet());
        Collections.reverse(ranked);
        List<Integer> order = new ArrayList<>();
        Map<Integer, Double> score = new LinkedHashMap<>();
        for (NMA m : ranked) {
            order.add(m.getNumber() + 1);
            score.put(m.getNumber() + 1, r.getRankedModes().get(m));
        }
        System.out.println("CaseStudyRangePinTest: spheres 38 to 55, first seven " + order.subList(0, 7));
        assertEquals("first and second", Arrays.asList(61, 134), order.subList(0, 2));
        List<Integer> six = new ArrayList<>(order.subList(0, 6));
        Collections.sort(six);
        assertEquals("the first six", SIX, six);
        assertFalse("mode 130 is not among the six", order.subList(0, 6).contains(130));
        List<String> far = new ArrayList<>();
        for (Map.Entry<Integer, Double> e : OFFLINE.entrySet()) {
            double d = Math.abs(Math.abs(score.get(e.getKey())) - Math.abs(e.getValue()));
            if (d > TOLERANCE) {
                far.add("mode " + e.getKey() + ": " + score.get(e.getKey()) + " against " + e.getValue() + " offline");
            }
        }
        assertEquals("scores beyond 1.51e-4 of the offline ones", new ArrayList<String>(), far);
        assertTrue(Math.abs(score.get(order.get(5))) > Math.abs(score.get(order.get(6))));
    }
}
