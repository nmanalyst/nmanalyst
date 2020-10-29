package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.AmberAminoAcids;
import com.caversoft.structure.primary.Atom;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Strategy for coloring atoms by their partial charge.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class PartialChargeColoringStrategy extends AbstractAtomColoringStrategy {

    private static final String WARNING = "Missing hydrogens. Side-chain colors (e.g., ARG, LYS) might appear invalid.";
    
    private static final int NEGATIVE_COLOR_ID = 1;
    private static final int NEUTRAL_COLOR_ID = 2;
    private static final int POSITIVE_COLOR_ID = 3;
    
    private static final Map<Integer, String> ELEMENTS;
    
    static {
        ELEMENTS = Collections.unmodifiableMap(new HashMap<Integer, String>() {
            {
                put(NEGATIVE_COLOR_ID, "Negative");
                put(NEUTRAL_COLOR_ID, "Neutral");
                put(POSITIVE_COLOR_ID, "Positive");
            }
        });
    }

    public PartialChargeColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, "Partial charge", isDefault);
    }

    /**
     * Gets color of the atom according to the value of its partial charge.
     *
     * @param atom atom for which the color is determined
     * @param profile color profile used for coloring (border colors
     *   used)
     * 
     * @return color of the atom interpolated according to chosen color profile
     *   and determined according to its partial charge
     */
    @Override
    public Color getColor(Atom atom, ColorProfile profile) {
        AmberAminoAcids aaa = AmberAminoAcids.getDefault();
        
        // get charges
        float minCharge = aaa.getMinCharge();
        float maxCharge = aaa.getMaxCharge();
        Float charge = aaa.getCharge(atom);
        
        float range = Math.max(-minCharge, maxCharge);
        
        Color positive = getColor(POSITIVE_COLOR_ID, profile);
        Color neutral = getColor(NEUTRAL_COLOR_ID, profile);
        Color negative = getColor(NEGATIVE_COLOR_ID, profile);
        
        if (charge == null) {
            return neutral;
        }
        
        if (charge < 0f) {
            return Color.interpolate(neutral, negative, -charge / range);
        } else { // charge >= 0f
            return Color.interpolate(neutral, positive, charge / range);
        }
    }

    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        return ELEMENTS;
    }

    @Override
    public String getElementDescription(int elementId, Colorable colorable) {
        AmberAminoAcids aaa = AmberAminoAcids.getDefault();
        float range = Math.max(-aaa.getMinCharge(), aaa.getMaxCharge());
        
        if (elementId == NEGATIVE_COLOR_ID) {
            return String.format("(%.1f)", -range);
        } else if (elementId == POSITIVE_COLOR_ID) {
            return String.format("(%.1f)", range);
        } else { // neutral
            return "(0.0)";
        }
    }

    @Override
    protected String getWarningImpl(Colorable colorable) {
        if (colorable instanceof Structure == false) {
            return null;
        }
        
        Structure s = (Structure) colorable;
        if (!s.isHydrogenPresent()) { // FIXME check missing hydrogens instead
            return WARNING;
        }
        return null;
    }
    
}
