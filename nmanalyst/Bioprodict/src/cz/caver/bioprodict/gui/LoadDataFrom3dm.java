package cz.caver.bioprodict.gui;

import com.caversoft.loader.StructureLoader;
import com.caversoft.loader.pdb.PDBStructureLoader3DM;
import cz.caver.bioprodict.BioprodictHelper;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.util.List;
import java.util.Map;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.awt.*;
import org.openide.util.Task;
import org.openide.util.TaskListener;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
@ActionID(category = "3DM", id = "cz.caver.bioprodict.gui.LoadDataFrom3dm")
@ActionRegistration(displayName = "Load data from 3DM")
@ActionReferences({
    @ActionReference(path = "Menu/3DM", position = 11)})
public final class LoadDataFrom3dm implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        final ProgressHandle ph = ProgressHandleFactory.createHandle("Downloading structure from 3DM");

        BioprodictHelper.TASK = BioprodictHelper.RP.create(new Runnable() {
            @Override
            public void run() {
                ph.start();

                // asking the user for a molecule code
                Map<String, List<String>> rawData = BioprodictHelper.downloadStructureFrom3dm();

                final List<File> files = BioprodictHelper.storeStructures(rawData, BioprodictHelper.BIOPRODICT_DIRECTORY);

                if(files == null) {
                    return;
                }
                
                final StructureLoader loader = new PDBStructureLoader3DM();
                
//                try {
//                    SwingUtilities.invokeAndWait(new Runnable() {
//                        @Override
//                        public void run() {
                            for (File file : files) {
                                loader.loadStructure(file);
                            }
//                        }
//                    });
//                } catch (InterruptedException | InvocationTargetException ex) {
//                    Exceptions.printStackTrace(ex);
//                }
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
