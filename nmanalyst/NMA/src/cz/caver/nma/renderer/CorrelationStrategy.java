package cz.caver.nma.renderer;

import com.caversoft.color.Color;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.primary.Residue;
import com.jogamp.opengl.GL;
import cz.caver.renderer.glsl.GLSLProgram;
import cz.caver.renderer.glsl.GLSLProgramGenerator;
import com.jogamp.opengl.GL2GL3;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionChangeListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.nma.NMAController;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.StickBatch;
import cz.caver.renderer.buffer.TubeBuffer;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import cz.visitlab.core.collections.CollectionUtils;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Strategy for rendering correlation lines.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CorrelationStrategy extends StructureRenderingStrategy implements NMACorrelationListener, SelectionListener, SelectionActivityListener, SelectionChangeListener {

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
    private float frame = -1;

    SelectionController sc = SelectionController.getDefault();

    public CorrelationStrategy(int divSteps, int tubesPerBatch) {
        this.divSteps = divSteps;
        this.tubesPerBatch = tubesPerBatch;
        this.batchSize = 2 * tubesPerBatch;
        NMAController.getDefault().registerListener(this);
        init();
    }

    private void init() {
        SelectionController.getDefault().addSelectionListener(this);
        SelectionController.getDefault().addSelectionActivityListener(this);
        SelectionController.getDefault().addSelectionChangeListener(this);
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
        if (structure.getCurrentFrame() != frame) {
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

    private Color interpolateColors(Color color1, Color color2, float t) {
        int r = (int) (color1.getRed() * (1 - t) + color2.getRed() * t);
        int g = (int) (color1.getGreen() * (1 - t) + color2.getGreen() * t);
        int b = (int) (color1.getBlue() * (1 - t) + color2.getBlue() * t);
        return new Color(r, g, b);
    }

    private Color getColorBasedOnScore(float score) {
        Color negativeColor = new Color(0, 0, 255);  // Blue for negative correlation
        Color positiveColor = new Color(255, 0, 0);  // Red for positive correlation
        Color neutralColor = new Color(255, 255, 255); // White for neutral

        if (score == 0) {
            return neutralColor;
        } else if (score > 0) {
            // Interpolate between white and red for positive scores
            return interpolateColors(neutralColor, positiveColor, score);
        } else {
            // Interpolate between white and blue for negative scores
            return interpolateColors(neutralColor, negativeColor, -score); // Use -score to make it a positive fraction
        }
    }

    /**
     * Computes the tube batches for rendering.
     */
    private void updateBatches() {
        frame = structure.getCurrentKeyframe();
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

        Set<Residue> residues = new HashSet<>();
        for (GlobalSelection selection : sc.getActiveSelections()) {
            residues.addAll(selection.getResidues());
        }

        // Extract the relevant residues.
        if (controller.isIsAChainFilter()) {
            residues = structure.getAminoAcidResidues().stream()
                    .filter(b -> b.getChain().getIdentifier().equals("A"))
                    .collect(Collectors.toSet());
        } else if (residues.isEmpty()) {
            residues = new HashSet<Residue>(structure.getAminoAcidResidues());
        }

        Set<Residue> residueSetForChain = residues.stream()
                .filter(r -> NMAController.getDefault().getTempComputedForChainListByStruct(structure)
                //.contains(c))
                .contains(r.getChain().getIdentifier())
                && !r.isSolvent())
                .collect(Collectors.toSet());

        StickBatch tubeBatchPos = new StickBatch(batchSize, geomBuffer.getFacetsCount() / tubesPerBatch);
        StickBatch tubeBatchNeg = new StickBatch(batchSize, geomBuffer.getFacetsCount() / tubesPerBatch);
        CollectionUtils.addToMapOfArrayLists(tubeBatchesPos, structure, tubeBatchPos);
        CollectionUtils.addToMapOfArrayLists(tubeBatchesNeg, structure, tubeBatchNeg);

        List<Residue> residueListForChain = new ArrayList<>(residueSetForChain);

        for (int i = 0; i < residueSetForChain.size(); i++) {
            Residue r1 = residueListForChain.get(i);
            for (int j = i + 1; j < residueSetForChain.size(); j++) {  // starts from the next residue
                Residue r2 = residueListForChain.get(j);
                if (r1.isAminoAcid() && r2.isAminoAcid()
                        && !r1.isSolvent() && !r2.isSolvent()
                        && r1.getAlphaCarbon() != null && r2.getAlphaCarbon() != null) {
                    float correlation = (float) controller.getCorrelation(r1, r2);
                    Color lineColor = getColorBasedOnScore(correlation);

                    if (VecmathUtils.distance(r1.getAlphaCarbon().getPosition(controller.getActiveInitialStructureSnapshotIdByStruct(structure)),
                            r2.getAlphaCarbon().getPosition(controller.getActiveInitialStructureSnapshotIdByStruct(structure))) > 8) {
                        if ((correlation > controller.getCorrelationThresholdPos()) && (correlation <= 1.0)) {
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
                        if ((correlation < controller.getCorrelationThresholdNeg()) && (correlation >= -1.0) /*&& correlation < 0.*/) {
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
    public void onCorrelationsComputed(Structure structure) {
        tubeBatchesPos.remove(structure);
        tubeBatchesNeg.remove(structure);
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void selectionAdded(GlobalSelection selection) {
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
    }

    @Override
    public void activeSelectionsAdded(Collection<GlobalSelection> selections) {
        Set<Structure> affectedStructures = selections.stream()
                .flatMap(s -> getStructuresFromSelection(s).stream())
                .collect(Collectors.toSet());
        for (Structure structure : affectedStructures) {
            tubeBatchesPos.remove(structure);
            tubeBatchesNeg.remove(structure);
        }
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
        Set<Structure> affectedStructures = selections.stream()
                .flatMap(s -> getStructuresFromSelection(s).stream())
                .collect(Collectors.toSet());
        for (Structure structure : affectedStructures) {
            tubeBatchesPos.remove(structure);
            tubeBatchesNeg.remove(structure);
        }
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        Set<Structure> affectedStructures = elements.stream()
                .map(StructureElement::getStructure)
                .collect(Collectors.toSet());
        for (Structure structure : affectedStructures) {
            tubeBatchesPos.remove(structure);
            tubeBatchesNeg.remove(structure);
        }
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        Set<Structure> affectedStructures = elements.stream()
                .map(StructureElement::getStructure)
                .collect(Collectors.toSet());
        for (Structure structure : affectedStructures) {
            tubeBatchesPos.remove(structure);
            tubeBatchesNeg.remove(structure);
        }
        RenderingRefresher.requestRefresh();
    }

    private Set<Structure> getStructuresFromSelection(GlobalSelection selection) {
        Set<Structure> structures = new HashSet<>();
        for (StructureElement element : selection.getSelectedElements()) {
            structures.add(element.getStructure());
        }
        return structures;
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {

        Set<Structure> affectedStructures = getStructuresFromSelection(selection);
        for (Structure structure : affectedStructures) {
            tubeBatchesPos.remove(structure);
            tubeBatchesNeg.remove(structure);
        }

        RenderingRefresher.requestRefresh();
    }

    @Override
    public void selectionNameChanged(GlobalSelection selection) {

    }

    @Override
    public void onCorrelationSticksChanged(Structure structure) {
    }
}
