package cz.caver.renderer.strategy.selection;

import com.caversoft.color.Color;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Atom;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.SphereBatch;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.buffer.SphereBuffer;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import com.jogamp.opengl.GL2GL3;
import cz.caver.controller.selection.color.SelectionColoringGroup;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.state.RenderState;
import java.util.List;
import javax.vecmath.Vector3f;

/**
 * Strategy for rendering spheres.
 */
public class SelectionSphereStrategy extends DynamicLODSelectionRenderingStrategy {

    /**
     * Size of one batch.
     */
    private int batchSize;
    /**
     * Defines if SphereBatch is used for Sphere Strategy or Ball And Stick
     * Strategy. This is done because of different radii of spheres for each of
     * these strategies.
     */
    private boolean isBallsAndSticks;
    private final SphereBatch[] sphereBatches;

    /**
     * Strategy for rendering spheres of given division steps.
     *
     * @param lodLevels
     * @param lodDistTresholds
     * @param lodDistTresholdsHQ
     * @param isBallsAndSticks
     * @param batchSize size of one batch
     */
    public SelectionSphereStrategy(int lodLevels, int[] lodDistTresholds, int[] lodDistTresholdsHQ,
            int batchSize, boolean isBallsAndSticks) {
        super(lodLevels, lodDistTresholds, lodDistTresholdsHQ);
        
        this.batchSize = batchSize;
        this.isBallsAndSticks = isBallsAndSticks;
        sphereBatches = new SphereBatch[lodLevels];
        
        registerColorable(SelectionColoringGroup.ATOMS_AND_BONDS, ColoringGlobalType.SELECTION);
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
        RenderState rs = RenderStateManager.getInstance().getRenderState();
        rs.setCullFaceEnabled(gl, false);

        prepareRendering(gl);

        for (int i = 0; i < lodLevels; i++) {
            sphereBatches[i] = new SphereBatch(batchSize, getGeomBuffer(i).getFacetsCount() / batchSize, isBallsAndSticks);
        }

        float vdwScaleFactor = RenderingOptionsPanelController.getVdwScaleFactor();
        List<Vector3f> atomPositions = getCurrentAtomPositions();
        
        for (Atom atom : getFilteredAtoms()) {
            Vector3f p = atomPositions.get(atom.getId());
            Color c = getAtomColor(atom);
            
            if (p == null) {
                continue;
            }
            
            int level = getLODofPoint(p);
            if (sphereBatches[level].isFull()) {
                renderBatch(gl, level);
            }
            try {
                sphereBatches[level].add(structureSelection.getGlobalSelection().getId(), p, Chemistry.getElementVDWRadius(atom) * vdwScaleFactor, c, colorProfile);
            } catch (BatchOverflowException ex) {
                System.err.println("Batch overflowed: " + ex.getMessage());
            }
        }

        /*
         * Render last batch - if there is something to render.
         */
        for (int i = 0; i < lodLevels; i++) {
            if (!sphereBatches[i].isEmpty()) {
                renderBatch(gl, i);
            }
        }

        gl.glBindVertexArray(0);
    }

    /**
     * Renders one batch and clears it after rendering.
     *
     * @param gl
     */
    private void renderBatch(GL2GL3 gl, int level) {
        bindBuffer(level);
        sphereBatches[level].renderBatch(gl);
        sphereBatches[level].clearBatch();
    }

    @Override
    protected GeomBuffer createGeomBuffer(int level) {
        return new SphereBuffer(level, batchSize);
    }
    
}
