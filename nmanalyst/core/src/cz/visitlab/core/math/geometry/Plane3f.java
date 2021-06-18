package cz.visitlab.core.math.geometry;

import com.caversoft.core.vecmath.Line3f;
import com.caversoft.core.vecmath.Segment3f;
import cz.visitlab.core.math.VecmathUtils;
import javax.vecmath.Matrix3f;
import javax.vecmath.Point3f;
import javax.vecmath.Tuple3f;
import javax.vecmath.Tuple4f;
import javax.vecmath.Vector3f;
import lombok.NonNull;
import org.apache.commons.lang3.mutable.MutableFloat;

/**
 * This class represents a plane in Cartesian space and provides basic methods for computations with planes, .e.g,
 * line-plane intersection test.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class Plane3f {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The normal of the plane.
     */
    public Vector3f n;
    /**
     * The distance of the plane form the origin.
     */
    public float d;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs an undefined {@link Plane3f}.
     */
    public Plane3f() {
        n = new Vector3f();
    }

    /**
     * Constructs a new {@link Plane3f} using an equation in the form: {@code nx*x + ny*y + nz*z + d = 0}.
     *
     * @param nx the x coordinate of the normal of the plane
     * @param ny the y coordinate of the normal of the plane
     * @param nz the z coordinate of the normal of the plane
     * @param d  the distance of the plane form the origin
     */
    public Plane3f(float nx, float ny, float nz, float d) {
        this.n = new Vector3f(nx, ny, nz);
        this.d = d;
    }

    /**
     * Constructs a new {@link Plane3f} using an equation in the form: {@code eq.x*x + eq.y*y + eq.z*z + eq.w = 0}.
     *
     * @param eq the plane equation
     */
    public Plane3f(@NonNull Tuple4f eq) {
        this.n = new Vector3f(eq.x, eq.y, eq.z);
        this.d = eq.w;
    }

    /**
     * Constructs a new {@link Plane3f} using an equation in the form: {@code n.x*x + n.y*y + n.z*z + d = 0}.
     *
     * @param n the normal of the plane
     * @param d the distance of the plane form the origin
     */
    public Plane3f(@NonNull Tuple3f n, float d) {
        this.n = new Vector3f(n);
        this.d = d;
    }

    /**
     * Constructs a new {@link Plane3f} using a normal and a point which lies on it.
     *
     * @param n the normal of the plane
     * @param p the point lying on the plane
     */
    public Plane3f(@NonNull Tuple3f n, @NonNull Tuple3f p) {
        this.n = new Vector3f(n);
        this.d = -VecmathUtils.dot(n, p);
    }

    /**
     * Constructs a new {@link Plane3f} from three points. The points are assumed to be in CCW order.
     *
     * @param p0 the first point
     * @param p1 the second point
     * @param p2 the third point
     */
    public Plane3f(@NonNull Tuple3f p0, @NonNull Tuple3f p1, @NonNull Tuple3f p2) {
        Plane3f.this.set(p0, p1, p2);
    }

    /**
     * Constructs a new {@link Plane3f} using a deep copy of an existing plane.
     *
     * @param plane the other plane to copy
     */
    public Plane3f(@NonNull Plane3f plane) {
        n = new Vector3f(plane.n);
        d = plane.d;
    }

//==============================================================================
// Getters & Setters  
//==============================================================================
    /**
     * Sets the position of this plane using a normal and a point which lies on it.
     *
     * @param n the normal of the plane
     * @param p the point lying on the plane
     */
    public void set(@NonNull Tuple3f n, @NonNull Tuple3f p) {
        this.n = new Vector3f(n);
        this.d = -VecmathUtils.dot(n, p);
    }

    /**
     * Sets the position of this plane using three points. The points are assumed to be in CCW order.
     *
     * @param p0 the first point
     * @param p1 the second point
     * @param p2 the third point
     */
    public void set(@NonNull Tuple3f p0, @NonNull Tuple3f p1, @NonNull Tuple3f p2) {
        Vector3f v1 = new Vector3f();
        Vector3f v2 = new Vector3f();
        v1.sub(p1, p0);
        v2.sub(p2, p0);
        v1.cross(v1, v2);
        Plane3f.this.set(v1, p0);
    }

    /**
     * Sets the position of this plane using a new point which lies on it and the existing normal.
     *
     * @param p the point lying on the plane
     */
    public void set(@NonNull Tuple3f p) {
        this.d = -VecmathUtils.dot(n, p);
    }
