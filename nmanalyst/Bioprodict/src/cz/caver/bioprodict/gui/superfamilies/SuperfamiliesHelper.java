package cz.caver.bioprodict.gui.superfamilies;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.bioprodict.BioprodictHelper;
import cz.caver.bioprodict.BioprodictVisualizationHelper;
import cz.caver.bioprodict.Position3dm;
import java.util.List;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Task;
import org.openide.util.TaskListener;
import org.openide.windows.WindowManager;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class SuperfamiliesHelper {

    public static void show(final String paramName, final Structure struct, final List<Position3dm> positions) {
        final ProgressHandle ph = ProgressHandleFactory.createHandle(String.format("Obtaining %s from 3DM database", paramName));
        ph.setInitialDelay(1);

        BioprodictHelper.TASK = BioprodictHelper.RP.create(new Runnable() {
            @Override
            public void run() {
                ph.start();

                // visualiza residues
                final List<Residue> residues = BioprodictVisualizationHelper.colorResidues(struct, positions);
                
                WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
                    @Override
                    public void run() {
                        BioprodictHelper.showInPanel(struct, paramName, positions, residues);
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
