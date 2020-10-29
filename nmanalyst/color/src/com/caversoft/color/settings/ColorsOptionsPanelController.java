package com.caversoft.color.settings;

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

@OptionsPanelController.SubRegistration(
        location = "Structure",
        displayName = "#AdvancedOption_DisplayName_Colors",
        keywords = "#AdvancedOption_Keywords_Colors",
        keywordsCategory = "Structure/Colors")
@org.openide.util.NbBundle.Messages({"AdvancedOption_DisplayName_Colors=Colors", "AdvancedOption_Keywords_Colors=colors"})
public final class ColorsOptionsPanelController extends OptionsPanelController {

    private ColorsPanel panel;
    private final PropertyChangeSupport pcs = new PropertyChangeSupport(this);
    private boolean changed;
    /**
     * Cache. Due to heavy use of {@link #getColorCarbons} during rendering.
     */
    private static Boolean colorCarbons;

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

    private ColorsPanel getPanel() {
        if (panel == null) {
            panel = new ColorsPanel(this);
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
        return NbPreferences.forModule(ColorSettings.class);
    }
    
    public static boolean getAskIfSaveScheme() {
        return getPreferences().getBoolean(
                ColorSettings.ASK_IF_SAVE_SCHEME.name(),
                ColorSettings.ASK_IF_SAVE_SCHEME.getBooleanDefaultValue());
    }
    
    public static void setAskIfSaveScheme(boolean value) {
        getPreferences().putBoolean(ColorSettings.ASK_IF_SAVE_SCHEME.name(), value);
    }
    
    public static boolean getColorCarbons() {
        if (colorCarbons == null) {
                colorCarbons = getPreferences().getBoolean(
                        ColorSettings.COLOR_CARBONS.name(),
                        ColorSettings.COLOR_CARBONS.getBooleanDefaultValue());
        }
        return colorCarbons;
    }
    
    public static void setColorCarbons(boolean value) {
        getPreferences().putBoolean(ColorSettings.COLOR_CARBONS.name(), value);
        colorCarbons = value;
    }
    
    public static Map<String, Object> getCurrentState() {
        Map<String, Object> state = new HashMap<>();
        
        state.put(ColorSettings.ASK_IF_SAVE_SCHEME.name(), getAskIfSaveScheme());
        state.put(ColorSettings.COLOR_CARBONS.name(), getColorCarbons());
        
        return state;
    }
    
}
