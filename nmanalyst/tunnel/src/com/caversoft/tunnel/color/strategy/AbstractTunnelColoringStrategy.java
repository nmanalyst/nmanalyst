package com.caversoft.tunnel.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringType;
import com.caversoft.color.strategy.BasicSurfaceColoringStrategy;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.caversoft.tunnel.model.Tunnel;
import java.util.List;
import java.util.stream.Collectors;
import javax.vecmath.Vector4f;

/**
 * Abstract class providing a base class for implementaiton of tunnel coloring
 * strategies.
 * <p>
 * <b>Note:</b> The implementing strategies have to support coloring of tunnel
 * spheres as well as tunnel surface.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public abstract class AbstractTunnelColoringStrategy extends BasicSurfaceColoringStrategy<Tunnel>
        implements TunnelColoringStrategy, TunnelSurfaceColoringStrategy {

    public AbstractTunnelColoringStrategy(ColorController controller, ColoringType type, String name, boolean isDefault) {
        super(controller, TunnelColoringGroup.ALL_COLORING_GROUPS, type, name, isDefault);
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public abstract Color getColor(Vector4f sphere, Tunnel tunnel, ColorProfile profile);

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Color> getColors(List<Vertex> vertices, Tunnel tunnel, ColorProfile profile) {
        return vertices.stream()
                .map(v -> getColor(v, tunnel, profile))
                .collect(Collectors.toList());
    }
    
    /**
     * TODO JavaDoc
     * 
     * @param vertex
     * @param tunnel
     * @param profile
     * 
     * @return 
     */
    protected abstract Color getColor(Vertex vertex, Tunnel tunnel, ColorProfile profile);
    
}
