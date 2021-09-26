package cz.visitlab.core.math;

import javax.vecmath.Point3f;
import javax.vecmath.Vector2f;
import javax.vecmath.Vector3f;
import lombok.NonNull;

/**
 * The utility class {@code MathUtils} contains methods for performing basic numeric operations that are missing in the
 * standard java {@link Math} class.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MathUtils {

    /**
     * The double value that is as close as possible to a half of PI.
     */
    public static final double TWO_PI = Math.PI * 2.0;

    /**
     * The double value that is as close as possible to a half of PI.
     */
    public static final double HALF_PI = Math.PI / 2.0;

    /**
     * The double value that is as close as possible to a quarter of PI.
     */
    public static final double QUARTER_PI = Math.PI / 2.0;

    /**
     * Normalizes a specified angle into the range of (0, 2*PI).
     *
     * @param angle the angle to normalize (in radians)
     *
     * @return the normalized angle
     */
    public static final double normalizeAngle(double angle) {
        double result = angle % (TWO_PI);
        if (result < 0) {
            result += TWO_PI;
        }
        return result;
    }

    /**
     * Projects a 3D point to a 2D plane.
     *
     * @param planeOrigin the origin of the plane onto which we project the 3D point
     * @param planeNormal the normal of the plane onto which we project the 3D point
     * @param point       the point to project
     *
     * @return the projected 2D point
     */
    public static Vector2f project3Dto2D(@NonNull Point3f planeOrigin, @NonNull Vector3f planeNormal, @NonNull Vector3f point) {
        // Computes a common up dir vector.
        Vector3f dirUp = new Vector3f(0f, 1f, 0f);
        if (planeNormal.y > 0.9f) {
            if (planeNormal.x > 0.9f) {
                dirUp.z = 1f;
            } else {
                dirUp.x = 1f;
            }
        }

        // Computes plane basis
        Vector3f basis1 = new Vector3f();
        basis1.cross(dirUp, planeNormal);

        Vector3f basis2 = new Vector3f();
        basis2.cross(basis1, planeNormal);

        basis1.normalize();
        basis2.normalize();

        Vector3f originToPoint = new Vector3f(point);
        originToPoint.sub(planeOrigin);

        Vector3f normal = new Vector3f(planeNormal);
        normal.normalize();

        float dist = originToPoint.dot(normal);
        normal.scale(dist);

        Vector3f projected = new Vector3f(point);
        projected.sub(normal);

        Vector3f originToProjected = new Vector3f(projected);
        originToProjected.sub(planeOrigin);

        float x = originToProjected.dot(basis1);
        float y = originToProjected.dot(basis2);

        return new Vector2f(x, y);
    }
}
