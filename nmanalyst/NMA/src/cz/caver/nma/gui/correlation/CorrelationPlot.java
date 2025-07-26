package cz.caver.nma.gui.correlation;

import com.caversoft.color.Color;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.model.NMAResult;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.DatasetEventListener;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.matrix.MatrixPlot;
import cz.caver.visualization.properties.QuantitativeProperty_OLD;
import cz.caver.visualization.shapes.RectangularCrossDataItemShape;
import cz.caver.visualization.shapes.SimpleDataItemShape;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.apache.commons.collections4.iterators.IteratorIterable;
import org.apache.commons.collections4.iterators.ReverseListIterator;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.data.Range;
import org.jfree.ui.RectangleEdge;
import org.openide.util.Lookup;

public class CorrelationPlot extends MatrixPlot implements DatasetEventListener, NMAListener, RenderCompletionListener {

    SelectionController sc = SelectionController.getDefault();
    static NMAController nmaController = NMAController.getDefault();
    SelectionColorController scc = Lookup.getDefault().lookup(SelectionColorController.class);
    private final NumberAxis axis = new NumberAxis();
    Rectangle2D dataArea;
    Rectangle2D dataAreaMatrix;
    public Map<Structure, Image> precomputedBuffersByStruct = new HashMap();
    public Map<Structure, Boolean> isBuffferComnputingByStruct = new HashMap();
    private static final Log log = new Log(Functions.class);

    // Various legend settings.
    public int LEGEND_HEIGHT = 200;
    public int LEGEND_WIDHT = 80;
    public int insets = 10;
    public int axis_offset = 30;

    int CHAIN_OFFSET = 2 * insets + axis_offset;
    int CHAIN_VERTICAL_OFFSET = (axis_offset / 2);

    int minDistanceBetweenLabelsX = 50; // 50 pixels between each label on the x-axis
    int minDistanceBetweenLabelsY = 50; // 50 pixels between each label on the y-axis
    int originalFontSize = 18;

    // Here you can get initial size
    private boolean isWindowWidthInitialized = false;
    private boolean isWindowHeightInitialized = false;

    private int originalWindowWidth = 0;
    private int originalWindowHeight = 0;

    private static final Logger LOG = Logger.getLogger(CorrelationPlot.class.getName());

    private final CorrelationRenderingManager renderingManager = new CorrelationRenderingManager();

    public CorrelationPlot(CorrelationDataset dataset) {
        super(dataset);

        init();
    }

    private void init() {
        nmaController.registerListener(this);
        // FIX: Register this plot as a listener to its own rendering manager.
        // This is where the connection is made.
        this.renderingManager.addListener(this);
    }

    @Override
    public void setDataset(IMatrixDataset dataset) {
        if (this.dataset != null) {
            this.dataset.removeListener(this);
        }
        if (dataset != null) {
            dataset.registerListener(this);
        }
        super.setDataset(dataset);
    }

    @Override
    public void nmaResultAdded(NMAEvent e) {
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
// Remove any cached buffers for this structure
        StructureRenderingState state = renderingManager.getState(e.getStructure());
        if (state != null) {
            state.cancelRendering();
            state.setBuffer(null);
        }

        nmaController.setDataset(NMADataType.CORRELATION, null);
    }

    @Override
    public void nmaRemoved(NMAEvent e) {
    }

    @Override
    public void activeNMAsChanged(NMAEvent e) {
    }

    @Override
    public void activeNMASetsChanged() {
    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {
    }

    @Override
    public IDataType getDataType() {
        return NMADataType.CORRELATION;
    }

    @Override
    public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset) {
    }

    @Override
    public void nmaBatchProcessingComplete() {
    }

    /**
     * FIX: Implementation of the RenderCompletionListener interface. This
     * method will be called on the EDT when a render finishes.
     *
     * @param completedStructure The structure that just finished rendering.
     */
    @Override
    public void onRenderCompleted(Structure completedStructure) {
        Structure activeStructure = nmaController.getSelectedStructure();

        // We only care if the completed render is for the structure currently visible.
        if (completedStructure != null && completedStructure.equals(activeStructure)) {
            LOG.info("Render completion event received for active structure (" + activeStructure.getName() + "). Firing chart change event to repaint.");
            // fireChangeEvent() is the standard JFreeChart method to trigger a full repaint of the chart panel.
            fireChangeEvent();
        } else {
            LOG.info("Render completion event received for an INACTIVE structure ("
                    + (completedStructure != null ? completedStructure.getName() : "null")
                    + "). No repaint triggered.");
        }
    }

    private class ResidueSequence {

        public int start;
        public int end;

        public ResidueSequence(int start, int end) {
            this.start = start;
            this.end = end;
        }

