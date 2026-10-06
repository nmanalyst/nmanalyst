package cz.caver.nma.batch;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Rank by Gate Opening sweeps one structure, the one whose modes are combined for the chart, and no other: with
 * several structures active, or with one active that holds no combination while another does, it stops with a message
 * that says what to do.
 */
public class GateRankingGuardTest {

    /** A structure as the guard sees one: an object and its displayed name. */
    private static final class Named {

        final String name;

        Named(String name) {
            this.name = name;
        }
    }

    private static final Function<Named, String> NAME = s -> s.name;
    private final Named first = new Named("first");
    private final Named second = new Named("second");

    @Test
    public void oneActiveStructureThatHoldsTheCombinationIsSwept() {
        GateRankingGuard.Decision<Named> d = GateRankingGuard.beforeStart(
                Collections.singletonList(first), Collections.singletonList(first), NAME);
        assertTrue(d.runs());
        assertSame(first, d.getStructure());
        assertNull(d.getMessage());
    }

    @Test
    public void twoActiveStructuresStopTheRankingAndTheMessageNamesTheOneToActivate() {
        GateRankingGuard.Decision<Named> d = GateRankingGuard.beforeStart(
                Arrays.asList(first, second), Collections.singletonList(first), NAME);
        assertFalse("with two structures active no structure may be swept", d.runs());
        assertNull(d.getStructure());
        assertEquals("Rank by Gate Opening runs on one structure, and 2 are active: first, second.\n"
                + "Activate first alone, then press Rank by Gate Opening again.", d.getMessage());
    }

    @Test
    public void oneActiveStructureThatIsNotTheChartsStopsTheRanking() {
        GateRankingGuard.Decision<Named> d = GateRankingGuard.beforeStart(
                Collections.singletonList(second), Collections.singletonList(first), NAME);
        assertFalse("the active structure holds no combination while another does: it must not be swept", d.runs());
        assertEquals("The modes combined for the chart belong to first, and the active structure is second.\n"
                + "Activate first alone, or compute the combined chart for second, then press Rank by Gate Opening again.",
                d.getMessage());
    }

    @Test
    public void noActiveStructureStopsTheRanking() {
        GateRankingGuard.Decision<Named> d = GateRankingGuard.beforeStart(
                Collections.<Named>emptyList(), Collections.singletonList(first), NAME);
        assertFalse(d.runs());
        assertEquals("Rank by Gate Opening needs one active structure, and none is active.\n"
                + "Activate first alone, then press Rank by Gate Opening again.", d.getMessage());
    }

    @Test
    public void oneActiveStructureRunsWhenNoStructureHoldsACombination() {
        // the button's own checks then say that a combined chart has to be computed first
        GateRankingGuard.Decision<Named> d = GateRankingGuard.beforeStart(
                Collections.singletonList(second), Collections.<Named>emptyList(), NAME);
        assertTrue(d.runs());
        assertSame(second, d.getStructure());
    }

    @Test
    public void severalActiveAndNoCombinationAnywhereStillStop() {
        GateRankingGuard.Decision<Named> d = GateRankingGuard.beforeStart(Arrays.asList(first, second), null, NAME);
        assertFalse(d.runs());
        assertTrue(d.getMessage(), d.getMessage().contains("Activate the structure whose modes the combined chart shows alone"));
    }

    @Test
    public void whenTwoStructuresHoldACombinationTheMessageNamesBoth() {
        Named third = new Named("third");
        List<Named> holding = Arrays.asList(first, second);
        GateRankingGuard.Decision<Named> d = GateRankingGuard.beforeStart(Arrays.asList(first, second, third), holding, NAME);
        assertFalse(d.runs());
        assertTrue(d.getMessage(), d.getMessage().contains("3 are active: first, second, third."));
        assertTrue(d.getMessage(), d.getMessage().contains("Activate one of first, second alone"));
    }

    @Test
    public void theSweepGoesOnWhenTheTrajectoryBelongsToTheStructureTheRankingWasStartedFor() {
        GateRankingGuard.Decision<Named> d = GateRankingGuard.beforeSweep(first, first, NAME);
        assertTrue(d.runs());
        assertSame(first, d.getStructure());
    }

    @Test
    public void theSweepStopsWhenTheTrajectoryBelongsToAnotherStructure() {
        GateRankingGuard.Decision<Named> d = GateRankingGuard.beforeSweep(first, second, NAME);
        assertFalse("the ranking was started for one structure and must not sweep another", d.runs());
        assertEquals("Rank by Gate Opening was started for first, and the structure it would sweep is now second.\n"
                + "Nothing was ranked. Activate first alone, then press Rank by Gate Opening again.", d.getMessage());
    }

    @Test
    public void theSweepStopsWhenNoTrajectoryStructureIsKnown() {
        assertFalse(GateRankingGuard.beforeSweep(first, null, NAME).runs());
        assertFalse(GateRankingGuard.beforeSweep(null, first, NAME).runs());
    }
}
