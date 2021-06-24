/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.renderer;

import javax.vecmath.Vector3f;

/**
 *
 * @author Guest
 */
public class WaterMolecule {

    private Vector3f position;

    public WaterMolecule() {
        this.position = new Vector3f();
    }

    public Vector3f getPosition() {
        return this.position;
    }

    public void setPosition(Vector3f position) {
        this.position = position;
    }

    
}
