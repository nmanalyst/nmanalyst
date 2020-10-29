package cz.caver.renderer.settings;

import com.caversoft.core.options.OptionSupport;

/**
 * Renderer options that are accessible as global application settings.
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 */
public enum RendererSettings {
    
    /**
     * Default showing center of selected object.
     * 
     * @deprecated unwanted feature
     */
    @Deprecated
    DISPLAY_SCENE_CENTER_COORDS(true),
    /**
     * Default no tunnel interpolation in dynamics.
     */
    INTERPOLATE_DYNAMICS_TUNNELS(false),
    /**
     * Scale factor of atoms rendered by Van der Waals visualization strategy.
     */
    VDW_SCALE_FACTOR(1.0f),
    /**
     * Width of lines in rendering.
     */
    LINE_WIDTH(1.5f),
    /**
     * Clip planes size.
     */
    CLIP_PLANES_SIZE(0.25f),
    /**
     * Ambient occlusion weight.
     */
    AO_WEIGHT(1.0f),
    /**
     * Structure is centered when loaded or coordinates from PDB are used.
     */
    LOADER_CENTER_STRUCTURE_WHEN_LOADED(false),
    /**
     * Whether to show bond valences (disabled by default).
     */
    SHOW_VALENCES(false),
    /**
     * Whether toon shading is enabled (disabled by default).
     */
    TOON_SHADING_ENABLED(false),
    /**
     * Whether wireframe rendering is enabled (disabled by default).
     */
    WIREFRAME_RENDERING_ENABLED(false);
    
    private final OptionSupport os;
    
    private RendererSettings(boolean defaultValue) {
        os = new OptionSupport(defaultValue);
    }
    
    private RendererSettings(float defaultValue) {
        os = new OptionSupport(defaultValue);
    }
    
    public boolean getBooleanDefaultValue() {
        return os.booleanDefaultValue();
    }
    
    public float getFloatDefaultValue() {
        return os.floatDefaultValue();
    }

}
