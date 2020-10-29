package cz.caver.controller.algorithm.mutagenesis;

import com.caversoft.structure.primary.Residue;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;

/**
 * Strategy of picking rotamers from library.
 * <<interface>> <<strategy>>
 * 
 * @author Stepan Sovik <author09@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface RotamerStrategy {
    
    /**
     * Sets currently used rotamer library.
     * 
     * @param rotamerLibrary Given rotamer library
     */
    void setRotamerLibrary(RotamerLibrary rotamerLibrary);
    
    /**
     * Picks up rotamers from rotamer library for given rotamer type and residue
     * position.
     * 
     * @param rotamerType Given rotamer type
     * @param position Position of mutated residue in molecule
     * @param atomPositions Atom positions of mutated residue in molecule
     * 
     * @return List of suitable rotamers
     */
    List<Rotamer> getRotamers(RotamerType rotamerType, Residue position, Map<String, Vector3f> atomPositions);
    
}
