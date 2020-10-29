package com.caversoft.core.options;

import com.caversoft.core.utilities.CodeUtils;

/**
 * Loader options that are accessible as global application settings.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class OptionSupport {
    
    private final Class<?> type;
    private final Object defaultValue;

    public OptionSupport(boolean defaultValue) {
        this(Boolean.class, defaultValue);
    }
    
    public OptionSupport(int defaultValue) {
        this(Integer.class, defaultValue);
    }
    
    public OptionSupport(float defaultValue) {
        this(Float.class, defaultValue);
    }
    
    public OptionSupport(String defaultValue) {
        this(String.class, defaultValue);
    }
    
    public OptionSupport(Class<?> type, Object defaultValue) {
        CodeUtils.requireNonNull(type, "type");
        CodeUtils.requireNonNull(defaultValue, "defaultValue");
        
        this.type = type;
        this.defaultValue = defaultValue;
    }

    public Class<?> getType() {
        return type;
    }

    public Object getDefaultValue() {
        return defaultValue;
    }
    
    public boolean booleanDefaultValue() {
        return checkType(Boolean.class);
    }
    
    public int intDefaultValue() {
        return checkType(Integer.class);
    }
    
    public float floatDefaultValue() {
        return checkType(Float.class);
    }
    
    public String stringDefaultValue() {
        return checkType(String.class);
    }
    
    private <T> T checkType(Class<T> type) {
        if (this.type.isAssignableFrom(type) == false) {
            throw new IllegalStateException("requested option type was " + type.getName()
                    + ", but is " + this.type.getName());
        }
        
        return type.cast(defaultValue);
    }
    
}
