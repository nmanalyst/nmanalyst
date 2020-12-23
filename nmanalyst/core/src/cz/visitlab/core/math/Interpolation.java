package cz.visitlab.core.math;

import javax.vecmath.Tuple2f;
import javax.vecmath.Tuple3f;
import javax.vecmath.Tuple4f;
import javax.vecmath.Vector2f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * The utilities class providing various function for interpolation between scalars and tuples.
 *
 * @author <a href="mailto:author16@nmanalyst.invalid">Matúš Kotry</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public final class Interpolation {

//==============================================================================
// Static Methods (B-Spline)
//==============================================================================
    /**
     * The methods interpolates between two 3D tuples using B-Spline interpolation. The B-Spline interpolation is
     * smoother than Hermite, however less accurate (it only approximates the exact positions).
     *
     * @param start the first tuple to interpolate
     * @param end   the second tuple to interpolate
     * @param prev  the previous tuple
     * @param next  the next tuple
     * @param t     the parametric step in interval [0, 1]
     *
     * @return the interpolated value as {@link Vector3f}
     */
    public static Vector3f BSplineInterpolate(Tuple3f start, Tuple3f end, Tuple3f prev, Tuple3f next, float t) {
        float k[] = new float[4];
        k[0] = (float) Math.pow(1 - t, 3);
        k[1] = 3 * t * t * t - 6 * t * t + 4;
        k[2] = -3 * t * t * t + 3 * t * t + 3 * t + 1;
        k[3] = t * t * t;
        Vector3f result = new Vector3f();

        Tuple3f positions[] = new Tuple3f[4];
        positions[0] = prev;
        positions[1] = start;
        positions[2] = end;
        positions[3] = next;

        for (int i = 0; i < 4; i++) {
            positions[i].scale(k[i]);
            result.add(positions[i]);
        }

        result.scale(1.0f / 6.0f);
        return result;
    }

//==============================================================================
// Static Methods (Hermit)
//==============================================================================
    /**
     * Calculates a weighted tangent vector (1D) between two values.
     *
     * @param prev the first value
     * @param next the second value
     * @param c    the weight parameter
     *
     * @return the tangent vector
     */
    private static float calculateTangent(float prev, float next, float c) {
        return (next - prev) * (1 - c) / 2f;
    }

    /**
     * The methods interpolates between two values using Hermit interpolation.
     *
     * @param start the first value to interpolate
     * @param end   the second value to interpolate
     * @param prev  the previous value
     * @param next  the next value
     * @param t     the parametric step in interval [0, 1]
     * @param c     the weight used for the tangent vector
     *
     * @return the interpolated value
     */
    public static float hermitInterpolate(float start, float end, float prev, float next, float t, float c) {
        float tgStart = calculateTangent(prev, end, c);
        float tgEnd = calculateTangent(start, next, c);

        float k0 = 2 * t * t * t - 3 * t * t + 1;
        float k1 = t * t * t - 2 * t * t + t;
        float k2 = -2 * t * t * t + 3 * t * t;
        float k3 = t * t * t - t * t;

        return k0 * start + k1 * tgStart + k2 * end + k3 * tgEnd;
    }

    /**
     * The methods interpolates between two values using Hermit interpolation. The value 0.1f is used as a weight for
     * the tangent vector.
     *
     * @param start the first value to interpolate
     * @param end   the second value to interpolate
     * @param prev  the previous value
     * @param next  the next value
     * @param t     the parametric step in interval [0, 1]
     *
     * @return the interpolated value
     */
    public static float hermitInterpolate(float start, float end, float prev, float next, float t) {
        return hermitInterpolate(start, end, prev, next, t, 0.1f);
    }

    /**
     * The methods interpolates between two 2D tuples using Hermit interpolation.
     *
     * @param start the first tuple to interpolate
     * @param end   the second tuple to interpolate
     * @param prev  the previous tuple
     * @param next  the next tuple
     * @param t     the parametric step in interval [0, 1]
     * @param c     the weight used for the tangent vector
     *
     * @return the interpolated value as {@link Vector2f}
     */
    public static Vector2f hermitInterpolate(Tuple2f start, Tuple2f end, Tuple2f prev, Tuple2f next, float t, float c) {
        Vector2f res = new Vector2f();
        res.x = hermitInterpolate(start.x, end.x, prev.x, next.x, t, c);
        res.y = hermitInterpolate(start.y, end.y, prev.y, next.y, t, c);

        return res;
    }

    /**
     * The methods interpolates between two 2D tuples using Hermit interpolation. The value 0.1f is used as a weight for
     * the tangent vector.
     *
     * @param start the first tuple to interpolate
     * @param end   the second tuple to interpolate
     * @param prev  the previous tuple
     * @param next  the next tuple
     * @param t     the parametric step in interval [0, 1]
     *
     * @return the interpolated value as {@link Vector2f}
     */
    public static Vector2f hermitInterpolate(Tuple2f start, Tuple2f end, Tuple2f prev, Tuple2f next, float t) {
        return hermitInterpolate(start, end, prev, next, t, 0.1f);
    }

    /**
     * The methods interpolates between two 3D tuples using Hermit interpolation.
     *
     * @param start the first tuple to interpolate
     * @param end   the second tuple to interpolate
     * @param prev  the previous tuple
     * @param next  the next tuple
     * @param t     the parametric step in interval [0, 1]
     * @param c     the weight used for the tangent vector
     *
     * @return the interpolated value as {@link Vector3f}
     */
    public static Vector3f hermitInterpolate(Tuple3f start, Tuple3f end, Tuple3f prev, Tuple3f next, float t, float c) {
        Vector3f res = new Vector3f();
        res.x = hermitInterpolate(start.x, end.x, prev.x, next.x, t, c);
        res.y = hermitInterpolate(start.y, end.y, prev.y, next.y, t, c);
        res.z = hermitInterpolate(start.z, end.z, prev.z, next.z, t, c);

        return res;
    }

    /**
     * The methods interpolates between two 3D tuples using Hermit interpolation. The value 0.1f is used as a weight for
     * the tangent vector.
     *
     * @param start the first tuple to interpolate
     * @param end   the second tuple to interpolate
     * @param prev  the previous tuple
     * @param next  the next tuple
     * @param t     the parametric step in interval [0, 1]
     *
     * @return the interpolated value as {@link Vector3f}
     */
    public static Vector3f hermitInterpolate(Tuple3f start, Tuple3f end, Tuple3f prev, Tuple3f next, float t) {
        return hermitInterpolate(start, end, prev, next, t, 0.1f);
    }

    /**
     * The methods interpolates between two 4D tuples using Hermit interpolation.
     *
     * @param start the first tuple to interpolate
     * @param end   the second tuple to interpolate
     * @param prev  the previous tuple
     * @param next  the next tuple
     * @param t     the parametric step in interval [0, 1]
     * @param c     the weight used for the tangent vector
     *
     * @return the interpolated value as {@link Vector4f}
     */
    public static Vector4f hermitInterpolate(Tuple4f start, Tuple4f end, Tuple4f prev, Tuple4f next, float t, float c) {

        Vector4f res = new Vector4f();
        res.x = hermitInterpolate(start.x, end.x, prev.x, next.x, t, c);
        res.y = hermitInterpolate(start.y, end.y, prev.y, next.y, t, c);
        res.z = hermitInterpolate(start.z, end.z, prev.z, next.z, t, c);
        res.w = hermitInterpolate(start.w, end.w, prev.w, next.w, t, c);

        return res;
    }

    /**
     * The methods interpolates between two 4D tuples using Hermit interpolation.The value 0.1f is used as a weight for
     * the tangent vector.
     *
     * @param start the first tuple to interpolate
     * @param end   the second tuple to interpolate
     * @param prev  the previous tuple
     * @param next  the next tuple
     * @param t     the parametric step in interval [0, 1]
     *
     * @return the interpolated value as {@link Vector4f}
     */
    public static Vector4f hermitInterpolate(Vector4f start, Vector4f end, Vector4f prev, Vector4f next, float t) {
        return hermitInterpolate(start, end, prev, next, t, 0.1f);
    }

}
