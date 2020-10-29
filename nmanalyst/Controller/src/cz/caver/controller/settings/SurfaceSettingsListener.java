package cz.caver.controller.settings;

/**
 * By implementing this interface an object is able to listen to surface
 * settings changes.
 * 
 * @author xkotry
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@FunctionalInterface
public interface SurfaceSettingsListener {

    /**
     * This method is called on a listening object when surface settings are
     * changed.
     * 
     * @param evt surface settings change description
     */
    void surfaceSettingsChanged(SurfaceSettingsEvent evt);
    
}
