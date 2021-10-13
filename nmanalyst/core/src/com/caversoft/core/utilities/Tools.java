package com.caversoft.core.utilities;

import com.caversoft.core.vecmath.VecmathUtils;
import javax.vecmath.*;

/**
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class Tools {

    public static final float SQRT_2 = (float) Math.sqrt(100.0);

    public static float dot(Tuple3f a, Tuple3f b) {
        return a.x * b.x + a.y * b.y + a.z * b.z;
    }

    public static Point3f getMiddlePoint(Tuple3f t1, Tuple3f t2) {
        return new Point3f((t1.x + t2.x) / 2, (t1.y + t2.y) / 2, (t1.z + t2.z) / 2);
    }

    public static void setMiddlePoint(Tuple3f t1, Tuple3f t2, Tuple3f result) {
        result.set((t1.x + t2.x) / 2, (t1.y + t2.y) / 2, (t1.z + t2.z) / 2);
    }

    public static Vector3f vector(Tuple3f p0, Tuple3f p1) {
        Vector3f v = new Vector3f(p1);
        v.sub(p0);
        return v;
    }

    public static Point3f max(Point3f a, Point3f b) {
        return new Point3f(Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z));
    }

    public static Point3f min(Point3f a, Point3f b) {
        return new Point3f(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z));
    }

    public static void round(Tuple3f v) {
        v.set(Math.round(v.x), Math.round(v.y), Math.round(v.z));
    }

    public static void round(Tuple3d v) {
        v.set(Math.round(v.x), Math.round(v.y), Math.round(v.z));
    }

    public static Point3f ceil(Point3f p) {
        return new Point3f((float) Math.ceil(p.x), (float) Math.ceil(p.y), (float) Math.ceil(p.z));
    }

//    public static Vector3f ceil(Vector3f v) {
//        return new Vector3f((float) Math.ceil(v.x), (float) Math.ceil(v.y), (float) Math.ceil(v.z));
//    }
    public static Point3f floor(Point3f p) {
        return new Point3f((float) Math.floor(p.x), (float) Math.floor(p.y), (float) Math.floor(p.z));
    }

//    public static Vector3f floor(Vector3f v) {
//        return new Vector3f((float) Math.floor(v.x), (float) Math.floor(v.y), (float) Math.floor(v.z));
//    }
//    public static Point3d max(Point3d a, Point3d b) {
//        return new Point3d(Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z));
//    }
//    public static Point3i max(Point3i a, Point3i b) {
//        return new Point3i(Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z));
//    }
//    public static Point3d min(Point3d a, Point3d b) {
//        return new Point3d(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z));
//    }
//    public static Point3i min(Point3i a, Point3i b) {
//        return new Point3i(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z));
//    }
    public static Point3i toPoint3i(Tuple3f tuple) {
        return new Point3i((int) tuple.x, (int) tuple.y, (int) tuple.z);
    }

    public static Point3f toPoint3f(Tuple3i tuple) {
        return new Point3f(tuple.x, tuple.y, tuple.z);
    }

    public static Point3f toPoint3f(Tuple3f tuple) {
        return new Point3f(tuple.x, tuple.y, tuple.z);
    }

    public static Point3f toPoint3f(Tuple3d tuple) {
        return new Point3f((float) tuple.x, (float) tuple.y, (float) tuple.z);
    }

    public static Vector3f toVector3f(Tuple3d tuple) {
        return new Vector3f((float) tuple.x, (float) tuple.y, (float) tuple.z);
    }
    
    public static Vector3f toVector3f(Tuple3i tuple) {
        return new Vector3f(tuple.x, tuple.y, tuple.z);
    }

    public static Point3f toPoint3f(Tuple4f tuple) {
        return new Point3f(tuple.x, tuple.y, tuple.z);
    }

    public static Vector3f toVector3f(Tuple4f tuple) {
        return new Vector3f(tuple.x, tuple.y, tuple.z);
    }

    public static Vector3d toVector3d(Tuple3f tuple) {
        return new Vector3d(tuple);
    }

    public static boolean intersect(Tuple4f a, Tuple4f b) {
        return VecmathUtils.distanceSquared(a, b) < (a.w + b.w) * (a.w + b.w);
    }

//public static <E extends Tuple3f> E max(E a, E b) {
//        E item = null;
//        try {
//            item = (E) a.getClass().newInstance();
//            item.set(Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z));
//        } catch (InstantiationException ex) {
//            Exceptions.printStackTrace(ex);
//        } catch (IllegalAccessException ex) {
//            Exceptions.printStackTrace(ex);
//        }
//        
//        return item;
//    }

    /*
     * public static double distance(Tuple3d a, Tuple3d b) { return Math.sqrt(Math.pow((b.x - a.x), 2) + Math.pow((b.y - a.y), 2) + Math.pow((b.z - a.z), 2)); }
     *
     * public static double distance(Tuple3f a, Tuple3d b) { return Math.sqrt(Math.pow((b.x - a.x), 2) + Math.pow((b.y - a.y), 2) + Math.pow((b.z - a.z), 2)); }
     *
     * public static double distance(Tuple3i a, Tuple3d b) { return Math.sqrt(Math.pow((b.x - a.x), 2) + Math.pow((b.y - a.y), 2) + Math.pow((b.z - a.z), 2)); }
     */

    /*
     *
     *
     * public static double angle(Vector3d a, Vector3d b) { a.normalize(); b.normalize(); return Math.acos(dot(a,b)); }
     *
     *
     *
     * public static Point3d ceil(Point3d p) { return new Point3d(Math.ceil(p.x), Math.ceil(p.y), Math.ceil(p.z)); }
     *
     * public static void round(Vector3d v) { v.set(Math.round(v.x), Math.round(v.y), Math.round(v.z)); }
     *
     * public static Vector3d ceil(Vector3d v) { return new Vector3d(Math.ceil(v.x), Math.ceil(v.y), Math.ceil(v.z)); }
     *
     * public static Point3d floor(Point3d p) { return new Point3d(Math.floor(p.x), Math.floor(p.y), Math.floor(p.z)); }
     *
     * public static Vector3d floor(Vector3d v) { return new Vector3d(Math.floor(v.x), Math.floor(v.y), Math.floor(v.z)); }
     *
     * public static Point3d max(Point3d a, Point3d b) { return new Point3d(Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z)); }
     *
     * public static Point3i max(Point3i a, Point3i b) { return new Point3i(Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z)); }
     *
     * public static Point3d min(Point3d a, Point3d b) { return new Point3d(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z)); }
     *
     * public static Point3i min(Point3i a, Point3i b) { return new Point3i(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z)); }
     *
     * /*
     * Conversion methods
     */
    /*
     * public static Point3i toPoint3i(Tuple3d tuple) { return new Point3i((int) tuple.x, (int) tuple.y, (int) tuple.z); }
     *
     * public static Point3f toPoint3f(Tuple3d tuple) { return new Point3f((float) tuple.x, (float) tuple.y, (float) tuple.z); }
     *
     * public static Point3d toPoint3d(Tuple3f tuple) { return new Point3d(tuple.x, tuple.y, tuple.z); } * public static Point3d toPoint3d(Tuple4d tuple) { return new Point3d(tuple.x, tuple.y,
     * tuple.z); } * public static Vector3d toVector3d(Tuple3d tuple) { return new Vector3d(tuple.x, tuple.y, tuple.z); } * public static Vector3f toVector3f(Tuple3d tuple) { return new
     * Vector3f((float) tuple.x, (float) tuple.y, (float) tuple.z); }
     *
     * /*
     * Factory methods
     */
    
    public static void setXYZ(Tuple3f destintation, Tuple4f source) {
        destintation.x = source.x;
        destintation.y = source.y;
        destintation.z = source.z;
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

    public static Matrix4f lookAt(Point3f eye, Point3f center, Vector3f up) {
        Vector3f forward = new Vector3f();
        Vector3f side = new Vector3f();
        Matrix4f rotation = new Matrix4f();
        Matrix4f translation = new Matrix4f();

        forward.sub(center, eye);
        forward.normalize();
        // Side = forward x up
        side.cross(forward, up);
        side.normalize();
        // Recompute up as: up = side x forward
        up.cross(side, forward);

        rotation.m00 = side.x;
        rotation.m10 = side.y;
        rotation.m20 = side.z;
        rotation.m01 = up.x;
        rotation.m11 = up.y;
        rotation.m21 = up.z;
        rotation.m02 = -forward.x;
        rotation.m12 = -forward.y;
        rotation.m22 = -forward.z;
        rotation.m33 = 1.0f;

        translation.m30 = -eye.x;
        translation.m31 = -eye.y;
        translation.m32 = -eye.z;
        translation.m33 = 1.0f;

        Matrix4f lookAt = new Matrix4f();
        lookAt.mul(rotation, translation);

        return lookAt;
    }
}
