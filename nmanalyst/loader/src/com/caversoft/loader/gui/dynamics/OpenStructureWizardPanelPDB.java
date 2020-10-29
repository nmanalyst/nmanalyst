package com.caversoft.loader.gui.dynamics;

import com.caversoft.loader.StructureFileFormat;
import java.io.File;
import javax.swing.event.ChangeListener;
import org.openide.WizardDescriptor;
import org.openide.util.ChangeSupport;
import org.openide.util.HelpCtx;

public class OpenStructureWizardPanelPDB implements WizardDescriptor.Panel<WizardDescriptor> {

    public static final String DYNAMICS = "dynamics";
    
    /**
     * The visual component that displays this panel. If you need to access the
     * component from this class, just use getComponent().
     */
    private OpenStructureVisualPanelPDB component;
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
    public OpenStructureVisualPanelPDB getComponent() {
        if (component == null) {
            component = new OpenStructureVisualPanelPDB();
            component.addPropertyChangeListener(e -> {
                if (OpenStructureVisualPanelPDB.FILES.equals(e.getPropertyName())) {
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
        model.putProperty(WizardDescriptor.PROP_INFO_MESSAGE, getComponent().getMessage());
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
        // add possibly pre-selected files, e.g., forwared from opening static structure
        File[] pdbFiles = (File[]) settings.getProperty(OpenStructureWizardPanel.SELECTED_FILES);
        if (pdbFiles != null) {
            getComponent().setSelectedFiles(pdbFiles);
        }
    }

    @Override
    public void storeSettings(WizardDescriptor settings) {
        // type File[]
        settings.putProperty(OpenStructureWizardPanel.SELECTED_FILES, component.getSelectedFiles());
        // type boolean
        settings.putProperty(DYNAMICS, component.isDynamic());
        settings.putProperty(OpenStructureWizardPanel.FORMAT, StructureFileFormat.PDB);
    }
    
}
