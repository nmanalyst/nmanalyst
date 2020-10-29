package com.caversoft.core.math;

import javax.vecmath.Vector2f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * Interpolation between vectors.
 *
 * @author <a href="mailto:author16@nmanalyst.invalid">Matúš Kotry</a>
 */
public final class Interpolation {

    /**
     * Hermit interpolation.
     *
     * @param start
     * @param end
     * @param prev
     * @param next
     * @param t
     * @param c
     * @return interpolated vector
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

    public static float hermitInterpolate(float start, float end, float prev, float next, float t) {
        return hermitInterpolate(start, end, prev, next, t, 0.1f);
    }

    /**
     * Hermit interpolation.
     *
     * @param start
     * @param end
     * @param prev
     * @param next
     * @param t
     * @return interpolated vector
     */
    public static Vector4f hermitInterpolate(Vector4f start, Vector4f end, Vector4f prev, Vector4f next, float t, float c) {

        Vector4f res = new Vector4f();
        res.x = hermitInterpolate(start.x, end.x, prev.x, next.x, t, c);
        res.y = hermitInterpolate(start.y, end.y, prev.y, next.y, t, c);
        res.z = hermitInterpolate(start.z, end.z, prev.z, next.z, t, c);
        res.w = hermitInterpolate(start.w, end.w, prev.w, next.w, t, c);

        return res;
    }

    public static Vector3f hermitInterpolate(Vector3f start, Vector3f end, Vector3f prev, Vector3f next, float t, float c) {
        Vector3f res = new Vector3f();
        res.x = hermitInterpolate(start.x, end.x, prev.x, next.x, t, c);
        res.y = hermitInterpolate(start.y, end.y, prev.y, next.y, t, c);
        res.z = hermitInterpolate(start.z, end.z, prev.z, next.z, t, c);

        return res;
    }

    public static Vector2f hermitInterpolate(Vector2f start, Vector2f end, Vector2f prev, Vector2f next, float t, float c) {
        Vector2f res = new Vector2f();
        res.x = hermitInterpolate(start.x, end.x, prev.x, next.x, t, c);
        res.y = hermitInterpolate(start.y, end.y, prev.y, next.y, t, c);

        return res;
    }

    public static Vector3f hermitInterpolate(Vector3f start, Vector3f end, Vector3f prev, Vector3f next, float t) {
        return hermitInterpolate(start, end, prev, next, t, 0.1f);
    }

    public static Vector4f hermitInterpolate(Vector4f start, Vector4f end, Vector4f prev, Vector4f next, float t) {
        return hermitInterpolate(start, end, prev, next, t, 0.1f);
    }

    /**
     * Calculation of tangent.
     *
     * @param prev
     * @param next
     * @return tangent vector
     */
    private static float calculateTangent(float prev, float next, float c) {
        return (next - prev) * (1 - c) / 2f;
    }
    
}
