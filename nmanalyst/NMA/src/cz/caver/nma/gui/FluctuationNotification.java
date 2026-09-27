package cz.caver.nma.gui;

import com.caversoft.structure.Structure;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Decides which structures are told that their fluctuations are ready.
 * <p>
 * WHY THIS EXISTS. When a normal-mode computation finished,
 * {@code NMATopComponent.checkAndFinalizeComputations} announced the result for one structure --
 * whichever happened to complete last -- and only when that one was in the current selection. With
 * a single structure that is always the right structure, so the fluctuation colouring came on by
 * itself; with two, only the last to finish could be announced and the other was never told, so
 * its colouring stayed off even though its data was computed and waiting. If the last to finish
 * was not selected, nothing was announced at all.
 * <p>
 * Pulled out of a Swing callback nested three deep so the rule is a pure set intersection that can
 * be read and tested on its own. Pinned by {@code FluctuationNotificationTest}.
 */
final class FluctuationNotification {

    private FluctuationNotification() {
    }

    /**
     * The structures worth announcing: those whose fluctuations completed AND that the user is
     * currently looking at.
     * <p>
     * The caller's order is carried through and never imposed. Which structure is announced first
     * decides the propagation source in comparative mode, and that is not this method's decision
     * to make -- the same reasoning as {@code NMAController.retainLiveStructures}.
     *
     * @param structuresWithFluctuations structures whose fluctuation computation succeeded; may be
     *                                   null or empty
     * @param selectedStructures         the current selection; may be null or empty, in which case
     *                                   there is nothing on screen to update
     *
     * @return the structures to announce, in the caller's order, without repeats; never null
     */
    static List<Structure> targets(Collection<Structure> structuresWithFluctuations,
            Set<Structure> selectedStructures) {
        List<Structure> targets = new ArrayList<>();
        if (structuresWithFluctuations == null || selectedStructures == null
                || selectedStructures.isEmpty()) {
            return targets;
        }

        Set<Structure> alreadyAdded = new LinkedHashSet<>();
        for (Structure structure : structuresWithFluctuations) {
            if (structure != null && selectedStructures.contains(structure)
                    && alreadyAdded.add(structure)) {
                targets.add(structure);
            }
        }
        return targets;
    }
}
