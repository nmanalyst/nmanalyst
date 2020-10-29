package com.caversoft.core.vecmath;

import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Box3f {
    
    public Point3f min;
    public Point3f max;

    public Box3f() {
        min = new Point3f();
        max = new Point3f();
    }
    
    public Box3f(Point3f min, Point3f max) {
        this.min = min;
        this.max = max;
    }

    public Point3f getMin() {
        return min;
    }

    public Point3f getMax() {
        return max;
    }
    
    public void set(Point3f min, Point3f max) {
        this.min.set(min);
        this.max.set(max);
    }
    
    public Point3f getCenter() {
        Point3f center = new Point3f();
        center.add(min, max);
        center.scale(0.5f);
        return center;
    }
    
    public Vector3f getSize() {
        Vector3f size = new Vector3f();
        size.sub(max, min);
        return size;
    }
    
}
