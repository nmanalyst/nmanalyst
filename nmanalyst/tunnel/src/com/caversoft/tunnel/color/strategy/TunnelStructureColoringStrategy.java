package com.caversoft.tunnel.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.color.strategy.BasicSurfaceColoringStrategy;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.structure.color.AtomColoringManager;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.caversoft.tunnel.model.Tunnel;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Strategy for coloring of tunnel surface by colors of sourrounding atoms.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelStructureColoringStrategy extends BasicSurfaceColoringStrategy<Tunnel>
        implements TunnelSurfaceColoringStrategy {

    public TunnelStructureColoringStrategy(ColorController controller, ColoringType coloringType, boolean isDefault) {
        super(controller, TunnelColoringGroup.SURFACE, coloringType, "Structure", isDefault);
    }

    // TODO optimize
    @Override
    public List<Color> getColors(List<Vertex> vertex, Tunnel tunnel, ColorProfile profile) {
        return vertex.stream()
                .map(v -> AtomColoringManager.getDefault().generateColor(tunnel.getStructure(), v))
                .collect(Collectors.toList());
    }

    /**
     * Returns empty map since a tunnel is colored according to its structure.
     * 
     * @param colorable
     * 
     * @return empty map
     */
    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        return Collections.emptyMap();
    }
    
}
