package cz.caver.gui.pick;

import com.caversoft.structure.primary.Atom;

/**
 * Atom picker Swing component. Provides text and mouse UI for atom selection.
 * The picker is supposed to be used with {@link StructureElementPickManager}.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class AtomPicker extends StructureElementPicker<Atom> {
    
    public AtomPicker() {
        super(Atom.class);
    }

    @Override
    protected String getIdentifier(Atom element) {
        return element.getChain().getIdentifier() + ":" + element.getSerialNumber() + element.getName();
    }
    
}
