/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.gui.selection;

import com.caversoft.configuration.Configuration;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.renderer.pick.PickManager;
import cz.caver.renderer.selection.Volume;
import java.util.Map;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 *
 * @author Michal Pavelka <author14@nmanalyst.invalid>
 */
public class VolumeSelection {
    protected boolean inclusive;
    protected boolean additive;
    protected Vector3f position;
    
    private Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
    private SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
    private PickManager pickManager = Lookup.getDefault().lookup(PickManager.class);
    
    public void VolumeSelection() {    
        inclusive = true;
        additive = true;
    }
    
    public void selectAllEntitiesInVolume(Map<Structure, Volume> structures) {
        inclusive = (Boolean)configuration.getParameter(SelectionTopComponent.INCLUSIVE_MODE);
        additive = (Boolean)configuration.getParameter(SelectionTopComponent.ADDITIVE_MODE);
        
        switch(pickManager.getPickMode()) {
            case ATOM:
                selectAllAtomsInVolume(structures);
                break;
            case RESIDUE:
                selectAllResiduesInVolume(structures);
                break;
            case CHAIN:
                selectAllChainsInVolume(structures);
        }
    }
    
    public void selectAllAtomsInVolume(Map<Structure, Volume> structures) {     
        for(Structure structure : structures.keySet()) {
            Volume volume = structures.get(structure);
            for(Atom atom : structure.getAtoms()) {
                Atom selectedAtom = null;
                if(inclusive) {
                    if(volume.containsAtomInclusive(atom)) {
                        selectedAtom = atom;
                    }
                } else {
                    if(volume.containsAtomExclusive(atom)) {
                        selectedAtom = atom;
                    }
                }
                if(selectedAtom != null) {
                    if(additive) {
                        for(GlobalSelection selection : selectionController.getActiveSelections()) {
                            selection.select(selectedAtom);
                        }
                    } else {
                        for(GlobalSelection selection : selectionController.getActiveSelections()) {
                            selection.deselect(selectedAtom);
                        }
                    }
                }
            }
        }
    }
    
     public void selectAllResiduesInVolume(Map<Structure, Volume> structures) {
        for(Structure structure : structures.keySet()) {
            Volume volume = structures.get(structure);
            for(Residue residue : structure.getResidues()) {
                Residue selectedResidue = null;
                if(inclusive) {
                    if(volume.containsResidueInclusive(residue)) {
                        selectedResidue = residue;
                    }
                } else {
                    if(volume.containsResidueExclusive(residue)) {
                        selectedResidue = residue;
                    }
                }
                if(selectedResidue != null) {
                    if(additive) {
                        for(GlobalSelection selection : selectionController.getActiveSelections()) {
                            selection.select(selectedResidue);
                        }
                    } else {
                        for(GlobalSelection selection : selectionController.getActiveSelections()) {
                            selection.deselect(selectedResidue);
                        }
                    }
                }
            }
        }
    }
     
     public void selectAllChainsInVolume(Map<Structure, Volume> structures) {
        for(Structure structure : structures.keySet()) {
            Volume volume = structures.get(structure);
            for(Chain chain : structure.getChains()) {
                Chain selectedChain = null;
                if(inclusive) {
                    if(volume.containsChainInclusive(chain)) {
                        selectedChain = chain;
                    }
                } else {
                    if(volume.containsChainExclusive(chain)) {
                        selectedChain = chain;
                    }
                }
                if(selectedChain != null) {
                    if(additive) {
                        for(GlobalSelection selection : selectionController.getActiveSelections()) {
                            selection.select(selectedChain);
                        }
                    } else {
                        for(GlobalSelection selection : selectionController.getActiveSelections()) {
                            selection.deselect(selectedChain);
                        }
                    }
                }
            }
        }
     }
}
