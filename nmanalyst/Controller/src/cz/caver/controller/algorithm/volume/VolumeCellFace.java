/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.controller.algorithm.volume;

import cz.caver.caver2.math.VectorMath;
import javax.vecmath.Vector3f;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class VolumeCellFace {
    private Vector3f[] points = new Vector3f[4];
    private Vector3f normal;
    
    public VolumeCellFace(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3) {
        this.points[0] = p0;
        this.points[1] = p1;
        this.points[2] = p2;
        this.points[3] = p3;
        
        this.computePerpendicularNormal();
    }
    
    public Vector3f getNormal() {
        return this.normal;
    }
    
    private void computePerpendicularNormal() {
        this.normal = new Vector3f(1.0f, 0.0f, 0.0f);
    }
    
    public Vector3f getPoint(int index) {
        return this.points[index];
    }
}
