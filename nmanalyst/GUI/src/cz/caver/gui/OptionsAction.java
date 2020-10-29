package cz.caver.gui;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import org.netbeans.api.options.OptionsDisplayer;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.NbBundle.Messages;

@ActionID(category = "Window", id = "cz.caver.gui.OptionsAction")
@ActionRegistration(displayName = "#CTL_OptionsAction", iconBase="resources/settings.png")
@ActionReference(path = "Menu/File", position = 85)
@Messages("CTL_OptionsAction=Application Settings")
public final class OptionsAction implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        OptionsDisplayer.getDefault().open();          
    }
    
}
