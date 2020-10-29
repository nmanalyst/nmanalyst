/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.controller.info;

import cz.caver.controller.selection.SelectionController;
import com.caversoft.structure.primary.Residue;
import org.openide.util.Lookup;

/**
 *
 * @author ondra
 */
public class ResidueLabel extends ItemLabel {

    private Residue residue = null;

    public Residue getResidue() {
        return residue;
    }

    public void setResidue(Residue residue) {
        this.residue = residue;
    }
    
    /**
     * Creates new form ResidueLabel
     */
    public ResidueLabel(int id, Residue residue) {
        super(id);
        
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        this.residue = residue;
        
        this.itemLBL.setText(id + " - " + residue.getIdentifier());
    }

    /**
     * 
     */
    @Override
    public void select() {
        super.select();
        
        this.selectionController.select(this.residue);
    }
    
    /**
     * 
     */
    @Override
    public void deselect() {
        super.deselect();
        
        this.selectionController.deselect(this.residue);
    }
        
}
