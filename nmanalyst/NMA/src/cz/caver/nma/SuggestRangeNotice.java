package cz.caver.nma;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Which of the first modes of a Suggest ranking the Single Mode Chart does not display, and the smallest Mode range
 * value that displays them all.
 *
 * <p>Suggest ranks every non-trivial mode; the chart shows modes 7 to its Mode range value. A mode that ranks among
 * the first and lies beyond the range has no column, so the ranking found it and the chart cannot show it. This
 * class decides what to tell the user: the modes concerned, each with its place in the ranking, and the range to
 * recompute the chart with. It adds nothing to the chart.</p>
 *
 * <p>Pure: mode numbers and two counts in, a list and a number out. Mode numbers are the ones the chart shows
 * ("Mode#N"), places count from 1.</p>
 *
 * @author pierreb
 */
public final class SuggestRangeNotice {

    private final List<Integer> hiddenModeNumbers;
    private final List<Integer> hiddenPlaces;
    private final int placesLookedAt;
    private final int smallestRange;

    private SuggestRangeNotice(List<Integer> hiddenModeNumbers, List<Integer> hiddenPlaces, int placesLookedAt,
            int smallestRange) {
        this.hiddenModeNumbers = Collections.unmodifiableList(hiddenModeNumbers);
        this.hiddenPlaces = Collections.unmodifiableList(hiddenPlaces);
        this.placesLookedAt = placesLookedAt;
        this.smallestRange = smallestRange;
    }

    /**
     * @param rankedModeNumbers the ranked modes' numbers as the chart shows them, first place first; may be null
     * @param topCount how many of the first places to look at
     * @param modeRange the largest mode number the chart displays
     * @return the modes among the first {@code topCount} whose number is beyond {@code modeRange}, in ranked order
     */
    public static SuggestRangeNotice of(List<Integer> rankedModeNumbers, int topCount, int modeRange) {
        List<Integer> modes = new ArrayList<>();
        List<Integer> places = new ArrayList<>();
        int lookedAt = rankedModeNumbers == null ? 0 : Math.max(0, Math.min(topCount, rankedModeNumbers.size()));
        int largest = 0;
        for (int i = 0; i < lookedAt; i++) {
            Integer number = rankedModeNumbers.get(i);
            if (number != null && number > modeRange) {
                modes.add(number);
                places.add(i + 1);
                largest = Math.max(largest, number);
            }
        }
        return new SuggestRangeNotice(modes, places, lookedAt, largest);
    }

    /**
     * The notice for a chart given by the columns it holds.
     *
     * <p>The range a chart displays is the largest mode number among the columns it was computed with. The chart's
     * filter panel changes which columns are shown, not which were computed: a hidden column is neither a mode the
     * chart lacks nor a smaller range. So the caller passes every column the chart holds, shown or not. With no chart
     * computed, the range is the Mode range control's value, the one the next chart would be computed with.</p>
     *
     * @param rankedModeNumbers the ranked modes' numbers as the chart shows them, first place first; may be null
     * @param topCount how many of the first places to look at
     * @param chartModeNumbers the mode number of every column the computed chart holds, whether its filter panel
     * shows the column or not; null or empty when no chart is computed
     * @param modeRangeControl the Mode range control's value, used only when no chart is computed
     * @return the modes among the first {@code topCount} whose number is beyond the chart's range, in ranked order
     */
    public static SuggestRangeNotice ofChart(List<Integer> rankedModeNumbers, int topCount,
            Collection<Integer> chartModeNumbers, int modeRangeControl) {
        int chartRange = largestModeNumber(chartModeNumbers);
        return of(rankedModeNumbers, topCount, chartRange > 0 ? chartRange : modeRangeControl);
    }

    /**
     * @param modeNumbers the mode numbers of a chart's columns; may be null
     * @return the largest of them, which is the range the chart displays, or 0 when there is none
     */
    public static int largestModeNumber(Collection<Integer> modeNumbers) {
        int largest = 0;
        if (modeNumbers != null) {
            for (Integer number : modeNumbers) {
                if (number != null) {
                    largest = Math.max(largest, number);
                }
            }
        }
        return largest;
    }

    /** @return whether any of the first modes is not displayed */
    public boolean isNeeded() {
        return !hiddenModeNumbers.isEmpty();
    }

    /** @return the numbers of the first modes that are not displayed, in ranked order */
    public List<Integer> getHiddenModeNumbers() {
        return hiddenModeNumbers;
    }

    /** @return the place in the ranking of each mode of {@link #getHiddenModeNumbers()}, first place 1 */
    public List<Integer> getHiddenPlaces() {
        return hiddenPlaces;
    }

    /** @return the smallest Mode range value that displays every one of the first modes, or 0 when none is hidden */
    public int getSmallestRange() {
        return smallestRange;
    }

    /**
     * @return what to tell the user: the modes that were ranked but are not displayed, each with its place, and the
     * Mode range value to recompute the chart with; empty when every one of the first modes is displayed
     */
    public String text() {
        if (!isNeeded()) {
            return "";
        }
        StringBuilder named = new StringBuilder();
        for (int i = 0; i < hiddenModeNumbers.size(); i++) {
            if (i > 0) {
                named.append(", ");
            }
            named.append("mode ").append(hiddenModeNumbers.get(i)).append(" (rank ").append(hiddenPlaces.get(i)).append(')');
        }
        return "Ranked among the first " + placesLookedAt + " but not displayed: " + named + ". To display "
                + (hiddenModeNumbers.size() == 1 ? "it" : "them") + ", set Mode range to " + smallestRange
                + " and recompute the Single Mode Chart.";
    }

    /**
     * @param range the spheres the ranking was taken over, or null for the whole tunnel
     * @return {@link #text()}, naming the range when there is one: "Ranked among the first 6 over spheres 38 to 55 but
     * not displayed: ..." (apply 211)
     */
    public String text(cz.caver.nma.computation.SphereRange range) {
        String text = text();
        if (range == null || text.isEmpty()) {
            return text;
        }
        String head = "Ranked among the first " + placesLookedAt;
        return head + " over " + range.label() + text.substring(head.length());
    }
}
