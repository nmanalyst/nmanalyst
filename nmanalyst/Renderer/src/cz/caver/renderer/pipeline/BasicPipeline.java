package cz.caver.renderer.pipeline;

import cz.caver.renderer.renderable.Renderable;
import java.util.Collection;
import com.jogamp.opengl.GL2GL3;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class BasicPipeline extends AbstractPipeline {

    @Override
    protected void render(GL2GL3 gl, Collection<? extends Renderable> renderables) {
        //gl = new DebugGL2(gl);
        // All currently registered renderables are displayed
        for (Renderable renderable : renderables) {
            renderable.render(gl);
        }
    }
    
}
