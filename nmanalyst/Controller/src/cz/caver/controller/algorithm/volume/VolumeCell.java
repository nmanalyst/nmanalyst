/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.controller.algorithm.volume;

import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class VolumeCell {

    private float opacity = 0f;
    private int index = 0;
    private Vector3f size = new Vector3f();
    private Vector3f center = new Vector3f();
    private int score = 0;

    public VolumeCell(Vector3f center, Vector3f size, float opacity) {
        this.center = center;
        this.size = size;
        this.opacity = opacity;
    }

    public List<VolumeCellFace> getFaces() {
        List<VolumeCellFace> faces = new ArrayList<>();

        float sx = size.x / 2;
        float sy = size.y / 2;
        float sz = size.z / 2;
        
        Vector3f p0 = new Vector3f(center.x - sx, center.y - sy, center.z - sz);
        Vector3f p1 = new Vector3f(center.x + sx, center.y - sy, center.z - sz);
        Vector3f p2 = new Vector3f(center.x + sx, center.y + sy, center.z - sz);
        Vector3f p3 = new Vector3f(center.x - sx, center.y + sy, center.z - sz);
        Vector3f p4 = new Vector3f(center.x - sx, center.y - sy, center.z + sz);
        Vector3f p5 = new Vector3f(center.x + sx, center.y - sy, center.z + sz);
        Vector3f p6 = new Vector3f(center.x + sx, center.y + sy, center.z + sz);
        Vector3f p7 = new Vector3f(center.x - sx, center.y + sy, center.z + sz);

        faces.add(new VolumeCellFace(p0, p1, p2, p3));
        faces.add(new VolumeCellFace(p4, p5, p6, p7));
        faces.add(new VolumeCellFace(p1, p0, p4, p5));
        faces.add(new VolumeCellFace(p2, p1, p5, p6));
        faces.add(new VolumeCellFace(p3, p2, p6, p7));
        faces.add(new VolumeCellFace(p0, p3, p7, p4));
        
        return faces;
    }

    public Vector3f getSize() {
        return this.size;
    }

    public void setSize(Vector3f size) {
        this.size = size;
    }

    public int getIndex() {
        return this.index;
    }

    public void setOpacity(float opacity) {
        this.opacity = opacity;
    }

    public float getOpacity() {
        return this.opacity;
    }

    public void incrementScore() {
        this.score++;
    }

    public int getScore() {
        return this.score;
    }
}
