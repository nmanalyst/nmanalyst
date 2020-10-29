/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.raytracer.primitive;

import cz.caver.raytracer.utils.Vector3D;

/**
 *
 * @author ferco
 */
public class Light {
    
    private Vector3D position;
    private int color;

    public Light(Vector3D position, int color) {
        this.position = position;
        this.color = color;
    }
    
   
    
    public Vector3D getPosition() {
        return position;
    }

    public void setPosition(Vector3D position) {
        this.position = position;
    }

    public int getColor() {
        return color;
    }

    public void setColor(int color) {
        this.color = color;
    }
    
    
    
}
