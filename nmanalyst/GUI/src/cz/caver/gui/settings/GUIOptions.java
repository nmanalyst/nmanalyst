package cz.caver.gui.settings;

import com.caversoft.core.options.OptionSupport;

/**
 * GUI options that are accessible as global application settings.
 * 
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondrej Strnad</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public enum GUIOptions {
    
    /**
     * Asking whether to remove an item.
     */
    ASK_REMOVE(true);
    
    private final OptionSupport os;
    
    private GUIOptions(boolean defaultValue) {
        os = new OptionSupport(defaultValue);
    }
    
    public boolean getBooleanDefaultValue() {
        return os.booleanDefaultValue();
    }
    
}
