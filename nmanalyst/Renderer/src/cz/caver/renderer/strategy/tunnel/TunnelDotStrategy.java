package cz.caver.renderer.strategy.tunnel;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.tunnel.color.TunnelColoringGroup;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.buffer.PointBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.tunnel.visualization.TunnelSpheresInterpolation;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;

/**
 * Strategy for rendering channel as dots. Dots are displayed at the centers of
 * tunnel's spheres.
 */
public class TunnelDotStrategy extends TunnelRenderingStrategy {

    private static final int POINT_BATCH_SIZE = 256;
    private static final float DISAPEAR_TRESHOLD = 0.25f;
    /**
     * Color uniform location in the shader.
     */
    private int uniformColorLocation;
    /**
     * Point batch.
     */
    private List<Vector3f> pointBatch = new ArrayList<>();

    public TunnelDotStrategy() {
        registerColorable(TunnelColoringGroup.SPHERES_AND_CENTERLINE, ColoringGlobalType.TUNNEL);
    }
    
    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new PointBuffer(POINT_BATCH_SIZE);
        geomBuffer.generateGLBuffers(gl);
    }

    /**
     * Attaches the proper shaders for sphere rendering.
     *
     * @param gl OpenGl gl
     * @return GLSL program
     */
    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/selectionDots.vert",
                "/resources/shaders/selectionDots.frag");
        GLSLProgram program = pg.getProgram(gl);
        
        uniformColorLocation = program.getUniformLocation("color");
        
        return program;
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        List<List<Vector4f>> resultSpheres = TunnelSpheresInterpolation.calculateInterpolation(tunnel);
        if (resultSpheres == null) {
            return;
        }
        
        List<Vector4f> tunnelSpheres = new ArrayList<>();
        for (List<Vector4f> spheres : resultSpheres) {
            for (Vector4f sphere : spheres) {
                if (sphere.w > DISAPEAR_TRESHOLD) {
                    tunnelSpheres.add(sphere);
                }
            }
        }
        if (tunnelSpheres.isEmpty()) {
            return;
        }

        prepareRendering(gl);

        /*if (vertexCoords == null || vertexCoords.limit() < tunnelSpheres.size() * 3) {
            vertexCoords = GLBuffers.newDirectFloatBuffer(tunnelSpheres.size() * 3);
        } else {
            vertexCoords.clear();
        }
        for (Vector4f v : tunnelSpheres) {
            vertexCoords.put(v.x);
            vertexCoords.put(v.y);
            vertexCoords.put(v.z);
        }
        vertexCoords.rewind();*/

        for (Vector4f sphere : tunnelSpheres) {
            Color color = colorProfile.getColor(sphere, tunnel);
            
            if (pointBatch.size() == POINT_BATCH_SIZE) {
                renderBatch(gl, color);
                pointBatch.clear();
            }
            
            pointBatch.add(new Vector3f(sphere.x, sphere.y, sphere.z));
        }

        if (!pointBatch.isEmpty()) {
            Vector4f lastSphere = tunnelSpheres.get(tunnelSpheres.size() - 1);
            Color color = colorProfile.getColor(lastSphere, tunnel);
            renderBatch(gl, color);
            pointBatch.clear();
        }
        
        geomBuffer.unbind();
    }
    
    private void renderBatch(GL2GL3 gl, Color color) {
        ((PointBuffer) geomBuffer).updatePositions(pointBatch);
        
        // TODO move to render state manager
        gl.glEnable(GL.GL_SAMPLE_ALPHA_TO_COVERAGE);
        
        gl.glPointSize(8.0f);
        gl.glUniform3f(uniformColorLocation, 0.137f, 0.298f, 0.408f);
        gl.glDrawArrays(GL.GL_POINTS, 0, pointBatch.size());
        
        gl.glPointSize(4.0f);
        gl.glUniform3f(uniformColorLocation, color.getR(), color.getG(), color.getB());
        gl.glDrawArrays(GL.GL_POINTS, 0, pointBatch.size());
        
        // TODO move to render state manager
        gl.glDisable(GL.GL_SAMPLE_ALPHA_TO_COVERAGE);
    }
    
}
