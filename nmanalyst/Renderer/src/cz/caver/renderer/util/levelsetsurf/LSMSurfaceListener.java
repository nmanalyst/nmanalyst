package cz.caver.renderer.util.levelsetsurf;

/**
 *
 * @author Matúš
 */
public interface LSMSurfaceListener<IDType> {
    
    /**
     * Reaction to finish of LSMSurfaceRenderer. 
     * 
     * @param event Event that contains generated surface mesh, pointer to
     * structure on which the surface was calculated and info required for coloring
     */
    void surfaceFinished(LSMSurfaceEvent<IDType> event);
    
}
