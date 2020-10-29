package cz.caver.renderer.util;

import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class LinesHelper {

    /**
     * Creates dashed lines.
     * @param p1
     * @param p2
     * @param linesCount
     * @return 
     */
    public static List<Vector3f> getDashLine(Vector3f p1, Vector3f p2, int linesCount) {
        linesCount = Math.max(5, linesCount);
        
        float dx = (p1.x - p2.x) / linesCount;
        float dy = (p1.y - p2.y) / linesCount;
        float dz = (p1.z - p2.z) / linesCount;

        List<Vector3f> points = new ArrayList<>();
        for (int i = 0; i < linesCount - 1; i++) {
            if (i % 2 == 0) {
                points.add(new Vector3f((i + 1) * dx + p2.x, (i + 1) * dy + p2.y, (i + 1) * dz + p2.z));
                points.add(new Vector3f(i * dx + p2.x, i * dy + p2.y, i * dz + p2.z));
            }
        }

        return points;
    }
}
