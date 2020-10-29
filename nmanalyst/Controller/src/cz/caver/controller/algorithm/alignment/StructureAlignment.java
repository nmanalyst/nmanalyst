package cz.caver.controller.algorithm.alignment;

import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;

/**
 * Class representing an alignment of two structures.
 */
public class StructureAlignment {

    /**
     * RMSD (root mean square deviation) of the alignment (the lower RMSD,
     * the better alignment).
     */
    private double RMSD;
    /**
     * Translation of first structure (protein A).
     */
    private Vector3f translationA;
    /**
     * Translation of second structure (protein B).
     */
    private Vector3f translationB;
    /**
     * Rotation of second structure (protein B).
     */
    private Matrix4f rotationMatrix;

    /**
     * Constructor of an alignment, performs some converting operations.
     * 
     * @param centerOfMass1
     * @param centerOfMass2
     * @param rotationMatrix
     * @param RMSD
     */
    public StructureAlignment(double[] centerOfMass1, double[] centerOfMass2, double[][] rotationMatrix, double RMSD) {
        this.RMSD = RMSD;

        // transforms alignment into Vector and Matrix representations
        // used in OpenGL to perform translations and rotations
        translationA = new Vector3f((float) (centerOfMass1[0]),
                (float) (centerOfMass1[1]),
                (float) (centerOfMass1[2]));
        translationB = new Vector3f((float) (centerOfMass2[0]),
                (float) (centerOfMass2[1]),
                (float) (centerOfMass2[2]));
        translationA.negate();
        translationB.negate();

        // 4x4 matrix of rotation
        this.rotationMatrix = new Matrix4f();
        this.rotationMatrix.setZero();
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                this.rotationMatrix.setElement(i, j, (float) rotationMatrix[i][j]);
            }
        }
        this.rotationMatrix.m33 = 1;
    }

    public double getRMSD() {
        return RMSD;
    }

    public Vector3f getTranslationA() {
        return translationA;
    }

    public Vector3f getTranslationB() {
        return translationB;
    }

    public Matrix4f getRotationMatrix() {
        return rotationMatrix;
    }
    
}
