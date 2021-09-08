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
