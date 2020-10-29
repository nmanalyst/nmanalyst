package com.caversoft.tunnel.gui.options;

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
 * Tunnel options GUI panel controller.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@OptionsPanelController.TopLevelRegistration(
        categoryName = "#OptionsCategory_Name_Tunnel",
        iconBase = "com/caversoft/tunnel/resources/tunnel_computation24.png",
        keywords = "#OptionsCategory_Keywords_Tunnel",
        keywordsCategory = "Tunnel",
        position = 500
)
@NbBundle.Messages({
    "OptionsCategory_Name_Tunnel=Tunnels",
    "OptionsCategory_Keywords_Tunnel=tunnels"
})
public final class TunnelOptionsPanelController extends OptionsPanelController {

    private TunnelPanel panel;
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

    private TunnelPanel getPanel() {
        if (panel == null) {
            panel = new TunnelPanel(this);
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
        return NbPreferences.forModule(TunnelOptions.class);
    }
    
    public static boolean getRestoreConfigOnStart() {
        return getPreferences().getBoolean(
                TunnelOptions.RESTORE_CONFIG_ON_START.name(),
                TunnelOptions.RESTORE_CONFIG_ON_START.getBooleanDefaultValue());
    }
    
    public static void setRestoreConfigOnStart(boolean value) {
        getPreferences().putBoolean(TunnelOptions.RESTORE_CONFIG_ON_START.name(), value);
    }
    
    public static Map<String, Object> getCurrentState() {
        Map<String, Object> state = new HashMap<>();
        
        state.put(TunnelOptions.RESTORE_CONFIG_ON_START.name(), getRestoreConfigOnStart());
        
        return state;
    }

}
