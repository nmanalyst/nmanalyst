package com.caversoft.core.math.geometry.utilities;

import javax.vecmath.Matrix3d;
import javax.vecmath.Matrix3f;
import javax.vecmath.Vector3d;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * Library class with useful vector math (linear algebra) functions.
 */
public final class VectorUtilities {

    /**
     * Rotation around vector v by angle phi.
     *
     * @return rotation matrix
     */
    public static Matrix3d getRotationMatrix(Vector3d v, double phi) {
        Matrix3d m = new Matrix3d();
        m.m00 = Math.cos(phi) + v.x * v.x * (1 - Math.cos(phi));
        m.m01 = v.x * v.y * (1 - Math.cos(phi)) - v.z * Math.sin(phi);
        m.m02 = v.x * v.z * (1 - Math.cos(phi)) + v.y * Math.sin(phi);

        m.m10 = v.y * v.x * (1 - Math.cos(phi)) + v.z * Math.sin(phi);
        m.m11 = Math.cos(phi) + v.y * v.y * (1 - Math.cos(phi));
        m.m12 = v.y * v.z * (1 - Math.cos(phi)) - v.x * Math.sin(phi);

        m.m20 = v.z * v.x * (1 - Math.cos(phi)) - v.y * Math.sin(phi);
        m.m21 = v.z * v.y * (1 - Math.cos(phi)) + v.x * Math.sin(phi);
        m.m22 = Math.cos(phi) + v.z * v.z * (1 - Math.cos(phi));
        return m;
    }

    public static float distance(Vector3f v1, Vector3f v2) {
        return (float) Math.sqrt((v2.x - v1.x) * (v2.x - v1.x) + (v2.y - v1.y) * (v2.y - v1.y) + (v2.z - v1.z) * (v2.z - v1.z));
    }
    
    public static float distance(Vector4f v1, Vector4f v2) {
        return (float) Math.sqrt((v2.x - v1.x) * (v2.x - v1.x) + (v2.y - v1.y) * (v2.y - v1.y) + (v2.z - v1.z) * (v2.z - v1.z));
    }
    
    public static Matrix3f getRotationMatrix(Vector3f v, float phi) {
        return new Matrix3f(getRotationMatrix(new Vector3d(v), phi));
    }

    /**
     * Angle of two vectors.
     */
    public static float getAngle(Vector3f v1, Vector3f v2) {
        return (float) Math.acos(v1.dot(v2) / (v1.length() * v2.length()));
    }
    
    public static Vector3f computeCenter(Vector3f v1, Vector3f v2) {
        return new Vector3f((v1.x + v2.x) / 2, (v1.y + v2.y) / 2, (v1.z + v2.z) / 2);
    }
    
    public static Vector3f computeNormal(Vector3f point, Vector3f v1, Vector3f v2) {
        Vector3f p0 = new Vector3f(point);
        Vector3f p1 = new Vector3f(v1);
        p1.normalize();
        p1.add(point);
        
        Vector3f p2 = new Vector3f(v2);
        p2.normalize();
        p2.add(point);
        
        p1.sub(p0);
        p2.sub(p0);
        
        Vector3f result = new Vector3f();
        result.cross(p1, p2);
        result.normalize();
        
        return result;
    }
    
    public static Vector3f getDirection(Vector3f v1, Vector3f v2) {
        Vector3f result = new Vector3f(v2);
        result.sub(v1);
        
        return result;
    }
    
    
}
