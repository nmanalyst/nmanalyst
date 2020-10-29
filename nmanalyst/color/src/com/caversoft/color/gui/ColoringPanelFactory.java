package com.caversoft.color.gui;

import com.caversoft.color.ColorController;

/**
 * The factory enables to defer the instantiation of a coloring panel until the
 * GUI is ready. Namely, the factory allows to customize the GTK LaF before UI
 * components are instantiated.
 * 
 * @author Adam Jurčík
 */
@FunctionalInterface
public interface ColoringPanelFactory {
    
    ColoringPanel newColoringPanel(ColorController colorController);
    
}
