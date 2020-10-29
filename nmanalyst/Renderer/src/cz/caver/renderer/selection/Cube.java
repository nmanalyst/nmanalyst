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
public class Cube extends Volume {

    private Plane[] planes;

    public Cube() {
        Vector3f p01 = new Vector3f(-0.5f, -0.5f, -0.5f);
        Vector3f p02 = new Vector3f(0.5f, 0.5f, 0.5f);
        Vector3f nRight = new Vector3f(1.0f, 0.0f, 0.0f);
        Vector3f nTop = new Vector3f(0.0f, 1.0f, 0.0f);
        Vector3f nFront = new Vector3f(0.0f, 0.0f, 1.0f);
        Vector3f nLeft = new Vector3f(-1.0f, 0.0f, 0.0f);
        Vector3f nBottom = new Vector3f(0.0f, -1.0f, 0.0f);
        Vector3f nBackward = new Vector3f(0.0f, 0.0f, -1.0f);
        planes = new Plane[6];
        planes[0] = new Plane(p01, nRight);
        planes[1] = new Plane(p01, nFront);
        planes[2] = new Plane(p01, nTop);
        planes[3] = new Plane(p02, nLeft);
        planes[4] = new Plane(p02, nBackward);
        planes[5] = new Plane(p02, nBottom);
    }

    public Cube(Plane[] planes) {
        if (planes.length == 6) {
            this.planes = new Plane[6];
            System.arraycopy(planes, 0, this.planes, 0, planes.length);
        } else {
            //throw IllegalArgumentException();
        }
    }

    public Cube(Cube cube) {
        this.planes = new Plane[6];
        System.arraycopy(cube.planes, 0, this.planes, 0, cube.planes.length);
    }

    @Override
    public void transform(Matrix4f matrix) {
        for (int i = 0; i < 6; ++i) {
            planes[i].transform(matrix);
        }
    }

    public Plane[] getPlanes() {
        return this.planes;
    }
    
    @Override
    public boolean containsSphereInclusive(Vector3f center, float radius) {
        for (Plane plane : planes) {
            if (plane.sphereIntersectionInclusive(center, radius) == false) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean containsSphereExclusive(Vector3f center, float radius) {
        for (Plane plane : planes) {
            if (plane.sphereIntersectionExclusive(center, radius) == false) {
                return false;
            }
        }
        return true;
    }
}
