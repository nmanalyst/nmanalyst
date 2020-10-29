package com.caversoft.core.vecmath;

import javax.vecmath.Point3d;
import javax.vecmath.Point3f;
import javax.vecmath.Tuple4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Sphere3f {

    public Point3f center;
    public float r;

    /**
     * Creates unit sphere at origin [0, 0, 0]
     */
    public Sphere3f() {
        this(0.0f, 0.0f, 0.0f, 0.5f);
    }

    public Sphere3f(Sphere3f sphere) {
        this(sphere.center.x, sphere.center.y, sphere.center.z, sphere.r);
    }

    public Sphere3f(Vector4f vector) {
        this.center = new Point3f(vector.x,vector.y,vector.z);
        r = vector.w;
    }

    public Sphere3f(Point3d center, float r) {
        this.center = new Point3f(center);
        this.r = r;
    }

    public Sphere3f(float x, float y, float z, float r) {
        this.center = new Point3f(x, y, z);
        this.r = r;
    }

    public boolean contains(Point3f p) {
        Vector3f distance = new Vector3f();
        distance.sub(p, center);
        return distance.dot(distance) < r * r;
    }
    
    public static boolean contains(Tuple4f sph, Point3f p) {
        Vector3f distance = new Vector3f(p.x - sph.x, p.y - sph.y, p.z - sph.z);
        return distance.dot(distance) < sph.w * sph.w;
    }
    
    public float getX() {
        return center.x;
    }
    
    public float getY() {
        return center.y;
    }
    
    public float getZ() {
        return center.z;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final Sphere3f other = (Sphere3f) obj;
        if (!this.center.equals(other.center)) {
            return false;
        }
        if (Float.floatToIntBits(this.r) != Float.floatToIntBits(other.r)) {
            return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 17 * hash + (this.center != null ? this.center.hashCode() : 0);
        hash = 17 * hash + Float.floatToIntBits(this.r);
        return hash;
    }
    
}
