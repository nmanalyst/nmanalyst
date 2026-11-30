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
 * side-chain tier a range's score is the mean of its spheres' own scores. Slow: each Full side-chain ranking takes
 * seconds.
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

    @Test
    public void theWholeTunnelAsARangeRanksAsTheDefaultInTheAutomaticTier() throws Exception {
        ChartContextTest.Prepared p = new ChartContextTest().prepare("range_auto_whole");
        SuggestionResult whole = SuggestSphereRangeTest.suggest(p, AUTOMATIC);
        int n = SuggestSphereRangeTest.spheres(p.tunnel);
        SuggestionResult asRange = SuggestSphereRangeTest.suggest(p, SuggestSphereRangeTest.with(AUTOMATIC, SphereRange.of(0, n - 1)));
        assertEquals("the same tier", whole.getComputationTier(), asRange.getComputationTier());
        SuggestSphereRangeTest.assertBitForBit(whole, asRange);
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
