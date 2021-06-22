package cz.visitlab.core.math;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import javax.vecmath.Tuple3f;
import javax.vecmath.Tuple4f;
import javax.vecmath.Vector3f;
import lombok.NonNull;

/**
 * The utility class that contains methods for performing algebraic operation on vectors.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class VecmathUtils {

    /**
     * Computes a dot product of two 3-dimensional tuples.
     *
     * @param a the first tuple
     * @param b the second tuple
     *
     * @return dot product between {@code a} and {@code b}
     */
    public static float dot(@NonNull Tuple3f a, @NonNull Tuple3f b) {
        return a.x * b.x + a.y * b.y + a.z * b.z;
    }

    /**
     * Computes a dot product of two 4-dimensional tuples.
     *
     * @param a the first tuple
     * @param b the second tuple
     *
     * @return dot product between {@code a} and {@code b}
     */
    public static float dot(@NonNull Tuple4f a, @NonNull Tuple4f b) {
        return a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w;
    }

    /**
     * Assumes that a specified tuple represents a vector and returns its length.
     *
     * @param vector the vector for which the length is to be computed
     *
     * @return the length of the vector
     */
    public static final float length(@NonNull Tuple3f vector) {
        return (float) Math.sqrt(vector.x * vector.x + vector.y * vector.y + vector.z * vector.z);
    }

    /**
     * Assumes that a specified tuple represents a vector and normalizes it in place.
     *
     * @param vector the vector that is to be normalized
     */
    public static final void normalize(@NonNull Tuple3f vector) {
        float norm = 1.0f / length(vector);
        vector.set(vector.x * norm, vector.y * norm, vector.z * norm);
    }

    /**
     * Assumes that a specified collection of tuples contains vectors and normalizes all of them. The method returns a
     * list of new normalized vectors.
     *
     * @param vectors the vector that is to be normalized
     */
    public static final List<Vector3f> normalize(@NonNull Collection<? extends Tuple3f> vectors) {
        List<Vector3f> normals = new ArrayList<>(vectors.size());
        for (Tuple3f v : vectors) {
            Vector3f n = new Vector3f(v);
            n.normalize();
            normals.add(n);
        }
        return normals;
    }

    /**
     * Assumes that a specified collection of tuples contains vectors and checks whether they all lie in the same
     * hemisphere when projected on a unit sphere.
     *
     * @param vectors the collection of vectors to test
     *
     * @return {@code true} if the vectors points towards the same hemisphere; {@code false} otherwise
     */
    public static boolean sameHemisphere(List<? extends Tuple3f> vectors) {
        Tuple3f v0 = vectors.get(0);
        for (int i = 1; i < vectors.size(); i++) {
            Tuple3f vi = vectors.get(i);
            if (dot(v0, vi) > MathUtils.HALF_PI) {
                return false;
            }
        }

        return true;
    }
}
