package cz.caver.gui.utilities;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.NbBundle.Messages;

//@ActionID(category = "Help", id = "cz.caver.gui.utilities.AboutAction")
//@ActionRegistration(displayName = "#CTL_AboutAction")
//@ActionReference(path = "Menu/Help", position = 1250)
@Messages("CTL_AboutAction=About NMAnalyst")
public final class AboutAction implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        AboutDialog dialog = new AboutDialog();
        dialog.setVisible(true);
    }
}
