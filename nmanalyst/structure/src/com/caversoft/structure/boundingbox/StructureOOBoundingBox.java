package com.caversoft.structure.boundingbox;

import com.caversoft.core.math.Quaternion;
import com.caversoft.structure.primary.Atom;
import java.util.List;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;

/**
 * Creates the object-oriented bounding box of given atoms. The bounding box is
 * defined by two vertices - minimum and maximum values in each axis. These
 * values are given from atoms of the structure.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class StructureOOBoundingBox {

    private class OOBBHelper {
        public float[] sides = new float[3];
        public Vector3f center;
        public Matrix4f matrix;
    }
    
    private final float DEGTORAD = (float) ((2.0f * Math.PI) / 360.0f);
    private OOBBHelper oobbResult = null;

    /**
     * Creates the bounding box of given list of atoms.
     *
     * @param atoms list of given atoms
     */
    public StructureOOBoundingBox(List<Atom> atoms) {
        Vector3f center = new StructureBoundingBox(atoms).getCenter();

        float ax = 0;
        float ay = 0;
        float az = 0;

        float sweep = 45; // 180 degree sweep on all three axes.
        float steps = 7; // 7 steps on each axis

        float bestVolume = 1e9f;
        float[] angle = new float[3];
        OOBBHelper obbResult = new OOBBHelper();

        while (sweep >= 1) {
            boolean found = false;

            float stepsize = sweep / steps;

            for (float x = ax - sweep; x <= ax + sweep; x += stepsize) {
                for (float y = ay - sweep; y <= ay + sweep; y += stepsize) {
                    for (float z = az - sweep; z <= az + sweep; z += stepsize) {
                        //float pmatrix[16];
                        Matrix4f pmatrix = EulerMatrix(x * DEGTORAD, y * DEGTORAD, z * DEGTORAD);

                        //pmatrix.set(3, 0 /*[3*4+0]*/, center.x);
                        pmatrix.m30 = center.x;
                        //pmatrix.set(3, 1 /*[3*4+1]*/, center.y);
                        pmatrix.m31 = center.y;
                        //pmatrix.set(3, 2 /*[3*4+2]*/, center.z);
                        pmatrix.m32 = center.z;

                        OOBBHelper obbTmp = computeOBB(atoms, pmatrix);

                        float volume = obbTmp.sides[0] * obbTmp.sides[1] * obbTmp.sides[2]; // the volume of the cube

                        if (volume < bestVolume) {
                            bestVolume = volume;

                            obbResult.sides[0] = obbTmp.sides[0];
                            obbResult.sides[1] = obbTmp.sides[1];
                            obbResult.sides[2] = obbTmp.sides[2];

                            angle[0] = ax;
                            angle[1] = ay;
                            angle[2] = az;

                            obbResult.matrix = pmatrix;

                            found = true; // yes, we found an improvement.
                        }
                    }
                }
            }

            if (found) {

                ax = angle[0];
                ay = angle[1];
                az = angle[2];

                sweep *= 0.5f; // sweep 1/2 the distance as the last time.
            } else {
                break; // no improvement
            }

        }

        obbResult.center = center;

        this.oobbResult = obbResult;
    }

    public Matrix4f getMatrix() {
        return this.oobbResult.matrix;
    }

    private static Matrix4f EulerMatrix(float ax, float ay, float az) // convert euler (in radians) to a dest 4x4 matrix (translation set to zero)
    {
        return QuatToMatrix(EulerToQuat(ax, ay, az));
    }

    private static Matrix4f QuatToMatrix(Quaternion quat) // convert quaterinion rotation to matrix, zeros out the translation component.
    {
        // CHECKED

        float xx = quat.x * quat.x;
        float yy = quat.y * quat.y;
        float zz = quat.z * quat.z;
        float xy = quat.x * quat.y;
        float xz = quat.x * quat.z;
        float yz = quat.y * quat.z;
        float wx = quat.w * quat.x;
        float wy = quat.w * quat.y;
        float wz = quat.w * quat.z;

        Matrix4f matrix = new Matrix4f();

        //matrix.set(0, 0 /*[0*4+0]*/, 1 - 2 * (yy + zz));
        matrix.m00 = 1 - 2 * (yy + zz);
        //matrix.set(1, 0 /*[1*4+0]*/, 2 * (xy - wz));
        matrix.m10 = 1 - 2 * (xy - wz);
        //matrix.set(2, 0 /*[2*4+0]*/, 2 * (xz + wy));
        matrix.m20 = 1 - 2 * (xz + wy);


        //matrix.set(0, 1 /*[0*4+1]*/, 2 * (xy + wz));
        matrix.m01 = 1 - 2 * (xy + wz);
        //matrix.set(1, 1 /*[1*4+1]*/, 1 - 2 * (xx + zz));
        matrix.m11 = 1 - 1 - 2 * (xx + zz);
        //matrix.set(2, 1 /*[2*4+1]*/, 2 * (yz - wx));
        matrix.m21 = 1 - 2 * (yz - wx);

        //matrix.set(0, 2 /*[0*4+2]*/, 2 * (xz - wy));
        matrix.m02 = 1 - 2 * (xz - wy);
        //matrix.set(1, 2 /*[1*4+2]*/, 2 * (yz + wx));
        matrix.m12 = 1 - 2 * (yz + wx);
        //matrix.set(2, 2 /*[2*4+2]*/, 1 - 2 * (xx + yy));
        matrix.m22 = 1 - 1 - 2 * (xx + yy);

        //matrix.set(3, 0 /*[3*4+0]*/, 0f);
        matrix.m30 = 0f;
        //matrix.set(3, 1 /*[3*4+1]*/, 0f);
        matrix.m31 = 0f;
        //matrix.set(3, 2 /*[3*4+2]*/, 0f);
        matrix.m32 = 0f;
        //matrix.set(0, 3 /*[0*4+3]*/, 0f);
        matrix.m03 = 0f;
        //matrix.set(1, 3 /*[1*4+3]*/, 0f);
        matrix.m13 = 0f;
        //matrix.set(2, 3 /*[2*4+3]*/, 0f);
        matrix.m23 = 0f;
        //matrix.set(3, 3, 1f);
        matrix.m33 = 0f;

        return matrix;
    }

    private OOBBHelper computeOBB(List<Atom> atoms, Matrix4f matrix) {
        Vector3f t;

        float[] bmin = new float[]{1e9f, 1e9f, 1e9f};
        float[] bmax = new float[]{-1e9f, -1e9f, -1e9f};

        for (int i = 0; i < atoms.size(); i++) {
            t = invertRT(matrix, atoms.get(i).getPosition()); // inverse rotate translate

            if (t.x < bmin[0]) {
                bmin[0] = t.x;
            }
            if (t.y < bmin[1]) {
                bmin[1] = t.y;
            }
            if (t.z < bmin[2]) {
                bmin[2] = t.z;
            }

            if (t.x > bmax[0]) {
                bmax[0] = t.x;
            }
            if (t.y > bmax[1]) {
                bmax[1] = t.y;
            }
            if (t.z > bmax[2]) {
                bmax[2] = t.z;
            }
        }

        OOBBHelper ooHelper = new OOBBHelper();
        ooHelper.sides[0] = bmax[0] - bmin[0];
        ooHelper.sides[1] = bmax[1] - bmin[1];
        ooHelper.sides[2] = bmax[2] - bmin[2];

        ooHelper.center = new Vector3f(ooHelper.sides[0] / 2f + bmin[0],
                ooHelper.sides[1] / 2f + bmin[1],
                ooHelper.sides[2] / 2f + bmin[2]);

        matrix.transform(ooHelper.center);

        //matrix.set(3, 0, matrix.get(3, 0) + ocenter.x);
        matrix.m30 += ooHelper.center.x;
        //matrix.set(3, 1, matrix.get(3, 1) + ocenter.y);
        matrix.m31 += ooHelper.center.y;
        //matrix.set(3, 2, matrix.get(3, 2) + ocenter.z);
        matrix.m32 += ooHelper.center.z;

        return ooHelper;
    }

    public static Vector3f mult(Vector3f pos, Matrix4f matrix) {
        //float x = (float) (matrix.get(0, 0) * pos.x + matrix.get(0, 1) * pos.y + matrix.get(0, 2) * pos.z);
        float x = matrix.m00 * pos.x + matrix.m01 * pos.y + matrix.m02 * pos.z;
        //float y = (float) (matrix.get(1, 0) * pos.x + matrix.get(1, 1) * pos.y + matrix.get(1, 2) * pos.z);
        float y = matrix.m10 * pos.x + matrix.m11 * pos.y + matrix.m12 * pos.z;
        //float z = (float) (matrix.get(2, 0) * pos.x + matrix.get(2, 1) * pos.y + matrix.get(2, 2) * pos.z);
        float z = matrix.m20 * pos.x + matrix.m21 * pos.y + matrix.m22 * pos.z;

        return new Vector3f(x, y, z);
    }

    private static Quaternion EulerToQuat(float roll, float pitch, float yaw) // convert euler angles to quaternion.
    {
        // CHECKED

        //roll *= 0.5f;
        //pitch *= 0.5f;
        //yaw *= 0.5f;

        float cr = (float) Math.cos(roll);
        float cp = (float) Math.cos(pitch);
        float cy = (float) Math.cos(yaw);

        float sr = (float) Math.sin(roll);
        float sp = (float) Math.sin(pitch);
        float sy = (float) Math.sin(yaw);

        float cpcy = cp * cy;
        float spsy = sp * sy;
        float spcy = sp * cy;
        float cpsy = cp * sy;

        Quaternion q = new Quaternion(sr * cpcy - cr * spsy,
                cr * spcy + sr * cpsy,
                cr * cpsy - sr * spcy,
                cr * cpcy + sr * spsy);

        return q;
    }

    private Vector3f invertRT(Matrix4f matrix, Vector3f pos) {
        float x = pos.x - matrix.m30; //.get(3, 0); /*[3*4+0]*/
        float y = pos.y - matrix.m31; // .get(3, 1); /*[3*4+1]*/
        float z = pos.z - matrix.m32; // .get(3, 2); /*[3*4+2]*/

        Vector3f t = new Vector3f();

        //t.x = (float) ((matrix.get(0, 0) /*[0*4+0]*/ * x) + (matrix.get(0, 1) /*[0*4+1]*/ * y) + (matrix.get(0, 2) /*[0*4+2]*/ * z));
        t.x = (matrix.m00 /*[0*4+0]*/ * x) + (matrix.m01 /*[0*4+1]*/ * y) + (matrix.m02 /*[0*4+2]*/ * z);
        //t.y = (float) ((matrix.get(1, 0) /*[1*4+0]*/ * x) + (matrix.get(1, 1) /*[1*4+1]*/ * y) + (matrix.get(1, 2) /*[1*4+2]*/ * z));
        t.y = (matrix.m10 /*[1*4+0]*/ * x) + (matrix.m11 /*[1*4+1]*/ * y) + (matrix.m12 /*[1*4+2]*/ * z);
        //t.z = (float) ((matrix.get(2, 0) /*[2*4+0]*/ * x) + (matrix.get(2, 1) /*[2*4+1]*/ * y) + (matrix.get(2, 2) /*[2*4+2]*/ * z));
        t.z = (matrix.m20 /*[2*4+0]*/ * x) + (matrix.m21 /*[2*4+1]*/ * y) + (matrix.m22 /*[2*4+2]*/ * z);

        return t;
    }

    /**
     * Returns the center point of the bounding box.
     *
     * @return center of bounding box
     */
    public Vector3f getCenter() {
        return oobbResult.center;
    }

    public float getWidth() {
        return this.oobbResult.sides[0];
    }

    public float getHeight() {
        return this.oobbResult.sides[1];
    }

    public float getDepth() {
        return this.oobbResult.sides[2];
    }
}
