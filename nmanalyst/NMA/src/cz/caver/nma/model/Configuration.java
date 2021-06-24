/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.model;

import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import javax.vecmath.Vector3f;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 *
 * @author Guest
 * 
 * Adapted from MMTK
 * Configuration of a universe
 * 
 * Configuration instances represent a configuration of a universe, consisting
 * of poistions for all atoms plus the geometry of the universe itself
 * (for example, the cell shape for periodic universes.)
 * 
 */
public class Configuration {
    
    private  Universe universe;
    private List<Vector3f> dataArray = new ArrayList<>();
    private int n = 0;
    // Cell parameters from universe? Boounding box for parallelepipedic universe?
    
    
    
    public Configuration(Universe universe, List<Vector3f> data ) throws IncompleteDataException {
        if (data.isEmpty()) {
//            float[] array = new float[3];
//            Arrays.fill(array, 1F);
//            array[0] = 4F;
//            array[2] = 2F;

            List<Vector3f> arrayVec = new ArrayList<>(universe.getNumberOfPoints());
            arrayVec.stream().forEach((Vector3f n) -> {
                n.set(1F, 2F, 3F);
            });
            this.dataArray = arrayVec;
        } else {
            this.dataArray = data;
            if (data.size() != universe.getNumberOfPoints()) {
                throw new IncompleteDataException();
            }
        }
        this.universe = universe;
        this.n = universe.getNumberOfPoints();
    }
    
    public Configuration conf_add(List<Vector3f> list_vecToAdd) {
        if ( this.dataArray.size() > 0) {
            Stream.concat(this.dataArray.stream(), list_vecToAdd.stream())
                .forEach(elem -> {
                    elem.add(elem);
                });
           return this;
        }
        return null;
    }
    
    public List<Vector3f> getDataArray() {
        return this.dataArray;
    }
    
}
