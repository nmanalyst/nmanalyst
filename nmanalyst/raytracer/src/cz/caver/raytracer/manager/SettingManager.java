/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.raytracer.manager;

import cz.caver.raytracer.utils.Vector3D;

/**
 *
 * @author ferco
 * Class that stores all settings needed for ray tarcer
 */
public class SettingManager {
    
    private int width;
    private int height;
    private Vector3D cameraPosition;
    private double cameraDirection;
    private int fov;
    private double shadow;
    private int aa;
    

    public SettingManager() {
        this.width = 640;
        this.height = 480;
        this.cameraPosition = new Vector3D(0, 0, 10);
        this.fov = 60;
        this.shadow = 0.5;
        this.aa = 1;
        this.cameraDirection = 1;
    }

    public double getCameraDirection() {
        return cameraDirection;
    }

    public void setCameraDirection(double cameraDirection) {
        this.cameraDirection = cameraDirection;
    }

    
    
    public double getShadow() {
        return shadow;
    }

    public void setShadow(double shadow) {
        this.shadow = shadow;
    }

    
    public int getFov() {
        return fov;
    }

    public void setFov(int fov) {
        this.fov = fov;
    }

    
    public Vector3D getCameraPosition() {
        return cameraPosition;
    }

    public void setCameraPosition(Vector3D cameraPosition) {
        this.cameraPosition = cameraPosition;
    }

    public int getAa() {
        return aa;
    }

    public void setAa(int aa) {
        this.aa = aa;
    }

    
    
    public int getWidth() {
        return width;
    }

    public void setWidth(int width) {
        this.width = width;
    }

    public int getHeight() {
        return height;
    }

    public void setHeight(int height) {
        this.height = height;
    }
    
    
    
    
}
