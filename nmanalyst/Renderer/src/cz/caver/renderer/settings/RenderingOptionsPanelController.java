package cz.caver.renderer.settings;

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

/**
 * Rendering options GUI panel controller.
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 */
@OptionsPanelController.SubRegistration(
        location = "Structure",
        displayName = "#AdvancedOption_DisplayName_Rendering",
        keywords = "#AdvancedOption_Keywords_Rendering",
        keywordsCategory = "Structure/Rendering")
@NbBundle.Messages({
    "AdvancedOption_DisplayName_Rendering=Rendering",
    "AdvancedOption_Keywords_Rendering=rendering"
})
public final class RenderingOptionsPanelController extends OptionsPanelController {

    private RenderingPanel panel;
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
        // need not do anything special, if no changes have been persisted yet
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

    private RenderingPanel getPanel() {
        if (panel == null) {
            panel = new RenderingPanel(this);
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
        return NbPreferences.forModule(RendererSettings.class);
    }

    public static Map<String, Object> getCurrentState() {
        Map<String, Object> state = new HashMap<>();
        
        state.put(RendererSettings.LINE_WIDTH.name(), getLineWidthParam());
        state.put(RendererSettings.VDW_SCALE_FACTOR.name(), getVdwScaleFactor());
        state.put(RendererSettings.AO_WEIGHT.name(), getAOWeight());
        state.put(RendererSettings.DISPLAY_SCENE_CENTER_COORDS.name(), getDisplaySceneCenterCoords());
        state.put(RendererSettings.INTERPOLATE_DYNAMICS_TUNNELS.name(), getInterpolateDynamicsTunnel());
        state.put(RendererSettings.LOADER_CENTER_STRUCTURE_WHEN_LOADED.name(), getCenterWhenLoaded());
        state.put(RendererSettings.SHOW_VALENCES.name(), getShowValences());
        state.put(RendererSettings.TOON_SHADING_ENABLED.name(), isToonShadingEnabled());
        state.put(RendererSettings.WIREFRAME_RENDERING_ENABLED.name(), isWireframeRenderingEnabled());
        state.put(RendererSettings.CLIP_PLANES_SIZE.name(), getClipPlaneSize());
                
        return state;
    }
    
    public static float getLineWidthParam() {
        return getPreferences().getFloat(
                RendererSettings.LINE_WIDTH.name(),
                RendererSettings.LINE_WIDTH.getFloatDefaultValue());
    }
    
    public static void setLineWidthParam(float value) {
        getPreferences().putFloat(RendererSettings.LINE_WIDTH.name(), value);
    }
    
    public static float getVdwScaleFactor() {
        return getPreferences().getFloat(
                RendererSettings.VDW_SCALE_FACTOR.name(),
                RendererSettings.VDW_SCALE_FACTOR.getFloatDefaultValue());
    }
    
    public static void setVdwScaleFactor(float value) {
        getPreferences().putFloat(RendererSettings.VDW_SCALE_FACTOR.name(), value);
    }
    
    public static float getAOWeight() {
        return getPreferences().getFloat(
                RendererSettings.AO_WEIGHT.name(),
                RendererSettings.AO_WEIGHT.getFloatDefaultValue());
    }
    
    public static void setAOWeight(float value) {
        getPreferences().putFloat(RendererSettings.AO_WEIGHT.name(), value);
    }
    
    @Deprecated
    public static boolean getDisplaySceneCenterCoords() {
        return getPreferences().getBoolean(
                RendererSettings.DISPLAY_SCENE_CENTER_COORDS.name(),
                RendererSettings.DISPLAY_SCENE_CENTER_COORDS.getBooleanDefaultValue());
    }
    
    @Deprecated
    public static void setDisplaySceneCenterCoords(boolean value) {
        getPreferences().putBoolean(RendererSettings.DISPLAY_SCENE_CENTER_COORDS.name(), value);
    }
    
    public static boolean getInterpolateDynamicsTunnel() {
        return getPreferences().getBoolean(
                RendererSettings.INTERPOLATE_DYNAMICS_TUNNELS.name(),
                RendererSettings.INTERPOLATE_DYNAMICS_TUNNELS.getBooleanDefaultValue());
    }
    
    public static void setInterpolateDynamicsTunnel(boolean value) {
        getPreferences().putBoolean(RendererSettings.INTERPOLATE_DYNAMICS_TUNNELS.name(), value);        
    }       
    
    public static boolean getCenterWhenLoaded() {
        return getPreferences().getBoolean(
                RendererSettings.LOADER_CENTER_STRUCTURE_WHEN_LOADED.name(),
                RendererSettings.LOADER_CENTER_STRUCTURE_WHEN_LOADED.getBooleanDefaultValue());
    }
    
    public static void setCenterWhenLoaded(boolean value) {
        getPreferences().putBoolean(RendererSettings.LOADER_CENTER_STRUCTURE_WHEN_LOADED.name(), value);
    }
    
    public static boolean getShowValences() {
        return getPreferences().getBoolean(
                RendererSettings.SHOW_VALENCES.name(),
                RendererSettings.SHOW_VALENCES.getBooleanDefaultValue());
    }
    
    public static void setShowValences(boolean value) {
        getPreferences().putBoolean(RendererSettings.SHOW_VALENCES.name(), value);
    }
    
    public static boolean isToonShadingEnabled() {
        return getPreferences().getBoolean(
                RendererSettings.TOON_SHADING_ENABLED.name(),
                RendererSettings.TOON_SHADING_ENABLED.getBooleanDefaultValue());
    }
    
    public static void setToonShadingEnabled(boolean enabled) {
        getPreferences().putBoolean(RendererSettings.TOON_SHADING_ENABLED.name(), enabled);
    }
    
    public static boolean isWireframeRenderingEnabled() {
        return getPreferences().getBoolean(
                RendererSettings.WIREFRAME_RENDERING_ENABLED.name(),
                RendererSettings.WIREFRAME_RENDERING_ENABLED.getBooleanDefaultValue());
    }
    
    public static void setWireframeRenderingEnabled(boolean enabled) {
        getPreferences().putBoolean(RendererSettings.WIREFRAME_RENDERING_ENABLED.name(), enabled);
    }
    
    public static float getClipPlaneSize() {
        return getPreferences().getFloat(
                RendererSettings.CLIP_PLANES_SIZE.name(),
                RendererSettings.CLIP_PLANES_SIZE.getFloatDefaultValue());
    }
    
    public static void setClipPlaneSize(float size) {
        getPreferences().putFloat(RendererSettings.CLIP_PLANES_SIZE.name(), size);
    }
    
}
