package cz.caver.nma.gui.correlation;

import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionColoringGroup;
import cz.caver.controller.selection.color.SelectionUniformColoringStrategy;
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
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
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
import javax.swing.SwingUtilities;
import net.tascalate.concurrent.Promise;
import org.apache.commons.collections4.iterators.IteratorIterable;
import org.apache.commons.collections4.iterators.ReverseListIterator;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.data.Range;
import org.jfree.ui.RectangleEdge;
import org.openide.util.Lookup;

public class CorrelationPlot extends MatrixPlot implements DatasetEventListener, NMAListener {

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
     * {@inheritDoc}
     */
    @Override
    protected void draw(Graphics2D g2d, Rectangle2D area) {
        // Standard size for offscreen buffer
        int size = 2048;
        Rectangle2D offscreenArea = new Rectangle2D.Float(0, 0, size, size);

        // Get current structure
        Structure structure = nmaController.getSelectedStructure();
        if (structure == null) {
            return;
        }

        // Get rendering state for this structure
        StructureRenderingState renderingState = renderingManager.getState(structure);

        // Determine if we need to start rendering for this structure
        boolean needRendering;
        // If we have a reset request, always render
        if (nmaController.getIsCorrelationResetMapByStruct().get(structure) != null
                && nmaController.getIsCorrelationResetMapByStruct().get(structure)) {
            needRendering = true;
        } // Otherwise check detailed conditions
        else {
            // Check the explicit rendering status - not just buffer existence
            boolean hasCompletedRendering = renderingState.getStatus() == StructureRenderingState.RenderingStatus.COMPLETED;

            // Only render if:
            // 1. We're not already rendering AND
            // 2. We don't have a completed rendering status with a valid buffer
            needRendering = (!renderingManager.isRendering(structure)
                    && !(hasCompletedRendering && renderingState.getBuffer() != null));

            if (!needRendering && renderingState.getBuffer() != null) {
                LOG.info("Using existing buffer for structure: " + structure.getName()
                        + " (status: " + renderingState.getStatus() + ")");
            }
        }

        if (needRendering) {
            // Create or get buffer for this structure
            GraphicsConfiguration gc = g2d.getDeviceConfiguration();
            size = renderingManager.determineOptimalBufferSize(structure);
            Image buffer = renderingManager.prepareBuffer(structure, gc, size);

            Graphics2D offscreen = (Graphics2D) buffer.getGraphics();

            // Clear the buffer
            offscreen.setComposite(AlphaComposite.Clear);
            offscreen.fillRect(0, 0, buffer.getWidth(null), buffer.getHeight(null));
            offscreen.setComposite(AlphaComposite.SrcOver);

            // Start async rendering task for this structure
            Promise<Void> renderTask = nmaController.renderCorrelationChart(dataset, buffer, offscreen, offscreenArea)
                    .whenComplete((r, t) -> {
                        SwingUtilities.invokeLater(() -> {
                            boolean success = t == null;
                            renderingManager.completeRendering(structure, success);

                            if (success) {
                                nmaController.getIsCorrelationResetMapByStruct().put(structure, false);

                                // Only trigger repaint if this structure is STILL selected
                                Structure currentStructure = nmaController.getSelectedStructure();
                                if (structure.equals(currentStructure)) {
                                    nmaController.getDataset(NMADataType.CORRELATION).repaintJFreeChart();
                                } else {
                                    LOG.info("Skipping repaint for " + structure.getName()
                                            + " as it's no longer the active structure");
                                }
                            }
                        });
                    });

            // Register task with rendering manager
            renderingManager.startRendering(structure, dataset, renderTask);
        }

        // Check if we have a buffer to display
        Image stateBuffer = renderingState.getBuffer();
        if (stateBuffer != null
                && (renderingState.hasCompletedBuffer() || renderingState.isRendering())) {

            // Draw the buffer and legend
            int LEGEND_TOP_PADDING = (int) (area.getHeight() - LEGEND_HEIGHT) / 2;

            // Renders the legend
            Rectangle2D legend = new Rectangle2D.Double(area.getWidth() - LEGEND_WIDHT, LEGEND_TOP_PADDING,
                    LEGEND_WIDHT, LEGEND_HEIGHT);
            QuantitativeProperty_OLD datasetZProperty = (QuantitativeProperty_OLD) dataset.getZProperty();
            datasetZProperty.drawLegend(g2d, RectangleEdge.LEFT, legend, new Range(-1d, 1d));

            // Update the area excluding the legend
            dataArea = new Rectangle2D.Double(area.getX() + insets + axis_offset, area.getY() + insets,
                    area.getWidth() - LEGEND_WIDHT - 2 * insets - axis_offset,
                    area.getHeight() - 2 * insets - axis_offset);

            // Render the precomputed matrix
            double scaleX = dataArea.getWidth() / stateBuffer.getWidth(null);
            double scaleY = dataArea.getHeight() / stateBuffer.getHeight(null);
            AffineTransform transform = AffineTransform.getTranslateInstance(dataArea.getX(), dataArea.getY());
            transform.scale(scaleX, scaleY);
            g2d.drawImage(stateBuffer, transform, null);

            ColoringStrategy uniform = scc.getColoringStrategy(
                    SelectionColorController.getDefault().UNIFORM_COLORING_TYPE,
                    SelectionUniformColoringStrategy.NAME);

            if (structure != null) {
                List<Residue> testResidueList = new ArrayList<>();
                List<String> chainLetters = nmaController.getTempComputedForChainListByStruct(structure);
                if (chainLetters == null) {
                    chainLetters = Collections.emptyList();
                }
                for (String cLetter : chainLetters) {
                    testResidueList.addAll(structure.getChain(cLetter).getResidues().stream()
                            .filter(r -> r.isBase20AminoAcid() && !r.isSolvent()).collect(Collectors.toList()));
                }
                double spaceX = 0;
                double spaceY = 0;
                if (!testResidueList.isEmpty()) {
                    spaceX = dataArea.getWidth() / testResidueList.size();
                    spaceY = dataArea.getHeight() / testResidueList.size();
                }

                g2d.setStroke(new BasicStroke(4f));

                for (GlobalSelection selection1 : sc.getActiveSelections()) {
                    if (selection1.isEmpty()) {
                        continue;
                    }
                    ColorProfile profile1 = scc.getColorProfile(SelectionColoringGroup.ATOMS_AND_BONDS, selection1);
                    Color color1 = uniform.getColor(selection1.getId(), profile1);
                    for (GlobalSelection selection2 : sc.getActiveSelections()) {
                        // finds continuous intervals
                        if (selection2.isEmpty()) {
                            continue;
                        }
                        ColorProfile profile2 = scc.getColorProfile(SelectionColoringGroup.ATOMS_AND_BONDS, selection2);
                        Color color2 = uniform.getColor(selection2.getId(), profile2);

                        Set<ResidueSequence> sequences1 = new HashSet<>();
                        Set<ResidueSequence> sequences2 = new HashSet<>();

                        if (!nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {
                            sequences1 = getSequences(selection1.getResidues());
                            sequences2 = getSequences(selection2.getResidues());
                        } else if (nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {
                            sequences1 = getSequencesFiltered(selection1.getResidues());
                            sequences2 = getSequencesFiltered(selection2.getResidues());
                        }

                        // one selection with just one sequence
                        if (sc.getActiveSelectionCount() == 1 && sequences1.size() == 1) {
                            for (ResidueSequence sequence : sequences1) {
                                if (!nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {
                                    drawSelection(g2d, sequence, sequence, color1, color2, spaceX, spaceY);
                                } else {
                                    drawFilteredSelection(g2d, sequence, sequence);
                                }
                            }

                        } else if ((sc.getActiveSelectionCount() == 1 && sequences1.size() > 1) || (sc.getActiveSelectionCount() > 1 && sequences1 != sequences2)) {
                            // one selection with multiple sequences OR multiple selections  
                            for (ResidueSequence sequence1 : sequences1) {
                                for (ResidueSequence sequence2 : sequences2) {
                                    if (!sequence1.equals(sequence2)) {
                                        if (!nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {
                                            drawSelection(g2d, sequence1, sequence2, color1, color2, spaceX, spaceY);
                                        } else {
                                            drawFilteredSelection(g2d, sequence1, sequence2);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {
                    List<Residue> filteredResiduesFiltered = getFilteredResiduesFiltered(structure);
                    double scaleXFiltered = dataArea.getWidth() / filteredResiduesFiltered.size();
                    double scaleYFiltered = dataArea.getHeight() / filteredResiduesFiltered.size();
                    g2d.setFont(new Font("Serif", Font.CENTER_BASELINE, 18));
                    int xOffsetAxis = (int) ((dataArea.getMaxX() - dataArea.getMinX()) * 0.03);
                    int yOffsetAxis = (int) ((dataArea.getMaxY() - dataArea.getMinY()) * 0.03);

                    AffineTransform orig = g2d.getTransform();

                    if (!isWindowWidthInitialized || !isWindowHeightInitialized) {
                        Rectangle2D bounds = g2d.getClipBounds();
                        if (bounds != null) {
                            if (!isWindowWidthInitialized) {
                                originalWindowWidth = (int) bounds.getWidth();
                                isWindowWidthInitialized = true;
                            }
                            if (!isWindowHeightInitialized) {
                                originalWindowHeight = (int) bounds.getHeight();
                                isWindowHeightInitialized = true;
                            }
                        }
                    }

                    // Calculate the new font size based on scaling
                    double fontScalingFactor = Math.min(dataArea.getWidth() / originalWindowWidth, dataArea.getHeight() / originalWindowHeight);
                    int minimumReadableFontSize = 8;
                    int newFontSize = Math.max((int) (originalFontSize * fontScalingFactor), minimumReadableFontSize);

                    // Adjust font size
                    Font originalFont = g2d.getFont();
                    Font scaledFont = new Font("Serif", Font.CENTER_BASELINE, newFontSize);
                    g2d.setFont(scaledFont);
                    FontMetrics fontMetrics = g2d.getFontMetrics(scaledFont);

                    // Determine if we can display all labels based on the available space and font size
                    boolean canDisplayAllXLabels = filteredResiduesFiltered.size() * fontMetrics.stringWidth("00000") <= dataArea.getWidth();
                    boolean canDisplayAllYLabels = filteredResiduesFiltered.size() * fontMetrics.getHeight() <= dataArea.getHeight();

                    double skippingFactorX = canDisplayAllXLabels ? 1.0 : Math.floor(filteredResiduesFiltered.size() / (dataArea.getWidth() / minDistanceBetweenLabelsX));
                    double skippingFactorY = canDisplayAllYLabels ? 1.0 : Math.floor(filteredResiduesFiltered.size() / (dataArea.getHeight() / minDistanceBetweenLabelsY));

                    double heightRatioAdjustment = (originalWindowHeight / (double) originalWindowWidth) * (dataArea.getWidth() / dataArea.getHeight());

                    int resCpt = 0;
                    for (Residue resi : filteredResiduesFiltered) {
                        String stringResidue = resi.getSequenceNumber() + "";
                        int stringWidth = fontMetrics.stringWidth(stringResidue);
                        int stringHeight = fontMetrics.getHeight();

                        // Draw labels on the x-axis
                        if (resCpt % skippingFactorX == 0) {
                            int xPos = (int) (dataArea.getMinX() + resCpt * scaleXFiltered);
                            int yPos = (int) dataArea.getMaxY() + yOffsetAxis;
                            g2d.translate(xPos, yPos);
                            g2d.rotate(Math.toRadians(-45));
                            g2d.drawString(stringResidue, -stringWidth / 2, stringHeight / 2);
                            g2d.setTransform(orig);
                        }

                        // Draw labels on the y-axis
                        if (resCpt % (skippingFactorY /**
                                 * heightRatioAdjustment
                                 */
                                ) == 0) {
                            int yPos = (int) (dataArea.getMaxY() - resCpt * scaleYFiltered);
                            // Set the position for the label accounting for the rotation and ensuring it doesn't overlap with the plot
                            int xPos = (int) (dataArea.getMinX() - stringWidth * Math.sqrt(2) / 2) - yOffsetAxis;
                            g2d.translate(xPos, yPos);
                            g2d.rotate(Math.toRadians(-45));
                            g2d.drawString(stringResidue, 0, stringHeight / 2);
                            g2d.setTransform(orig);
                        }
                        resCpt++;
                    }
                    g2d.setFont(originalFont);
                }

            }

            // Renders the axes.
            if (structure != null && !nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {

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
                    // You might want to log a warning or draw some default content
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
                    //axis.setLabel("Chain " + ch.getIdentifier());
                    axis.setLabel("");

                    Rectangle2D newRectangleChainVert;

                    if (chCptVert == 0) {
                        g2d.translate(dataArea.getX() - /*insets /*/ 2, -dataArea.getHeight() - insets * 2);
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
                    axis.setRange(1, chainListResidues.size() + 1 /* since the are includes both strat and end, we need to pretend there is an extra residue*/);
                }
            } else if (renderingState.isRendering()) {
                // Draw a "rendering in progress" message
                g2d.setColor(Color.WHITE.toColor());
                g2d.fillRect((int) area.getX(), (int) area.getY(),
                        (int) area.getWidth(), (int) area.getHeight());

                g2d.setColor(Color.DARK_GRAY);
                g2d.setFont(new Font("Arial", Font.BOLD, 14));
                String message = "Rendering correlation matrix for " + structure.getName() + "...";
                int msgWidth = g2d.getFontMetrics().stringWidth(message);
                g2d.drawString(message,
                        (int) (area.getX() + (area.getWidth() - msgWidth) / 2),
                        (int) (area.getY() + area.getHeight() / 2));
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

            // Get the correct dataset for this item
            IMatrixDataset correctDataset = null;

            // If the current dataset is valid and not contaminated, use it
            if (dataset != null) {
                // For correlation items, verify dataset matches the item's structure
                if (item instanceof CorrelationDataItem) {
                    CorrelationDataItem corrItem = (CorrelationDataItem) item;
                    Structure itemStructure = corrItem.getRowResidue().getResidue().getStructure();
                    Structure currentStructure = nmaController.getSelectedStructure();

                    // If structures match, we can use the current dataset
                    if (currentStructure != null && currentStructure.equals(itemStructure)) {
                        correctDataset = dataset;
                    } else {
                        // Structures don't match - we need the proper dataset for this item
                        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(itemStructure);
                        if (nmaResult.isPresent()) {
                            correctDataset = nmaController.getPrecomputedCorrelationDatasetByStruct(
                                    nmaResult.get().getNMAs(), itemStructure);
                        }
                    }
                } else {
                    // Not a correlation item, use current dataset
                    correctDataset = dataset;
                }
            }

            // Now use the correct dataset to get the color, or fall back to a default
            java.awt.Color finalColor;
            if (correctDataset != null) {
                try {
                    QuantitativeProperty_OLD zProperty = (QuantitativeProperty_OLD) correctDataset.getZProperty();
                    Color color = item.getColor(zProperty, new Range(-1d, 1d));
                    finalColor = color.toColor();
                } catch (Exception e) {
                    log.warn("Error getting color with correct dataset: " + e.getMessage());
                    finalColor = java.awt.Color.GRAY;
                }
            } else if (item instanceof CorrelationDataItem) {
                // Direct color calculation based on correlation value
                CorrelationDataItem corrItem = (CorrelationDataItem) item;
                float corrValue = corrItem.getCorrelation();

                if (corrValue > 0) {
                    int intensity = Math.min(255, (int) (255 * corrValue));
                    finalColor = new java.awt.Color(intensity, 0, 0);
                } else {
                    int intensity = Math.min(255, (int) (255 * Math.abs(corrValue)));
                    finalColor = new java.awt.Color(0, 0, intensity);
                }
            } else {
                finalColor = java.awt.Color.GRAY;
            }

            // Create and return the shape with the determined color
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
