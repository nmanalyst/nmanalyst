package cz.caver.controller.algorithm.mutagenesis;

import com.caversoft.structure.primary.Residue;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;

/**
 * Backbone independent strategy of picking up rotamers from library.
 * 
 * @author Stepan Sovik <author09@nmanalyst.invalid>
 */
public class IndependentStrategy implements RotamerStrategy {

    /**
     * Currently processed rotamer library.
     */
    private RotamerLibrary rotamerLibrary;

    @Override
    public void setRotamerLibrary(RotamerLibrary rotamerLibrary) {
        this.rotamerLibrary = rotamerLibrary;
    }
    
    @Override
    public List<Rotamer> getRotamers(RotamerType rotamerType, Residue position, Map<String, Vector3f> atomPositions) {
        return rotamerLibrary.getRotamersOf(rotamerType);
    }
    
}
