/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */

package cz.caver.raytracer.primitive;

import cz.caver.raytracer.utils.Vector3D;
import java.awt.Color;

/**
 *
 * @author ferco
 * Trida reprezentuje material objektu, jeho marvu a odrazivost
 */
public class Material {

    //deklarace promennzch
    private int color;
    private Vector3D ambient;
    private Vector3D diffuse;
    private Vector3D specular;


    /**
     *Konstruktor s parametrem barvy
     *@param color barva materialu
     */
    public Material(int color, Vector3D ambient, Vector3D diffuse, Vector3D specular){

        this.color = color;
        this.ambient = new Vector3D(new Color(color).getRed(), new Color(color).getGreen(), new Color(color).getBlue());
        this.diffuse = diffuse;
        this.specular = new Vector3D(255,255,255);
    }

    public int getColor() {
        return color;
    }

    public void setColor(int color) {
        this.color = color;
    }

    public Vector3D getAmbient() {
        return ambient;
    }

    public void setAmbient(Vector3D ambient) {
        this.ambient = ambient;
    }

    public Vector3D getDiffuse() {
        return diffuse;
    }

    public void setDiffuse(Vector3D diffuse) {
        this.diffuse = diffuse;
    }

    public Vector3D getSpecular() {
        return specular;
    }

    public void setSpecular(Vector3D specular) {
        this.specular = specular;
    }

    

}
