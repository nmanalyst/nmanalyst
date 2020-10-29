package cz.caver.controller.algorithm.surface;

import java.util.HashMap;
import java.util.Map;

/**
 * Class providing spherical or toroidal plates according to the resolution of the surface.
 */
//resi poskytovani platu podle rozliseni
public class ResolutionHandler {

    private float resolution;
    private int minSegments;
    private Map<Integer, SphericalPatch> patchMap;

    public ResolutionHandler(float resolution, int minSegments) {
        if (minSegments < 1) {
            minSegments = 1;
        }
        this.resolution = resolution;
        this.minSegments = minSegments;
        patchMap = new HashMap<Integer, SphericalPatch>();
    }

    public SphericalPatch getSphericalPatch(float radius) {
        //Integer segments = (int)(0.707*2*radius/resolution);
        Integer segments = (int) (3.1415f * 0.5 * radius / resolution + 0.5f);
        if (segments < minSegments) {
            segments = minSegments;
        }
        SphericalPatch result = patchMap.get(segments);
        if (result == null) {
            result = new SphericalPatch(segments, resolution);
            patchMap.put(segments, result);
        }
        return result;
    }

    public float getResolution() {
        return resolution;
    }
}
