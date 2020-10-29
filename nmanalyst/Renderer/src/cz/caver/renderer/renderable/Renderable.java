package cz.caver.renderer.renderable;

import com.jogamp.opengl.GL2GL3;

/**
 * Representation of a renderable object. <<adapter>>
 */
public interface Renderable {

    /**
     * Returns the renderable object's visibility flag.
     *
     * @return true if renderable object is visible, false otherwise
     */
    boolean isVisible();

    /**
     * Sets the renderable object's visibility flag.
     *
     * @param visible
     */
    void setVisible(boolean visible);

    /**
     * Applies transformations and renders the object using active strategies.
     *
     * @param gl OpenGL gl
     */
    void render(GL2GL3 gl);
}
