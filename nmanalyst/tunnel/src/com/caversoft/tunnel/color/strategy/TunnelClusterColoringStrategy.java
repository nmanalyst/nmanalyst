package com.caversoft.tunnel.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColorScheme;
import com.caversoft.color.ColorSchemeManager;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.util.TunnelUtils;
import java.util.Collections;
import java.util.Map;
import java.util.Random;
import org.openide.util.Lookup;

/**
 * Colors tunnels according to colors used in CAVER PyMOL plugin.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TunnelClusterColoringStrategy extends AbstractTunnelUniformColoringStrategy {
    
    private Random random = new Random();
    
    public TunnelClusterColoringStrategy(ColorController controller, ColoringType coloringType, boolean isDefault) {
        super(controller, coloringType, "Cluster", isDefault);
    }

    @Override
    public Color getColor(int clusterId, ColorProfile profile) {
        Color color = getColors(profile).get(clusterId);
        
        if (color == null) {
            // index > 1006, there are 1006 different colors in default color scheme lets pick one
            color = super.getColor(random.nextInt(1006) + 1, profile);
            setColor(clusterId, color, profile);
            // update default color scheme with new color
            ColorSchemeManager csm = Lookup.getDefault().lookup(ColorSchemeManager.class);
            ColorScheme cs = csm.getColorScheme(this, ColorScheme.DEFAULT_NAME);
            cs.setColor(clusterId, color);
        }
        
        return color;
    }    
    
    @Override
    public Color getColor(Tunnel tunnel, ColorProfile profile) {
        int clusterId = TunnelUtils.clusterId(tunnel);
        return getColor(clusterId, profile);
    }

    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        Tunnel tunnel = (Tunnel) colorable;
        int clusterId = TunnelUtils.clusterId(tunnel);
        
        return Collections.singletonMap(clusterId, String.format("(Cluster %03d)", clusterId));
    }
    
}
