package com.caversoft.sites.settings;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.HashMap;
import java.util.Map;
import java.util.prefs.Preferences;
import javax.swing.JComponent;
import org.netbeans.spi.options.OptionsPanelController;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.util.NbPreferences;

//@OptionsPanelController.SubRegistration(
//        location = "Structure",
//        displayName = "#AdvancedOption_DisplayName_BindingSites",
//        keywords = "#AdvancedOption_Keywords_BindingSites",
//        keywordsCategory = "Structure/BindingSites")
@NbBundle.Messages({
    "AdvancedOption_DisplayName_BindingSites=Binding Sites",
    "AdvancedOption_Keywords_BindingSites=binding sites"
})
public final class SiteOptionsPanelController extends OptionsPanelController {

    private StructureSettingsPanel panel;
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

    private StructureSettingsPanel getPanel() {
        if (panel == null) {
            panel = new StructureSettingsPanel();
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
        return NbPreferences.forModule(StructureSettings.class);
    }
    
    public static Map<String, Object> getCurrentState() {
        Map<String, Object> state = new HashMap<>();
        
        state.put(StructureSettings.STRUCTURE_SELECTED_CSA_LIBRARY, getPreferences().get(StructureSettings.STRUCTURE_SELECTED_CSA_LIBRARY, StructureSettings.STRUCTURE_SELECTED_CSA_LIBRARY_DEFAULT_VALUE));
        state.put(StructureSettings.STRUCTURE_USE_CSA_LIBRARY, getPreferences().getBoolean(StructureSettings.STRUCTURE_USE_CSA_LIBRARY, StructureSettings.STRUCTURE_USE_CSA_LIBRARY_DEFAULT_VALUE));
        state.put(StructureSettings.STRUCTURE_USE_UNIPROT_LIBRARY, getPreferences().getBoolean(StructureSettings.STRUCTURE_USE_UNIPROT_LIBRARY, StructureSettings.STRUCTURE_USE_UNIPROT_LIBRARY_DEFAULT_VALUE));
        state.put(StructureSettings.STRUCTURE_USE_LIGASITE_LIBRARY, getPreferences().getBoolean(StructureSettings.STRUCTURE_USE_LIGASITE_LIBRARY, StructureSettings.STRUCTURE_USE_LIGASITE_LIBRARY_DEFAULT_VALUE));
        
        return state;
    }
    
    public static String getSelectedCSALibrary() {
        return getPreferences().get(StructureSettings.STRUCTURE_SELECTED_CSA_LIBRARY, StructureSettings.STRUCTURE_SELECTED_CSA_LIBRARY_DEFAULT_VALUE);
    }
    
    public static void setSelectedCSALibrary(String library) {
        getPreferences().put(StructureSettings.STRUCTURE_SELECTED_CSA_LIBRARY, library);
    }
    
    public static boolean isCSALibraryUsed() {
        return getPreferences().getBoolean(StructureSettings.STRUCTURE_USE_CSA_LIBRARY, StructureSettings.STRUCTURE_USE_CSA_LIBRARY_DEFAULT_VALUE);
    }
    
    public static void setUseCSALibrary(boolean state) {
        getPreferences().putBoolean(StructureSettings.STRUCTURE_USE_CSA_LIBRARY, state);
    }
    
    public static boolean isUniprotLibraryUsed() {
        return getPreferences().getBoolean(StructureSettings.STRUCTURE_USE_UNIPROT_LIBRARY, StructureSettings.STRUCTURE_USE_UNIPROT_LIBRARY_DEFAULT_VALUE);
    }
    
    public static void setUseUniprotLibrary(boolean state) {
        getPreferences().putBoolean(StructureSettings.STRUCTURE_USE_UNIPROT_LIBRARY, state);
    }
    
    public static boolean isLigASiteLibraryUsed() {
        return getPreferences().getBoolean(StructureSettings.STRUCTURE_USE_LIGASITE_LIBRARY, StructureSettings.STRUCTURE_USE_LIGASITE_LIBRARY_DEFAULT_VALUE);
    }
    
    public static void setUseLigASiteLibrary(boolean state) {
        getPreferences().putBoolean(StructureSettings.STRUCTURE_USE_LIGASITE_LIBRARY, state);
    }
    
}
