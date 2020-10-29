package com.caversoft.color;

/**
 * Interface representing a component which is able to listen and react to
 * coloring events.
 *
 * @atuhor <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @atuhor <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface ColorListener {

    /**
     * Invoked when a {@code colorable} is added.
     * 
     * @param colorable 
     */
    void colorableAdded(Colorable colorable);
    
    /**
     * Invoked when a {@code colorable} is removed.
     * 
     * @param colorable 
     */
    void colorableRemoved(Colorable colorable);
    
    /**
     * Invoked when an active {@code colorable} is changed.
     * 
     * @param colorable 
     */
    void activeColorableChanged(Colorable colorable);
    
    /**
     * Represents a reaction on coloring change.
     * 
     * @param type
     */
    void coloringChanged(ColoringGlobalType type);
    
    /**
     * Represents a reaction on new rendering strategy registration.
     */
    void coloringGroupRegistered();
    
}
