package com.caversoft.tunnel.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.strategy.SurfaceColoringStrategy;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.tunnel.model.Tunnel;
import java.util.List;

/**
 * TODO JavaDoc
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface TunnelSurfaceColoringStrategy extends SurfaceColoringStrategy<Tunnel> {
    
    /**
     * TODO JavaDoc
     * 
     * @param vertex
     * @param tunnel
     * @param profile
     * 
     * @return 
     */
    @Override
    List<Color> getColors(List<Vertex> vertex, Tunnel tunnel, ColorProfile profile);
    
}
