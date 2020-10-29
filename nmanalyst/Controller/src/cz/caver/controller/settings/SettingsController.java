package cz.caver.controller.settings;

import com.caversoft.color.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.vecmath.Vector3f;
import org.openide.util.lookup.ServiceProvider;

/**
 * Class managing the application's settings.
 */
@ServiceProvider(service = SettingsController.class)
public class SettingsController {

    /**
     * Contains all registered settings event listeners.
     */
    private List<SettingsListener> listeners;
    /**
     * Caver localization settings.
     */
    private Locale caverLocale;
    /**
     * Path from where was PDB file successfully opened last time.
     */
    //private String pathToPdb;
    /**
     * Path where PDB file was exported last time.
     */
    private String pathToPdbExport;
    /**
     * Path to where was screenshot successfully saved last time.
     */
    private String pathToScreen;
    /**
     * Path from where was workspace successfully opened last time.
     */
    //private String pathToLoadWorkspace;
    /**
     * Path to where was workspace successfully saved last time.
     */
    private String pathToSaveWorkspace;
    /**
     * Setting for fog in all shaders in the application.
     */
    private boolean fogEnabled;
    /**
     * Setting for orthographic projection.
     */
    private boolean orthographicProjectionEnabled;
    /**
     * Setting for automatic mouse dragging rotations.
     */
    private boolean automaticRotationEnabled;
    /**
     * Setting for selection highlighting.
     */
    private boolean selectionHighlightingEnabled;
    /**
     * Limit value for displaying large channel spheres.
     */
    private float channelSphereRadiusLimit;
    /**
     * Channel selection highlight enabled flag.
     */
    private boolean channelSelectionHighlightEnabled;
    /**
     * Multiple bonds visualization enabled flag.
     */
    private boolean multipleBondsVisualizationEnabled;
    /**
     * Interpolated bonds visualization enabled flag.
     */
    private boolean interpolatedBondsVisualizationEnabled;
    /**
     * Enables cartoon effect in shaders.
     */
    private boolean toonShadersEnabled;
    /**
     * Default color for visualized clip plane.
     */
    private Vector3f defaultClipPlaneColor;
    /**
     * Color of binding site used in tunel computation.
     */
    private Color bindingSiteColor;
    /**
     * Show center of the scene during scene rotations
     */
    private boolean showCenterEnabled;
    /**
     * Width of strands (arrows) in cartoon secondary structure visualisation.
     */
    public float cartoonStrandWidth = 1f;
    /**
     * Width of helix stripe in cartoon secondary structure visualisation.
     */
    public float cartoonHelixWidth = 2f;
    /**
     * Scaling og helix radius in cartoon secondary structure visualisation.
     * Represented as difference from default radius (0 = default, positive
     * number = larger, negative number = smaller).
     */
    public float cartoonHelixRadiusScale = 0f;
    /**
     * Showing fps and ms on/off
     */
    private boolean showPerformance;
    /**
     * Interval between successive fps measurements in seconds
     */
    private float performanceShowInterval;
    /**
     * fps and ms always visible
     */
    private boolean forceAlwaysShowPerformance;
    /**
     * Determines whether tunnel defined on snapshot i but not defined on
     * snapshot i+1 will just dissapear instantly or it's dissapearing will be
     * animated smoothly.
     */
    private boolean dissapearingTunnelsAnimated = false;

    public SettingsController() {
        listeners = new ArrayList<>();

        caverLocale = new Locale("en", "us");
        Locale.setDefault(caverLocale);

        //predefinedBondsHiglighted = false;
        fogEnabled = true;

        orthographicProjectionEnabled = false;
        automaticRotationEnabled = false;
        selectionHighlightingEnabled = true;

        channelSphereRadiusLimit = 25f;
        channelSelectionHighlightEnabled = true;

        multipleBondsVisualizationEnabled = true;
        interpolatedBondsVisualizationEnabled = true;
        toonShadersEnabled = false;
        showCenterEnabled = false;

        bindingSiteColor = new Color(0.976f, 0.498f, 0.0f);
        defaultClipPlaneColor = new Vector3f(0.404f, 0.613f, 0.71f);

        showPerformance = true;
        performanceShowInterval = .3f;
        forceAlwaysShowPerformance = true;
    }

    /**
     * Adds a settings event listener to collection of listeners.
     *
     * @param l given settings event listener to add
     */
    public void addSettingsListener(SettingsListener l) {
        listeners.add(l);
    }

    public Locale getLocale() {
        return caverLocale;
    }

//    public String getPathToPdb() {
//        return pathToPdb;
//    }
//
//    public void setPathToPdb(String pathToPdb) {
//        this.pathToPdb = pathToPdb;
//    }
    public String getPathToPdbExport() {
        return pathToPdbExport;
    }

    public void setPathToPdbExport(String pathToPdbExport) {
        this.pathToPdbExport = pathToPdbExport;
    }

//    public String getPathToLoadWorkspace() {
//        return pathToLoadWorkspace;
//    }
//
//    public void setPathToLoadWorkspace(String pathToWorkspace) {
//        this.pathToLoadWorkspace = pathToWorkspace;
//    }
    public String getPathToSaveWorkspace() {
        return pathToSaveWorkspace;
    }

