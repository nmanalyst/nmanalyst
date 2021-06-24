/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.renderer;

import com.caversoft.color.Color;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.nma.NMAController;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.SphereBatch;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector4f;

/**
 *
 * @author pierreb
 */
public class VoronoiVerticesStrategy extends StructureRenderingStrategy {

//    private DebugSphereManager debugSphereManager = Lookup.getDefault().lookup(DebugSphereManager.class);
    /**
     * Batch of spheres for rendering.
     */
    private SphereBatch sphereBatch;
    /**
     * Size of one batch.
     */
    private int batchSize;
    /**
     * Treshold for merging near vertices.
     */
    private int divSteps;
    private static final Color DEFAULT_COLOR = new Color(0f, 1f, 0f);
    private static final float SCALE = 1.1f;

    /**
     * Camera frustum for culling.
     */
    //private Frustum frustum;
    /**
     * Strategy for rendering spheres of given division steps.
     *
     * @param divSteps Number of divisions of sphere.
     * @param batchSize Size of one batch.
     */
    public VoronoiVerticesStrategy(int divSteps, int batchSize) {
        this.divSteps = divSteps;
        this.batchSize = batchSize;
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new SphereBuffer(divSteps, batchSize);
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
                "/resources/shaders/sphere.vert",
                "/resources/shaders/sphere.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));

        return pg.getProgram(gl);
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {

        gl.glDisable(GL.GL_CULL_FACE);

        prepareRendering(gl);
        sphereBatch = new SphereBatch(batchSize, geomBuffer.getFacetsCount() / batchSize, false);

        List<Vector4f> spheres = new ArrayList<>();
        List<Integer> colorIndices = new ArrayList<>();
        if (NMAController.getDefault().getVoronoiSpheresSnapMap().get(structure.getCurrentKeyframe()) != null /*     && NMAController.getDefault().getVoronoiSphereColorMap(structure.getCurrentKeyframe()) != null*/) {
            spheres = NMAController.getDefault().getVoronoiSpheresSnapMap().get(structure.getCurrentKeyframe()).get(structure);
        }
        if (NMAController.getDefault().getSelectedVdSphereMap().get(structure.getCurrentKeyframe()) != null) {
            colorIndices = new ArrayList(NMAController.getDefault().getSelectedVdSphereMap().get(structure.getCurrentKeyframe()).keySet());
        }
        for (int i = 0; i < spheres.size(); i++) {
            Vector4f sphere = spheres.get(i);
            Color color = null;
            if (colorIndices.contains(i)) {
                color = com.caversoft.color.Color.YELLOW;
                sphere.setW(0.11f);
            } else {
                color = com.caversoft.color.Color.GRAY;
            }
            if (sphereBatch.isFull()) {
                renderBatch(gl);
            }
            try {
                sphereBatch.add(sphere, color, SCALE);
            } catch (BatchOverflowException ex) {
                System.err.println("Batch overflowed: " + ex.getMessage());
            }
        }

        /**
         * Render last batch - if there is something to render.
         */
        if (!sphereBatch.isEmpty()) {
            renderBatch(gl);
        }

        geomBuffer.unbind();
    }

    /**
     * Renders one batch and clears it after rendering.
     *
     * @param gl
     */
    private void renderBatch(GL2GL3 gl) {
        sphereBatch.renderBatch(gl);
        sphereBatch.clearBatch();
    }

}
