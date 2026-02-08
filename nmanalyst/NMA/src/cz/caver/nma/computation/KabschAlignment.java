package cz.caver.nma.computation;

import javax.vecmath.Matrix3f;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;

/**
 * Kabsch algorithm for optimal rigid-body alignment of two point sets.
 *
 * <p>Given two sets of corresponding 3D points (P and Q), finds the optimal
 * rotation matrix R and translation vectors that minimize RMSD when
 * transforming P to align with Q.</p>
 *
 * <p>This is significantly faster than CombinatorialExtensions for small,
 * known-correspondence point sets (like 5 Cα atoms).</p>
 *
 * <p>Algorithm:</p>
 * <ol>
 *   <li>Center both point sets at origin</li>
 *   <li>Compute cross-covariance matrix H = Σ(pᵢ · qᵢᵀ)</li>
 *   <li>SVD: H = U·S·Vᵀ</li>
 *   <li>R = V·Uᵀ (with determinant correction for reflections)</li>
 * </ol>
 */
public class KabschAlignment {

    // ==================== Result ====================

    /** The optimal rotation matrix (3x3). */
    private final Matrix3f rotation;

    /** Centroid of the source points (P). */
    private final Vector3f centroidP;

    /** Centroid of the target points (Q). */
    private final Vector3f centroidQ;

    /** RMSD after alignment. */
    private final float rmsd;

    // ==================== Constructor ====================

    private KabschAlignment(Matrix3f rotation, Vector3f centroidP, Vector3f centroidQ, float rmsd) {
        this.rotation = rotation;
        this.centroidP = centroidP;
        this.centroidQ = centroidQ;
        this.rmsd = rmsd;
    }

    // ==================== Static Factory ====================

