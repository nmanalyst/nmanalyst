package cz.caver.gui;

import cz.visitlab.gui.GUIManager;
import com.caversoft.console.Console;
import com.caversoft.log.Log;
import cz.caver.gui.command.PoreCommand;
import cz.caver.gui.command.RemoveCommand;
import cz.caver.gui.command.RenumberCommand;
import cz.caver.gui.command.ScreenshotCommand;
import cz.caver.gui.pick.StructureElementPickManager;
import cz.caver.gui.utilities.LookAndFeelUtils;
import cz.caver.gui.utilities.UnhandledExceptionsHandler;
import cz.caver.security.installer.TrialInstaller;
import cz.caver.security.licences.LicenceManager;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.impl.gui.SaveWorkspaceQuestionDialog;
import java.util.prefs.Preferences;
import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;
import org.openide.util.NbPreferences;
import org.openide.windows.WindowManager;

/**
 * GUI module installer.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Ondřej Strnad <author07@nmanalyst.invalid>
 */
public class Installer extends ModuleInstall {
    
    private Log log = new Log(Installer.class);
    
    @Override
    public void restored() {
        super.restored();

        // init (GTK) Look and Feel
        try {
            // TODO test without and remove
            //UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            LookAndFeelUtils.customizeGTKLookAndFeel();
        } catch (Exception ex) {
            log.error("Failed to init Look and Feel", ex);
        }
        
        // all uncaught exceptions are handled on our side in our handler
        Thread.setDefaultUncaughtExceptionHandler(new UnhandledExceptionsHandler());
        
        // force windows to initialize
        WindowManager.getDefault().invokeWhenUIReady(() -> {
            WindowManager.getDefault().findTopComponent("ClipPlaneTopComponent");
            WindowManager.getDefault().findTopComponent("ComputationStatisticsTopComponent");
        });

        // install GUI manager
        Lookup.getDefault().lookup(GUIManager.class);  

        // install StructureElementPickManager
        Lookup.getDefault().lookup(StructureElementPickManager.class);
        
        // register console commands; no "tunnels" command (TunnelsCommand): NMAnalyst computes no tunnels, and a
        // --script file reaches every registered command
        Console console = Lookup.getDefault().lookup(Console.class);
        console.addCommand(new RenumberCommand());
        console.addCommand(new ScreenshotCommand());
        console.addCommand(new RemoveCommand());
        console.addCommand(new PoreCommand());
    }

    @Override
    public boolean closing() {
        WorkspaceController workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);
        if (!workspaceController.isSaved() && TrialInstaller.MINUTES_LEFT >= 0 && LicenceManager.isError()) {
            Preferences pref = NbPreferences.forModule(SaveWorkspaceQuestionDialog.class);
            if (pref.getBoolean("check", true)) {
                return workspaceController.checkWorkspaceSave();
            }
        }
        return true;
    }
    
}
