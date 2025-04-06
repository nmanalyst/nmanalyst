package cz.caver.nma.gui.correlation;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Chain;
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
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.Plot;
import org.jfree.ui.RectangleEdge;

public class CorrelationPanel extends MatrixPanel<CorrelationDataset, NMAController>
        implements SelectionListener, SelectionActivityListener, SelectionChangeListener,
        IStructureActivityListener, RenderingProgressManager.RenderingProgressListener {

    SelectionController selectionController = SelectionController.getDefault();
    StructureController structureController = StructureController.getDefault();
    NMAController nmaController = NMAController.getDefault();
    GlobalSelection globalSelection;

    private JLabel statusLabel;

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
        if (globalSelection == null) {
            Structure structure = nmaController.getSelectedStructure();
            globalSelection = new GlobalSelection(selectionController.generateSelectionId(), "Correlations#" + selectionController.generateSelectionId());
            StructureSelection selection = new StructureSelection(structure, globalSelection);
            globalSelection.addStructureSelection(structure, selection);
            selectionController.addSelection(globalSelection.getName(), globalSelection);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected PropertyFilterPanel generateFilterPanel() {
        Structure structure = nmaController.getSelectedStructure();
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (nmaResult.isPresent()) {
            CorrelationDataset corrDataset = nmaController.getPrecomputedCorrelationDatasetByStruct(nmaResult.get().getNMAs(), structure);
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

    /**
     * {@inheritDoc}
     */
    @Override
    public void mousePressed(MouseEvent event) {
        if ((event.getModifiers() & this.selectionMask) == this.selectionMask) {
            setZoomFillPaint(new Color(0, 255, 0, 63).toColor());
            if (selectionController.getActiveSelectionCount() != 1 && globalSelection == null) {
                createSelection();
            } else if (globalSelection == null) {
                globalSelection = selectionController.getActiveSelections().get(0);
            }

        } else {
            setZoomFillPaint(new Color(0, 0, 255, 63).toColor());
        }

        super.mousePressed(event);
    }

    @Override
    public void mouseClicked(MouseEvent event) {
        repaint();
    }

    // TODO put into controller.
    List<String> compForChainListStrings = null;
    List<Residue> res = new ArrayList<>();

    @Override
    public void mouseDragged(MouseEvent event) {
        super.mouseDragged(event);

        Structure structure = controller.getSelectedStructure();

        if (selectionStartPoint != null && selectionEndPoint != null) {
            CorrelationPlot plot = (CorrelationPlot) getChart().getPlot();
            NumberAxis axis = plot.getAxis();

            LinkedHashSet<Residue> filteredResSet = null;
            if (nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {
                filteredResSet = nmaController.getFilteredResiduesCorrMatrixByStructMap().get(structure);
                // Is axis setting conserved for selection drawing from sequence window?
                axis.setRange(1, filteredResSet.size() + 1);
            }

            int sX = (int) Math.floor(axis.java2DToValue(selectionStartPoint.getX(), plot.getDataArea(), RectangleEdge.TOP));
            int sY = (int) Math.floor(axis.java2DToValue(selectionStartPoint.getY(), plot.getDataArea(), RectangleEdge.LEFT));
            int eX = (int) Math.floor(axis.java2DToValue(selectionEndPoint.getX(), plot.getDataArea(), RectangleEdge.TOP));
            int eY = (int) Math.floor(axis.java2DToValue(selectionEndPoint.getY(), plot.getDataArea(), RectangleEdge.LEFT));

            //Find out what chanins we have available
            if (compForChainListStrings != nmaController.getTempComputedForChainListByStruct(structure)) {
                compForChainListStrings = nmaController.getTempComputedForChainListByStruct(structure);
                res.clear();

                List<Chain> compForChainList = new ArrayList<>();
                for (String chainLetter : nmaController.getTempComputedForChainListByStruct(structure)) {
                    compForChainList.add(structure.getChain(chainLetter));
                }
                // Get ordered list of residues from chains.
                for (Chain chain : compForChainList) {
                    for (Residue r : chain.getResidues()) {
                        if (r.isAminoAcid() && r.isBase20AminoAcid() && !r.isSolvent()) {
                            res.add(r);
                        }
                    }
                }
            }

            if (selectionController.getSelection(globalSelection.getName()) == null) {
                selectionController.addSelection(globalSelection.getName(), globalSelection);
            }

            HashSet<Residue> residues_add = new HashSet<>();
            if (!nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {

                for (int i = Math.max(1, Math.min(sX, eX)); i <= Math.min(res.size(), Math.max(sX, eX)); i++) {
                    Residue r = res.get(i - 1);
                    residues_add.add(r);
                }
                for (int i = Math.max(1, Math.min(sY, eY)); i <= Math.min(res.size(), Math.max(sY, eY)); i++) {
                    Residue r = res.get(i - 1);
                    residues_add.add(r);
                }
            } else {
                List<Residue> filteredResList = new ArrayList<>(filteredResSet);

                for (int i = Math.max(1, Math.min(sX, eX)); i <= Math.min(filteredResSet.size(), Math.max(sX, eX)); i++) {
                    Residue r = filteredResList.get(i - 1);
                    residues_add.add(r);
                }
                for (int i = Math.max(1, Math.min(sY, eY)); i <= Math.min(filteredResSet.size(), Math.max(sY, eY)); i++) {
                    Residue r = filteredResList.get(i - 1);
                    residues_add.add(r);
                }
            }
            globalSelection.clear();
            globalSelection.select(residues_add);
            selectionController.fireSelectionChanged(globalSelection);
            if (globalSelection.isEmpty()) {
                selectionController.removeSelection(globalSelection);
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseReleased(MouseEvent event) {
        super.mouseReleased(event);
        globalSelection = null;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Returns the line if the selection started in tunnel profile area
     * rectangle otherwise.
     */
    @Override
    public AbstractSelectionShape generateSelectionShape(Point2D selectionStartPoint, Point2D selectionEndPoint) {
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
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        this.fireChartChangeEvent();
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        this.fireChartChangeEvent();
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {
        this.fireChartChangeEvent();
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
                    nmaResult.get().getNMAs(), structure);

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
        return (CorrelationPlot) getChart().getPlot();
    }
}
