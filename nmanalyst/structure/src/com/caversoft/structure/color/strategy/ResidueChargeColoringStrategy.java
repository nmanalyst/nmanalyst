package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Strategy for coloring residues by their side chain charges.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class ResidueChargeColoringStrategy extends AbstractAtomColoringStrategy {

    /**
     * Residue charge coloring strategy name.
     */
    public static final String NAME = "Charge";
    
    private static final int NEGATIVE_COLOR_ID = 1;
    private static final int NEUTRAL_COLOR_ID = 2;
    private static final int POSITIVE_COLOR_ID = 3;
    private static final int UNKNOWN_COLOR_ID = 4;
    
    private static final Map<Integer, String> ELEMENTS;
    
    static {
        ELEMENTS = Collections.unmodifiableMap(new HashMap<Integer, String>() {
            {
                put(NEGATIVE_COLOR_ID, "Negative");
                put(NEUTRAL_COLOR_ID, "Neutral");
                put(POSITIVE_COLOR_ID, "Positive");
                put(UNKNOWN_COLOR_ID, "Unknown");
            }
        });
    }
    
    public ResidueChargeColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, NAME, isDefault);
    }

    @Override
    public Color getColor(int index, ColorProfile colorProfile) {
        if (getColors(colorProfile) == null || getColors(colorProfile).get(index) == null) {
            return Color.DEFAULT_COLOR;
        } else {
            return getColors(colorProfile).get(index);
        }
    }

    @Override
    public Color getColor(Atom atom, ColorProfile colorProfile) {
        int colorId = getColorId(atom, colorProfile);
        if (colorId == UNKNOWN_COLOR_ID) {
            return Color.DEFAULT_COLOR;
        } else {
            return getColor(colorId, colorProfile);
        }
    }

    static int getColorId(Atom atom, ColorProfile colorProfile) {
        Residue r = atom.getResidue();
        if (!r.isAminoAcid()) {
            // unknown charge, ligands, waters, nucleobasis, etc.
            return UNKNOWN_COLOR_ID;
        }
        switch (r.getType().getCharge()) {
            case NEGATIVE:
                return NEGATIVE_COLOR_ID;
            case NEUTRAL:
                return NEUTRAL_COLOR_ID;
            case POSITIVE:
                return POSITIVE_COLOR_ID;
            default:
                return UNKNOWN_COLOR_ID;
        }
    }
    
    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        return ELEMENTS;
    }
    
    @Override
    public String getElementName(int elementId) {
        return "";
    }
    
}
