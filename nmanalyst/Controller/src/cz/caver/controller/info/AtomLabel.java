/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.controller.info;

import com.caversoft.structure.primary.Atom;

/**
 *
 * @author ondra
 */
public class AtomLabel extends ItemLabel {

    
    private Atom atom = null;

    public Atom getAtom() {
        return atom;
    }

    public void setAtom(Atom atom) {
        this.atom = atom;
    }
    
    /**
     * Creates new form ResidueLabel
     */
    public AtomLabel(int id, Atom atom) {        
        super(id);
        
        this.atom = atom;
        
        this.itemLBL.setText(id + " - " + atom.getName());        
    }
    
    /**
     * 
     */
    @Override
    public void select() {
        super.select();
        
        this.selectionController.select(this.atom);
    }
    
    /**
     * 
     */
    @Override
    public void deselect() {
        super.deselect();
        
        this.selectionController.deselect(this.atom);
    }

}
