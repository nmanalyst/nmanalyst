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
//@ActionID(category = "3DM", id = "cz.caver.bioprodict.gui.Mutations")
//@ActionRegistration(displayName = "Mutations")
//@ActionReferences({
//    @ActionReference(path = "Menu/3DM/Show Super-Family Data", position = 60)})
public final class MutationsAction implements ActionListener {

    public MutationsAction() {
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (!BioprodictHelper.checkLicence()) {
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
            SelectNumbersDialog dlg = new SelectNumbersDialog("Show mutations",
                    "Minimum number of mutations",
                    "Maximum number of positions to show", 5, 1, 1000, 20, 1, 60);
            dlg.showModal();

            // downloads B-Factors
            if (dlg.getState() == JOptionPane.OK_OPTION) {
                List<Position3dm> positions = comm.getMutations(superFamily.getId(), code, dlg.getValue2(), dlg.getValue1());

                SuperfamiliesHelper.show("Mutations", struct, positions);
            }
        }
    }
}
