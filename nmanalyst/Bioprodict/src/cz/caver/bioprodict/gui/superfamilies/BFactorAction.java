package cz.caver.bioprodict.gui.superfamilies;

import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.structure.Structure;
import cz.caver.bioprodict.BioprodictHelper;
import cz.caver.bioprodict.Position3dm;
import cz.caver.bioprodict.SuperFamily3dm;
import cz.caver.bioprodict.gui.SelectNumbersDialog;
import cz.caver.bioprodict.web.Comm3dm;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Arrays;
import java.util.List;
import javax.swing.JOptionPane;
import org.openide.awt.*;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
@ActionID(category = "3DM", id = "cz.caver.bioprodict.gui.BFactorAction")
@ActionRegistration(displayName = "B-Factor")
@ActionReferences({
    @ActionReference(path = "Menu/3DM/Show Super-Family Data", position = 10)})
public final class BFactorAction implements ActionListener {
    
    public BFactorAction() {        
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

            // dialog for obtaining parameters
            SelectNumbersDialog dlg = new SelectNumbersDialog("Show positions with high B-factor",
                    "Minimum b-factor value",
                    "Maximum number of positions to show", 25, 1, 100, 20, 1, 60);
            dlg.showModal();
            
            if (dlg.getState() == JOptionPane.OK_OPTION) {
                // downloads B-Factors
                List<Position3dm> positions = comm.getBFactor(superFamily.getId(), code, dlg.getValue2(), dlg.getValue1());
                
                SuperfamiliesHelper.show("B-factor", struct, positions);
            }
        }
    }
}
