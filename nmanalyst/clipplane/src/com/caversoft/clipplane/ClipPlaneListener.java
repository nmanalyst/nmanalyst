package com.caversoft.clipplane;

/**
 *
 * @author Jiří Novotný <author20@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface ClipPlaneListener {

    void clipPlaneAdded(ClipPlane cp);

    void clipPlaneRemoved(ClipPlane cp);

    void clipPlaneUpdated(ClipPlane cp);

    void clipSliceAdded(ClipPlane cp1, ClipPlane cp2);

    void clipSliceRemoved(ClipPlane cp1, ClipPlane cp2);

    void clipSliceUpdated(ClipPlane cp1, ClipPlane cp2);
    
    void clipPlaneSelectionChanged(ClipPlane cp, boolean selected);
    
}
