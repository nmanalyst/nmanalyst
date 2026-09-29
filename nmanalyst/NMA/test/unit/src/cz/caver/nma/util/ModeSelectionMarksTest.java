package cz.caver.nma.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Pins the pure answers behind the SNMV header marks, the mode-range slider and the non-contiguous
 * warning. Every case is worded in DISPLAYED mode numbers ("Mode#11") and converted to
 * {@code NMA.getNumber()} values (zero-based, so Mode#11 is 10) by {@link #numbers}, because the two
 * conventions meeting in one call is exactly where this code went wrong before.
 */
public class ModeSelectionMarksTest {

    /**
     * Displayed mode numbers to the zero-based numbers {@code NMA.getNumber()} returns.
     */
    private static Set<Integer> numbers(int... displayed) {
        Set<Integer> result = new TreeSet<>();
        for (int d : displayed) {
            result.add(d - 1);
        }
        return result;
    }

    private static Set<Integer> numbersInRange(int firstDisplayed, int lastDisplayed) {
        Set<Integer> result = new TreeSet<>();
        for (int d = firstDisplayed; d <= lastDisplayed; d++) {
            result.add(d - 1);
        }
        return result;
    }

    // ---- spans and warnings ----
    @Test
    public void oneModeAloneSpansItselfAndDoesNotWarn() {
        Set<Integer> active = numbers(11);
        assertArrayEquals(new int[]{11, 11}, ModeSelectionMarks.spanFor(active));
        assertFalse(ModeSelectionMarks.warnsNonContiguous(active));
    }

    @Test
    public void twoSeparatedModesSpanFromFirstToLastAndWarn() {
        Set<Integer> active = numbers(33, 36);
        assertArrayEquals(new int[]{33, 36}, ModeSelectionMarks.spanFor(active));
        assertTrue(ModeSelectionMarks.warnsNonContiguous(active));
    }

    @Test
    public void threeSeparatedModesSpanFromFirstToLastAndWarn() {
        Set<Integer> active = numbers(11, 33, 36);
        assertArrayEquals(new int[]{11, 36}, ModeSelectionMarks.spanFor(active));
        assertTrue(ModeSelectionMarks.warnsNonContiguous(active));
    }

    @Test
    public void theSixCaseStudyModesSpanEleventoSixtyNineAndWarn() {
        Set<Integer> active = numbers(11, 33, 36, 61, 63, 69);
        assertArrayEquals(new int[]{11, 69}, ModeSelectionMarks.spanFor(active));
        assertTrue(ModeSelectionMarks.warnsNonContiguous(active));
    }

    @Test
    public void theWholeRangeSevenToOneHundredSixSpansItselfAndDoesNotWarn() {
        Set<Integer> active = numbersInRange(7, 106);
        assertEquals(100, active.size());
        assertArrayEquals(new int[]{7, 106}, ModeSelectionMarks.spanFor(active));
        assertFalse(ModeSelectionMarks.warnsNonContiguous(active));
    }

    @Test
    public void twoNeighbouringModesDoNotWarn() {
        assertFalse(ModeSelectionMarks.warnsNonContiguous(numbers(33, 34)));
    }

    @Test
    public void anEmptyOrMissingSetHasNoSpanAndNoWarning() {
        assertNull(ModeSelectionMarks.spanFor(Collections.<Integer>emptySet()));
        assertNull(ModeSelectionMarks.spanFor(null));
        assertFalse(ModeSelectionMarks.warnsNonContiguous(Collections.<Integer>emptySet()));
        assertFalse(ModeSelectionMarks.warnsNonContiguous(null));
    }

    @Test
    public void spanIsInTheOrderOfTheNumbersNotOfTheCollection() {
        List<Integer> unordered = new ArrayList<>(Arrays.asList(68, 10, 35, 32));
        assertArrayEquals(new int[]{11, 69}, ModeSelectionMarks.spanFor(unordered));
    }

    // ---- marks ----
    @Test
    public void aModeIsMarkedExactlyWhenItIsActive() {
        Set<Integer> active = numbers(11, 33, 36);
        assertTrue(ModeSelectionMarks.isMarked(active, 10));
        assertTrue(ModeSelectionMarks.isMarked(active, 32));
        assertTrue(ModeSelectionMarks.isMarked(active, 35));
        assertFalse("the mode between 33 and 36 is inside the span but not active",
                ModeSelectionMarks.isMarked(active, 33));
        assertFalse(ModeSelectionMarks.isMarked(active, 0));
        assertFalse(ModeSelectionMarks.isMarked(null, 10));
    }

    @Test
    public void markedModesAreTheActiveModesOfTheStructureAndNoOthers() {
        Set<Integer> all = numbersInRange(1, 106);
        Set<Integer> active = numbers(11, 33, 36);
        assertEquals(active, ModeSelectionMarks.marked(all, active));
    }

    @Test
    public void wholeRangeMarksOneHundredModes() {
        Set<Integer> all = numbersInRange(1, 106);
        assertEquals(100, ModeSelectionMarks.marked(all, numbersInRange(7, 106)).size());
    }

    @Test
    public void anActiveModeTheStructureDoesNotHaveIsNotMarked() {
        Set<Integer> all = numbersInRange(1, 50);
        Set<Integer> marked = ModeSelectionMarks.marked(all, numbers(11, 200));
        assertEquals(numbers(11), marked);
    }

    @Test
    public void noActiveModesMarkNothing() {
        Set<Integer> all = numbersInRange(1, 106);
        assertTrue(ModeSelectionMarks.marked(all, Collections.<Integer>emptySet()).isEmpty());
        assertTrue(ModeSelectionMarks.marked(all, null).isEmpty());
        assertTrue(ModeSelectionMarks.marked(null, numbers(11)).isEmpty());
    }

    // ---- the log text ----
    @Test
    public void describeMarksPrintsDisplayedNumbersWithRunsCompressed() {
        assertEquals("none", ModeSelectionMarks.describeMarks(Collections.<Integer>emptySet()));
        assertEquals("none", ModeSelectionMarks.describeMarks(null));
        assertEquals("Mode 11", ModeSelectionMarks.describeMarks(numbers(11)));
        assertEquals("Mode 11, Mode 33, Mode 36", ModeSelectionMarks.describeMarks(numbers(11, 33, 36)));
        assertEquals("Modes 7 to 106", ModeSelectionMarks.describeMarks(numbersInRange(7, 106)));
        assertEquals("Mode 7, Modes 11 to 14, Mode 33",
                ModeSelectionMarks.describeMarks(numbers(7, 11, 12, 13, 14, 33)));
    }

    @Test
    public void theWarningTextIsTheOneTheUserSees() {
        assertEquals("Warning: non-contiguous mode selection", ModeSelectionMarks.NON_CONTIGUOUS_WARNING);
    }
}
