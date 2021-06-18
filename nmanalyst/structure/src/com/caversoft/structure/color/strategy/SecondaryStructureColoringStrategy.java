package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import java.util.HashMap;
import java.util.Map;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public class SecondaryStructureColoringStrategy extends AbstractAtomColoringStrategy {

    public SecondaryStructureColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, "Secondary structure type", isDefault);
    }

    @Override
    public Color getColor(Atom atom, ColorProfile colorProfile) {
        return getColors(colorProfile).get(atom.getResidue().getSecondaryStructureFamily().ordinal() + 1);
    }

    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        Map<Integer, String> secondaryStructureElements = new HashMap<>();
        for (Integer i : Chemistry.getSecondaryStructureTypes().keySet()) {
            secondaryStructureElements.put(i, Chemistry.getSecondaryStructureType(i).getIdentifier());
        }
        return secondaryStructureElements;
    }

}
