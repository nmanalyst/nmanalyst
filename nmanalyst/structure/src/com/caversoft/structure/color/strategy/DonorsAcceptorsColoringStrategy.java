package com.caversoft.structure.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.primary.Atom;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Strategy for coloring residues by their type.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public class DonorsAcceptorsColoringStrategy extends AbstractAtomColoringStrategy {

    private static final int DONORS_COLOR_ID = 1;
    private static final int ACCEPTORS_COLOR_ID = 2;
    private static final int DONORS_ACCEPTORS_COLOR_ID = 3;
    private static final int UNKNOWN_COLOR_ID = 4;
    
    private static final Map<Integer, String> ELEMENTS;
    
    static {
        ELEMENTS = Collections.unmodifiableMap(new HashMap<Integer, String>() {
            {
                put(DONORS_COLOR_ID, "Donors");
                put(ACCEPTORS_COLOR_ID, "Acceptors");
                put(DONORS_ACCEPTORS_COLOR_ID, "Acceptors & Donors");
                put(UNKNOWN_COLOR_ID, "Unknown");
            }
        });
    }
    
    public DonorsAcceptorsColoringStrategy(ColorController controller, ColoringType type, boolean isDefault) {
        super(controller, type, "Donors and Acceptors", isDefault);
    }

    @Override
    public Color getColor(int index, ColorProfile colorProfile) {
        if (getColors(colorProfile) == null || getColors(colorProfile).get(index) == null) {
            return Color.DEFAULT_COLOR;
        }
        return getColors(colorProfile).get(index);
    }

    @Override
    public Color getColor(Atom atom, ColorProfile colorProfile) {
        if (atom.isAcceptor() && atom.isDonor()) {
            return getColor(DONORS_ACCEPTORS_COLOR_ID, colorProfile);
        } else if (atom.isAcceptor()) {
            return getColor(ACCEPTORS_COLOR_ID, colorProfile);
        } else if (atom.isDonor()) {
            return getColor(DONORS_COLOR_ID, colorProfile);
        } else {
            return getColor(UNKNOWN_COLOR_ID, colorProfile);
        }
    }

    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        return ELEMENTS;
    }

}
