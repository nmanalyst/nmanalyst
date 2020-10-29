package com.caversoft.core.vecmath;

import javax.vecmath.Point3i;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Capsule3i {
    
    public Segment3i axis;
    public int r;

    public Capsule3i() {
        this.axis = new Segment3i();
    }
    
    public Capsule3i(Point3i p0, Point3i p1, int r) {
        axis = new Segment3i(p0, p1);
        this.r = r;
    }
    
    public boolean contains(Point3i p) {
        return axis.distanceSquared(p) < r * r;
    }
    
}
