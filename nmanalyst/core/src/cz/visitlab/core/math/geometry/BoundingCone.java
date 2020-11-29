package cz.visitlab.core.math.geometry;

import cz.visitlab.core.assertion.Assert;
import cz.visitlab.core.math.MathUtils;
import cz.visitlab.core.math.VecmathUtils;
import cz.visitlab.core.math.geometry.Plane3f;
import java.util.Collection;
import java.util.List;
import javax.vecmath.Point3f;
import javax.vecmath.Tuple3f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import lombok.NonNull;

/**
 * The class for computation of optimal cone that bounds a collection of vectors.
 * <p>
 * Barequet, Gill, and Gershon Elber. "Optimal bounding cones of vectors in three dimensions." Information Processing
 * Letters 93.2 (2005): 83-89. http://www.cs.technion.ac.il/~gershon/papers/bounding_cones.pdf
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class BoundingCone {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The optimal bounding cone.
     */
    private Vector4f cone;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link BoundingCone} for a collection of vectors.
     *
     * @param vectors the collection of vectors for which an optimal bounding cone will be created
     *
     * @throws IllegalArgumentException if the collection of vectors is empty
     */
    public BoundingCone(@NonNull Collection<? extends Tuple3f> vectors) {
        Assert.nonEmpty(vectors, "vectors");

        // The list of normalized vectors, i.e., points on a unit sphere.
        List<Vector3f> points = VecmathUtils.normalize(vectors);

        // Handles special cases when there is only one or two vectors.
        if (vectors.size() == 1) {
            Vector3f p0 = points.get(0);
            cone = new Vector4f(p0.x, p0.y, p0.z, 1f);
            return;
        } else if (vectors.size() == 2) {
            Vector3f p0 = points.get(0);
            Vector3f p1 = points.get(1);
            cone = sphericalCircle(p0, p1);
            return;
        }

        if (VecmathUtils.sameHemisphere(points)) {
            cone = minSphericalCircle(points);
        } else {
            // TODO: implement the second algorithm
            throw new UnsupportedOperationException("Vectors that are not lying in a same hemisphere are not yet supported.");
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Computes a spherical circle enclosing two points on a unit sphere.
     *
     * @param p1 the first point
     * @param p2 the second point
     *
     * @return the smallest spherical circle
     */
    private Vector4f sphericalCircle(@NonNull Tuple3f p1, @NonNull Tuple3f p2) {
        Vector4f c = new Vector4f();
        // Computes the normal as average direction.
        c.x = p1.x + p2.x;
        c.y = p1.y + p2.y;
        c.z = p1.z + p2.z;
        c.normalize();
        // Computes the circle radius.
        c.w = c.x * p1.x + c.y * p1.y + c.z * p1.z;
        return c;
    }

    /**
     * Computes a spherical circle enclosing three points on a unit sphere.
     *
     * @param p1 the first point
     * @param p2 the second point
     * @param p3 the third point
     *
     * @return the smallest spherical circle
     */
    private Vector4f sphericalCircle(Tuple3f p1, Tuple3f p2, Tuple3f p3) {
        // Computes the circle plane.
        Plane3f plane = new Plane3f(p1, p2, p3);
        plane.normalize();
        // Computes the circle radius.
        float r = VecmathUtils.dot(plane.n, p1);
        Vector4f c = new Vector4f(plane.n.x, plane.n.y, plane.n.z, r);
        if (r < 0) {
            // Makes the normal face the same direction as input points.
            c.scale(-1f);
        }
        return c;
    }

    /**
     * Tests if a specified spherical circle on a unit sphere contains a point.
     *
     * @param circle the spherical circle to test against
     * @param point  the point to test
     */
    private boolean sphericalCircleContains(Vector4f circle, Tuple3f point) {
        return circle.x * point.x + circle.y * point.y + circle.z * point.z >= circle.w;
    }

    /**
     * Computes a minimum spherical circle enclosing all the input points.
     *
     * @param points the set of points on a unit sphere that will be enclosed by the spherical circle
     *
     * @return the minimum-radius spherical circle on unit sphere that fully contains the input {@code points}
     */
    private Vector4f minSphericalCircle(List<? extends Tuple3f> points) {
        Vector4f c = sphericalCircle(points.get(0), points.get(1));
        for (int i = 2; i < points.size(); i++) {
            Tuple3f pi = points.get(i);
            if (!sphericalCircleContains(c, pi)) {
                c = minSphericalCircleWithPoint(points.subList(0, i), pi);
            }
        }
        return c;
    }

    /**
     * Computes a minimum spherical circle enclosing all the input points that also passes through another specified
     * point.
     *
     * @param points the set of points on a unit sphere that will be enclosed by the spherical circle
     * @param q      the other point through which the spherical circle will be passing
     *
     * @return the minimum-radius spherical circle on a unit sphere that fully contains the input {@code points} and
     *         that passes through point {@code q}.
     */
    private Vector4f minSphericalCircleWithPoint(List<? extends Tuple3f> points, Tuple3f q) {
        Vector4f c = sphericalCircle(points.get(0), q);
        for (int i = 1; i < points.size(); i++) {
            Tuple3f pi = points.get(i);
            if (!sphericalCircleContains(c, pi)) {
                c = minSphericalCircleWithTwoPoints(points.subList(0, i), pi, q);
            }
        }
        return c;
    }

    /**
     * Computes a minimum spherical circle enclosing all the input points that also passes through another two specified
     * points.
     *
     * @param points the set of points on a unit sphere that will be enclosed by the spherical circle
     * @param q1     the first point through which the spherical circle will be passing
     * @param q1     the second point through which the spherical circle will be passing
     *
     * @return the minimum-radius spherical circle on a unit sphere that fully contains the input {@code points} and
     *         that passes through points {@code q1} and {@code q2}.
     */
    private Vector4f minSphericalCircleWithTwoPoints(List<? extends Tuple3f> points, Tuple3f q1, Tuple3f q2) {
        Vector4f c = sphericalCircle(q1, q2);
        for (int i = 0; i < points.size(); i++) {
            Tuple3f pi = points.get(i);
            if (!sphericalCircleContains(c, pi)) {
                c = sphericalCircle(q1, q2, pi);
            }
        }
        return c;
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns the computed optimal bounding cone.
     */
    public Vector4f getCone() {
        return cone;
    }
}
