package cz.caver.nma.gui.fluctuation;

import com.caversoft.color.Color;
import com.caversoft.color.ColorListener;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColorScheme;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.color.ColoringType;
import com.caversoft.color.settings.ColorsOptionsPanelController;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColoringType;
import com.caversoft.structure.color.strategy.AtomColoringStrategy;
import com.caversoft.structure.color.strategy.AtomElementColoringStrategy;
import com.caversoft.structure.color.strategy.StructureUniformColoringStrategy;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionChangeListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.selection.color.SelectionColoringGroup;
import cz.caver.controller.selection.color.SelectionUniformColoringStrategy;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMACombinationEvent;
import cz.caver.nma.NMACombinationListener;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.gui.correlation.CorrelationPlot;
import static cz.caver.nma.gui.correlation.CorrelationPlot.resolveUniqueResidue;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.renderer.NMAActiveChainListener;
import cz.caver.nma.renderer.NMAFluctuationListener;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.caver.visualization.dataset.DefaultDataset;
import cz.caver.visualization.gui.AbstractVisPanel;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceStateListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.BasicStroke;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Paint;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import lombok.NonNull;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.AxisSpace;
import org.jfree.chart.axis.AxisState;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.axis.ValueAxis;
import org.jfree.chart.entity.ChartEntity;
import org.jfree.chart.entity.XYItemEntity;
import org.jfree.chart.plot.CrosshairState;
import org.jfree.chart.plot.Plot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.PlotRenderingInfo;
import org.jfree.chart.plot.PlotState;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYItemRenderer;
import org.jfree.chart.renderer.xy.XYItemRendererState;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.data.xy.XYDataset;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;
import org.jfree.ui.RectangleEdge;
import org.jfree.ui.RectangleInsets;
import org.jfree.util.ShapeUtilities;
import org.openide.util.Lookup;
import org.openide.windows.TopComponent;

/**
 * The visualization fluctuation per residue.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class FluctuationPanel extends AbstractVisPanel<DefaultDataset<DefaultDataItem_OLD>, NMAController> implements SelectionListener,
        SelectionActivityListener, SelectionChangeListener, NMAListener, NMACombinationListener, NMAFluctuationListener, IStructureActivityListener, StructureListener,
        NMAActiveChainListener, WorkspaceStateListener, ColorListener {

    private static final Log log = new Log(Functions.class);

//==============================================================================
// Variables
//==============================================================================
    GlobalSelection globalSelection;
    SelectionController selectionController;
    StructureController structureController;
    SelectionColorController selectionColorController;
    NMAController nmaController;
    // Get the SelectionColorController instance
    StructureColorController structureColorController;

    XYSeriesCollection mainCollection;
    XYSeriesCollection selectedCollection;

    // Add dedicated lock objects
    private final Object mainCollectionLock = new Object();
    private final Object selectedCollectionLock = new Object();

    HashMap<Structure, ArrayList<Map.Entry<Long, XYSeries>>> seriesByStruct = new HashMap<>();

    HashMap<Structure, List<Map.Entry<Integer, Residue>>> mappingResidueSequResidueIndexComparativeByStruct = new HashMap<>();

    private static final Log LOG_FLUCTS = new Log(FluctuationPanel.class);

    private static final java.awt.Color[] COLORS = new java.awt.Color[]{
        java.awt.Color.GRAY, java.awt.Color.GRAY, java.awt.Color.GRAY, java.awt.Color.GRAY, java.awt.Color.GRAY
    };

    private static final Shape[] LINE_CHART_SHAPES = new Shape[]{
        ShapeUtilities.createDiamond(3f), ShapeUtilities.createDownTriangle(3f),
        ShapeUtilities.createRegularCross(1.5f, 1.5f), ShapeUtilities.createUpTriangle(3f), ShapeUtilities.createDiagonalCross(2f, 2f)
    };

    private static Map<Structure, Boolean> comparativeHasBeenChangedByStruct = new HashMap<>();
    private static Map<Structure, Boolean> alignmentToggleHasBeenChangedByStruct = new HashMap<>();
    private static Map<Structure, Boolean> chainFluctuationsHasBeenChangedByStruct = new HashMap<>();
    private static Map<Residue, Integer> alignedResdiuesByAlignmentIndex = new HashMap<>();

    private AtomicLong seriesKeyGenerator = new AtomicLong(-1l);

    private String lastKnownToolTip = "";

    // Add new fields for managing series keys
    private final AtomicInteger selectionKeyGenerator = new AtomicInteger(0);
    private final Set<Integer> usedSelectionKeys = Collections.newSetFromMap(new ConcurrentHashMap<>());

    // Flag to prevent reentrant recomputation
    private volatile boolean isRecomputingSelections = false;

    private volatile boolean isWorkspaceLoading = false;
    private volatile boolean fluctuationsReady = false;

    private final Object datasetRecomputeLock = new Object();
    private volatile boolean isRecomputingDataset = false;

    // track chain for each series
    private Map<Long, Chain> seriesKeyToChain = new HashMap<>();

    private final Map<Structure, SeriesCacheKey> currentSeriesCacheKeyByStruct = new HashMap<>();

    private volatile boolean recomputeScheduled = false;
    private final Object recomputeLock = new Object();
    private static final long RECOMPUTE_DEBOUNCE_MS = 50;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Creates a new visualization of the fluctuation.
     */
    public FluctuationPanel() {
        super(NMADataType.FLUCTUATION, NMAController.class);
        initComponents();

        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        selectionColorController = Lookup.getDefault().lookup(SelectionColorController.class);

        nmaController = Lookup.getDefault().lookup(NMAController.class);

        structureColorController = Lookup.getDefault().lookup(StructureColorController.class);

        initSelectedCollection();

    }

    private void initSelectedCollection() {
        /*if (selectedCollectionByStruct == null) {
            selectedCollectionByStruct = new HashMap<>();
            if (structureController != null && structureController.getStructures() != null) {
                for (Structure struct : structureController.getStructures()) {
                    selectedCollectionByStruct.put(struct, new XYSeriesCollection());
                }
            }
        }*/

        // Registers the WorkspaceStateListener.
        WorkspaceController wc = Lookup.getDefault().lookup(WorkspaceController.class);
        if (wc != null) {
            wc.addWorkspaceStateListener(this);
        }

        if (selectionController != null) {
            selectionController.addSelectionListener(this);
            selectionController.addSelectionActivityListener(this);
            selectionController.addSelectionChangeListener(this);
        }
        if (structureController != null) {
            structureController.addStructureListener(this);
            structureController.addStructureActivityListener(this);
        }

        this.setDisplayToolTips(true);

        if (nmaController != null) {
            nmaController.registerListener(this);
        }

        if (structureColorController != null) {
            structureColorController.addColorListener(this);
        }
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">                          
    private void initComponents() {

        setBackground(new java.awt.Color(102, 0, 255));
        setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.LINE_AXIS));
    }// </editor-fold>                        

    // Variables declaration - do not modify                     
    // End of variables declaration     
