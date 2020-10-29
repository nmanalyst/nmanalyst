package com.caversoft.tunnel.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringType;
import com.caversoft.tunnel.model.Tunnel;
import java.util.Random;

/**
 * Strategy for coloring tunnel spheres as well as tunnel surface using a
 * uniform color.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TunnelSimpleUniformColoringStrategy extends AbstractTunnelUniformColoringStrategy {

    private static final int COLOR_ID = 1;
    
    public static final String NAME = "Uniform color";
    
    public TunnelSimpleUniformColoringStrategy(ColorController controller, ColoringType coloringType, boolean isDefault) {
        super(controller, coloringType, NAME, isDefault);
    }

    @Override
    public Color getColor(int tunnelId, ColorProfile colorProfile) {
        Color color = getColors(colorProfile).get(COLOR_ID);
        if (color == null) {
            color = randomColor(tunnelId);
            setColor(COLOR_ID, color, colorProfile);
        }
        return color;
    }
    
    /**
     * {@inheritDoc}
     * <p>
     * <b>Note:</b> This method is overriden as the element ID, i.e., the
     * tunnel ID, differs from a color index within the color profile.
     */
    @Override
    public void setColor(int tunnelId, Color color, ColorProfile profile) {
        super.setColor(COLOR_ID, color, profile);
    }
    
    /**
     * Returns color for the {@code tunnel}. The color is generated based on
     * {@code tunnel}'s ID and set to the specified color {@code profile}.
     * 
     * @param tunnel tunnel
     * @param profile color profile
     * 
     * @return color for {@code tunnel} according to the specified color
     *   {@code profile}
     */
    @Override
    public Color getColor(Tunnel tunnel, ColorProfile profile) {
        return getColor(tunnel.getId(), profile);
    }
    
    /**
     * Generates a random color such that it corresponds to tunnel identity.
     * 
     * @param tunnelId
     * 
     * @return random color
     */
    private Color randomColor(int tunnelId) {
        Random r = new Random(tunnelId);
        return new Color(r.nextFloat(), r.nextFloat(), r.nextFloat());
    }
    
}
