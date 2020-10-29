package com.caversoft.loader.gui.options;

import com.caversoft.core.options.OptionSupport;

/**
 * Loader options that are accessible as global application settings.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public enum LoaderOptions {
    
    /**
     * Notify that some atoms were trimmer during loading of dynamics.
     */
    NOTIFY_MISSING_COORDINATES(true),
    /**
     * Asking whether to open multiple files as dynamics.
     */
    ASK_MULTIPLE_FILES(true),
    /**
     * Open multiple files as dynamics.
     */
    MULTIPLE_FILES_AS_DYNAMICS(false);
    
    private final OptionSupport os;

    private LoaderOptions(boolean defaultValue) {
        os = new OptionSupport(defaultValue);
    }
    
    public boolean getBooleanDefaultValue() {
        return os.booleanDefaultValue();
    }
    
}