    /**
     * Computes the optimal alignment from source points P to target points Q.
     *
     * @param sourcePoints Points to transform (P)
     * @param targetPoints Target positions (Q)
     * @return The alignment result
     * @throws IllegalArgumentException if point counts don't match or < 3 points
     */
    public static KabschAlignment align(Vector3f[] sourcePoints, Vector3f[] targetPoints) {
        if (sourcePoints.length != targetPoints.length) {
            throw new IllegalArgumentException("Point arrays must have same length");
        }
        if (sourcePoints.length < 3) {
            throw new IllegalArgumentException("Need at least 3 points for alignment");
        }

        int n = sourcePoints.length;

        // Step 1: Compute centroids
        Vector3f centroidP = computeCentroid(sourcePoints);
        Vector3f centroidQ = computeCentroid(targetPoints);

        // Step 2: Center the points
        Vector3f[] centeredP = new Vector3f[n];
        Vector3f[] centeredQ = new Vector3f[n];
        for (int i = 0; i < n; i++) {
            centeredP[i] = new Vector3f(sourcePoints[i]);
            centeredP[i].sub(centroidP);
            centeredQ[i] = new Vector3f(targetPoints[i]);
            centeredQ[i].sub(centroidQ);
        }

        // Step 3: Compute cross-covariance matrix H = Σ(pᵢ · qᵢᵀ)
        double[][] H = new double[3][3];
        for (int i = 0; i < n; i++) {
            H[0][0] += centeredP[i].x * centeredQ[i].x;
            H[0][1] += centeredP[i].x * centeredQ[i].y;
            H[0][2] += centeredP[i].x * centeredQ[i].z;
            H[1][0] += centeredP[i].y * centeredQ[i].x;
            H[1][1] += centeredP[i].y * centeredQ[i].y;
            H[1][2] += centeredP[i].y * centeredQ[i].z;
            H[2][0] += centeredP[i].z * centeredQ[i].x;
            H[2][1] += centeredP[i].z * centeredQ[i].y;
            H[2][2] += centeredP[i].z * centeredQ[i].z;
        }

        // Step 4: SVD of H
        double[][] U = new double[3][3];
        double[] S = new double[3];
        double[][] V = new double[3][3];
        svd3x3(H, U, S, V);

        // Step 5: R = V · Uᵀ
        double[][] R = new double[3][3];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                R[i][j] = 0;
                for (int k = 0; k < 3; k++) {
                    R[i][j] += V[i][k] * U[j][k];  // U[j][k] = Uᵀ[k][j]
                }
            }
        }

        // Step 6: Handle reflection (det(R) = -1)
        double det = determinant3x3(R);
        if (det < 0) {
            // Flip sign of last column of V and recompute R
            V[0][2] = -V[0][2];
            V[1][2] = -V[1][2];
            V[2][2] = -V[2][2];
            
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3; j++) {
                    R[i][j] = 0;
                    for (int k = 0; k < 3; k++) {
                        R[i][j] += V[i][k] * U[j][k];
                    }
                }
            }
        }

        // Convert to Matrix3f
        Matrix3f rotationMatrix = new Matrix3f(
                (float) R[0][0], (float) R[0][1], (float) R[0][2],
                (float) R[1][0], (float) R[1][1], (float) R[1][2],
                (float) R[2][0], (float) R[2][1], (float) R[2][2]
        );

        // Compute RMSD
        float rmsd = computeRMSD(centeredP, centeredQ, rotationMatrix);

        return new KabschAlignment(rotationMatrix, centroidP, centroidQ, rmsd);
    }

    // ==================== Transformation ====================

    /**
     * Transforms a point from source space to target space.
     *
     * <p>Transformation: q = R · (p - centroidP) + centroidQ</p>
     *
     * @param point Point in source coordinate system
     * @return Transformed point in target coordinate system
     */
    public Vector3f transform(Vector3f point) {
        Vector3f centered = new Vector3f(point);
        centered.sub(centroidP);
        
        Vector3f rotated = new Vector3f();
        rotation.transform(centered, rotated);
        
        rotated.add(centroidQ);
        return rotated;
    }

    /**
     * Transforms a point in place.
     */
    public void transformInPlace(Vector3f point) {
        point.sub(centroidP);
        rotation.transform(point);
        point.add(centroidQ);
    }

    // ==================== Accessors ====================

    public Matrix3f getRotation() {
        return new Matrix3f(rotation);
    }

    public Vector3f getCentroidP() {
        return new Vector3f(centroidP);
    }

    public Vector3f getCentroidQ() {
        return new Vector3f(centroidQ);
    }

    public float getRMSD() {
        return rmsd;
    }

    /**
     * Returns a 4x4 transformation matrix combining rotation and translation.
     * Suitable for use with existing code expecting Matrix4f.
     */
    public Matrix4f getTransformationMatrix() {
        Matrix4f m = new Matrix4f();
        m.setIdentity();
        
        // Set rotation part
        m.m00 = rotation.m00; m.m01 = rotation.m01; m.m02 = rotation.m02;
        m.m10 = rotation.m10; m.m11 = rotation.m11; m.m12 = rotation.m12;
        m.m20 = rotation.m20; m.m21 = rotation.m21; m.m22 = rotation.m22;
        
        // Translation: t = centroidQ - R · centroidP
        Vector3f t = new Vector3f(centroidP);
        t.negate();
        rotation.transform(t);
        t.add(centroidQ);
        
        m.m03 = t.x;
        m.m13 = t.y;
        m.m23 = t.z;
        
        return m;
    }

    // ==================== Helper Methods ====================

    private static Vector3f computeCentroid(Vector3f[] points) {
        Vector3f centroid = new Vector3f();
        for (Vector3f p : points) {
            centroid.add(p);
        }
        centroid.scale(1.0f / points.length);
        return centroid;
    }

    private static float computeRMSD(Vector3f[] centeredP, Vector3f[] centeredQ, Matrix3f R) {
        float sumSqDist = 0;
        Vector3f rotated = new Vector3f();
        for (int i = 0; i < centeredP.length; i++) {
            R.transform(centeredP[i], rotated);
            float dx = rotated.x - centeredQ[i].x;
            float dy = rotated.y - centeredQ[i].y;
            float dz = rotated.z - centeredQ[i].z;
            sumSqDist += dx * dx + dy * dy + dz * dz;
        }
        return (float) Math.sqrt(sumSqDist / centeredP.length);
    }

    private static double determinant3x3(double[][] m) {
        return m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1])
             - m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0])
             + m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0]);
    }

    /**
     * Simple 3x3 SVD implementation using Jacobi iterations.
     * For small matrices this is efficient and avoids external dependencies.
     */
    private static void svd3x3(double[][] A, double[][] U, double[] S, double[][] V) {
        // Initialize U and V as identity
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                U[i][j] = (i == j) ? 1.0 : 0.0;
                V[i][j] = (i == j) ? 1.0 : 0.0;
            }
        }

        // Copy A to work matrix
        double[][] B = new double[3][3];
        for (int i = 0; i < 3; i++) {
            System.arraycopy(A[i], 0, B[i], 0, 3);
        }

        // Compute AᵀA for eigendecomposition
        double[][] AtA = new double[3][3];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                AtA[i][j] = 0;
                for (int k = 0; k < 3; k++) {
                    AtA[i][j] += A[k][i] * A[k][j];
                }
            }
        }

        // Jacobi eigendecomposition of AtA to get V and S²
        jacobiEigen3x3(AtA, V, S);

        // S contains eigenvalues of AtA; singular values are sqrt
        for (int i = 0; i < 3; i++) {
            S[i] = Math.sqrt(Math.max(0, S[i]));
        }

        // Compute U = A·V·S⁻¹
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                U[i][j] = 0;
                if (S[j] > 1e-10) {
                    for (int k = 0; k < 3; k++) {
                        U[i][j] += A[i][k] * V[k][j];
                    }
                    U[i][j] /= S[j];
                }
            }
        }

        // Ensure U is orthonormal (handle zero singular values)
        orthonormalize3x3(U);
    }

    /**
     * Jacobi eigendecomposition for symmetric 3x3 matrix.
     */
    private static void jacobiEigen3x3(double[][] A, double[][] V, double[] eigenvalues) {
        double[][] D = new double[3][3];
        for (int i = 0; i < 3; i++) {
            System.arraycopy(A[i], 0, D[i], 0, 3);
        }

        // Initialize V as identity
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                V[i][j] = (i == j) ? 1.0 : 0.0;
            }
        }

        // Jacobi iterations
        for (int iter = 0; iter < 50; iter++) {
            // Find largest off-diagonal element
            int p = 0, q = 1;
            double maxVal = Math.abs(D[0][1]);
            if (Math.abs(D[0][2]) > maxVal) { p = 0; q = 2; maxVal = Math.abs(D[0][2]); }
            if (Math.abs(D[1][2]) > maxVal) { p = 1; q = 2; maxVal = Math.abs(D[1][2]); }

            if (maxVal < 1e-15) break;

            // Compute rotation angle
            double theta;
            if (Math.abs(D[p][p] - D[q][q]) < 1e-15) {
                theta = Math.PI / 4;
            } else {
                theta = 0.5 * Math.atan2(2 * D[p][q], D[p][p] - D[q][q]);
            }

            double c = Math.cos(theta);
            double s = Math.sin(theta);

            // Apply rotation to D
            double[][] newD = new double[3][3];
            for (int i = 0; i < 3; i++) {
                System.arraycopy(D[i], 0, newD[i], 0, 3);
            }

            newD[p][p] = c * c * D[p][p] + s * s * D[q][q] - 2 * c * s * D[p][q];
            newD[q][q] = s * s * D[p][p] + c * c * D[q][q] + 2 * c * s * D[p][q];
            newD[p][q] = newD[q][p] = 0;

            for (int i = 0; i < 3; i++) {
                if (i != p && i != q) {
                    newD[p][i] = newD[i][p] = c * D[p][i] - s * D[q][i];
                    newD[q][i] = newD[i][q] = s * D[p][i] + c * D[q][i];
                }
            }

            D = newD;

            // Apply rotation to V
            for (int i = 0; i < 3; i++) {
                double vip = V[i][p];
                double viq = V[i][q];
                V[i][p] = c * vip - s * viq;
                V[i][q] = s * vip + c * viq;
            }
        }

        // Extract eigenvalues (diagonal of D)
        eigenvalues[0] = D[0][0];
        eigenvalues[1] = D[1][1];
        eigenvalues[2] = D[2][2];

        // Sort by descending eigenvalue
        for (int i = 0; i < 2; i++) {
            for (int j = i + 1; j < 3; j++) {
                if (eigenvalues[j] > eigenvalues[i]) {
                    double temp = eigenvalues[i];
                    eigenvalues[i] = eigenvalues[j];
                    eigenvalues[j] = temp;
                    
                    for (int k = 0; k < 3; k++) {
                        double tempV = V[k][i];
                        V[k][i] = V[k][j];
                        V[k][j] = tempV;
                    }
                }
            }
        }
    }

    /**
     * Gram-Schmidt orthonormalization for 3x3 matrix.
     */
    private static void orthonormalize3x3(double[][] U) {
        // Column 0
        double len0 = Math.sqrt(U[0][0]*U[0][0] + U[1][0]*U[1][0] + U[2][0]*U[2][0]);
        if (len0 > 1e-10) {
            U[0][0] /= len0; U[1][0] /= len0; U[2][0] /= len0;
        }

        // Column 1: subtract projection onto column 0
        double dot01 = U[0][0]*U[0][1] + U[1][0]*U[1][1] + U[2][0]*U[2][1];
        U[0][1] -= dot01 * U[0][0];
        U[1][1] -= dot01 * U[1][0];
        U[2][1] -= dot01 * U[2][0];
        double len1 = Math.sqrt(U[0][1]*U[0][1] + U[1][1]*U[1][1] + U[2][1]*U[2][1]);
        if (len1 > 1e-10) {
            U[0][1] /= len1; U[1][1] /= len1; U[2][1] /= len1;
        }

        // Column 2: cross product of columns 0 and 1
        U[0][2] = U[1][0]*U[2][1] - U[2][0]*U[1][1];
        U[1][2] = U[2][0]*U[0][1] - U[0][0]*U[2][1];
        U[2][2] = U[0][0]*U[1][1] - U[1][0]*U[0][1];
    }
}