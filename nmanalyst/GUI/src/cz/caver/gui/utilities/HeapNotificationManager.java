package cz.caver.gui.utilities;

import com.caversoft.core.gui.dialog.ConfirmDialog;
import com.caversoft.core.utilities.ConfigUtils;
import com.caversoft.core.utilities.PlatformUtils;
import cz.caver.gui.settings.GeneralOptionsPanelController;
import java.io.IOException;
import org.apache.commons.io.FileUtils;
import org.netbeans.api.options.OptionsDisplayer;
import org.openide.util.NbPreferences;
import org.openide.util.RequestProcessor;
import org.openide.windows.OnShowing;
import org.openide.windows.WindowManager;

/**
 * Manager which displays a notification when the application is started with
 * default memory settings.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class HeapNotificationManager {
    
    private static final String NOTIFICATION = "<html>"
            + "It seems that the application is running with default maximum memory setting (%d MB).<br/>"
            + "This memory setting is very likely inoptimal and might cause computation failures such as<br/>"
            + "the OutOfMemoryError failure while computing tunnels using the CAVER tool.<br/>"
            + "Mostly, this happens when the application is started for the first time.<br/>"
            + "<br/>"
            + "It is <b>highly recommended</b> that you adjust the maximum memory setting according to your hardware.<br/>"
            + "Do you want to adjust the setting now?</html>";
    
    /**
     * Notify heap size property name.
     */
    private static final String NOTIFY_HEAP = "NOTIFY_HEAP";
    /**
     * Notify heap size property default value (true).
     */
    private static final boolean DEFAULT_NOTIFY_HEAP = true;
    
    public void notifyMaximumHeapSize() {
        if (PlatformUtils.isTemporaryUserDir()) {
            // do not notify when running in tmp user dir
            return;
        }
        
        if (ConfigUtils.getUserConfig().exists()) {
            // user config exists, maximum heap size configured
            return;
        }
        
        if (!isNotify()) {
            // notification is disabled
            return;
        }
        
        long heapMB;
        try {
            heapMB = ConfigUtils.readMaximumHeapSize() / FileUtils.ONE_MB;
        } catch (IOException | NumberFormatException ex) {
            // fallback to probable release default value
            heapMB = 1000;
        }
        
        ConfirmDialog cd = new ConfirmDialog(String.format(NOTIFICATION, heapMB), "Yes", "No");
        cd.setVisible(true);
        
        setNotify(!cd.dontShowAgain());
        
        if (cd.getReturnStatus() == ConfirmDialog.RET_OK) {
            // navigate to heap setting
            OptionsDisplayer.getDefault().open(GeneralOptionsPanelController.PANEL_ID);
        }
    }
    
    private boolean isNotify() {
        return NbPreferences.forModule(HeapNotificationManager.class)
                .getBoolean(NOTIFY_HEAP, DEFAULT_NOTIFY_HEAP);
    }
    
    private void setNotify(boolean notify) {
        NbPreferences.forModule(HeapNotificationManager.class)
                .putBoolean(NOTIFY_HEAP, notify);
    }
    
    @OnShowing
    public static class Schedule implements Runnable {

        @Override
        public void run() {
            RequestProcessor.getDefault().post(() -> {
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    new HeapNotificationManager().notifyMaximumHeapSize();
                });
            }, 2000);
        }
        
    }
    
}
