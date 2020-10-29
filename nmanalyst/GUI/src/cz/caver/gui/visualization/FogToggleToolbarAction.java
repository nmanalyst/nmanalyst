package cz.caver.gui.visualization;

import cz.caver.controller.settings.SettingsController;
import cz.caver.controller.settings.SettingsEvent;
import cz.caver.controller.settings.SettingsListener;
import java.awt.event.ActionEvent;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.actions.BooleanStateAction;

@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.FogToggleToolbarAction")
@ActionRegistration(displayName = "#CTL_FogToggleToolbarAction", lazy = false)
@ActionReferences({
    @ActionReference(path = "Toolbars/Tools", position = 30)
})
@Messages("CTL_FogToggleToolbarAction=Fog")
public final class FogToggleToolbarAction extends BooleanStateAction implements SettingsListener {

    private SettingsController settingsController;

    @Override
    protected void initialize() {
        super.initialize();
        settingsController = Lookup.getDefault().lookup(SettingsController.class);
        settingsController.addSettingsListener(this);
        setBooleanState(settingsController.isFogEnabled());
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        settingsController.setFogEnabled(!getBooleanState());
    }

    @Override
    public String getName() {
        return Bundle.CTL_FogToggleToolbarAction();
    }

    @Override
    protected String iconResource() {
        return "resources/fog.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public void settingsChanged(SettingsEvent e) {
        setBooleanState(settingsController.isFogEnabled());
    }
}
