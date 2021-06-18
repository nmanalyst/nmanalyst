package com.caversoft.tunnel.color.strategy;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.core.math.geometry.Vertex;
import com.caversoft.tunnel.model.Tunnel;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import javax.vecmath.Vector4f;

/**
 * Strategy for tunnel sphere coloring
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelBottleneckColoringStrategy extends AbstractTunnelColoringStrategy {

    private static final int BOTTLENECK_COLOR_ID = 1;
    private static final int MAXIMUM_COLOR_ID = 2;
    
    private static final Map<Integer, String> ELEMENTS;
    
    static {
        ELEMENTS = Collections.unmodifiableMap(new HashMap<Integer, String>() {
            {
                put(BOTTLENECK_COLOR_ID, "Bottleneck");
                put(MAXIMUM_COLOR_ID, "Maximum");
            }
        });
    }
    
    public TunnelBottleneckColoringStrategy(ColorController controller, ColoringType coloringType, boolean isDefault) {
        super(controller, coloringType, "Bottleneck", isDefault);
    }

    @Override
    public Color getColor(Vector4f sphere, Tunnel tunnel, ColorProfile colorProfile) {
        int keyframe = tunnel.getStructure().getCurrentKeyframe();
        
        float min = Float.MAX_VALUE;
        float max = Float.MIN_VALUE;
        for (Vector4f s : tunnel.getTunnelSnapshotById(keyframe).getSpheres()){
            if (min > s.w) min = s.w;
            if (max < s.w) max = s.w;
        }
        
        return getColor(sphere, min, max, colorProfile);
    }
    
    @Override
    public Color getColor(Vertex vertex, Tunnel tunnel, ColorProfile colorProfile) {
        int keyframe = tunnel.getStructure().getCurrentKeyframe();
        
        float min = Float.MAX_VALUE;
        float max = Float.MIN_VALUE;
        float minDistSq = Float.MAX_VALUE;
        Vector4f sphere = null;
        for (Vector4f s : tunnel.getTunnelSnapshotById(keyframe).getSpheres()){
            float dSq = (float) Math.pow((s.x - vertex.x), 2) + (float) Math.pow((s.y - vertex.y), 2) + (float) Math.pow((s.z - vertex.z), 2);
            if (dSq < minDistSq){
                sphere = s;
                minDistSq = dSq;
            }
            if (min > s.w) min = s.w;
            if (max < s.w) max = s.w;
        }
        if (sphere == null){
            return Color.DEFAULT_COLOR;
        }
        
        return getColor(sphere, min, max, colorProfile);
    }
    
    private Color getColor(Vector4f sphere, float min, float max, ColorProfile colorProfile) {
        // get minimum color
        Color c0 = getColor(BOTTLENECK_COLOR_ID, colorProfile);
        Color c1 = getColor(MAXIMUM_COLOR_ID, colorProfile);
        // interpolate
        float t = (sphere.w - min) / (max - min);
        
        return Color.interpolate(c0, c1, t);
    }
    
    /**
     * Sets the labels for the three border colors.
     */
    @Override
    public Map<Integer, String> getPresentElements(Colorable colorable) {
        return ELEMENTS;
    }

}
