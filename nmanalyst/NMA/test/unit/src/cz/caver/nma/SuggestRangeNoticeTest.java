package cz.caver.nma;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * {@link SuggestRangeNotice}: which of the first ranked modes the Single Mode Chart does not display, and the
 * smallest Mode range value that displays them all.
 *
 * <p>WHY. Suggest ranks every non-trivial mode, while the chart shows modes 7 to its Mode range value. A mode that
 * ranks among the first and lies beyond the range was ranked and shown nowhere, and nothing told the user. The notice
 * names such modes with their places and gives the range to recompute with.</p>
 *
 * <p>Mode numbers in, a list and a number out: no controller, no window, no platform. The rankings below are made up;
 * they are written first place first, with mode numbers as the chart shows them.</p>
 *
 * @author pierreb
 */
public class SuggestRangeNoticeTest {

    private static final List<Integer> RANKING = Arrays.asList(40, 9, 55, 12, 30, 8, 70, 21);

    /** The modes beyond the range are named with their overall places, and the range is the largest of them. */
    @Test
    public void theFirstModesBeyondTheRangeAreNamedWithTheirPlaces() {
        SuggestRangeNotice notice = SuggestRangeNotice.of(RANKING, 3, 20);

        assertTrue(notice.isNeeded());
        assertEquals(Arrays.asList(40, 55), notice.getHiddenModeNumbers());
        assertEquals(Arrays.asList(1, 3), notice.getHiddenPlaces());
        assertEquals(55, notice.getSmallestRange());
    }

    /** Only the first {@code topCount} places are looked at: mode 70 is seventh and is not named at six. */
    @Test
    public void onlyTheFirstPlacesAreLookedAt() {
        SuggestRangeNotice six = SuggestRangeNotice.of(RANKING, 6, 20);
        assertEquals(Arrays.asList(40, 55, 30), six.getHiddenModeNumbers());
        assertEquals(Arrays.asList(1, 3, 5), six.getHiddenPlaces());
        assertEquals(55, six.getSmallestRange());

        SuggestRangeNotice seven = SuggestRangeNotice.of(RANKING, 7, 20);
        assertEquals(Arrays.asList(40, 55, 30, 70), seven.getHiddenModeNumbers());
        assertEquals(70, seven.getSmallestRange());
    }

    /** A mode whose number equals the range is the chart's last column: displayed, not named. */
    @Test
    public void aModeAtTheRangeIsDisplayed() {
        assertFalse(SuggestRangeNotice.of(RANKING, 3, 55).isNeeded());

        SuggestRangeNotice justBelow = SuggestRangeNotice.of(RANKING, 3, 54);
        assertEquals(Collections.singletonList(55), justBelow.getHiddenModeNumbers());
        assertEquals(Collections.singletonList(3), justBelow.getHiddenPlaces());
        assertEquals(55, justBelow.getSmallestRange());
    }

    /** Every first mode displayed: nothing to say, and the text is empty. */
    @Test
    public void nothingIsSaidWhenEveryFirstModeIsDisplayed() {
        SuggestRangeNotice notice = SuggestRangeNotice.of(RANKING, 6, 100);

        assertFalse(notice.isNeeded());
        assertTrue(notice.getHiddenModeNumbers().isEmpty());
        assertEquals("", notice.text());
    }

    /** A ranking shorter than the count, an empty one, a missing one and a count of zero are all answered. */
    @Test
    public void shortEmptyAndMissingRankingsAreAnswered() {
        SuggestRangeNotice shorter = SuggestRangeNotice.of(Arrays.asList(9, 40), 6, 20);
        assertEquals(Collections.singletonList(40), shorter.getHiddenModeNumbers());
        assertEquals(Collections.singletonList(2), shorter.getHiddenPlaces());

        assertFalse(SuggestRangeNotice.of(Collections.<Integer>emptyList(), 6, 20).isNeeded());
        assertFalse(SuggestRangeNotice.of(null, 6, 20).isNeeded());
        assertFalse(SuggestRangeNotice.of(RANKING, 0, 20).isNeeded());
    }

    /** One mode: singular, with its place, the count and the range to recompute with. */
    @Test
    public void theTextForOneModeNamesItsPlaceAndTheRange() {
        assertEquals("Ranked among the first 3 but not displayed: mode 55 (rank 3). "
                + "To display it, set Mode range to 55 and recompute the Single Mode Chart.",
                SuggestRangeNotice.of(RANKING, 3, 54).text());
    }

    /** Several modes: each with its place, in ranked order, and the one range that shows them all. */
    @Test
    public void theTextForSeveralModesNamesEachAndGivesOneRange() {
        assertEquals("Ranked among the first 6 but not displayed: mode 40 (rank 1), mode 55 (rank 3), mode 30 (rank 5). "
                + "To display them, set Mode range to 55 and recompute the Single Mode Chart.",
                SuggestRangeNotice.of(RANKING, 6, 20).text());
    }

