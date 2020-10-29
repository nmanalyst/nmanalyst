package com.caversoft.core.vecmath;

import java.util.Collection;
import javax.vecmath.AxisAngle4f;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point3d;
import javax.vecmath.Point3f;
import javax.vecmath.Point3i;
import javax.vecmath.Quat4f;
import javax.vecmath.Tuple3d;
import javax.vecmath.Tuple3f;
import javax.vecmath.Tuple3i;
import javax.vecmath.Tuple4f;
import javax.vecmath.Vector2d;
import javax.vecmath.Vector2f;
import javax.vecmath.Vector3d;
import javax.vecmath.Vector3f;

/**
 * The utility class for vector math.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class VecmathUtils {

    /**
     * Computes dot product of tuples {@code a} and {@code b}.
     * 
     * @param a a
     * @param b b
     * 
     * @return dot product of {@code a} and {@code b}
     */
    public static float dot(Tuple3f a, Tuple3f b) {
        return a.x * b.x + a.y * b.y + a.z * b.z;
    }
    
    /**
     * Computes dot product of tuples {@code a} and {@code b}.
     * 
     * @param a a
     * @param b b
     * 
     * @return dot product of {@code a} and {@code b}
     */
    public static float dot(Tuple4f a, Tuple4f b) {
        return a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w;
    }

    public static void round(Tuple3f v) {
        v.set(Math.round(v.x), Math.round(v.y), Math.round(v.z));
    }

    public static void round(Tuple3d v) {
        v.set(Math.round(v.x), Math.round(v.y), Math.round(v.z));
    }

    public static Point3f setOrClone(Point3f target, Point3f source) {
        if (target == null) {
            target = new Point3f();
        }
        target.set(source);
        return target;
    }

    public static Point3f setOrClone(Point3f target, float x, float y, float z) {
        if (target == null) {
            target = new Point3f();
        }
        target.set(x, y, z);
        return target;
    }

    public static Point3d setOrClone(Point3d target, Point3d source) {
        if (target == null) {
            target = new Point3d();
        }
        target.set(source);
        return target;
    }

    /**
     * Maps a 3D coordinate (or index) to a single number.
     *
     * @param x the X coordinate
     * @param y the Y coordinate
     * @param z the Z coordinate
     * @param maxX the maximum X coordinate
     * @param maxY the maximum Y coordinate
     * @return the single number representation
     */
    public static int get1DIndex(int x, int y, int z, int maxX, int maxY) {
        return x + (maxX + 1) * y + ((maxX + 1) * (maxY + 1)) * z;
    }

    /**
     * Maps a 1D coordinate (or index) to a 3D index.
     *
     * @param idx the 1D index
     * @param maxX the maximum X coordinate
     * @param maxY the maximum Y coordinate
     * @return the 3D index representation
     */
    public static int[] get3DIndex(int idx, int maxX, int maxY) {
        int x = idx % (maxX + 1);
        idx /= (maxX + 1);
        int y = idx % (maxY + 1);
        idx /= (maxY + 1);
        int z = idx;
        return new int[]{x, y, z};
    }

    /*
     * Min max.
     */
    public static void min(Tuple3f a, Tuple3f b) {
        a.x = Math.min(a.x, b.x);
        a.y = Math.min(a.y, b.y);
        a.z = Math.min(a.z, b.z);
    }

    public static void max(Tuple3f a, Tuple3f b) {
        a.x = Math.max(a.x, b.x);
        a.y = Math.max(a.y, b.y);
        a.z = Math.max(a.z, b.z);
    }

    /*
     * Distances.
     */
    public static float distance(Tuple3f a, Tuple3f b) throws NullPointerException {
        if (a == null || b == null) {
            throw new NullPointerException("Unexpected error: one of the given parametres was null!");
        }
        return (float) Math.sqrt(Math.pow((b.x - a.x), 2) + Math.pow((b.y - a.y), 2) + Math.pow((b.z - a.z), 2));
    }

    public static float distance(Tuple3f a, Tuple4f b) {
        return (float) Math.sqrt(Math.pow((b.x - a.x), 2) + Math.pow((b.y - a.y), 2) + Math.pow((b.z - a.z), 2));
    }

    public static float distance(Tuple4f a, Tuple4f b) {
        return (float) Math.sqrt(Math.pow((b.x - a.x), 2) + Math.pow((b.y - a.y), 2) + Math.pow((b.z - a.z), 2));
    }

    /**
     * Computes a squared distance between two points defined as Tuple3f.
     *
     * @param a the first point
     * @param b the second point
     * @return the squared distance between the points
     */
    public static float distanceSquared(Tuple3f a, Tuple3f b) {
        return (b.x - a.x) * (b.x - a.x) + (b.y - a.y) * (b.y - a.y) + (b.z - a.z) * (b.z - a.z);
    }

    /**
     * Computes a squared distance between two points defined as Tuple4f (only
     * x,y,z are used).
     *
     * @param a the first point
     * @param b the second point
     * @return the squared distance between the points
     */
    public static float distanceSquared(Tuple4f a, Tuple4f b) {
        return (b.x - a.x) * (b.x - a.x) + (b.y - a.y) * (b.y - a.y) + (b.z - a.z) * (b.z - a.z);
    }

    /**
     * Computes a squared distance between Tuple3f and Tuple4f.
     *
     * @param a the first point as Tuple3f
     * @param b the second point as Tuple4f
     * @return the squared distance between the point
     */
    public static float distanceSquared(Tuple3f a, Tuple4f b) {
        return (b.x - a.x) * (b.x - a.x) + (b.y - a.y) * (b.y - a.y) + (b.z - a.z) * (b.z - a.z);
    }

    /**
     * Computes the minimum distance between a collection of points and
     * collection of spheres.
     *
     * @param points the collection of points
     * @param spheres the collection of spheres
     * @return the minimum distance
     */
    public static float minimumDistanceBetweenPointsAndSpheres(Collection<Tuple3f> points, Collection<Sphere3f> spheres) {
        float min = Float.MAX_VALUE;
        for (Sphere3f sphere : spheres) {
            float dist = minimumDistanceToPointCloud(sphere.center, points) - sphere.r;
            if (dist < min) {
                min = dist;
            }
        }
        return min;
    }

    /**
     * Computes a minimum distance of a point to a point cloud.
     *
     * @param point the point
     * @param pointCloud the point cloud
     * @return the distance
     */
    public static float minimumDistanceToPointCloud(Tuple3f point, Collection<Tuple3f> pointCloud) {
        float min = Float.MAX_VALUE;
        for (Tuple3f borderCell : pointCloud) {
            float dist = distanceSquared(borderCell, point);
            if (dist < min) {
                min = dist;
            }
        }
        return (float) Math.sqrt(min);
    }

    /*
     * Factory methods.
     */
    public static Point3i asPoint3i(Tuple3f tuple) {
        return new Point3i((int) tuple.x, (int) tuple.y, (int) tuple.z);
    }

    public static Point3f asPoint3f(Tuple3i tuple) {
        return new Point3f(tuple.x, tuple.y, tuple.z);
    }

    public static Point3f asPoint3f(Tuple3f tuple) {
        return new Point3f(tuple.x, tuple.y, tuple.z);
    }

    public static Point3f asPoint3f(Tuple3d tuple) {
        return new Point3f((float) tuple.x, (float) tuple.y, (float) tuple.z);
    }

    public static Vector3f asVector3f(Tuple3d tuple) {
        return new Vector3f((float) tuple.x, (float) tuple.y, (float) tuple.z);
    }

    public static Point3f asPoint3f(Tuple4f tuple) {
        return new Point3f(tuple.x, tuple.y, tuple.z);
    }

    public static Vector3f asVector3f(Tuple4f tuple) {
        return new Vector3f(tuple.x, tuple.y, tuple.z);
    }

    public static Vector3d asVector3d(Tuple3f tuple) {
        return new Vector3d(tuple);
    }

    /**
     *
     * @param p1A segment1 point1
     * @param p1B segment1 point2
     * @param p2A segment2 point1
     * @param p2B segment2 point2
     * @return intersection of 2 segments, if it doesn't exist returns null
     */
    public static Vector2f findSegmentSegmentIntersection(Vector2f p1A, Vector2f p1B, Vector2f p2A, Vector2f p2B) {
        Vector2d result = findSegmentSegmentIntersection(new Vector2d(p1A), new Vector2d(p1B), new Vector2d(p2A), new Vector2d(p2B));
        return new Vector2f(result);
    }

    /**
     *
     * @param p1A segment1 point1
     * @param p1B segment1 point2
     * @param p2A segment2 point1
     * @param p2B segment2 point2
     * @return intersection of 2 segments, if it doesn't exist returns null
     */
    public static Vector2d findSegmentSegmentIntersection(Vector2d p1A, Vector2d p1B, Vector2d p2A, Vector2d p2B) {
        double s1_x, s1_y, s2_x, s2_y;
        s1_x = p1B.x - p1A.x;
        s1_y = p1B.y - p1A.y;
        s2_x = p2B.x - p2A.x;
        s2_y = p2B.y - p2A.y;

        double s, t;
        s = (-s1_y * (p1A.x - p2A.x) + s1_x * (p1A.y - p2A.y)) / (-s2_x * s1_y + s1_x * s2_y);
        t = (s2_x * (p1A.y - p2A.y) - s2_y * (p1A.x - p2A.x)) / (-s2_x * s1_y + s1_x * s2_y);

        Vector2d intersection = null;
        if (s >= 0 && s <= 1 && t >= 0 && t <= 1) {
            // Collision detected
            intersection = new Vector2d(p1A.x + (t * s1_x), p1A.y + (t * s1_y));
        }

        return intersection; // No collision
    }
    
    public static Matrix4f indentityMatrix4f() {
        Matrix4f m = new Matrix4f();
        m.setIdentity();
        return m;
    }
    
    /**
     * Powers quaternion {@code q} to its {@code e} power.
     * 
     * @see https://math.stackexchange.com/questions/939229/unit-quaternion-to-a-scalar-power
     */
    public static void power(Quat4f q, float e) {
        ln(q);
        q.scale(e);
        exp(q);
    }
    
    public static void exp(Quat4f q) {
        float r  = (float) Math.sqrt(q.x*q.x + q.y*q.y + q.z*q.z);
        float et = (float) Math.exp(q.w);
        float s  = r > 0.00001f ? et * (float) Math.sin(r) / r : 0f;

        q.w = et * (float) Math.cos(r);
        q.x *= s;
        q.y *= s;
        q.z *= s;
    }

    public static void ln(Quat4f q) {
        float r = (float) Math.sqrt(q.x*q.x + q.y*q.y + q.z*q.z);
        float t = r > 0.00001f ? (float) Math.atan2(r, q.w) / r : 0f;
        
        q.w = 0.5f * (float) Math.log(q.w*q.w + q.x*q.x + q.y*q.y + q.z*q.z);
        q.x *= t;
        q.y *= t;
        q.z *= t;
    }
    
    /**
     * Converts rotation matrix to axis angle. This requires a pure rotation
     * matrix {@code m} as input.
     * 
     * @see https://www.euclideanspace.com/maths/geometry/rotations/conversions/matrixToAngle/
     */
    public static AxisAngle4f toAxisAngle(Matrix4f m) {
        float angle, x, y, z; // variables for result
        float epsilon = 0.01f; // margin to allow for rounding errors
        float epsilon2 = 0.1f; // margin to distinguish between 0 and 180 degrees
        
        // optional check that input is pure rotation, 'isRotationMatrix' is defined at:
        // https://www.euclideanspace.com/maths/algebra/matrix/orthogonal/rotation/
        // AJ: removed check
//        assert isRotationMatrix(m) : "not valid rotation matrix" ; // for debugging

        if ((Math.abs(m.m01 - m.m10) < epsilon)
                && (Math.abs(m.m02 - m.m20) < epsilon)
                && (Math.abs(m.m12 - m.m21) < epsilon)) {
            // singularity found
            // first check for identity matrix which must have +1 for all terms
            // in leading diagonaland zero in other terms
            if ((Math.abs(m.m01 + m.m10) < epsilon2)
                    && (Math.abs(m.m02 + m.m20) < epsilon2)
                    && (Math.abs(m.m12 + m.m21) < epsilon2)
                    && (Math.abs(m.m00 + m.m11 + m.m22 - 3) < epsilon2)) {
                // this singularity is identity matrix so angle = 0
                return new AxisAngle4f(); // zero angle, arbitrary axis, (0 0 1 0)
            }
            // otherwise this singularity is angle = 180
            angle = (float) Math.PI;
            float xx = (m.m00 + 1) / 2;
            float yy = (m.m11 + 1) / 2;
            float zz = (m.m22 + 1) / 2;
            float xy = (m.m01 + m.m10) / 4;
            float xz = (m.m02 + m.m20) / 4;
            float yz = (m.m12 + m.m21) / 4;
            if ((xx > yy) && (xx > zz)) { // m[0][0] is the largest diagonal term
                if (xx < epsilon) {
                    x = 0f;
                    y = 0.7071f;
                    z = 0.7071f;
                } else {
                    x = (float) Math.sqrt(xx);
                    y = xy / x;
                    z = xz / x;
                }
            } else if (yy > zz) { // m[1][1] is the largest diagonal term
                if (yy < epsilon) {
                    x = 0.7071f;
                    y = 0f;
                    z = 0.7071f;
                } else {
                    y = (float) Math.sqrt(yy);
                    x = xy / y;
                    z = yz / y;
                }
            } else { // m[2][2] is the largest diagonal term so base result on this
                if (zz < epsilon) {
                    x = 0.7071f;
                    y = 0.7071f;
                    z = 0f;
                } else {
                    z = (float) Math.sqrt(zz);
                    x = xz / z;
                    y = yz / z;
                }
            }
            return new AxisAngle4f(x, y, z, angle); // return 180 deg rotation
        }
        
        // as we have reached here there are no singularities so we can handle normally
        float s = (float) Math.sqrt((m.m21 - m.m12) * (m.m21 - m.m12)
                + (m.m02 - m.m20) * (m.m02 - m.m20)
                + (m.m10 - m.m01) * (m.m10 - m.m01)); // used to normalise
        if (Math.abs(s) < 0.001) {
            s = 1;
        }
        // prevent divide by zero, should not happen if matrix is orthogonal and should be
        // caught by singularity test above, but I've left it in just in case
        angle = (float) Math.acos((m.m00 + m.m11 + m.m22 - 1) / 2);
        x = (m.m21 - m.m12) / s;
        y = (m.m02 - m.m20) / s;
        z = (m.m10 - m.m01) / s;
        
        return new AxisAngle4f(x, y, z, angle);
    }
    
    public static Matrix4f toMatrix(AxisAngle4f rotation) {
        Matrix4f m = new Matrix4f();
        m.set(rotation);
        return m;
    }
    
    public static Matrix4f toMatrix(Quat4f rotation) {
        Matrix4f m = new Matrix4f();
        m.set(rotation);
        return m;
    }
    
}
