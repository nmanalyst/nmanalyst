package cz.caver.renderer.selection;

import com.jogamp.opengl.GL;
import cz.caver.renderer.renderable.RenderableSelection;
import java.awt.Rectangle;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.buffer.DefaultGeomBuffer;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import java.util.HashMap;
import java.util.Map;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class RenderableSelectionCircle extends RenderableSelection {

    private boolean visible;
    private Rectangle rect;

    public RenderableSelectionCircle() {
        this.rect = new Rectangle();
    }

    @Override
    public void updateBounds(int x, int y, int width, int height) {
        this.rect.setBounds(x, y, width, height);
    }

    public Rectangle getData() {
        return rect;
    }

    @Override
    public boolean isVisible() {
        return visible;
    }

    @Override
    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    @Override
    public void render(GL2GL3 gl) {
        // prepare geometry, center point + 49 loop points (loop start twice)
        DefaultGeomBuffer buffer = getBuffer(gl, 50);
        buffer.clear();
        // center for triangle fan
        buffer.addVertex(rect.x + rect.width * 0.5f, rect.y + rect.height * 0.5f, 0.0f);
        for (int i = 0; i < 48; i++) {
            double angle = i / 48.0 * 2.0 * Math.PI;
            buffer.addVertex(
                    (float) (Math.cos(angle) * rect.width * 0.5f) + rect.x + rect.width * 0.5f,
                    (float) (Math.sin(angle) * rect.height * 0.5f) + rect.y + rect.height * 0.5f,
                    0.0f);
        }
        // first loop point again to close the ellipse
        buffer.addVertex(
                    (float) (Math.cos(0.0) * rect.width * 0.5f) + rect.x + rect.width * 0.5f,
                    (float) (Math.sin(0.0) * rect.height * 0.5f) + rect.y + rect.height * 0.5f,
                    0.0f);
        
        // use program
        GLSLProgram program = getEffect(gl).getTechnique("Solid").getPass(0).getProgram();
        program.use();
        
        // set uniforms
        program.setUniformMatrix4("orthoMatrix", orthoMatrix);
        program.setUniform("color", 0.0f, 0.0f, 1.0f, 0.3f);
        
        // bind buffer
        Map<String, Integer> attributes = new HashMap<>();
        attributes.put(DefaultGeomBuffer.ATTRIBUTE_POSITION,
                program.getAttributeLocation(GeomBuffer.Attribute.POSITION.getGLSLName()));
        buffer.bind(attributes);
        
        // draw ellipse
        gl.glDrawArrays(GL.GL_TRIANGLE_FAN, 0, 50);
        
        // draw line loop
        program.setUniform("color", 0.0f, 0.0f, 1.0f, 1.0f);
        gl.glDrawArrays(GL.GL_LINE_LOOP, 1, 48);
        
        // unbind buffer
        buffer.unbind();
    }
    
}
