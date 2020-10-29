package com.caversoft.tunnel.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.tunnel.model.Tunnel;
import java.util.HashMap;
import java.util.Map;

/**
 * Colors tunnels according to their rank.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TunnelRankColoringStrategy extends AbstractTunnelUniformColoringStrategy {
    
    private static final int HIGHEST_COLOR_ID = 1;
    private static final int LOWEST_COLOR_ID = 2;
    private static final int UNKNOWN_COLOR_ID = 3;
    
    private static final Map<Integer, String> ELEMENTS;
    
    static {
        ELEMENTS = new HashMap<Integer, String>() {
            {
                put(HIGHEST_COLOR_ID, "Highest");
                put(LOWEST_COLOR_ID, "Lowest");
                put(UNKNOWN_COLOR_ID, "N/A");
            }
        };
    }
    
    public TunnelRankColoringStrategy(ColorController controller, ColoringType coloringType, boolean isDefault) {
        super(controller, coloringType, "Rank", isDefault);
    }

    @Override
    public Color getColor(Tunnel tunnel, ColorProfile colorProfile) {
        Color highest = colorProfile.getColor(HIGHEST_COLOR_ID);
        Color lowest = colorProfile.getColor(LOWEST_COLOR_ID);
        
        int tunnelCount = tunnel.getTunnelResult().getTunnelCount();
        int priority = tunnel.getPriority();
        if (priority == 0) {
            return colorProfile.getColor(UNKNOWN_COLOR_ID);
        }
        
        float ratio = (priority - 1) / (float) (tunnelCount - 1);
        return Color.interpolate(highest, lowest, ratio);
    }

    /**
     * Sets the labels for the two border colors.
     * 
     * @param colorable
     * 
     * @return 
     */
    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        return ELEMENTS;
    }
    
}
