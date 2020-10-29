package cz.caver.renderer.strategy.deprecated;

import com.caversoft.structure.Structure;
import cz.caver.controller.algorithm.triangulation.TriangulationManager;
import cz.caver.renderer.buffer.DefaultGeomBuffer;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.util.HashMap;
import java.util.Map;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;

/**
 *
 * @author Matúš
 * 
 * @deprecated Not ported to modern GL yet.
 */
@Deprecated
public class TriangulationStrategy extends StructureRenderingStrategy {

    Map<Structure, GeomBuffer> buffers = new HashMap<>();

    public TriangulationStrategy() {
        employNormals = true;
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = buffers.get(structure);
        geomBuffer.generateGLBuffers(gl);
    }

    @Override
    public void setStructure(RenderableStructure renderableStructure) {
        structure = renderableStructure.getStructure();
        super.setStructure(renderableStructure);
        if (!buffers.containsKey(structure)) {
            buffers.put(structure, new DefaultGeomBuffer(TriangulationManager.generateTriangulation(structure)));
        }
    }

    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/triangulation.vert",
                "/resources/shaders/triangulation.frag");
        
        return pg.getProgram(gl);
    }

    @Override
    public void render(GL2GL3 gl) {
        System.err.println("Not ported to modern GL yet");
//        geomBuffer = buffers.get(structure);
//        if (geomBuffer == null) {
//            return;
//        }
//        if (!geomBuffer.hasGLBuffers()) {
//            geomBuffer.generateGLBuffers(gl);
//        }
//
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisable(GL2.GL_CULL_FACE);
//        gl.glEnableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glDisable(GL2.GL_LIGHTING);
//        //gl.glEnableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        //gl.glEnableClientState(GL2.GL_COLOR_ARRAY);
//        //gl.glPolygonMode(GL2.GL_FRONT_AND_BACK, GL2.GL_LINE);
//
//        gl.glPolygonMode(GL2.GL_FRONT_AND_BACK, GL2.GL_LINE);
//        gl.glLineWidth(2);
//
//        super.prepareRendering(gl);
//
//        gl.glDrawElements(GL2.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL2.GL_UNSIGNED_INT, 0);
//
//        gl.glPolygonMode(GL2.GL_FRONT_AND_BACK, GL2.GL_FILL);
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, 0);
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, 0);
//
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDisableClientState(GL2.GL_NORMAL_ARRAY);
//        gl.glEnable(GL2.GL_LIGHTING);
//        //gl.glDisableClientState(GL2.GL_TEXTURE_COORD_ARRAY);
//        //gl.glDisableClientState(GL2.GL_COLOR_ARRAY);
    }

    /**
     * Deletes buffers and sets the gl to null.
     */
    @Override
    public void invalidateGeomBuffers() {
        for (GeomBuffer buffer : buffers.values()) {
            buffer.invalidateGLBuffers();
        }
    }

    @Override
    public void removeStructure(RenderableStructure renderableStructure) {
        Structure cs = renderableStructure.getStructure();
        GeomBuffer buf = buffers.get(cs);
        if (buf != null) {
            buf.invalidateAndDeleteGLBuffers();
        }
        buffers.remove(cs);
    }
    
}