        @Override
        public int hashCode() {
            int hash = this.start * 31 + this.end * 17;
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj == null) {
                return false;
            }
            if (getClass() != obj.getClass()) {
                return false;
            }
            final ResidueSequence other = (ResidueSequence) obj;
            if (this.start != other.start) {
                return false;
            }
            if (this.end != other.end) {
                return false;
            }
            return true;
        }

    }

    /**
     * {@inheritDoc} FIX: This method is now the central point for deciding WHAT
     * to draw, but it delegates the decision of WHEN to render to the
     * CorrelationRenderingManager. This breaks the repaint->render->repaint
     * feedback loop.
     */
    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {
        Structure structure = nmaController.getSelectedStructure();
        if (structure == null) {
            drawNoDataMessage(g2d, area);
            return;
        }

        // Get the state for the current structure
        StructureRenderingState state = renderingManager.getState(structure);

        // --- Decision Logic ---
        if (state.hasCompletedBuffer()) {
            // STATE 1: We have a valid, complete buffer. Draw it.
            LOG.fine("Drawing completed buffer for: " + structure.getName());
            drawBufferAndLegend(g2d, area, state.getBuffer(), structure);

        } else if (state.isRendering()) {
            // STATE 2: Rendering is in progress. Draw a progress message.
            LOG.fine("Drawing 'in progress' message for: " + structure.getName());
            drawRenderingInProgress(g2d, area, structure);

        } else {
            // STATE 3: Idle, Cancelled, or Error. We need to (re)start rendering.
            // First, try to load a buffer from disk if one exists.
            if (state.loadBufferFromDisk()) {
                LOG.info("Loaded buffer from disk for " + structure.getName() + ". Redrawing.");
                // Loading was successful, the state is now COMPLETED. We can redraw immediately.
                drawBufferAndLegend(g2d, area, state.getBuffer(), structure);
            } else {
                // No buffer on disk, we must render from scratch.
                LOG.info("Requesting new render for structure: " + structure.getName() + " with state: " + state.getStatus());

                // Get the current dataset required for rendering.
                Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
                if (nmaResult.isPresent()) {
                    CorrelationDataset datasetToRender = nmaController.getPrecomputedCorrelationDatasetByStruct(
                            nmaResult.get().getNMAs(), structure);

                    if (datasetToRender != null && !datasetToRender.isEmpty()) {
                        // Delegate the actual task creation to the NMAController/Manager
                        // This call will be non-blocking and will only start a task if not already running.
                        nmaController.requestCorrelationRender(structure, datasetToRender, renderingManager);
                        // While waiting for the render to start, draw the progress message.
                        drawRenderingInProgress(g2d, area, structure);
                    } else {
                        drawNoDataMessage(g2d, area); // No data available to render
                    }
                } else {
                    drawNoDataMessage(g2d, area); // No NMA result available
                }
            }
        }
    }

    /**
     * Draws a rendering in progress message.
     */
    private void drawRenderingInProgress(Graphics2D g2d, Rectangle2D area, Structure structure) {
        g2d.setColor(java.awt.Color.WHITE);
        g2d.fillRect((int) area.getX(), (int) area.getY(),
                (int) area.getWidth(), (int) area.getHeight());

        g2d.setColor(java.awt.Color.DARK_GRAY);
        g2d.setFont(new java.awt.Font("Arial", java.awt.Font.BOLD, 14));
        String message = "Rendering correlation matrix for " + structure.getName() + "...";
        int msgWidth = g2d.getFontMetrics().stringWidth(message);
        g2d.drawString(message,
                (int) (area.getX() + (area.getWidth() - msgWidth) / 2),
                (int) (area.getY() + area.getHeight() / 2));

        // Display progress if available
        StructureRenderingState state = renderingManager.getState(structure);
        if (state != null) {
            int progress = state.getCompletionPercentage();
            String progressMsg = progress + "% complete";
            int progWidth = g2d.getFontMetrics().stringWidth(progressMsg);
            g2d.drawString(progressMsg,
                    (int) (area.getX() + (area.getWidth() - progWidth) / 2),
                    (int) (area.getY() + area.getHeight() / 2) + 20);
        }
    }

    /**
     * Draws a message when rendering was cancelled.
     */
    private void drawRenderingCancelled(Graphics2D g2d, Rectangle2D area, Structure structure) {
        g2d.setColor(java.awt.Color.WHITE);
        g2d.fillRect((int) area.getX(), (int) area.getY(),
                (int) area.getWidth(), (int) area.getHeight());

        g2d.setColor(java.awt.Color.DARK_GRAY);
        g2d.setFont(new java.awt.Font("Arial", java.awt.Font.BOLD, 14));
        String message = "Rendering was cancelled for " + structure.getName();
        String instructionMsg = "The visualization will restart automatically";

        int msgWidth = g2d.getFontMetrics().stringWidth(message);
        int instructWidth = g2d.getFontMetrics().stringWidth(instructionMsg);

        g2d.drawString(message,
                (int) (area.getX() + (area.getWidth() - msgWidth) / 2),
                (int) (area.getY() + area.getHeight() / 2));

        g2d.drawString(instructionMsg,
                (int) (area.getX() + (area.getWidth() - instructWidth) / 2),
                (int) (area.getY() + area.getHeight() / 2) + 20);
    }

    /**
     * Draws an error message when rendering failed.
     */
    private void drawRenderingError(Graphics2D g2d, Rectangle2D area, Structure structure, Exception error) {
        g2d.setColor(java.awt.Color.WHITE);
        g2d.fillRect((int) area.getX(), (int) area.getY(),
                (int) area.getWidth(), (int) area.getHeight());

        g2d.setColor(java.awt.Color.RED);
        g2d.setFont(new java.awt.Font("Arial", java.awt.Font.BOLD, 14));
        String message = "Error rendering correlation matrix for " + structure.getName();
        String errorMsg = (error != null) ? error.getMessage() : "Unknown error";

        int msgWidth = g2d.getFontMetrics().stringWidth(message);
        int errorWidth = g2d.getFontMetrics().stringWidth(errorMsg);

        g2d.drawString(message,
                (int) (area.getX() + (area.getWidth() - msgWidth) / 2),
                (int) (area.getY() + area.getHeight() / 2));

        g2d.drawString(errorMsg,
                (int) (area.getX() + (area.getWidth() - errorWidth) / 2),
                (int) (area.getY() + area.getHeight() / 2) + 20);
    }

    /**
     * Draws the buffer and legend in the specified area.
     */
    /**
     * Draws the buffer and legend in the specified area.
     */
    private void drawBufferAndLegend(Graphics2D g2d, Rectangle2D area, Image buffer, Structure structure) {
        // Renders the legend
        int LEGEND_TOP_PADDING = (int) (area.getHeight() - LEGEND_HEIGHT) / 2;
        Rectangle2D legend = new Rectangle2D.Double(area.getWidth() - LEGEND_WIDHT, LEGEND_TOP_PADDING,
                LEGEND_WIDHT, LEGEND_HEIGHT);

        // Get the dataset from controller to ensure we're using the right one
        CorrelationDataset structureDataset = null;
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (nmaResult.isPresent()) {
            structureDataset = nmaController.getPrecomputedCorrelationDatasetByStruct(
                    nmaResult.get().getNMAs(), structure);
        }

        // Fall back to the current dataset if needed
        if (structureDataset == null) {
            structureDataset = (CorrelationDataset) dataset;
        }

        // Draw the legend if we have a dataset
        if (structureDataset != null) {
            QuantitativeProperty_OLD datasetZProperty
                    = (QuantitativeProperty_OLD) structureDataset.getZProperty();
            datasetZProperty.drawLegend(g2d, RectangleEdge.LEFT, legend, new Range(-1d, 1d));
        }

        // Update the area excluding the legend
        dataArea = new Rectangle2D.Double(area.getX() + insets + axis_offset, area.getY() + insets,
                area.getWidth() - LEGEND_WIDHT - 2 * insets - axis_offset,
                area.getHeight() - 2 * insets - axis_offset);

        // Render the precomputed matrix
        double scaleX = dataArea.getWidth() / buffer.getWidth(null);
        double scaleY = dataArea.getHeight() / buffer.getHeight(null);
        AffineTransform transform = AffineTransform.getTranslateInstance(dataArea.getX(), dataArea.getY());
        transform.scale(scaleX, scaleY);
        g2d.drawImage(buffer, transform, null);

        // Draw axes if needed
        if (!nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {
            // Use AtomicReference to wrap the list
            AtomicReference<List<String>> tempComputedChainsRef = new AtomicReference<>(
                    nmaController.getTempComputedForChainListByStruct(structure)
            );

            // Handle potential null value
            if (tempComputedChainsRef.get() == null) {
                tempComputedChainsRef.set(Collections.emptyList());
            }

            List<Chain> listAllChains = structure.getChains().stream()
                    .filter(c -> tempComputedChainsRef.get().contains(c.getIdentifier()))
                    .collect(Collectors.toList());

            // Check if listAllChains is empty to avoid division by zero
            if (listAllChains.isEmpty()) {
                // Handle the case when there are no chains to render
                LOG.warning("No chains available for axis rendering: " + structure.getName());
                return;
            }

            List<Double> axisCoeffList = new ArrayList<>();
            List<Double> axisCoeffListVert = new ArrayList<>();
            axisCoeffList.add(dataArea.getX());
            axisCoeffListVert.add(dataArea.getY());
            for (int i = 1; i <= listAllChains.size(); i++) {
                axisCoeffList.add(((i * dataArea.getWidth()) / listAllChains.size()));
                axisCoeffListVert.add(((i * dataArea.getHeight()) / listAllChains.size()));
            }
            int chCpt = 0;
            int chCptVert = 0;

            for (Chain ch : listAllChains) {
                List<Residue> listRes = ch.getResidues().stream()
                        .filter(r -> r.isBase20AminoAcid() && !r.isSolvent())
                        .collect(Collectors.toList());

                if (listRes.isEmpty()) {
                    // Skip this chain if it has no valid residues
                    continue;
                }

                axis.setRange(listRes.get(0).getSequenceNumber() - 0.5, listRes.get(listRes.size() - 1).getSequenceNumber() + 0.5);
                axis.setLabel("Chain " + ch.getIdentifier());

                Rectangle2D newRectangleChainHoriz;

                if (chCpt == 0) {
                    g2d.translate(0, dataArea.getHeight() + 2 * insets);
                    newRectangleChainHoriz = new Rectangle2D.Double(axisCoeffList.get(chCpt), dataArea.getY(), (dataArea.getWidth() / listAllChains.size()), dataArea.getHeight());
                } else {
                    newRectangleChainHoriz = new Rectangle2D.Double(axisCoeffList.get(chCpt) + CHAIN_OFFSET + 1, dataArea.getY(), (dataArea.getWidth() / listAllChains.size()), dataArea.getHeight());
                }

                axis.draw(g2d, 0, area, newRectangleChainHoriz, RectangleEdge.BOTTOM, null);

                chCpt += 1;
            }

            Iterable<Chain> reverse = new IteratorIterable(new ReverseListIterator(listAllChains));
            for (Chain ch : reverse) {
                List<Residue> listRes = ch.getResidues().stream().filter(r -> r.isAminoAcid() && !r.isSolvent()).collect(Collectors.toList());
                axis.setRange(listRes.get(0).getSequenceNumber() - 0.5, listRes.get(listRes.size() - 1).getSequenceNumber() + 0.5); // 0.5 to move the axis tick into the middle
                axis.setLabel("");

                Rectangle2D newRectangleChainVert;

                if (chCptVert == 0) {
                    g2d.translate(dataArea.getX() - 2, -dataArea.getHeight() - insets * 2);
                    newRectangleChainVert = new Rectangle2D.Double(dataArea.getX(), axisCoeffListVert.get(chCptVert), dataArea.getWidth(), (dataArea.getHeight() / listAllChains.size()));
                } else {
                    newRectangleChainVert = new Rectangle2D.Double(dataArea.getX(), axisCoeffListVert.get(chCptVert) + CHAIN_VERTICAL_OFFSET, dataArea.getWidth(), (dataArea.getHeight() / listAllChains.size()));
                }

                axis.draw(g2d, 0, area, newRectangleChainVert, RectangleEdge.LEFT, null);

                chCptVert += 1;
            }

            List<Residue> chainListResidues = listAllChains.stream()
                    .flatMap(c -> c.getResidues().stream().filter(r -> r.isAminoAcid() && !r.isSolvent()))
                    .collect(Collectors.toList());
            if (listAllChains.size() != 1 && !nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {
                axis.setRange(1, chainListResidues.size() + 1);
            } else {
                axis.setRange(1, chainListResidues.size() + 1 /* since the area includes both start and end, we need to pretend there is an extra residue*/);
            }
        }
    }

    /**
     * Handles rendering errors in a scientifically appropriate manner without
     * attempting to display partial or synthetic data.
     */
    private void handleRenderingError(Structure structure, Graphics2D g2d, Rectangle2D area) {
        LOG.warning("Rendering error occurred for structure: " + structure.getName());

        // Get the rendering state
        StructureRenderingState state = renderingManager.getState(structure);

        // Reset the error state
        state.setStatus(StructureRenderingState.RenderingStatus.IDLE);

        try {
            // Clear the visualization area completely
            g2d.setColor(Color.WHITE.toColor());
            g2d.fill(area);

            // Display a scientifically appropriate error message
            g2d.setColor(Color.BLACK.toColor());
            g2d.setFont(new Font("Arial", Font.BOLD, 14));

            String[] message = {
                "Error: Correlation matrix rendering failed for " + structure.getName(),
                "The visualization cannot be displayed due to computational errors.",
                "Please verify your correlation data and parameters.",
                "You may need to recompute the correlation matrix for this structure."
            };

            int lineHeight = g2d.getFontMetrics().getHeight();
            int startY = (int) (area.getY() + area.getHeight() / 3);

            for (int i = 0; i < message.length; i++) {
                int msgWidth = g2d.getFontMetrics().stringWidth(message[i]);
                g2d.drawString(message[i],
                        (int) (area.getX() + (area.getWidth() - msgWidth) / 2),
                        startY + i * lineHeight);
            }

            // Log detailed diagnostic information
            LOG.severe("Diagnostic information for failed rendering of " + structure.getName() + ":");
            Runtime runtime = Runtime.getRuntime();
            LOG.severe(String.format("Memory: %d MB max, %d MB used",
                    runtime.maxMemory() / (1024 * 1024),
                    (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)));
            LOG.severe("Dataset size: " + (dataset != null ? dataset.size() + " items" : "null"));

            // Invalidate any potentially corrupted cached data
            nmaController.getIsCorrelationResetMapByStruct().put(structure, true);

        } catch (Exception e) {
            LOG.severe("Error handling also failed: " + e.getMessage());
        }
    }

    /**
     * Checks if a structure has a newly completed buffer available when
     * switching to it. This ensures we show the correct visualization state
     * after background renders complete.
     */
    private void checkForCompletedBackgroundRenders(Structure structure) {
        StructureRenderingState state = renderingManager.getState(structure);
        if (state != null && state.hasCompletedBuffer()) {
            //LOG.info("Found completed background render for structure: " + structure.getName());
            // Force a redraw to show the completed buffer
            fireChangeEvent();
        }
    }

    private Set<ResidueSequence> getSequences(Set<Residue> residues) {
        List<Residue> orderedResidues = new ArrayList<>(residues);
        Collections.sort(orderedResidues, new Comparator<Residue>() {
            @Override
            public int compare(Residue o1, Residue o2) {
                // Change to int for the method
                return Integer.compare(resolveResidueSequence(o1), resolveResidueSequence(o2));
            }
        });

        int i = 0;
        Set<ResidueSequence> sequences = new HashSet<>();
        if (!orderedResidues.isEmpty() && orderedResidues.stream().allMatch(res -> res.isAminoAcid())) {
            while (i < orderedResidues.size() && (!orderedResidues.get(i).isAminoAcid() || orderedResidues.get(i).isSolvent())) {
                i++;
            }

            int startSeq = resolveResidueSequence(orderedResidues.get(i));
            int currentSeq = resolveResidueSequence(orderedResidues.get(i));

            for (i = i + 1; i < orderedResidues.size(); i++) {
                if (orderedResidues.get(i).isAminoAcid() && !orderedResidues.get(i).isSolvent()) {

                    int prevSeq = resolveResidueSequence(orderedResidues.get(i - 1));
                    currentSeq = resolveResidueSequence(orderedResidues.get(i));
                    if (currentSeq - prevSeq != 1) {
                        sequences.add(new ResidueSequence(startSeq, prevSeq));
                        startSeq = currentSeq;
                    }
                }
            }
            sequences.add(new ResidueSequence(startSeq, currentSeq));
        }
        return sequences;
    }

    private void drawSelection(Graphics2D g2d, ResidueSequence sequence1, ResidueSequence sequence2, Color color1, Color color2, double spaceX, double spaceY) {
        // TODO Becareful here, Correlation dataset and matrix must be sync with active structure change. To check
        Structure structure = nmaController.getSelectedStructure();
        if (!nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {
            List<Chain> testChainList = new ArrayList<>(structure.getChains(new HashSet(nmaController.getTempComputedForChainListByStruct(structure))));

            Residue residueSequence1Start = resolveUniqueResidue(structure, testChainList, sequence1.start);
            Residue residueSequence2Start = resolveUniqueResidue(structure, testChainList, sequence2.start);
            Residue residueSequence1End = resolveUniqueResidue(structure, testChainList, sequence1.end);
            Residue residueSequence2End = resolveUniqueResidue(structure, testChainList, sequence2.end);

            if ((residueSequence1Start == null && residueSequence1End == null) || (residueSequence2Start == null
                    && residueSequence2End == null)) {
                return;
            }

            int x1 = (int) ((dataArea.getMinX() + (resolveResidueSequence(residueSequence1Start) - 1 /* we need to strat on the left*/) * spaceX));
            int x2 = (int) ((dataArea.getMinX() + (resolveResidueSequence(residueSequence1End) /*+ 1*/) * spaceX));
            int y1 = (int) ((dataArea.getMaxY() - (resolveResidueSequence(residueSequence2Start) - 1 /* we need to move one down as we render from bottom up*/) * spaceY));
            int y2 = (int) ((dataArea.getMaxY() - (resolveResidueSequence(residueSequence2End) /*+ 1*/) * spaceY));

            int minX = Math.min(x1, x2);
            int minY = Math.min(y1, y2);
            int maxX = Math.max(x1, x2);
            int maxY = Math.max(y1, y2);

            // horizontal
            g2d.setColor(color1.toColor());
            g2d.drawLine(minX, minY, maxX, minY);
            g2d.drawLine(minX, maxY, maxX, maxY);
            g2d.drawLine(minX, (int) dataArea.getHeight() + 20, maxX, (int) dataArea.getHeight() + 20);

            // vertical
            g2d.setColor(color2.toColor());
            g2d.drawLine(minX, minY, minX, maxY);
            g2d.drawLine(maxX, minY, maxX, maxY);
            g2d.drawLine((int) dataArea.getX() - 2, minY, (int) dataArea.getX() - 2, maxY);
        }
    }

    public List<Residue> getFilteredResiduesFiltered(Structure structure) {
        LinkedHashSet<Residue> filteredResidues = nmaController.getFilteredResiduesCorrMatrixByStructMap().get(structure);

        List<Residue> filteredResiduesFiltered = filteredResidues.stream().filter(r
                -> r.isBase20AminoAcid() && !r.isSolvent() && !r.isSolvent()
                && nmaController.getTempComputedForChainListByStruct(structure).contains(r.getChain().getIdentifier())
        ).collect(Collectors.toList());

        return filteredResiduesFiltered;
    }

    public void drawFilteredSelection(Graphics2D g2d, ResidueSequence sequence1, ResidueSequence sequence2) {
        // TODO Becareful here, Correlation dataset and matrix must be sync with active structure change. To check
        Structure structure = nmaController.getSelectedStructure();

        if (nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {

            List<Residue> filteredResiduesFiltered = getFilteredResiduesFiltered(structure);

            //List<Chain> testChainList = new ArrayList<>(structure.getChains(new HashSet(nmaController.getTempComputedForChainListByStruct(structure))));
            int startResidueSequence1 = sequence1.start;
            int endResidueSequence1 = sequence1.end;
            int startResidueSequence2 = sequence2.start;
            int endResidueSequence2 = sequence2.end;

            if ((startResidueSequence1 == -1 && endResidueSequence1 == -1) || (startResidueSequence2 == -1
                    && endResidueSequence2 == -1)) {
                return;
            }

            // Renders the precomputed matrix.
            double scaleX = dataArea.getWidth() / filteredResiduesFiltered.size();
            double scaleY = dataArea.getHeight() / filteredResiduesFiltered.size();

            int x1 = (int) ((dataArea.getMinX() + (startResidueSequence1 /* we need to strat on the left*/) * scaleX));
            int x2 = (int) ((dataArea.getMinX() + (endResidueSequence1 + 1) * scaleX));
            int y1 = (int) ((dataArea.getMaxY() - (startResidueSequence2 /* we need to move one down as we render from bottom up*/) * scaleY));
            int y2 = (int) ((dataArea.getMaxY() - (endResidueSequence2 + 1) * scaleY));

            int minX = Math.min(x1, x2);
            int minY = Math.min(y1, y2);
            int maxX = Math.max(x1, x2);
            int maxY = Math.max(y1, y2);

            // horizontal
            //g2d.setColor(color1.toColor());
            g2d.drawLine(minX, minY, maxX, minY);
            g2d.drawLine(minX, maxY, maxX, maxY);

            // vertical
            //g2d.setColor(color2.toColor());
            g2d.drawLine(minX, minY, minX, maxY);
            g2d.drawLine(maxX, minY, maxX, maxY);

            // Get the residues at the start and end of the sequences
            Residue bottomLeftResidue = filteredResiduesFiltered.get(startResidueSequence1);
            Residue upperRightResidue = filteredResiduesFiltered.get(endResidueSequence1);

            // Format the residue strings
            String bottomLeftResidueStr = bottomLeftResidue.getIdentifier() + " " + bottomLeftResidue.getSequenceNumber();
            String upperRightResidueStr = upperRightResidue.getIdentifier() + " " + upperRightResidue.getSequenceNumber();

            int xOffset = (int) ((maxX - minX) * 0.02);
            int yOffsetBottom = (int) ((maxY - minY) * 0.02);
            int yOffsetUpper = (int) ((maxY - minY) * 0.01);

            g2d.setColor(Color.black);
            g2d.setFont(new Font("Serif", Font.BOLD, 25));

            int bottomLeftX = minX + xOffset;
            int bottomLeftY = maxY - yOffsetBottom;
            int upperRightX = maxX - g2d.getFontMetrics().stringWidth(upperRightResidueStr) - xOffset;
            int upperRightY = minY + yOffsetUpper + g2d.getFontMetrics().getHeight();

            g2d.drawString(bottomLeftResidueStr, bottomLeftX, bottomLeftY);
            g2d.drawString(upperRightResidueStr, upperRightX, upperRightY);

        }
    }

    private int resolveFilteredResidueSequence(Residue residue) {
        Structure structure = residue.getStructure();
        LinkedHashSet<Residue> filteredResidues = nmaController.getFilteredResiduesCorrMatrixByStructMap().get(structure);

        List<Residue> residuesList = new ArrayList<>(filteredResidues);
        int index = residuesList.indexOf(residue);
        return index;
    }

    private Optional<Residue> mapFilteredResidueToResidue(int residueSeq) {
        Structure structure = nmaController.getSelectedStructure();
        LinkedHashSet<Residue> filteredResidues = nmaController.getFilteredResiduesCorrMatrixByStructMap().get(structure);
        List<Residue> residuesList = new ArrayList<>(filteredResidues);

        List<Chain> testChainList = new ArrayList<>(structure.getChains(new HashSet(nmaController.getTempComputedForChainListByStruct(structure))));
        Residue selRes = resolveUniqueResidue(structure, testChainList, residueSeq);

        // If selRes is not in the filtered list, return empty
        if (!residuesList.contains(selRes)) {
            return Optional.empty();
        } else {
            return Optional.of(selRes);
        }
    }

    private Set<ResidueSequence> getSequencesFiltered(Set<Residue> selection) {
        Structure structure = nmaController.getSelectedStructure();
        LinkedHashSet<Residue> filteredResidues = nmaController.getFilteredResiduesCorrMatrixByStructMap().get(structure);
        Set<ResidueSequence> sequences = new HashSet<>();
        if (filteredResidues != null) {
            List<Residue> residuesList = new ArrayList<>(filteredResidues);

            // Ordered selection residues list
            List<Residue> orderedSelection = new ArrayList<>(selection);

            Collections.sort(orderedSelection, (Residue o1, Residue o2)
                    -> Integer.compare(resolveResidueSequence(o1), resolveResidueSequence(o2))
            );

            // Filter residue onnly for computed chain?
            List<Residue> orderedSelectionFiltered = orderedSelection.stream().filter(r -> r.isBase20AminoAcid() && !r.isSolvent() && !r.isLigand()
                    && nmaController.getTempComputedForChainListByStruct(structure).contains(r.getChain().getIdentifier())
            )
                    .collect(Collectors.toList());

            Residue startRes = null, endRes = null;

            for (Residue selRes : orderedSelectionFiltered) {
                int selIndex = residuesList.indexOf(selRes);
                if (selIndex != -1) {
                    if (startRes == null) {
                        startRes = selRes;
                    } else {
                        int prevIndex = residuesList.indexOf(endRes);
                        if (selIndex - prevIndex > 1) {
                            // Gap detected, store the previous sequence and start a new one
                            int start = residuesList.indexOf(startRes);
                            int end = prevIndex;
                            sequences.add(new ResidueSequence(start, end));
                            startRes = selRes;
                        }
                    }
                    endRes = selRes;
                }
            }

            // Add the last sequence if there is any
            if (startRes != null && endRes != null) {
                int start = residuesList.indexOf(startRes);
                int end = residuesList.indexOf(endRes);
                sequences.add(new ResidueSequence(start, end));
            }
        }

        return sequences;
    }

    public int resolveResidueSequence(Residue residue) {
        Structure s = residue.getStructure();
        int offset = 0;
        List<String> tempCompForChain = nmaController.getTempComputedForChainListByStruct(s);
        if (tempCompForChain != null && tempCompForChain.size() > 1) {
            for (Chain otherChain : s.getChains()) {
                if (residue.getChain() != otherChain) {
                    offset += otherChain.getAminoAcidResidues().size();
                } else {
                    return offset + residue.getSequenceNumber() - residue.getChain().getAminoAcidResidues().get(0).getSequenceNumber() + 1;
                }
            }
        } else {
            return residue.getSequenceNumber() - residue.getChain().getAminoAcidResidues().get(0).getSequenceNumber() + 1;
        }
        throw new IllegalArgumentException("The chain was not found in the structure for given residue.");
    }

    public static Residue resolveResidue(List<Chain> compForChainList, int i) {

        List<Residue> res = new ArrayList<>();
        for (Chain chain : compForChainList) {
            for (Residue r : chain.getResidues()) {
                if (r.isAminoAcid() && r.isBase20AminoAcid() && !r.isSolvent()) {
                    res.add(r);
                }
            }
        }
        Residue r = res.get(i - 1);

        return r;
    }

    public static List<Residue> resolveUniqueResiduesFromChainList(Set<Structure> structList, int i) {
        List<Residue> residues = new ArrayList<>();

        for (Structure structure : structList) {
            String chIndex = null;
            Residue r = null;

            for (Map.Entry ent : nmaController.getSequenceIdComputedForChainMapByStruct(structure).entrySet()) {
                List<Integer> listInt = (List<Integer>) ent.getValue();
                if ((listInt.get(0) <= i) && (i <= listInt.get(1))) {
                    Chain ch = (Chain) ent.getKey();
                    chIndex = ch.getIdentifier();
                }
            }

            if (chIndex != null) {
                try {
                    List<Residue> resList = structure.getChain(chIndex).getAminoAcidResidues();
                    r = structure.findResidue(chIndex + ":" + String.valueOf(i + resList.get(0).getSequenceNumber() - 1));
                    residues.add(r);
                } catch (java.lang.NumberFormatException e) {
                    log.error("Finding unique Residue from Correlation chart failed", e);
                    continue;
                }
            }

        }

        if (residues.isEmpty()) {
            return null;
        }

        return residues;
    }

    public static Residue resolveUniqueResidue(Structure structure, List<Chain> compForChainList, int i) {
        String chIndex = null;
        Residue r = null;

        for (Map.Entry ent : nmaController.getSequenceIdComputedForChainMapByStruct(compForChainList.get(0).getStructure()).entrySet()) {
            List<Integer> listInt = (List<Integer>) ent.getValue();
            if ((listInt.get(0) <= i) && (i <= listInt.get(1))) {
                Chain ch = (Chain) ent.getKey();
                chIndex = ch.getIdentifier();
            }
        }

        final String finalChIndex = chIndex;
        boolean chainIndexInComputed = compForChainList.stream().anyMatch(c -> c.getIdentifier().equals(finalChIndex));

        final AtomicInteger atomici = new AtomicInteger(i);
        boolean chainType = compForChainList.stream().allMatch(c -> {
            List<Residue> resList = c.getAminoAcidResidues();
            if ((resList.get(0).getSequenceNumber() <= atomici.get() + resList.get(0).getSequenceNumber() - 1)
                    && (atomici.get() <= resList.get(resList.size() - 1).getSequenceNumber())
                    && resList.get(0).getChain().equals(c)) {
                return true;
            } else {
                return false;
            }
        });
        if (chIndex != null && chainType) {
            try {
                List<Residue> resList = structure.getChain(chIndex).getAminoAcidResidues();
                r = structure.findResidue(chIndex + ":" + String.valueOf(i + resList.get(0).getSequenceNumber() - 1));
            } catch (java.lang.NumberFormatException e) {
                log.error("Finding unique Residue from Correlation chart failed", e);
                return null;
            }
        } else if (chIndex != null && chainIndexInComputed) {
            try {
                r = structure.findResidueUniqueChain(String.valueOf(i));
            } catch (java.lang.NumberFormatException e) {
                log.error("Finding unique Residue from Correlation chart failed", e);
                return null;
            }
        } else {
            Set<Residue> resis = null;
            try {
                resis = structure.findResidues(String.valueOf(i));
            } catch (java.lang.NumberFormatException e) {
                log.error("Finding unique Residue from Correlation chart failed", e);
                return null;
            }
            if (resis.size() >= 1) {
                Optional<Residue> rOpt = resis.stream().filter(res -> res.getChain().getIdentifier().equals(compForChainList.get(0).getIdentifier())).findFirst();
                if (rOpt.isPresent()) {
                    r = rOpt.get();
                }
            }
        }
        return r;
    }

//==============================================================================
// DatasetEventListener
//==============================================================================
    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items, boolean removed) {
    }

    @Override
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
        precomputedBuffersByStruct.keySet().removeIf(k -> k.equals(nmaController.getSelectedStructure())); // this should be in the panel
        //nmaController.getDataset(NMADataType.CORRELATION).repaintJFreeChart();
        //OR 
        this.fireChangeEvent();
        // Warning: notifies all registered listeners that the plot has been modified, triggering a redraw.
    }

    @Override
    public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items) {
    }

    @Override
    public SimpleDataItemShape<? extends Shape> getDataItemShape(IDataItem_OLD item, Rectangle2D area) {
        try {
            // Check for null parameters
            if (item == null) {
                log.warn("getDataItemShape called with null item");
                return new RectangularCrossDataItemShape(null, area, java.awt.Color.GRAY, true);
            }

            if (area == null) {
                log.warn("getDataItemShape called with null area");
                area = new Rectangle2D.Double(0, 0, 1, 1); // Default small rectangle
            }

            // The plot's 'dataset' field is the only source of truth for rendering.
            // The complex and error-prone lookup logic has been removed.
            /*IMatrixDataset currentDataset = this.dataset;
            java.awt.Color finalColor = java.awt.Color.GRAY; // Default fallback color

            if (currentDataset != null) {
                try {
                    // The Z property contains the coloring information (the correlation value).
                    QuantitativeProperty_OLD zProperty = (QuantitativeProperty_OLD) currentDataset.getZProperty();
                    if (zProperty != null) {
                        // Get the color for the item based on its Z value within the scientific range of [-1, 1].
                        Color color = item.getColor(zProperty, new Range(-1d, 1d));
                        if (color != null) {
                            finalColor = color.toColor();
                        }
                    }
                } catch (Exception e) {
                    // This is where the 'Lookup table is null' error would have been caught.
                    // We log it for diagnostics but allow the rendering to continue with the default color.
                    log.warn("Error getting color from dataset for item. This may be the source of the 'grey chart' issue. Error: " + e.getMessage());
                }
            }
             */
            // Determine structure from the item if it's a CorrelationDataItem
            Structure itemStructure = null;
            if (item instanceof CorrelationDataItem) {
                CorrelationDataItem corrItem = (CorrelationDataItem) item;
                // Extract structure from the residue data
                itemStructure = corrItem.getRowResidue().getResidue().getStructure();
            }

            // Find appropriate dataset for this item
            IMatrixDataset correctDataset = null;

            // Try to get the correct dataset using item structure
            if (itemStructure != null) {
                // Check if current dataset matches item structure
                if (dataset != null) {
                    // Try to find the dataset in the existing map
                    for (Map.Entry<CorrelationDataset, NMAResult> entry
                            : nmaController.getDatasetCorrelationNMAResultMap().entrySet()) {
                        if (entry.getValue().getStructure().equals(itemStructure)) {
                            correctDataset = entry.getKey();
                            break;
                        }
                    }
                }

                // If not found, try to get from precomputed datasets
                if (correctDataset == null) {
                    Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(itemStructure);
                    if (nmaResult.isPresent()) {
                        correctDataset = nmaController.getPrecomputedCorrelationDatasetByStruct(
                                nmaResult.get().getNMAs(), itemStructure);
                    }
                }
            }

            // Use current dataset as fallback if we couldn't find a more specific one
            if (correctDataset == null) {
                correctDataset = dataset;
            }

            // Use the determined dataset to get the color
            java.awt.Color finalColor = java.awt.Color.GRAY; // Default fallback

            if (correctDataset != null) {
                try {
                    QuantitativeProperty_OLD zProperty = (QuantitativeProperty_OLD) correctDataset.getZProperty();
                    if (zProperty != null) {
                        Color color = item.getColor(zProperty, new Range(-1d, 1d));
                        finalColor = color.toColor();
                    }
                } catch (Exception e) {
                    log.warn("Error getting color from dataset: " + e.getMessage());
                    // Fall through to direct extraction fallback
                }
            }

            // Direct extraction fallback for CorrelationDataItems
            if (finalColor.equals(java.awt.Color.GRAY) && item instanceof CorrelationDataItem) {
                CorrelationDataItem corrItem = (CorrelationDataItem) item;
                float corrValue = corrItem.getCorrelation();

                if (corrValue > 0) {
                    int intensity = (int) (Math.min(1.0f, corrValue) * 255);
                    finalColor = new java.awt.Color(intensity, 0, 0);  // Red for positive
                } else {
                    int intensity = (int) (Math.min(1.0f, -corrValue) * 255);
                    finalColor = new java.awt.Color(0, 0, intensity);  // Blue for negative
                }
            }

            // Create and return the shape with final color
            return new RectangularCrossDataItemShape(item, area, finalColor, true);
        } catch (Exception e) {
            // Catch all other unexpected exceptions
            log.error("Unexpected error in getDataItemShape: " + e.getMessage(), e);
            return new RectangularCrossDataItemShape(item, area, java.awt.Color.RED, true);
        }
    }

    public NumberAxis getAxis() {
        return axis;
    }

    public Rectangle2D getDataArea() {
        if (dataArea == null) {
            return new Rectangle2D.Float();
        }
        return dataArea;
    }

    public double getBLOCK_WIDTH() {
        return BLOCK_WIDTH;
    }

    public double getBLOCK_HEIGHT() {
        return BLOCK_HEIGHT;
    }

    public Map<Structure, Image> getPrecomputedBuffersByStruct() {
        return precomputedBuffersByStruct;
    }

    public CorrelationRenderingManager getRenderingManager() {
        return renderingManager;
    }
}
