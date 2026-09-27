package cz.caver.nma.gui;

import com.caversoft.structure.Structure;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Unit tests for deciding which structures are told their fluctuations are ready.
 * <p>
 * WHY THIS CLASS EXISTS. When a normal-mode computation finishes,
 * {@code NMATopComponent.checkAndFinalizeComputations} announced the result for a single
 * structure -- whichever happened to finish last -- and only if that one was in the current
 * selection. With one structure that is always the right structure, so the fluctuation colouring
 * came on by itself. With two, only the last to finish could be announced and the other was never
 * told, so its colouring stayed off although its data was computed and sitting there. If the last
 * to finish was not selected, nothing was announced at all.
 * <p>
 * The decision is a set intersection, which is pure, so it is pinned here rather than left to be
 * re-read out of a Swing callback nested three deep.
 */
public class FluctuationNotificationTest {

    private static Structure structure(int id) {
        Structure structure = new Structure();
        structure.setId(id);
        return structure;
    }

    private static Set<Structure> selection(Structure... structures) {
        return new LinkedHashSet<>(Arrays.asList(structures));
    }

    /** THE BUG THIS CLASS WAS WRITTEN FOR. */
    @Test
    public void everyCompletedStructureThatIsSelectedIsNotified() {
        Structure first = structure(9101);
        Structure second = structure(9102);

        List<Structure> targets = FluctuationNotification.targets(
                Arrays.asList(first, second), selection(first, second));

        assertEquals(Arrays.asList(first, second), targets);
    }

    /** The case that worked before and must keep working. */
    @Test
    public void theSingleStructureCaseStillNotifiesIt() {
        Structure only = structure(9201);

        assertEquals(Collections.singletonList(only),
                FluctuationNotification.targets(
                        Collections.singletonList(only), selection(only)));
    }

    @Test
    public void aCompletedStructureThatIsNotSelectedIsSkipped() {
        Structure selected = structure(9301);
        Structure notSelected = structure(9302);

        assertEquals(Collections.singletonList(selected),
                FluctuationNotification.targets(
                        Arrays.asList(selected, notSelected), selection(selected)));
    }

    /**
     * A structure can finish its normal modes without finishing fluctuations -- the computation
     * state treats a fluctuation error as "complete" too. Only those with fluctuations reach here,
     * and nothing else may be added to the list.
     */
    @Test
    public void onlyTheStructuresHandedInAreConsidered() {
        Structure completed = structure(9401);
        Structure selectedButNotCompleted = structure(9402);

        assertEquals(Collections.singletonList(completed),
                FluctuationNotification.targets(
                        Collections.singletonList(completed),
                        selection(completed, selectedButNotCompleted)));
    }

    // --- nothing to announce ----------------------------------------------------

    @Test
    public void nothingIsNotifiedWhenTheSelectionIsEmpty() {
        assertTrue(FluctuationNotification.targets(
                Collections.singletonList(structure(9501)),
                Collections.<Structure>emptySet()).isEmpty());
    }

    @Test
    public void nothingIsNotifiedWhenTheSelectionIsNull() {
        assertTrue(FluctuationNotification.targets(
                Collections.singletonList(structure(9601)), null).isEmpty());
    }

    @Test
    public void nothingIsNotifiedWhenNoStructureCompletedItsFluctuations() {
        assertTrue(FluctuationNotification.targets(
                Collections.<Structure>emptyList(), selection(structure(9701))).isEmpty());
    }

    @Test
    public void aNullCompletedCollectionIsTolerated() {
        assertTrue(FluctuationNotification.targets(null, selection(structure(9801))).isEmpty());
    }

    // --- order ------------------------------------------------------------------

    /**
     * Which structure is announced first decides the propagation source in comparative mode, so
     * the caller's order is carried through and never imposed. Same reasoning as
     * {@code NMAController.retainLiveStructures}.
     */
    @Test
    public void theCallersOrderIsPreserved() {
        Structure a = structure(9901);
        Structure b = structure(9902);
        Structure c = structure(9903);

        assertEquals(Arrays.asList(c, a, b),
                FluctuationNotification.targets(
                        Arrays.asList(c, a, b), selection(a, b, c)));
    }

    @Test
    public void aStructureListedTwiceIsAnnouncedOnce() {
        Structure repeated = structure(9911);

        assertEquals(Collections.singletonList(repeated),
                FluctuationNotification.targets(
                        Arrays.asList(repeated, repeated), selection(repeated)));
    }
}
