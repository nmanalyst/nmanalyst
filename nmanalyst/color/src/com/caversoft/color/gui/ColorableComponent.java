package com.caversoft.color.gui;

import com.caversoft.color.Color;

/**
 * Component, which ability to be assigned and represented by a color.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public interface ColorableComponent {

    /**
     * Applies color change to the component in a deliberate way.
     *
     * @param color
     */
    void applyColor(Color color);
}
