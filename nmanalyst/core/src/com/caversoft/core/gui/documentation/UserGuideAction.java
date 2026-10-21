package com.caversoft.core.gui.documentation;

import com.caversoft.core.utilities.file.FileUtilities;
import java.awt.Desktop;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.Preferences;
import javax.help.HelpBroker;
import javax.help.HelpSet;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.NbBundle.Messages;
import org.openide.util.NbPreferences;

/**
 * Displays application user guide PDF document.
 *
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ActionID(category = "Help", id = "cz.caver.gui.help.UserGuideAction")
@ActionRegistration(displayName = "#CTL_UserGuideAction")
@ActionReference(path = "Menu/Help", position = 100)
@Messages("CTL_UserGuideAction=User Guide")
public final class UserGuideAction implements ActionListener {

    /**
     * User guide directory.
     */
    public static final String USER_GUIDE_DIR = "user_guide";
    /**
     * PDF user guide file, as written into {@code {$CAVER_HOME}/user_guide}.
     * Deliberately different from the bundled resource name, so it cannot clash
     * with a user's existing CAVER Analyst installation, and deliberately
     * carries no version number, so it does not need changing every release.
     */
    public static final String USER_GUIDE_PDF = "NMAnalyst User Guide.pdf";
    /**
     * The PDF resource actually bundled in this module, under
     * {@code /resources/files/}. This must match the shipped file name exactly:
     * a mismatch makes the resource lookup return {@code null} and no guide is
     * written. It is a separate constant from {@link #USER_GUIDE_PDF} because
     * the shipped file and the installed file are different names on purpose.
     * It is the NMAnalyst User Guide. A new edition replaces the bundled file
     * under the same name, and the core Installer then refreshes the copy in
     * {@code {$CAVER_HOME}/user_guide} on the next start.
     */
    public static final String USER_GUIDE_PDF_RESOURCE = "NMAnalyst_User_Guide.pdf";
    /**
     * HTML user guide JAR file.
     */
    private static final String CAVER_USER_GUIDE_NAME = "caver_user_guide.jar";
    
    private File CAVER_USER_GUIDE_FILE;
    private HelpSet helpSet = null;
    private HelpBroker helpBroker = null;

    private UserGuideAction() {
        Preferences pref = NbPreferences.forModule(FileUtilities.class);
        String homeDir = pref.get("CAVER_HOME_DIR", FileUtilities.CAVER_HOME_FOLDER);
        CAVER_USER_GUIDE_FILE = CAVER_USER_GUIDE_FILE = new File(homeDir, CAVER_USER_GUIDE_NAME);
        //SwingHelpUtilities.setContentViewerUI("javax.help.plaf.basic.BasicNativeContentViewerUI");
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        showPdfUserGuide();
    }

    private void showPdfUserGuide() {
        // AJ: using NB preferences directly since Configuration module depends on us
        Preferences pref = NbPreferences.forModule(FileUtilities.class);
        File homeDir = new File(pref.get("CAVER_HOME_DIR", FileUtilities.CAVER_HOME_FOLDER));
        
        File guideDir = new File(homeDir, USER_GUIDE_DIR);
        File guideFile = new File(guideDir, USER_GUIDE_PDF);
        
        // user guide PDF is copied by Core's Installer
        if (Desktop.isDesktopSupported()) {
            try {
                Desktop.getDesktop().open(guideFile);
            } catch (IOException ex) {
                Logger.getLogger(UserGuideAction.class.getName()).log(Level.SEVERE, "Failed to open User Guide", ex);
            }
        }
    }
    
    // AJ: not used currently, as we don't have HTML user guide for 2.0 BETA
    private void showHtmlUserGuide() {
        try {
            // testing purposes for building the user_guide.jar file!
            File defaultFile = new File("C:/caver_user_guide.jar");

            if (defaultFile.exists()) {
                String path = "jar:file:/" + defaultFile.getAbsolutePath().replace("\\", "/") + "!/help.hs";
                helpSet = new HelpSet(null, new URL(path));
            } else {

                //if (!CAVER_USER_GUIDE_FILE.exists()) {
                this.saveUserGuide(); // in case of updating CAVER - replace the old user_guide
                //}

                String path = "jar:file:/" + CAVER_USER_GUIDE_FILE.getAbsolutePath().replace("\\", "/") + "!/help.hs";
                path = path.replace("//", "/"); // UNIX path issue!
                helpSet = new HelpSet(null, new URL(path));
            }
        } catch (Exception ex) {
            //ex.printStackTrace();
        }

        helpSet.setTitle("NMAnalyst user guide");
        helpBroker = helpSet.createHelpBroker();

        helpBroker.initPresentation();
        helpBroker.setViewDisplayed(true);
        helpBroker.setDisplayed(true);
    }
    
    /**
     * Stores the user guide from the package into defined folder.
     */
    private void saveUserGuide() {
        List<String> resources = new ArrayList<>();
        resources.add("/resources/files/" + CAVER_USER_GUIDE_NAME);

        for (String res : resources) {
            InputStream is = getClass().getResourceAsStream(res);
            try {
                FileOutputStream fos = new FileOutputStream(CAVER_USER_GUIDE_FILE);
                byte[] buffer = new byte[1024];
                int read;
                while ((read = is.read(buffer)) != -1) {
                    fos.write(buffer, 0, read);
                }
                fos.flush();
                fos.close();
            } catch (IOException ex) {
                //System.out.println("caver3 init error");
            }
        }
    }
    
}
