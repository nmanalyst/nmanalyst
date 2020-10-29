package cz.caver.bioprodict.gui.literature;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.bioprodict.BioprodictHelper;
import cz.caver.bioprodict.BioprodictVisualizationHelper;
import cz.caver.bioprodict.Literature3dm;
import cz.caver.bioprodict.Position3dm;
import cz.caver.bioprodict.SuperFamily3dm;
import cz.caver.bioprodict.gui.SelectNumberDialog;
import cz.caver.bioprodict.web.Comm3dm;
import java.util.List;
import javax.swing.JOptionPane;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Task;
import org.openide.util.TaskListener;
import org.openide.windows.WindowManager;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class LiteratureHelper {

    public static void show(List<Structure> structures, final String paramName, final String panelName) {
        final Comm3dm comm = new Comm3dm();
        comm.init();

        for (final Structure struct : structures) {
            // get data from the database
            final String code = struct.getPDBId();
            final SuperFamily3dm superFamily = BioprodictHelper.getSuperFamilyByCompoundCode(code);

            if (superFamily == null) {
                continue;
            }

            // dialog for obtaining parameters
            final SelectNumberDialog dlg = new SelectNumberDialog("Select the number of positions to show",
                    "Positions", 15, 1, 60);
            dlg.showModal();

            if (dlg.getState() == JOptionPane.OK_OPTION) {

                final ProgressHandle ph = ProgressHandleFactory.createHandle(String.format("Obtaining %s from 3DM database", paramName.toLowerCase()));
                ph.setInitialDelay(1);

                BioprodictHelper.TASK = BioprodictHelper.RP.create(new Runnable() {
                    @Override
                    public void run() {
                        ph.start();
                        // downloads activity
                        final Literature3dm hotspots = comm.getLiterature(superFamily.getId(), paramName, dlg.getValue());

                        final List<Position3dm> positions = BioprodictHelper.convert(hotspots.getPositions());

                        // visualize residues
                        final List<Residue> residues = BioprodictVisualizationHelper.colorResidues(struct, positions);

                        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
                            @Override
                            public void run() {
                                // show positions
                                BioprodictHelper.showInPanel(struct, panelName, positions, residues);

                                // show articles
                                BioprodictHelper.showInPanel(struct, panelName + " - publications", hotspots.getArticles());
                            }
                        });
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
    }
}
