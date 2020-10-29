/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.controller.algorithm.planes;

import Jama.Matrix;
import com.caversoft.core.math.geometry.Plane;
import com.caversoft.core.math.geometry.utilities.VectorUtilities;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * Rewritten to Java.
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class BestFitPlane {

    // From http://missingbytes.blogspot.com/2012/06/fitting-plane-to-point-cloud.html
    private static float FindLargestEntry(final Matrix m) {
        float result = 0.0f;
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                float entry = (float) Math.abs(m.get(i, j));
                result = Math.max(entry, result);
            }
        }
        return result;
    }

    // From http://missingbytes.blogspot.com/2012/06/fitting-plane-to-point-cloud.html
    // note: This function will perform badly if the largest eigenvalue is complex 
    private static Vector3f FindEigenVectorAssociatedWithLargestEigenValue(final Matrix m) {
        //pre-condition
        float scale = FindLargestEntry(m);
        
        Matrix mc = m.times(1.0f / scale);        
        mc = mc.times(mc);
        mc = mc.times(mc);
        mc = mc.times(mc);
        Vector3f v = new Vector3f(1f, 1f, 1f);
        Vector3f lastV = v;
        for (int i = 0; i < 100; i++) {
            v = mult(mc, v);
            v.normalize();
            if (VectorUtilities.distance(v, lastV) < 1e-16f) {
                break;
            }
            lastV = v;
        }
        return v;
    }

    // From http://missingbytes.blogspot.com/2012/06/fitting-plane-to-point-cloud.html 
    public static Plane FindLLSQPlane(List<Vector3f> points) {
        int count = points.size();
        
        Vector3f sum = new Vector3f();
        for (int i = 0; i < count; i++) {
            sum.x += points.get(i).x;
            sum.y += points.get(i).y;
            sum.z += points.get(i).z;
        }
        Vector3f center = new Vector3f(sum.x / count, sum.y / count, sum.z / count);

        float sumXX = 0.0f, sumXY = 0.0f, sumXZ = 0.0f;
        float sumYY = 0.0f, sumYZ = 0.0f;
        float sumZZ = 0.0f;
        for (int i = 0; i < count; i++) {
            float diffX = points.get(i).x - center.getX();
            float diffY = points.get(i).y - center.getY();
            float diffZ = points.get(i).z - center.getZ();
            sumXX += diffX * diffX;
            sumXY += diffX * diffY;
            sumXZ += diffX * diffZ;
            sumYY += diffY * diffY;
            sumYZ += diffY * diffZ;
            sumZZ += diffZ * diffZ;
        }
        
        Matrix m = new Matrix(new double[][]{{sumXX, sumXY, sumXZ},
            {sumXY, sumYY, sumYZ},
            {sumXZ, sumYZ, sumZZ}});

        float det = (float) m.det();
        if (det == 0.0f) {
            return null;
        }

        Matrix mInverse = m.inverse();

        Vector3f normal = FindEigenVectorAssociatedWithLargestEigenValue(mInverse);

        return new Plane(center, normal);
    }
    
    private static Vector3f mult(Matrix m, Vector3f v) {
        Vector3f result = new Vector3f();
        
        result.x = (float)(m.get(0, 0) * v.x + m.get(0, 1) * v.y + m.get(0, 2) * v.z);
        result.y = (float)(m.get(1, 0) * v.x + m.get(1, 1) * v.y + m.get(1, 2) * v.z);
        result.z = (float)(m.get(2, 0) * v.x + m.get(2, 1) * v.y + m.get(2, 2) * v.z);
        
        return result;
    }
}