    /** The count the text states is the number of places looked at, which a short ranking makes smaller. */
    @Test
    public void theTextStatesThePlacesActuallyLookedAt() {
        assertTrue(SuggestRangeNotice.of(Arrays.asList(9, 40), 6, 20).text()
                .startsWith("Ranked among the first 2 but not displayed: mode 40 (rank 2)."));
    }

    /** The largest displayed mode number of a chart, from its columns' mode numbers; zero when it has none. */
    @Test
    public void theDisplayedRangeIsTheLargestModeNumberOfTheColumns() {
        assertEquals(31, SuggestRangeNotice.largestModeNumber(Arrays.asList(7, 31, 12, 8)));
        assertEquals(0, SuggestRangeNotice.largestModeNumber(Collections.<Integer>emptyList()));
        assertEquals(0, SuggestRangeNotice.largestModeNumber(null));
    }

    // ---- the notice reads the columns the computed chart holds, whatever the chart's filter panel shows ----

    /**
     * A filter hiding the highest columns. The chart was computed with Mode range 60 and holds columns 7 to 60; the
     * filter shows 7 to 40 only. Mode 55, ranked third, has a column: it is not named, and no range is asked for
     * that the chart already has. Mode 70, ranked seventh, has none: it alone is named.
     */
    @Test
    public void aFilterHidingTheHighestColumnsNeitherNamesAComputedModeNorLowersTheRange() {
        List<Integer> computed = columns(7, 60);
        List<Integer> shown = columns(7, 40);
        int control = 60;

        assertFalse(SuggestRangeNotice.ofChart(RANKING, 3, computed, control).isNeeded());

        SuggestRangeNotice seven = SuggestRangeNotice.ofChart(RANKING, 7, computed, control);
        assertEquals(Collections.singletonList(70), seven.getHiddenModeNumbers());
        assertEquals(Collections.singletonList(7), seven.getHiddenPlaces());
        assertEquals(70, seven.getSmallestRange());

        // What the shown columns alone would say, which is why they are not what the notice is given: mode 55
        // named, with a Mode range the chart was already computed with.
        SuggestRangeNotice fromShown = SuggestRangeNotice.ofChart(RANKING, 3, shown, control);
        assertEquals(Collections.singletonList(55), fromShown.getHiddenModeNumbers());
        assertTrue(fromShown.getSmallestRange() <= SuggestRangeNotice.largestModeNumber(computed));
    }

    /**
     * A filter hiding a column inside the range. The chart holds columns 7 to 60 and the filter hides mode 30 alone,
     * ranked fifth. The chart holds its column and a larger Mode range would not bring it back, so the notice does
     * not name it; what lies beyond the computed range is named as without the filter.
     */
    @Test
    public void aFilterHidingAColumnInsideTheRangeChangesNothing() {
        List<Integer> computed = columns(7, 60);
        List<Integer> shown = new ArrayList<>(computed);
        shown.remove(Integer.valueOf(30));
        int control = 60;

        SuggestRangeNotice six = SuggestRangeNotice.ofChart(RANKING, 6, computed, control);
        assertFalse(six.isNeeded());
        assertEquals("", six.text());
        // The largest shown column is still the last computed one: this filter does not move the range either way.
        assertEquals(SuggestRangeNotice.largestModeNumber(computed), SuggestRangeNotice.largestModeNumber(shown));

        SuggestRangeNotice seven = SuggestRangeNotice.ofChart(RANKING, 7, computed, control);
        assertEquals(Collections.singletonList(70), seven.getHiddenModeNumbers());
        assertEquals("Ranked among the first 7 but not displayed: mode 70 (rank 7). "
                + "To display it, set Mode range to 70 and recompute the Single Mode Chart.", seven.text());
    }

    /**
     * With a chart computed its columns decide, not the Mode range control, which may have been moved since: the
     * chart holds 7 to 20, the control says 100, and the modes beyond 20 are still named.
     */
    @Test
    public void theControlIsNotReadWhenAChartIsComputed() {
        SuggestRangeNotice notice = SuggestRangeNotice.ofChart(RANKING, 3, columns(7, 20), 100);

        assertEquals(Arrays.asList(40, 55), notice.getHiddenModeNumbers());
        assertEquals(Arrays.asList(1, 3), notice.getHiddenPlaces());
        assertEquals(55, notice.getSmallestRange());
    }

    /** With no chart computed, the range is the Mode range control's value: the next chart's range. */
    @Test
    public void withNoChartComputedTheControlGivesTheRange() {
        assertEquals(Arrays.asList(40, 55),
                SuggestRangeNotice.ofChart(RANKING, 3, Collections.<Integer>emptyList(), 20).getHiddenModeNumbers());
        assertEquals(Arrays.asList(40, 55), SuggestRangeNotice.ofChart(RANKING, 3, null, 20).getHiddenModeNumbers());
        assertFalse(SuggestRangeNotice.ofChart(RANKING, 3, null, 55).isNeeded());
    }

    /** The mode numbers of a chart's columns, {@code first} to {@code last}, one per column. */
    private static List<Integer> columns(int first, int last) {
        List<Integer> numbers = new ArrayList<>();
        for (int n = first; n <= last; n++) {
            numbers.add(n);
        }
        return numbers;
    }
}
