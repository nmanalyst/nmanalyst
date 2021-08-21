package cz.caver.nma.renderer;

import com.caversoft.color.Color;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import com.jogamp.opengl.GL;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import java.util.List;
import com.jogamp.opengl.GL2GL3;
import cz.caver.nma.NMAController;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.StickBatch;
import cz.caver.renderer.buffer.TubeBuffer;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import cz.visitlab.core.collections.CollectionUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.stream.Collectors;

/**
 * Strategy for rendering correlation lines.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CorrelationStrategy extends StructureRenderingStrategy implements NMACorrelationListener {

//    private Map<Structure, ColoredVertexBuffer> buffers = new HashMap<>();
    /**
     * Number of division steps.
     */
    private int divSteps;
    /**
     * Size of one batch.
     */
    private int batchSize;
    /**
     * The NMA controller.
     */
    NMAController controller = NMAController.getDefault();
    /**
     * The tube batches for rendering by structure.
     */
    private HashMap<Structure, ArrayList<StickBatch>> tubeBatchesPos = new HashMap<>();
    private HashMap<Structure, ArrayList<StickBatch>> tubeBatchesNeg = new HashMap<>();
    private int tubesPerBatch;

    public CorrelationStrategy(int divSteps, int tubesPerBatch) {
        this.divSteps = divSteps;
        this.tubesPerBatch = tubesPerBatch;
        this.batchSize = 2 * tubesPerBatch;
        NMAController.getDefault().registerListener(this);
    }

    @Override
    protected GLSLProgram generateShaders(GL2GL3 gl) {
        if (gl == null) {
            throw new IllegalStateException("gl is null");
        }

        GLSLProgramGenerator pg = new GLSLProgramGenerator(
                "/resources/shaders/stick.vert",
                "/resources/shaders/stick.frag");
        pg.addParameter("batchSize", String.valueOf(batchSize));
        pg.addParameter("bondWidth", "0.2");
        pg.addParameter("scaleS", "1.0");
        pg.addParameter("offsetS", "0.0");

        return pg.getProgram(gl);
    }

    @Override
    protected void generateGeomBuffers(GL2GL3 gl) {
        geomBuffer = new TubeBuffer(divSteps, tubesPerBatch);
        geomBuffer.generateGLBuffers(gl);
    }

    /**
     * Rendering of batches of atoms.
     *
     * @param gl OpenGl gl
     */
    @Override
    public void render(GL2GL3 gl) {

//        Mesh mesh = new Mesh(true);
//        List<Color> colors = new ArrayList<>();
//        int si = 0;
        gl.glDisable(GL.GL_CULL_FACE);
        prepareRendering(gl);

        if (!tubeBatchesPos.containsKey(structure)) {
            updateBatches();
        }
        if (!tubeBatchesNeg.containsKey(structure)) { // just in case
            updateBatches();
        }

        for (StickBatch stickBatch : tubeBatchesPos.get(structure)) {
            stickBatch.renderBatch(gl);
        }
        for (StickBatch stickBatch : tubeBatchesNeg.get(structure)) {
            stickBatch.renderBatch(gl);
        }
        geomBuffer.unbind();
    }

    /**
     * Computes the tube batches for rendering.
     */
    private void updateBatches() {
        // Clears existing batches.
        if (tubeBatchesPos.containsKey(structure)) {
            for (StickBatch stickBatch : tubeBatchesPos.get(structure)) {
                stickBatch.clearBatch();
            }
            tubeBatchesPos.remove(structure);
        }
        if (tubeBatchesNeg.containsKey(structure)) {
            for (StickBatch stickBatch : tubeBatchesNeg.get(structure)) {
                stickBatch.clearBatch();
            }
            tubeBatchesNeg.remove(structure);
        }

        // Extract the relevant residues.
        List<Residue> residues = null;
        if (controller.isIsAChainFilter()) {
            residues = structure.getAminoAcidResidues().stream()
                    .filter(b -> b.getChain().getIdentifier().equals("A"))
                    .collect(Collectors.toList());
        } else {
            residues = structure.getAminoAcidResidues();
        }

        StickBatch tubeBatchPos = new StickBatch(batchSize, geomBuffer.getFacetsCount() / tubesPerBatch);
        StickBatch tubeBatchNeg = new StickBatch(batchSize, geomBuffer.getFacetsCount() / tubesPerBatch);
        CollectionUtils.addToMapOfArrayLists(tubeBatchesPos, structure, tubeBatchPos);
        CollectionUtils.addToMapOfArrayLists(tubeBatchesNeg, structure, tubeBatchNeg);

        for (int ri1 = 0; ri1 < residues.size(); ri1++) {
            for (int ri2 = ri1; ri2 < residues.size(); ri2++) {
                Residue r1 = residues.get(ri1);
                Residue r2 = residues.get(ri2);

                float correlation = (float) controller.getCorrelation(r1, r2);
                Color lineColor = Color.interpolate(new Color("#dc143c"), new Color("#18f05c"), (correlation + 1.0f) / 2.0f);

                if (VecmathUtils.distance(r1.getAlphaCarbon().getPosition(NMAController.getDefault().getActiveInitialStructureSnapshotIdByStruct(structure)),
                        r2.getAlphaCarbon().getPosition(NMAController.getDefault().getActiveInitialStructureSnapshotIdByStruct(structure))) > 8) {
                    if ((correlation > NMAController.getDefault().getCorrelationThresholdPos()) && (correlation <= 1.0)) {
                        if (tubeBatchPos.isAlmostFull() || tubeBatchPos.isFull()) {
                            tubeBatchPos = new StickBatch(batchSize, geomBuffer.getFacetsCount() / tubesPerBatch);
                            CollectionUtils.addToMapOfArrayLists(tubeBatchesPos, structure, tubeBatchPos);
                        }
                        try {
                            tubeBatchPos.add(r1.getAlphaCarbon(), r2.getAlphaCarbon(), lineColor, lineColor);
                        } catch (BatchOverflowException ex) {
                            System.err.println("Batch overflowed:" + ex.getMessage());
                        }
                    }
                    if ((correlation < NMAController.getDefault().getCorrelationThresholdNeg()) && (correlation >= -1.0) /*&& correlation < 0.*/) {
                        if (tubeBatchNeg.isAlmostFull() || tubeBatchNeg.isFull()) {
                            tubeBatchNeg = new StickBatch(batchSize, geomBuffer.getFacetsCount() / tubesPerBatch);
                            CollectionUtils.addToMapOfArrayLists(tubeBatchesNeg, structure, tubeBatchNeg);
                        }
                        try {
                            tubeBatchNeg.add(r1.getAlphaCarbon(), r2.getAlphaCarbon(), lineColor, lineColor);
                        } catch (BatchOverflowException ex) {
                            System.err.println("Batch overflowed:" + ex.getMessage());
                        }
                    }
                }
            }
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        geomBuffer = null;
    }

    @Override
    public void onCorrelationThresholdChanged() {
        tubeBatchesPos.clear();
        tubeBatchesNeg.clear();
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void onCorrelationsComputed() {
    }

}
