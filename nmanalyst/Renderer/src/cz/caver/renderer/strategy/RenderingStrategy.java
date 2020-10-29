package cz.caver.renderer.strategy;

import com.jogamp.opengl.GL2GL3;

/**
 * Interface defining a basic functionality for all rendering strategies.
 */
public interface RenderingStrategy {

    /**
     * The main rendering method that renders a content into a given OpenGL
     * context.
     *
     * @param gl the OpenGL context
     */
    void render(GL2GL3 gl);

    /**
     * Invalidates this rendering strategy.
     */
    void invalidate();

}
