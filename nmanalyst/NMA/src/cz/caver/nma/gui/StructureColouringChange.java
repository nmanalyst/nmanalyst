package cz.caver.nma.gui;

import com.caversoft.color.ColorController;
import com.caversoft.color.Colorable;
import com.caversoft.color.strategy.ColoringStrategy;
import javax.swing.SwingUtilities;

/**
 * Sets a colouring on one structure so that the 3D view shows it whatever the structure is drawn as.
 *
 * <p>The renderer keeps the atom colours of the atom-and-bond representations (wireframe, sticks, balls) for each
 * structure, and on a colouring change it drops them for one structure only: the one the colouring controller holds
 * as its active one. That is the structure of the Coloring panel, which follows a sole active structure and stays
 * on the last one when several are active. A colouring set on any other structure reached its cartoon, which keeps
 * no such colours, and left its sticks as they were. So the structure is made the controller's active one for the
 * change, and the earlier one is put back.</p>
 *
 * <p>Every path of the module that switches the fluctuation colouring of a structure on or off sets it through
 * here: after a normal-mode computation, from the Fluctuations toggle of the Normal Mode Analysis window, from the
 * Fluctuations action of the Visualization menu, and from the controller for the structures of a loaded workspace.</p>
 *
 * <p>The structure is made the active one on the event thread only, where the listeners of the colouring controller,
 * the Coloring panel among them, expect that change. Called from another thread, as the toggle's handler is by the
 * workspace thread at the end of a load, the colouring is set as it was before this class, and the atom colours kept
 * for a structure that is not the Coloring panel's stay as they are. The same holds for a structure the controller
 * holds no colour profiles for, as one removed while its fluctuations were computed: it is never made the active one,
 * setting the colouring on it fails as it does without this class, and the callers that catch that failure go on
 * catching it.</p>
 *
 * @author pierreb
 */
public final class StructureColouringChange {

    private StructureColouringChange() {
    }

    /**
     * @param colors    the colouring controller of the structures
     * @param strategy  the colouring to set on every colour profile of the structure
     * @param structure the structure to colour
     */
    public static void apply(ColorController colors, ColoringStrategy strategy, Colorable structure) {
        if (!SwingUtilities.isEventDispatchThread() || colors.getColorProfiles(structure) == null) {
            colors.setColoringStrategy(strategy, structure);
            return;
        }
        Colorable before = colors.getActiveColorable();
        colors.setActiveColorable(structure);
        try {
            colors.setColoringStrategy(strategy, structure);
        } finally {
            if (before != structure) {
                colors.setActiveColorable(before);
            }
        }
    }
}
