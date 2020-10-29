package com.caversoft.core.math.geometry.utilities;

import javax.vecmath.Vector3f;

/**
 * Class representing a ray casted to the scene.
 */
public class Ray {

    protected Vector3f origin;
    protected Vector3f direction;

    public Ray() {
        origin = new Vector3f(0, 0, 0);
        direction = new Vector3f(0, 0, 0);
    }

    public Ray(Vector3f origin, Vector3f direction) {
        this.origin = origin;
        this.direction = direction;
    }

    public Vector3f getOrigin() {
        return origin;
    }

    public Vector3f getDirection() {
        return direction;
    }

    public void setOrigin(Vector3f origin) {
        this.origin = origin;
    }

    public void setDirection(Vector3f direction) {
        this.direction = direction;
    }

    /*public void TransformWith(Matrix4f _m)
     {
     _m.transform(origin);//transformuje ako normalu, teda zahadzuje poziciu
    
     origin.x+=_m.m30;
     origin.y+=_m.m31;
     }*/
}
