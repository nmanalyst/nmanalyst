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
import cz.caver.renderer.selection.SelectionRay;
import java.util.Map;
import javax.swing.JOptionPane;
import org.openide.util.Lookup;

/**
 *
 * @author Michal Pavelka
 */
public class PickingSelection {
    
    private Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
    private SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
    private PickManager pickManager = Lookup.getDefault().lookup(PickManager.class);
    
    public void selectClosestEntity(Map<Structure, SelectionRay> rays) {
        
        switch(pickManager.getPickMode()) {            
            case ATOM:
                selectClosestAtom(rays);
                break;
            case RESIDUE:
                selectClosestResidue(rays);
                break;
            case CHAIN:
                selectClosestChain(rays);
        }
    }
    
    private void selectClosestAtom(Map<Structure, SelectionRay> rays) {
        //Structure atomStructure = null;
        Atom closestAtom = null;
        float minDistance = Float.MAX_VALUE;
        for(Structure structure : rays.keySet()) {
            Float distance = new Float(0.0f);
            SelectionRay ray = rays.get(structure);
            Atom atom = ray.findClosestAtom(structure.getAtoms(), distance);
            if(distance < minDistance) {
                minDistance = distance;
                closestAtom = atom;
                //atomStructure = structure;
            }
        }
        
        if(closestAtom != null) {
            //RenderableSelection rs = new RenderableSelection();
            //RenderableStructure renderableEnvelope = renderer.getRenderableStructure(atomStructure);
            //rs.setTransformation(renderableEnvelope.getTransformation());
            // TODO#SELECTION
            //rs.addPoint(atomStructure.getAtomPosition(closestAtom));
            //renderer.registerRenderableDynamics(rs, selectionController);
            for(GlobalSelection selection : selectionController.getActiveSelections()) {
                if(selection.isSelected(closestAtom)) {
                    selection.deselect(closestAtom);
                } else {
                    selection.select(closestAtom);
                }
            }
        }
    }
    
    private void selectClosestResidue(Map<Structure, SelectionRay> rays) {
        Residue closestResidue = null;
        float minDistance = Float.MAX_VALUE;
        for(Structure structure : rays.keySet()) {
            Float distance = new Float(0.0f);
            SelectionRay ray = rays.get(structure);
            Residue residue = ray.findClosestResidue(structure.getResidues(), distance);
            if(distance < minDistance) {
                minDistance = distance;
                closestResidue = residue;
            }
        }
        if(closestResidue != null) {
            JOptionPane.showMessageDialog(null, "Residue: "+closestResidue.getIdentifier());
            for(GlobalSelection selection : selectionController.getActiveSelections()) {
                if(selection.isSelected(closestResidue)) {
                    selection.deselect(closestResidue);
                } else {
                    selection.select(closestResidue);
                }
            }
        }
    }
    
    private void selectClosestChain(Map<Structure, SelectionRay> rays) {
        Chain closestChain = null;
        float minDistance = Float.MAX_VALUE;
        for(Structure structure : rays.keySet()) {
            Float distance = new Float(0.0f);
            SelectionRay ray = rays.get(structure);
            Chain chain = ray.findClosestChain(structure.getChains(), distance);
            if(distance < minDistance) {
                minDistance = distance;
                closestChain = chain;
            }
        }
        if(closestChain != null) {
            JOptionPane.showMessageDialog(null, "Chain: "+closestChain.getIdentifier());
            for(GlobalSelection selection : selectionController.getActiveSelections()) {
                if(selection.isSelected(closestChain)) {
                    selection.deselect(closestChain);
                } else {
                    selection.select(closestChain);
                }
            }
        }
    }
}
