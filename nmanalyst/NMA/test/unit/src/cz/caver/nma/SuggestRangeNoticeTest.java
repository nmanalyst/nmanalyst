package cz.caver.nma;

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
}
