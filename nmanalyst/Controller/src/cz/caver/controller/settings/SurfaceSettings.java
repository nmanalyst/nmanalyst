package cz.caver.controller.settings;

import com.caversoft.structure.Structure;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.openide.util.lookup.ServiceProvider;

/**
 * This service manages (runtime only) molecular surface settings for
 * structures.
 * 
 * @author xkotry
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = SurfaceSettings.class)
public class SurfaceSettings {

    /**
     * Default probe sizes.
     */
    public static final float DEFAULT_PROBE = 1.4f;
    public static final float DEFAULT_PROBE_TUNNEL = 0.5f;
    /**
     * Default molecular surface type.
     */
    public static final LevelSetSurfaceType DEFAULT_SURFACE_TYPE = LevelSetSurfaceType.SES;
    
    /**
     * Probe sizes.
     */
    private Map<Structure, Map<LevelSetSurfaceMode, Float>> probeSizes = new HashMap<>();
    /**
     * Surface types. Only for structure surface mode.
     */
    private Map<Structure, LevelSetSurfaceType> surfaceTypes = new HashMap<>();
    /**
     * Listeners.
     */
    private List<SurfaceSettingsListener> listeners = new ArrayList<>();

    public float getProbeSize(Structure structure, LevelSetSurfaceMode mode) {
        return getProbeSizes(structure).get(mode);
    }
    
    public void setProbeSize(Structure structure, LevelSetSurfaceMode mode, float probeSize) {
        float oldProbeSize = getProbeSizes(structure).get(mode);
        getProbeSizes(structure).put(mode, probeSize);
        // fire change event when probe size changed
        if (oldProbeSize != probeSize) {
            fireChangeEvent(SurfaceSettingsEvent.probeSizeChanged(
                    structure, mode, getSurfaceType(structure), probeSize));
        }
    }

    private Map<LevelSetSurfaceMode, Float> getProbeSizes(Structure structure) {
        Map<LevelSetSurfaceMode, Float> sizes = probeSizes.get(structure);
        if (sizes == null) {
            sizes = new EnumMap<>(LevelSetSurfaceMode.class);
            for (LevelSetSurfaceMode mode : LevelSetSurfaceMode.values()) {
                sizes.put(mode, mode == LevelSetSurfaceMode.TUNNEL ? DEFAULT_PROBE_TUNNEL : DEFAULT_PROBE);
            }
            probeSizes.put(structure, sizes);
        }
        return sizes;
    }
    
    public LevelSetSurfaceType getSurfaceType(Structure structure) {
        return surfaceTypes.get(structure);
    }
    
    public void setSurfaceType(Structure structure, LevelSetSurfaceType type) {
        LevelSetSurfaceType oldType = surfaceTypes.get(structure);
        surfaceTypes.put(structure, type);
        // fire change event when probe size changed
        if (oldType != type) {
            LevelSetSurfaceMode mode = LevelSetSurfaceMode.STRUCTURE;
            fireChangeEvent(SurfaceSettingsEvent.surfaceTypeChanged(
                    structure, mode, type, getProbeSize(structure, mode)));
        }
    }
    
    public void addChangeListener(SurfaceSettingsListener listener) {
        listeners.add(listener);
    }
    
    public void removeChangeListener(SurfaceSettingsListener listener) {
        listeners.remove(listener);
    }
    
    private void fireChangeEvent(SurfaceSettingsEvent e) {
        for (SurfaceSettingsListener l : listeners) {
            l.surfaceSettingsChanged(e);
        }
    }
    
}
