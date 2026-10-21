package com.caversoft.core;

import com.caversoft.core.gui.documentation.UserGuideAction;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.core.utilities.resources.ResourceUtils;
import cz.visitlab.core.util.CodeUtils;
import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.Preferences;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import org.openide.LifecycleManager;
import org.openide.modules.ModuleInstall;
import org.openide.util.NbPreferences;

/**
 * Core module installer. The installer does the following:
 * <ul>
 *   <li>Ensures {@code {$CAVER_HOME}/workspace} directory exists.</li>
 *   <li>Copies user guide to {@code {$CAVER_HOME}/user_guide} directory.</li>
 * </ul>
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Katarína Furmanová <author03@nmanalyst.invalid>
 */
public class Installer extends ModuleInstall {

    private static final Logger LOG = Logger.getLogger(Installer.class.getName());

    @Override
    public void restored() {
        super.restored();
        
        createWorkspace();
        copyManual();
        
        CodeUtils.runtime = true;
        
        //TODO try in Netbeans 7.3.1 - should remove scrolling of tabs ans list of opened tabs
        //import org.netbeans.core.windows.options.WinSysPrefs;
        //WinSysPrefs.HANDLER.putBoolean(WinSysPrefs.DOCUMENT_TABS_MULTIROW, true);
    }

    private static void createWorkspace() {
        // AJ: using NB preferences directly since Configuration module depends on us
        Preferences pref = NbPreferences.forModule(FileUtilities.class);
        String workspacePath = pref.get("CAVER_HOME_DIR", FileUtilities.CAVER_HOME_FOLDER) + System.getProperty("file.separator") + "workspace";
        File dir = new File(workspacePath);
        if (!dir.exists()) {
            dir.mkdir();
        }
    }

    /**
     * Copy the bundled user guide PDF from resources to the destination folder.
     * Inspired by Caver3.init().
     *
     * <p>This is a first run convenience, so it must never stop the module from
     * installing. Every failure is caught and logged instead of propagating: an
     * exception escaping here would abort {@link #restored()} before
     * {@code CodeUtils.runtime} is set, which silently disables property
     * registration validation for the rest of the session.</p>
     *
     * <p>The installed guide is refreshed whenever it differs from the bundled
     * one, so a new edition reaches installations that already hold an older
     * guide (the inherited CAVER Analyst one, for instance), and a missing or
     * zero-length copy is written as before; an identical copy is left alone.
     * The source is
     * {@code USER_GUIDE_PDF_RESOURCE} (the name bundled in this module) and the
     * destination is {@code USER_GUIDE_PDF} (the name installed into CAVER_HOME);
     * the two are different on purpose.</p>
     */
    private static void copyManual() {
        try {
            // AJ: using NB preferences directly since Configuration module depends on us
            Preferences pref = NbPreferences.forModule(FileUtilities.class);
            File homeDir = new File(pref.get("CAVER_HOME_DIR", FileUtilities.CAVER_HOME_FOLDER));

            if (!homeDir.isDirectory()) {
                return;
            }

            File guideDir = new File(homeDir, UserGuideAction.USER_GUIDE_DIR);
            if (!guideDir.isDirectory()) {
                // mkdirs() returns false both when it fails and when another
                // process created the directory first, so the result is not
                // trusted; the directory itself is re-tested instead.
                guideDir.mkdirs();
            }
            if (!guideDir.isDirectory()) {
                LOG.log(Level.WARNING,
                        "Could not create the user guide directory ''{0}'', skipping the user guide copy",
                        guideDir.getAbsolutePath());
                return;
            }

            File guideFile = new File(guideDir, UserGuideAction.USER_GUIDE_PDF);
            String guideResource = "/resources/files/" + UserGuideAction.USER_GUIDE_PDF_RESOURCE;
            ResourceUtils.refreshResourceCopy(Installer.class, guideResource, guideFile);
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Failed to copy the user guide, continuing startup", ex);
        }
    }

    @Override
    public void validate() {
        Preferences pref = NbPreferences.forModule(FileUtilities.class);

        File f = new File(pref.get("CAVER_HOME_DIR", FileUtilities.CAVER_HOME_FOLDER));
        if (!f.exists()) {
            try {
                if (!f.mkdir()) {
                    changeDir();
                }
            } catch (Exception ex) {
                changeDir();
            }
        }
        f = new File(pref.get("CAVER_HOME_DIR", FileUtilities.CAVER_HOME_FOLDER) + System.getProperty("file.separator") + "settings");
        try {
            if (!f.isDirectory() && !f.mkdir()) {
                changeDir();
            }
        } catch (Exception ex) {
            changeDir();
        }

        /*
         if (dir.exists()) {
         if (!dir.isDirectory()) {
         Dialogs.cannotCreateHomeDirectory(dir);

         LifecycleManager.getDefault().exit();
         }
         } else {
         dir.mkdirs();
         }
         */
    }

    private void changeDir() {
        JOptionPane.showMessageDialog(null, "The application home direcctory cannot be accessed.\n"
                + "Please, choose new directory.", "Missing Home Directory", JOptionPane.INFORMATION_MESSAGE);
        
        Preferences pref = NbPreferences.forModule(FileUtilities.class);
        
        JFileChooser fc = new JFileChooser(pref.get("CAVER_HOME_DIR", FileUtilities.CAVER_HOME_FOLDER));
        fc.setDialogTitle("New Home Directory");
        fc.setDialogType(JFileChooser.OPEN_DIALOG);
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fc.setAcceptAllFileFilterUsed(false);

        if (fc.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
            pref.put("CAVER_HOME_DIR", fc.getSelectedFile().getAbsolutePath());
        } else {
            JOptionPane.showMessageDialog(null, "No home direcctory selected.\nThe application is being terminated.", "Missing Home Directory", JOptionPane.INFORMATION_MESSAGE);
            LifecycleManager.getDefault().exit();
        }
    }
    
}
