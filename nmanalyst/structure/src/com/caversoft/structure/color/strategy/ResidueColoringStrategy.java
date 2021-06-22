package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.primary.Atom;

/**
 * Strategy for coloring residues by their type.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public final class ResidueColoringStrategy extends AbstractAtomColoringStrategy {

    /**
     * Residue coloring strategy name.
     */
    public static final String NAME = "Amino acid";
    
    public ResidueColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, NAME, isDefault);
    }

    @Override
    public Color getColor(int index, ColorProfile colorProfile) {
        if (getColors(colorProfile).get(index) == null) {
            setColor(index, Color.DEFAULT_COLOR, colorProfile);
            return Color.DEFAULT_COLOR;
        } else {
            return getColors(colorProfile).get(index);
        }
    }

    @Override
    public Color getColor(Atom atom, ColorProfile colorProfile) {
        int residueTypeId = atom.getResidue().getTypeId();
        if (getColors(colorProfile).get(residueTypeId) == null) {
            setColor(residueTypeId, Color.DEFAULT_COLOR, colorProfile);
            return Color.DEFAULT_COLOR;
        } else {
            return getColors(colorProfile).get(residueTypeId);
        }
    }

    @Override
    public String getElementName(int elementId) {
        ResidueType rt = Chemistry.getResidueType((byte) elementId);
        if (rt != null) {
            return "(" + rt.getName() + ")";
        } else {
            return "(Unknown/Ligand)";
        }
    }
    
}