//==============================================================================
// Methods
//==============================================================================

    /**
     * Computes and returns basis of this plane assuming the up vector to be (0,1,0).
     *
     * @return the basis of this plane
     */
    public Matrix3f getBasis() {
        return getBasis(new Vector3f(0.0f, 1.0f, 0.0f));
    }

    /**
     * Computes and returns basis of this plane for a specified up vector.
     *
     * @param up the up vector
     *
     * @return the basis of this plane
     */
    public Matrix3f getBasis(@NonNull Vector3f up) {
        Vector3f right = new Vector3f();
        Vector3f perpUp = new Vector3f();
        right.cross(up, n);
        right.normalize();
        perpUp.cross(n, right);
        perpUp.normalize();

        Matrix3f basis = new Matrix3f();
        basis.setRow(0, right);
        basis.setRow(1, perpUp);
        basis.setRow(2, n);

        return basis;
    }

    /**
     * Tests if this plane contains a specified point.
     *
     * @param p the point to be tested
     *
     * @return {@code true} if this plane contains the specified point; {@code false} otherwise
     */
    public boolean contains(@NonNull Tuple3f p) {
        return (VecmathUtils.dot(p, n) + d) == 0.0;
    }

    /**
     * Computes and returns a distance between this plane and a point.
     *
     * @param p the point to which the distance is to be measured
     *
     * @return the distance between the specified point and this plane
     */
    public float distance(@NonNull Tuple3f p) {
        return distance(p.x, p.y, p.z);
    }

    /**
     * Computes and returns a distance between this plane and a point.
     *
     * @param x the X coordinate of the point to which the distance is to be measured
     * @param y the Y coordinate of the point to which the distance is to be measured
     * @param z the Z coordinate of the point to which the distance is to be measured
     *
     * @return the distance between the specified point and this plane
     */
    public float distance(float x, float y, float z) {
        return n.x * x + n.y * y + n.z * z + d;
    }

    /**
     * Normalizes the equations of this plane. The method normalizes the normal {@link #n} and updates the distance
     * {@link #d} to match the new normal length.
     */
    public void normalize() {
        float invL = 1f / n.length();
        n.scale(invL);
        d *= invL;
    }

    /**
     * Computes and returns the side of the plane on which a specified point is located. The method returns the signum
     * function of the distance between the point and this plane. argument is less than zero.
     *
     * @param p the point to be tested
     *
     * @return {@code 0} if the point is on the plane (or very close to it), {@code 1} if point is on the side where the
     *         normal points and {@code -1} if the point is on the opposite side
     */
    public int side(@NonNull Point3f p) {
        final float EPSILON = 0.001f;
        float dist = distance(p);
        if (Math.abs(dist) < EPSILON) {
            return 0;
        } else {
            return (int) Math.signum(dist);
        }
    }

    /**
     * Computes an intersection between this plane and a line. The method returns the type of the intersection and sets
     * the second parameter {@code t} to represent the position of the intersection along the line. If the line lies on
     * the plane, {@code t} is set to 0.0f and if no intersection exists, {@code t} is set to positive infinity.
     *
     * @param line the line to be tested
     * @param t    the output parameter which is used to return the position of the intersection along the line
     */
    public Intersection intersection(@NonNull Line3f line, @NonNull MutableFloat t) {
        float dot = line.v.dot(n);
        if (dot != 0.0f) {
            t.setValue((-d - VecmathUtils.dot(line.p, n)) / dot);
            return Intersection.POINT;
        } else if (contains(line.p)) {
            t.setValue(0.0f);
            return Intersection.LINE;
        } else {
            t.setValue(Float.POSITIVE_INFINITY);
            return Intersection.EMPTY;
        }
    }

    /**
     * Computes an intersection between this plane and a line. The method returns the type of the intersection and sets
     * the second parameter {@code point} to represent the intersection point. Note that if the line lies on the plane
     * or no intersection exists, {@code point} is set to (NaN, NaN, NaN).
     *
     * @param line  the line to be tested
     * @param point the output parameter which is used to return the position of the intersection point
     */
    public Intersection intersection(@NonNull Line3f line, @NonNull Point3f point) {
        MutableFloat t = new MutableFloat();
        Intersection result = intersection(line, t);
        if (result == Intersection.POINT) {
            Vector3f v = new Vector3f(line.v);
            v.scale(t.getValue());
            point.add(line.p, v);
        } else {
            // point.set(t.getValue(), t.getValue(), t.getValue());
            point.set(Float.NaN, Float.NaN, Float.NaN);
        }
        return result;
    }

    /**
     * Computes an intersection between this plane and a line segment. The method returns the type of the intersection
     * and sets the second parameter {@code point} to represent the intersection point. Note that if the line segment
     * lies on the plane or no intersection exists, {@code point} is set to (NaN, NaN, NaN).
     *
     * @param segment the line segment to be tested
     * @param point   the output parameter which is used to return the position of the intersection point
     */
    public Intersection intersection(@NonNull Segment3f segment, @NonNull Point3f point) {
        MutableFloat t = new MutableFloat();
        Intersection result = intersection(segment, t);
        float param = t.getValue();
        if (result == Intersection.POINT) {
            if (segment.t0 <= param && param <= segment.t1) {
                Vector3f v = new Vector3f(segment.v);
                v.scale(param);
                point.add(segment.p, v);
            } else {
                point.set(Float.NaN, Float.NaN, Float.NaN);
                result = Intersection.EMPTY;
            }
        } else {
            //point.set(param, param, param);
            point.set(Float.NaN, Float.NaN, Float.NaN);
        }
        return result;
    }

    /**
     * Computes an intersection between this plane and another plane. The method returns the type of the intersection
     * and sets the second parameter {@code line} to represent the intersection line. Note that if the plans are
     * parallel, {@code line} is set to NaN.
     *
     * @param plane the other plane to be tested
     * @param line  the output parameter which will contain the intersection line after the method finishes
     */
    public Intersection intersection(@NonNull Plane3f plane, @NonNull Line3f line) {
        final float EPSILON = 0.001f;
        float dot = n.dot(plane.n);
        if (Math.abs(dot) >= 1.0 - EPSILON) {
            // The planes are parallel. We need to check if they are coplanar.
            float diff;
            if (dot >= 0.0) {
                // Normals are in same direction, need to look at c0-c1.
                diff = d - plane.d;
            } else {
                // Normals are in opposite directions, need to look at c0+c1.
                diff = d + plane.d;
            }

            line.p.set(Float.NaN, Float.NaN, Float.NaN);
            line.v.set(Float.NaN, Float.NaN, Float.NaN);
            if (Math.abs(diff) < EPSILON) {
                return Intersection.PLANE;
            } else {
                return Intersection.EMPTY;
            }
        }

        float invDet = 1.0f / (1.0f - dot * dot);
        float c0 = (d - dot * plane.d) * invDet;
        float c1 = (plane.d - dot * d) * invDet;

        line.p.set(0.0f, 0.0f, 0.0f);
        line.p.scaleAdd(c0, n, line.p);
        line.p.scaleAdd(c1, plane.n, line.p);
        line.v.cross(n, plane.n);
        line.v.normalize();

        return Intersection.LINE;
    }
}
