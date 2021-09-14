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
