package com.caversoft.core.vecmath;

import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Segment3f extends Line3f {
    
    public float t0 = 0.0f;
    public float t1 = 1.0f;
    
    public Segment3f() {
    }
    
    public Segment3f(Segment3f s) {
        p.set(s.p);
        v.set(s.v);
        t0 = s.t0;
        t1 = s.t1;
    }
    
    public Segment3f(Point3f p0, Point3f p1) {
        set(p0, p1);
    }
    
    public Point3f getP0(Point3f p) {
        p = VecmathUtils.setOrClone(p, this.p);
        p.x += t0 * v.x;
        p.y += t0 * v.y;
        p.z += t0 * v.z;
        return p;
    }
    
    public Point3f getP1(Point3f p) {
        p = VecmathUtils.setOrClone(p, this.p);
        p.x += t1 * v.x;
        p.y += t1 * v.y;
        p.z += t1 * v.z;
        return p;
    }
    
    public Point3f getPoint(float t, Point3f p) {
        p = VecmathUtils.setOrClone(p, this.p);
        p.x += (t0 + t) * v.x;
        p.y += (t0 + t) * v.y;
        p.z += (t0 + t) * v.z;
        return p;
    }
    
    @Override
    public float distance(Point3f p) {
        Vector3f pp0 = new Vector3f();
        pp0.sub(this.p, p);
        float t = -pp0.dot(v) / v.lengthSquared();
        float d;
        if (t0 <= t && t <= t1) {
            d = getPoint(t, null).distance(p);
        } else if (t < t0) {
            d = this.p.distance(p);
        } else /* t > t1 */ {
            d = getP1(null).distance(p);
        }
        return d;
    }
    
    public float distanceSquared(Point3f p) {
        Vector3f pp0 = new Vector3f();
        pp0.sub(this.p, p);
        float t = -pp0.dot(v) / v.lengthSquared();
        float d;
        if (t0 <= t && t <= t1) {
            d = getPoint(t, null).distanceSquared(p);
        } else if (t < t0) {
            d = this.p.distanceSquared(p);
        } else /* t > t1 */ {
            d = getP1(null).distanceSquared(p);
        }
        return d;
    }

    public void set(Point3f p0, Point3f p1) {
        p.set(p0);
        v.set(p1.x-p0.x, p1.y-p0.y, p1.z-p0.z);
        t1 = v.length();
        v.normalize();
    }
    
    public float length() {
        return t1 - t0;
    }
    
}
