/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.renderer.selection;

import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;

/**
 *
 * @author Michal Pavelka
 */
public abstract class Volume {
    public abstract void transform(Matrix4f matrix);
    
    public boolean containsAtomInclusive(Atom atom) {
        return containsSphereInclusive(atom.getFirstSnapshotPosition(),  Chemistry.getElementVDWRadius(atom));
    }

    public boolean containsAtomExclusive(Atom atom) {
        return containsSphereExclusive(atom.getFirstSnapshotPosition(), Chemistry.getElementVDWRadius(atom));
    }

    public boolean containsResidueInclusive(Residue residue) {
        for(Atom atom : residue.getAtoms()) {
            if(containsAtomExclusive(atom)) {
                return true;
            }
        }
        return false;
    }

    public boolean containsResidueExclusive(Residue residue) {
        for(Atom atom : residue.getAtoms()) {
            if(!containsAtomExclusive(atom)) {
                return false;
            }
        }
        return true;
    }

    public boolean containsChainInclusive(Chain chain) {
       for(Residue residue : chain.getResidues()) {
            if(containsResidueInclusive(residue)) {
                return true;
            }
        }
        return false;
    }

    public boolean containsChainExclusive(Chain chain) {
        for(Residue residue : chain.getResidues()) {
            if(!containsResidueExclusive(residue)) {
                return false;
            }
        }
        return true;
    }  
    
    public abstract boolean containsSphereInclusive(Vector3f center, float radius);
    public abstract boolean containsSphereExclusive(Vector3f center, float radius);
}
