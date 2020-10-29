package cz.caver.gui.visualization;

import cz.caver.controller.settings.SettingsController;
import cz.caver.controller.settings.SettingsEvent;
import cz.caver.controller.settings.SettingsListener;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenuItem;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.actions.BooleanStateAction;
import org.openide.util.actions.Presenter;

@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.FogToggleAction")
@ActionRegistration(displayName = "#CTL_FogToggleAction", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/View", position = 40)
})
@Messages("CTL_FogToggleAction=Scene Fog")
public final class FogToggleAction extends BooleanStateAction implements SettingsListener, Presenter.Menu {

    private SettingsController settingsController;
    private JCheckBoxMenuItem abc = null;

    @Override
    protected void initialize() {
        super.initialize();
        settingsController = Lookup.getDefault().lookup(SettingsController.class);
        settingsController.addSettingsListener(this);
        setBooleanState(settingsController.isFogEnabled());
    }

    @Override
    public String getName() {
        return Bundle.CTL_FogToggleAction();
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public void settingsChanged(SettingsEvent e) {
        boolean state = settingsController.isFogEnabled();
        
        setBooleanState(state);
        abc.setSelected(state);
    }

    @Override
    public JMenuItem getMenuPresenter() {
        if (abc == null) {
            abc = new JCheckBoxMenuItem(Bundle.CTL_FogToggleAction(), null);            
        }
        
        abc.setSelected(getBooleanState());
        abc.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                settingsController.setFogEnabled(!getBooleanState());
            }
        });
        return abc;
    }
}
