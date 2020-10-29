package com.caversoft.loader.gui.options;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.HashMap;
import java.util.Map;
import java.util.prefs.Preferences;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import org.netbeans.spi.options.OptionsPanelController;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.util.NbPreferences;

/**
 * Loader options GUI panel controller.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@OptionsPanelController.TopLevelRegistration(
        categoryName = "#OptionsCategory_Name_Loading",
        iconBase = "resources/icons/structure_open24.png",
        keywords = "#OptionsCategory_Keywords_Loading",
        keywordsCategory = "Loader",
        position = 200
)
@NbBundle.Messages({
    "OptionsCategory_Name_Loading=Loading",
    "OptionsCategory_Keywords_Loading=loading"
})
public final class LoaderOptionsPanelController extends OptionsPanelController {

    private LoaderPanel panel;
    private final PropertyChangeSupport pcs = new PropertyChangeSupport(this);
    private boolean changed;

    @Override
    public void update() {
        getPanel().load();
        changed = false;
    }

    @Override
    public void applyChanges() {
        SwingUtilities.invokeLater(() -> {
            getPanel().store();
            changed = false;
        });
    }

    @Override
    public void cancel() {
        getPanel().rollback();
    }

    @Override
    public boolean isValid() {
        return getPanel().valid();
    }

    @Override
    public boolean isChanged() {
        return changed;
    }

    @Override
    public HelpCtx getHelpCtx() {
        return null; // new HelpCtx("...ID") if you have a help set
    }

    @Override
    public JComponent getComponent(Lookup masterLookup) {
        return getPanel();
    }

    @Override
    public void addPropertyChangeListener(PropertyChangeListener l) {
        pcs.addPropertyChangeListener(l);
    }

    @Override
    public void removePropertyChangeListener(PropertyChangeListener l) {
        pcs.removePropertyChangeListener(l);
    }

    private LoaderPanel getPanel() {
        if (panel == null) {
            panel = new LoaderPanel(this);
        }
        return panel;
    }

    void changed() {
        if (!changed) {
            changed = true;
            pcs.firePropertyChange(OptionsPanelController.PROP_CHANGED, false, true);
        }
        pcs.firePropertyChange(OptionsPanelController.PROP_VALID, null, null);
    }

    public static Preferences getPreferences() {
        return NbPreferences.forModule(LoaderOptions.class);
    }
    
    public static boolean getNotifyMissingCoordinates() {
        return getPreferences().getBoolean(
                LoaderOptions.NOTIFY_MISSING_COORDINATES.name(),
                LoaderOptions.NOTIFY_MISSING_COORDINATES.getBooleanDefaultValue());
    }
    
    public static void setNotifyMissingCoordinates(boolean value) {
        getPreferences().putBoolean(LoaderOptions.NOTIFY_MISSING_COORDINATES.name(), value);
    }
    
    public static boolean getAskMultipleFiles() {
        return getPreferences().getBoolean(
                LoaderOptions.ASK_MULTIPLE_FILES.name(),
                LoaderOptions.ASK_MULTIPLE_FILES.getBooleanDefaultValue());
    }
    
    public static void setAskMultipleFiles(boolean value) {
        getPreferences().putBoolean(LoaderOptions.ASK_MULTIPLE_FILES.name(), value);
    }
    
    public static boolean getMultipleFilesAsDynamics() {
        return getPreferences().getBoolean(
                LoaderOptions.MULTIPLE_FILES_AS_DYNAMICS.name(),
                LoaderOptions.MULTIPLE_FILES_AS_DYNAMICS.getBooleanDefaultValue());
    }
    
    public static void setMultipleFilesAsDynamics(boolean value) {
        getPreferences().putBoolean(LoaderOptions.MULTIPLE_FILES_AS_DYNAMICS.name(), value);
    }
    
    public static Map<String, Object> getCurrentState() {
        Map<String, Object> state = new HashMap<>();
        
        state.put(LoaderOptions.NOTIFY_MISSING_COORDINATES.name(), getNotifyMissingCoordinates());
        state.put(LoaderOptions.ASK_MULTIPLE_FILES.name(), getAskMultipleFiles());
        state.put(LoaderOptions.MULTIPLE_FILES_AS_DYNAMICS.name(), getMultipleFilesAsDynamics());
                
        return state;
    }

}
