package com.caversoft.structure.boundingbox;

import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * Creates the bounding box of given atoms. The bounding box is defined by two
 * vertices - minimum and maximum values in each axis. These values are given
 * from atoms of the structure.
 */
public class StructureBoundingBox {

    /**
     * Vector of minimal values in all axes.
     */
    private Vector3f minXYZ = null;
    /**
     * Vector of maximal values in all axes.
     */
    private Vector3f maxXYZ = null;
    /**
     * Radius of the bounding sphere created from the bounding box
     */
    private float radius;
    private Vector3f dimensions = null;

    /**
     * Creates the bounding box of given list of atoms.
     *
     * @param atoms list of given atoms
     */
    public StructureBoundingBox(List<Atom> atoms) {
        if (!atoms.isEmpty()) {
            Vector3f pos = atoms.get(0).getPosition();
            float r = Chemistry.getElementVDWRadius(atoms.get(0));
            minXYZ = new Vector3f(pos.x - r, pos.y - r, pos.z - r);
            maxXYZ = new Vector3f(pos.x + r, pos.y + r, pos.z + r);
            for (int i = 0; i < atoms.size(); i++) {
                pos = atoms.get(i).getPosition();

                if (pos == null) {
                    continue;
                }

                r = Chemistry.getElementVDWRadius(atoms.get(i));
                if (pos.x - r < minXYZ.x) {
                    minXYZ.x = pos.x - r;
                }
                if (pos.y - r < minXYZ.y) {
                    minXYZ.y = pos.y - r;
                }
                if (pos.z - r < minXYZ.z) {
                    minXYZ.z = pos.z - r;
                }
                if (pos.x + r > maxXYZ.x) {
                    maxXYZ.x = pos.x + r;
                }
                if (pos.y + r > maxXYZ.y) {
                    maxXYZ.y = pos.y + r;
                }
                if (pos.z + r > maxXYZ.z) {
                    maxXYZ.z = pos.z + r;
                }
            }
        } else {
            minXYZ = new Vector3f(0.0f, 0.0f, 0.0f);
            maxXYZ = new Vector3f(0.0f, 0.0f, 0.0f);
        }

        dimensions = new Vector3f();
        dimensions.sub(maxXYZ, minXYZ);
        radius = .5f * dimensions.length();
    }

    /**
     * Returns the vector of maximal values.
     *
     * @return vector
     */
    public Vector3f getMaxXYZ() {
        return maxXYZ;
    }

    /**
     * Returns the vector of minimal values.
     *
     * @return vector
     */
    public Vector3f getMinXYZ() {
        return minXYZ;
    }

    /**
     * Returns the center point of the bounding box.
     *
     * @return center of bounding box
     */
    public Vector3f getCenter() {
        return new Vector3f((minXYZ.x + maxXYZ.x) * 0.5f,
                (minXYZ.y + maxXYZ.y) * 0.5f,
                (minXYZ.z + maxXYZ.z) * 0.5f);
    }

//    /**
//     * Returns the matrix for translation to the center. Not working properly!!!
//     * Repare before usage.
//     * @return m matrix of translation
//     */
//    public Matrix4f getCenteringTranslation() {
//        Matrix4f m = new Matrix4f();
//        Vector3f trans = getCenter();
//        trans.negate();
//        m.setIdentity();
//        m.setTranslation(trans);
//        return m;
//    }
    /**
     * Returns the radius of the bounding sphere created from the bounding box.
     *
     * @return radius
     */
    public float getRadius() {
        return radius;
    }

    public Vector3f getDimansions() {
        return dimensions;
    }

    public float getMaxDimension() {
        if (dimensions.x > dimensions.y) {
            if (dimensions.x > dimensions.z) {
                return dimensions.x;
            } else {
                return dimensions.z;
            }
        } else {
            if (dimensions.y > dimensions.z) {
                return dimensions.y;
            } else {
                return dimensions.z;
            }
        }
    }
}
