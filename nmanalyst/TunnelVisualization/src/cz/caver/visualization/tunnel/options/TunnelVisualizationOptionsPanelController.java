package cz.caver.visualization.tunnel.options;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.prefs.Preferences;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import org.netbeans.spi.options.OptionsPanelController;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.NbPreferences;

//@OptionsPanelController.TopLevelRegistration(
//        categoryName = "#OptionsCategory_Name_TunnelVisualization",
//        iconBase = "resources/residue_graph_contours.png",
//        keywords = "#OptionsCategory_Keywords_TunnelVisualization",
//        keywordsCategory = "TunnelVisualization",
//        position = 600
//)
@org.openide.util.NbBundle.Messages({
    "OptionsCategory_Name_TunnelVisualization=<html><div style=\"text-align: center\">Residue Graph<br/>Contours</div></html>",
    "OptionsCategory_Keywords_TunnelVisualization=residue graph, contours"
})
public final class TunnelVisualizationOptionsPanelController extends OptionsPanelController {

    private TunnelVisualizationPanel panel;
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
        // need not do anything special, if no changes have been persisted yet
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

    private TunnelVisualizationPanel getPanel() {
        if (panel == null) {
            panel = new TunnelVisualizationPanel(this);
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
        return NbPreferences.forModule(TunnelVisualizationOptions.class);
    }
    
    public static boolean getAskBeforeRecomputeContours() {
        return getPreferences().getBoolean(
                TunnelVisualizationOptions.ASK_BEFORE_RECOMPUTE_CONTOURS.name(),
                TunnelVisualizationOptions.ASK_BEFORE_RECOMPUTE_CONTOURS.getBooleanDefaultValue());
    }
    
    public static void setAskBeforeRecomputeContours(boolean ask) {
        getPreferences().putBoolean(TunnelVisualizationOptions.ASK_BEFORE_RECOMPUTE_CONTOURS.name(), ask);
    }
    
    public static int getTunnelDirectionSpheres() {
        return getPreferences().getInt(
                TunnelVisualizationOptions.TUNNEL_DIRECTION_SPHERES.name(),
                TunnelVisualizationOptions.TUNNEL_DIRECTION_SPHERES.getIntDefaultValue());
    }
    
    public static void setTunnelDirectionSpheres(int spheres) {
        getPreferences().putInt(TunnelVisualizationOptions.TUNNEL_DIRECTION_SPHERES.name(), spheres);
    }

}