//==============================================================================
// Methods
//==============================================================================
    private void computeSeriesForStructure(Structure structure) {
        if (structure == null || controller == null) {
            return;
        }

        // Check if fluctuations are ready for this structure
        if (controller.getFluctuationsComputationCompleteByStruct(structure) == null
                || !controller.getFluctuationsComputationCompleteByStruct(structure)) {
            LOG_FLUCTS.debug("Fluctuations not ready for structure: " + structure.getName());
            return;
        }

        // Check if we have fluctuation data
        Map<NMA, Map<Residue, Double>> fluctMap = nmaController.getFluctMapRawByMode(structure);
        if (fluctMap == null || fluctMap.isEmpty()) {
            LOG_FLUCTS.debug("No fluctuation data available for structure: " + structure.getName());
            return;
        }

        // Remove old series data if it exists
        if (seriesByStruct.containsKey(structure)) {
            seriesByStruct.remove(structure);
        }

        // Compute new series data based on current mode
        if (controller.isComparativeModeFlucts && controller.isStructuralAlignmentToggle) {
            // Comparative mode with structural alignment
            List<String> residuesWithGaps = controller.getReturnAlignment().get(structure);
            if (residuesWithGaps != null) {
                String resWithGapsConcat = String.join("", residuesWithGaps);
                computeSeriesDataComparative(structure, resWithGapsConcat);
            }
        } else {
            // Normal mode or comparative without alignment
            computeSeriesData(structure);
        }

        LOG_FLUCTS.info("Computed series data for structure: " + structure.getName()
                + ", series count: " + (seriesByStruct.get(structure) != null
                ? seriesByStruct.get(structure).size() : 0));
    }

    public void createSelection(boolean isFromMousePressed) {
        Structure structure = nmaController.getSelectedStructure() != null ? nmaController.getSelectedStructure()
                : nmaController.getSelectedStructuresFromFirst().iterator().next();

        if (isFromMousePressed) {
            if (globalSelection == null) {
                int selectionId = selectionController.generateSelectionId();
                globalSelection = new GlobalSelection(selectionId, "NMA Global Selection #" + selectionId);
                if (globalSelection != null) {
                    StructureSelection selection = new StructureSelection(structure, globalSelection);
                    globalSelection.addStructureSelection(structure, selection);
                    selectionController.addSelection(globalSelection.getName(), globalSelection);
                }
            }
        } else {
            Map<Integer, StructureSelection> activeStructureSelections = selectionController.getStructureSelections(structure);
            if (activeStructureSelections != null && !activeStructureSelections.isEmpty()) {
                for (StructureSelection structureSel : activeStructureSelections.values()) {
                    selectionController.deactivateSelection(structureSel.getGlobalSelection());
                }
            }

            int selectionId = selectionController.generateSelectionId();
            globalSelection = new GlobalSelection(selectionId, "NMA Global Selection #" + selectionId);
            if (globalSelection != null) {
                StructureSelection selection = new StructureSelection(structure, globalSelection);
                globalSelection.addStructureSelection(structure, selection);
                selectionController.addSelection(globalSelection.getName(), globalSelection);
            }
        }
    }

    private StringBuilder getActiveModeStringBuider(Structure structure, StringBuilder sb) {
        TreeSet<NMA> activeModeSet = controller.getActiveModes(structure);
        if (!activeModeSet.isEmpty() && activeModeSet.size() > 5) {
            sb.append(activeModeSet.first().getNumber() + 1).append(" to ");
            sb.append(activeModeSet.last().getNumber() + 1);
        } else {
            for (NMA nma : controller.getActiveModes(structure)) {
                sb.append(nma.getNumber() + 1).append(", ");
            }
            sb.setLength(sb.length() - 2);
        }
        return sb;
    }

    /**
     * Reset the selection key generator and clear used keys tracking
     */
    private void resetSelectionKeys() {
        selectionKeyGenerator.set(0);
        usedSelectionKeys.clear();
    }

    private void resetAllState() {
        LOG_FLUCTS.info("Performing a full state reset of FluctuationPanel.");

        // 1. Clear JFreeChart collections safely on the EDT.
        //    Use SwingUtilities.invokeLater to avoid threading issues if called from a background thread.
        SwingUtilities.invokeLater(() -> {
            if (mainCollection != null) {
                synchronized (mainCollectionLock) {
                    mainCollection.removeAllSeries();
                }
            }
            if (selectedCollection != null) {
                synchronized (selectedCollectionLock) {
                    selectedCollection.removeAllSeries();
                }
            }
            // Also reset the chart's title to a default state.
            if (getChart() != null) {
                getChart().setTitle("Fluctuations");
            }
        });

        // 2. Clear all internal data caches and maps.
        if (seriesByStruct != null) {
            seriesByStruct.clear();
        }
        if (seriesKeyToChain != null) {
            seriesKeyToChain.clear();
        }
        // Clear cache keys
        if (currentSeriesCacheKeyByStruct != null) {
            currentSeriesCacheKeyByStruct.clear();
        }

        if (mappingResidueSequResidueIndexComparativeByStruct != null) {
            mappingResidueSequResidueIndexComparativeByStruct.clear();
        }
        if (alignedResdiuesByAlignmentIndex != null) {
            alignedResdiuesByAlignmentIndex.clear();
        }

        // Clear the change tracking flags as well
        if (comparativeHasBeenChangedByStruct != null) {
            comparativeHasBeenChangedByStruct.clear();
        }
        if (alignmentToggleHasBeenChangedByStruct != null) {
            alignmentToggleHasBeenChangedByStruct.clear();
        }
        if (chainFluctuationsHasBeenChangedByStruct != null) {
            chainFluctuationsHasBeenChangedByStruct.clear();
        }

        // 3. Reset all key generators to their initial state. This is the most critical part.
        if (seriesKeyGenerator != null) {
            seriesKeyGenerator.set(0L); // Or -1L, depending on its initial value.
        }
        if (selectionKeyGenerator != null) {
            selectionKeyGenerator.set(0);
        }
        if (usedSelectionKeys != null) {
            usedSelectionKeys.clear();
        }
        if (usedMainSeriesKeys != null) {
            usedMainSeriesKeys.clear();
        }

        // 4. Reset any other stateful flags.
        lastKnownToolTip = "";
        isRecomputingSelections = false;
        isRecomputingDataset = false;
        // Do not reset isWorkspaceLoading here, as this method is called *during* loading.
    }

    /**
     * Generate a unique key for a selection series
     *
     * @return A unique integer key not currently in use
     */
    private int getUniqueSelectionKey() {
        int key = selectionKeyGenerator.getAndIncrement();

        // Ensure key is unique
        while (!usedSelectionKeys.add(key)) {
            key = selectionKeyGenerator.getAndIncrement();
        }

        return key;
    }

    /**
     * Safely add a series to the selection collection
     *
     * @param series The series to add
     * @return True if addition was successful, false otherwise
     */
    private boolean addSeriesToSelectionCollection(XYSeries series) {
        try {
            // Verify the key isn't already in the collection
            for (int i = 0; i < selectedCollection.getSeriesCount(); i++) {
                if (selectedCollection.getSeries(i).getKey().equals(series.getKey())) {
                    LOG_FLUCTS.warn("Skipping series with duplicate key: " + series.getKey());
                    return false;
                }
            }

            selectedCollection.addSeries(series);
            return true;
        } catch (IllegalArgumentException e) {
            LOG_FLUCTS.error("Failed to add series with key " + series.getKey(), e);
            return false;
        }
    }

    /**
     * Verifies and repairs the collection state if corrupted
     *
     * @return True if repair was needed, false otherwise
     */
    private boolean validateAndRepairCollectionState() {
        // Check for potential issues with the collection
        boolean needsRepair = false;
        Set<Object> foundKeys = new HashSet<>();

        synchronized (selectedCollectionLock) {
            // Detect duplicates
            for (int i = 0; i < selectedCollection.getSeriesCount(); i++) {
                Object key = selectedCollection.getSeries(i).getKey();
                if (!foundKeys.add(key)) {
                    needsRepair = true;
                    LOG_FLUCTS.warn("Duplicate key detected in collection: " + key);
                    break;
                }
            }

            if (needsRepair) {
                LOG_FLUCTS.info("Repairing corrupted collection state");
                // Create temporary storage
                List<XYSeries> seriesCopy = new ArrayList<>();
                for (int i = 0; i < selectedCollection.getSeriesCount(); i++) {
                    XYSeries original = selectedCollection.getSeries(i);
                    XYSeries copy = new XYSeries(original.getKey());

                    // Copy all data points
                    for (int j = 0; j < original.getItemCount(); j++) {
                        copy.add(original.getX(j), original.getY(j));
                    }
                    seriesCopy.add(copy);
                }

                // Clear collection and used keys
                selectedCollection.removeAllSeries();
                resetSelectionKeys();

                // Re-add with new unique keys
                for (XYSeries s : seriesCopy) {
                    XYSeries newSeries = new XYSeries(getUniqueSelectionKey());
                    // Copy all data points
                    for (int j = 0; j < s.getItemCount(); j++) {
                        newSeries.add(s.getX(j), s.getY(j));
                    }
                    selectedCollection.addSeries(newSeries);
                }
            }
        }

        return needsRepair;
    }

    public void recomputeDataset(Boolean isActiveModeChanged) {
        synchronized (recomputeLock) {
            if (recomputeScheduled) {
                LOG_FLUCTS.debug("Recompute already scheduled - skipping duplicate call");
                return;
            }
            recomputeScheduled = true;
        }

        // Schedule the actual recompute with a small delay to batch multiple calls
        SwingUtilities.invokeLater(() -> {
            try {
                Thread.sleep(RECOMPUTE_DEBOUNCE_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            synchronized (recomputeLock) {
                recomputeScheduled = false;
            }

            // Now do the actual recompute
            recomputeDatasetWithLock(isActiveModeChanged);
        });
    }

    // Modified recomputeDataset method with synchronization
    private void recomputeDatasetWithLock(Boolean isActiveModeChanged) {
        // Prevent concurrent recomputation
        synchronized (datasetRecomputeLock) {
            if (isRecomputingDataset) {
                LOG_FLUCTS.debug("Skipping concurrent recomputeDataset call");
                return;
            }
            isRecomputingDataset = true;
        }

        try {
            // Suspend chart change events during update
            JFreeChart chart = getChart();
            boolean oldNotify = chart.isNotify();
            chart.setNotify(false);

            try {
                recomputeDatasetInternal(isActiveModeChanged);
            } finally {
                // Re-enable chart notifications
                chart.setNotify(oldNotify);
            }
        } finally {
            synchronized (datasetRecomputeLock) {
                isRecomputingDataset = false;
            }
        }
    }

    // Rename the original recomputeDataset to recomputeDatasetInternal
    private void recomputeDatasetInternal(Boolean isActiveModeChanged) {
        Structure structure = getActiveStructure();
        MyXYPlot plot = (MyXYPlot) getChart().getPlot();

        Set<Structure> selectedStructSet = nmaController.getSelectedStructuresFromFirst();
        List<Structure> structAllList = structureController.getStructures();
        Map<Integer, Structure> savedStructuresForAlignmentMapByIndex = nmaController.getSelectedStructuresForAlignmentMapByIndex();
        List<Structure> filteredSelectedStructList = new ArrayList<>();
        if (structAllList != null && selectedStructSet != null) {
            filteredSelectedStructList = structAllList.stream()
                    .filter(s -> selectedStructSet.contains(s)).collect(Collectors.toList());
        }

        if (structAllList == null || structAllList.isEmpty() || structure == null
                && filteredSelectedStructList.isEmpty()) {
            LOG_FLUCTS.warn("No active structure found when recomputing Fluctuations dataset");

            plot.setDataset(null);
            plot.isNoMessageDrawn = true;

            return;
        }

        // Reset the key generator
        seriesKeyGenerator.getAndSet(-1l);

        // Check if fluctuations are ready (modify existing check)
        if ((structure != null && controller.getFluctuationsComputationCompleteByStruct(structure) == null
                || (structure != null && controller.getFluctuationsComputationCompleteByStruct(structure) != null
                && !controller.getFluctuationsComputationCompleteByStruct(structure)))
                && (nmaController.isComparativeModeFlucts
                && structAllList.stream().allMatch(s -> controller.getFluctuationsComputationCompleteByStruct(structure) != null
                && !controller.getFluctuationsComputationCompleteByStruct(structure)))) {

            // During workspace loading, just return without error
            if (isWorkspaceLoading) {
                LOG_FLUCTS.debug("Fluctuations not ready during workspace loading - deferring dataset computation");
                plot.setDataset(null);
                plot.isNoMessageDrawn = true;
                return;
            }

            // Normal case - show message
            plot.setDataset(null);
            plot.isNoMessageDrawn = true;
            return;
        }

        // Pause chart notifications during updates
        if (mainCollection != null) {
            mainCollection.setNotify(false);
        }
        if (selectedCollection != null) {
            selectedCollection.setNotify(false);
        }

        // ============ NEW: Diagnostic logging ============
        NMA checkSingleMode = nmaController.getActiveModeByStruct(structure);
        NMACombination checkCombination = nmaController.getActiveCombinationByStruct(structure);
        List<NMA> checkWorkingGroup = nmaController.getActiveNmaListSelMapByStruct(structure);

        log.info("CHART CREATE DATASET for " + structure.getName() + ":");
        log.info("  singleMode: " + (checkSingleMode == null ? "NULL" : "mode " + checkSingleMode.getNumber()));
        log.info("  combination: " + (checkCombination == null ? "NULL" : checkCombination.getNmaSet().size() + " modes"));
        log.info("  workingGroup: " + (checkWorkingGroup == null ? "NULL" : checkWorkingGroup.size() + " modes"));

        try {
            // ============ CRITICAL CHANGE ============
            // ONLY clear mainCollection, NOT seriesByStruct
            synchronized (mainCollectionLock) {
                if (mainCollection.getSeriesCount() > 0) {
                    LOG_FLUCTS.debug("Clearing " + mainCollection.getSeriesCount()
                            + " existing series from mainCollection");
                    mainCollection.removeAllSeries();
                }
            }

            // Clear series key tracking so keys can be reused
            clearMainSeriesKeys();

            // Clear the seriesByStruct map to avoid reusing old XYSeries instances
            /*            if (seriesByStruct != null) {
            seriesByStruct.clear();
            }
            if (seriesKeyToChain != null) {
            seriesKeyToChain.clear();
            }*/
            // Similarly, clear other maps if necessary
            if (mappingResidueSequResidueIndexComparativeByStruct != null) {
                mappingResidueSequResidueIndexComparativeByStruct.clear();
            }

            List<Structure> allComputedStructureList = structAllList.stream()
                    .filter(s -> nmaController.getFluctMapRawByMode(s) != null
                    && !nmaController.getFluctMapRawByMode(s).isEmpty())
                    .collect(Collectors.toList());

            // Comparative mode flucts + Structural alignment
            if (controller.isComparativeModeFlucts && controller.isStructuralAlignmentToggle) {
                StringBuilder sb = new StringBuilder("Comparative:");

                for (Structure struct : savedStructuresForAlignmentMapByIndex.values()) {
                    sb.append(" ").append(struct.getName());
                    sb.append(", ");
                }
                sb.append(" Mode(s): ");
                sb = getActiveModeStringBuider(structure, sb);
                sb.trimToSize();
                // set the chart title
                if (getChart() != null) {
                    getChart().setTitle(sb.toString());
                }
                // create the data for comparative mode
                for (Structure struct : structureController.getStructures()) {
                    if (struct != null) {
                        // TODO will throw NPE if Align Structures has not been run
                        List<String> residuesWithGaps = controller.getReturnAlignment().get(struct);
                        if (residuesWithGaps != null) {
                            String resWithGapsConcat = String.join("", residuesWithGaps);
                            createDataComparative(struct, isActiveModeChanged, resWithGapsConcat);
                        }
                    }
                }

                // customize line thickness based on controller.isComparativeModeFlucts
                XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();
                for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                    renderer.setSeriesStroke(i, new BasicStroke(1.0f));
                }

                // Set xAxis label to AlignmentID
                plot.getDomainAxis().setLabel("Alignment ID");

                // Set colors based on active coloring strategy
                for (Structure struct : structureController.getStructures()) {
                    if (seriesByStruct.get(struct) != null) {
                        for (Map.Entry<Long, XYSeries> seriesEntry : seriesByStruct.get(struct)) {
                            int seriesIndex = mainCollection.indexOf(seriesEntry.getValue().getKey());
                            if (seriesIndex >= 0) {
                                // Get the chain for this series
                                Chain chain = seriesKeyToChain.get(seriesEntry.getKey());

                                // Get chain-specific color
                                Color structureColor = getColorForStructure(struct, chain);

                                renderer.setSeriesPaint(seriesIndex, structureColor.toColor());
                                // Set line thickness - thinner for non-selected
                                renderer.setSeriesStroke(seriesIndex, new BasicStroke(1.0f));
                            }
                        }
                    }
                }

                // Update line thickness for the selected structure (keep existing color)
                if (structure != null && seriesByStruct.get(structure) != null) {
                    //Color baseColor = getColorForStructure(structure);

                    for (Map.Entry<Long, XYSeries> seriesEntry : seriesByStruct.get(structure)) {
                        int seriesIndex = mainCollection.indexOf(seriesEntry.getValue().getKey());
                        if (seriesIndex >= 0) {
                            // Get the chain for this series
                            Chain chain = seriesKeyToChain.get(seriesEntry.getKey());

                            // Get chain-specific color
                            Color structureColor = getColorForStructure(structure, chain);

                            // Make selected structure's line thicker
                            renderer.setSeriesStroke(seriesIndex, new BasicStroke(4.0f));
                            // Make the color slightly brighter for emphasis
                            java.awt.Color brighterColor = structureColor.toColor().brighter();
                            renderer.setSeriesPaint(seriesIndex, brighterColor);
                        }
                    }
                }
            } // Compartive mode flucts + NOT Structural alignment
            else if (controller.isComparativeModeFlucts && !controller.isStructuralAlignmentToggle) {
                StringBuilder sb = new StringBuilder("Comparative:");

                // Set xAxis label to AlignmentID
                plot.getDomainAxis().setLabel("Residue ID");

                for (Structure struct : allComputedStructureList) {
                    sb.append(" ").append(struct.getName());
                    sb.append(", ");
                }
                sb.append(" Mode(s): ");
                sb = getActiveModeStringBuider(selectedStructSet.iterator().next(), sb);
                sb.trimToSize();
                // set the chart title
                if (getChart() != null) {
                    getChart().setTitle(sb.toString());
                }

                // create the data for comparative mode WITHOUT structural alignment
                for (Structure struct : allComputedStructureList) {
                    if (struct != null) {
                        createData(struct, isActiveModeChanged);
                    }
                }

                // customize line thickness based on controller.isComparativeModeFlucts
                XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();
                for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                    renderer.setSeriesStroke(i, new BasicStroke(1.0f));
                }

                // Set colors based on active coloring strategy
                for (Structure struct : allComputedStructureList) {
                    if (seriesByStruct.get(struct) != null) {
                        for (Map.Entry<Long, XYSeries> seriesEntry : seriesByStruct.get(struct)) {
                            int seriesIndex = mainCollection.indexOf(seriesEntry.getValue().getKey());
                            if (seriesIndex >= 0) {
                                // Get the chain for this series
                                Chain chain = seriesKeyToChain.get(seriesEntry.getKey());

                                // Get chain-specific color
                                Color structureColor = getColorForStructure(struct, chain);

                                renderer.setSeriesPaint(seriesIndex, structureColor.toColor());
                                renderer.setSeriesStroke(seriesIndex, new BasicStroke(1.0f));
                            }
                        }
                    }
                }

                // Make selected structures more prominent
                for (Structure struct : selectedStructSet) {
                    if (seriesByStruct.get(struct) != null) {
                        //Color baseColor = getColorForStructure(struct);

                        for (Map.Entry<Long, XYSeries> seriesEntry : seriesByStruct.get(struct)) {
                            int seriesIndex = mainCollection.indexOf(seriesEntry.getValue().getKey());
                            if (seriesIndex >= 0) {
                                // Get the chain for this series
                                Chain chain = seriesKeyToChain.get(seriesEntry.getKey());

                                // Get chain-specific color
                                Color structureColor = getColorForStructure(structure, chain);

                                renderer.setSeriesStroke(seriesIndex, new BasicStroke(3.0f));
                                // Brighten the color
                                java.awt.Color brighterColor = structureColor.toColor().brighter();
                                renderer.setSeriesPaint(seriesIndex, brighterColor);
                            }
                        }
                    }
                }
                // NOT Comparative + NOT Structural alignment
            } else if (structure != null) {
                // Set xAxis label to AlignmentID
                plot.getDomainAxis().setLabel("Residue ID");

                // Set chains and title strings
                StringBuilder sb = new StringBuilder(structure.getName());
                List<Chain> listChainFromFluctTopComp = controller.getActiveChainFluctuationsListByStruct(structure);
                if (listChainFromFluctTopComp != null) {
                    List<String> listChains = listChainFromFluctTopComp.stream().map(Chain::getIdentifier).collect(Collectors.toList());
                    if (listChains != null) {
                        sb.append(" Chain(s): ");
                        for (String chain : listChains) {
                            sb.append(chain).append(", ");
                        }
                        sb.setLength(sb.length() - 2);
                        sb.append(" ");
                    }
                }
                sb.append(" Mode(s): ");

                sb = getActiveModeStringBuider(structure, sb);
                sb.trimToSize();
                // set the chart title
                if (getChart() != null) {
                    getChart().setTitle(sb.toString());
                }

                createData(structure, isActiveModeChanged);

                XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();

                // Get color for the single structure
                // Apply chain-specific colors to each series
                if (seriesByStruct.get(structure) != null) {
                    for (Map.Entry<Long, XYSeries> seriesEntry : seriesByStruct.get(structure)) {
                        int seriesIndex = mainCollection.indexOf(seriesEntry.getValue().getKey());
                        if (seriesIndex >= 0) {
                            // Get the chain for this series
                            Chain chain = seriesKeyToChain.get(seriesEntry.getKey());

                            // Get chain-specific color
                            Color chainColor = getColorForStructure(structure, chain);

                            renderer.setSeriesPaint(seriesIndex, chainColor.toColor());
                            renderer.setSeriesStroke(seriesIndex, new BasicStroke(1.0f));
                        }
                    }
                }
            }

            if (!isWorkspaceLoading && plot.getDataset() != null && mainCollection.getSeriesCount() > 0) {
                SwingUtilities.invokeLater(() -> {
                    try {
                        recomputeSelections();
                    } catch (Exception e) {
                        LOG_FLUCTS.error("Error recomputing selections", e);
                    }
                });
            }

            Map<NMA, Map<Residue, Double>> fluctMap = nmaController.getFluctMapRawByMode(structure);
            // ========== DIAGNOSTIC LOGGING ==========
            if (structure != null) {
                List<NMA> activeNMAs = nmaController.getActiveNmaListSelMapByStruct(structure);

                LOG_FLUCTS.info("RETRIEVAL: Structure=" + structure.getName());
                LOG_FLUCTS.info("RETRIEVAL: ActiveNMAs count=" + (activeNMAs != null ? activeNMAs.size() : 0));
                LOG_FLUCTS.info("RETRIEVAL: Raw FluctMap size=" + (fluctMap != null ? fluctMap.size() : 0));

                if (activeNMAs != null && fluctMap != null) {
                    // Check first 3 NMA objects
                    int count = 0;
                    int foundCount = 0;
                    int notFoundCount = 0;

                    for (NMA nma : activeNMAs) {
                        if (count < 2) {
                            boolean found = fluctMap.containsKey(nma);
                            Map<Residue, Double> residueMap = fluctMap.get(nma);

                            LOG_FLUCTS.info("RETRIEVAL NMA[" + count + "]: mode=" + nma.getNumber()
                                    + ", hashCode=" + System.identityHashCode(nma)
                                    + ", FOUND=" + found
                                    + ", residueCount=" + (residueMap != null ? residueMap.size() : 0));

                            if (found && residueMap != null && !residueMap.isEmpty()) {
                                double maxValue = residueMap.values().stream()
                                        .mapToDouble(Double::doubleValue).max().orElse(0.0);
                                LOG_FLUCTS.info("RETRIEVAL NMA[" + count + "] maxFluctuation=" + maxValue);
                                foundCount++;
                            } else {
                                notFoundCount++;
                            }
                            count++;
                        } else {
                            break;
                        }
                    }

                    LOG_FLUCTS.info("HYPOTHESIS H2 RESULT: Found=" + foundCount + ", NotFound=" + notFoundCount);

                    // ============ NEW: Check ALL modes, not just first 3 ============
                    if (activeNMAs != null && fluctMap != null && activeNMAs.size() > 3) {
                        int totalFound = 0;
                        int totalNotFound = 0;

                        for (NMA nma : activeNMAs) {
                            if (fluctMap.containsKey(nma)) {
                                totalFound++;
                            } else {
                                totalNotFound++;
                            }
                        }

                        LOG_FLUCTS.info("COMPLETE CHECK: Total modes=" + activeNMAs.size()
                                + ", Found=" + totalFound + ", NotFound=" + totalNotFound);

                        if (totalNotFound > 0) {
                            LOG_FLUCTS.error("CRITICAL: " + totalNotFound + " out of " + activeNMAs.size()
                                    + " modes NOT FOUND in fluctuation map!");

                            // Log which modes are missing
                            for (NMA nma : activeNMAs) {
                                if (!fluctMap.containsKey(nma)) {
                                    LOG_FLUCTS.error("  Missing mode: " + nma.getNumber()
                                            + ", hashCode=" + System.identityHashCode(nma));
                                }
                            }
                        }
                    }

                    if (notFoundCount > 0) {
                        LOG_FLUCTS.error("HYPOTHESIS H2 VIOLATED: NMA objects not matching between storage and retrieval!");
                    }
                }
            }

            if ((fluctMap != null && !fluctMap.isEmpty())
                    || (structure != null && nmaController.isComparativeModeFlucts
                    && structAllList.stream().anyMatch(s -> {
                        return controller.getFluctuationsComputationCompleteByStruct(s) != null
                                && controller.getFluctuationsComputationCompleteByStruct(s);
                    }))
                    || (structure == null && !structAllList.isEmpty()
                    && structAllList.stream().anyMatch(s -> {
                        return controller.getFluctuationsComputationCompleteByStruct(s) != null
                                && controller.getFluctuationsComputationCompleteByStruct(s);
                    }))) {
                // Only set dataset if we have data
                if (mainCollection.getSeriesCount() > 0) {
                    plot.setDataset(mainCollection);
                    plot.isNoMessageDrawn = false;

                    // ========= COMPREHENSIVE Y-AXIS FIX =========
                    ValueAxis rangeAxis = plot.getRangeAxis();
                    if (rangeAxis != null && rangeAxis instanceof NumberAxis) {
                        NumberAxis numberAxis = (NumberAxis) rangeAxis;

                        // Force auto-range ON
                        numberAxis.setAutoRange(true);

                        // CRITICAL: Configure auto-range behavior
                        numberAxis.setAutoRangeIncludesZero(false);
                        numberAxis.setAutoRangeStickyZero(false);

                        // Force immediate recalculation of axis bounds
                        numberAxis.configure();

                        LOG_FLUCTS.info("FORCED Y-axis auto-range: new range is "
                                + numberAxis.getLowerBound() + " to " + numberAxis.getUpperBound());
                    }

                    // Force chart to redraw with new axis settings
                    if (getChart() != null) {
                        getChart().fireChartChanged();
                    }

                } else {
                    plot.setDataset(null);
                    plot.isNoMessageDrawn = true;
                }
            } else {
                plot.setDataset(null);
                plot.isNoMessageDrawn = true;
            }

            // Call recomputeSelections on the EDT to avoid threading issues
            // Only if mainCollection has data and is not null
            if (plot.getDataset() != null && mainCollection.getSeriesCount() > 0) {
                SwingUtilities.invokeLater(() -> {
                    try {
                        recomputeSelections();
                    } catch (Exception e) {
                        LOG_FLUCTS.error("Error recomputing selections", e);
                    }
                });
            }
        } finally {
            // Resume notifications
            if (mainCollection != null) {
                mainCollection.setNotify(true);
            }
            if (selectedCollection != null) {
                selectedCollection.setNotify(true);
            }
        }
    }

    private Color getColorForStructure(Structure struct, Chain chain) {
        if (struct == null) {
            return getDefaultColorForIndex(0);
        }

        // Try structure color controller first
        Color structureColor = getStructureControllerColor(struct, chain);
        if (structureColor != null) {
            return structureColor;
        }

        // Final fallback
        int structIndex = structureController.getStructures().indexOf(struct);
        return getDefaultColorForIndex(structIndex);
    }

    private Color getStructureControllerColor(Structure struct, Chain specificChain) {
        if (structureColorController == null) {
            structureColorController = Lookup.getDefault().lookup(StructureColorController.class);
        }

        if (structureColorController == null) {
            return null;
        }

        try {
            // CRITICAL: Get the color profile specifically for THIS structure, not just the active one
            Set<ColorProfile> allProfiles = structureColorController.getColorProfiles(struct);

            if (allProfiles == null || allProfiles.isEmpty()) {
                return null;
            }

            // Find the active profile for THIS specific structure
            ColorProfile structureProfile = null;
            for (ColorProfile profile : allProfiles) {
                // Check if this profile is active for this structure
                if (structureColorController.getActiveColorProfiles().contains(profile)) {
                    structureProfile = profile;
                    break;
                }
            }

            // If no active profile found, use the first available
            if (structureProfile == null) {
                structureProfile = allProfiles.iterator().next();
            }

            ColoringType activeType = structureProfile.getColoringType();

            // Handle Uniform coloring
            if (activeType.getName().equals(StructureColoringType.UNIFORM.getName())) {
                return getUniformColorFromProfile(structureProfile, struct);
            } // Handle Atom coloring - get the actual color being used
            else if (activeType.getName().equals(StructureColoringType.ATOM.getName())) {
                return getActualAtomColor(struct, structureProfile);
            } // Handle Chain coloring
            // Handle Chain coloring - use the specific chain if provided
            else if (activeType.getName().equals(StructureColoringType.CHAIN.getName())) {
                if (specificChain != null) {
                    // Get color for the specific chain
                    int chainIndex = struct.getChains().indexOf(specificChain);
                    if (chainIndex >= 0) {
                        return structureProfile.getColor(chainIndex);
                    }
                } else {
                    // Fallback to first chain if no specific chain provided
                    List<Chain> chains = struct.getChains();
                    if (!chains.isEmpty()) {
                        Chain firstChain = chains.get(0);
                        int chainIndex = struct.getChains().indexOf(firstChain);
                        return structureProfile.getColor(chainIndex);
                    }
                }
            } // Handle Residue coloring
            else if (activeType.getName().equals(StructureColoringType.RESIDUE.getName())) {
                return getFirstResidueColor(struct, structureProfile);
            }
        } catch (Exception e) {
            LOG_FLUCTS.warn("Error getting structure color for " + struct.getName() + ": " + e.getMessage());
        }

        return null;
    }

    private Color getActualAtomColor(Structure struct, ColorProfile profile) {
        try {
            ColoringStrategy strategy = profile.getColoringStrategy();

            if (strategy == null) {
                return null;
            }

            // Find a C-alpha carbon atom to use as reference
            List<Chain> chains = struct.getChains();
            if (!chains.isEmpty()) {
                for (Chain chain : chains) {
                    List<Residue> residues = chain.getResidues();
                    for (Residue res : residues) {
                        if (res.isAminoAcid() && !res.isSolvent()) {
                            Atom cAlpha = res.getAlphaCarbon();
                            if (cAlpha != null) {
                                // CRITICAL: For AtomElementColoringStrategy, we need to use
                                // the strategy's getColor method which handles element-based indexing

                                if (strategy instanceof AtomElementColoringStrategy) {
                                    // Use the strategy's getColor method which properly handles
                                    // carbon coloring with the special offset
                                    AtomElementColoringStrategy atomStrategy = (AtomElementColoringStrategy) strategy;
                                    return atomStrategy.getColor(cAlpha, profile);
                                } else if (strategy instanceof AtomColoringStrategy) {
                                    // For other atom strategies, use the atom-based method
                                    AtomColoringStrategy atomStrategy = (AtomColoringStrategy) strategy;
                                    return atomStrategy.getColor(cAlpha, profile);
                                } else {
                                    // Fallback: For element-based coloring, use element type as index
                                    byte elementByte = cAlpha.getElement();

                                    // Check if carbon coloring is enabled
                                    if (elementByte == 6 && ColorsOptionsPanelController.getColorCarbons()) {
                                        // Use the special carbon color index
                                        int structureId = struct.getId();
                                        int carbonColorIndex = 1000 + structureId; // COLORED_CARBON_ELEMENT_OFFSET
                                        return profile.getColor(carbonColorIndex);
                                    } else {
                                        // Use element type as index
                                        return profile.getColor(elementByte);
                                    }
                                }
                            }
                        }
                    }
                    // Only check first chain
                    break;
                }
            }
        } catch (Exception e) {
            LOG_FLUCTS.debug("Error getting atom color: " + e.getMessage());
        }

        return null;
    }

    // Simplified residue color method - just get the first residue's color
    private Color getFirstResidueColor(Structure struct, ColorProfile profile) {
        try {
            List<Chain> chains = struct.getChains();
            if (!chains.isEmpty()) {
                Chain firstChain = chains.get(0);
                List<Residue> residues = firstChain.getResidues();
                for (Residue res : residues) {
                    if (res.isAminoAcid() && !res.isSolvent()) {
                        // Get the color for this residue from the profile
                        int resIndex = res.getId();
                        Color resColor = profile.getColor(resIndex);

                        if (resColor != null) {
                            // This is the color assigned by the strategy
                            return resColor;
                        }
                    }
                }
            }
        } catch (Exception e) {
            LOG_FLUCTS.debug("Error getting residue color: " + e.getMessage());
        }

        return null;
    }

    // IMPROVED: Get uniform color that respects the actual color shown
    private Color getUniformColorFromProfile(ColorProfile profile, Structure struct) {
        try {
            ColoringStrategy strategy = profile.getColoringStrategy();
            if (strategy != null) {
                // For uniform coloring, get the actual uniform color
                // This should be the same color shown in the 3D view

                // Try getting from the strategy's stored color
                if (strategy instanceof StructureUniformColoringStrategy) {
                    // Get the uniform color for this structure
                    // Usually stored at index 0 or a special index
                    Color uniformColor = profile.getColor(0);
                    if (uniformColor != null && !uniformColor.equals(Color.BLACK)) {
                        return uniformColor;
                    }
                }

                // Try getting from active scheme
                ColorScheme activeScheme = profile.getActiveScheme();
                if (activeScheme != null) {
                    Map<Integer, Color> colors = activeScheme.getColors();
                    if (colors != null && !colors.isEmpty()) {
                        return colors.values().iterator().next();
                    }
                }

                // Try getting from any stored color in the profile
                Map<Integer, Color> colors = profile.getColors(strategy);
                if (colors != null && !colors.isEmpty()) {
                    // Get the first non-black color
                    for (Color c : colors.values()) {
                        if (!c.equals(Color.BLACK)) {
                            return c;
                        }
                    }
                }
            }
        } catch (Exception e) {
            LOG_FLUCTS.debug("Could not get uniform color: " + e.getMessage());
        }

        // Fallback based on structure index for differentiation
        int structIndex = structureController.getStructures().indexOf(struct);
        return getDefaultColorForIndex(structIndex);
    }

    // Default color palette remains the same
    private Color getDefaultColorForIndex(int index) {
        Color[] palette = {
            new Color(31, 119, 180), // Blue
            new Color(255, 127, 14), // Orange  
            new Color(44, 160, 44), // Green
            new Color(214, 39, 40), // Red
            new Color(148, 103, 189), // Purple
            new Color(140, 86, 75), // Brown
            new Color(227, 119, 194), // Pink
            new Color(127, 127, 127), // Gray
            new Color(188, 189, 34), // Olive
            new Color(23, 190, 207) // Cyan
        };
        return palette[Math.abs(index) % palette.length];
    }

    private void createData(Structure structure, Boolean isActiveModeChange) {
        if (controller.getActiveChainFluctuationsListByStruct(structure) != null) {

            // Create cache key for current state
            List<Chain> activeChains = controller.getActiveChainFluctuationsListByStruct(structure);
            SeriesCacheKey currentKey = new SeriesCacheKey(structure, activeChains);

            // LOG the current state FIRST
            LOG_FLUCTS.info("Creating data for structure: " + structure.getName()
                    + " with current key: " + currentKey.toString());

            if (seriesByStruct.get(structure) == null) {
                // No cached data exists
                LOG_FLUCTS.info("No cached series exists - computing fresh data");
                computeSeriesData(structure);
                currentSeriesCacheKeyByStruct.put(structure, currentKey);
            } else {
                // Check if cached data is valid for current chain selection
                SeriesCacheKey cachedKey = currentSeriesCacheKeyByStruct.get(structure);
                boolean cacheValid = cachedKey != null && cachedKey.equals(currentKey);

                // LOG the cache comparison
                LOG_FLUCTS.info("Cache comparison - cached key: "
                        + (cachedKey != null ? cachedKey.toString() : "none")
                        + ", current key: " + currentKey.toString()
                        + ", cache valid: " + cacheValid);

                boolean shouldReuseData = cacheValid
                        && !isActiveModeChange
                        && !comparativeHasBeenChangedByStruct.getOrDefault(structure, false)
                        && !alignmentToggleHasBeenChangedByStruct.getOrDefault(structure, false)
                        && !chainFluctuationsHasBeenChangedByStruct.getOrDefault(structure, false);

                if (shouldReuseData || isWorkspaceLoading) {
                    LOG_FLUCTS.info("Reusing cached series data for: " + structure.getName());

                    // Add existing series to mainCollection
                    for (Map.Entry<Long, XYSeries> seriesMapEntry : seriesByStruct.get(structure)) {
                        if (seriesMapEntry != null && seriesMapEntry.getValue() != null) {
                            // Check if series is already in collection to avoid duplicates
                            boolean alreadyExists = false;
                            for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                                if (mainCollection.getSeries(i).getKey().equals(seriesMapEntry.getValue().getKey())) {
                                    alreadyExists = true;
                                    break;
                                }
                            }
                            if (!alreadyExists) {
                                mainCollection.addSeries(seriesMapEntry.getValue());
                            }
                        }
                    }
                    LOG_FLUCTS.debug("Reused existing series data for structure: " + structure.getName()
                            + " with cache key: " + currentKey);
                } else {
                    // Cache invalid - recompute
                    if (!cacheValid) {
                        LOG_FLUCTS.info("Cache INVALIDATED - recomputing series data");
                    } else {
                        LOG_FLUCTS.info("Flags changed - recomputing series data");
                    }
                    computeSeriesData(structure);
                    currentSeriesCacheKeyByStruct.put(structure, currentKey);

                    // Reset flags after recomputation
                    comparativeHasBeenChangedByStruct.put(structure, false);
                    alignmentToggleHasBeenChangedByStruct.put(structure, false);
                    chainFluctuationsHasBeenChangedByStruct.put(structure, false);
                }
            }
        }
    }

    private void createDataComparative(Structure structure, Boolean isActiveModeChange, String residuesWithGaps) {
        if (controller.getActiveChainFluctuationsListByStruct(structure) != null) {

            // Create cache key for current state
            List<Chain> activeChains = controller.getActiveChainFluctuationsListByStruct(structure);
            SeriesCacheKey currentKey = new SeriesCacheKey(structure, activeChains);

            if (seriesByStruct.get(structure) == null) {
                // No cached data exists - compute fresh
                LOG_FLUCTS.debug("No cached comparative series data for structure: " + structure.getName()
                        + ", computing with cache key: " + currentKey);
                computeSeriesDataComparative(structure, residuesWithGaps);
                currentSeriesCacheKeyByStruct.put(structure, currentKey);
            } else {
                // Check if cached data is valid for current chain selection
                SeriesCacheKey cachedKey = currentSeriesCacheKeyByStruct.get(structure);
                boolean cacheValid = cachedKey != null && cachedKey.equals(currentKey);

                // For comparative mode, also check alignment and comparative flags
                boolean shouldReuseData = cacheValid
                        && !isActiveModeChange
                        && !comparativeHasBeenChangedByStruct.getOrDefault(structure, false)
                        && !alignmentToggleHasBeenChangedByStruct.getOrDefault(structure, false)
                        && !chainFluctuationsHasBeenChangedByStruct.getOrDefault(structure, false);

                // During workspace loading or when cache is valid, reuse existing data
                if (shouldReuseData || isWorkspaceLoading) {
                    // Reuse existing series
                    for (Map.Entry<Long, XYSeries> seriesMapEntry : seriesByStruct.get(structure)) {
                        if (seriesMapEntry != null && seriesMapEntry.getValue() != null) {
                            // Check if series is already in collection to avoid duplicates
                            boolean alreadyExists = false;
                            for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                                if (mainCollection.getSeries(i).getKey().equals(seriesMapEntry.getValue().getKey())) {
                                    alreadyExists = true;
                                    break;
                                }
                            }
                            if (!alreadyExists) {
                                mainCollection.addSeries(seriesMapEntry.getValue());
                            }
                        }
                    }
                    LOG_FLUCTS.debug("Reused existing comparative series data for structure: " + structure.getName()
                            + " with cache key: " + currentKey);
                } else {
                    // Cache invalid - recompute
                    if (!cacheValid) {
                        LOG_FLUCTS.info("Comparative cache invalidated for " + structure.getName()
                                + ": cached key=" + (cachedKey != null ? cachedKey.toString() : "none")
                                + ", current key=" + currentKey.toString());
                    }
                    computeSeriesDataComparative(structure, residuesWithGaps);
                    currentSeriesCacheKeyByStruct.put(structure, currentKey);

                    // Reset flags after recomputation
                    comparativeHasBeenChangedByStruct.put(structure, false);
                    alignmentToggleHasBeenChangedByStruct.put(structure, false);
                    chainFluctuationsHasBeenChangedByStruct.put(structure, false);
                }
            }
        }
    }

    private void computeSeriesDataComparative(Structure structure, String alignedResidues) {
        int residueIndex = 0;
        ArrayList<Map.Entry<Long, XYSeries>> seriesList = new ArrayList<>();

        // Pause notifications to improve performance
        mainCollection.setNotify(false);

        for (Chain chain : controller.getActiveChainFluctuationsListByStruct(structure)) {
            if (chain == null) {
                continue;
            }

            // 1. Get a guaranteed unique key for the FIRST series segment.
            long currentSeriesKey = getUniqueMainSeriesKey();
            XYSeries series = new XYSeries(currentSeriesKey);

            // IMPORTANT: Track chain for initial segment
            seriesKeyToChain.put(currentSeriesKey, chain);

            List<Residue> chainResidues = chain.getResidues();
            int chainResidueIndex = 0;
            List<Map.Entry<Integer, Residue>> listIntResEntry = new ArrayList<>();

            for (int i = 0; i < alignedResidues.length(); i++) {
                char alignedResidue = alignedResidues.charAt(i);

                if (chainResidueIndex < chainResidues.size()) {
                    Residue residue = chainResidues.get(chainResidueIndex);

                    if (residue.isAminoAcid()
                            && !residue.isSolvent()
                            && residue.getStructure().equals(structure)
                            && residue.getType().getShortcut().charAt(0) == alignedResidue) {

                        // Add data point for this residue
                        double value = controller.getFluctuationByStruct(structure, residue);
                        double xValue = residueIndex;
                        double yValue = value;
                        series.add(xValue, yValue);

                        // Log first 3 points being added
                        if (series.getItemCount() <= 3) {
                            LOG_FLUCTS.info("CHART ADD COMPARATIVE [" + structure.getName()
                                    + ", chain=" + chain.getIdentifier()
                                    + "]: point #" + series.getItemCount()
                                    + ", x=" + xValue + ", y=" + yValue);
                        }

                        // store the Residue object for its given alignmentIndex!
                        alignedResdiuesByAlignmentIndex.put(residue, i);

                        listIntResEntry.add(new SimpleEntry<>(residueIndex, residue));
                        chainResidueIndex++;
                    } else if (alignedResidue == '-') {
                        // 2. Logic for handling a gap.
                        // If the current series has data, add it to our collections.
                        if (!series.isEmpty()) {
                            seriesList.add(new SimpleEntry<>(currentSeriesKey, series));
                            mainCollection.addSeries(series);
                        }

                        // 3. ALWAYS get a new, guaranteed unique key for the next segment.
                        currentSeriesKey = getUniqueMainSeriesKey();
                        series = new XYSeries(currentSeriesKey);

                        // IMPORTANT: Track chain for new segment
                        seriesKeyToChain.put(currentSeriesKey, chain);
                    }
                }
                residueIndex++;
            }
            mappingResidueSequResidueIndexComparativeByStruct.put(structure, listIntResEntry);

            // 4. After the loop, add the final series segment if it has data.
            if (!series.isEmpty()) {
                // Log series bounds BEFORE adding to collection
                LOG_FLUCTS.info("SERIES COMPLETE COMPARATIVE: structure=" + structure.getName()
                        + ", chain=" + chain.getIdentifier()
                        + ", key=" + currentSeriesKey
                        + ", itemCount=" + series.getItemCount()
                        + ", minY=" + series.getMinY()
                        + ", maxY=" + series.getMaxY());

                seriesList.add(new SimpleEntry<>(currentSeriesKey, series));
                mainCollection.addSeries(series);
            }
        }

        seriesByStruct.put(structure, seriesList);

        // Resume notifications after all updates
        mainCollection.setNotify(true);
    }

    private final Set<Long> usedMainSeriesKeys = Collections.newSetFromMap(new ConcurrentHashMap<>());

    // Method to get a unique key for main series
    private long getUniqueMainSeriesKey() {
        long key = seriesKeyGenerator.getAndIncrement();

        // Check if key is already used
        while (!usedMainSeriesKeys.add(key)) {
            key = seriesKeyGenerator.getAndIncrement();
        }

        return key;
    }

    // Method to clear main series keys
    private void clearMainSeriesKeys() {
        usedMainSeriesKeys.clear();
    }

    // Modified computeSeriesData method
    private synchronized void computeSeriesData(Structure structure) {
        if (controller.getFluctuationsComputationCompleteByStruct(structure) == null
                || !controller.getFluctuationsComputationCompleteByStruct(structure)) {
            LOG_FLUCTS.info("Fluctuations not ready for structure: " + structure.getName());
            return;
        }

        // Get active chain fluctuations list with null check
        List<Chain> activeChainFluctuationsList = controller.getActiveChainFluctuationsListByStruct(structure);

        // If null, try to recover by checking if we can set it from available data
        if (activeChainFluctuationsList == null || activeChainFluctuationsList.isEmpty()) {
            LOG_FLUCTS.warn("Active chain fluctuations list is null/empty for structure: " + structure.getName());

            // Try to recover by checking tempComputedForChainList
            List<String> tempComputedChains = controller.getTempComputedForChainListByStruct(structure);
            if (tempComputedChains != null && !tempComputedChains.isEmpty()) {
                LOG_FLUCTS.info("Attempting to recover active chain list from tempComputedForChainList");
                List<Chain> structChains = structure.getChains().stream()
                        .filter(c -> tempComputedChains.contains(c.getIdentifier()))
                        .collect(Collectors.toList());

                if (!structChains.isEmpty()) {
                    // Set it if we can recover
                    controller.setActiveChainFluctuationsListByStruct(structure, structChains, false);
                    activeChainFluctuationsList = structChains;
                    LOG_FLUCTS.info("Recovered active chain list with " + structChains.size() + " chains");
                } else {
                    LOG_FLUCTS.error("Cannot recover active chain list - no matching chains found");
                    return;
                }
            } else {
                LOG_FLUCTS.error("Cannot recover active chain list - tempComputedForChainList is null/empty");
                return;
            }
        }

        int offset = 0;
        ArrayList<Map.Entry<Long, XYSeries>> seriesList = new ArrayList<>();
        List<XYSeries> seriesToAdd = new ArrayList<>();

        try {
            for (Chain chain : activeChainFluctuationsList) {
                if (chain == null) {
                    continue;
                }

                // Get a unique key using our safe method
                long uniqueKey = getUniqueMainSeriesKey();
                XYSeries series = new XYSeries(uniqueKey);

                // IMPORTANT: Track which chain this series belongs to
                seriesKeyToChain.put(uniqueKey, chain);

                int lastSequenceNumber = 0;
                for (Residue residue : chain.getResidues()) {
                    if (residue.isAminoAcid()
                            && !residue.isSolvent()
                            && residue.getStructure().equals(structure)) {
                        double value = 0d;
                        try {
                            value = controller.getFluctuationByStruct(structure, residue);
                        } catch (Exception ex) {
                            LOG_FLUCTS.error("Exception while calling getFluctuationByStruct for Struct: "
                                    + structure.getName(), ex);
                        }
                        double xValue = residue.getSequenceNumber() + offset;
                        double yValue = value;
                        series.add(xValue, yValue);

                        // Log first 3 points being added
                        if (series.getItemCount() <= 3) {
                            LOG_FLUCTS.info("CHART ADD [" + structure.getName() + ", chain=" + chain.getIdentifier()
                                    + "]: point #" + series.getItemCount()
                                    + ", x=" + xValue + ", y=" + yValue);
                        }
                        lastSequenceNumber = residue.getSequenceNumber();
                    }
                }

                // Only add non-empty series
                if (!series.isEmpty()) {
                    // Log series bounds BEFORE adding to collection
                    LOG_FLUCTS.info("SERIES COMPLETE: structure=" + structure.getName()
                            + ", chain=" + chain.getIdentifier()
                            + ", key=" + uniqueKey
                            + ", itemCount=" + series.getItemCount()
                            + ", minY=" + series.getMinY()
                            + ", maxY=" + series.getMaxY());

                    // Store the series with its key
                    seriesList.add(new SimpleEntry<>(uniqueKey, series));
                    seriesToAdd.add(series);
                }

                offset += lastSequenceNumber; // Update the offset for the next chain
            }

            // Add all series to mainCollection synchronously
            synchronized (mainCollectionLock) {
                // Check for duplicates before adding
                for (XYSeries series : seriesToAdd) {
                    boolean isDuplicate = false;
                    for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                        if (mainCollection.getSeries(i).getKey().equals(series.getKey())) {
                            LOG_FLUCTS.warn("Skipping addition of duplicate series key: " + series.getKey());
                            isDuplicate = true;
                            break;
                        }
                    }

                    if (!isDuplicate) {
                        if (series.getItemCount() == 0) {
                            // Skip adding empty series to prevent JFreeChart errors
                            LOG_FLUCTS.error("Skipping empty series for structure: "
                                    + (structure != null ? structure.getName() : "null"));
                            return;
                        }

                        try {
                            mainCollection.addSeries(series);
                        } catch (IllegalArgumentException e) {
                            LOG_FLUCTS.error("Failed to add series to mainCollection with key "
                                    + series.getKey(), e);
                        }
                    }
                }
            }

            // Update seriesByStruct with the new series list
            if (!seriesList.isEmpty()) {
                seriesByStruct.put(structure, seriesList);
            }

        } catch (Exception e) {
            LOG_FLUCTS.error("Error in computeSeriesData for structure: " + structure.getName(), e);
        }
    }

    /**
     * Recomputes selection visualization series for the chart. Thread-safe
     * implementation that handles key collisions.
     */
    private void recomputeSelections() {
        // Skip if workspace is loading and fluctuations aren't ready
        if (isWorkspaceLoading && !fluctuationsReady) {
            LOG_FLUCTS.debug("Skipping selection recomputation - waiting for fluctuations");
            return;
        }

        // Protect against reentrant calls
        if (isRecomputingSelections) {
            LOG_FLUCTS.info("Skipping reentrant recomputeSelections call");
            return;
        }

        isRecomputingSelections = true;
        try {
            // Check for and repair corrupted state
            boolean wasRepaired = validateAndRepairCollectionState();
            if (wasRepaired) {
                LOG_FLUCTS.info("Collection state was repaired, continuing with recomputation");
            }

            Structure structure = getActiveStructure();
            if (structure != null) {
                Map<NMA, Map<Residue, Double>> fluctMap = nmaController.getFluctMapRawByMode(structure);
                if (fluctMap == null || fluctMap.isEmpty()) {
                    LOG_FLUCTS.debug("No fluctuation data available for structure, skipping selection recomputation");
                    return;
                }
            }

            // Clear the collection
            synchronized (selectedCollectionLock) {
                if (selectedCollection.getSeriesCount() > 0) {
                    selectedCollection.removeAllSeries();
                    resetSelectionKeys();
                }
            }

            if (structure == null) {
                return;
            }

            XYPlot plot = (XYPlot) getChart().getPlot();
            XYLineAndShapeRenderer selectionRenderer = (XYLineAndShapeRenderer) plot.getRenderer(1);

            // Process each selection outside the synchronized block
            List<ProcessedSeries> processedSeries = processAllSelections(structure);

            // Add all series to the collection in a synchronized block
            synchronized (selectedCollectionLock) {
                for (ProcessedSeries ps : processedSeries) {
                    if (addSeriesToSelectionCollection(ps.series)) {
                        int seriesIndex = selectedCollection.getSeriesCount() - 1;
                        selectionRenderer.setSeriesPaint(seriesIndex, ps.color.toColor());
                        selectionRenderer.setSeriesShape(seriesIndex, ps.shape);
                    }
                }
            }

        } catch (Exception e) {
            LOG_FLUCTS.error("Error in recomputeSelections", e);
        } finally {
            isRecomputingSelections = false;
        }
    }

    @Override
    public void onWorkspaceSaveStarted() {

    }

    @Override
    public void onWorkspaceSaveFinished() {

    }

    @Override
    public void onWorkspaceLoadStarted() {
        isWorkspaceLoading = true;
        fluctuationsReady = false;

        resetAllState();
    }

    @Override
    public void onWorkspaceLoadFinished() {
        isWorkspaceLoading = false;
        // Don't recompute yet - wait for fluctuations to be ready
    }

    @Override
    public void nmaBatchProcessingComplete() {
        recomputeDataset(true);
    }

    @Override
    public void colorableAdded(Colorable colorable) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void colorableRemoved(Colorable colorable) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void activeColorableChanged(Colorable colorable) {
        // Recompute when active colorable changes
        if (!isWorkspaceLoading) {
            SwingUtilities.invokeLater(() -> recomputeDataset(false));
        }
    }

    @Override
    public void coloringChanged(ColoringGlobalType type) {
        // Recompute dataset when coloring changes
        if (!isWorkspaceLoading
                && (type == ColoringGlobalType.SELECTION || type == ColoringGlobalType.STRUCTURE)) {
            SwingUtilities.invokeLater(() -> recomputeDataset(false));
        }
    }

    @Override
    public void coloringGroupRegistered() {
        throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    /**
     * Helper class to store a processed series with its rendering properties
     */
    private static class ProcessedSeries {

        final XYSeries series;
        final Color color;
        final Shape shape;

        ProcessedSeries(XYSeries series, Color color, Shape shape) {
            this.series = series;
            this.color = color;
            this.shape = shape;
        }
    }

    /**
     * Process all selections and create series with rendering properties
     *
     * @param structure The active structure
     * @return List of processed series with rendering properties
     */
    private List<ProcessedSeries> processAllSelections(Structure structure) {
        List<ProcessedSeries> result = new ArrayList<>();

        for (GlobalSelection selection : selectionController.getActiveSelections()) {
            try {
                // Process based on mode
                if (!controller.isComparativeModeFlucts) {
                    List<ProcessedSeries> nonComparativeSeries = processNonComparativeSelection(
                            structure, selection);
                    result.addAll(nonComparativeSeries);
                } else if (!controller.isStructuralAlignmentToggle) {
                    List<ProcessedSeries> comparativeNonAlignedSeries = processComparativeNonAlignedSelection(
                            selection);
                    result.addAll(comparativeNonAlignedSeries);
                } else if (controller.isStructuralAlignmentToggle) {
                    List<ProcessedSeries> comparativeAlignedSeries = processComparativeAlignedSelection(
                            structure, selection);
                    result.addAll(comparativeAlignedSeries);
                }
            } catch (Exception e) {
                LOG_FLUCTS.error("Error processing selection: " + selection.getName(), e);
            }
        }

        return result;
    }

    /**
     * Process a selection in non-comparative mode
     *
     * @param structure The active structure
     * @param selection The global selection to process
     * @return List of processed series with rendering properties
     */
    private List<ProcessedSeries> processNonComparativeSelection(Structure structure,
            GlobalSelection selection) {

        List<ProcessedSeries> result = new ArrayList<>();

        // Get chains from the selection
        Map<String, Chain> chainMap = selection.getResidues().stream()
                .map(r -> r.getChain())
                .collect(Collectors.toMap(
                        chain -> chain.getStructure().getId() + "-" + chain.getId(),
                        Function.identity(),
                        (existing, replacement) -> existing));

        List<Chain> uniqueChainList = new ArrayList<>(chainMap.values());

        // Check if we have the necessary data
        if (selection.getStructureSelections().containsKey(structure)) {
            List<Residue> residuesFromStructureSelections = selection.getStructureSelections()
                    .get(structure).getResidues().stream()
                    .filter(r -> r.isAminoAcid() && !r.isSolvent())
                    .collect(Collectors.toList());

            if (!residuesFromStructureSelections.isEmpty()
                    && controller.getActiveChainFluctuationsListByStruct(structure) != null
                    && controller.getActiveChainFluctuationsListByStruct(structure)
                            .containsAll(uniqueChainList)) {

                // Create a series with a unique key
                int uniqueKey = getUniqueSelectionKey();
                XYSeries series = new XYSeries(uniqueKey);

                // Add data points
                for (Residue residue : residuesFromStructureSelections) {
                    if (residue.getStructure() == structure) {
                        try {
                            double fluctuation = controller.getFluctuationByStruct(structure, residue);
                            series.add(residue.getSequenceNumber(), fluctuation);
                        } catch (Exception e) {
                            LOG_FLUCTS.error("Error getting fluctuation for residue: "
                                    + residue.getSequenceNumber(), e);
                        }
                    }
                }

                // Only add non-empty series
                if (!series.isEmpty()) {
                    // Get rendering properties
                    ColoringStrategy uniform = selectionColorController.getColoringStrategy(
                            SelectionColorController.getDefault().UNIFORM_COLORING_TYPE,
                            SelectionUniformColoringStrategy.NAME);
                    ColorProfile profile = selectionColorController.getColorProfile(
                            SelectionColoringGroup.ATOMS_AND_BONDS, selection);
                    Color color = uniform.getColor(selection.getId(), profile);
                    Shape shape = ShapeUtilities.createDiamond(3f);

                    result.add(new ProcessedSeries(series, color, shape));
                }
            }
        }

        return result;
    }

    /**
     * Process a selection in comparative non-aligned mode
     *
     * @param selection The global selection to process
     * @return List of processed series with rendering properties
     */
    private List<ProcessedSeries> processComparativeNonAlignedSelection(GlobalSelection selection) {
        List<ProcessedSeries> result = new ArrayList<>();

        // Get chains from selection
        Map<String, Chain> chainMap = selection.getResidues().stream()
                .map(r -> r.getChain())
                .collect(Collectors.toMap(
                        chain -> chain.getStructure().getId() + "-" + chain.getId(),
                        Function.identity(),
                        (existing, replacement) -> existing));

        List<Chain> uniqueChainList = new ArrayList<>(chainMap.values());

        // Process each structure
        for (Structure struct : structureController.getStructures()) {
            if (!selection.getResidues().isEmpty()
                    && controller.getActiveChainFluctuationsListByStruct(struct) != null
                    && uniqueChainList.stream().anyMatch(
                            controller.getActiveChainFluctuationsListByStruct(struct)::contains)) {

                // Get structure-specific residues
                List<Residue> residuesStuctureSelectionsAllStructs = Collections.emptyList();
                if (selection.getStructureSelections().containsKey(struct)) {
                    residuesStuctureSelectionsAllStructs = selection.getStructureSelections()
                            .get(struct).getResidues().stream()
                            .filter(r -> r.isAminoAcid() && !r.isSolvent())
                            .collect(Collectors.toList());
                }

                // Create series with unique key
                int uniqueKey = getUniqueSelectionKey();
                XYSeries series = new XYSeries(uniqueKey);

                // Add data points
                for (Residue residue : residuesStuctureSelectionsAllStructs) {
                    try {
                        double fluctuation = controller.getFluctuationByStruct(struct, residue);
                        series.add(residue.getSequenceNumber(), fluctuation);
                    } catch (Exception e) {
                        LOG_FLUCTS.error("Error getting fluctuation for residue: "
                                + residue.getSequenceNumber(), e);
                    }
                }

                // Only add non-empty series
                if (!series.isEmpty()) {
                    // Get rendering properties
                    ColoringStrategy uniform = selectionColorController.getColoringStrategy(
                            SelectionColorController.getDefault().UNIFORM_COLORING_TYPE,
                            SelectionUniformColoringStrategy.NAME);
                    ColorProfile profile = selectionColorController.getColorProfile(
                            SelectionColoringGroup.ATOMS_AND_BONDS, selection);
                    Color color = uniform.getColor(selection.getId(), profile);
                    Shape shape = LINE_CHART_SHAPES[result.size() % LINE_CHART_SHAPES.length];

                    result.add(new ProcessedSeries(series, color, shape));
                }
            }
        }

        return result;
    }

    /**
     * Process a selection in comparative aligned mode
     *
     * @param structure The active structure
     * @param selection The global selection to process
     * @return List of processed series with rendering properties
     */
    private List<ProcessedSeries> processComparativeAlignedSelection(Structure structure,
            GlobalSelection selection) {

        List<ProcessedSeries> result = new ArrayList<>();

        // Get chains from selection
        Map<String, Chain> chainMap = selection.getResidues().stream()
                .map(r -> r.getChain())
                .collect(Collectors.toMap(
                        chain -> chain.getStructure().getId() + "-" + chain.getId(),
                        Function.identity(),
                        (existing, replacement) -> existing));

        List<Chain> uniqueChainList = new ArrayList<>(chainMap.values());

        // Process each structure
        for (Structure struct : structureController.getStructures()) {
            if (!selection.getResidues().isEmpty()
                    && controller.getActiveChainFluctuationsListByStruct(struct) != null
                    && uniqueChainList.stream().anyMatch(
                            controller.getActiveChainFluctuationsListByStruct(struct)::contains)) {

                // Get structure-specific residues
                List<Residue> residuesStuctureSelectionsAllStructs = Collections.emptyList();
                if (selection.getStructureSelections().containsKey(struct)) {
                    residuesStuctureSelectionsAllStructs = selection.getStructureSelections()
                            .get(struct).getResidues().stream()
                            .filter(r -> r.isAminoAcid() && !r.isSolvent())
                            .collect(Collectors.toList());
                }

                // Get a unique key for the series
                int uniqueKey = getUniqueSelectionKey();
                XYSeries series = new XYSeries(uniqueKey);

                // Special handling for comparative aligned mode
                if (structure != null && seriesByStruct.get(structure) != null) {
                    int structureSelectedIndex = structureController.getStructures().indexOf(structure);
                    if (structureSelectedIndex >= 0) {
                        // Process residues using alignment mapping
                        for (Residue residue : residuesStuctureSelectionsAllStructs) {
                            AtomicInteger sequencAtomic = new AtomicInteger(residue.getSequenceNumber());
                            Map<Structure, List<Map.Entry<Integer, Residue>>> mappingMap
                                    = mappingResidueSequResidueIndexComparativeByStruct;

                            if (mappingMap.containsKey(struct)) {
                                Optional<Integer> residueOpt = mappingMap.get(struct).parallelStream()
                                        .filter(mapEntry -> Integer.valueOf(mapEntry.getValue()
                                        .getSequenceNumber()).equals(sequencAtomic.get()))
                                        .map(mapEntry -> mapEntry.getKey())
                                        .findFirst();

                                if (residueOpt.isPresent()) {
                                    try {
                                        double fluctuation = controller.getFluctuationByStruct(
                                                struct, residue);
                                        series.add(residueOpt.get().intValue(), fluctuation);
                                    } catch (Exception e) {
                                        LOG_FLUCTS.error("Error getting fluctuation for residue: "
                                                + residue.getSequenceNumber(), e);
                                    }
                                }
                            }
                        }
                    }
                }

                // Only add non-empty series
                if (!series.isEmpty()) {
                    // Get rendering properties
                    ColoringStrategy uniform = selectionColorController.getColoringStrategy(
                            SelectionColorController.getDefault().UNIFORM_COLORING_TYPE,
                            SelectionUniformColoringStrategy.NAME);
                    ColorProfile profile = selectionColorController.getColorProfile(
                            SelectionColoringGroup.ATOMS_AND_BONDS, selection);
                    Color color = uniform.getColor(selection.getId(), profile);
                    Shape shape = LINE_CHART_SHAPES[result.size() % LINE_CHART_SHAPES.length];

                    result.add(new ProcessedSeries(series, color, shape));
                }
            }
        }

        return result;
    }

    private Structure getActiveStructure() {
        if (structureController.getActiveStructureCount() == 1) {
            return controller.getSelectedStructure();
        } else if (structureController.getActiveStructureCount() > 1) {
            return controller.getPreviousStructure();
        }
        return null;
    }

    @Override
    public void paintComponent(@NonNull Graphics g) {
        Graphics2D g2d = (Graphics2D) g;
        super.paintComponent(g);

        ColoringStrategy uniform = null;
        if (selectionColorController != null
                && selectionColorController.getColoringStrategy(selectionColorController.UNIFORM_COLORING_TYPE, SelectionUniformColoringStrategy.NAME) != null) {
            uniform = selectionColorController.getColoringStrategy(selectionColorController.UNIFORM_COLORING_TYPE, SelectionUniformColoringStrategy.NAME);
        }

        if (this.getChartRenderingInfo().getPlotInfo().getPlotArea() != null) {
            Structure structure = getActiveStructure();

            Rectangle2D area = this.getChartRenderingInfo().getPlotInfo().getPlotArea().getBounds();

            // Get the chart panel's insets
            Insets chartInsets = this.getInsets();

            MyXYPlot plot = (MyXYPlot) this.getChart().getPlot();
            RectangleInsets axisOffset = plot.getAxisOffset();

            // Updates the area excluding the legend.
            Rectangle2D dataArea = new Rectangle2D.Double(
                    area.getX() + chartInsets.left + axisOffset.getLeft(),
                    area.getY() + chartInsets.top,
                    area.getWidth() - (chartInsets.left + chartInsets.right + axisOffset.getLeft() + axisOffset.getRight()),
                    area.getHeight() - (chartInsets.top + chartInsets.bottom + axisOffset.getTop() + axisOffset.getBottom())
            );

            AxisSpace space = plot.myCalculateAxisSpace(g2d, area);
            Rectangle2D dataArea2 = space.shrink(area, null);
            plot.getAxisOffset().trim(dataArea2);

            dataArea2 = plot.integerise(dataArea2);

            // DONE : set it back at the end to avoid any confusion later
            Rectangle clipBounds = g2d.getClipBounds();

            dataArea2.setRect(dataArea2.getX(), dataArea2.getY(), dataArea2.getWidth(), dataArea2.getHeight() + 3);

            g2d.clip(dataArea2); // like a mask

            ValueAxis domainAxis = plot.getDomainAxis();
            double axisLowerBound = domainAxis.getLowerBound();
            double axisUpperBound = domainAxis.getUpperBound();

            List ticks = domainAxis.refreshTicks(g2d, new AxisState(), dataArea, RectangleEdge.BOTTOM);
            int numberOfTicks = ticks.size();
            double domainAxisLength = domainAxis.valueToJava2D(axisUpperBound, dataArea, RectangleEdge.BOTTOM) - domainAxis.valueToJava2D(axisLowerBound, dataArea, RectangleEdge.BOTTOM);
            double spaceX = domainAxisLength / (numberOfTicks - 1);

            g2d.setStroke(new BasicStroke(5.0f));

            for (GlobalSelection selection1 : selectionController.getActiveSelections()) {
                if (selection1.isEmpty()) {
                    continue;
                }
                ColorProfile profile = selectionColorController.getColorProfile(SelectionColoringGroup.ATOMS_AND_BONDS, selection1);
                Color color1 = null;
                if (uniform != null) {
                    color1 = uniform.getColor(selection1.getId(), profile);
                }

                Set<ResidueSequence> sequences1 = null;

                /**
                 * NOT Comparative mode Fluctuations
                 *
                 */
                if (!controller.isComparativeModeFlucts) {
                    // Only the first selected structure will be taken into account if several are selected
                    Boolean isInitialDrawSelection = null;
                    Set<Residue> selectedRes = selectionController.getActiveSelections().stream()
                            .flatMap(m -> m.getResidues().stream())
                            .collect(Collectors.toSet());
                    isInitialDrawSelection = selectedRes.stream().anyMatch(p -> p.getStructure().equals(structure));

                    if (selectionController.getStructureSelections(structure) != null
                            && !selectionController.getStructureSelections(structure).isEmpty()
                            && isInitialDrawSelection) {

                        Set<Structure> residuesStructures = selection1.getResidues().stream().map(x -> x.getChain().getStructure()).collect(Collectors.toSet());

                        if (residuesStructures.size() == 1) {
                            if (residuesStructures.iterator().next().equals(structure)) {
                                Set<Residue> structureResidues = selection1.getResidues().stream().filter(r
                                        -> r.isAminoAcid() && !r.isSolvent()
                                ).collect(Collectors.toSet());
                                sequences1 = getSequences(structureResidues, this::calculateResidueId);
                                drawSelectionCases(sequences1, dataArea, g2d, color1, spaceX);
                            }
                        } else {
                            // the selection is one selection across multiple structures
                            if (structure != null) { // there is a selectedStructure
                                Set<Residue> structureResidues = selection1.getResidues().stream().filter(r
                                        -> r.getChain().getStructure().equals(structure)
                                        && r.isAminoAcid() && !r.isSolvent()
                                ).collect(Collectors.toSet());
                                sequences1 = getSequences(structureResidues, this::calculateResidueId);
                                drawSelectionCases(sequences1, dataArea, g2d, color1, spaceX);
                            }
                        }
                    }
                    /**
                     * Comparative mode Fluctuations + NOT Structural Alignment
                     *
                     */
                } else {
                    /**
                     * TODO - Be careful, selection1 might have multiple
                     * residues but across structures / chains
                     *
                     * - Manage multiple selections (after New selection
                     * button))
                     */
                    // Comparative Mode Flucts + NOT Structure alignment

                    // Make sure we have all the residues selected from all the structures
                    Set<Residue> allStructResidues = structureController.getStructures().stream()
                            .flatMap(m -> selection1.getStructureSelections().get(m).getResidues().stream()
                            )
                            .collect(Collectors.toSet());
                    List<Residue> orderedResidues = new ArrayList<>(allStructResidues);

                    orderedResidues.sort(Comparator.comparing((Residue res) -> res.getChain().getIdentifier())
                            .thenComparingInt(res -> res.getSequenceNumber()));
                    if (!controller.isStructuralAlignmentToggle) {

                        int i = 0;
                        sequences1 = new HashSet<>();
                        if (!orderedResidues.isEmpty()) {
                            while (i < orderedResidues.size() && (!orderedResidues.get(i).isAminoAcid() || orderedResidues.get(i).isSolvent())) {
                                i++;
                            }

                            int startSeq = orderedResidues.get(i).getSequenceNumber();
                            int currentSeq = orderedResidues.get(i).getSequenceNumber();

                            for (i = i + 1; i < orderedResidues.size(); i++) {
                                if (orderedResidues.get(i).isAminoAcid() && !orderedResidues.get(i).isSolvent()) {

                                    int prevSeq = orderedResidues.get(i - 1).getSequenceNumber();
                                    currentSeq = orderedResidues.get(i).getSequenceNumber();
                                    if (currentSeq - prevSeq != 1) {
                                        sequences1.add(new ResidueSequence(startSeq, prevSeq));
                                        startSeq = currentSeq;
                                    }
                                }
                            }
                            sequences1.add(new ResidueSequence(startSeq, currentSeq));

                            if (selectionController.getActiveSelectionCount() == 1) {
                                for (ResidueSequence sequence : sequences1) {
                                    drawSelection(dataArea, g2d, sequence, color1, spaceX);
                                }
                            } else {                           // the selection is one selection across multiple structures
                                for (Structure struct : structureController.getStructures()) {
                                    Set<Residue> structureResidues = selection1.getResidues().stream().filter(r
                                            -> r.getChain().getStructure().equals(struct)).collect(Collectors.toSet());
                                    sequences1 = getSequences(structureResidues, this::calculateResidueIdMultipleSection);
                                    drawSelectionCases(sequences1, dataArea, g2d, color1, spaceX);
                                }
                            }

                        }
                        /**
                         * Comparative mode Fluctuations + Structure Alignment
                         * Alignment Index starts at 0
                         */
                    } else {
                        int i = 0;
                        sequences1 = new HashSet<>();
                        if (!orderedResidues.isEmpty()) {
                            while (i < orderedResidues.size() && (!orderedResidues.get(i).isAminoAcid() || orderedResidues.get(i).isSolvent())) {
                                i++;
                            }

                            if (alignedResdiuesByAlignmentIndex.get(orderedResidues.get(i)) != null) {
                                int startSeq = alignedResdiuesByAlignmentIndex.get(orderedResidues.get(i));
                                int currentSeq = alignedResdiuesByAlignmentIndex.get(orderedResidues.get(i));

                                for (i = i + 1; i < orderedResidues.size(); i++) {
                                    if (orderedResidues.get(i).isAminoAcid() && !orderedResidues.get(i).isSolvent()) {

                                        if (alignedResdiuesByAlignmentIndex.get(orderedResidues.get(i - 1)) != null
                                                && alignedResdiuesByAlignmentIndex.get(orderedResidues.get(i)) != null) {
                                            int prevSeq = alignedResdiuesByAlignmentIndex.get(orderedResidues.get(i - 1));
                                            currentSeq = alignedResdiuesByAlignmentIndex.get(orderedResidues.get(i));
                                            if (currentSeq - prevSeq != 1) {
                                                sequences1.add(new ResidueSequence(startSeq, prevSeq));
                                                startSeq = currentSeq;
                                            }
                                        }
                                    }
                                }
                                sequences1.add(new ResidueSequence(startSeq, currentSeq));
                            }

                            drawSelectionCases(sequences1, dataArea, g2d, color1, spaceX);
                        }
                    }
                }
            }
            // restor the expected clip bounds (masking)
            g2d.clip(clipBounds);
        }
    }

    private void drawSelectionCases(Set<ResidueSequence> sequences1, Rectangle2D dataArea, Graphics2D g2d, Color color1, double spaceX) {
        if (selectionController.getActiveSelectionCount() == 1 && sequences1.size() == 1) {
            drawSelection(dataArea, g2d, sequences1.iterator().next(), color1, spaceX);
        } else if ((selectionController.getActiveSelectionCount() == 1 && sequences1.size() > 1)
                || (selectionController.getActiveSelectionCount() > 1)) {
            // one selection with multiple sequences OR multiple selections
            for (ResidueSequence sequence : sequences1) {
                drawSelection(dataArea, g2d, sequence, color1, spaceX);
            }
        }
    }

    private Residue findResidueCompModeStructures(Structure structure, int sequence1Bound) {
        Residue r = null;
        Set<Residue> resis = null;
        try {
            resis = structure.findResidues(String.valueOf(sequence1Bound));
        } catch (java.lang.NumberFormatException e) {
            log.error("Finding unique Residue from Fluctuations chart failed", e);
            return null;
        }
        if (resis.size() >= 1) {
            /**
             * Be careful with the tempComputedForChainList..get(0) gets only
             * the first chain for the modes (although Mustang works only with 1
             * chain)
             */
            Optional<Residue> rOpt = resis.stream().filter(res -> res.getChain().getIdentifier().equals(controller.getTempComputedForChainListByStruct(structure).get(0))).findFirst();
            if (rOpt.isPresent()) {
                r = rOpt.get();
            }
        }
        return r;
    }

    private void drawSelection(Rectangle2D dataArea, Graphics2D g2d, ResidueSequence sequence1, Color color1, double spaceX) {
        Set<Structure> structureActiveList = new HashSet<>(structureController.getStructures());
        List<Chain> testChainList = null;
        Residue residueSequence1Start = null;
        Residue residueSequence1End = null;
        int x1 = 0;
        int x2 = 0;
        XYPlot plot = (XYPlot) this.getChart().getPlot();
        ValueAxis domainAxis = plot.getDomainAxis();
        ValueAxis rangeAxis = plot.getRangeAxis();

        // Obtain the axis space for the domain and range axes
        AxisSpace domainAxisSpace = domainAxis.reserveSpace(g2d, plot, dataArea, RectangleEdge.BOTTOM, new AxisSpace());
        AxisSpace rangeAxisSpace = rangeAxis.reserveSpace(g2d, plot, dataArea, RectangleEdge.LEFT, new AxisSpace());

        // Create a new data area that ensures the correct position of the domain axis
        Rectangle2D adjustedDataArea = new Rectangle2D.Double(
                dataArea.getX() + rangeAxisSpace.getLeft(),
                dataArea.getY(),
                dataArea.getWidth() - rangeAxisSpace.getLeft() - rangeAxisSpace.getRight(),
                dataArea.getHeight() - domainAxisSpace.getTop() - domainAxisSpace.getBottom()
        );
        if (!controller.isComparativeModeFlucts) {
            // NOT Comparative Mode
            Structure structure = getActiveStructure();
            if (controller.getTempComputedForChainListByStruct(structure) != null
                    && !controller.getTempComputedForChainListByStruct(structure).isEmpty()
                    && structure.getChains().stream()
                            .map(c -> c.getIdentifier())
                            .collect(Collectors.toList())
                            .containsAll(controller.getTempComputedForChainListByStruct(structure))) {
                testChainList = new ArrayList<>(structure.getChains(new HashSet(controller.getTempComputedForChainListByStruct(structure))));

                residueSequence1Start = resolveUniqueResidue(structure, testChainList, sequence1.start);
                residueSequence1End = resolveUniqueResidue(structure, testChainList, sequence1.end);

                // Calculate the x-coordinates using the value-to-coordinate transformation of the domain axis
                x1 = (int) domainAxis.valueToJava2D(residueSequence1Start.getSequenceNumber(), adjustedDataArea, RectangleEdge.BOTTOM);
                x2 = (int) domainAxis.valueToJava2D(residueSequence1End.getSequenceNumber(), adjustedDataArea, RectangleEdge.BOTTOM);
            }
        } else {
            // Comparative Mode (several structures)
            if (structureActiveList.stream().anyMatch(s -> {
                return controller.getTempComputedForChainListByStruct(s) != null
                        && !controller.getTempComputedForChainListByStruct(s).isEmpty();
            })) {

                List<Residue> returnedChainsResidueStartList = new ArrayList<>();
                List<Residue> returnedChainsResidueEndList = new ArrayList<>();
                // Comparative Mode + structural alignment
                if (controller.isStructuralAlignmentToggle) {

                    // Calculate the x-coordinates using the value-to-coordinate transformation of the domain axis
                    x1 = (int) domainAxis.valueToJava2D(sequence1.start, adjustedDataArea, RectangleEdge.BOTTOM);
                    x2 = (int) domainAxis.valueToJava2D(sequence1.end, adjustedDataArea, RectangleEdge.BOTTOM);

                    // Comparative Mode + NOT structural alignment
                } else {
                    /**
                     * Here the chart starts at 0 and ends at the max(sequences
                     * of structures) However, a structure is longer than the
                     * others, causing null residueSequence1End
                     */
                    returnedChainsResidueStartList = structureActiveList.stream()
                            .filter(structure -> controller.getTempComputedForChainListByStruct(structure) != null)
                            .map(structure -> findResidueCompModeStructures(structure, sequence1.start))
                            .filter(r -> r != null)
                            .collect(Collectors.toList());
                    returnedChainsResidueEndList = structureActiveList.stream()
                            .filter(structure -> controller.getTempComputedForChainListByStruct(structure) != null)
                            .map(structure -> findResidueCompModeStructures(structure, sequence1.end))
                            .filter(r -> r != null)
                            .collect(Collectors.toList());

                    if (!returnedChainsResidueStartList.isEmpty()) {
                        returnedChainsResidueStartList.sort(Comparator.comparing((Residue res) -> res.getChain().getIdentifier())
                                .thenComparingInt(res -> res.getSequenceNumber()));
                        returnedChainsResidueEndList.sort(Comparator.comparing((Residue res) -> res.getChain().getIdentifier()).reversed()
                                .thenComparingInt(res -> res.getSequenceNumber()).reversed());
                        residueSequence1Start = returnedChainsResidueStartList.get(0);
                        if (returnedChainsResidueEndList.get(returnedChainsResidueEndList.size() - 1).getStructure().equals(controller.getStructureWithShortestResidueSeq())) {
                            residueSequence1End = returnedChainsResidueEndList.get(0);
                        } else {
                            residueSequence1End = returnedChainsResidueEndList.get(returnedChainsResidueEndList.size() - 1);
                        }

                        // Calculate the x-coordinates using the value-to-coordinate transformation of the domain axis
                        x1 = (int) domainAxis.valueToJava2D(residueSequence1Start.getSequenceNumber(), adjustedDataArea, RectangleEdge.BOTTOM);
                        x2 = (int) domainAxis.valueToJava2D(residueSequence1End.getSequenceNumber(), adjustedDataArea, RectangleEdge.BOTTOM);
                    }
                }
            }
        }

        int minX = Math.min(x1, x2);
        int maxX = Math.max(x1, x2);

        // horizontal
        if (color1 != null) {
            g2d.setColor(color1.toColor());
        }

        g2d.setStroke(new BasicStroke(5.0f));

        // Calculate the y-coordinate for the test point
        int y1 = (int) (dataArea.getY() + dataArea.getHeight() - domainAxisSpace.getBottom());

        // Draw the test point at the lower x-axis line
        g2d.drawLine(minX, y1, maxX, y1);
    }

    @Override
    public void onStructuralAlignmentModeActivated() {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                structureController.getStructures().stream().forEach(s -> alignmentToggleHasBeenChangedByStruct.put(s, true));
                recomputeDataset(false);
            }
        });
    }

    @Override
    public void onStructuresAlignmentComputed() {

    }

    @Override
    public void onNMAActiveFluctuationsChainChanged() {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                structureController.getStructures().stream().forEach(s -> chainFluctuationsHasBeenChangedByStruct.put(s, true));
                recomputeDataset(false);
            }
        });
    }

    @Override
    public void onFluctuationsChanged(Structure structures) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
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

    private Set<ResidueSequence> getSequences(Set<Residue> residues, ToIntFunction<Residue> resolver) {
        List<Residue> orderedResidues = residues.stream()
                .sorted(Comparator.comparingInt(residue -> resolveResidueIDNumber(residue, resolver)))
                .collect(Collectors.toList());

        int i = 0;
        Set<ResidueSequence> sequences = new HashSet<>();
        while (i < orderedResidues.size() && (!orderedResidues.get(i).isAminoAcid() || orderedResidues.get(i).isSolvent())) {
            i++;
        }
        if (i < orderedResidues.size()) {
            int startSeq = resolveResidueIDNumber(orderedResidues.get(i), resolver);
            int currentSeq = startSeq;

            for (i = i + 1; i < orderedResidues.size(); i++) {
                if (orderedResidues.get(i).isAminoAcid() && !orderedResidues.get(i).isSolvent()) {
                    int prevSeq = resolveResidueIDNumber(orderedResidues.get(i - 1), resolver);
                    currentSeq = resolveResidueIDNumber(orderedResidues.get(i), resolver);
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

    public int resolveResidueIDNumber(Residue residue, ToIntFunction<Residue> resolver) {
        Structure s = residue.getStructure();
        List<?> tempComputedForChainList = controller.getTempComputedForChainListByStruct(s);

        if (tempComputedForChainList != null && tempComputedForChainList.size() > 1) {
            int offset = 0;
            for (Chain otherChain : s.getChains()) {
                if (residue.getChain() != otherChain) {
                    offset += otherChain.getAminoAcidResidues().size();
                } else {
                    return offset + resolver.applyAsInt(residue);
                }
            }
        } else {
            return resolver.applyAsInt(residue);
        }

        throw new IllegalArgumentException("The chain was not found in the structure for given residue.");
    }

    private int calculateResidueId(Residue residue) {
        return residue.getSequenceNumber() - residue.getChain().getAminoAcidResidues().get(0).getSequenceNumber() + 1;
    }

    private int calculateResidueIdMultipleSection(Residue residue) {
        return residue.getSequenceNumber() /*+ residue.getChain().getAminoAcidResidues().get(0).getSequenceNumber() + 1*/;
    }

    private static class ThreadSafeXYSeriesCollection extends XYSeriesCollection {

        private final Object lock = new Object();

        @Override
        public void addSeries(XYSeries series) {
            synchronized (lock) {
                super.addSeries(series);
            }
        }

        @Override
        public void removeSeries(int series) {
            synchronized (lock) {
                super.removeSeries(series);
            }
        }

        @Override
        public void removeSeries(XYSeries series) {
            synchronized (lock) {
                super.removeSeries(series);
            }
        }

        @Override
        public void removeAllSeries() {
            synchronized (lock) {
                super.removeAllSeries();
            }
        }

        @Override
        public int getSeriesCount() {
            synchronized (lock) {
                return super.getSeriesCount();
            }
        }

        @Override
        public XYSeries getSeries(int series) {
            synchronized (lock) {
                if (series < 0 || series >= super.getSeriesCount()) {
                    return null;
                }
                return super.getSeries(series);
            }
        }

        @Override
        public double getXValue(int series, int item) {
            synchronized (lock) {
                XYSeries s = getSeries(series);
                if (s == null || item < 0 || item >= s.getItemCount()) {
                    return Double.NaN;
                }
                return super.getXValue(series, item);
            }
        }

        @Override
        public double getYValue(int series, int item) {
            synchronized (lock) {
                XYSeries s = getSeries(series);
                if (s == null || item < 0 || item >= s.getItemCount()) {
                    return Double.NaN;
                }
                return super.getYValue(series, item);
            }
        }

        @Override
        public int getItemCount(int series) {
            synchronized (lock) {
                XYSeries s = getSeries(series);
                if (s == null) {
                    return 0;
                }
                return super.getItemCount(series);
            }
        }
    }

    /**
     * Cache key for series data that includes structure and chain selection.
     * Series data is only valid if computed for the same structure with the
     * same chain selection.
     */
    private static class SeriesCacheKey {

        private final Structure structure;
        private final Set<String> chainIds;
        private final int hashCode;

        public SeriesCacheKey(Structure structure, List<Chain> chains) {
            this.structure = structure;
            this.chainIds = chains.stream()
                    .map(Chain::getIdentifier)
                    .collect(Collectors.toSet());
            this.hashCode = Objects.hash(structure, this.chainIds);
        }

        public SeriesCacheKey(Structure structure, Set<String> chainIds) {
            this.structure = structure;
            this.chainIds = new HashSet<>(chainIds);
            this.hashCode = Objects.hash(structure, this.chainIds);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            SeriesCacheKey that = (SeriesCacheKey) o;
            return structure.equals(that.structure)
                    && chainIds.equals(that.chainIds);
        }

        @Override
        public int hashCode() {
            return hashCode;
        }

        @Override
        public String toString() {
            return structure.getName() + "_chains:"
                    + chainIds.stream().sorted().collect(Collectors.joining(","));
        }
    }

    class MyXYPlot extends XYPlot {

        public boolean isNoMessageDrawn = true;

        public MyXYPlot(XYDataset dataset, ValueAxis domainAxis, ValueAxis rangeAxis, XYItemRenderer renderer) {
            super(dataset, domainAxis, rangeAxis, renderer);
            this.setNoDataMessage("There are no data items to display, please select any structure(s) with already computed normal modes.");
        }

        @Override
        public boolean render(Graphics2D g2, Rectangle2D dataArea, int index,
                PlotRenderingInfo info, CrosshairState crosshairState) {

            boolean hasData = false;

            // Get the dataset with proper synchronization
            XYDataset dataset = getDataset(index);
            if (dataset == null) {
                return false;
            }

            // Synchronize on the dataset if it's our collections
            if (dataset instanceof XYSeriesCollection) {
                XYSeriesCollection collection = (XYSeriesCollection) dataset;

                // Check if collection has any series
                if (collection.getSeriesCount() == 0) {
                    return false;
                }

                // Create a snapshot of series counts to avoid concurrent modification
                int[] seriesCounts = new int[collection.getSeriesCount()];
                boolean hasValidData = false;

                // Synchronized check for valid data
                synchronized (collection) {
                    for (int i = 0; i < collection.getSeriesCount(); i++) {
                        try {
                            XYSeries series = collection.getSeries(i);
                            if (series != null && series.getItemCount() > 0) {
                                seriesCounts[i] = series.getItemCount();
                                hasValidData = true;
                                hasData = true;
                            } else {
                                seriesCounts[i] = 0;
                            }
                        } catch (IndexOutOfBoundsException e) {
                            // Series was removed during check
                            LOG_FLUCTS.debug("Series removed during render check at index " + i);
                            seriesCounts[i] = 0;
                        }
                    }
                }

                if (!hasValidData) {
                    return false;
                }

                // Create a custom renderer wrapper that checks series bounds
                XYItemRenderer renderer = getRenderer(index);
                if (renderer != null) {
                    XYItemRenderer safeRenderer = new SafeXYLineAndShapeRenderer(renderer, seriesCounts);
                    setRenderer(index, safeRenderer, false);
                    try {
                        hasData = super.render(g2, dataArea, index, info, crosshairState);
                    } finally {
                        // Restore original renderer
                        setRenderer(index, renderer, false);
                    }
                }
            } else {
                // For non-XYSeriesCollection datasets, use default behavior
                hasData = super.render(g2, dataArea, index, info, crosshairState);
            }

            return hasData;
        }

        @Override
        public void draw(Graphics2D g2d, Rectangle2D area, Point2D anchor, PlotState parentState, PlotRenderingInfo info) {
            if (isNoMessageDrawn) {
                this.drawNoDataMessage(g2d, area);
            } else {
                super.draw(g2d, area, anchor, parentState, info);
            }
        }

        public Rectangle integerise(Rectangle2D rect) {
            int x0 = (int) Math.ceil(rect.getMinX());
            int y0 = (int) Math.ceil(rect.getMinY());
            int x1 = (int) Math.floor(rect.getMaxX());
            int y1 = (int) Math.floor(rect.getMaxY());
            return new Rectangle(x0, y0, (x1 - x0), (y1 - y0));
        }

        public AxisSpace myCalculateAxisSpace(Graphics2D g2d, Rectangle2D area) {
            return super.calculateAxisSpace(g2d, area);
        }

        /**
         * Safe renderer wrapper that checks bounds before delegating
         */
        // Modify the SafeXYLineAndShapeRenderer to use the outer class logger
        private class SafeXYLineAndShapeRenderer extends XYLineAndShapeRenderer {

            private final Log LOG_FLUCTS = new Log(FluctuationPanel.class);
            private final XYItemRenderer delegate;
            private final int[] seriesCounts;

            SafeXYLineAndShapeRenderer(XYItemRenderer delegate, int[] seriesCounts) {
                this.delegate = delegate;
                this.seriesCounts = seriesCounts;

                // Copy settings from delegate if it's a XYLineAndShapeRenderer
                if (delegate instanceof XYLineAndShapeRenderer) {
                    XYLineAndShapeRenderer lineDelegate = (XYLineAndShapeRenderer) delegate;
                    setBaseLinesVisible(lineDelegate.getBaseLinesVisible());
                    setBaseShapesVisible(lineDelegate.getBaseShapesVisible());
                }
            }

            @Override
            public void drawItem(Graphics2D g2, XYItemRendererState state, Rectangle2D dataArea,
                    PlotRenderingInfo info, XYPlot plot, ValueAxis domainAxis,
                    ValueAxis rangeAxis, XYDataset dataset, int series, int item,
                    CrosshairState crosshairState, int pass) {

                // Bounds check
                if (series < 0 || series >= seriesCounts.length || item < 0 || item >= seriesCounts[series]) {
                    return;
                }

                // Additional safety check on the dataset
                try {
                    if (dataset.getItemCount(series) <= item) {
                        return;
                    }

                    // Delegate to original renderer
                    delegate.drawItem(g2, state, dataArea, info, plot, domainAxis, rangeAxis,
                            dataset, series, item, crosshairState, pass);
                } catch (IndexOutOfBoundsException e) {
                    // Silently skip - data was modified during rendering
                    LOG_FLUCTS.debug("Data modified during rendering for series " + series + " item " + item);
                }
            }

            @Override
            public Paint getSeriesPaint(int series) {
                return delegate.getSeriesPaint(series);
            }

            @Override
            public Stroke getSeriesStroke(int series) {
                return delegate.getSeriesStroke(series);
            }

            @Override
            public Shape getSeriesShape(int series) {
                return delegate.getSeriesShape(series);
            }
        }
    }
//==============================================================================
// AbstractVisPanel
//==============================================================================

    /**
     * {@inheritDoc}
     */
    @Override
    protected Plot generatePlot(DefaultDataset<DefaultDataItem_OLD> dataset) {
        NumberAxis xAxis = new NumberAxis("Residue ID");
        NumberAxis yAxis = new NumberAxis("Fluctuation");

        mainCollection = new ThreadSafeXYSeriesCollection();
        selectedCollection = new ThreadSafeXYSeriesCollection();

        // Main renderer for the fluctuation line.
        XYLineAndShapeRenderer mainRenderer = new XYLineAndShapeRenderer(true, false);
        MyXYPlot plot = new MyXYPlot(mainCollection, xAxis, yAxis, mainRenderer);
        mainRenderer.setSeriesPaint(0, Color.black);

        plot.setOrientation(PlotOrientation.VERTICAL);
        plot.setBackgroundPaint(Color.white);
        plot.setDomainGridlinePaint(Color.gray);
        plot.setRangeGridlinePaint(Color.gray);

        plot.setDomainPannable(false);
        plot.setRangePannable(false);

        // Selection renderer.
        XYLineAndShapeRenderer selectionRenderer = new XYLineAndShapeRenderer(false, true);
        plot.setRenderer(1, selectionRenderer);

        plot.setDataset(1, selectedCollection);

        return plot;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected JFreeChart generateChart(final DefaultDataset<DefaultDataItem_OLD> dataset) {
        JFreeChart chart = new JFreeChart(null, JFreeChart.DEFAULT_TITLE_FONT, generatePlot(dataset), false);
        chart.setBackgroundPaint(Color.white);
        return chart;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseReleased(MouseEvent event) {
        if ((event.getModifiers() & this.selectionMask) == this.selectionMask) {
            setMouseZoomable(false);
        }

        super.mouseReleased(event);

        if ((event.getModifiers() & this.selectionMask) == this.selectionMask) {
            setMouseZoomable(true);
        }
        globalSelection = null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mousePressed(MouseEvent event) {
        if ((event.getModifiers() & this.selectionMask) == this.selectionMask) {
            setZoomFillPaint(new Color(0, 255, 0, 63).toColor());
            if (selectionController.getActiveSelectionCount() != 1 && globalSelection == null) {
                createSelection(true);
            } else if (globalSelection == null) {
                globalSelection = selectionController.getActiveSelections().get(0);
            }

        } else {
            setZoomFillPaint(new Color(0, 0, 255, 63).toColor());
        }

        super.mousePressed(event);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseMoved(MouseEvent e) {
        super.mouseMoved(e);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseClicked(MouseEvent event) {
        super.mouseClicked(event);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void mouseDragged(MouseEvent event) {
        super.mouseDragged(event);

        if (this.selectionStartPoint != null && this.selectionEndPoint != null) {

            int minX = (int) Math.min(selectionStartPoint.getX(), selectionEndPoint.getX());
            int minY = (int) Math.min(selectionStartPoint.getY(), selectionEndPoint.getY());
            int maxX = (int) Math.max(selectionStartPoint.getX(), selectionEndPoint.getX());
            int maxY = (int) Math.max(selectionStartPoint.getY(), selectionEndPoint.getY());

            this.zoomRectangle = new Rectangle(minX, minY, maxX - minX, maxY - minY);

            Point2D start = getPointInXYPlot((int) selectionStartPoint.getX(), (int) selectionStartPoint.getY());
            Point2D end = getPointInXYPlot((int) selectionEndPoint.getX(), (int) selectionEndPoint.getY());

            Structure structure = getActiveStructure();
            if (structure == null) {
                return;
            }

            double minFluct = Math.min(start.getY(), end.getY());
            double maxFluct = Math.max(start.getY(), end.getY());

            int minRes = (int) Math.min(start.getX(), end.getX());
            int maxRes = (int) Math.max(start.getX(), end.getX());

            Set<Residue> residues = new HashSet<>();

            if (!controller.isComparativeModeFlucts) {
                List<Chain> testChainList = new ArrayList<>(structure.getChains(new HashSet(controller.getTempComputedForChainListByStruct(structure))));
                for (int sequence = (int) Math.min(start.getX(), end.getX()); sequence < Math.max(start.getX(), end.getX()); sequence++) {
                    Residue residue = null;
                    if (testChainList.get(0).equals(structure.getChains().get(0))) {
                        try {
                            String resString = String.valueOf(sequence);
                            if (!resString.equals("")) {
                                residue = structure.findResidue(resString);
                            }
                        } catch (IllegalArgumentException e) {
                            // do nothing 
                        }
                    } else {
                        residue = CorrelationPlot.resolveUniqueResidue(structure, testChainList, sequence);
                    }
                    if (residue != null) {
                        double fluctuation = controller.getFluctuationByStruct(structure, residue);
                        if (fluctuation > minFluct && fluctuation < maxFluct) {
                            residues.add(residue);
                        }
                    }
                }
                // isComparativeModeFlucts + NOT structurela alignment
            } else {
                if (!controller.isStructuralAlignmentToggle) {
                    Set<Residue> structureResidues;

                    for (Structure struct : structureController.getStructures()) {
                        if (struct != null && controller.getTempComputedForChainListByStruct(struct) != null) {
                            structureResidues = new HashSet<>();
                            List<Chain> testChainList = new ArrayList<>(struct.getChains(new HashSet(controller.getTempComputedForChainListByStruct(struct))));
                            List<Residue> resList = new ArrayList<>();
                            for (Chain ch : testChainList) {
                                resList.addAll(ch.getResidues().stream().filter(res -> res.isAminoAcid() && !res.isSolvent()).collect(Collectors.toList()));
                            }
                            for (int sequence = minRes; sequence <= maxRes; sequence++) {
                                Residue residue = null;
                                if (testChainList.get(0).equals(struct.getChains().get(0))) {
                                    try {
                                        String resString = String.valueOf(sequence);
                                        if (!resString.equals("")) {
                                            residue = struct.getResidueBySequenceNumber(sequence);
                                        }
                                    } catch (IllegalArgumentException e) {
                                        // do nothing 
                                    }
                                } else if (!resList.isEmpty()
                                        && resList.get(0).getSequenceNumber() <= sequence
                                        && sequence <= resList.get(resList.size() - 1).getSequenceNumber()) {
                                    residue = CorrelationPlot.resolveUniqueResidue(structure, testChainList, sequence);
                                }
                                if (residue != null
                                        && residue.isAminoAcid()
                                        && !residue.isSolvent()) {
                                    double fluctuation = controller.getFluctuationByStruct(struct, residue);
                                    if (fluctuation > minFluct && fluctuation < maxFluct) {
                                        structureResidues.add(residue);
                                    }
                                }
                            }
                            residues.addAll(structureResidues);
                        }
                    }
                } else if (controller.isStructuralAlignmentToggle) {
                    for (Structure struct : structureController.getStructures()) {
                        if (struct != null) {
                            List<Chain> testChainList = new ArrayList<>(struct.getChains(new HashSet(controller.getTempComputedForChainListByStruct(struct))));
                            List<Residue> resList = new ArrayList<>();
                            for (Chain ch : testChainList) {
                                resList.addAll(ch.getResidues().stream().filter(res -> res.isAminoAcid() && !res.isSolvent()).collect(Collectors.toList()));
                            }
                            for (int sequence = (int) Math.min(start.getX(), end.getX()); sequence < Math.max(start.getX(), end.getX()); sequence++) {
                                Residue residue = null;
                                if (testChainList.get(0).equals(struct.getChains().get(0))) {
                                    try {

                                        AtomicInteger sequencAtomic = new AtomicInteger(sequence);
                                        Optional<Residue> residueOpt = mappingResidueSequResidueIndexComparativeByStruct.get(struct).stream()
                                                .filter(mapEntry -> mapEntry.getKey().equals(sequencAtomic.get()))
                                                .map(mapEntry -> mapEntry.getValue())
                                                .findFirst();
                                        if (residueOpt.isPresent()) {
                                            residue = residueOpt.get();
                                        }

                                    } catch (IllegalArgumentException e) {
                                        // do nothing 
                                    }
                                } else if (!resList.isEmpty()
                                        && resList.get(0).getSequenceNumber() <= sequence
                                        && sequence <= resList.get(resList.size() - 1).getSequenceNumber()) {
                                    residue = CorrelationPlot.resolveUniqueResidue(structure, testChainList, sequence);
                                }
                                if (residue != null
                                        && residue.isAminoAcid()
                                        && !residue.isSolvent()) {
                                    double fluctuation = controller.getFluctuationByStruct(struct, residue);
                                    if (fluctuation > minFluct && fluctuation < maxFluct) {
                                        residues.add(residue);
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (selectionController.getSelection(globalSelection.getName()) == null) {
                selectionController.addSelection(globalSelection.getName(), globalSelection);
            }
            globalSelection.clear();
            globalSelection.select(residues);
            selectionController.fireSelectionChanged(globalSelection);
            globalSelection.setName(String.format("Mod: XXX, Fluct: %.2f - %.2f, Res: %d - %d", minFluct, maxFluct, minRes, maxRes));
            if (residues.isEmpty()) {
                selectionController.removeSelection(globalSelection);
            }
            recomputeSelections();

            this.repaint();
        }
    }

//==============================================================================
// SelectionListener
//==============================================================================
    @Override
    public void selectionAdded(GlobalSelection selection) {
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
    }

//==============================================================================
// SelectionActivityListener
//==============================================================================
    @Override
    public void activeSelectionsAdded(Collection<GlobalSelection> selections) {
        if (isWorkspaceLoading) {
            return;
        }
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                recomputeSelections();
            }
        });
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
        if (isWorkspaceLoading) {
            return;
        }
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                recomputeSelections();
            }
        });
    }

//==============================================================================
// NMAListener
//==============================================================================
    @Override
    public void nmaResultAdded(NMAEvent e) {
        Structure eventStructure = e.getStructure();

        // ============ CRITICAL: Skip if in auto-computation workflow ============
        // During auto-computation, visualization is handled by fluctuationsComputed event
        // Attempting to visualize here would use stale/incomplete data
        NMATopComponent topComponent = null;
        for (TopComponent tc : TopComponent.getRegistry().getOpened()) {
            if (tc instanceof NMATopComponent) {
                topComponent = (NMATopComponent) tc;
                break;
            }
        }

        if (topComponent != null && eventStructure != null
                && topComponent.isStructureInAutoComputation(eventStructure)) {
            LOG_FLUCTS.info("Structure " + eventStructure.getName()
                    + " is in auto-computation workflow - skipping premature visualization");
            return;
        }

        // Get the structure whose fluctuations are currently being displayed
        Structure displayedStructure = nmaController.getSelectedStructure();

        // Handle multiple selection case
        if (displayedStructure == null) {
            HashSet<Structure> selectedStructures = nmaController.getSelectedStructuresFromFirst();
            if (selectedStructures != null && selectedStructures.size() == 1) {
                displayedStructure = selectedStructures.iterator().next();
            }
        }

        // Only recompute if the event is for the structure we're displaying
        if (eventStructure != null && eventStructure.equals(displayedStructure)) {
            LOG_FLUCTS.info("NMA result added for displayed structure " + eventStructure.getName()
                    + " - recomputing dataset");
            recomputeDataset(true);
        } else {
            LOG_FLUCTS.info("NMA result added for structure "
                    + (eventStructure != null ? eventStructure.getName() : "unknown")
                    + " but currently displaying "
                    + (displayedStructure != null ? displayedStructure.getName() : "multiple/none")
                    + " - skipping recompute");
        }
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
        recomputeDataset(true);
    }

    @Override
    public void nmaRemoved(NMAEvent e) {
        // do nothing
    }

    @Override
    public void activeNMAsChanged(NMAEvent e) {
        recomputeDataset(true);
    }

    @Override
    public void activeNMASetsChanged() {
    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {
        // do nothing
    }

//==============================================================================
// NMACombinationListener
//==============================================================================
    @Override
    public void activeNMACombinationsChanged(NMACombinationEvent e) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                recomputeDataset(true);
            }
        });
    }

    @Override
    public void activeNMACombinationSetsChanged() {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                recomputeDataset(true);
            }
        });
    }

//==============================================================================
// SelectionChangeListener
//==============================================================================
    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        //recomputeSelections();
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        //recomputeSelections();
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {
        if (isWorkspaceLoading && !fluctuationsReady) {
            LOG_FLUCTS.debug("Deferring selection change during workspace loading");
            return;
        }
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                recomputeSelections();
            }
        });
    }

    @Override
    public void selectionNameChanged(GlobalSelection selection) {
    }

    public XYSeriesCollection getMainCollection() {
        return mainCollection;
    }

    public HashMap<Structure, ArrayList<Map.Entry<Long, XYSeries>>> getSeriesByStruct() {
        return seriesByStruct;
    }

//==============================================================================
// NMAFluctuationListener
//==============================================================================
    @Override
    public void onFluctuationsComputed(List<Structure> structList) {
        SwingUtilities.invokeLater(() -> {
            fluctuationsReady = true;

            structList.forEach(struct -> {
                if (struct != null) {
                    // Get current active chains - with validation
                    List<Chain> activeChains = controller.getActiveChainFluctuationsListByStruct(struct);
                    List<String> tempComputedChains = controller.getTempComputedForChainListByStruct(struct);

                    // CRITICAL: Verify chain state consistency
                    if (activeChains != null && tempComputedChains != null) {
                        Set<String> activeChainIds = activeChains.stream()
                                .map(Chain::getIdentifier)
                                .collect(Collectors.toSet());
                        Set<String> tempChainIds = new HashSet<>(tempComputedChains);

                        if (!activeChainIds.equals(tempChainIds)) {
                            LOG_FLUCTS.warn("Chain state mismatch detected! "
                                    + "activeChains: " + activeChainIds
                                    + ", tempComputed: " + tempChainIds
                                    + ". Correcting...");

                            // Correct the mismatch
                            activeChains = struct.getChains().stream()
                                    .filter(c -> tempComputedChains.contains(c.getIdentifier()))
                                    .collect(Collectors.toList());
                            controller.setActiveChainFluctuationsListByStruct(struct, activeChains, false);
                        }
                    }

                    if (activeChains == null || activeChains.isEmpty()) {
                        // Recovery logic as before
                        if (tempComputedChains != null && !tempComputedChains.isEmpty()) {
                            List<Chain> structChains = struct.getChains().stream()
                                    .filter(c -> tempComputedChains.contains(c.getIdentifier()))
                                    .collect(Collectors.toList());

                            if (!structChains.isEmpty()) {
                                boolean isFluctuationToggleOn = controller.getFluctuationBooleanStructMap()
                                        .getOrDefault(struct, false);
                                if (isFluctuationToggleOn) {
                                    controller.setActiveChainFluctuationsListByStruct(struct, structChains, false);
                                    activeChains = structChains;
                                    LOG_FLUCTS.info("Recovered active chains for: " + struct.getName());
                                }
                            }
                        }
                    }

                    // Validate visualization cache using cache keys
                    if (activeChains != null && !activeChains.isEmpty()) {
                        SeriesCacheKey newKey = new SeriesCacheKey(struct, activeChains);
                        SeriesCacheKey oldKey = currentSeriesCacheKeyByStruct.get(struct);

                        LOG_FLUCTS.info("Checking visualization cache - old key: "
                                + (oldKey != null ? oldKey.toString() : "none")
                                + ", new key: " + newKey.toString());

                        if (oldKey == null || !oldKey.equals(newKey)) {
                            LOG_FLUCTS.info("Visualization cache INVALIDATED for " + struct.getName()
                                    + " - recomputing series");

                            // Clear visualization cache
                            seriesByStruct.remove(struct);
                            currentSeriesCacheKeyByStruct.put(struct, newKey);
                        } else {
                            LOG_FLUCTS.info("Visualization cache remains valid for " + struct.getName());
                        }
                    }

                    // Compute series for this structure
                    computeSeriesForStructure(struct);

                    // Handle completion future if exists
                    CompletableFuture<Void> computationFuture = nmaController.getFluctuationComputationFuture(struct);
                    if (computationFuture != null) {
                        computationFuture.thenRun(() -> {
                            boolean isActiveStructure = struct.equals(getActiveStructure());
                            boolean isInActiveSet = controller.getSelectedStructuresFromFirst() != null
                                    && controller.getSelectedStructuresFromFirst().contains(struct);

                            if (isActiveStructure || isInActiveSet) {
                                recomputeDataset(false);
                            }

                            firePropertyChange("seriesAvailable", false, true);
                        }).exceptionally(ex -> {
                            LOG_FLUCTS.error("Error recomputing fluctuation data for structure: "
                                    + struct.getName(), ex);
                            return null;
                        });
                    } else {
                        boolean isActiveStructure = struct.equals(getActiveStructure());
                        boolean isInActiveSet = controller.getSelectedStructuresFromFirst() != null
                                && controller.getSelectedStructuresFromFirst().contains(struct);

                        if (isActiveStructure || isInActiveSet) {
                            recomputeDataset(false);
                        }
                    }
                }
            });
        });
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                XYPlot plot = (XYPlot) getChart().getPlot();
                XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();

                // For each newly active structure, ensure we have the activeChainFluctuationsList set
                for (Structure struct : structures) {
                    if (controller.getFluctuationsComputationCompleteByStruct(struct) != null
                            && controller.getFluctuationsComputationCompleteByStruct(struct)) {

                        // Check if activeChainFluctuationsList is set
                        List<Chain> activeChains = controller.getActiveChainFluctuationsListByStruct(struct);
                        if (activeChains == null || activeChains.isEmpty()) {
                            LOG_FLUCTS.info("Setting active chain fluctuations list for newly active structure: " + struct.getName());

                            // Try to set it from tempComputedForChainList
                            List<String> tempComputedChains = controller.getTempComputedForChainListByStruct(struct);
                            if (tempComputedChains != null && !tempComputedChains.isEmpty()) {
                                List<Chain> structChains = struct.getChains().stream()
                                        .filter(c -> tempComputedChains.contains(c.getIdentifier()))
                                        .collect(Collectors.toList());

                                if (!structChains.isEmpty()) {
                                    // Check if fluctuation toggle is on
                                    boolean isFluctuationToggleOn = controller.getFluctuationBooleanStructMap()
                                            .getOrDefault(struct, false);
                                    if (isFluctuationToggleOn) {
                                        controller.setActiveChainFluctuationsListByStruct(struct, structChains, false);
                                        LOG_FLUCTS.info("Set active chain fluctuations list with "
                                                + structChains.size() + " chains for structure: " + struct.getName());
                                    }
                                }
                            }
                        }
                    }
                }

                // Check if we have pre-computed series data for any of the newly active structures
                boolean hasPrecomputedData = structures.stream()
                        .anyMatch(struct -> seriesByStruct.containsKey(struct)
                        && seriesByStruct.get(struct) != null
                        && !seriesByStruct.get(struct).isEmpty());

                if (hasPrecomputedData) {
                    LOG_FLUCTS.debug("Using pre-computed series data for newly active structures");
                } else {
                    // For structures without pre-computed data, compute it now
                    for (Structure struct : structures) {
                        if (!seriesByStruct.containsKey(struct) || seriesByStruct.get(struct) == null
                                || seriesByStruct.get(struct).isEmpty()) {
                            computeSeriesForStructure(struct);
                        }
                    }
                }

                // Reset stroke for all series
                for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                    renderer.setSeriesStroke(i, new BasicStroke(1.0f));
                }

                // Always recompute to ensure the chart displays the correct data
                recomputeDataset(false);
            }
        });
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                XYPlot plot = (XYPlot) getChart().getPlot();
                XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();
                for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                    renderer.setSeriesStroke(i, new BasicStroke(1.0f));
                }
                recomputeDataset(false);
            }
        });
    }

    @Override
    public void onNMAActiveChainChanged() {
    }

    @Override
    public void onComparativeModeActivated() {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                structureController.getStructures().stream().forEach(s -> comparativeHasBeenChangedByStruct.put(s, true));
                recomputeDataset(false);
            }
        });
    }

    @Override
    public void onComparativeModeDeactivated() {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                structureController.getStructures().stream().forEach(s -> comparativeHasBeenChangedByStruct.put(s, true));
                recomputeDataset(false);
            }
        });
    }

    @Override
    public void structureAdded(StructureEvent e) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                Structure structure = getActiveStructure();
                XYPlot plot = (XYPlot) getChart().getPlot();

                if (structure == null) {
                    XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();
                    for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                        renderer.setSeriesStroke(i, new BasicStroke(1.0f));
                    }
                }
            }
        });
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        Structure struct = e.getStructure();
        seriesByStruct.keySet().removeIf(k -> k.equals(struct));

        mappingResidueSequResidueIndexComparativeByStruct.keySet().removeIf(k -> k.equals(struct));

        comparativeHasBeenChangedByStruct.keySet().removeIf(k -> k.equals(struct));
        alignmentToggleHasBeenChangedByStruct.keySet().removeIf(k -> k.equals(struct));
        chainFluctuationsHasBeenChangedByStruct.keySet().removeIf(k -> k.equals(struct));

        alignedResdiuesByAlignmentIndex.entrySet().removeIf(entry -> entry.getKey().getStructure().equals(struct));

        recomputeDataset(false);
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // do nothing
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        String toolTipText = super.getToolTipText(e);

        // First, check if the default tooltip (from XYToolTipGenerator) is already present.
        if (toolTipText == null || toolTipText.contains("null")) {
            // If null, attempt to retrieve XY values and return those.
            ChartEntity entity = ((ChartPanel) this).getEntityForPoint(e.getX(), e.getY());
            if (entity instanceof XYItemEntity) {
                XYPlot plot = (XYPlot) getChart().getPlot();
                XYDataset dataset = plot.getDataset();
                int series = ((XYItemEntity) entity).getSeriesIndex();
                int item = ((XYItemEntity) entity).getItem();
                double x = 0d;
                double y = 0d;
                try {
                    x = dataset.getXValue(series, item);
                    y = dataset.getYValue(series, item);
                } catch (java.lang.IndexOutOfBoundsException ex) {
                    log.error(ex.getMessage());
                    toolTipText = String.format("Please, select a valid data point");
                } finally {
                    toolTipText = String.format("Please, select a valid data point");
                }
                toolTipText = String.format("Res ID: %.2f, Fluctuation: %.2f", x, y);
            }
        }

        // Remove possible HTML tags
        if (toolTipText != null) {
            toolTipText = toolTipText.replace("<HTML>", "").replace("</HTML>", "");
        }
        // Check if the tooltip is "null" or empty, if so, return the last known tooltip
        if (toolTipText == null || toolTipText.trim().isEmpty() || toolTipText.contains("null")) {
            return "<HTML>" + lastKnownToolTip + "</HTML>"; // return the last known tooltip
        } else {
            lastKnownToolTip = toolTipText;
            return "<HTML>" + toolTipText + "</HTML>";
        }
    }

}
