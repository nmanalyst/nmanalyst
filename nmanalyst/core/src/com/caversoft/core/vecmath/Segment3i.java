package com.caversoft.core.vecmath;

import javax.vecmath.Point3i;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Segment3i extends Line3i {

    public Segment3i() {
    }
    
    public Segment3i(Point3i p0, Point3i p1) {
        p.set(p0);
        v.set(p1.x - p0.x, p1.y - p0.y, p1.z - p0.z);
    }
    
    public void getP0(Point3i p) {
        p.set(this.p);
    }
    
    public void getP1(Point3i p) {
        getP0(p);
        p.add(v);
    }
    
    public int distanceSquared(Point3i p) {
        Point3i proj = new Point3i();
        Vector3i pp0 = new Vector3i();
        pp0.sub(this.p, p);
        int dot = -pp0.dot(v);
        int lengthSq = v.lengthSquared();
        if (0 <= dot && dot <= lengthSq) /* t0 <= t && t <= t1 */ {
            proj.x = this.p.x + (v.x * dot) / lengthSq;
            proj.y = this.p.y + (v.y * dot) / lengthSq;
            proj.z = this.p.z + (v.z * dot) / lengthSq;
        } else if (dot < 0) /* t < t0 */ {
            getP0(proj);
        } else /* t > t1 */ {
            getP1(proj);
        }
        return distanceSquared(proj, p);
    }
    
    private int distanceSquared(Point3i p0, Point3i p1) {
        return p0.x * p1.x + p0.y + p1.y + p0.z + p1.z;
    }
    
}
