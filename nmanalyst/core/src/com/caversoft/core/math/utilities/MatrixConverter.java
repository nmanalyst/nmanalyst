package com.caversoft.core.math.utilities;

import javax.vecmath.Matrix3f;
import javax.vecmath.Matrix4f;

/**
 * Converts 4x4 matrix to the array of floats.
 */
public class MatrixConverter {

    public static float[] toFloatArray(Matrix4f matrix) {
        float[] out = new float[16];
        out[0] = matrix.m00;
        out[1] = matrix.m01;
        out[2] = matrix.m02;
        out[3] = matrix.m03;

        out[4] = matrix.m10;
        out[5] = matrix.m11;
        out[6] = matrix.m12;
        out[7] = matrix.m13;

        out[8] = matrix.m20;
        out[9] = matrix.m21;
        out[10] = matrix.m22;
        out[11] = matrix.m23;

        out[12] = matrix.m30;
        out[13] = matrix.m31;
        out[14] = matrix.m32;
        out[15] = matrix.m33;

        return out;
    }

    public static float[] toFloatArray(Matrix3f matrix) {
        float[] out = new float[9];
        out[0] = matrix.m00;
        out[1] = matrix.m01;
        out[2] = matrix.m02;

        out[3] = matrix.m10;
        out[4] = matrix.m11;
        out[5] = matrix.m12;

        out[6] = matrix.m20;
        out[7] = matrix.m21;
        out[8] = matrix.m22;

        return out;
    }

    public static Matrix4f fromFloatArray(float[] array) {
        Matrix4f matrix = new Matrix4f(
                array[0],
                array[1],
                array[2],
                array[3],
                array[4],
                array[5],
                array[6],
                array[7],
                array[8],
                array[9],
                array[10],
                array[11],
                array[12],
                array[13],
                array[14],
                array[15]);

        return matrix;
    }
}
