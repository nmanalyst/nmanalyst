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
 * @author Michal Pavelka <author14@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class RenderableSelectionRect extends RenderableSelection {
    
    private boolean visible;
    private Rectangle rect;

    public RenderableSelectionRect() {
        this.rect = new Rectangle();
    }

    public Rectangle getData() {
        return rect;
    }

    @Override
    public void updateBounds(int x, int y, int width, int height) {
        this.rect.setBounds(x, y, width, height);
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
        // prepare geometry, four vertices will be used
        DefaultGeomBuffer buffer = getBuffer(gl, 4);
        buffer.clear();
        buffer.addVertex(rect.x, rect.y, 0.0f); // 0
        buffer.addVertex(rect.x, rect.y + rect.height, 0.0f); // 1
        buffer.addVertex(rect.x + rect.width, rect.y + rect.height, 0.0f); // 2
        buffer.addVertex(rect.x + rect.width, rect.y, 0.0f); // 3
        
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
        
        // draw quad
        gl.glDrawArrays(GL.GL_TRIANGLE_FAN, 0, 4);
        
        // draw line loop with solid color
        program.setUniform("color", 0.0f, 0.0f, 1.0f, 1.0f);
        gl.glDrawArrays(GL.GL_LINE_LOOP, 0, 4);
        
        // unbind buffer
        buffer.unbind();
    }
    
}
