package cz.caver.renderer.strategy.structure;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.SphereBatch;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * Strategy for rendering spheres.
 */
public class SphereStrategy extends StructureRenderingStrategy {

    /**
     * Batch of spheres for rendering.
     */
    protected SphereBatch sphereBatch;
    /**
     * Size of one batch.
     */
    protected int batchSize;
    /**
     * Defines if SphereBatch is used for Sphere Strategy or Ball And Stick
     * Strategy. This is done because of different radii of spheres for each of
     * these strategies.
     */
    protected boolean isBallsAndSticks;
    /**
     * Number of division steps.
     */
    protected int divSteps;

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
    public SphereStrategy(int divSteps, int batchSize, boolean isBallsAndSticks) {
        this.divSteps = divSteps;
        this.batchSize = batchSize;
        this.isBallsAndSticks = isBallsAndSticks;
        atomRadiusScale = isBallsAndSticks ? 1f / 3f : 1f;
        
        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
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
        
        sphereBatch = new SphereBatch(batchSize, geomBuffer.getFacetsCount() / batchSize, isBallsAndSticks);

        //frustum = new Frustum();
        
        List<Vector3f> atomPositions = getCurrentAtomPositions();

        for (Atom atom : getFilteredAtoms()) {
            /**
             * Frustum culling according to the atom radius.
             */
            /*
             * float radius =
             * elTypes.getElementType(atom.getElement()).getVDWRadius(); if
             * (!frustum.IsIntersect(atomPos.x, atomPos.y, atomPos.z, radius)) {
             * continue; }
             */
            if (sphereBatch.isFull()) {
                renderBatch(gl);
            }
            try {
                Vector3f position = atomPositions.get(atom.getId());
                Color color = getAtomColor(atom);
                sphereBatch.add(position, Chemistry.getElementVDWRadius(atom), color);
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
    protected void renderBatch(GL2GL3 gl) {
        sphereBatch.renderBatch(gl);
        sphereBatch.clearBatch();
    }
    
}
