package cz.caver.gui.settings;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.HashMap;
import java.util.Map;
import java.util.prefs.Preferences;
import javax.swing.JComponent;
import org.netbeans.spi.options.OptionsPanelController;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.NbPreferences;

@OptionsPanelController.TopLevelRegistration(
        categoryName = "#OptionsCategory_Name_GUI",
        iconBase = "resources/gui_settings_icon.png",
        keywords = "#OptionsCategory_Keywords_GUI",
        keywordsCategory = "GUI",
        position = 700)
@org.openide.util.NbBundle.Messages({"OptionsCategory_Name_GUI=GUI", "OptionsCategory_Keywords_GUI=gui"})
public final class GUIOptionsPanelController extends OptionsPanelController {

    private GUIPanel panel;
    private final PropertyChangeSupport pcs = new PropertyChangeSupport(this);
    private boolean changed;

    @Override
    public void update() {
        getPanel().load();
        changed = false;
    }

    @Override
    public void applyChanges() {
        getPanel().store();
        changed = false;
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

    private GUIPanel getPanel() {
        if (panel == null) {
            panel = new GUIPanel(this);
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
        return NbPreferences.forModule(GUIOptions.class);
    }

    public static boolean getAskRemove() {
        return getPreferences().getBoolean(
                GUIOptions.ASK_REMOVE.name(), GUIOptions.ASK_REMOVE.getBooleanDefaultValue());
    }
    
    public static void setAskRemove(boolean value) {
        getPreferences().putBoolean(GUIOptions.ASK_REMOVE.name(), value);
    }
    
    public static Map<String, Object> getCurrentState() {
        Map<String, Object> state = new HashMap<>();
        
        state.put(GUIOptions.ASK_REMOVE.name(), getAskRemove());
        
        return state;
    }
    
}
