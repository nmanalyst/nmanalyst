package com.caversoft.core.vecmath;

import javax.vecmath.Point3f;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Capsule3f {
    
    public Segment3f axis;
    public float r;
    
    public Capsule3f(Point3f p0, Point3f p1, float r) {
        axis = new Segment3f(p0, p1);
        this.r = r;
    }
    
    public boolean contains(Point3f p) {
        return axis.distanceSquared(p) < r * r;
    }
    
}
