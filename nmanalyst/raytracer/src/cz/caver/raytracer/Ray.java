/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.raytracer;

import cz.caver.raytracer.utils.Vector3D;



/**
 *
 * @author ferco
 */
public class Ray {
    
    private Vector3D origin;
    private Vector3D direction;
    private int color;
    private Intersection intersection;
    
    public Ray(Vector3D origin, Vector3D direction){
        
        this.origin = origin;
        this.direction = direction;
        this.color = 0;
    
    }

    public Vector3D getOrigin() {
        return origin;
    }

    public Vector3D getDirection() {
        return direction;
    }

    public int getColor() {
        return color;
    }

    public Intersection getIntersection() {
        return intersection;
    }

    public void setIntersection(Intersection intersection) {
        this.intersection = intersection;
    }

    public void setColor(int color) {
        this.color = color;
    }
    
    
    
}
