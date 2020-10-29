package com.caversoft.tunnel.gui.options;

import com.caversoft.core.options.OptionSupport;

/**
 * Tunnel options that are accessible as global application settings.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public enum TunnelOptions {
    
    /**
     * Whether to restore tunnel settings on application start.
     */
    RESTORE_CONFIG_ON_START(true);
    
    private final OptionSupport os;

    private TunnelOptions(boolean defaultValue) {
        os = new OptionSupport(defaultValue);
    }
    
    public boolean getBooleanDefaultValue() {
        return os.booleanDefaultValue();
    }
    
}
