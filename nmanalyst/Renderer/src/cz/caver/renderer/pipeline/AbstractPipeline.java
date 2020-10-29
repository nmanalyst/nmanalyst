package cz.caver.renderer.pipeline;

import com.caversoft.color.Color;
import com.caversoft.configuration.Configuration;
import com.jogamp.opengl.GL;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.renderable.Renderable;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import java.util.Collection;
import com.jogamp.opengl.GL2GL3;
import org.openide.util.Lookup;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public abstract class AbstractPipeline implements Pipeline {

    protected Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
    protected RenderManager rm;
    
    protected int width;
    protected int height;
    
    @Override
    public void init(GL2GL3 gl, int width, int height) {
        this.width = width;
        this.height = height;
        rm = Lookup.getDefault().lookup(RenderManager.class);
    }

    @Override
    public void render(GL2GL3 gl, Framebuffer framebuffer, Collection<? extends Renderable> renderables) {
        prepareRendering(gl, framebuffer);
        render(gl, renderables);
        finalizeRendering(gl, framebuffer);
    }
    
    protected void render(GL2GL3 gl, Collection<? extends Renderable> renderables) {
        // Nothing
    }
    
    protected void prepareRendering(GL2GL3 gl, Framebuffer framebuffer) {
        framebuffer.bind(gl);
        clear(gl);
        // Support for debugging
        if (rm.debugIsRenderWireframeEnabled()) {
            gl.glPolygonMode(GL.GL_FRONT_AND_BACK, GL2GL3.GL_LINE);
            gl.glLineWidth(RenderingOptionsPanelController.getLineWidthParam());
        }
    }
    
    protected void finalizeRendering(GL2GL3 gl, Framebuffer framebuffer) {
        framebuffer.unbind(gl);
        // Support for debugging
        if (rm.debugIsRenderWireframeEnabled()) {
            gl.glPolygonMode(GL.GL_FRONT_AND_BACK, GL2GL3.GL_FILL);
        }
    }

    protected void clear(GL2GL3 gl) {
        Color bgColor = (Color) configuration.getParameter("BACKGROUND_COLOR");
        gl.glClearColor(bgColor.getR(), bgColor.getG(), bgColor.getB(), 0f);
        gl.glClear(GL.GL_COLOR_BUFFER_BIT | GL.GL_DEPTH_BUFFER_BIT);
        gl.glEnable(GL.GL_DEPTH_TEST);
    }
    
    @Override
    public void reshape(GL2GL3 gl, int width, int height) {
        this.width = width;
        this.height = height;
    }

    @Override
    public void invalidate() {
        // Nothing
    }
    
}
