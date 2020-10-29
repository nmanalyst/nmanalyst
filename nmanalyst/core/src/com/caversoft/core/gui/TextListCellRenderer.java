package com.caversoft.core.gui;

import java.awt.Component;
import java.util.function.Function;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JList;

/**
 * Base class for text list cell renderers. Adapted from Open JDK 1.8.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class TextListCellRenderer<T> extends DefaultListCellRenderer {
    
    private final Function<T, String> textFn;
    
    public TextListCellRenderer(Function<T, String> textFn) {
        this.textFn = textFn;
    }

    @Override
    public Component getListCellRendererComponent(JList<?> list, Object value,
            int index, boolean isSelected, boolean cellHasFocus) {
        
        super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
        
        setOpaque(list.isEnabled() && (isOpaque() || isSelected));
        
        @SuppressWarnings("unchecked")
        T typedValue = (T) value;
        setText(textFn.apply(typedValue));
        
        return this;
    }
    
}
