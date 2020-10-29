package com.caversoft.statistics;

import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.log.Log;
import com.caversoft.statistics.gui.StatisticsTopComponent;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.TunnelResult;
import java.util.concurrent.CompletionException;
import net.tascalate.concurrent.CompletableTask;
import net.tascalate.concurrent.Promise;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.awt.StatusDisplayer;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.windows.WindowManager;

/**
 * Provides common statistics tasks.
 * <p>
 * TODO common executor
 * TODO introduce task API
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class StatisticsFunctions {
    
    private static Log log = new Log(StatisticsFunctions.class);
    
    private static RequestProcessor rp = new RequestProcessor("CA-Statistics-Tasks", 1, true);
    
    /**
     * Enables to (lazily) compute bottlenecks of tunnels.
     *
     * @param structure structure
     * @param result tunnel result
     * 
     * @return promise that is completed either normally when bottlenecks are
     *   computed or exceptionally when the computation fails
     */
    public static Promise<Void> computeBottlenecks(Structure structure, TunnelResult result) {
        TunnelController tc = Lookup.getDefault().lookup(TunnelController.class);
        StatisticsTopComponent stc = (StatisticsTopComponent)
                WindowManager.getDefault().findTopComponent(StatisticsTopComponent.ID);

        ProgressHandle ph = ProgressHandleFactory.createHandle("Computing bottlenecks of tunnels ...");
        ph.start();

        Promise<Void> p = CompletableTask.runAsync(() -> {
            try {
                tc.computeBottlenecks(structure, result);
            } catch (Exception ex) {
                throw new CompletionException(ex);
            }
        }, rp);

        // on finish task
        p.whenComplete((r, t) -> {
            ph.finish();
            
            if (t == null) {
                // success
                StatusDisplayer.getDefault().setStatusText("Bottlenecks of tunnels computed successfully.");
                
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    stc.addBottlenecksStatisticsPanel(structure, result);
                });
            } else {
                if (t instanceof CompletionException) {
                    Throwable cause = ((CompletionException) t).getCause();
                    if (cause instanceof IncompleteDataException) {
                        WindowManager.getDefault().invokeWhenUIReady(() -> {
                            Dialogs.showErrorMessageDialog("<html>The bottlenecks are not available since the loaded data, i.e., snapshots and tunnels,"
                                    + "<br/>is only a subset of the original data."
                                    + "<br/>"
                                    + "<br/>In order to view the bottlenecks, please, load all the original data and try again.");
                        });
                    } else {
                        log.error("Failed to compute bottlenecks. Unexpected error", cause);
                    }
                } else {
                    log.error("Failed to compute bottlenecks. Unexpected error", t);
                }
            }
        });
        
        return p;
    }
    
}
