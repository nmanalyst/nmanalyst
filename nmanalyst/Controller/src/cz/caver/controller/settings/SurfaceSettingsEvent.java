package cz.caver.controller.settings;

import com.caversoft.structure.Structure;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceMode;
import cz.caver.controller.algorithm.lsms.LevelSetSurfaceType;

/**
 * Surface settings event object.
 * 
 * @author xkotry
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class SurfaceSettingsEvent {

    public static enum Type {
        TYPE, PROBE_SIZE
    }
    
    private final Type type;
    private final Structure structure;
    private final LevelSetSurfaceMode mode;
    private final LevelSetSurfaceType surfaceType;
    private final float probeSize;
    
    public SurfaceSettingsEvent(Type type, Structure structure, LevelSetSurfaceMode mode, LevelSetSurfaceType surfaceType, float probeSize) {
        this.type = type;
        this.structure = structure;
        this.mode = mode;
        this.surfaceType = surfaceType;
        this.probeSize = probeSize;
    }

    public static SurfaceSettingsEvent surfaceTypeChanged(
            Structure structure, LevelSetSurfaceMode mode, LevelSetSurfaceType surfaceType, float probeSize) {
        return new SurfaceSettingsEvent(Type.TYPE, structure, mode, surfaceType, probeSize);
    }
    
    public static SurfaceSettingsEvent probeSizeChanged(
            Structure structure, LevelSetSurfaceMode mode, LevelSetSurfaceType surfaceType, float probeSize) {
        return new SurfaceSettingsEvent(Type.PROBE_SIZE, structure, mode, surfaceType, probeSize);
    }

    public Type getType() {
        return type;
    }
    
    public Structure getStructure() {
        return structure;
    }

    public LevelSetSurfaceMode getMode() {
        return mode;
    }
    
    public LevelSetSurfaceType getSurfaceType() {
        return surfaceType;
    }
    
    public float getProbeSize() {
        return probeSize;
    }
    
}
