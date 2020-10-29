package cz.caver.renderer.strategy;

/**
 * Implementation of the interface provides a hint for the renderer about the
 * order in which this strategy is rendered among others.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface LayeredRenderingStrategy extends RenderingStrategy {
    
    /**
     * Default layer.
     */
    public static final int DEFAULT_LAYER = 100;
    /**
     * Selection layer.
     */
    public static final int SELECTION_LAYER = 200;
    /**
     * Text layer.
     */
    public static final int TEXT_LAYER = 300;
    
    /**
     * Gets the layer where the renderable should be rendered.
     * 
     * @return the layer.
     */
    int getLayer();
    
}
