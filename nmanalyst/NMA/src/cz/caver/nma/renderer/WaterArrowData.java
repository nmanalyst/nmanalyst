/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.renderer;

import com.caversoft.color.Color;
import javax.vecmath.Vector3f;

/**
 *
 * @author tomas
 */
public class WaterArrowData {
    
    private final Vector3f position;
    private final Color color;
    
    public WaterArrowData(Vector3f position, Color color) {
        this.position = position;
        this.color = color;       
    }
    
    public Vector3f getPosition() {
        return position;
    }
    
    public Color getColor() {
        return color;
    }
}
