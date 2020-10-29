/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.controller.algorithm.collisions;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class CollisionExample {
    
    public static Set<Collision> solveCollision(Structure structure, Residue residue, int frameId) {
        CollisionStructure collisionStructure = new CollisionStructure(structure);
        
        return collisionStructure.getCollisions(residue, frameId);        
    }
    
    public static List<List<Integer>> getIntersectionLists(Set<Collision> collisions) {
        List<Integer> list1 = new ArrayList<>();
        List<Integer> list2 = new ArrayList<>();
        List<List<Integer>> res = new ArrayList<>();

        for (Collision c : collisions) {            
            list1.add(c.getArrayAtoms()[0].getSerialNumber());
            list2.add(c.getArrayAtoms()[1].getSerialNumber());
        }

        res.add(list1);
        res.add(list2);
        return res;
    }
    
}
