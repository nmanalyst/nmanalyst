package cz.caver.bioprodict.gui.colormolecules;

import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.structure.Structure;
import cz.caver.bioprodict.BioprodictHelper;
import cz.caver.bioprodict.Position3dm;
import cz.caver.bioprodict.SuperFamily3dm;
import cz.caver.bioprodict.web.Comm3dm;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Arrays;
import java.util.List;
import org.openide.awt.*;

@ActionID(category = "3DM", id = "cz.caver.bioprodict.gui.Cores")
@ActionRegistration(displayName = "Cores")
@ActionReferences({
    @ActionReference(path = "Menu/3DM/Color Molecules", position = 10)})
public final class CoresAction implements ActionListener {

    public CoresAction() {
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

            // downloads cores info
            List<Position3dm> positions = comm.getCores(superFamily.getId(), code);

            // visualize residues
            //List<Residue> residues = BioprodictVisualizationHelper.colorResidues(struct, positions);

            //BioprodictVisualizationHelper.openInPanel(struct, "Cores", positions, residues);
        }
    }
}
