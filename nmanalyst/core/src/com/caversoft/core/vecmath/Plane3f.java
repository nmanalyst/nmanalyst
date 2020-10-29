package com.caversoft.core.vecmath;

import com.caversoft.core.utilities.CodeUtils;
import javax.vecmath.Matrix3f;
import javax.vecmath.Point3f;
import javax.vecmath.Tuple3f;
import javax.vecmath.Tuple4f;
import javax.vecmath.Vector3f;
import org.apache.commons.lang3.mutable.MutableFloat;

/**
 * This class represents a plane in 3D and provides very basic plane computation
 * methods, .e.g, line-plane intersection test.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class Plane3f {

    public Vector3f n;
    public float d;

    /**
     * Creates an undefined plane.
     */
    public Plane3f() {
        n = new Vector3f();
    }

    /**
     * Creates a plane using the provided equation.
     * 
     * @param nx normal x
     * @param ny normal y
     * @param nz normal z
     * @param d d
     */
    public Plane3f(float nx, float ny, float nz, float d) {
        this.n = new Vector3f(nx, ny, nz);
        this.d = d;
    }
    
    /**
     * Creates a plane using the provided equation.
     * 
     * @param eq plane equation in the form: {@code nx*x + ny*y + nz*z + w = 0}
     */
    public Plane3f(Tuple4f eq) {
        CodeUtils.requireNonNull(eq, "eq");
        
        this.n = new Vector3f(eq.x, eq.y, eq.z);
        this.d = eq.w;
    }

    /**
     * Creates a plane using the provided equation.
     * 
     * @param n normal
     * @param d d
     */
    public Plane3f(Tuple3f n, float d) {
        CodeUtils.requireNonNull(n, "n");
        
        this.n = new Vector3f(n);
        this.d = d;
    }

    /**
     * Creates a plane using normal and a point which lies on it.
     * 
     * @param n normal
     * @param p point
     */
    public Plane3f(Tuple3f n, Tuple3f p) {
        CodeUtils.requireNonNull(n, "n");
        CodeUtils.requireNonNull(p, "p");
        
        this.n = new Vector3f(n);
        this.d = -VecmathUtils.dot(n, p);
    }

    /**
     * Creates a deep copy of an existing plane.
     * 
     * @param plane plane
     */
    public Plane3f(Plane3f plane) {
        CodeUtils.requireNonNull(plane, "plane");
        
        n = new Vector3f(plane.n);
        d = plane.d;
    }
    
    /**
     * Creates plane from three points. The points are assumed to be in CCW
     * order.
     * 
     * @param p0 p<sub>0</sub>
     * @param p1 p<sub>1</sub>
     * @param p2 p<sub>2</sub>
     */
    public Plane3f(Point3f p0, Point3f p1, Point3f p2) {
        CodeUtils.requireNonNull(p0, "p0");
        CodeUtils.requireNonNull(p1, "p1");
        CodeUtils.requireNonNull(p2, "p2");
        
        set(p0, p1, p2);
    }

    public final void set(Vector3f n, Point3f p) {
        this.n = new Vector3f(n);
        this.d = -VecmathUtils.dot(n, p);
    }
    
    public final void set(Point3f p0, Point3f p1, Point3f p2) {
        Vector3f v1 = new Vector3f();
        Vector3f v2 = new Vector3f();
        v1.sub(p1, p0);
        v2.sub(p2, p0);
        v1.cross(v1, v2);
        set(v1, p0);
    }
    
    public void setPoint(Point3f p) {
        this.d = -VecmathUtils.dot(n, p);
    }

    public Matrix3f getBasis() {
        return getBasis(new Vector3f(0.0f, 1.0f, 0.0f));
    }

    public Matrix3f getBasis(Vector3f up) {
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

    public Intersection intersection(Line3f line, MutableFloat t) {
        float dot = line.v.dot(n);
        if (dot != 0.0) {
            t.setValue((-d - VecmathUtils.dot(line.p, n)) / dot);
            return Intersection.POINT;
        } else if (contains(line.p)) {
            t.setValue(0.0);
            return Intersection.LINE;
        } else {
            t.setValue(Float.POSITIVE_INFINITY);
            return Intersection.EMPTY;
        }
    }

    public Intersection intersection(Line3f line, Point3f p) {
        MutableFloat t = new MutableFloat();
        Intersection result = intersection(line, t);
        if (result == Intersection.POINT) {
            Vector3f v = new Vector3f(line.v);
            v.scale(t.getValue());
            p.add(line.p, v);
        } else {
            p.set(t.getValue(), t.getValue(), t.getValue());
        }
        return result;
    }

    public Intersection intersection(Segment3f segment, Point3f p) {
        MutableFloat t = new MutableFloat();
        Intersection result = intersection(segment, t);
        float param = t.getValue();
        if (result == Intersection.POINT) {
            if (segment.t0 <= param && param <= segment.t1) {
                Vector3f v = new Vector3f(segment.v);
                v.scale(param);
                p.add(segment.p, v);
            } else {
                p.set(Float.NaN, Float.NaN, Float.NaN);
                result = Intersection.EMPTY;
            }
        } else {
            p.set(param, param, param);
        }
        return result;
    }

    public Intersection intersection(Plane3f plane, Line3f line) {
        final float EPSILON = 0.001f;
        float dot = n.dot(plane.n);
        if (Math.abs(dot) >= 1.0 - EPSILON) {
            // The planes are parallel. Check if they are coplanar.
            float diff;
            if (dot >= 0.0) {
                // Normals are in same direction, need to look at c0-c1.
                diff = d - plane.d;
            } else {
                // Normals are in opposite directions, need to look at c0+c1.
                diff = d + plane.d;
            }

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

    public boolean contains(Point3f p) {
        return (VecmathUtils.dot(p, n) + d) == 0.0;
    }
    
    public float distance(Tuple3f p) {
        return n.x * p.x + n.y * p.y + n.z * p.z + d;
    }
    
    public float distance(float x, float y, float z) {
        return n.x * x + n.y * y + n.z * z + d;
    }
    
    public int side(Point3f p) {
        final float EPSILON = 0.001f;
        float dist = distance(p);
        if (Math.abs(dist) < EPSILON) {
            return 0;
        } else {
            return (int) Math.signum(dist);
        }
    }
    
    public void normalize() {
        float invL = 1f / n.length();
        n.scale(invL);
        d *= invL;
    }
    
}
