package com.caversoft.core.gui.documentation;

import com.caversoft.core.utilities.file.FileUtilities;
import java.awt.Desktop;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.Preferences;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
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

    private UserGuideAction() {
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
        openGuide(guideFile, DESKTOP, DIALOG);
    }

    /** How the guide is opened: the desktop's viewer in the application; the tests give their own, so no viewer opens. */
    public interface Opener {

        /** Whether this system can open a file with its viewer at all. */
        boolean canOpen();

        /** Opens the file with the system's viewer. */
        void open(File file) throws IOException;
    }

    /** Where the message goes: a dialog in the application; the tests record it. */
    public interface Notice {

        void show(String message);
    }

    private static final Opener DESKTOP = new Opener() {
        @Override
        public boolean canOpen() {
            return Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN);
        }

        @Override
        public void open(File file) throws IOException {
            Desktop.getDesktop().open(file);
        }
    };

    private static final Notice DIALOG = message -> DialogDisplayer.getDefault().notify(
            new NotifyDescriptor.Message(message, NotifyDescriptor.WARNING_MESSAGE));

    /**
     * Opens the user guide with the system's viewer or, when that cannot be
     * done, says why in one message that names the guide's full path: the file
     * is missing, the system has no way to open a file, or the opening fails.
     *
     * @return the message shown, or null when the guide went to the viewer
     */
    public static String openGuide(File guide, Opener opener, Notice notice) {
        String why;
        if (!guide.isFile()) {
            why = "The user guide was not found. NMAnalyst looked for it at";
        } else if (!opener.canOpen()) {
            why = "This system gives NMAnalyst no way to open a PDF file. The user guide is at";
        } else {
            try {
                opener.open(guide);
                return null;
            } catch (IOException | RuntimeException ex) {
                Logger.getLogger(UserGuideAction.class.getName()).log(Level.SEVERE, "Failed to open User Guide", ex);
                why = "The user guide could not be opened"
                        + (ex.getMessage() == null ? "" : " (" + ex.getMessage() + ")") + ". It is at";
            }
        }
        String message = why + "\n" + guide.getAbsolutePath();
        notice.show(message);
        return message;
    }

}
