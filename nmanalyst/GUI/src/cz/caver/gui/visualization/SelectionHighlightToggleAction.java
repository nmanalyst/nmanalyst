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

@ActionID(category = "Visualization", id = "cz.caver.gui.visualization.SelectionHighlightToggleAction")
@ActionRegistration(displayName = "#CTL_SelectionHighlightToggleAction", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/View", position = 10)
})
@Messages("CTL_SelectionHighlightToggleAction=Highlight Selection")
public final class SelectionHighlightToggleAction extends BooleanStateAction implements SettingsListener, Presenter.Menu {

    private SettingsController settingsController;

    @Override
    protected void initialize() {
        super.initialize();
        settingsController = Lookup.getDefault().lookup(SettingsController.class);
        settingsController.addSettingsListener(this);
        setBooleanState(settingsController.isSelectionHighlightingEnabled());
    }

    @Override
    public String getName() {
        return Bundle.CTL_SelectionHighlightToggleAction();
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public void settingsChanged(SettingsEvent e) {
        setBooleanState(settingsController.isSelectionHighlightingEnabled());
    }

    @Override
    public JMenuItem getMenuPresenter() {
        JCheckBoxMenuItem abc = new JCheckBoxMenuItem(Bundle.CTL_SelectionHighlightToggleAction(), null);
        abc.setSelected(getBooleanState());
        abc.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                settingsController.setSelectionHighlightingEnabled(!getBooleanState());
            }
        });
        return abc;
    }
}
