package com.caversoft.structure.color;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringGroup;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.structure.color.strategy.AtomCustomColoringStrategy;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.color.strategy.AtomColoringStrategy;

/**
 * TODO JavaDoc, comment on facade
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public class StructureColorProfile extends ColorProfile {

    public StructureColorProfile(ColorController controller, ColoringGroup group) {
        this(controller, group, true);
    }

    public StructureColorProfile(ColorController controller, ColoringGroup group, boolean useDefaultStrategies) {
        super(controller, group, useDefaultStrategies);

        ColoringStrategy custom = getColoringStrategy(StructureColorController.getDefault().CUSTOM_COLORING_TYPE);
        if (custom == null) {
            AtomCustomColoringStrategy strategy = (AtomCustomColoringStrategy) controller.getColoringStrategy(StructureColorController.getDefault().CUSTOM_COLORING_TYPE, "Custom atoms");
            addColoringStrategy(strategy);
            addCurrentColoringStrategy(strategy);
        }
    }

    /**
     * Returns a color for an {@code atom} obtained from the currently active coloring strategy.
     * <p>
     * <b>Note:</b> This method is a facade for the underlying active coloring strategy which may not implement
     * {@link AtomColoringStrategy}.
     *
     * @param atom the atom for which the color is requested
     *
     * @return the color for specified atom
     *
     * @throws UnsupportedOperationException if the underlying active coloring strategy does not implement
     *                                       {@link AtomColoringStrategy}
     */
    public Color getColor(Atom atom) {
        ColoringStrategy custom = getColoringStrategy(StructureColorController.getDefault().CUSTOM_COLORING_TYPE);
        if (custom != null) {
            Color color = ((AtomColoringStrategy) custom).getColor(atom, this);
            if (color != null) {
                return color;
            }
        }

        if (coloringStrategy instanceof AtomColoringStrategy) {
            return ((AtomColoringStrategy) coloringStrategy).getColor(atom, this);
        } else {
            throw new UnsupportedOperationException("The coloring strategy (" + coloringStrategy + ") does not support coloring of atoms.");
        }
    }

    public void resetCustomColoring() {
        AtomCustomColoringStrategy strategy = (AtomCustomColoringStrategy) colorController.getColoringStrategy(StructureColorController.getDefault().CUSTOM_COLORING_TYPE, "Custom atoms");
        if (strategies.containsKey(StructureColorController.getDefault().CUSTOM_COLORING_TYPE)) {
            strategies.get(StructureColorController.getDefault().CUSTOM_COLORING_TYPE).get(strategy).clear();
        }
    }

}
