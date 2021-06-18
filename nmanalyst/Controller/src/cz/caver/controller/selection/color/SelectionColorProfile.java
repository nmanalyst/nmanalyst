package cz.caver.controller.selection.color;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringGroup;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.structure.primary.Atom;
import cz.caver.controller.selection.GlobalSelection;

/**
 * TODO JavaDoc, comment on facade
 * 
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class SelectionColorProfile extends ColorProfile {

    /**
     * TODO JavaDoc
     * 
     * @param controller
     * @param group 
     */
    public SelectionColorProfile(ColorController controller, ColoringGroup group) {
        this(controller, group, true);
    }

    /**
     * TODO JavaDoc
     * 
     * @param controller
     * @param group
     * @param useDefaultStrategies 
     */
    public SelectionColorProfile(ColorController controller, ColoringGroup group, boolean useDefaultStrategies) {
        super(controller, group, useDefaultStrategies);
        
        // TODO AJ: what/why?, probably see ColorCommand
        if (getColoringStrategy(SelectionColorController.getDefault().CUSTOM_COLORING_TYPE) == null) {
            ColoringStrategy customColoringStrategy
                    = controller.getColoringStrategy(SelectionColorController.getDefault().CUSTOM_COLORING_TYPE, "Custom atoms");
            addColoringStrategy(customColoringStrategy);
            addCurrentColoringStrategy(customColoringStrategy);
        }
    }

    /**
     * Returns color for an {@code atom} regarding its {@code selection}
     * obtained by active coloring strategy.
     *
     * @param selection selection
     * @param atom atom
     * 
     * @return color for {@code atom}
     */
    public Color getColor(GlobalSelection selection, Atom atom) {
        
        
         ColoringStrategy custom = getColoringStrategy(SelectionColorController.getDefault().CUSTOM_COLORING_TYPE);
        if (custom != null) {
            Color color = ((SelectionAtomColoringStrategy) custom).getColor(atom, selection, this);
            if (color != null) {
                return color;
            }
        }
        
        return ((SelectionAtomColoringStrategy) coloringStrategy).getColor(atom, selection, this);
    }
    
}
