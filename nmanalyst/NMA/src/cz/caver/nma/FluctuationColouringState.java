package cz.caver.nma;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Decides whether a structure's fluctuation colouring is on, from what its colour profiles
 * actually display, and which structures' recorded state has to change.
 * <p>
 * WHY THIS EXISTS. {@code NMAController}'s fluctuation flag answers "is fluctuation colouring on
 * for this structure?" for the NMA panel's Fluctuation toggle, the toolbar action's button and the
 * workspace save. Only NMA's own code paths wrote it, so choosing "Normal mode fluctuation" in the
 * colouring panel -- a second control over the same colouring -- left both toggles showing off,
 * and the workspace saving off, while the structure was visibly coloured. The controller now keeps
 * the flag in step with what is displayed; these are the two decisions that takes. Pinned by
 * {@code FluctuationColouringStateTest}.
 */
final class FluctuationColouringState {

    /**
     * The identity of the normal-mode colouring strategy, as returned by its {@code getName()} --
     * NOT its label. Tied to the strategy by a test, so a rename cannot silently turn every
     * structure off.
     */
    static final String NORMAL_MODE_STRATEGY = "NormalModeColoringStrategy";

    private FluctuationColouringState() {
    }

    /**
     * Whether a structure is on the fluctuation colouring, given the strategies its profiles display.
     * <p>
     * A structure has one profile per colouring group, and the colouring panel can set one group
     * without the others. Only a structure showing it in EVERY group counts as on, which is how the
     * Fluctuations toggles leave a structure; one whose representations are on different colourings
     * is not, and each keeps its own. This is the one definition of "on": the flag's sync and the
     * recolouring at a change of the active modes both go by it.
     *
     * @param displayedStrategyNames the name of the strategy each profile currently displays;
     *                               null entries are profiles with no strategy yet
     *
     * @return true when there is at least one profile and every profile displays the normal-mode
     *         strategy
     */
    static boolean isShown(Collection<String> displayedStrategyNames) {
        if (displayedStrategyNames == null || displayedStrategyNames.isEmpty()) {
            return false;
        }
        for (String name : displayedStrategyNames) {
            if (!NORMAL_MODE_STRATEGY.equals(name)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The structures whose recorded state differs from what they now show, with the state to
     * record.
     * <p>
     * Only structures present in {@code shown} are examined: one that is recorded but no longer
     * examined -- a removed structure -- is left to the removal path. A structure never recorded
     * counts as off, so one that is neither recorded nor showing it produces no announcement.
     *
     * @param <S>      structure type
     * @param recorded the state as currently recorded; may be null
     * @param shown    what each examined structure now shows; may be null
     *
     * @return the structures to update, in {@code shown}'s order; never null
     */
    static <S> Map<S, Boolean> changes(Map<S, Boolean> recorded, Map<S, Boolean> shown) {
        Map<S, Boolean> changes = new LinkedHashMap<>();
        if (shown == null) {
            return changes;
        }
        for (Map.Entry<S, Boolean> entry : shown.entrySet()) {
            boolean was = recorded != null && Boolean.TRUE.equals(recorded.get(entry.getKey()));
            boolean now = Boolean.TRUE.equals(entry.getValue());
            if (was != now) {
                changes.put(entry.getKey(), now);
            }
        }
        return changes;
    }
}
