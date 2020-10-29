package cz.caver.renderer.strategy.structure;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.PointBatch;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * Strategy for rendering atoms as dots.
 */
public class DotStrategy extends StructureRenderingStrategy {

    /**
     * Number of division steps.
     */
    private int divSteps;
    /**
     * Size of one batch.
     */
    private int batchSize;
    /**
     * Object of sphere batch for rendering.
     */
    private PointBatch dotBatch;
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
    public DotStrategy(int divSteps, int batchSize) {
        this.divSteps = divSteps;
        this.batchSize = batchSize;
        atomRadiusScale = 1f;
        highlightingRequirement = HighlightingRequirement.ENABLE;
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
                "/resources/shaders/point.vert",
                "/resources/shaders/point.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        
        return pg.getDebugProgram(gl, "Dot - point");
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {
        gl.glDisable(GL.GL_CULL_FACE);
        gl.glPointSize(1.0f);

        prepareRendering(gl);
        
        dotBatch = new PointBatch(batchSize, geomBuffer.getFacetsCount() / batchSize);
        
        float vdwScale = RenderingOptionsPanelController.getVdwScaleFactor();
        List<Vector3f> atomPositions = getCurrentAtomPositions();
        
        //frustum = new Frustum();
        for (Atom atom : getFilteredAtoms()) {
            // Frustum culling according to the atom radius
            /*float radius = dtm.getElementType(atom.getElement()).getVDWRadius();
             if (!frustum.IsIntersect(atomPos.x, atomPos.y, atomPos.z, radius)) {
             continue;
             }*/

            if (dotBatch.isFull()) {
                renderBatch(gl);
            }
            try {
                Vector3f position = atomPositions.get(atom.getId());
                Color color = getAtomColor(atom);
                dotBatch.add(position, vdwScale * Chemistry.getElementVDWRadius(atom), color);
            } catch (BatchOverflowException ex) {
                System.err.println("Batch overflowed: " + ex.getMessage());
            }
        }

        // render last batch, if there is something to render
        if (!dotBatch.isEmpty()) {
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
        dotBatch.renderBatch(gl);
        dotBatch.clearBatch();
    }
    
}
