package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.color.scale.HCLColorScale;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import java.util.HashMap;
import java.util.Map;

/**
 * Strategy for coloring residues by their type and its hydrophobicity.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public class ResidueHydrophobicityColoringStrategy extends AbstractAtomColoringStrategy {

    /**
     * Residue hydrophobicity coloring strategy name.
     */
    public static final String NAME = "Hydrophobicity";
    
    private static final int HYDROPHYLIC_COLOR_ID = 1;
    private static final int NEUTRAL_COLOR_ID = 2;
    private static final int HYDROPHOBIC_COLOR_ID = 3;
    private static final int UNKNOWN_COLOR_ID = 4;
    
    private Map<Structure, Float> minHydrophobicities = new HashMap<>();
    private Map<Structure, Float> maxHydrophobicities = new HashMap<>();
    
    public ResidueHydrophobicityColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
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
        Structure s = atom.getStructure();
        if (!minHydrophobicities.containsKey(s)) {
            initMinMaxHydrophobicites(s);
        }
        
        float min = minHydrophobicities.get(s);
        float max = maxHydrophobicities.get(s);
        
        if (Float.isNaN(min) || Float.isNaN(max)) {
            // structure does not contain any residue wuth known hydrophobicity
            return getColor(UNKNOWN_COLOR_ID, colorProfile);
        }

        if (!atom.getResidue().isAminoAcid()) {
            return getColor(UNKNOWN_COLOR_ID, colorProfile);
        }

        HCLColorScale hydrophobic = new HCLColorScale(
                getColor(NEUTRAL_COLOR_ID, colorProfile),
                getColor(HYDROPHOBIC_COLOR_ID, colorProfile),
                0.9f, 0.9f);
        HCLColorScale hydrophilic = new HCLColorScale(
                getColor(NEUTRAL_COLOR_ID, colorProfile),
                getColor(HYDROPHYLIC_COLOR_ID, colorProfile),
                0.9f, 0.9f);
        
        float h = atom.getResidue().getType().getHydrophobicity();
        float range = Math.max(Math.abs(min), Math.abs(max));
        if (h > 0f) {
            return hydrophobic.getColor(h / range);
        } else if (h < 0f) {
            return hydrophilic.getColor(-h / range);
        } else {
            return getColor(NEUTRAL_COLOR_ID, colorProfile);
        }
    }
    
    private void initMinMaxHydrophobicites(Structure structure) {
        float min = Float.NaN;
        float max = Float.NaN;
        
        for (Residue r : structure.getResidues()) {
            ResidueType rt = r.getType();
            if (rt != null) {
                float h = rt.getHydrophobicity();
                if (Float.isNaN(min)) {
                    min = max = h;
                } else {
                    if (h < min) {
                        min = h;
                    }
                    if (h > max) {
                        max = h;
                    }
                }
            }
        }
        
        minHydrophobicities.put(structure, min);
        maxHydrophobicities.put(structure, max);
    }
    
    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        Float min = null;
        Float max = null;
        if (colorable instanceof Structure) {
            Structure s = (Structure) colorable;
            if (!minHydrophobicities.containsKey(s)) {
                initMinMaxHydrophobicites(s);
            }
            min = minHydrophobicities.get(s);
            max = maxHydrophobicities.get(s);
        }
        
        Float range = (min != null) ? Math.max(Math.abs(min), Math.abs(max)) : null;
        
        return new HashMap<Integer, String>() {
            {
                put(HYDROPHYLIC_COLOR_ID, elementName("Hydrophilic", -1f, range));
                put(NEUTRAL_COLOR_ID, "Neutral");
                put(HYDROPHOBIC_COLOR_ID, elementName("Hydrophobic", 1f, range));
                put(UNKNOWN_COLOR_ID, "Unknown");
            }
        };
    }
    
    private String elementName(String name, float sign, Float range) {
        if (range != null && !range.isNaN()) {
            return String.format("%s (%.1f)", name, sign * range);
        }
        return name;
    }
    
    @Override
    public String getElementName(int elementId) {
        return "";
    }
    
}
