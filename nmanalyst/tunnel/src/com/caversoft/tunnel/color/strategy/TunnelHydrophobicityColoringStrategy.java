package com.caversoft.tunnel.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.color.strategy.BasicSurfaceColoringStrategy;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.color.AtomColoringManager;
import com.caversoft.structure.color.AtomColoringManager.Weighting;
import com.caversoft.structure.color.WeightedAtomList;
import com.caversoft.structure.primary.Atom;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.caversoft.tunnel.model.Tunnel;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.vecmath.Tuple3f;

/**
 * Strategy for tunnel coloring according to the hydrophobicity of surrounding
 * residues.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TunnelHydrophobicityColoringStrategy extends BasicSurfaceColoringStrategy<Tunnel>
        implements TunnelSurfaceColoringStrategy {

    private static final int HYDROPHYLIC_COLOR_ID = 1;
    private static final int NEUTRAL_COLOR_ID = 2;
    private static final int HYDROPHOBIC_COLOR_ID = 3;
    
    private static final Map<Integer, String> ELEMENTS;
    
    static {
        ELEMENTS = Collections.unmodifiableMap(new HashMap<Integer, String>() {
            {
                put(HYDROPHYLIC_COLOR_ID, "Hydrophylic");
                put(NEUTRAL_COLOR_ID, "Neutral");
                put(HYDROPHOBIC_COLOR_ID, "Hydrophobic");
            }
        });
    }
    
    public TunnelHydrophobicityColoringStrategy(ColorController controller, ColoringType coloringType, boolean isDefault) {
        super(controller, TunnelColoringGroup.SURFACE, coloringType, "Hydrophobicity", isDefault);
    }

    @Override
    public List<Color> getColors(List<Vertex> vertices, Tunnel tunnel, ColorProfile profile) {
        // TODO optimize
        return vertices.stream().map(v -> getColor(v.getPosition(), tunnel, profile))
                .collect(Collectors.toList());
    }

    private Color getColor(Tuple3f point, Tunnel tunnel, ColorProfile colorProfile) {
        WeightedAtomList wal = AtomColoringManager.getDefault()
                .generateAtoms(tunnel.getStructure(), point, 5f, Weighting.CUBIC);
        
        // max and min values from the table
        float min = -1.81f, max = 1.81f;
        float hydrophobicity = 0f;
        for (int i = 0; i < wal.size(); i++) {
            Atom atom = wal.getAtom(i);
            ResidueType rt = atom.getResidue().getType();
            if (rt != null) {
                hydrophobicity += rt.getHydrophobicity() * wal.getNormalizedWeight(i);
            }
        }

        // get min/zero/max colors
        Color hydrophobic = getColor(HYDROPHOBIC_COLOR_ID, colorProfile);
        Color neutral = getColor(NEUTRAL_COLOR_ID, colorProfile);
        Color hydrofilic = getColor(HYDROPHYLIC_COLOR_ID, colorProfile);

        // interpolate
        float t, r, g, b;
        if (hydrophobicity >= 0) {
            t = hydrophobicity / max;
            r = (1 - t) * neutral.getR() + t * hydrophobic.getR();
            g = (1 - t) * neutral.getG() + t * hydrophobic.getG();
            b = (1 - t) * neutral.getB() + t * hydrophobic.getB();
        } else {
            t = (hydrophobicity - min) / (-min);
            r = (1 - t) * hydrofilic.getR() + t * neutral.getR();
            g = (1 - t) * hydrofilic.getG() + t * neutral.getG();
            b = (1 - t) * hydrofilic.getB() + t * neutral.getB();
        }

        return new Color(r, g, b);
    }
    
    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        return ELEMENTS;
    }

}
