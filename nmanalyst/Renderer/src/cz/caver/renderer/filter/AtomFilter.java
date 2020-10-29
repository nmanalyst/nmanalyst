package cz.caver.renderer.filter;

import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import java.util.function.Predicate;

/**
 * Specific atom filters.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public enum AtomFilter implements Predicate<Atom> {
    
    AMINO_ACID,
    HYDROGEN,
    WATER,
    LIGAND;

    @Override
    public boolean test(Atom a) {
        Residue r = a.getResidue();
        switch (this) {
            case AMINO_ACID:
                return r.isAminoAcid();
            case HYDROGEN:
                return a.isHydrogen();
            case WATER:
                return r.isSolvent();
            case LIGAND:
                return !r.isAminoAcid() && !r.isNucleobase() && !r.isSolvent();
            default:
                throw new UnsupportedOperationException("test not implemented yet");
        }
    }
    
}
