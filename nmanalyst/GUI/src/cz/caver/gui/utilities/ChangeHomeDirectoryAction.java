package cz.caver.gui.utilities;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.NbBundle;

/**
 * The action is not available through menu since it can be performed through
 * the {@code GeneralPanel} in application settings.
 */
@ActionID(
        category = "File",
        id = "com.caversoft.configuration.gui.ChangeHomeDirectoryAction")
@ActionRegistration(
        displayName = "#CTL_ChangeHomeDirectory")
//@ActionReference(path = "Menu/File", position = 1965)
@NbBundle.Messages("CTL_ChangeHomeDirectory=Change Home Directory")
public final class ChangeHomeDirectoryAction implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        ChangeDirectoryDialog cdd = new ChangeDirectoryDialog(null);
        cdd.setTitle("Change application home directory");
        cdd.setVisible(true);
    }
    
}
