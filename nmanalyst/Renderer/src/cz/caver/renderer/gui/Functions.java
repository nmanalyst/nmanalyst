package cz.caver.renderer.gui;

import com.caversoft.structure.Structure;
import com.caversoft.structure.algorithm.dssp2.DSSP2;
import com.caversoft.structure.algorithm.dssp2.DSSPException;
import com.caversoft.structure.controller.StructureController;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import org.apache.commons.lang3.concurrent.ConcurrentUtils;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.util.Task;
import org.openide.util.TaskListener;
import org.openide.windows.WindowManager;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public final class Functions {

    private static RequestProcessor rp = new RequestProcessor("Renderer-Functions", 1, true);
    private static RequestProcessor.Task task = null;
    public static Map<Structure, Future<Void>> runningDSSP = Collections.synchronizedMap(new HashMap<Structure, Future<Void>>());

    public static Future<Void> computeSecondaryStructure(final Structure structure, final int snapshot) {
        if (structure.isSecondaryStructureFailed()) {
            return ConcurrentUtils.constantFuture(null);
        }
        
        Future<Void> running = runningDSSP.get(structure);
        if (running != null) {
            return running;
        }

        // progress handle for the file opening task is created
        final ProgressHandle ph = ProgressHandleFactory.createHandle(String.format("Computing secondary structures for %s...", structure.toString()));

        Runnable r = new Runnable() {
            @Override
            public void run() {
                ph.start();
                
                try {
                    // FIXME decouple DSSP2 from directly updating Structure
                    DSSP2.computeDSSP(structure, snapshot, false);
                } catch (DSSPException ex) {
                    structure.setSecondaryStructureFailed(true);
                } finally {
                    runningDSSP.remove(structure);
                }
            }
        };

        FutureTask<Void> future = new FutureTask<>(r, null);
        runningDSSP.put(structure, future);
        
        task = rp.create(future);
        task.addTaskListener(new TaskListener() {

            @Override
            public void taskFinished(Task task) {
                final StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
                WindowManager.getDefault().invokeWhenUIReady(new Runnable() {                        
                    @Override
                    public void run() {
                        structureController.updateStructure(structure, true);
                    }
                });
                
                ph.finish();                
            }
        });
        task.schedule(0);
        
        return future;
    }
    
}
