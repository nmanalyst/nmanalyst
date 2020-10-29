/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.renderer.selection;

import com.caversoft.core.math.geometry.utilities.Ray;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 *
 * @author Michal Pavelka
 */
public class SelectionRay extends Ray {
    
    private Vector3f originalPos = null;
    private Vector3f originalDir = null;
    
    public SelectionRay(Vector3f position, Vector3f direction) {
        super(position, direction);        
        
        originalPos = new Vector3f(origin);
        originalDir = new Vector3f(direction);
    }
    
    public void transform(Matrix4f matrix) {
        Vector4f pos = new Vector4f(origin);
        pos.w = 1.0f;
        
        matrix.transform(pos);
        matrix.transform(direction);
        
        origin.x = pos.x;
        origin.y = pos.y;
        origin.z = pos.z;
    }
    
    public Vector3f getOriginalPosition() {
        return this.originalPos;
    }
    
    public Vector3f getOriginalDirection() {
        return this.originalDir;
    }
    
    public Atom findClosestAtom(List<Atom> atoms, Float distance) {
        Atom closestAtom = null;
        float minDistance = Float.MAX_VALUE;
        
        for(Atom atom : atoms) {
            Vector3f intersect = sphereIntersection(atom.getPosition(0), Chemistry.getElementVDWRadius(atom));
            //no intersection
            if(intersect == null) {
                continue;
            }
            //subtract position from intersect, so the length of the vector is distance between camera and atom
            intersect.sub(origin);
            float distanceToAtom = intersect.length();
            if(distanceToAtom < minDistance) {
                closestAtom = atom;
                minDistance = distanceToAtom;
            }
        }
        
        if(closestAtom != null) {
            distance = minDistance;
            return closestAtom;
        }
        return null;
    }
    
    public Set<Atom> findAtoms(Collection<Atom> atoms) {
        Set<Atom> selected = new HashSet<>();
        float minDistance = Float.MAX_VALUE;
        
        for(Atom atom : atoms) {
            Vector3f intersect = sphereIntersection(atom.getPosition(), Chemistry.getElementVDWRadius(atom));
            //no intersection
            if(intersect == null) {
                continue;
            }
            //subtract position from intersect, so the length of the vector is distance between camera and atom
            intersect.sub(origin);
            float distanceToAtom = intersect.length();
            if(distanceToAtom < minDistance) {
                selected.add(atom);
            }
        }
        
        return selected;
    }
    
    public Residue findClosestResidue(List<Residue> residues, Float distance) {
        Residue closestResidue = null;
        Float minDistance = Float.MAX_VALUE;
        
        for(Residue residue : residues) {
            Float distanceToResidue = new Float(0.0f);
            if(findClosestAtom(residue.getAtoms(), distanceToResidue) != null) {
                if(distanceToResidue < minDistance) {
                    minDistance = distanceToResidue;
                    closestResidue = residue;
                }
            }
        }
        
        if(closestResidue != null) {
            distance = minDistance;
            return closestResidue;
        }
        return null;
    }
    
    public Chain findClosestChain(List<Chain> chains, Float distance) {
        Chain closestChain = null;
        Float minDistance = Float.MAX_VALUE;
        
        for(Chain chain : chains) {
            Float distanceToChain = new Float(0.0f);
            if(findClosestResidue(chain.getResidues(), distanceToChain) != null) {
                if(distanceToChain < minDistance) {
                    minDistance = distanceToChain;
                    closestChain = chain;
                }
            }
        }
        
        if(closestChain != null) {
            distance = minDistance;
            return closestChain;
        }
        return null;
    }
    
    public Vector3f sphereIntersection(Vector3f center, float radius) {
        Vector3f v = new Vector3f(center);
        v.sub(origin);
        //is sphere is in front of the ray
        if(v.dot(direction) > 0.0f) {
            //centerProj is projection of center of atom to ray
            Vector3f puv = new Vector3f(direction);
            puv.scale(v.dot(direction));
            Vector3f cp = new Vector3f(origin);
            cp.add(puv);
            //toCenterProj is vector between center of atom and centerProj
            Vector3f q = new Vector3f(cp);
            q.sub(center);
            float length = q.length();
            //if length is lesser or equal to radius than there is intersection to sphere
            if(length <= radius) {
                //computing of pyth equation
                float a = radius;
                float b = length;
                float c = (float) Math.sqrt(a*a - b*b);
                //we dont need centerProj anymore
                float di = puv.length()-c;
                
                Vector3f intersection = new Vector3f(origin);
                Vector3f offset = new Vector3f(direction);
                offset.scale(di);
                intersection.add(offset);
                return intersection;
            }            
        }
        return null;
    }
    
}
