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
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.awt.*;
import org.openide.util.Task;
import org.openide.util.TaskListener;
import org.openide.windows.WindowManager;

@ActionID(category = "3DM", id = "cz.caver.bioprodict.gui.Hydrophobicity")
@ActionRegistration(displayName = "Hydrophobicity")
@ActionReferences({
    @ActionReference(path = "Menu/3DM/Color Molecules", position = 20)})
public final class HydrophobicityAction implements ActionListener {

    public HydrophobicityAction() {
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if(!BioprodictHelper.checkLicence()) {            
            return;
        }
        
        final ProgressHandle ph = ProgressHandleFactory.createHandle("Obtaining hydrophobicity from 3DM database");
        ph.setInitialDelay(1);
        
        BioprodictHelper.TASK = BioprodictHelper.RP.create(new Runnable() {
            @Override
            public void run() {
                ph.start();
                Structure structure = BioprodictHelper.getActiveStructure();

                if (structure == null) {
                    Dialogs.activeStructureMissing();
                    return;
                }

                Comm3dm comm = new Comm3dm();
                comm.init();

                // let the user to select structures
                List<Structure> structures = Arrays.asList(structure); //BioprodictHelper.selectStructures();

                for (final Structure struct : structures) {
                    // get data from the database
                    String code = struct.getPDBId();
                    SuperFamily3dm superFamily = BioprodictHelper.getSuperFamilyByCompoundCode(code);

                    if (superFamily == null) {
                        continue;
                    }

                    // downloads hydrophobicity
                    final List<Position3dm> positions = comm.getHydrophobicity(superFamily.getId(), code);

                    // visualize residues                                
                    final List<Residue> residues = BioprodictVisualizationHelper.colorResidues(struct, positions);

                    WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
                        @Override
                        public void run() {
                            BioprodictHelper.showInPanel(struct, "Hydrophobicity", positions, residues);
                        }
                    });
                }
            }
        });

        BioprodictHelper.TASK.addTaskListener(new TaskListener() {
            @Override
            public void taskFinished(Task task) {
                ph.finish();
            }
        });


        BioprodictHelper.TASK.schedule(0);
    }
}
