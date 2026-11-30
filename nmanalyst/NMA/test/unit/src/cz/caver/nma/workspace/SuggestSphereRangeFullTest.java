package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.SuggestionResult;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.computation.SphereRange;
import cz.caver.nma.computation.SuggestionSettings;
import java.util.ArrayList;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * The Suggest over a range of spheres in the Full side-chain tier (the default) and the Automatic one, on the case-study
 * structure and tunnel: the whole tunnel given as a range ranks bit for bit as the default in both; in the Full
 * side-chain tier a range's score is the mean of its spheres' own scores. Of Automatic's four outcomes the fixture takes
 * one, the fallback to Tier 3 when the validation fails, named in its test. In the fast tier (about 18 s): each Full side-chain ranking takes seconds.
 */
public class SuggestSphereRangeFullTest {

    private static final SuggestionSettings FULL = SuggestionSettings.fullSidechain();
    private static final SuggestionSettings AUTOMATIC = new SuggestionSettings.Builder()
            .algorithmMode(SuggestionSettings.AlgorithmMode.AUTOMATIC).build();

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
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

    @Test
    public void theWholeTunnelAsARangeRanksAsTheDefaultInTheFullSideChainTier() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("range_full_whole");
        SuggestionResult whole = SuggestSphereRangeTest.suggest(p, FULL);
        assertEquals(SuggestionResult.Tier.FULL_SC, whole.getComputationTier());
        int n = SuggestSphereRangeTest.spheres(p.tunnel);
        SuggestionResult asRange = SuggestSphereRangeTest.suggest(p, SuggestSphereRangeTest.with(FULL, SphereRange.of(0, n - 1)));
        assertEquals(SuggestionResult.Tier.FULL_SC, asRange.getComputationTier());
        SuggestSphereRangeTest.assertBitForBit(whole, asRange);
    }

    /**
     * Automatic has four outcomes: Tier 1 validated, Tier 1 kept when Tier 2 is unavailable, the fallback to Tier 3 when
     * Tier 1 is not viable, and the fallback to Tier 3 when the validation fails. The case study's fixture takes the
     * last, named here; the whole tunnel given as a range takes the same one and ranks bit for bit as the default. The
     * other three are not exercised.
     */
    @Test
    public void theWholeTunnelAsARangeTakesTheSameAutomaticPathAndRanksAsTheDefault() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("range_auto_whole");
        int from = RoundTrip.log.lines.size();
        SuggestionResult whole = SuggestSphereRangeTest.suggest(p, AUTOMATIC);
        String path = automaticPath(from);
        int n = SuggestSphereRangeTest.spheres(p.tunnel);
        from = RoundTrip.log.lines.size();
        SuggestionResult asRange = SuggestSphereRangeTest.suggest(p, SuggestSphereRangeTest.with(AUTOMATIC, SphereRange.of(0, n - 1)));
        assertEquals("the same path", path, automaticPath(from));
        assertEquals("the fixture's path", "fallback to Tier 3, validation failed (Full SC)", path + " (" + whole.getComputationTier() + ")");
        assertEquals("the same tier", whole.getComputationTier(), asRange.getComputationTier());
        SuggestSphereRangeTest.assertBitForBit(whole, asRange);
    }

    /** Which of Automatic's four outcomes the last Suggest took, by the lines it logged since {@code from}. */
    private static String automaticPath(int from) {
        String path = "none";
        for (String line : RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size())) {
            if (line.contains("Using Tier 1 results (Tier 2 unavailable)")) {
                path = "Tier 1, Tier 2 unavailable";
            } else if (line.contains("Using Tier 1 results")) {
                path = "Tier 1 validated";
            } else if (line.contains("Tier 1 not viable")) {
                path = "fallback to Tier 3, Tier 1 not viable";
            } else if (line.contains("Tier 1 unreliable")) {
                path = "fallback to Tier 3, validation failed";
            }
        }
        return path;
    }

    @Test
    public void aRangesScoreIsTheMeanOfItsSpheresScoresInTheFullSideChainTier() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("range_full_mean");
        SuggestionResult range = SuggestSphereRangeTest.suggest(p, SuggestSphereRangeTest.with(FULL, SphereRange.of(49, 51)));
        assertEquals(SuggestionResult.Tier.FULL_SC, range.getComputationTier());
        SuggestSphereRangeTest.assertMeanOfSpheres(p, FULL, range, 49, 51);
        SuggestionResult whole = SuggestSphereRangeTest.suggest(p, FULL);
        assertTrue("a range changes the scores", SuggestSphereRangeTest.differs(whole, range));
    }
}
