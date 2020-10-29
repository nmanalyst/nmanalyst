package cz.caver.renderer.renderable;

import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.awt.GLJPanel;
import com.jogamp.opengl.fixedfunc.GLMatrixFunc;
import com.jogamp.opengl.util.PMVMatrix;
import cz.caver.renderer.buffer.DefaultGeomBuffer;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.effect.Effect;
import java.io.IOException;
import org.openide.util.Lookup;

/**
 *
 * @author Vilém Šustr
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class RenderableSelection extends Transformable implements Renderable {

    protected static final int DEFAULT_BUFFER_CAPACITY = 64;
    
    /**
     * GL resources that support drawing in subclasses.
     */
    protected Effect effect;
    protected DefaultGeomBuffer buffer;
    /**
     * Ortho matrix stored as an array of floats.
     */
    protected float[] orthoMatrix = new float[16];
    
    public RenderableSelection() {
        DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
        GLJPanel panel = dm.getGLPanel(DisplayType.DEFAULT);
        int width = panel.getWidth();
        int height = panel.getHeight();
        
        // set ortho projection
        PMVMatrix ortho = new PMVMatrix();
        ortho.glMatrixMode(GLMatrixFunc.GL_PROJECTION);
        ortho.glLoadIdentity();
        ortho.glOrthof(0.0f, width, height, 0.0f, -1.0f, 1.0f);
        ortho.multPMvMatrixf(orthoMatrix, 0);
    }
    
    @Override
    public boolean isVisible() {
        return false;
    }

    @Override
    public void setVisible(boolean visible) {
        // do nothing
    }

    @Override
    public void render(GL2GL3 gl) {
        // do nothing
    }

    public void updateBounds(int x, int y, int width, int height) {
        // do nothing
    }
    
    protected Effect getEffect(GL2GL3 gl) {
        if (effect == null) {
            try {
                effect = Effect.newEffectFromGLFX(gl, "/resources/effects/selection.glfx");
            } catch (IOException ex) {
                // TODO log
            }
        }
        return effect;
    }
    
    protected DefaultGeomBuffer getBuffer(GL2GL3 gl, int capacity) {
        if (buffer == null) {
            buffer = new DefaultGeomBuffer(DEFAULT_BUFFER_CAPACITY, false);
            buffer.generateGLBuffers(gl);
        }
        // resize geometry buffer if needed
        if (buffer.getVertexCapacity() < capacity) {
            buffer.resize(gl, capacity + DEFAULT_BUFFER_CAPACITY);
        }
        return buffer;
    }
    
}