    public void setPathToSaveWorkspace(String pathToSaveWorkspace) {
        this.pathToSaveWorkspace = pathToSaveWorkspace;
    }

    public boolean isFogEnabled() {
        return fogEnabled;
    }

    public void setFogEnabled(boolean enabled) {
        this.fogEnabled = enabled;
        fireSettingsChangedEvent();
    }

    public boolean isOrthographicProjectionEnabled() {
        return orthographicProjectionEnabled;
    }

    public void setOrthographicProjectionEnabled(boolean enabled) {
        this.orthographicProjectionEnabled = enabled;
        fireSettingsChangedEvent();
    }

    public boolean isAutomaticStructureRotationEnabled() {
        return automaticRotationEnabled;
    }

    public void setAutomaticStructureRotationEnabled(boolean enabled) {
        automaticRotationEnabled = enabled;
        fireSettingsChangedEvent();
    }

    public boolean isSelectionHighlightingEnabled() {
        return selectionHighlightingEnabled;
    }

    public void setSelectionHighlightingEnabled(boolean enabled) {
        selectionHighlightingEnabled = enabled;
        fireSettingsChangedEvent();
    }

    public float getChannelSphereRadiusLimit() {
        return channelSphereRadiusLimit;
    }

    public boolean isChannelSelectionHighlightEnabled() {
        return channelSelectionHighlightEnabled;
    }

    public void setChannelSelectionHighlightEnabled(boolean enabled) {
        channelSelectionHighlightEnabled = enabled;
        fireSettingsChangedEvent();
    }

    public boolean isMultipleBondsVisualizationEnabled() {
        return multipleBondsVisualizationEnabled;
    }

    public void setMultipleBondsVisualizationEnabled(boolean enabled) {
        multipleBondsVisualizationEnabled = enabled;
        fireSettingsChangedEvent();
    }

    public boolean isInterpolatedBondsVisualizationEnabled() {
        return interpolatedBondsVisualizationEnabled;
    }

    public void setInterpolatedBondsVisualizationEnabled(boolean enabled) {
        interpolatedBondsVisualizationEnabled = enabled;
        fireSettingsChangedEvent();
    }

    public boolean isToonShadersEnabled() {
        return toonShadersEnabled;
    }

    public void setToonShadersEnabled(boolean enabled) {
        toonShadersEnabled = enabled;
        fireSettingsChangedEvent();
    }

    public boolean isShowCenterEnabled() {
        return showCenterEnabled;
    }

    public void setShowCenterEnabled(boolean showCenterEnabled) {
        this.showCenterEnabled = showCenterEnabled;
        fireSettingsChangedEvent();
    }

    public Vector3f getDefaultClipPlaneColor() {
        return defaultClipPlaneColor;
    }

    public void setDefaultClipPlaneColor(Vector3f defaultClipPlaneColor) {
        this.defaultClipPlaneColor = defaultClipPlaneColor;
    }

    public Color getBindingSiteColor() {
        return bindingSiteColor;
    }

    public void setBindingSiteColor(Color bindingSiteColor) {
        this.bindingSiteColor = bindingSiteColor;
    }

    public float getCartoonHelixRadiusScale() {
        return cartoonHelixRadiusScale;
    }

    public void setCartoonHelixRadiusScale(float cartoonHelixRadiusScale) {
        this.cartoonHelixRadiusScale = cartoonHelixRadiusScale;
    }

    public float getCartoonHelixWidth() {
        return cartoonHelixWidth;
    }

    public void setCartoonHelixWidth(float cartoonHelixWidth) {
        this.cartoonHelixWidth = cartoonHelixWidth;
    }

    public float getCartoonStrandWidth() {
        return cartoonStrandWidth;
    }

    public void setCartoonStrandWidth(float cartoonStrandWidth) {
        this.cartoonStrandWidth = cartoonStrandWidth;
    }

    /**
     * Lets all the registered listeners know, that the background color has
     * changed.
     */
    private void fireSettingsChangedEvent() {
        if (!listeners.isEmpty()) {
            SettingsEvent event = new SettingsEvent(this);
            for (int i = 0; i < listeners.size(); i++) {
                listeners.get(i).settingsChanged(event);
            }
        }
    }

//    /**
//     * Lets all the registered listeners know, that the background color has
//     * changed.
//     */
//    private void fireColorsChangedEvent() {
//        if (!settingsEventListeners.isEmpty()) {
//            for (int i = 0; i < settingsEventListeners.size(); i++) {
//                settingsEventListeners.get(i).colorsChanged();
//            }
//        }
//    }
    public float getPerformanceShowInterval() {
        return performanceShowInterval;
    }

    public void setPerformanceShowInterval(float performanceShowInterval) {
        this.performanceShowInterval = performanceShowInterval;
    }

    public boolean isShowPerformance() {
        return showPerformance;
    }

    public void setShowPerformance(boolean showPerformance) {
        this.showPerformance = showPerformance;
    }

    public boolean isForceAlwaysShowPerformance() {
        return forceAlwaysShowPerformance;
    }

    public void setForceAlwaysShowPerformance(boolean forceAlwaysShowPerformance) {
        this.forceAlwaysShowPerformance = forceAlwaysShowPerformance;
    }

    public boolean isDissapearingTunnelsAnimated() {
        return dissapearingTunnelsAnimated;
    }
    
}
