package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.primary.Atom;
import java.util.Random;

/**
 * Colors structure's Atoms & Bonds, Cartoons and Surface using uniform color.
 * 
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class StructureUniformColoringStrategy extends AbstractAtomColoringStrategy {

    private static final int COLOR_ID = 1;
    
    public static final String NAME = "Uniform color";
    
    public StructureUniformColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, NAME, isDefault);
    }

    @Override
    public Color getColor(int structureId, ColorProfile colorProfile) {
        Color color = getColors(colorProfile).get(COLOR_ID);
        if (color == null) {
            color = randomColor(structureId);
            setColor(COLOR_ID, color, colorProfile);
        }
        return color;
    }

    /**
     * {@inheritDoc}
     * <p>
     * <b>Note:</b> This method is overriden as the element ID, i.e., the
     * tunnel ID, differs from a color index within the color profile.
     */
    @Override
    public void setColor(int tunnelId, Color color, ColorProfile profile) {
        super.setColor(COLOR_ID, color, profile);
    }
    
    @Override
    public Color getColor(Atom atom, ColorProfile colorProfile) {
        int structureId = atom.getStructure().getId();
        return getColor(structureId, colorProfile);
    }

    /**
     * Generates a random color such that it corresponds to structure identity.
     * 
     * @param structureId
     * 
     * @return random color
     */
    private Color randomColor(int structureId) {
        Random r = new Random(structureId);
        return new Color(r.nextFloat(), r.nextFloat(), r.nextFloat());
    }

}
