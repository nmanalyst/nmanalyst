package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.primary.Atom;

/**
 * Strategy for coloring atoms by custom colors.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public class AtomCustomColoringStrategy extends AbstractAtomColoringStrategy {

    public AtomCustomColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, "Custom atoms", isDefault);
    }

    /**
     * Gets color of given atom.
     *
     * @param atom atom
     * @param colorProfile target color profile
     * @return rgb color of given atom
     */
    @Override
    public Color getColor(Atom atom, ColorProfile colorProfile) {
        return getColor(atom.getId(), colorProfile);
    }

    @Override
    public Color getColor(int index, ColorProfile colorProfile) {
        return getColors(colorProfile).get(index);
    }

    @Override
    public void setColor(int index, Color color, ColorProfile colorProfile) {
        getColors(colorProfile).put(index, color);
    }

    /**
     * Sets color of given atom.
     *
     * @param atom atom
     * @param color color of given atom
     * @param colorProfile color profile
     */
    public void setColor(Atom atom, Color color, ColorProfile colorProfile) {
        setColor(atom.getId(), color, colorProfile);
    }
    
}
