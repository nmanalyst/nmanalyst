package cz.caver.nma.renderer;

import com.caversoft.color.Color;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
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
import cz.caver.controller.selection.StructureSelection;
import cz.caver.nma.NMAController;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.batch.BatchOverflowException;
import cz.caver.renderer.batch.StickBatch;
import cz.caver.renderer.buffer.TubeBuffer;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.openide.util.Lookup;

/**
 * Strategy for rendering correlation lines.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CorrelationStrategy extends StructureRenderingStrategy implements NMACorrelationListener, SelectionListener, SelectionActivityListener,
        SelectionChangeListener, IStructureActivityListener {

    private static final com.caversoft.log.Log LOG = new com.caversoft.log.Log(CorrelationStrategy.class);

    /**
     * Number of division steps.
     */
    private final int divSteps;
    /**
     * Size of one batch.
     */
    private final int batchSize;
    /**
     * The NMA controller.
     */
    NMAController controller = NMAController.getDefault();
    private final StructureController structureController;
    /**
     * The tube batches for rendering by structure.
     */
    private final int tubesPerBatch;
    private final float frame = -1;

    SelectionController sc = SelectionController.getDefault();

    private final Map<Structure, StructureCorrelationData> structureDataMap = new ConcurrentHashMap<>();

    private static class StructureCorrelationData {

        final Structure structureCorrelation;
        final ArrayList<StickBatch> tubeBatchesPos = new ArrayList<>();
        final ArrayList<StickBatch> tubeBatchesNeg = new ArrayList<>();
        float frame = -1;

        StructureCorrelationData(Structure struct) {
            this.structureCorrelation = struct;
        }

        void clearBatches() {
            tubeBatchesPos.forEach(StickBatch::clearBatch);
            tubeBatchesNeg.forEach(StickBatch::clearBatch);
            tubeBatchesPos.clear();
            tubeBatchesNeg.clear();
        }
    }

    public CorrelationStrategy(int divSteps, int tubesPerBatch) {
        this.divSteps = divSteps;
        this.tubesPerBatch = tubesPerBatch;
        this.batchSize = 2 * tubesPerBatch;
        NMAController.getDefault().registerListener(this);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        init();
    }

    private void init() {
        SelectionController.getDefault().addSelectionListener(this);
        SelectionController.getDefault().addSelectionActivityListener(this);
        SelectionController.getDefault().addSelectionChangeListener(this);

        structureController.registerListener(this);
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
    /**
     * Modified render method for CorrelationStrategy with better error handling
     */
    @Override
    public void render(GL2GL3 gl) {
        try {
            gl.glDisable(GL.GL_CULL_FACE);

            // Get the set of structures that need to be rendered
            Set<Structure> structuresToRender = getStructuresToRender(false);
            if (structuresToRender == null || structuresToRender.isEmpty()) {
                return;
            }

            // Get the RenderManager instance
            RenderManager renderManager = Lookup.getDefault().lookup(RenderManager.class);
            if (renderManager == null) {
                return;
            }

            for (Structure struct : structuresToRender) {
                // Skip structures with active correlation computation
                if (controller.isCorrelationComputationActive(struct)) {
                    continue;
                }

                // Get the corresponding RenderableStructure
                RenderableStructure rs = renderManager.getRenderableStructure(struct);
                if (rs == null) {
                    continue;
                }

                try {
                    // Prepare rendering for this specific struct
                    prepareRenderingForStructure(gl, struct, rs);

                    // Get or create the StructureCorrelationData
                    StructureCorrelationData data = structureDataMap.computeIfAbsent(struct, StructureCorrelationData::new);
                    if (data == null) {
                        continue;
                    }

                    // Check if batches need updating
                    if (data.tubeBatchesPos.isEmpty() || data.tubeBatchesNeg.isEmpty() || struct.getCurrentFrame() != data.frame) {
                        try {
                            updateBatches(struct);
                        } catch (Exception e) {
                            LOG.error("Error updating batches for structure " + struct.getName() + ": " + e.getMessage());
                            continue;
                        }
                    }

                    // Safety check - ensure buffers exist
                    if (geomBuffer == null) {
                        continue;
                    }

                    // Render positive correlation sticks with safety checks
                    for (StickBatch stickBatch : data.tubeBatchesPos) {
                        if (stickBatch != null) {
                            try {
                                stickBatch.renderBatch(gl);
                            } catch (Exception e) {
                                LOG.error("Error rendering positive batch: " + e.getMessage());
                            }
                        }
                    }

                    // Render negative correlation sticks with safety checks
                    for (StickBatch stickBatch : data.tubeBatchesNeg) {
                        if (stickBatch != null) {
                            try {
                                stickBatch.renderBatch(gl);
                            } catch (Exception e) {
                                LOG.error("Error rendering negative batch: " + e.getMessage());
                            }
                        }
                    }
                } catch (Exception e) {
                    LOG.error("Error rendering correlation for structure " + struct.getName() + ": " + e.getMessage());
                }
            }

            // Final safety check for unbinding
            if (geomBuffer != null) {
                try {
                    geomBuffer.unbind();
                } catch (Exception e) {
                    LOG.error("Error unbinding geometry buffer: " + e.getMessage());
                }
            }
        } catch (Exception e) {
            LOG.error("Unexpected error in correlation rendering: " + e.getMessage());
        }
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

    private void prepareRenderingForStructure(GL2GL3 gl, Structure struct, RenderableStructure rs) {
        this.structure = struct;
        this.renderableStructure = rs;
        prepareRendering(gl);
    }

    /**
     * Computes the tube batches for rendering.
     */
    private void updateBatches(Structure struct) {
        StructureCorrelationData data = structureDataMap.computeIfAbsent(struct, StructureCorrelationData::new);
        data.frame = struct.getCurrentKeyframe();

        // Clear existing batches for the structure
        data.clearBatches();

        // Fetch residues based on selections and filters
        List<Residue> residues = getRelevantResidues(struct);

        // Initialize new batches using geomBuffer
        StickBatch tubeBatchPos = new StickBatch(batchSize, geomBuffer.getFacetsCount() / tubesPerBatch);
        StickBatch tubeBatchNeg = new StickBatch(batchSize, geomBuffer.getFacetsCount() / tubesPerBatch);
        data.tubeBatchesPos.add(tubeBatchPos);
        data.tubeBatchesNeg.add(tubeBatchNeg);

        float correlationThresholdPos = controller.getCorrelationThresholdPos(struct);
        float correlationThresholdNeg = controller.getCorrelationThresholdNeg(struct);

        for (int i = 0; i < residues.size(); i++) {
            Residue r1 = residues.get(i);
            for (int j = i + 1; j < residues.size(); j++) {
                Residue r2 = residues.get(j);
                if (r1.isAminoAcid() && r2.isAminoAcid()
                        && !r1.isSolvent() && !r2.isSolvent()
                        && r1.getAlphaCarbon() != null && r2.getAlphaCarbon() != null) {
                    float correlation = (float) controller.getCorrelation(struct, r1, r2);
                    Color lineColor = getColorBasedOnScore(correlation);

                    if (VecmathUtils.distance(r1.getAlphaCarbon().getPosition(controller.getActiveInitialStructureSnapshotIdByStruct(struct)),
                            r2.getAlphaCarbon().getPosition(controller.getActiveInitialStructureSnapshotIdByStruct(struct))) > 8) {
                        if ((correlation > correlationThresholdPos) && (correlation <= 1.0)) {
                            if (tubeBatchPos.isAlmostFull() || tubeBatchPos.isFull()) {
                                tubeBatchPos = new StickBatch(batchSize, geomBuffer.getFacetsCount() / tubesPerBatch);
                                data.tubeBatchesPos.add(tubeBatchPos);
                            }
                            try {
                                tubeBatchPos.add(r1.getAlphaCarbon(), r2.getAlphaCarbon(), lineColor, lineColor);
                            } catch (BatchOverflowException ex) {
                                LOG.error("Batch overflowed:" + ex.getMessage());
                            }
                        }
                        if ((correlation < correlationThresholdNeg) && (correlation >= -1.0)) {
                            if (tubeBatchNeg.isAlmostFull() || tubeBatchNeg.isFull()) {
                                tubeBatchNeg = new StickBatch(batchSize, geomBuffer.getFacetsCount() / tubesPerBatch);
                                data.tubeBatchesNeg.add(tubeBatchNeg);
                            }
                            try {
                                tubeBatchNeg.add(r1.getAlphaCarbon(), r2.getAlphaCarbon(), lineColor, lineColor);
                            } catch (BatchOverflowException ex) {
                                LOG.error("Batch overflowed:" + ex.getMessage());
                            }
                        }
                    }
                }
            }
        }
    }

    private Set<Structure> getStructuresToRender(boolean useAllStructuresWithCorrelations) {
        Set<Structure> structuresWithCorrelations;
        if (useAllStructuresWithCorrelations) {
            structuresWithCorrelations = controller.getStructuresWithComputedCorrelations();
        } else {
            structuresWithCorrelations = structureController.getActiveStructures();
        }

        // Filter structures that have correlation sticks activated
        structuresWithCorrelations = structuresWithCorrelations.stream()
                .filter(structure -> controller.getCorrelationStickBooleanStructMap()
                .getOrDefault(structure, false))
                .collect(Collectors.toSet());

        return structuresWithCorrelations;
    }

    private List<Residue> getRelevantResidues(Structure struct) {
        List<Residue> residues = new ArrayList<>();
        for (GlobalSelection selection : sc.getActiveSelections()) {
            StructureSelection structSel = selection.getStructureSelections().get(struct);
            for (Residue residue : structSel.getResidues()) {
                //if (residue.getStructure().equals(struct)) {
                residues.add(residue);
                //}
            }
        }
        //}
        // get individual structure selection from global selection, hopefully contaains same resdieus selected twice
        // List of residues should have the residues two times

        // Apply chain filter if needed
        if (controller.isIsAChainFilter()) {
            residues = residues.stream()
                    .filter(r -> r.getChain().getIdentifier().equals("A"))
                    .collect(Collectors.toList());
        }

        // If no residues are selected for this structure, use all amino acid residues
        if (residues.isEmpty()) {
            residues = new ArrayList<>(struct.getAminoAcidResidues());
        }

        // Further filtering
        List<String> computedChains = controller.getComputedChainsForStructure(struct);
        residues = residues.stream()
                .filter(r -> computedChains.contains(r.getChain().getIdentifier()) && !r.isSolvent())
                .collect(Collectors.toList());

        return residues;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        geomBuffer = null;
    }

    @Override
    public void onCorrelationThresholdChanged() {
        for (StructureCorrelationData data : structureDataMap.values()) {
            data.clearBatches();
        }
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void onCorrelationsComputed(Structure struct) {
        StructureCorrelationData data = structureDataMap.get(struct);
        if (data != null) {
            data.clearBatches();
        }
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
        clearBatchesDataForStructures(affectedStructures);
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
        Set<Structure> affectedStructures = selections.stream()
                .flatMap(s -> getStructuresFromSelection(s).stream())
                .collect(Collectors.toSet());
        clearBatchesDataForStructures(affectedStructures);
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {
        Set<Structure> affectedStructures = getStructuresFromActiveSelections();
        clearBatchesDataForStructures(affectedStructures);
        RenderingRefresher.requestRefresh();
    }

    private Set<Structure> getStructuresFromActiveSelections() {
        Set<Structure> structures = new HashSet<>();
        for (GlobalSelection sel : sc.getActiveSelections()) {
            for (StructureElement element : sel.getSelectedElements()) {
                structures.add(element.getStructure());
            }
        }
        return structures;
    }

    private Set<Structure> getStructuresFromSelection(GlobalSelection selection) {
        return selection.getSelectedElements().stream()
                .map(StructureElement::getStructure)
                .collect(Collectors.toSet());
    }

    @Override
    public void selectionNameChanged(GlobalSelection selection) {

    }

    @Override
    public void onCorrelationSticksChanged(Structure struct) {
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        clearBatchesDataForStructures(new HashSet<>(structures));
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        clearBatchesDataForStructures(new HashSet<>(structures));
        RenderingRefresher.requestRefresh();
    }

    public void clearBatchesDataForStructures(Set<Structure> affectedStructures) {
        for (Structure struct : affectedStructures) {
            StructureCorrelationData data = structureDataMap.get(struct);
            if (data != null) {
                data.clearBatches();
            }
        }
    }

}
