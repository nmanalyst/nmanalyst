package com.caversoft.console.variables;

import com.caversoft.console.variables.exceptions.MultipleVariablesFoundException;
import com.caversoft.console.variables.exceptions.VariableNotFoundException;
import com.caversoft.console.variables.exceptions.WrongValueException;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.lang.reflect.InvocationTargetException;
import org.apache.commons.beanutils.PropertyUtils;
import org.apache.commons.lang3.reflect.MethodUtils;
import org.openide.util.Lookup;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public abstract class BoundVariable<T> extends AbstractVariable<T> {

    protected Object bean;
    protected String property;
    
    public BoundVariable(String name, Class<T> type, Object bean, String property) {
        this(name, type, "", "", bean, property);
    }

    public BoundVariable(String name, Class<T> type, String description, Object bean, String property) {
        this(name, type, description, "", bean, property);
    }

    public BoundVariable(String name, Class<T> type, String description, String hint, Object bean, String property) {
        super(name, type, description, hint);
        this.bean = bean;
        this.property = property;
        // add event listener
        addPropertyChangeListener(bean, property, new Listener());
        // init value
        value = getPropertyValue();
    }

    private T getPropertyValue() {
        try {
            return type.cast(PropertyUtils.getProperty(bean, property));
        } catch (IllegalAccessException | InvocationTargetException | NoSuchMethodException ex) {
            // should not happen
            return null;
        }
    }
    
    @Override
    public void setValue(T value) {
        super.setValue(value);
        // set property value
        try {
            PropertyUtils.setProperty(bean, property, value);
        } catch (IllegalAccessException | InvocationTargetException | NoSuchMethodException ex) {
            // should not happen
        }
    }

    @Override
    public void parseValue(String value) throws WrongValueException {
        setValue(parseValueImpl(value));
    }
    
    protected abstract T parseValueImpl(String value) throws WrongValueException;
    
    /**
     * Adds a property change listener to the specified source. This looks for
     * the "addPropertyChangeListener" method.
     * Adapted from {@code org.apache.commons.lang3.event.EventUtils.addEventListener}.
     * 
     * @param eventSource   the event source
     * @param propertyName  the name of the property
     * @param listener      the listener
     *
     * @throws IllegalArgumentException if the object doesn't support the listener type
     */
    public static void addPropertyChangeListener(final Object eventSource, final String propertyName,
            final PropertyChangeListener listener) {
        try {
            MethodUtils.invokeMethod(eventSource, "addPropertyChangeListener", propertyName, listener);
        } catch (final NoSuchMethodException e) {
            throw new IllegalArgumentException("Class " + eventSource.getClass().getName()
                    + " does not have a public addPropertyChangeListener"
                    + " method which takes a parameters of types PropertyChangeListener, String.");
        } catch (final IllegalAccessException e) {
            throw new IllegalArgumentException("Class " + eventSource.getClass().getName()
                    + " does not have an accessible addPropertyChangeListener"
                    + " method which takes a parameters of types PropertyChangeListener, String.");
        } catch (final InvocationTargetException e) {
            throw new RuntimeException("Unable to add listener.", e.getCause());
        }
    }
    
    private class Listener implements PropertyChangeListener {

        VariablesEngine ve = Lookup.getDefault().lookup(VariablesEngine.class);
        
        @Override
        public void propertyChange(PropertyChangeEvent evt) {
            try {
                ve.setVariableValue(name, evt.getNewValue());
            } catch (VariableNotFoundException | MultipleVariablesFoundException | WrongValueException ex) {
                // never happens
            }
        }
        
    }
    
}
