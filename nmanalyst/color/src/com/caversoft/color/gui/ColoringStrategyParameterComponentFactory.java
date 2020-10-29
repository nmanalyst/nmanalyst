package com.caversoft.color.gui;

import com.caversoft.color.strategy.ColoringStrategyParameter;

/**
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@FunctionalInterface
public interface ColoringStrategyParameterComponentFactory {
    
    ColoringStrategyParameterComponent<?> newComponent(ColoringStrategyParameter<?> parameter);
    
}
