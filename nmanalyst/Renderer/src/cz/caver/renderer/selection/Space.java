/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.renderer.selection;

import com.caversoft.core.math.geometry.Plane;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;

/**
 *
 * @author Michal Pavelka <author14@nmanalyst.invalid>
 */
public class Space extends Volume {

    private List<Plane> planes;

    public Space() {
        this.planes = new ArrayList<>();
    }

    public void addPlane(Plane plane) {
        this.planes.add(plane);
    }
    
    public void addPlanes(List<Plane> planes) {
        for(Plane plane : planes) {
            addPlane(plane);
        }
    }

    public void removePlane(Plane plane) {
        if (this.planes.contains(plane)) {
            this.planes.remove(plane);
        }
    }

    @Override
    public void transform(Matrix4f matrix) {
        for (Plane plane : planes) {
            plane.transform(matrix);
        }
    }

    @Override
    public boolean containsSphereInclusive(Vector3f center, float radius) {
        for (Plane plane : planes) {
            if (!plane.sphereIntersectionInclusive(center, radius)) {
                return false;
            }
        }

        return true;
    }

    @Override
    public boolean containsSphereExclusive(Vector3f center, float radius) {
        for (Plane plane : planes) {
            if (!plane.sphereIntersectionExclusive(center, radius)) {
                return false;
            }
        }

        return true;
    }
}
