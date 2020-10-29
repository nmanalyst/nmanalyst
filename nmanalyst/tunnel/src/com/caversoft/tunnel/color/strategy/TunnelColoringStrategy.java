package com.caversoft.tunnel.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.strategy.ElementColoringStrategy;
import com.caversoft.tunnel.model.Tunnel;
import javax.vecmath.Vector4f;

/**
 * Interface defining strategy for coloring tunnel spheres or centerlines.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface TunnelColoringStrategy extends ElementColoringStrategy<Vector4f, Tunnel> {

    /**
     * TODO JavaDoc
     * 
     * @param sphere
     * @param tunnel
     * @param profile
     * 
     * @return tunnel sphere color
     */
    @Override
    Color getColor(Vector4f sphere, Tunnel tunnel, ColorProfile profile);
    
}
