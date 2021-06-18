package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringType;
import com.caversoft.color.strategy.AbstractColoringStrategy;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.primary.Atom;

/**
 * Abstract strategy for coloring atoms.
 * <p>
 * TODO implement surface coloring by interpolating atom colors, see AtomSurfaceBuffer
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public abstract class AbstractAtomColoringStrategy extends AbstractColoringStrategy
        implements AtomColoringStrategy {

    public AbstractAtomColoringStrategy(ColorController controller, ColoringType coloringType, String name, boolean isDefault) {
        super(controller, StructureColoringGroup.ALL_COLORING_GROUPS, coloringType, name, isDefault);
    }

    /**
     * Returns color of an {@code atom}.
     *
     * @param atom atom
     * @param profile color profile
     * 
     * @return color of given atom
     */
    @Override
    public Color getColor(Atom atom, ColorProfile profile) {
        return getColors(profile).get((int) atom.getElement());
    }

    /**
     * Returns color of an {@code atom}.
     *
     * @param atom atom
     * @param structure structure
     * @param profile color profile
     * 
     * @return color of given atom
     */
    @Override
    public Color getColor(Atom atom, Structure structure, ColorProfile profile) {
        return getColor(atom, profile);
    }
    
}
