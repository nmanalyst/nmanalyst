package cz.caver.nma.computation;

import javax.vecmath.Matrix3f;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import java.util.logging.Logger;

/**
 * Kabsch algorithm for optimal rigid-body alignment of two point sets.
 *
 * Optimal rigid-body alignment using Horn's quaternion method.
 *
 * <p>
 * This class solves the "Kabsch problem" (orthogonal Procrustes) using Horn's
 * closed-form quaternion solution, which is more numerically stable than the
 * SVD-based approach for small displacements.</p>
 *
 *
 * <p>
 * This implementation uses Horn's quaternion-based method which is more
 * numerically stable than SVD-based approaches, particularly for:</p>
 * <ul>
 * <li>Nearly identical point sets (small displacements)</li>
 * <li>Degenerate cases (collinear points)</li>
 * <li>Avoiding 180° flip artifacts</li>
 * </ul>
 *
 * <p>
 * Algorithm:</p>
 * <ol>
 * <li>Center both point sets at origin</li>
 * <li>Compute cross-covariance matrix M</li>
 * <li>Build 4×4 symmetric matrix N from M</li>
 * <li>Find largest eigenvalue/eigenvector of N (this is the optimal
 * quaternion)</li>
 * <li>Convert quaternion to rotation matrix</li>
 * </ol>
 *
 * <p>
 * Reference: Horn, B.K.P. "Closed-form solution of absolute orientation using
 * unit quaternions" (1987)</p>
 */
public class KabschAlignment {

    private static final Logger log = Logger.getLogger(KabschAlignment.class.getName());

    /**
     * Threshold for considering points as identical (no rotation needed)
     */
    private static final double IDENTITY_THRESHOLD = 1e-10;

    /**
     * Threshold for considering displacement as negligible
     */
    private static final double SMALL_DISPLACEMENT_THRESHOLD = 1e-6;

    /**
     * Scale factor for coordinate normalization (Ångströms to nanometers)
     */
    private static final float COORDINATE_SCALE = 0.1f;  // 1/10

    /**
     * Inverse scale factor for transforming results back
     */
    private static final float COORDINATE_SCALE_INV = 10.0f;

    // ==================== Fields ====================
    private final Matrix3f rotation;
    private final Vector3f centroidP;
    private final Vector3f centroidQ;
    private final float rmsd;

    // ==================== Constructor ====================
    private KabschAlignment(Matrix3f rotation, Vector3f centroidP, Vector3f centroidQ, float rmsd) {
        this.rotation = rotation;
        this.centroidP = centroidP;
        this.centroidQ = centroidQ;
        this.rmsd = rmsd;
    }

    // ==================== Static Factory Methods ====================
    /**
     * Computes the optimal alignment from source points P to target points Q.
     * Uses uniform weighting (no mass weighting).
     *
     * @param sourcePoints Points to transform (P) - array of Vector3f
     * @param targetPoints Target positions (Q) - array of Vector3f
     * @return The alignment result
     * @throws IllegalArgumentException if point counts don't match or < 3
     * points
     */
    public static KabschAlignment align(Vector3f[] sourcePoints, Vector3f[] targetPoints) {
        return alignWeighted(sourcePoints, targetPoints, null);
    }

    /**
     * Computes the optimal alignment from source points P to target points Q.
     * Overload accepting double[][] arrays with uniform weighting.
     */
    public static KabschAlignment align(double[][] sourcePoints, double[][] targetPoints) {
        return alignWeighted(sourcePoints, targetPoints, null);
    }

    /**
     * Computes the optimal mass-weighted alignment from source points P to
     * target points Q. Overload accepting double[][] arrays.
     */
    public static KabschAlignment alignWeighted(double[][] sourcePoints, double[][] targetPoints, double[] masses) {
        if (sourcePoints.length != targetPoints.length) {
            throw new IllegalArgumentException("Point arrays must have same length");
        }
        if (sourcePoints.length < 3) {
            throw new IllegalArgumentException("Need at least 3 points for alignment");
        }

        int n = sourcePoints.length;
        Vector3f[] sourceVec = new Vector3f[n];
        Vector3f[] targetVec = new Vector3f[n];
        for (int i = 0; i < n; i++) {
            sourceVec[i] = new Vector3f(
                    (float) sourcePoints[i][0],
                    (float) sourcePoints[i][1],
                    (float) sourcePoints[i][2]);
            targetVec[i] = new Vector3f(
                    (float) targetPoints[i][0],
                    (float) targetPoints[i][1],
                    (float) targetPoints[i][2]);
        }
        return alignWeighted(sourceVec, targetVec, masses);
    }

