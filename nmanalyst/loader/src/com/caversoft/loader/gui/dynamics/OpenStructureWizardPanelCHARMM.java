package com.caversoft.loader.gui.dynamics;

import java.io.File;
import javax.swing.event.ChangeListener;
import org.openide.WizardDescriptor;
import org.openide.util.ChangeSupport;
import org.openide.util.HelpCtx;

public class OpenStructureWizardPanelCHARMM implements WizardDescriptor.Panel<WizardDescriptor> {

    /**
     * The visual component that displays this panel. If you need to access the
     * component from this class, just use getComponent().
     */
    private OpenStructureVisualPanelCHARMM component;
    /**
     * Data model.
     */
    private WizardDescriptor model;
    /**
     * Change support.
     */
    private ChangeSupport cs = new ChangeSupport(this);
    
    // Get the visual component for the panel. In this template, the component
    // is kept separate. This can be more efficient: if the wizard is created
    // but never displayed, or not all panels are displayed, it is better to
    // create only those which really need to be visible.
    @Override
    public OpenStructureVisualPanelCHARMM getComponent() {
        if (component == null) {
            component = new OpenStructureVisualPanelCHARMM();
            component.addPropertyChangeListener(e -> {
                if (OpenStructureVisualPanelCHARMM.TOPOLOGY.equals(e.getPropertyName())
                        || OpenStructureVisualPanelCHARMM.TRAJECTORIES.equals(e.getPropertyName())) {
                    cs.fireChange();
                }
            });
        }
        return component;
    }

    @Override
    public HelpCtx getHelp() {
        // Show no Help button for this panel:
        return HelpCtx.DEFAULT_HELP;
        // If you have context help:
        // return new HelpCtx(SampleWizardPanel1.class);
    }

    @Override
    public boolean isValid() {
        boolean valid = getComponent().validateDynamics();
        if (valid) {
            model.putProperty(WizardDescriptor.PROP_INFO_MESSAGE, null);
            model.putProperty(WizardDescriptor.PROP_ERROR_MESSAGE, null);
        } else {
            String message = getComponent().getMessage();
            if (getComponent().isEmpty()) {
                model.putProperty(WizardDescriptor.PROP_INFO_MESSAGE, message);
            } else {
                model.putProperty(WizardDescriptor.PROP_ERROR_MESSAGE, message);
            }
        }
        return valid;
    }

    @Override
    public final void addChangeListener(ChangeListener l) {
        cs.addChangeListener(l);
    }

    @Override
    public final void removeChangeListener(ChangeListener l) {
        cs.removeChangeListener(l);
    }
    
    // You can use a settings object to keep track of state. Normally the
    // settings object will be the WizardDescriptor, so you can use
    // WizardDescriptor.getProperty & putProperty to store information entered
    // by the user.
    @Override
    public void readSettings(WizardDescriptor settings) {
        model = settings;
    }

    @Override
    public void storeSettings(WizardDescriptor settings) {
        File[] files = component.getSelectedFiles();
        settings.putProperty("selectedFiles", files);
    }
    
}
