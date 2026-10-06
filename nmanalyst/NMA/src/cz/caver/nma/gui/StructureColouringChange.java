package cz.caver.nma.gui;

import com.caversoft.color.ColorController;
import com.caversoft.color.Colorable;
import com.caversoft.color.strategy.ColoringStrategy;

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
 * @author pierreb
 */
final class StructureColouringChange {

    private StructureColouringChange() {
    }

    /**
     * @param colors    the colouring controller of the structures
     * @param strategy  the colouring to set on every colour profile of the structure
     * @param structure the structure to colour
     */
    static void apply(ColorController colors, ColoringStrategy strategy, Colorable structure) {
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
