package com.caversoft.core.vecmath;

import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;

/**
 *
  * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Line3f {

    public Point3f p;
    public Vector3f v;
    
    public Line3f() {
        p = new Point3f();
        v = new Vector3f();
    }
    
    public Line3f(Point3f p, Vector3f v) {
        set(v, p);
    }
    
    public Point3f getPoint() {
        return new Point3f(p);
    }
    
    public Vector3f getDirection() {
        return new Vector3f(v);
    }
    
    public final void set(Vector3f v, Point3f p) {
        this.v = new Vector3f(v);
        this.p = new Point3f(p);
    }
    
    public float distance(Point3f p) {
        Vector3f p0p = new Vector3f();
        Vector3f p1p = new Vector3f();
        Vector3f cross = new Vector3f();
        p0p.sub(p, this.p);
        p1p.sub(p0p, v);
        cross.cross(p0p, p1p);
        return cross.length() / v.length();
    }
    
}
