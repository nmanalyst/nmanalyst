/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.renderer.selection;

import javax.vecmath.Matrix4f;
import javax.vecmath.Point3f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 *
 * @author Michal Pavelka
 */
public class Sphere extends Volume{
    private Vector4f center;
    private float radius;
    
    public Sphere() {
        center = new Vector4f(0.0f, 0.0f, 0.0f, 1.0f);
        radius = 0.5f;
    }
    
    public Sphere(Vector3f center, float radius) {
        this.center = new Vector4f(center);
        this.center.w = 1.0f;
        this.radius = radius;
    }

    @Override
    public void transform(Matrix4f matrix) {
        matrix.transform(center);
    }
    
    @Override
    public boolean containsSphereInclusive(Vector3f center, float radius) {
        Point3f p1 = new Point3f(this.center.x, this.center.y, this.center.z);
        Point3f p2 = new Point3f(center.x, center.y, center.z);
        float distance = p1.distance(p2);
        if(distance <= this.radius) {
            return true;
        }
        return false;
    }
    
    @Override
    public boolean containsSphereExclusive(Vector3f center, float radius) {
        Vector3f pos = new Vector3f(this.center.x, this.center.y, this.center.z);
        pos.sub(center);
        float distance = pos.length();
        if(distance <= this.radius-radius) {
            return true;
        }
        return false;
    }
    
}
