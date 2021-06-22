package com.caversoft.tunnel.color;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringGroup;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.tunnel.color.strategy.TunnelColoringStrategy;
import com.caversoft.tunnel.color.strategy.TunnelSurfaceColoringStrategy;
import com.caversoft.tunnel.model.Tunnel;
import java.util.List;
import javax.vecmath.Vector4f;

/**
 * This class is a facade for tunnel color profiles.
 * 
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TunnelColorProfile extends ColorProfile {

    public TunnelColorProfile(ColorController colorController, ColoringGroup group) {
        super(colorController, group);
    }
    
    public TunnelColorProfile(ColorController colorController, ColoringGroup group, boolean useDefaultStrategies) {
        super(colorController, group, useDefaultStrategies);
    }

    /**
     * Gets color for given sphere obtained by active coloring strategy.
     * TODO comment on facade method
     *
     * @param sphere tunnel sphere
     * @param tunnel tunnel
     * 
     * @return color for given sphere
     * 
     * @throws UnsupportedOperationException when the underlying active strategy
     *   does not support coloring of tunnel spheres
     */
    public Color getColor(Vector4f sphere, Tunnel tunnel) {
        if (coloringStrategy instanceof TunnelColoringStrategy) {
            return ((TunnelColoringStrategy) coloringStrategy).getColor(sphere, tunnel, this);
        } else {
            throw new UnsupportedOperationException(
                    "coloring strategy " + coloringStrategy + " does not support coloring of spheres");
        }
    }

    /**
     * Gets color for given vertex obtained by active coloring strategy.
     * TODO comment on facade method
     *
     * @param vertices surface verices
     * @param tunnel tunnel
     * 
     * @return color for given vertex
     * 
     * @throws UnsupportedOperationException when the underlying active strategy
     *   does not support coloring of tunnel surfaces
     */
    public List<Color> getColors(List<Vertex> vertices, Tunnel tunnel) {
        if (coloringStrategy instanceof TunnelSurfaceColoringStrategy) {
            return ((TunnelSurfaceColoringStrategy) coloringStrategy).getColors(vertices, tunnel, this);
        } else {
            throw new UnsupportedOperationException(
                    "coloring strategy " + coloringStrategy + " does not support coloring of surfaces");
        }
    }
    
}
