package com.caversoft.color.settings;

import com.caversoft.core.options.OptionSupport;

/**
 * Color settings that are accessible as global application settings.
 * 
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondrej Strnad</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public enum ColorSettings {
    
    /**
     * Asking whether to save a changed schema.
     */
    ASK_IF_SAVE_SCHEME(true),
    /**
     * Coloring of carbons for structures.
     */
    COLOR_CARBONS(true);
    
    private final OptionSupport os;

    private ColorSettings(boolean defaultValue) {
        os = new OptionSupport(defaultValue);
    }
    
    public boolean getBooleanDefaultValue() {
        return os.booleanDefaultValue();
    }
    
}
