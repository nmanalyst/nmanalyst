package cz.caver.controller.algorithm.surface;

import java.util.LinkedList;

/**
 * Class representing the plate of the surface.
 */
//plat povrchu
public class SurfacePatch {

    public float[] verts, normals;
    public int[] indices;

    public SurfacePatch(LinkedList<Float> v, LinkedList<Float> n,
            LinkedList<Integer> ind) {
        verts = new float[v.size()];
        int i = 0;
        for (Float f : v) {
            verts[i] = f.floatValue();
            i++;
        }

        normals = new float[n.size()];
        i = 0;
        for (Float f : n) {
            normals[i] = f.floatValue();
            i++;
        }

        indices = new int[ind.size()];
        i = 0;
        for (Integer in : ind) {
            indices[i] = in.intValue();
            i++;
        }
    }
}
