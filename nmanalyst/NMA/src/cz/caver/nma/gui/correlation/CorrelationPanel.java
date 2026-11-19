package cz.caver.nma.gui.correlation;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionChangeListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.model.NMAResult;
import cz.caver.visualization.matrix.MatrixPanel;
import cz.caver.visualization.properties.gui.PropertyFilterPanel;
import cz.caver.visualization.shapes.selection.AbstractSelectionShape;
import cz.caver.visualization.shapes.selection.RectangularSelectionShape;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.BorderLayout;
import java.awt.Shape;
import cz.caver.nma.gui.SelectionGesture;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.jfree.chart.ChartRenderingInfo;
import org.jfree.chart.plot.Plot;

public class CorrelationPanel extends MatrixPanel<CorrelationDataset, NMAController>
        implements SelectionListener, SelectionActivityListener, SelectionChangeListener,
        IStructureActivityListener, RenderingProgressManager.RenderingProgressListener {

    SelectionController selectionController = SelectionController.getDefault();
    StructureController structureController = StructureController.getDefault();
    NMAController nmaController = NMAController.getDefault();
    GlobalSelection globalSelection;

    private static final Logger LOG = Logger.getLogger(CorrelationPanel.class.getName());
    private boolean debugMode = true; // Enable debug mode for investigation
    private int dragCounter = 0; // Track drag events
    private Timer selectionUpdateTimer;
    private volatile AbstractSelectionShape<? extends Shape> pendingSelectionShape;

    private JLabel statusLabel;

    /** Whether Control is held, read from the keyboard: on macOS a Control click arrives as a right click. */
    private static volatile boolean controlHeld;

    static {
        java.awt.Toolkit.getDefaultToolkit().addAWTEventListener(e -> {
            java.awt.event.KeyEvent k = (java.awt.event.KeyEvent) e;
            controlHeld = k.isControlDown() || (k.getKeyCode() == java.awt.event.KeyEvent.VK_CONTROL
                    && k.getID() == java.awt.event.KeyEvent.KEY_PRESSED);
        }, java.awt.AWTEvent.KEY_EVENT_MASK);
    }

    public CorrelationPanel() {
        super(NMADataType.CORRELATION, NMAController.class);

        if (selectionController != null) {
            selectionController.addSelectionListener(this);
            selectionController.addSelectionActivityListener(this);
            selectionController.addSelectionChangeListener(this);
        }
        if (structureController != null) {
            structureController.addStructureActivityListener(this);
        }

        // Add status label
        statusLabel = new JLabel(" ");
        statusLabel.setHorizontalAlignment(SwingConstants.LEFT);
        this.add(statusLabel, BorderLayout.SOUTH);

        // Register as progress listener
        CorrelationPlot plot = getPlotFromPanel();
        if (plot != null) {
            plot.getRenderingManager().getProgressManager().addProgressListener(this);
        }

        selectionUpdateTimer = new Timer(30, e -> {  // 30ms = ~33 FPS
            if (pendingSelectionShape != null && getChart() != null
                    && getChart().getPlot() instanceof CorrelationPlot && plot != null) {
                plot.setSelectionShape(pendingSelectionShape);  // Use regular method that triggers repaint
                pendingSelectionShape = null;
            }
        });
        selectionUpdateTimer.setRepeats(false);
    }

    /**
     * Updates the status label with progress information
     */
    public void updateStatusMessage(String message) {
        if (statusLabel != null) {
            if (!SwingUtilities.isEventDispatchThread()) {
                SwingUtilities.invokeLater(() -> statusLabel.setText(message));
            } else {
                statusLabel.setText(message);
            }
        }
    }

    /**
     * Handles rendering progress updates
     */
    @Override
    public void onRenderingProgressUpdate(Structure structure, int percentage, String message) {
        Structure currentStructure = nmaController.getSelectedStructure();
        if (currentStructure != null && currentStructure.equals(structure)) {
            updateStatusMessage(message);
        }
    }

    // Make sure to implement cleanup in panel disposal
    @Override
    public void removeNotify() {
        super.removeNotify();

        // Unregister from progress listeners
        CorrelationPlot plot = getPlotFromPanel();
        if (plot != null) {
            plot.getRenderingManager().getProgressManager().removeProgressListener(this);
        }
    }

    public void createSelection() {
        Structure structure = nmaController.getSelectedStructure();
        if (structure == null) {
            LOG.warning("Cannot create selection - no structure selected");
            return;
        }

        // Always check for existing correlation selection first
        for (GlobalSelection existing : selectionController.getSelections()) {
            if (existing.getName().startsWith("Correlations#")) {
                globalSelection = existing;

                // Ensure it has a structure selection for current structure
                if (!globalSelection.getStructureSelections().containsKey(structure)) {
                    StructureSelection structSelection = new StructureSelection(structure, globalSelection);
                    globalSelection.addStructureSelection(structure, structSelection);
                    selectionController.addStructureSelection(structure, globalSelection.getId(), structSelection);
                }

                // Make sure it's active
                if (!selectionController.getActiveSelections().contains(existing)) {
                    selectionController.activateSelection(existing);
                }

                LOG.info("Reusing existing correlation selection: " + existing.getName());
                return;
            }
        }

        // Create new selection
        int selectionId = selectionController.generateSelectionId();
        String selectionName = "Correlations#" + selectionId;
        globalSelection = new GlobalSelection(selectionId, selectionName);

        // The GlobalSelection constructor already adds structure selections,
        // but we need to ensure it's for our specific structure
        if (!globalSelection.getStructureSelections().containsKey(structure)) {
            StructureSelection structSelection = new StructureSelection(structure, globalSelection);
            globalSelection.addStructureSelection(structure, structSelection);
            selectionController.addStructureSelection(structure, selectionId, structSelection);
        }

        // Register and activate
        selectionController.addSelection(globalSelection.getName(), globalSelection);
        selectionController.activateSelection(globalSelection);

        LOG.info("Created and activated new correlation selection: " + selectionName);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected PropertyFilterPanel generateFilterPanel() {
        Structure structure = nmaController.getSelectedStructure();
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (nmaResult.isPresent()) {
            CorrelationDataset corrDataset = nmaController.getPrecomputedCorrelationDatasetByStruct(nmaResult.get().getNMAs(), 
                    structure,
                    nmaController.getComputedChainsForStructure(structure)
                    );
            if (corrDataset != null) {
                return new PropertyFilterPanel(corrDataset);
            }
        }
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Plot generatePlot(CorrelationDataset dataset) {
        return new CorrelationPlot(dataset);
    }

    @Override
    public void mouseDragged(MouseEvent event) {
        dragCounter++;

        if (SelectionGesture.isMac() && (controlHeld || event.isControlDown())) {
            return;
        }
        boolean isSelectionMode = (event.getModifiers() & SelectionGesture.selectionMask()) != 0;

        if (!isSelectionMode) {
            super.mouseDragged(event);
            return;
        }

        if (this.selectionStartPoint == null) {
            LOG.warning("Selection start point is null during drag!");
            return;
        }

        this.selectionEndPoint = event.getPoint();

        if (debugMode && dragCounter % 5 == 0) {
            LOG.info("=== SELECTION DRAG #" + dragCounter + " ===");
            LOG.info("From: " + selectionStartPoint + " To: " + selectionEndPoint);
        }

        // Check if we're in filtered mode
        Structure structure = nmaController.getSelectedStructure();
        boolean isFiltered = nmaController.getIsCorrelationMatrixFilteredMapByStruct()
                .getOrDefault(structure, false);

        if (isFiltered) {
            // In filtered mode, clear any existing selection shape
            if (getChart() != null && getChart().getPlot() instanceof CorrelationPlot) {
                CorrelationPlot plot = (CorrelationPlot) getChart().getPlot();
                plot.setSelectionShapeQuietly(null); // Ensure no selection shape is shown
            }
        } else {
            // Only show selection shape preview in non-filtered mode
            if (getChart() != null && getChart().getPlot() instanceof CorrelationPlot) {
                AbstractSelectionShape<? extends Shape> selectionShape
                        = generateSelectionShape(this.selectionStartPoint, this.selectionEndPoint);

                if (selectionShape != null) {
                    CorrelationPlot plot = (CorrelationPlot) getChart().getPlot();
                    plot.setSelectionShapeQuietly(selectionShape);
                }
            }
        }

        // REAL-TIME SELECTION UPDATE - process selection immediately
        processSelectionInRealTime(event);
    }

    @Override
    public void mouseReleased(MouseEvent event) {
        if (debugMode) {
            LOG.info("=== MOUSE RELEASED DEBUG ===");
            LOG.info("Position: " + event.getPoint());
            LOG.info("Button: " + event.getButton());
            LOG.info("Selection start: " + selectionStartPoint);
            LOG.info("Selection end: " + selectionEndPoint);
        }

        // Check if we were in selection mode
        boolean wasSelecting = (this.selectionStartPoint != null);

        if (wasSelecting) {
            LOG.info("*** FINALIZING SELECTION ***");

            // Clear selection visualization (only needed in non-filtered mode)
            Structure structure = nmaController.getSelectedStructure();
            boolean isFiltered = nmaController.getIsCorrelationMatrixFilteredMapByStruct()
                    .getOrDefault(structure, false);

            if (!isFiltered && getChart() != null && getChart().getPlot() instanceof CorrelationPlot) {
                CorrelationPlot plot = (CorrelationPlot) getChart().getPlot();
                plot.setSelectionShapeQuietly(null);
            }

            // A click without motion selects its cell's two residues, inside the data area only
            if (dragCounter == 0 && getChart() != null && getChart().getPlot() instanceof CorrelationPlot
                    && ((CorrelationPlot) getChart().getPlot()).getDataArea().contains(event.getPoint())) {
                this.selectionEndPoint = event.getPoint();
                processSelectionInRealTime(event);
            }

            // If the selection is empty after release, remove it
            if (globalSelection != null && globalSelection.isEmpty()) {
                selectionController.removeSelection(globalSelection);
                globalSelection = null;
            }

            // Clear selection points
            this.selectionStartPoint = null;
            this.selectionEndPoint = null;

            // Reset drag counter
            dragCounter = 0;

            // Final redraw to show the completed selection
            fireChartChangeEvent();

            LOG.info("Selection finalized and cleared");
        } else if (!(SelectionGesture.isMac() && (controlHeld || event.isControlDown()))) {
            // Not selecting, let parent handle it
            super.mouseReleased(event);
        }
    }

    private void processSelectionInRealTime(MouseEvent event) {
        if (getChart() == null || !(getChart().getPlot() instanceof CorrelationPlot)) {
            return;
        }

        CorrelationPlot plot = (CorrelationPlot) getChart().getPlot();
        CorrelationDataset dataset = (CorrelationDataset) plot.getDataset();
        Structure structure = nmaController.getSelectedStructure();

        if (dataset == null || dataset.isEmpty() || structure == null || globalSelection == null) {
            return;
        }

        // Check if we're in filtered mode
        boolean isFiltered = nmaController.getIsCorrelationMatrixFilteredMapByStruct()
                .getOrDefault(structure, false);

        // Get chart rendering info
        ChartRenderingInfo info = getChartRenderingInfo();
        if (info == null || info.getPlotInfo() == null) {
            return;
        }

        Rectangle2D plotArea = info.getPlotInfo().getDataArea();
        Rectangle2D dataArea = plot.getDataArea();
        if (dataArea == null) {
            dataArea = plotArea;
        }

        // Get the appropriate residue list based on mode
        List<Residue> residues;
        if (isFiltered) {
            // In filtered mode, use the filtered residue list
            residues = plot.getFilteredResiduesFiltered(structure);
        } else {
            // In normal mode, use all residues
            List<Residue> allResidues = plot.getAllResidues();
            if (allResidues == null || allResidues.isEmpty()) {
                return;
            }
            residues = allResidues.stream()
                    .filter(r -> r.getStructure().equals(structure))
                    .collect(Collectors.toList());
        }

        if (residues.isEmpty()) {
            return;
        }

        // Convert mouse coordinates to data coordinates
        double mouseX1 = selectionStartPoint.getX();
        double mouseY1 = selectionStartPoint.getY();
        double mouseX2 = selectionEndPoint.getX();
        double mouseY2 = selectionEndPoint.getY();

        // Calculate residue indices from mouse positions
        int numResidues = residues.size();
        double spaceX = dataArea.getWidth() / numResidues;
        double spaceY = dataArea.getHeight() / numResidues;

        // Convert mouse X to residue index
        int xIndex1 = (int) ((mouseX1 - dataArea.getX()) / spaceX);
        int xIndex2 = (int) ((mouseX2 - dataArea.getX()) / spaceX);

        // Convert mouse Y to residue index (bottom to top in matrix)
        int yIndex1 = (int) ((dataArea.getMaxY() - mouseY1) / spaceY);
        int yIndex2 = (int) ((dataArea.getMaxY() - mouseY2) / spaceY);

        // Clamp indices to valid range
        xIndex1 = Math.max(0, Math.min(numResidues - 1, xIndex1));
        xIndex2 = Math.max(0, Math.min(numResidues - 1, xIndex2));
        yIndex1 = Math.max(0, Math.min(numResidues - 1, yIndex1));
        yIndex2 = Math.max(0, Math.min(numResidues - 1, yIndex2));

        // Get min/max for the rectangular selection
        int minXIndex = Math.min(xIndex1, xIndex2);
        int maxXIndex = Math.max(xIndex1, xIndex2);
        int minYIndex = Math.min(yIndex1, yIndex2);
        int maxYIndex = Math.max(yIndex1, yIndex2);

        // Collect selected residues
        Set<Residue> selectedResidues = new HashSet<>();

        // Add residues from X-axis range
        for (int i = minXIndex; i <= maxXIndex; i++) {
            if (i < residues.size()) {
                selectedResidues.add(residues.get(i));
            }
        }

        // Add residues from Y-axis range
        for (int i = minYIndex; i <= maxYIndex; i++) {
            if (i < residues.size()) {
                selectedResidues.add(residues.get(i));
            }
        }

        // Update the global selection in real-time
        if (globalSelection != null) {
            // Clear and re-select to ensure clean state
            globalSelection.clear();

            if (!selectedResidues.isEmpty()) {
                globalSelection.select(selectedResidues);
            }

            // Fire selection change event for real-time update
            selectionController.fireSelectionChanged(globalSelection);

            // Update dataset selections WITHOUT crosshatch pattern
            if (!isFiltered) {
                // Only update dataset items in non-filtered mode
                // In filtered mode, we don't need to update individual correlation items
                dataset.disableBroadcast();

                for (CorrelationDataItem item : dataset.getDataItems()) {
                    if (!item.getRowResidue().getResidue().getStructure().equals(structure)
                            || !item.getColumnResidue().getResidue().getStructure().equals(structure)) {
                        continue;
                    }

                    int itemXIndex = residues.indexOf(item.getColumnResidue().getResidue());
                    int itemYIndex = residues.indexOf(item.getRowResidue().getResidue());

                    boolean inSelectionX = (itemXIndex >= minXIndex && itemXIndex <= maxXIndex);
                    boolean inSelectionY = (itemYIndex >= minYIndex && itemYIndex <= maxYIndex);

                    item.setSelection(inSelectionX && inSelectionY);
                }

                dataset.restoreBroadcast();
                dataset.fireDatasetItemsSelectionModifiedEvent(dataset.getDataItems());
            }
        }
    }

    @Override
    public void mousePressed(MouseEvent event) {
        if (debugMode) {
            LOG.info("=== MOUSE PRESSED DEBUG ===");
            LOG.info("Mouse button: " + event.getButton());
            LOG.info("Modifiers: " + event.getModifiers());
            LOG.info("Ctrl pressed: " + ((event.getModifiers() & InputEvent.CTRL_MASK) != 0));
            LOG.info("Position: " + event.getPoint());
        }

        // macOS: Control does not select; a Control click (a right click there) opens the chart's own menu, as in the
        // fluctuation chart
        if (SelectionGesture.isMac() && (controlHeld || event.isControlDown())) {
            if (event.isPopupTrigger()) {
                super.mousePressed(event);
            }
            return;
        }
        boolean isSelectionMode = (event.getModifiers() & SelectionGesture.selectionMask()) != 0;

        if (!isSelectionMode) {
            super.mousePressed(event);
            return;
        }

        LOG.info("*** SELECTION MODE ACTIVATED ***");

        // Reset any existing selection state
        this.selectionStartPoint = event.getPoint();
        this.selectionEndPoint = null;
        this.globalSelection = null;
        dragCounter = 0;

        LOG.info("Selection start point set: " + selectionStartPoint);

        // Check for active selections first
        List<GlobalSelection> activeSelections = selectionController.getActiveSelections();

        if (!activeSelections.isEmpty()) {
            // Use the first active selection for addition
            globalSelection = activeSelections.get(0);
            LOG.info("Using existing active selection for addition: " + globalSelection.getName());
        } else {
            // No active selections - create a brand new one
            createNewCorrelationSelection();
            LOG.info("Created brand new selection: " + (globalSelection != null
                    ? globalSelection.getName() : "null"));
        }

        // Check if we're in filtered mode
        Structure structure = nmaController.getSelectedStructure();
        boolean isFiltered = nmaController.getIsCorrelationMatrixFilteredMapByStruct()
                .getOrDefault(structure, false);

        // Only initialize selection shape in non-filtered mode
        if (!isFiltered && getChart() != null && getChart().getPlot() instanceof CorrelationPlot) {
            CorrelationPlot plot = (CorrelationPlot) getChart().getPlot();
            AbstractSelectionShape<? extends Shape> selectionShape
                    = generateSelectionShape(this.selectionStartPoint, this.selectionStartPoint);

            LOG.info("Creating selection shape: " + selectionStartPoint.getX() + ","
                    + selectionStartPoint.getY() + " size:1.0x1.0");

            if (selectionShape != null) {
                plot.setSelectionShapeQuietly(selectionShape);
            }
        }
    }

    private void createNewCorrelationSelection() {
        Structure structure = nmaController.getSelectedStructure();
        if (structure == null) {
            LOG.warning("Cannot create selection - no structure selected");
            return;
        }

        // Always create a new selection with a unique ID
        int selectionId = selectionController.generateSelectionId();
        String selectionName = "Correlations#" + selectionId;
        globalSelection = new GlobalSelection(selectionId, selectionName);

        // Ensure it has a structure selection for current structure
        if (!globalSelection.getStructureSelections().containsKey(structure)) {
            StructureSelection structSelection = new StructureSelection(structure, globalSelection);
            globalSelection.addStructureSelection(structure, structSelection);
            selectionController.addStructureSelection(structure, selectionId, structSelection);
        }

        // Register and activate
        selectionController.addSelection(globalSelection.getName(), globalSelection);
        selectionController.activateSelection(globalSelection);

        LOG.info("Created and activated new correlation selection: " + selectionName);
    }

    @Override
    public void mouseClicked(MouseEvent event) {
        repaint();
    }

    /**
     * {@inheritDoc}
     * <p>
     * Returns the line if the selection started in tunnel profile area
     * rectangle otherwise.
     */
    @Override
    public AbstractSelectionShape generateSelectionShape(Point2D selectionStartPoint, Point2D selectionEndPoint) {
        if (selectionStartPoint == null || selectionEndPoint == null) {
            return null;
        }

        // Create a proper rectangle from the two points
        double x1 = selectionStartPoint.getX();
        double y1 = selectionStartPoint.getY();
        double x2 = selectionEndPoint.getX();
        double y2 = selectionEndPoint.getY();

        // Calculate the rectangle bounds
        double x = Math.min(x1, x2);
        double y = Math.min(y1, y2);
        double width = Math.abs(x2 - x1);
        double height = Math.abs(y2 - y1);

        // Make sure we have at least some size
        if (width < 1) {
            width = 1;
        }
        if (height < 1) {
            height = 1;
        }

        LOG.info("Creating selection shape: " + x + "," + y + " size:" + width + "x" + height);

        return new RectangularSelectionShape(selectionStartPoint, selectionEndPoint);
    }

//==============================================================================
// SelectionListener
//==============================================================================
    @Override
    public void selectionAdded(GlobalSelection selection) {
        this.fireChartChangeEvent();
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        this.fireChartChangeEvent();
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
        this.fireChartChangeEvent();
    }
//==============================================================================
// SelectionActivityListener
//==============================================================================

    @Override
    public void activeSelectionsAdded(Collection<GlobalSelection> selections) {
        this.fireChartChangeEvent();
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
        this.fireChartChangeEvent();
    }

//==============================================================================
// SelectionChangeListener
//==============================================================================
    @Override
    public void selectionChanged(GlobalSelection selection) {
        // Immediately trigger a repaint for real-time updates
        if (getChart() != null && getChart().getPlot() instanceof CorrelationPlot) {
            CorrelationPlot plot = (CorrelationPlot) getChart().getPlot();
            // Force immediate repaint without waiting for timer
            fireChartChangeEvent();
        }
    }

    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        // Immediate update for real-time feedback
        fireChartChangeEvent();
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        // Immediate update for real-time feedback
        fireChartChangeEvent();
    }

    @Override
    public void selectionNameChanged(GlobalSelection selection) {
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        // Get current structure
        Structure structure = nmaController.getSelectedStructure();
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);

        // Make sure new structure gets progress tracking
        if (structure != null) {
            CorrelationPlot plot = getPlotFromPanel();
            if (plot != null) {
                plot.getRenderingManager().getProgressManager().addProgressListener(this);
            }
        }

        if (structure != null && nmaResult.isPresent()) {
            // Tell the rendering manager about the structure switch
            Structure previousStructure = null;
            if (!structures.isEmpty() && structures.get(0) != structure) {
                previousStructure = structures.get(0);
            }

            CorrelationRenderingManager renderingManager = getPlotFromPanel().getRenderingManager();
            boolean shouldRerender = renderingManager.handleStructureSwitchWithDebounce(previousStructure, structure);

            // Set the appropriate dataset for the structure
            CorrelationDataset dataset = nmaController.getPrecomputedCorrelationDatasetByStruct(
                    nmaResult.get().getNMAs(), structure, nmaController.getComputedChainsForStructure(structure));

            if (dataset != null) {
                nmaController.setDataset(NMADataType.CORRELATION, dataset);

                // Only trigger a chart update if the debounce logic indicates we should
                if (shouldRerender) {
                    this.fireChartChangeEvent();
                    return; // Skip the unconditional call below
                }
            }
        }

        // Only reach here if shouldRerender was false or we had no valid dataset
        this.fireChartChangeEvent();
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        // If no structures remain active, clear the dataset
        if (structureController.getActiveStructureCount() == 0) {
            nmaController.setDataset(NMADataType.CORRELATION, null);
        } else {
            // Handle switch to remaining active structure
            Structure newActiveStructure = structureController.getFirstActiveStructure();
            if (newActiveStructure != null) {
                CorrelationRenderingManager renderingManager = getPlotFromPanel().getRenderingManager();

                Structure previousStructure = null;
                if (!structures.isEmpty()) {
                    previousStructure = structures.get(0);
                }

                renderingManager.handleStructureSwitchWithDebounce(previousStructure, newActiveStructure);

                // Load the appropriate dataset for the new active structure
                Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(newActiveStructure);
                if (nmaResult.isPresent()) {
                    CorrelationDataset dataset = nmaController.getPrecomputedCorrelationDatasetByStruct(
                            nmaResult.get().getNMAs(), newActiveStructure);

                    if (dataset != null) {
                        nmaController.setDataset(NMADataType.CORRELATION, dataset);
                    }
                }
            }
        }
    }

    public CorrelationPlot getPlotFromPanel() {
        if (getChart() != null) {
            return (CorrelationPlot) getChart().getPlot();
        }
        return null;
    }
}
