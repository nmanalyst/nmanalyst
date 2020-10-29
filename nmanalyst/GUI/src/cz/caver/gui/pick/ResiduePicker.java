package cz.caver.gui.pick;

import com.caversoft.structure.primary.Residue;

/**
 * Residue picker Swing component. Provides text and mouse UI for residue
 * selection. The picker is supposed to be used with
 * {@link StructureElementPickManager}.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class ResiduePicker extends StructureElementPicker<Residue> {
    
    public ResiduePicker() {
        super(Residue.class);
    }
    
    public Residue getResidue() {
        return getElement();
    }
    
    public void setResidue(Residue residue) {
        setElement(residue);
    }
    
    public void clearResidue() {
        setElement(null);
    }
    
    @Override
    protected String getIdentifier(Residue element) {
        return element.getChainSequenceIdef();
    }
    
}
