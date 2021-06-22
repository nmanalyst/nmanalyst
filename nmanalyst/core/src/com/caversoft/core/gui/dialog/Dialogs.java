package com.caversoft.core.gui.dialog;

import java.awt.Component;
import java.io.File;
import javax.swing.JOptionPane;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.windows.WindowManager;

/**
 * Dialogs, user messages & notification utilities.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Dialogs {

    /**
     * Shows a message dialog.
     *
     * @param parent dialog parent
     * @param message message text
     * @param title dialog title
     * @param messageType message type
     */
    public static void showMessageDialog(Component parent, String message, String title, int messageType) {
        if (parent == null) {
            NotifyDescriptor d = new NotifyDescriptor.Message(message, messageType);
            if (title != null) {
                d.setTitle(title);
            }
            DialogDisplayer.getDefault().notify(d);
        } else {
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                JOptionPane.showMessageDialog(parent, message, (title != null) ? title : "", messageType);
            });
        }
    }
    
    public static int showConfirmDialog(Component parent, String message, String title, int messageType) {
        return JOptionPane.showConfirmDialog(parent, message, (title != null) ? title : "", messageType);
    }

    public static void showMessageDialog(String message, int messageType) {
        showMessageDialog(message, null, messageType);
    }
    
    public static void showMessageDialog(String message, String title, int messageType) {
        showMessageDialog(null, message, title, messageType);
    }

    public static void showErrorMessageDialog(String message) {
        showErrorMessageDialog(null, message, null);
    }
    
    public static void showErrorMessageDialog(String message, String title) {
        showErrorMessageDialog(null, message, title);
    }
    
    public static void showErrorMessageDialog(Component parent, String message) {
        showErrorMessageDialog(parent, message, null);
    }
    
    public static void showErrorMessageDialog(Component parent, String message, String title) {
        showMessageDialog(parent, message, title, NotifyDescriptor.ERROR_MESSAGE);
    }

    public static void showWarningDialog(String message, String title) {
        showMessageDialog(null, message, title, NotifyDescriptor.WARNING_MESSAGE);
    }
    
    public static int showConfirmDialog(Component parent, String message, int messageType) {
        return showConfirmDialog(parent, message, null, messageType);
    }
    
    public static boolean showYesNoConfirmDialog(String message) {
        return showConfirmDialog(null, message, JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }
    
    public static boolean showYesNoConfirmDialog(String message, String title) {
        return showConfirmDialog(null, message, title, JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }
    
    public static boolean showYesNoConfirmDialog(Component parent, String message, String title) {
        return showConfirmDialog(parent, message, title, JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    public static void csaLibraryNotFound() {
        showErrorMessageDialog("The selected CSA database cannot be opened! Switching to default.");
    }

    public static void csaLibraryParsingError(Exception ex) {
        showErrorMessageDialog("The selected CSA database could not be parsed! Switching to default.\nDetails: " + ex.getMessage());
    }

    public static void csaLibraryParsingFailed(String message) {
        showErrorMessageDialog("The selected CSA database could not be parsed! " + (message == null ? "" : "\n " + message) + "\n\nSwitching to the default library.");
    }

    public static void csaLibraryParsingFailed(Component parent, String additionalMessage) {
        showErrorMessageDialog(parent, "The selected CSA cannot be parsed!" + (additionalMessage != null ? "\n" + additionalMessage : ""));
    }
    
    public static void ligasiteLibraryNotFound() {
        showErrorMessageDialog("The selected LigASite database cannot be opened! Switching to default.");
    }
    
    public static void ligasiteLibraryParsingError(Exception ex) {
        showErrorMessageDialog("The selected LigASite database could not be parsed!\nDetails: " + ex.getMessage());
    }

    public static void cannotCreateHomeDirectory(File caverHomeDir) {
        //showErrorMessageDialog(String.format("<html><body>Cannot create 'caver' home directory ('%s') or 'caver' is not a directory!<br />The application is being terminated.</body></html>", caverHomeDir.getAbsolutePath()));
        showErrorMessageDialog(String.format("Cannot create 'caver' home directory ('%s') or 'caver' is not a directory!\nThe application is being terminated.", caverHomeDir.getAbsolutePath()));
    }

    public static void fileNotFound(File file) {
        showErrorMessageDialog(String.format("The selected %s was not found.", file.getPath()));
    }

    public static void moreFilesWithDifferentExtsFound(File file) {
        showErrorMessageDialog(String.format("More files with the same name %s but different extensions exist.", file.getPath()));
    }

    public static void tunnelFileError(File file) {
        showErrorMessageDialog(String.format("<html><body>Error when loading the file '%s'!</body></html>", file.getAbsolutePath()));
    }

    public static void tunnelFileSelected(String structureCode) {
        showErrorMessageDialog(String.format("<html><body>You are trying to open a PDB file containing a tunnel of '%s' structure! Please, open the structure first.</body></html>", structureCode));
    }

    public static void errorSavingSnapshot() {
        showErrorMessageDialog("<html><body>Error while saving image!<br />See the log file for detailed info.</body></html>");
    }

    public static void outOfMemoryError() {
        showErrorMessageDialog("<html><body>The computation requires more memory than Java Virtual Machine can currently allocate.</body></html>");
    }

    public static void activeStructureMissing() {
        showErrorMessageDialog("<html><body>You have to activate a structure first!</body></html>");
    }

    public static void fileManagementError() {
        showErrorMessageDialog("<html><body>Error during file management!</body></html>");
    }

    public static void cannotWriteFile() {
        showErrorMessageDialog("<html><body>The file cannot be written due to the user's permission!</body></html>");
    }

    public static void cannotWriteFile(File file) {
        showErrorMessageDialog(String.format("<html><body>The file '%s' cannot be written due to the user's permission!</body></html>", file.getAbsolutePath()));
    }

    public static void directoryDoesntExist(File file) {
        showErrorMessageDialog(String.format("<html><body>The directory '%s' doesn't exist!</body></html>", file.getAbsolutePath()));
    }

    public static void remoteAccessFailed() {
        showErrorMessageDialog("<html><body>Cannot access remote server! Check your internet connection status.</body></html>");
    }

    public static void wereNotFound(String what, Component parent) {
        showErrorMessageDialog(parent, String.format("<html><body>Items were not found!<br />%s</body></html>", what));
    }

    public static void noItemSpecified(Component parent) {
        showErrorMessageDialog(parent, "<html><body>No item has been found!</body></html>");
    }

    public static void wasNotFound(String what, Component parent) {
        showErrorMessageDialog(parent, String.format("<html><body>An item was not found!<br />%s</body></html>", what));
    }

    public static void paramMustBeFilled(String paramName) {
        showErrorMessageDialog(String.format("<html><body>Parameter '%s' is not filled or is not in expected format!</body></html>", paramName));
    }

    public static void genericException(Exception ex) {
        StringBuilder sb = new StringBuilder();
        for (StackTraceElement elem : ex.getStackTrace()) {
            sb.append(elem.toString()).append("<br />");
        }
        showErrorMessageDialog("<html><body>" + ex.getMessage() + "<br />" + sb.toString() + "</body></html>");
    }

    public static boolean removeMergedTunnelConfirmation(String tunnelName, String mergedTunnelName) {
        return JOptionPane.showConfirmDialog(null,
                String.format("<html><body>You are going to remove '%s' tunnel. The merged tunnel '%s' will be removed too. Do you want to proceed?</body></html>",
                tunnelName, mergedTunnelName), "Warning", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    public static boolean removeStructureElementsConfirmation() {
        return JOptionPane.showConfirmDialog(null,
                "<html><body>Do you really want to remove all selected elements?</body></html>",
                "Warning", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    public static void selectionCannotBeEmpty(Component parent) {
        showErrorMessageDialog(parent, "<html><body>Selection cannot be empty!</body></html>");
    }

    public static void tunnelWithTheSameNameAlreadyExists(String name) {
        showErrorMessageDialog(String.format("<html><body>Tunnel with the name '%s' already exists!</body></html>", name));
    }

    public static void previousActionHasntFinished() {
        showMessageDialog("The previous action hasn't stopped yet! Please, try again when it's finished.", NotifyDescriptor.WARNING_MESSAGE);
    }

    public static void atomNotFound(String atomIdef) {
        showErrorMessageDialog(String.format("<html><body>Atom '%s' hasn't been found!</body></html>", atomIdef));
    }

    public static void networkConnectionNotWorking() {
        showErrorMessageDialog("<html><body>Could not connect to the remote host! Please, check the internet connection.</body></html>");
    }

    public static void licenceMissing(String name) {
        showErrorMessageDialog(String.format("<html><body>The%s licence is missing!</body></html>", name != null && name.length() > 0 ? " '" + name + "'" : ""));
    }
    
    public static void showOutOfMemoryError() {
        showErrorMessageDialog("<html><body>Out of memory error! Try increasing the Java heap size ('Xmx' parameter in .conf file)</body></html>");
    }
    
}
