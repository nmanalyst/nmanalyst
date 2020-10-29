package cz.caver.renderer.selection;

import com.jogamp.opengl.GL;
import cz.caver.renderer.renderable.RenderableSelection;
import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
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
public class RenderableSelectionLasso extends RenderableSelection {
    
    private boolean visible;
    private List<Point> points;
    
    public RenderableSelectionLasso() {
        this.points = new ArrayList<>();
    }
    
    public void addPoint(int x, int y) {
        this.points.add(new Point(x, y));
    }
    
    public List<Point> getData() {
        return points;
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
        if (points.isEmpty()) {
            return;
        }
        
        // TODO test whether it prevents ConcurrentModificationException or not
        List<Point> ps = new ArrayList<>(points);
        
        // prepare geometry, same as points count of vertices will be used
        DefaultGeomBuffer buffer = getBuffer(gl, ps.size());
        buffer.clear();
        for (Point p : ps) {
            buffer.addVertex(p.x, p.y, 0.0f);
        }
        
        // use program
        GLSLProgram program = getEffect(gl).getTechnique("Solid").getPass(0).getProgram();
        program.use();
        
        // set uniforms
        program.setUniformMatrix4("orthoMatrix", orthoMatrix);
        program.setUniform("color", 0.0f, 0.0f, 1.0f, 1.0f);
        
        // bind buffer
        Map<String, Integer> attributes = new HashMap<>();
        attributes.put(DefaultGeomBuffer.ATTRIBUTE_POSITION,
                program.getAttributeLocation(GeomBuffer.Attribute.POSITION.getGLSLName()));
        buffer.bind(attributes);
        
        // TODO triangulate complex polygon, probably use winding rule
        
        // draw line loop
        program.setUniform("color", 0.0f, 0.0f, 1.0f, 1.0f);
        gl.glDrawArrays(GL.GL_LINE_LOOP, 0, ps.size());
        
        // unbind buffer
        buffer.unbind();
    }
    
}
