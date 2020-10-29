package cz.caver.nma;

import com.jogamp.opengl.util.GLBuffers;
import cz.caver.renderer.buffer.DefaultGeomBuffer;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import com.jogamp.opengl.GL2;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.glsl.GLSLProgram;

/**
 *
 * @author Jan Byška <author01@nmanalyst.invalid>
 */
public class TestVectorField extends StructureRenderingStrategy {

    int[] vbo;

    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        GLSLProgramGenerator programGenerator = new GLSLProgramGenerator("/resources/shaders/basic.vert", "/resources/shaders/basic.frag");
        GLSLProgram program = programGenerator.getProgram(gl);
        
        return program;
    }

    @Override
    public void render(GL2GL3 gl) {

        float[] vertices = new float[]{
            -10f, 0f, 0f,
            10f, 0f, 0f,
            0f, 10f, 0f
        };
        int[] facets = new int[]{0, 1, 2};

        // -------------- PURE OPENGL -------------------
//        if (vbo == null) {
//            // generate buffer indices
//            vbo = new int[2];
//            gl.glGenBuffers(2, vbo, 0);
//            FloatBuffer vBuffer = GLBuffers.newDirectFloatBuffer(vertices);
//            IntBuffer iBuffer = GLBuffers.newDirectIntBuffer(facets);
//
//            // upload vertex data to GPU
//            gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, vbo[0]);
//            gl.glBufferData(GL2.GL_ARRAY_BUFFER, vBuffer.capacity() * (Float.SIZE / 8), vBuffer, GL2.GL_STATIC_DRAW);
//
//            // upload facets data to GPU
//            gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, vbo[1]);
//            gl.glBufferData(GL2.GL_ELEMENT_ARRAY_BUFFER, iBuffer.capacity() * (Integer.SIZE / 8), iBuffer, GL2.GL_STATIC_DRAW);
//       }
//
//        // bind vertex buffer and establish the vertex pointer
//        gl.glBindBuffer(GL2.GL_ARRAY_BUFFER, vbo[0]);
//        gl.glVertexPointer(3, GL2.GL_FLOAT, 0, 0);
//
//        // bind indices buffer
//        gl.glBindBuffer(GL2.GL_ELEMENT_ARRAY_BUFFER, vbo[1]);
//
//        // enable using the vertex array and render
//        gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
//        gl.glDrawElements(GL2.GL_TRIANGLES, 3/*iBuffer.capacity()*/, GL2.GL_UNSIGNED_INT, 0); 
//        // disable vertex array state
//        gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
        // -------------- ANALYST -----------------------
         FloatBuffer vBuffer = GLBuffers.newDirectFloatBuffer(vertices);
         IntBuffer fBuffer = GLBuffers.newDirectIntBuffer(facets);
        
         // generate buffers
         //if(geomBuffer == null){
         geomBuffer = new DefaultGeomBuffer(vBuffer, null, fBuffer);
         geomBuffer.generateGLBuffers(gl);
         //}
        
         // here is all the OpenGL binding code from previous manual example  
         prepareRendering(gl);
        
         // we just need to render it
         gl.glEnableClientState(GL2.GL_VERTEX_ARRAY);
         gl.glDrawElements(GL2.GL_TRIANGLES, geomBuffer.getFacetsCount() * 3, GL2.GL_UNSIGNED_INT, 0);
         // disable client state
         gl.glDisableClientState(GL2.GL_VERTEX_ARRAY);
    }

}
