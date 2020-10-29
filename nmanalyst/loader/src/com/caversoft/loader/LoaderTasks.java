package com.caversoft.loader;

import com.caversoft.core.utilities.strings.StringUtilities;
import com.caversoft.loader.exception.StructureDownloadException;
import com.caversoft.loader.exception.StructureIdException;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import java.io.File;
import javax.swing.JOptionPane;
import net.tascalate.concurrent.Promise;
import org.apache.commons.lang3.StringUtils;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * This class provides common loader tasks by wrapping loader service methods by
 * GUI code.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class LoaderTasks {
    
    /**
     * Log.
     */
    private static Log log = new Log(LoaderTasks.class);
    /**
     * Loader controller.
     */
    private static LoaderController lc = Lookup.getDefault().lookup(LoaderController.class);
    
    public static Promise<Structure> downloadStructure(String structureId, boolean obsolote, boolean load, File dir) {
        Promise<Structure> download = lc.downloadStructure(structureId, obsolote, load, dir);
        
        ProgressHandle ph = ProgressHandleFactory.createHandle("", () -> {
            return download.cancel(true);
        });
        
        download.exceptionally(t -> {
            // handle failure
            Throwable cause = t.getCause();
            String message = null;
            if (cause instanceof InterruptedException) {
                // cancelled
                return null;
            } else if (cause instanceof StructureIdException) {
                message = String.format("Downloading of structure with PDB code %s failed."
                        + " Structure with specified code doesn't exist!", structureId);
            } else if (cause instanceof StructureDownloadException) {
                message = String.format("Downloading of structure with PDB code %s failed! "
                        + "Please check your internet connection and firewall settings for CAVER Analyst.", structureId);
            }
            if (message == null) {
                message = String.format("Downloading of structure with PDB code %s failed.\n%s",
                        structureId, StringUtils.defaultIfBlank(cause.getMessage(), ""));
            }
            log.error(message, cause);
            showErrorDialog(message);
            return null;
        })
        .whenComplete((s, t) -> ph.finish());
        
        ph.setDisplayName("Downloading structure file " + structureId + "...");
        ph.start();
        
        return download;
    }
    
    public static void showErrorDialog(String message) {
        WindowManager.getDefault().invokeWhenUIReady(() -> {
            JOptionPane.showMessageDialog(null, message);
            //ErrorDialog dialog = new ErrorDialog(WindowManager.getDefault().getMainWindow(), "Loading of structure file " + topologyFile.getName() + " failed.\nCould not open specified file or the file is not a valid Amber file!");
            //dialog.setVisible(true);
        });
    }
    
}
