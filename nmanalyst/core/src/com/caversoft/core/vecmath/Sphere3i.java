package com.caversoft.core.vecmath;

import javax.vecmath.Point3i;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Sphere3i {

    public Point3i center;
    public int r;

    /**
     * Creates unit sphere at origin [0, 0, 0]
     */
    public Sphere3i() {
        this(0, 0, 0, 0);
    }

    public Sphere3i(Sphere3i sphere) {
        this(sphere.center.x, sphere.center.y, sphere.center.z, sphere.r);
    }

    public Sphere3i(Point3i center, int r) {
        this.center = new Point3i(center);
        this.r = r;
    }

    public Sphere3i(int x, int y, int z, int r) {
        this.center = new Point3i(x, y, z);
        this.r = r;
    }

    public boolean contains(Point3i p) {
        Vector3i distance = new Vector3i();
        distance.set(center.x - p.x, center.y - p.y, center.z - p.z);
        return distance.dot(distance) < r * r;
    }
    
     public boolean contains(int x, int y, int z) {
        Vector3i distance = new Vector3i();
        distance.set(center.x - x, center.y - y, center.z - z);
        return distance.dot(distance) < r * r;
    }
}
