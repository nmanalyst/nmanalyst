package cz.caver.controller.selection.color;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringType;
import com.caversoft.color.strategy.AbstractColoringStrategy;
import com.caversoft.structure.primary.Atom;
import cz.caver.controller.selection.GlobalSelection;
import java.util.Random;

/**
 * The strategy for coloring selections using uniform color.
 * 
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class SelectionUniformColoringStrategy extends AbstractColoringStrategy implements SelectionAtomColoringStrategy {

    private static final int COLOR_ID = 1;
    
    public static final String NAME = "Uniform color";
    
    public SelectionUniformColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, SelectionColoringGroup.ALL_COLORING_GROUPS, type, NAME, isDefault);
    }

    @Override
    public Color getColor(int selectionId, ColorProfile colorProfile) {
        Color color = getColors(colorProfile).get(COLOR_ID);
        if (color == null) {
            color = randomColor(selectionId);
            super.setColor(COLOR_ID, color, colorProfile);
        }
        return color;
    }

    /**
     * {@inheritDoc}
     * <p>
     * <b>Note:</b> This method is overriden as the element ID, i.e., the
     * selection ID, differs from a color index within the color profile.
     */
    @Override
    public void setColor(int selectionId, Color color, ColorProfile profile) {
        super.setColor(COLOR_ID, color, profile);
    }
    
    @Override
    public Color getColor(Atom atom, GlobalSelection selection, ColorProfile colorProfile) {
        return getColor(selection.getId(), colorProfile);
    }
    
    /**
     * Generates a random color such that it corresponds to selection identity.
     * 
     * @param selectionId
     * 
     * @return random color
     */
    private Color randomColor(int selectionId) {
        Random r = new Random(selectionId);
        return new Color(r.nextFloat(), r.nextFloat(), r.nextFloat());
    }
    
}
