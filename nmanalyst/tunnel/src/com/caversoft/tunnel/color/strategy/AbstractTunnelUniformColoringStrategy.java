package com.caversoft.tunnel.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringType;
import com.caversoft.color.strategy.BasicSurfaceColoringStrategy;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.caversoft.tunnel.model.Tunnel;
import java.util.Collections;
import java.util.List;
import javax.vecmath.Vector4f;

/**
 * Common super class of tunnel uniform coloring strategies.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public abstract class AbstractTunnelUniformColoringStrategy extends BasicSurfaceColoringStrategy<Tunnel>
        implements TunnelUniformColoringStrategy {
    
    protected AbstractTunnelUniformColoringStrategy(ColorController controller, ColoringType coloringType, String name, boolean isDefault) {
        super(controller, TunnelColoringGroup.ALL_COLORING_GROUPS, coloringType, name, isDefault);
    }
    
    @Override
    public Color getColor(Vector4f sphere, Tunnel tunnel, ColorProfile colorProfile) {
        return getColor(tunnel, colorProfile);
    }

    @Override
    public List<Color> getColors(List<Vertex> vertex, Tunnel tunnel, ColorProfile colorProfile) {
        Color color = getColor(tunnel, colorProfile);
        return Collections.nCopies(vertex.size(), color);
    }
    
    @Override
    public abstract Color getColor(Tunnel tunnel, ColorProfile profile);
    
}
