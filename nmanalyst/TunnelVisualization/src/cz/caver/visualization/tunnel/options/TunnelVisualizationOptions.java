package cz.caver.visualization.tunnel.options;

import com.caversoft.core.options.OptionSupport;

/**
 * Tunnel visualization options that are accessible as global application
 * settings.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public enum TunnelVisualizationOptions {
    
    /**
     * Whether to ask before recomputing Contours for different tunnel part.
     */
    ASK_BEFORE_RECOMPUTE_CONTOURS(true),
    /**
     * Tunnel spheres determining tunnel direction.
     */
    TUNNEL_DIRECTION_SPHERES(10);
    
    private final OptionSupport os;

    private TunnelVisualizationOptions(boolean defaultValue) {
        os = new OptionSupport(defaultValue);
    }
    
    private TunnelVisualizationOptions(int defaultValuue) {
        os = new OptionSupport(defaultValuue);
    }

    public boolean getBooleanDefaultValue() {
        return os.booleanDefaultValue();
    }
    
    public int getIntDefaultValue() {
        return os.intDefaultValue();
    }
    
}