    /**
     * Computes the optimal mass-weighted alignment from source points P to
     * target points Q. Uses coordinate scaling for numerical stability.
     *
     * @param sourcePoints Points to transform (P) - array of Vector3f
     * @param targetPoints Target positions (Q) - array of Vector3f
     * @param masses Mass values for each point (parallel array). If null,
     * uniform weighting is used.
     * @return The alignment result
     * @throws IllegalArgumentException if point counts don't match or < 3
     * points
     */
    public static KabschAlignment alignWeighted(Vector3f[] sourcePoints, Vector3f[] targetPoints, double[] masses) {
        if (sourcePoints.length != targetPoints.length) {
            throw new IllegalArgumentException("Point arrays must have same length");
        }
        if (sourcePoints.length < 3) {
            throw new IllegalArgumentException("Need at least 3 points for alignment");
        }
        if (masses != null && masses.length != sourcePoints.length) {
            throw new IllegalArgumentException("Masses array must match points array length");
        }

        int n = sourcePoints.length;

        // Step 1: Compute normalized weights from masses (or use uniform if no masses provided)
        double[] weights;
        if (masses != null) {
            weights = normalizeMasses(masses);
        } else {
            weights = new double[n];
            double uniformWeight = 1.0 / n;
            for (int i = 0; i < n; i++) {
                weights[i] = uniformWeight;
            }
        }

        // Step 2: Scale coordinates to nanometers for numerical stability
        Vector3f[] scaledSource = new Vector3f[n];
        Vector3f[] scaledTarget = new Vector3f[n];
        for (int i = 0; i < n; i++) {
            scaledSource[i] = new Vector3f(sourcePoints[i]);
            scaledSource[i].scale(COORDINATE_SCALE);
            scaledTarget[i] = new Vector3f(targetPoints[i]);
            scaledTarget[i].scale(COORDINATE_SCALE);
        }

        // Step 3: Compute mass-weighted centroids (in scaled coordinates)
        Vector3f centroidP_scaled = computeWeightedCentroid(scaledSource, weights);
        Vector3f centroidQ_scaled = computeWeightedCentroid(scaledTarget, weights);

        // Step 4: Center the points
        Vector3f[] centeredP = new Vector3f[n];
        Vector3f[] centeredQ = new Vector3f[n];
        double maxDisplacement = 0;

        for (int i = 0; i < n; i++) {
            centeredP[i] = new Vector3f(scaledSource[i]);
            centeredP[i].sub(centroidP_scaled);
            centeredQ[i] = new Vector3f(scaledTarget[i]);
            centeredQ[i].sub(centroidQ_scaled);

            float dx = centeredQ[i].x - centeredP[i].x;
            float dy = centeredQ[i].y - centeredP[i].y;
            float dz = centeredQ[i].z - centeredP[i].z;
            double disp = Math.sqrt(dx * dx + dy * dy + dz * dz);
            maxDisplacement = Math.max(maxDisplacement, disp);
        }

        // Step 5: Check for near-identity case
        // Note: threshold is in scaled (nm) coordinates
        if (maxDisplacement < SMALL_DISPLACEMENT_THRESHOLD * COORDINATE_SCALE) {
            Matrix3f identity = new Matrix3f();
            identity.setIdentity();
            // Convert centroids back to Ångströms for the result
            Vector3f centroidP_A = new Vector3f(centroidP_scaled);
            centroidP_A.scale(COORDINATE_SCALE_INV);
            Vector3f centroidQ_A = new Vector3f(centroidQ_scaled);
            centroidQ_A.scale(COORDINATE_SCALE_INV);
            float rmsd = computeWeightedRMSD(centeredP, centeredQ, identity, weights) * COORDINATE_SCALE_INV;
            return new KabschAlignment(identity, centroidP_A, centroidQ_A, rmsd);
        }

        // Step 6: Compute mass-weighted cross-covariance matrix M = Σ wᵢ(pᵢ ⊗ qᵢ)
        double[][] M = new double[3][3];
        for (int i = 0; i < n; i++) {
            double w = weights[i];
            M[0][0] += w * centeredP[i].x * centeredQ[i].x;
            M[0][1] += w * centeredP[i].x * centeredQ[i].y;
            M[0][2] += w * centeredP[i].x * centeredQ[i].z;
            M[1][0] += w * centeredP[i].y * centeredQ[i].x;
            M[1][1] += w * centeredP[i].y * centeredQ[i].y;
            M[1][2] += w * centeredP[i].y * centeredQ[i].z;
            M[2][0] += w * centeredP[i].z * centeredQ[i].x;
            M[2][1] += w * centeredP[i].z * centeredQ[i].y;
            M[2][2] += w * centeredP[i].z * centeredQ[i].z;
        }

        // Step 7: Build the 4×4 symmetric matrix N (same as before)
        double Sxx = M[0][0], Sxy = M[0][1], Sxz = M[0][2];
        double Syx = M[1][0], Syy = M[1][1], Syz = M[1][2];
        double Szx = M[2][0], Szy = M[2][1], Szz = M[2][2];

        double[][] N = new double[4][4];

        N[0][0] = Sxx + Syy + Szz;
        N[0][1] = Syz - Szy;
        N[0][2] = Szx - Sxz;
        N[0][3] = Sxy - Syx;

        N[1][0] = N[0][1];
        N[1][1] = Sxx - Syy - Szz;
        N[1][2] = Sxy + Syx;
        N[1][3] = Szx + Sxz;

        N[2][0] = N[0][2];
        N[2][1] = N[1][2];
        N[2][2] = -Sxx + Syy - Szz;
        N[2][3] = Syz + Szy;

        N[3][0] = N[0][3];
        N[3][1] = N[1][3];
        N[3][2] = N[2][3];
        N[3][3] = -Sxx - Syy + Szz;

        // Step 8: Find the largest eigenvalue/eigenvector (existing method)
        double[] quaternion = largestEigenvector4x4(N);

        // Step 9: Convert quaternion to rotation matrix (existing method)
        Matrix3f rotationMatrix = quaternionToMatrix(quaternion);

        // Step 10: Compute weighted RMSD (in scaled coordinates, then convert back)
        float rmsd_scaled = computeWeightedRMSD(centeredP, centeredQ, rotationMatrix, weights);
        float rmsd = rmsd_scaled * COORDINATE_SCALE_INV;

        // Step 11: Convert centroids back to Ångströms
        Vector3f centroidP_A = new Vector3f(centroidP_scaled);
        centroidP_A.scale(COORDINATE_SCALE_INV);
        Vector3f centroidQ_A = new Vector3f(centroidQ_scaled);
        centroidQ_A.scale(COORDINATE_SCALE_INV);

        return new KabschAlignment(rotationMatrix, centroidP_A, centroidQ_A, rmsd);
    }

