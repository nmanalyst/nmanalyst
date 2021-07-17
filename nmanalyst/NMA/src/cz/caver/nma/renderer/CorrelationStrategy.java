package cz.caver.nma.renderer;

import com.caversoft.color.Color;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.primary.Residue;
import com.jogamp.opengl.GL;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import java.util.List;
import com.jogamp.opengl.GL2GL3;
import cz.caver.nma.NMAController;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.StickBatch;
import cz.caver.renderer.buffer.TubeBuffer;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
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
     * Object of tube batch for rendering.
     */
    private StickBatch tubeBatchPos;
    private StickBatch tubeBatchNeg;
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
        List<Residue> residues = null;
        if (NMAController.getDefault().isIsAChainFilter()) {
            residues = structure.getAminoAcidResidues().stream().filter(b
                    -> b.getChain().getIdentifier().equals("A")).collect(Collectors.toList());
        } else {
            residues = structure.getAminoAcidResidues();
        }

//        Mesh mesh = new Mesh(true);
//        List<Color> colors = new ArrayList<>();
//        int si = 0;
        gl.glDisable(GL.GL_CULL_FACE);
        prepareRendering(gl);
        tubeBatchPos = new StickBatch(batchSize, geomBuffer.getFacetsCount() / tubesPerBatch);
        tubeBatchNeg = new StickBatch(batchSize, geomBuffer.getFacetsCount() / tubesPerBatch);

//        if (!buffers.containsKey(structure) || buffers.get(structure) == null) {
        for (int ri1 = 0; ri1 < residues.size(); ri1++) {
            for (int ri2 = ri1; ri2 < residues.size(); ri2++) {
                Residue r1 = residues.get(ri1);
                Residue r2 = residues.get(ri2);

                float correlation = (float) NMAController.getDefault().getCorrelation(r1, r2);
//                    Color lineColor = Color.interpolate(Color.BLUE, Color.RED, (correlation + 1.0f) / 2.0f);
                Color lineColor = Color.interpolate(new Color("#5ab4ac"), new Color("#d8b365"), (correlation + 1.0f) / 2.0f);

//                if (Math.abs(correlation) > NMAController.getDefault().getCorrelationThresholdPos()) {
                    if (VecmathUtils.distance(r1.getAlphaCarbon().getPosition(NMAController.getDefault().getActiveInitialStructureSnapshotIdByStruct(structure)),
                            r2.getAlphaCarbon().getPosition(NMAController.getDefault().getActiveInitialStructureSnapshotIdByStruct(structure))) > 8) {
                        if ((correlation > NMAController.getDefault().getCorrelationThresholdPos()) && (correlation <= 1.0)) {
//                        Vector3f p1 = r1.getAlphaCarbon().getPosition();
//                        Vector3f p2 = r2.getAlphaCarbon().getPosition();
//
//                        if (p1 == null || p2 == null) {
//                            continue;
//                        }
//                            Vertex start = new Vertex(p1);
//                            Vertex end = new Vertex(p2);
//                            Face line = new Face(si, si + 1, 0);
//                            // add to mesh
//                            mesh.addVertex(start);
//                            mesh.addVertex(end);
//                            mesh.addFace(line);
//                            // increment
//                            si += 2;
//                            //buffer.addColoredVertex(p1, lineColor);
//                            //buffer.addColoredVertex(p2, lineColor);
//                            colors.add(lineColor);
//                            colors.add(lineColor);
                            if (tubeBatchPos.isAlmostFull() || tubeBatchPos.isFull()) {
                                renderBatchPos(gl);
                            }
                            try {
                                tubeBatchPos.add(r1.getAlphaCarbon(), r2.getAlphaCarbon(), lineColor, lineColor);
                            } catch (BatchOverflowException ex) {
                                System.err.println("Batch overflowed:" + ex.getMessage());
                            }
                        }
                        if ((correlation < NMAController.getDefault().getCorrelationThresholdNeg()) && (correlation >= -1.0) /*&& correlation < 0.*/) {
                            if (tubeBatchNeg.isAlmostFull() || tubeBatchNeg.isFull()) {
                                renderBatchNeg(gl);
                            }
                            try {
                                tubeBatchNeg.add(r1.getAlphaCarbon(), r2.getAlphaCarbon(), lineColor, lineColor);
                            } catch (BatchOverflowException ex) {
                                System.err.println("Batch overflowed:" + ex.getMessage());
                            }
                        }
                    }
//                }
            }
        }
//            buffers.put(structure, new ColoredVertexBuffer(mesh));
//            buffers.get(structure).setColors(colors);
//        }
//
//        geomBuffer = buffers.get(structure);
//        if (geomBuffer == null) {
//            return;
//        }
//
//        gl.glLineWidth(3f);
//
//        prepareRendering(gl, geomBuffer);
//        gl.glDrawElements(GL.GL_LINES, geomBuffer.getFacetsCount() * 2, GL.GL_UNSIGNED_INT, 0);

        /*
         * Render last batch - if there is something to render.
         */
        if (!tubeBatchPos.isEmpty()) {
            renderBatchPos(gl);
        }
        if (!tubeBatchNeg.isEmpty()) {
            renderBatchNeg(gl);
        }

        geomBuffer.unbind();
    }

    /**
     * Renders one batch and clears it after rendering.
     *
     * @param gl
     */
    private void renderBatchPos(GL2GL3 gl) {
        tubeBatchPos.renderBatch(gl);
        tubeBatchPos.clearBatch();
    }

    private void renderBatchNeg(GL2GL3 gl) {
        tubeBatchNeg.renderBatch(gl);
        tubeBatchNeg.clearBatch();
    }

    @Override
    public void invalidate() {
        super.invalidate();
        geomBuffer = null;
    }

    @Override
    public void onCorrelationThresholdChanged() {
//        buffers.clear();
    }

    @Override
    public void onCorrelationsComputed() {
    }

}
