package com.caversoft.color.gui;

import com.caversoft.color.strategy.ColoringStrategyParameter;
import java.awt.Component;

/**
 * Base class defining mandatory methods of coloring strategy parameter
 * components.
 * 
 * @param <T> coloring strategy parameter type
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public abstract class ColoringStrategyParameterComponent<T> {
    
    protected Component component;
    protected ColoringStrategyParameter<? extends T> parameter;

    public ColoringStrategyParameterComponent(Component component, ColoringStrategyParameter<? extends T> parameter) {
        this.component = component;
        this.parameter = parameter;
    }
    
    /**
     * Gets Swing GUI component.
     * 
     * @return 
     */
    public Component getComponent() {
        return component;
    }

    /**
     * Gets associated coloring strategy parameter.
     * 
     * @return 
     */
    public ColoringStrategyParameter<? extends T> getParameter() {
        return parameter;
    }
    
    /**
     * Gets value of the component.
     * 
     * @return 
     */
    public abstract T getValue();
    
    /**
     * Sets value of the component.
     * 
     * @param value 
     */
    public abstract void setValue(Object value);
    
}
