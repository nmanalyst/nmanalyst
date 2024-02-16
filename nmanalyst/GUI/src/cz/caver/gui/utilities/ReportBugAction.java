package cz.caver.gui.utilities;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.NbBundle.Messages;

/**
 * Enables to report a user-described bug or feature request using <i>Help</i>
 * menu.
 * 
 * @author <a href="author03@nmanalyst.invalid">Katarína Furmanová</a>
 */
//@ActionID(category = "Help", id = "com.caversoft.core.gui.documentation.ReportBugAction")
//@ActionRegistration(displayName = "#CTL_ReportBugAction")
//@ActionReference(path = "Menu/Help", position = 180, separatorAfter = 190)
@Messages("CTL_ReportBugAction=Report Bug")
public final class ReportBugAction implements ActionListener {
    
    @Override
    public void actionPerformed(ActionEvent e) {
        ReportDialog rd = new ReportDialog();
        rd.setVisible(true);
    }
}
