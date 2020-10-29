package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.primary.Atom;
import java.util.HashMap;
import java.util.Map;

/**
 * Strategy for coloring carbons according to charge of amino acid side chains.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class CarbonChargeColoringStrategy extends CarbonResidueColoringStrategy {
    
    public CarbonChargeColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, ResidueChargeColoringStrategy.NAME, isDefault);
    }

    @Override
    public Color getColor(Atom atom, ColorProfile colorProfile) {
        if (atom.isCarbon()) {
            int colorId = ResidueChargeColoringStrategy.getColorId(atom, colorProfile);
            return getColor(RESIDUE_ELEMENT_OFFSET + colorId, colorProfile);
        }
        return super.getColor(atom, colorProfile);
    }

    @Override
    protected Map<Integer, String> getResidueElements(Colorable colorable) {
        return new HashMap<Integer, String>() {
            {
                put(RESIDUE_ELEMENT_OFFSET + 1, "Negative");
                put(RESIDUE_ELEMENT_OFFSET + 2, "Neutral");
                put(RESIDUE_ELEMENT_OFFSET + 3, "Positive");
                put(RESIDUE_ELEMENT_OFFSET + 4, "Unknown");
            }
        };
    }
    
    @Override
    public String getElementName(int elementId) {
        if (elementId > RESIDUE_ELEMENT_OFFSET) {
            return "(6, Carbon)";
        }
        return super.getElementName(elementId);
    }
    
}
