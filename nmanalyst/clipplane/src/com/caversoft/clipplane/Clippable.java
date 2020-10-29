package com.caversoft.clipplane;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface Clippable {
    
    ClippingType getType();
    
    String getName();
    
    void clippingEnabledChanged(ClipPlane cp);
    
}
