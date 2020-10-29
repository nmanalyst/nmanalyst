package com.caversoft.core.vecmath;

import javax.vecmath.Point3f;

/**
 *
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 */
public class Cube3f {
    
    public Point3f center;
    public float l;
    
    /**
     * Creates unit cube at origin [0, 0, 0]
     */
    public Cube3f() {
        this(0.0f, 0.0f, 0.0f, 0.5f);
    }
    
    public Cube3f(float x, float y, float z, float l) {
        this.center = new Point3f(x, y, z);
        this.l = l;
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
    
    public Point3f getMin(Point3f min) {
        float halfL = 0.5f * l;
        return VecmathUtils.setOrClone(min, center.x-halfL, center.y-halfL, center.z-halfL);
    }
    
    public Point3f getMax(Point3f max) {
        float halfL = 0.5f * l;
        return VecmathUtils.setOrClone(max, center.x+halfL, center.y+halfL, center.z+halfL);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final Cube3f other = (Cube3f) obj;
        if (this.center != other.center && (this.center == null || !this.center.equals(other.center))) {
            return false;
        }
        if (Float.floatToIntBits(this.l) != Float.floatToIntBits(other.l)) {
            return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 17 * hash + (this.center != null ? this.center.hashCode() : 0);
        hash = 17 * hash + Float.floatToIntBits(this.l);
        return hash;
    }
    
}
