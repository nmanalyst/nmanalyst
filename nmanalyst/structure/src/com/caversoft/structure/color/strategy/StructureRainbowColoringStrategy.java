package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.primary.Atom;
import java.util.Collections;
import java.util.Map;

/**
 * Strategy for coloring atoms by their temperature factor.
 *
 * @author Júlia Murínová <author19@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public class StructureRainbowColoringStrategy extends AbstractAtomColoringStrategy {

    public StructureRainbowColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, "Rainbow", isDefault);
    }

    @Override
    public Color getColor(Atom atom, ColorProfile colorProfile) {
        int total = atom.getStructure().getResidueCount();
        float pos = (1f / total) * atom.getResidue().getId();
        return new Color(java.awt.Color.getHSBColor(pos, 1f, 1f));
    }

    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        return Collections.emptyMap();
    }

}
