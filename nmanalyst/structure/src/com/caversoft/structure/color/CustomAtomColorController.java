/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package com.caversoft.structure.color;

import com.caversoft.structure.primary.Atom;
import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
import org.openide.util.lookup.ServiceProvider;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
@ServiceProvider(service = CustomAtomColorController.class)
public class CustomAtomColorController {
    
    private Map<Atom, float[]> customColors = new HashMap<>();
    private float[] nonDefinedColor = null;
    private boolean useCustomAtomColors = false;

    public CustomAtomColorController() {
        this.nonDefinedColor = colorToFloats(Color.white);
    }
    
    public boolean useCustomAtomColors() {
        return this.useCustomAtomColors;
    }
    
    public Map<Atom, float[]> getCustomColors() {
        return customColors;
    }

    public float[] getNonDefinedColor() {
        return nonDefinedColor;
    }

    public void setNonDefinedColor(Color nonDefinedColor) {
        this.nonDefinedColor = colorToFloats(nonDefinedColor);
    }
    
    public boolean isCustomColorDefined(Atom atom) {
        return this.customColors.containsKey(atom);
    }
    
    public float[] getColor(Atom atom) {
        if(customColors.containsKey(atom))
            return customColors.get(atom);
        else
            return this.nonDefinedColor;
    }
    
    private float[] colorToFloats(Color clr) {
        float[] color = new float[3];
        
        color[0] = (float)clr.getRed() / 255;
        color[1] = (float)clr.getGreen()/ 255;
        color[2] = (float)clr.getBlue() / 255;
        
        return color;
    }
}
