package cz.caver.renderer.strategy.structure;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.primary.Atom;
import com.jogamp.opengl.GL2GL3;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.LineBatch;
import cz.caver.renderer.buffer.LineBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.state.RenderState;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * Strategy for rendering structure as points (axis crosses representing atoms).
 */
public class PointStrategy extends StructureRenderingStrategy {

    /**
     * Size of one batch.
     */
    private int batchSize;
    /**
     * Object of line batch for rendering.
     */
    private LineBatch lineBatch;
    /**
     * Render atoms with no bonds only.
     */
    private boolean noBondsOnly;
    /**
     * Frustum for lines culling.
     */
    //Frustum frustum;
    /**
     * Vector of line direction. Used for frustum culling.
     */
    //private Vector3f direction = new Vector3f();
    private int linesPerBatch;
    private float crossSize;

    /**
     * Strategy for rendering lines.
     *
     * @param length length of the line.
     * @param batchSize Size of one batch.
     */
    public PointStrategy(int crossesPerBatch, float crossSize, boolean noBondsOnly) {
        this.batchSize = crossesPerBatch * 6;
        this.linesPerBatch = crossesPerBatch * 3;
        this.crossSize = crossSize;
        this.noBondsOnly = noBondsOnly;
        atomRadiusScale = .1f;
        
        registerColorable(StructureColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.STRUCTURE);
    }

    /**
     * Generates buffers for rendering.
     *
     * @param gl OpenGl gl
     */
    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new LineBuffer(linesPerBatch);
        geomBuffer.generateGLBuffers(gl);
    }

    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }
        
        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/line.vert",
                "/resources/shaders/line.frag");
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
        prepareRendering(gl);
        
        RenderState rs = RenderStateManager.getInstance().getRenderState();
        rs.setCullFaceEnabled(gl, false);
        
        lineBatch = new LineBatch(linesPerBatch);

        //frustum = new Frustum();

        if (colorProfile == null) {
            return;
        }
        
        List<Vector3f> atomPositions = getCurrentAtomPositions();
        
        for (Atom atom : getFilteredAtoms()) {
            // frustum culling according to the atom radius
//            float radius = elTypes.getElementType(atom.getElement()).getVDWRadius();
//            if (!frustum.IsIntersect(atomPos.x, atomPos.y, atomPos.z, radius)) {
//            continue;
//            }
            if (lineBatch.isFull()) {
                renderBatch(gl);
            }
            try {
                Vector3f position = atomPositions.get(atom.getId());
                Color color = getAtomColor(atom);
                if (noBondsOnly) {
                    if (atom.getResidue().isSolvent() || atom.getResidue().isLigand()) {
                        lineBatch.addCross(position, color, crossSize);
                    }
                } else {
                    lineBatch.addCross(position, color, crossSize);
                }
            } catch (BatchOverflowException ex) {
                System.err.println("Batch overflowed: " + ex.getMessage());
            }
        }

        // render last batch, if there is something to render
        if (!lineBatch.isEmpty()) {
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
        lineBatch.renderBatch(gl);
        lineBatch.clearBatch();
    }
    
}
