package cz.caver.nma.util;

import cz.caver.nma.model.FluctuationMath;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Pure derivations of what the Single Normal-Mode Viewer header marks and the mode-range controls
 * show for one structure. Every answer is computed from the ACTIVE set alone, so it never depends
 * on what was drawn or flagged before. That is the property the per-mode "selected" flags lost: a
 * flag only changed where some writer happened to touch it, and a mode outside both the old and the
 * new active set kept its mark forever.
 * <p>
 * NUMBERING. Every mode number taken or returned by the methods below is what
 * {@code NMA.getNumber()} yields: zero-based, so "Mode#11" is 10. {@link #spanFor} is the one method
 * that converts, because the slider and its spinners use the displayed, one-based numbers; its
 * result is in that convention. {@link #describeMarks} prints displayed numbers.
 * <p>
 * No Swing, no controller, no platform: unit-testable on plain collections.
 */
public final class ModeSelectionMarks {

    /**
     * Text of the non-modal warning shown while the active set is not the whole of its span.
     */
    public static final String NON_CONTIGUOUS_WARNING = "Warning: non-contiguous mode selection";

    private ModeSelectionMarks() {
    }

    /**
     * Whether a mode's header carries the blue mark: true exactly for the active modes.
     *
     * @param activeModeNumbers the numbers of the active modes ({@code null} means none)
     * @param modeNumber the number of the mode asked about
     * @return true iff the mode is active
     */
    public static boolean isMarked(Collection<Integer> activeModeNumbers, int modeNumber) {
        return activeModeNumbers != null && activeModeNumbers.contains(modeNumber);
    }

    /**
     * The modes of a structure whose header carries the mark: those of {@code allModeNumbers} that
     * are active. An active mode that the structure does not have (its list holds no such number)
     * has no header, so it is not in the result.
     *
     * @param allModeNumbers the numbers of every mode of the structure
     * @param activeModeNumbers the numbers of the active modes ({@code null} means none)
     * @return the marked mode numbers, ascending
     */
    public static Set<Integer> marked(Collection<Integer> allModeNumbers,
            Collection<Integer> activeModeNumbers) {
        Set<Integer> result = new TreeSet<>();
        if (allModeNumbers == null) {
            return result;
        }
        for (Integer number : allModeNumbers) {
            if (number != null && isMarked(activeModeNumbers, number)) {
                result.add(number);
            }
        }
        return result;
    }

    /**
     * The lower and upper value the mode-range slider and its spinners show for an active set: its
     * span, first and last active mode, in the slider's own one-based convention.
     *
     * @param activeModeNumbers the numbers of the active modes, {@code NMA.getNumber()} values
     * @return {lower, upper}, or {@code null} for an empty set (there is no span to show, and the
     * widgets keep their last range, which is also the range a "compute" with nothing active uses)
     */
    public static int[] spanFor(Collection<Integer> activeModeNumbers) {
        if (activeModeNumbers == null || activeModeNumbers.isEmpty()) {
            return null;
        }
        TreeSet<Integer> sorted = new TreeSet<>(activeModeNumbers);
        return new int[]{sorted.first() + 1, sorted.last() + 1};
    }

    /**
     * Whether the non-contiguous warning shows: the active set is not the whole of its span. An
     * empty or single-mode set never warns.
     */
    public static boolean warnsNonContiguous(Collection<Integer> activeModeNumbers) {
        return ModeIndexManager.isDiscontinuous(activeModeNumbers);
    }

    /**
     * The marked modes as a short text for the log: displayed numbers, each run of three or more
     * consecutive modes as "Modes a to b", every other mode as "Mode n", joined by commas, exactly
     * as the mode-info tooltip prints them.
     *
     * @param markedModeNumbers {@code NMA.getNumber()} values
     * @return the text, or "none" for no marks
     */
    public static String describeMarks(Collection<Integer> markedModeNumbers) {
        if (markedModeNumbers == null || markedModeNumbers.isEmpty()) {
            return "none";
        }
        List<Integer> displayed = new ArrayList<>();
        for (Integer number : new TreeSet<>(markedModeNumbers)) {
            displayed.add(number + 1);
        }
        List<String> tokens = new ArrayList<>();
        for (String item : FluctuationMath.compressRuns(displayed)) {
            tokens.add(item.contains(" to ") ? "Modes " + item : "Mode " + item);
        }
        return String.join(", ", tokens);
    }
}
