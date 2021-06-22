package com.caversoft.core.gui.documentation;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.NbBundle.Messages;

/**
 * Displays license agreement PDF document.
 * <p>
 * <b>Note:</b> Inactive in version 2.0.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
//@ActionID(category = "Help", id = "cz.caver.gui.help.LicenseAgreementAction")
//@ActionRegistration(displayName = "#CTL_LicenseAgreementAction")
//@ActionReference(path = "Menu/Help", position = 150, separatorAfter = 175)
//@Messages("CTL_LicenseAgreementAction=License Agreement")
public final class LicenseAgreementAction implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        LicenceAgreementDialog dlg = new LicenceAgreementDialog(null, true);
        dlg.setVisible(true);        
    }
    
}
