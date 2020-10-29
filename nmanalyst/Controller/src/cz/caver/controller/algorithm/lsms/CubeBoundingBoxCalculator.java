/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.controller.algorithm.lsms;

import java.util.List;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * Class for generating bounding boxes from general list of spheres (not
 * necessarily list of all atoms in structure, as in StructureBoundingBox), that
 * are allways of cube shape (so all of its sides are equal).
 *
 * Margins or scale can be added as well.
 */
public class CubeBoundingBoxCalculator {

    private Vector3f minXYZ;
    private Vector3f maxXYZ;

    /**
     * Generates the bounding box
     *
     * @param spheres List of spheres (x,y,z,r);
     * @param margins Margins to be added to the edges of the BB (default = 0)
     * @param scale Scaling of the BB (after adding margins) (default = 1)
     */
    public CubeBoundingBoxCalculator(List<Vector4f> spheres, float margins, float scale) {
        calculate(spheres, margins, scale);
    }

    public CubeBoundingBoxCalculator(List<Vector4f> spheres, float margins) {
        calculate(spheres, margins, 1);
    }

    public CubeBoundingBoxCalculator(List<Vector4f> spheres) {
        calculate(spheres, 0, 1);
    }

    private void calculate(List<Vector4f> spheres, float margins, float scale) {
        Vector4f sp = spheres.get(0);
        minXYZ = new Vector3f(sp.x - sp.w, sp.y - sp.w, sp.z - sp.w);
        maxXYZ = new Vector3f(sp.x + sp.w, sp.y + sp.w, sp.z + sp.w);
        for (int i = 1; i < spheres.size(); i++) {
            sp = spheres.get(i);
            if (sp.x - sp.w < minXYZ.x) {
                minXYZ.x = sp.x - sp.w;
            }
            if (sp.y - sp.w < minXYZ.y) {
                minXYZ.y = sp.y - sp.w;
            }
            if (sp.z - sp.w < minXYZ.z) {
                minXYZ.z = sp.z - sp.w;
            }
            if (sp.x + sp.w > maxXYZ.x) {
                maxXYZ.x = sp.x + sp.w;
            }
            if (sp.y + sp.w > maxXYZ.y) {
                maxXYZ.y = sp.y + sp.w;
            }
            if (sp.z + sp.w > maxXYZ.z) {
                maxXYZ.z = sp.z + sp.w;
            }
        }
        Vector3f dim = new Vector3f();
        dim.sub(maxXYZ, minXYZ);
        float maxDim = dim.x;
        if (dim.y > maxDim) {
            maxDim = dim.y;
        }
        if (dim.z > maxDim) {
            maxDim = dim.z;
        }
        maxDim += margins * 2;
        maxDim *= scale;

        dim.negate();
        dim.x += maxDim;
        dim.y += maxDim;
        dim.z += maxDim;
        dim.scale(0.5f);
        minXYZ.sub(dim);
        maxXYZ.add(dim);
    }

    public Vector3f getMaxXYZ() {
        return maxXYZ;
    }

    public Vector3f getMinXYZ() {
        return minXYZ;
    }
}
