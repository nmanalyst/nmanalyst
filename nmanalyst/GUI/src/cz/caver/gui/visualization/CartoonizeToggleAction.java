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

@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.CartoonizeToggleAction")
@ActionRegistration(displayName = "#CTL_CartoonizeToggleAction", lazy=false)
@ActionReferences({
    @ActionReference(path = "Menu/Development", position = 15)
})
@Messages("CTL_CartoonizeToggleAction=Toon (VDW, Balls & Sticks, Surface)")
public final class CartoonizeToggleAction extends BooleanStateAction implements SettingsListener {

    private SettingsController settingsController;

    @Override
    protected void initialize() {
        super.initialize();
        settingsController = Lookup.getDefault().lookup(SettingsController.class);
        settingsController.addSettingsListener(this);
        setBooleanState(settingsController.isToonShadersEnabled());
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        settingsController.setToonShadersEnabled(!getBooleanState());
    }

    @Override
    public String getName() {
        return Bundle.CTL_CartoonizeToggleAction();        
    }

    @Override
    protected String iconResource() {
        if (getBooleanState()) {
            return "resources/hook.png";
        }
        return "resources/empty.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public void settingsChanged(SettingsEvent e) {
        setBooleanState(settingsController.isToonShadersEnabled());
    }
}
