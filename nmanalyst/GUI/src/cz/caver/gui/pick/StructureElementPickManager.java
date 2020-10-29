package cz.caver.gui.pick;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.gui.structure.sequence.SequencePickListener;
import cz.caver.gui.structure.sequence.SequenceTopComponent;
import cz.caver.renderer.pick.PickListener;
import cz.caver.renderer.pick.PickManager;
import cz.caver.renderer.pick.PickMode;
import cz.caver.renderer.pick.PickResult;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.WindowManager;

/**
 * TODO comment
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = StructureElementPickManager.class)
public class StructureElementPickManager {

    /**
     * Structure controller.
     */
    private StructureController structureController;
    /**
     * Pick manager.
     */
    private PickManager pickManager;
    /**
     * Sequence window.
     */
    private SequenceTopComponent sequenceTopComponent;
    /**
     * Picker group. Only one picker can be active
     */
    private StructureElementPicker<?> activePicker;
    
    public StructureElementPickManager() {
        structureController = Lookup.getDefault().lookup(StructureController.class);
        
        pickManager = Lookup.getDefault().lookup(PickManager.class);
        pickManager.addPickListener(new PickListener() {
            @Override
            public void pickModeChanged(PickMode mode) {
                // nothing
            }

            @Override
            public void itemPicked(PickResult result) {
                structureItemPicked(result);
            }
        });
        
        // needs to be called delayed since constructor is called from Installer
        WindowManager.getDefault().invokeWhenUIReady(() -> {
            sequenceTopComponent = (SequenceTopComponent) WindowManager.getDefault()
                    .findTopComponent(SequenceTopComponent.ID);
            sequenceTopComponent.addSequencePickListener(new SequencePickListener() {
                @Override
                public void chainPicked(Chain chain) {
                    // TODO
                }

                @Override
                public void residuePicked(Residue residue) {
                    sequenceResiduePicked(residue);
                }
            });
        });
    }
    
    public void addStructureElementPicker(StructureElementPicker<?> picker) {
        // add listeners
        picker.addIdentifierTextFieldActionListener(e -> {
            identifierTextFieldActionPerformed(picker);
        });
        
        picker.addPickButtonActionListener(e -> {
            pickButtonActionPerformed(picker);
        });
    }
    
    public void startPick(StructureElementPicker<?> picker) {
        // update active picker
        if (activePicker != null) {
            activePicker.setPickButtonSelected(false);
        }
        activePicker = picker;
        // TODO clear focus
        activePicker.setPickButtonSelected(true);
        // disable selection
        pickManager.setPickMode(PickMode.ATOM);
        pickManager.getStructurePicker().setEnabled(false);
        pickManager.getTunnelPicker().setEnabled(false);
        sequenceTopComponent.setSelectionEnabled(false);
    }
    
    public boolean isPickActive() {
        return activePicker != null;
    }
    
    public void finishPick() {
        // disable picking
        activePicker.setPickButtonSelected(false);
        activePicker = null;
        
        // enable selection
        pickManager.getStructurePicker().setEnabled(true);
        pickManager.getTunnelPicker().setEnabled(true);
        sequenceTopComponent.setSelectionEnabled(true);
    }
    
    private void structureItemPicked(PickResult result) {
        if (activePicker == null
                || (result.getType() != PickResult.ATOM && result.getType() != PickResult.NOTHING)) {
            return;
        }
        
        if (result.getType() == PickResult.ATOM) {
            Atom atom = (Atom) result.getItem();
            
            // filter by structure
            Structure structure = activePicker.getStructureFilter();
            if (structure == null || atom.getStructure().equals(structure)) {
                if (activePicker instanceof AtomPicker) {
                    setPickerElement((AtomPicker) activePicker, atom, null);
                } else if (activePicker instanceof ResiduePicker) {
                    setPickerElement((ResiduePicker) activePicker, atom.getResidue(), null);
                }
            } else {
                // atom from different structure was picked
                clearPickerElement(activePicker);
            }
        } else { // result.getType() == PickResult.NOTHING
            clearPickerElement(activePicker);
        }
        
        finishPick();
    }
    
    private void sequenceResiduePicked(Residue residue) {
        if (activePicker == null
                || !(activePicker instanceof ResiduePicker)) {
            return;
        }
        
        // filter by structure
        Structure structure = activePicker.getStructureFilter();
        if (structure == null || residue.getStructure().equals(structure)) {
            setPickerElement((ResiduePicker) activePicker, residue, null);
        }
        
        finishPick();
    }
    
    private void identifierTextFieldActionPerformed(StructureElementPicker<?> picker) {
        String identifier = picker.getIdentifierText();
        if (identifier.isEmpty()) {
            clearPickerElement(picker);
            return;
        }
        
        // consider structure filter
        Structure structure = picker.getStructureFilter();
        if (structure == null) {
            structure = structureController.getFirstActiveStructure();
        }
        
        if (picker instanceof AtomPicker) {
            Atom atom = structure.findAtom(identifier);
            setPickerElement((AtomPicker) picker, atom, identifier);
        } else if (picker instanceof ResiduePicker) {
            Residue residue = structure.findResidue(identifier);
            setPickerElement((ResiduePicker) picker, residue, identifier);
        }
    }
    
    private void clearPickerElement(StructureElementPicker<?> picker) {
        picker.setElement(null);
        picker.setIdentifierTextBackground(StructureElementPicker.EMPTY_BACKGROUND);
    }
    
    private <E extends StructureElement> void setPickerElement(StructureElementPicker<E> picker, E element, String identifier) {
        if (element != null) {
            picker.setElement(element);
            picker.setIdentifierTextBackground(StructureElementPicker.VALID_BACKGROUND);
        } else {
            picker.setElement(null);
            if (identifier != null) {
                picker.setIdentifierText(identifier);
                picker.setIdentifierTextBackground(StructureElementPicker.INVALID_BACKGROUND);
            } else {
                picker.setIdentifierTextBackground(StructureElementPicker.EMPTY_BACKGROUND);
            }
        }
    }
    
    private void pickButtonActionPerformed(StructureElementPicker<?> picker) {
        if (picker.isPickButtonSelected()) {
            startPick(picker);
        } else {
            activePicker = null;
            // enable selection
            pickManager.getStructurePicker().setEnabled(true);
            pickManager.getTunnelPicker().setEnabled(true);
            sequenceTopComponent.setSelectionEnabled(true);
        }
    }
    
}
