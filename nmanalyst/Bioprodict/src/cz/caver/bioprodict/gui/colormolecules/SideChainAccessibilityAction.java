package cz.caver.bioprodict.gui.colormolecules;

import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.bioprodict.BioprodictHelper;
import cz.caver.bioprodict.BioprodictVisualizationHelper;
import cz.caver.bioprodict.Position3dm;
import cz.caver.bioprodict.SuperFamily3dm;
import cz.caver.bioprodict.web.Comm3dm;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Arrays;
import java.util.List;
import org.openide.awt.*;

@ActionID(category = "3DM", id = "cz.caver.bioprodict.gui.SideChainAccessibility")
@ActionRegistration(displayName = "SideChainAccessibility")
@ActionReferences({
    @ActionReference(path = "Menu/3DM/Color Molecules", position = 30)})
public final class SideChainAccessibilityAction implements ActionListener {

    public SideChainAccessibilityAction() {        
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if(!BioprodictHelper.checkLicence()) {            
            return;
        }
        
        Structure structure = BioprodictHelper.getActiveStructure();
        
         if (structure == null) {
            Dialogs.activeStructureMissing();
            return;
        }

        Comm3dm comm = new Comm3dm();
        comm.init();

        // let the user to select structures
        List<Structure> structures = Arrays.asList(structure); //BioprodictHelper.selectStructures();

        for (Structure struct : structures) {
            // get data from the database
            String code = struct.getPDBId();
            SuperFamily3dm superFamily = BioprodictHelper.getSuperFamilyByCompoundCode(code);

            if (superFamily == null) {
                continue;
            }

            // downloads hydrophobicity
            List<Position3dm> positions = comm.getSideChainAccessibility(superFamily.getId(), code);

            // visualize residues
            List<Residue> residues = BioprodictVisualizationHelper.colorResidues(struct, positions);

            BioprodictHelper.showInPanel(struct, "Side-chain accessibility", positions, residues);
        }
    }
}