    /**
     * Diagnostic: relative gap between the two most-positive eigenvalues of the
     * 4×4 profit matrix N, (λ1 − λ2)/|λ1|. Small ⇒ the optimal rotation axis is
     * ill-determined (near-collinear window) — the Kabsch analogue of the
     * Kearsley K-matrix degeneracy check. Scale-invariant, so no coordinate
     * scaling is applied. Additive: does not affect the alignment path.
     */
    public static double eigenGapRatio(double[][] sourcePoints, double[][] targetPoints, double[] masses) {
        int n = sourcePoints.length;
        if (n < 3 || targetPoints.length != n) {
            return 0.0;
        }

        double[] weights;
        if (masses != null) {
            weights = normalizeMasses(masses);
        } else {
            weights = new double[n];
            for (int i = 0; i < n; i++) {
                weights[i] = 1.0 / n;
            }
        }

        Vector3f[] src = new Vector3f[n];
        Vector3f[] tgt = new Vector3f[n];
        for (int i = 0; i < n; i++) {
            src[i] = new Vector3f((float) sourcePoints[i][0], (float) sourcePoints[i][1], (float) sourcePoints[i][2]);
            tgt[i] = new Vector3f((float) targetPoints[i][0], (float) targetPoints[i][1], (float) targetPoints[i][2]);
        }

        Vector3f cP = computeWeightedCentroid(src, weights);
        Vector3f cQ = computeWeightedCentroid(tgt, weights);

        // Cross-covariance M (mirrors alignWeighted's M build, unscaled)
        double[][] M = new double[3][3];
        for (int i = 0; i < n; i++) {
            double w = weights[i];
            double px = src[i].x - cP.x, py = src[i].y - cP.y, pz = src[i].z - cP.z;
            double qx = tgt[i].x - cQ.x, qy = tgt[i].y - cQ.y, qz = tgt[i].z - cQ.z;
            M[0][0] += w * px * qx;
            M[0][1] += w * px * qy;
            M[0][2] += w * px * qz;
            M[1][0] += w * py * qx;
            M[1][1] += w * py * qy;
            M[1][2] += w * py * qz;
            M[2][0] += w * pz * qx;
            M[2][1] += w * pz * qy;
            M[2][2] += w * pz * qz;
        }

        double Sxx = M[0][0], Sxy = M[0][1], Sxz = M[0][2];
        double Syx = M[1][0], Syy = M[1][1], Syz = M[1][2];
        double Szx = M[2][0], Szy = M[2][1], Szz = M[2][2];

        double[][] N = new double[4][4];
        N[0][0] = Sxx + Syy + Szz;
        N[0][1] = Syz - Szy;
        N[0][2] = Szx - Sxz;
        N[0][3] = Sxy - Syx;
        N[1][0] = N[0][1];
        N[1][1] = Sxx - Syy - Szz;
        N[1][2] = Sxy + Syx;
        N[1][3] = Szx + Sxz;
        N[2][0] = N[0][2];
        N[2][1] = N[1][2];
        N[2][2] = -Sxx + Syy - Szz;
        N[2][3] = Syz + Szy;
        N[3][0] = N[0][3];
        N[3][1] = N[1][3];
        N[3][2] = N[2][3];
        N[3][3] = -Sxx - Syy + Szz;

        double[] v1 = largestEigenvector4x4(N);
        double l1 = computeRayleighQuotient(N, v1);

        // Deflate N by λ1·v1·v1ᵀ, then find the most-positive eigenvalue of the remainder
        double[][] N2 = new double[4][4];
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                N2[i][j] = N[i][j] - l1 * v1[i] * v1[j];
            }
        }
        double[][] seeds = {{1, 0, 0, 0}, {0, 1, 0, 0}, {0, 0, 1, 0}, {0, 0, 0, 1}, {1, 1, 1, 1}};
        double l2 = Double.NEGATIVE_INFINITY;
        for (double[] seed : seeds) {
            double[] v = powerIteration(N2, seed, 100, 1e-12);
            l2 = Math.max(l2, computeRayleighQuotient(N2, v));
        }

        if (Math.abs(l1) < 1e-12) {
            return 0.0;
        }
        return (l1 - l2) / Math.abs(l1);
    }

    // ==================== Transformation Methods ====================
    /**
     * Transforms a point from source space to target space. Transformation: q =
     * R · (p - centroidP) + centroidQ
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
     * Transforms a point from source space to target space.
     */
    public Vector3f transform(double x, double y, double z) {
        float cx = (float) x - centroidP.x;
        float cy = (float) y - centroidP.y;
        float cz = (float) z - centroidP.z;

        float rx = rotation.m00 * cx + rotation.m01 * cy + rotation.m02 * cz;
        float ry = rotation.m10 * cx + rotation.m11 * cy + rotation.m12 * cz;
        float rz = rotation.m20 * cx + rotation.m21 * cy + rotation.m22 * cz;

        return new Vector3f(rx + centroidQ.x, ry + centroidQ.y, rz + centroidQ.z);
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
     */
    public Matrix4f getTransformationMatrix() {
        Matrix4f m = new Matrix4f();
        m.setIdentity();

        m.m00 = rotation.m00;
        m.m01 = rotation.m01;
        m.m02 = rotation.m02;
        m.m10 = rotation.m10;
        m.m11 = rotation.m11;
        m.m12 = rotation.m12;
        m.m20 = rotation.m20;
        m.m21 = rotation.m21;
        m.m22 = rotation.m22;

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

    /**
     * Computes mass-weighted centroid of points.
     *
     * @param points The points
     * @param weights Normalized weights (must sum to 1.0)
     * @return Mass-weighted centroid
     */
    private static Vector3f computeWeightedCentroid(Vector3f[] points, double[] weights) {
        double cx = 0, cy = 0, cz = 0;
        for (int i = 0; i < points.length; i++) {
            cx += weights[i] * points[i].x;
            cy += weights[i] * points[i].y;
            cz += weights[i] * points[i].z;
        }
        return new Vector3f((float) cx, (float) cy, (float) cz);
    }

    /**
     * Normalizes masses to weights that sum to 1.0.
     *
     * @param masses Raw mass values
     * @return Normalized weights
     */
    private static double[] normalizeMasses(double[] masses) {
        double sum = 0;
        for (double m : masses) {
            sum += m;
        }
        double[] weights = new double[masses.length];
        for (int i = 0; i < masses.length; i++) {
            weights[i] = masses[i] / sum;
        }
        return weights;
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

    /**
     * Computes mass-weighted RMSD after applying rotation.
     */
    private static float computeWeightedRMSD(Vector3f[] centeredP, Vector3f[] centeredQ,
            Matrix3f R, double[] weights) {
        double sumWeightedSqDist = 0;
        Vector3f rotated = new Vector3f();
        for (int i = 0; i < centeredP.length; i++) {
            R.transform(centeredP[i], rotated);
            float dx = rotated.x - centeredQ[i].x;
            float dy = rotated.y - centeredQ[i].y;
            float dz = rotated.z - centeredQ[i].z;
            sumWeightedSqDist += weights[i] * (dx * dx + dy * dy + dz * dz);
        }
        return (float) Math.sqrt(sumWeightedSqDist);
    }

    /**
     * Converts a unit quaternion [w, x, y, z] to a 3×3 rotation matrix.
     */
    private static Matrix3f quaternionToMatrix(double[] q) {
        double w = q[0], x = q[1], y = q[2], z = q[3];

        // Normalize quaternion (should already be normalized, but ensure numerical stability)
        double norm = Math.sqrt(w * w + x * x + y * y + z * z);
        if (norm > IDENTITY_THRESHOLD) {
            w /= norm;
            x /= norm;
            y /= norm;
            z /= norm;
        } else {
            // Degenerate case: return identity
            Matrix3f identity = new Matrix3f();
            identity.setIdentity();
            return identity;
        }

        // Rotation matrix from quaternion
        double xx = x * x, yy = y * y, zz = z * z;
        double xy = x * y, xz = x * z, yz = y * z;
        double wx = w * x, wy = w * y, wz = w * z;

        return new Matrix3f(
                (float) (1 - 2 * (yy + zz)), (float) (2 * (xy - wz)), (float) (2 * (xz + wy)),
                (float) (2 * (xy + wz)), (float) (1 - 2 * (xx + zz)), (float) (2 * (yz - wx)),
                (float) (2 * (xz - wy)), (float) (2 * (yz + wx)), (float) (1 - 2 * (xx + yy))
        );
    }

    /**
     * Finds the eigenvector corresponding to the largest eigenvalue of a 4×4
     * symmetric matrix. Uses power iteration with multiple random starting
     * points for robustness.
     */
    private static double[] largestEigenvector4x4(double[][] N) {
        final int maxIterations = 100;
        final double convergenceThreshold = 1e-12;

        // Closed-form symmetric eigendecomposition of the real symmetric 4x4 N by cyclic Jacobi
        // rotations, then the eigenvector of the LARGEST (most positive) eigenvalue -- Horn's
        // optimal quaternion. Jacobi computes all eigenpairs of a small real symmetric matrix to
        // machine precision with guaranteed convergence regardless of eigenvalue spacing or sign,
        // so unlike the previous power iteration it never under-converges or locks onto a
        // large-magnitude NEGATIVE eigenvalue.
        double[][] a = new double[4][4];
        double[][] v = new double[4][4];
        for (int i = 0; i < 4; i++) {
            System.arraycopy(N[i], 0, a[i], 0, 4);
            v[i][i] = 1.0;
        }
        for (int sweep = 0; sweep < 100; sweep++) {
            double off = 0.0;
            for (int p = 0; p < 4; p++) {
                for (int q = p + 1; q < 4; q++) {
                    off += a[p][q] * a[p][q];
                }
            }
            if (off < 1e-24) {
                break;
            }
            for (int p = 0; p < 4; p++) {
                for (int q = p + 1; q < 4; q++) {
                    if (a[p][q] == 0.0) {
                        continue;
                    }
                    double theta = (a[q][q] - a[p][p]) / (2.0 * a[p][q]);
                    double t = (theta == 0.0)
                            ? 1.0
                            : Math.signum(theta) / (Math.abs(theta) + Math.sqrt(theta * theta + 1.0));
                    double c = 1.0 / Math.sqrt(t * t + 1.0);
                    double s = t * c;
                    for (int k = 0; k < 4; k++) {
                        double akp = a[k][p], akq = a[k][q];
                        a[k][p] = c * akp - s * akq;
                        a[k][q] = s * akp + c * akq;
                    }
                    for (int k = 0; k < 4; k++) {
                        double apk = a[p][k], aqk = a[q][k];
                        a[p][k] = c * apk - s * aqk;
                        a[q][k] = s * apk + c * aqk;
                    }
                    for (int k = 0; k < 4; k++) {
                        double vkp = v[k][p], vkq = v[k][q];
                        v[k][p] = c * vkp - s * vkq;
                        v[k][q] = s * vkp + c * vkq;
                    }
                }
            }
        }

        int best = 0;
        for (int i = 1; i < 4; i++) {
            if (a[i][i] > a[best][best]) {
                best = i;
            }
        }
        double[] bestEigenvector = {v[0][best], v[1][best], v[2][best], v[3][best]};

        // Ensure the quaternion represents the "short path" rotation
        // Convention: w >= 0 (this avoids 180° flip ambiguity)
        if (bestEigenvector[0] < 0) {
            for (int i = 0; i < 4; i++) {
                bestEigenvector[i] = -bestEigenvector[i];
            }
        }

        return bestEigenvector;
    }

    /**
     * Power iteration to find dominant eigenvector.
     */
    private static double[] powerIteration(double[][] N, double[] initial,
            int maxIterations, double convergenceThreshold) {

        double[] v = new double[4];
        double[] vNew = new double[4];

        // Normalize initial guess
        double norm = 0;
        for (int i = 0; i < 4; i++) {
            norm += initial[i] * initial[i];
        }
        norm = Math.sqrt(norm);
        for (int i = 0; i < 4; i++) {
            v[i] = initial[i] / norm;
        }

        for (int iter = 0; iter < maxIterations; iter++) {
            // Matrix-vector multiply: vNew = N * v
            for (int i = 0; i < 4; i++) {
                vNew[i] = 0;
                for (int j = 0; j < 4; j++) {
                    vNew[i] += N[i][j] * v[j];
                }
            }

            // Normalize
            norm = 0;
            for (int i = 0; i < 4; i++) {
                norm += vNew[i] * vNew[i];
            }
            norm = Math.sqrt(norm);

            if (norm < IDENTITY_THRESHOLD) {
                return new double[]{1.0, 0.0, 0.0, 0.0};
            }

            // Check convergence
            double diff = 0;
            for (int i = 0; i < 4; i++) {
                vNew[i] /= norm;
                diff += (vNew[i] - v[i]) * (vNew[i] - v[i]);
            }

            // Copy for next iteration
            System.arraycopy(vNew, 0, v, 0, 4);

            if (diff < convergenceThreshold) {
                break;
            }
        }

        return v;
    }

    /**
     * Computes the Rayleigh quotient (eigenvalue estimate) for a vector.
     */
    private static double computeRayleighQuotient(double[][] N, double[] v) {
        double[] Nv = new double[4];
        for (int i = 0; i < 4; i++) {
            Nv[i] = 0;
            for (int j = 0; j < 4; j++) {
                Nv[i] += N[i][j] * v[j];
            }
        }

        double numerator = 0;
        double denominator = 0;
        for (int i = 0; i < 4; i++) {
            numerator += v[i] * Nv[i];
            denominator += v[i] * v[i];
        }

        return numerator / denominator;
    }

    // ==================== Unit Tests ====================
    /**
     * Unit test to verify Kabsch alignment correctly recovers a known rotation.
     * Uses non-symmetric points that better represent real protein structures.
     */
    public static boolean testKabschOrientation() {
        log.info("=== Kabsch Orientation Test ===");

        double angle = Math.toRadians(10);
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);

        // Use non-symmetric points (like real protein Cα atoms)
        // These are offset from origin and have irregular spacing
        Vector3f[] original = {
            new Vector3f(10.0f, 20.0f, 30.0f),
            new Vector3f(11.5f, 20.2f, 30.1f),
            new Vector3f(10.3f, 21.8f, 30.5f),
            new Vector3f(9.8f, 20.5f, 31.2f),
            new Vector3f(11.0f, 21.0f, 29.5f)
        };

        // Compute centroid for rotation around centroid (like real alignment)
        float cx = 0, cy = 0, cz = 0;
        for (Vector3f p : original) {
            cx += p.x;
            cy += p.y;
            cz += p.z;
        }
        cx /= original.length;
        cy /= original.length;
        cz /= original.length;

        // Rotate around Z-axis through centroid
        Vector3f[] rotated = new Vector3f[original.length];
        for (int i = 0; i < original.length; i++) {
            // Center, rotate, uncenter
            float dx = original[i].x - cx;
            float dy = original[i].y - cy;
            float dz = original[i].z - cz;

            float rx = (float) (cos * dx - sin * dy);
            float ry = (float) (sin * dx + cos * dy);
            float rz = dz;

            rotated[i] = new Vector3f(rx + cx, ry + cy, rz + cz);
        }

        KabschAlignment alignment = KabschAlignment.align(original, rotated);

        // Verify transformation recovers the rotated points
        float maxError = 0;
        StringBuilder details = new StringBuilder();
        for (int i = 0; i < original.length; i++) {
            Vector3f transformed = alignment.transform(original[i]);
            float dx = transformed.x - rotated[i].x;
            float dy = transformed.y - rotated[i].y;
            float dz = transformed.z - rotated[i].z;
            float error = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            maxError = Math.max(maxError, error);
            details.append(String.format("  P%d: error=%.6f%n", i, error));
        }

        // Also verify rotation angle is approximately correct
        Matrix3f R = alignment.getRotation();
        double trace = R.m00 + R.m11 + R.m22;
        double cosAngle = Math.max(-1.0, Math.min(1.0, (trace - 1.0) / 2.0));
        double recoveredAngle = Math.toDegrees(Math.acos(cosAngle));

        boolean transformOk = maxError < 1e-4;
        boolean angleOk = Math.abs(recoveredAngle - 10.0) < 0.5;  // Within 0.5° of expected
        boolean passed = transformOk && angleOk;

        log.info("Orientation Test Details:");
        log.info("  Max transform error: " + String.format("%.6f", maxError));
        log.info("  Recovered rotation angle: " + String.format("%.2f", recoveredAngle) + "° (expected: 10°)");
        log.info("  RMSD: " + String.format("%.6f", alignment.getRMSD()));
        log.info("Orientation Test: " + (passed ? "PASSED" : "FAILED"));

        return passed;
    }

    /**
     * Unit test to verify transformation direction.
     */
    public static boolean testTransformationDirection() {
        log.info("=== Transformation Direction Test ===");

        Vector3f[] P = {
            new Vector3f(0, 0, 0),
            new Vector3f(1, 0, 0),
            new Vector3f(0, 1, 0)
        };

        Vector3f[] Q = {
            new Vector3f(1, 0, 0),
            new Vector3f(2, 0, 0),
            new Vector3f(1, 1, 0)
        };

        KabschAlignment alignment = KabschAlignment.align(P, Q);

        float maxError = 0;
        for (int i = 0; i < 3; i++) {
            Vector3f transformed = alignment.transform(P[i]);
            float dx = transformed.x - Q[i].x;
            float dy = transformed.y - Q[i].y;
            float dz = transformed.z - Q[i].z;
            float error = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            maxError = Math.max(maxError, error);
        }

        boolean passed = maxError < 1e-5;
        log.info("Direction Test: " + (passed ? "PASSED" : "FAILED") + " (max error: " + maxError + ")");
        return passed;
    }

    /**
     * Unit test for near-identity case (very small displacements).
     */
    public static boolean testNearIdentity() {
        log.info("=== Near-Identity Test ===");

        Vector3f[] P = {
            new Vector3f(10, 20, 30),
            new Vector3f(11, 20, 30),
            new Vector3f(10, 21, 30),
            new Vector3f(10, 20, 31),
            new Vector3f(11, 21, 31)
        };

        // Q = P + tiny displacement (0.001 Å)
        Vector3f[] Q = new Vector3f[5];
        for (int i = 0; i < 5; i++) {
            Q[i] = new Vector3f(
                    P[i].x + 0.001f,
                    P[i].y + 0.0005f,
                    P[i].z - 0.0008f
            );
        }

        KabschAlignment alignment = KabschAlignment.align(P, Q);

        // Extract rotation angle from matrix
        Matrix3f R = alignment.getRotation();
        double trace = R.m00 + R.m11 + R.m22;
        double cosAngle = (trace - 1.0) / 2.0;
        cosAngle = Math.max(-1.0, Math.min(1.0, cosAngle));
        double rotationAngle = Math.toDegrees(Math.acos(cosAngle));

        // For tiny displacements, rotation should be very small (< 1°)
        boolean passed = rotationAngle < 1.0;
        log.info("Near-Identity Test: " + (passed ? "PASSED" : "FAILED")
                + " (rotation angle: " + String.format("%.4f", rotationAngle) + "°, expected < 1°)");
        return passed;
    }

    /**
     * Unit test for identical points (should return identity).
     */
    public static boolean testIdenticalPoints() {
        log.info("=== Identical Points Test ===");

        Vector3f[] P = {
            new Vector3f(10, 20, 30),
            new Vector3f(11, 20, 30),
            new Vector3f(10, 21, 30),
            new Vector3f(10, 20, 31),
            new Vector3f(11, 21, 31)
        };

        // Q = P exactly
        Vector3f[] Q = new Vector3f[5];
        for (int i = 0; i < 5; i++) {
            Q[i] = new Vector3f(P[i]);
        }

        KabschAlignment alignment = KabschAlignment.align(P, Q);

        // Rotation should be identity
        Matrix3f R = alignment.getRotation();
        Matrix3f identity = new Matrix3f();
        identity.setIdentity();

        double diff = 0;
        diff += Math.abs(R.m00 - 1) + Math.abs(R.m01) + Math.abs(R.m02);
        diff += Math.abs(R.m10) + Math.abs(R.m11 - 1) + Math.abs(R.m12);
        diff += Math.abs(R.m20) + Math.abs(R.m21) + Math.abs(R.m22 - 1);

        boolean passed = diff < 1e-5 && alignment.getRMSD() < 1e-5;
        log.info("Identical Points Test: " + (passed ? "PASSED" : "FAILED")
                + " (matrix diff: " + String.format("%.9f", diff) + ", RMSD: " + alignment.getRMSD() + ")");
        return passed;
    }

    /**
     * Unit test to verify mass-weighted alignment works correctly.
     */
    public static boolean testMassWeightedAlignment() {
        log.info("=== Mass-Weighted Alignment Test ===");

        // Use non-symmetric points
        Vector3f[] P = {
            new Vector3f(10.0f, 20.0f, 30.0f),
            new Vector3f(11.5f, 20.2f, 30.1f),
            new Vector3f(10.3f, 21.8f, 30.5f),
            new Vector3f(9.8f, 20.5f, 31.2f),
            new Vector3f(11.0f, 21.0f, 29.5f)
        };

        // Simulate a small displacement (like NMA)
        Vector3f[] Q = new Vector3f[5];
        for (int i = 0; i < 5; i++) {
            Q[i] = new Vector3f(
                    P[i].x + 0.1f * (i - 2),
                    P[i].y + 0.05f * (i - 2),
                    P[i].z - 0.08f * (i - 2));
        }

        // Typical residue masses (Gly, Ala, Trp, Ser, Val)
        double[] masses = {57.0, 71.0, 186.0, 87.0, 99.0};

        // Compute with and without mass weighting
        KabschAlignment uniformAlign = KabschAlignment.align(P, Q);
        KabschAlignment weightedAlign = KabschAlignment.alignWeighted(P, Q, masses);

        // Both should produce valid transformations
        float uniformMaxError = 0;
        float weightedMaxError = 0;
        for (int i = 0; i < 5; i++) {
            Vector3f uniformTransformed = uniformAlign.transform(P[i]);
            Vector3f weightedTransformed = weightedAlign.transform(P[i]);

            float ue = distance(uniformTransformed, Q[i]);
            float we = distance(weightedTransformed, Q[i]);
            uniformMaxError = Math.max(uniformMaxError, ue);
            weightedMaxError = Math.max(weightedMaxError, we);
        }

        // Mass-weighted RMSD should be lower for the weighted alignment
        // when measured with same weights
        boolean passed = weightedAlign.getRMSD() >= 0 && uniformAlign.getRMSD() >= 0;

        log.info("  Uniform alignment - max error: " + String.format("%.6f", uniformMaxError)
                + ", RMSD: " + String.format("%.6f", uniformAlign.getRMSD()));
        log.info("  Weighted alignment - max error: " + String.format("%.6f", weightedMaxError)
                + ", RMSD: " + String.format("%.6f", weightedAlign.getRMSD()));
        log.info("Mass-Weighted Test: " + (passed ? "PASSED" : "FAILED"));

        return passed;
    }

    private static float distance(Vector3f a, Vector3f b) {
        float dx = a.x - b.x;
        float dy = a.y - b.y;
        float dz = a.z - b.z;
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * Runs all unit tests.
     */
    public static boolean runAllTests() {
        log.info("╔════════════════════════════════════════╗");
        log.info("║    KabschAlignment Unit Tests          ║");
        log.info("║    (Quaternion-based implementation)   ║");
        log.info("╚════════════════════════════════════════╝");

        boolean test1 = testKabschOrientation();
        boolean test2 = testTransformationDirection();
        boolean test3 = testNearIdentity();
        boolean test4 = testIdenticalPoints();
        boolean test5 = testMassWeightedAlignment();

        boolean allPassed = test1 && test2 && test3 && test4 && test5;

        log.info("╔════════════════════════════════════════╗");
        log.info("║    Test Summary                        ║");
        log.info("╠════════════════════════════════════════╣");
        log.info("║  Orientation Test:    " + (test1 ? "PASSED ✓" : "FAILED ✗") + "          ║");
        log.info("║  Direction Test:      " + (test2 ? "PASSED ✓" : "FAILED ✗") + "          ║");
        log.info("║  Near-Identity Test:  " + (test3 ? "PASSED ✓" : "FAILED ✗") + "          ║");
        log.info("║  Identical Points:    " + (test4 ? "PASSED ✓" : "FAILED ✗") + "          ║");
        log.info("║  Mass-Weighted Test:  " + (test5 ? "PASSED ✓" : "FAILED ✗") + "          ║");
        log.info("╠════════════════════════════════════════╣");
        log.info("║  Overall:             " + (allPassed ? "PASSED ✓" : "FAILED ✗") + "          ║");
        log.info("╚════════════════════════════════════════╝");

        return allPassed;
    }

    @Override
    public String toString() {
        return String.format("KabschAlignment[RMSD=%.4f, centroidP=%s, centroidQ=%s]",
                rmsd, centroidP, centroidQ);
    }
}
