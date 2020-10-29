/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.renderer.selection;

import com.caversoft.core.math.geometry.Plane;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;

/**
 *
 * @author Michal Pavelka <author14@nmanalyst.invalid>
 */
public class HalfSpace extends Volume {
    private Plane plane;
    
    public HalfSpace() {
        this.plane = new Plane();
    }
    
    public HalfSpace(Plane plane) {
        this.plane = new Plane(plane);
    }

    @Override
    public void transform(Matrix4f matrix) {
        plane.transform(matrix);
    }

    @Override
    public boolean containsSphereInclusive(Vector3f center, float radius) {
        return plane.sphereIntersectionInclusive(center, radius);
    }

    @Override
    public boolean containsSphereExclusive(Vector3f center, float radius) {
        return plane.sphereIntersectionExclusive(center, radius);
    }
}
