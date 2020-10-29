package com.caversoft.core.vecmath;

import javax.vecmath.Point3i;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Line3i {
    
    public Point3i p;
    public Vector3i v;
    
    public Line3i() {
        p = new Point3i();
        v = new Vector3i();
    }
    
    public Line3i(Point3i p, Vector3i v) {
        this.p = new Point3i(p);
        this.v = new Vector3i(v);
    }
    
}
