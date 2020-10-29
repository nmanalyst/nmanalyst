package com.caversoft.tunnel.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.tunnel.model.Tunnel;

/**
 * Strategy for coloring tunnel spheres as well as tunnel surface using a
 * uniform color.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface TunnelUniformColoringStrategy extends TunnelColoringStrategy, TunnelSurfaceColoringStrategy {
    
    /**
     * This method is provided as an interface for specific uniform coloring
     * strategies so that the implementations do not need to consider tunnel
     * spheres nor tunnel surface vertices.
     * 
     * @param tunnel tunnel
     * @param profile color profile
     * 
     * @return color for {@code tunnel} according to the specified color
     *   {@code profile}
     */
    public abstract Color getColor(Tunnel tunnel, ColorProfile profile);
    
}
