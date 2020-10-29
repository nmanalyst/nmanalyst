/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.controller.algorithm.volume;

import com.caversoft.structure.Structure;
import cz.caver.caver2.utils.BoundingBox;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class VolumeGrid {
    public int sizeX = 10, sizeY = 10, sizeZ = 10;
    public Vector3f center = new Vector3f();
    private List<VolumeCell> cells = new ArrayList<>(); 
    
    public VolumeGrid(int sizeX, int sizeY, int sizeZ) {
        
    }
    
    public void compute(Structure structure) {
        BoundingBox bb = new BoundingBox(100);
        List<Vector4f> spheres = new ArrayList<>();
        
        bb.find(spheres);
        double[] box = bb.getBestBox();
        
        float cellWidth = (float)box[0] / this.sizeX;
        float cellHeight = (float)box[0] / this.sizeY;
        float cellDepth = (float)box[0] / this.sizeZ;
        
        // TODO:
    }
    
    public void addCell(VolumeCell cell) {
        this.cells.add(cell);
    }
    
    public List<VolumeCell> getCells() {
        return this.cells;
    }
    
}
