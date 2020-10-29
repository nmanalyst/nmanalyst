package com.caversoft.core.beans;

/**
 * Extends the {@link java.beans.PropertyChangeSupport} class by providing other
 * convenient {@code firePropertyChange} methods.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class PropertyChangeSupport extends java.beans.PropertyChangeSupport {

    public PropertyChangeSupport(Object sourceBean) {
        super(sourceBean);
    }
    
    public void firePropertyChange(String propertyName, float oldValue, float newValue) {
        if (Float.floatToIntBits(oldValue) == Float.floatToIntBits(newValue)) {
            return;
        }
        firePropertyChange(propertyName, Float.valueOf(oldValue), Float.valueOf(newValue));
    }
    
    public void firePropertyChange(String propertyName, double oldValue, double newValue) {
        if (Double.doubleToLongBits(oldValue) == Double.doubleToLongBits(newValue)) {
            return;
        }
        firePropertyChange(propertyName, Double.valueOf(oldValue), Double.valueOf(newValue));
    }
    
    public void firePropertyChange(Enum<?> property, int oldValue, int newValue) {
        firePropertyChange(property.name(), oldValue, newValue);
    }
    
    public void firePropertyChange(Enum<?> property, double oldValue, double newValue) {
        firePropertyChange(property.name(), oldValue, newValue);
    }
    
    public void firePropertyChange(Enum<?> property, Object oldValue, Object newValue) {
        firePropertyChange(property.name(), oldValue, newValue);
    }
    
}
