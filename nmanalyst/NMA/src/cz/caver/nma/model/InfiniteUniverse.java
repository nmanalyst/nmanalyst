/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.model;

import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 *
 * @author Guest
 * Unbound and nonperiodic universe
 */
public class InfiniteUniverse extends Universe {
    
    private List<Vector3f> geometry;
    private List<Vector3f> geometry_data;
    private int geometry_data_length;
    private int is_periodic;
    private int is_orthogonal;
    
    
    public InfiniteUniverse() throws IncompleteDataException{
        super();
        createSpec();
    }
    
    private void createSpec(){
        this.geometry = new ArrayList<>();
        this.geometry_data_length = 0;
        this.is_periodic = 0;
        this.is_orthogonal = 0;
    }
    
    public Vector3f distance_vector_1(Vector3f d, Vector3f r1, Vector3f r2) {
        d.x = r2.x - r1.x;
        d.y = r2.y - r1.y;
        d.z = r2.z - r1.z;
        return d;
    }
}
