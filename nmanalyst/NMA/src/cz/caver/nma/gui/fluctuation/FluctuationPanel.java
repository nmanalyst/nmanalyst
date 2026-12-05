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
import cz.caver.nma.SharedMaps;
import cz.caver.nma.gui.NMATopComponent;
import static cz.caver.nma.gui.correlation.CorrelationPlot.resolveUniqueResidue;
import cz.caver.nma.model.FluctuationMath;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NetworkNodes;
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
import java.util.LinkedHashMap;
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
import javax.swing.Timer;
import lombok.NonNull;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.AxisSpace;
import org.jfree.chart.axis.AxisState;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.axis.NumberTick;
import org.jfree.chart.axis.NumberTickUnit;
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
import org.jfree.data.Range;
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

    private final Object mappingLock = new Object();

    Map<Structure, ArrayList<Map.Entry<Long, XYSeries>>> seriesByStruct = Collections.synchronizedMap(new HashMap<>());

    Map<Structure, List<Map.Entry<Integer, Residue>>> mappingResidueSequResidueIndexComparativeByStruct = new ConcurrentHashMap<>();
    //HashMap<Structure, List<Map.Entry<Integer, Residue>>> mappingResidueSequResidueIndexComparativeByStruct = new HashMap<>();

    private final Map<Structure, List<Map.Entry<Integer, Residue>>> cachedMappingByStruct = new HashMap<>();
    private final Map<Residue, Integer> cachedAlignedResiduesByAlignmentIndex = new HashMap<>();

    // Cache for chain-to-series-key mapping (for color restoration during cache reuse)
    private final Map<Structure, Map<Long, Chain>> cachedSeriesKeyToChainByStruct = new HashMap<>();

    private final Map<Structure, SeriesCacheKey> currentSeriesCacheKeyByStruct = Collections.synchronizedMap(new HashMap<>());

    private static final Log LOG_FLUCTS = new Log(FluctuationPanel.class);

    private static final java.awt.Color[] COLORS = new java.awt.Color[]{
        java.awt.Color.GRAY, java.awt.Color.GRAY, java.awt.Color.GRAY, java.awt.Color.GRAY, java.awt.Color.GRAY
    };

    private static final Shape[] LINE_CHART_SHAPES = new Shape[]{
        ShapeUtilities.createDiamond(3f), ShapeUtilities.createDownTriangle(3f),
        ShapeUtilities.createRegularCross(1.5f, 1.5f), ShapeUtilities.createUpTriangle(3f), ShapeUtilities.createDiagonalCross(2f, 2f)
    };

    private static Map<Structure, Boolean> comparativeHasBeenChangedByStruct = Collections.synchronizedMap(new HashMap<>());
    private static Map<Structure, Boolean> alignmentToggleHasBeenChangedByStruct = Collections.synchronizedMap(new HashMap<>());
    private static Map<Structure, Boolean> chainFluctuationsHasBeenChangedByStruct = Collections.synchronizedMap(new HashMap<>());
    private static Map<Residue, Integer> alignedResdiuesByAlignmentIndex = Collections.synchronizedMap(new HashMap<>());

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
    private Map<Long, Chain> seriesKeyToChain = Collections.synchronizedMap(new HashMap<>());

    //private volatile boolean recomputeScheduled = false;
    //private final Object recomputeLock = new Object();
    private static final long RECOMPUTE_DEBOUNCE_MS = 50;
    private volatile Structure currentlyDisplayedStructure = null;

    private Timer recomputeDebounceTimer = null;
    private final Object timerLock = new Object();
    private volatile boolean pendingActiveModeChange = false;

    // Deterministic post-workspace-load fluctuation rebuild. Armed only by
    // scheduleAuthoritativeLoadRebuild() (called after the active combination is bound at the end
    // of a workspace load); lets the load-time build RETRY until fluctuations + active structure
    // are ready instead of silently blanking. Budget ~= MAX_RETRIES * (retry + debounce).
    private static final int LOAD_REBUILD_MAX_RETRIES = 40;
    private static final long LOAD_REBUILD_RETRY_MS = 100;
    private volatile int loadRebuildRetriesRemaining = 0;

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

    /**
     * Configure the domain axis for proper residue display
     */
    private void configureFluctuationAxis() {
        if (getChart() == null) {
            return;
        }

        XYPlot plot = getChart().getXYPlot();
        NumberAxis domainAxis = (NumberAxis) plot.getDomainAxis();

        // Force integer-only tick marks
        domainAxis.setStandardTickUnits(NumberAxis.createIntegerTickUnits());

        // Optional: Set a reasonable tick unit based on data range
        double range = domainAxis.getRange().getLength();
        if (range < 50) {
            domainAxis.setTickUnit(new NumberTickUnit(5));
        } else if (range < 100) {
            domainAxis.setTickUnit(new NumberTickUnit(10));
        } else if (range < 200) {
            domainAxis.setTickUnit(new NumberTickUnit(20));
        } else {
            domainAxis.setTickUnit(new NumberTickUnit(50));
        }
    }

    /**
     * Update the chain-aware axis when structure or chain filter changes
     * Disables chain-aware labeling in alignment mode
     */
    private void updateChainAwareAxis() {
        if (chainAwareXAxis != null) {
            // Don't use chain-aware axis in structural alignment mode
            if (controller.drawsAlignedView()) {
                chainAwareXAxis.updateChainConfiguration(null);  // Disable multi-chain mode
                LOG_FLUCTS.info("Chain-aware axis disabled for structural alignment mode");
            } else {
                Structure activeStructure = getActiveStructure();
                chainAwareXAxis.updateChainConfiguration(activeStructure);
                LOG_FLUCTS.info("Updated chain-aware axis for structure: "
                        + (activeStructure != null ? activeStructure.getName() : "none"));
            }

            if (getChart() != null) {
                getChart().fireChartChanged();
            }
        }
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

        // Also clear chain mappings for this structure
        if (seriesKeyToChain != null) {
            // Remove entries for this structure's old series
            ArrayList<Map.Entry<Long, XYSeries>> oldSeries = seriesByStruct.get(structure);
            if (oldSeries != null) {
                for (Map.Entry<Long, XYSeries> entry : oldSeries) {
                    seriesKeyToChain.remove(entry.getKey());
                }
            }
        }

        // Compute new series data based on current mode
        // NOTE: This only populates seriesByStruct, NOT mainCollection
        if (controller.isComparativeModeFlucts && controller.drawsAlignedView()) {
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

        // NOTE: We do NOT add to mainCollection here.
        // That will happen via recomputeDataset() which is called elsewhere.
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
        List<Integer> modeNumbers = new ArrayList<>();
        for (NMA nma : activeModeSet) {
            modeNumbers.add(nma.getNumber() + 1);
        }
        // With nothing active the curve falls back to every computed mode; the title then names the
        // modes the curve uses, read from the method the curve reads (determineModesToUse).
        List<Integer> curveModeNumbers = new ArrayList<>();
        if (modeNumbers.isEmpty()) {
            for (NMA nma : controller.getFluctuationCurveModes(structure)) {
                curveModeNumbers.add(nma.getNumber() + 1);
            }
        }
        List<Integer> titleModeNumbers = modeNumbers.isEmpty() ? curveModeNumbers : modeNumbers;
        String label = FluctuationMath.fluctuationTitleModes(modeNumbers, curveModeNumbers);
        sb.append(label);
        // When the title summarises the modes ("N modes between A and B, not contiguous"), the
        // individual modes are no longer on the title. Keep the full compressed list reachable in
        // the application log. A JFreeChart title tooltip is deliberately not used: a ChartPanel
        // title tooltip competes with the per-data-point tooltips this panel already shows.
        if (FluctuationMath.modeRangeLabel(titleModeNumbers).endsWith("not contiguous")) {
            LOG_FLUCTS.info("Fluctuation chart title summarised " + titleModeNumbers.size()
                    + " modes; full list: " + FluctuationMath.modeRangeLabelFull(titleModeNumbers));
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

        // 1. Clear JFreeChart collections safely on the EDT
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
            if (getChart() != null) {
                getChart().setTitle("Fluctuations");
            }
        });

        // 2. Clear all internal data caches and maps
        if (seriesByStruct != null) {
            seriesByStruct.clear();
        }
        if (seriesKeyToChain != null) {
            seriesKeyToChain.clear();
        }
        if (currentSeriesCacheKeyByStruct != null) {
            currentSeriesCacheKeyByStruct.clear();
        }

        // 3. Clear alignment-specific caches
        synchronized (mappingLock) {
            if (mappingResidueSequResidueIndexComparativeByStruct != null) {
                mappingResidueSequResidueIndexComparativeByStruct.clear();
            }
            if (alignedResdiuesByAlignmentIndex != null) {
                alignedResdiuesByAlignmentIndex.clear();
            }
            if (cachedMappingByStruct != null) {
                cachedMappingByStruct.clear();
            }
            if (cachedAlignedResiduesByAlignmentIndex != null) {
                cachedAlignedResiduesByAlignmentIndex.clear();
            }
            if (cachedSeriesKeyToChainByStruct != null) {
                cachedSeriesKeyToChainByStruct.clear();
            }
        }

        // 4. Clear change tracking flags
        if (comparativeHasBeenChangedByStruct != null) {
            comparativeHasBeenChangedByStruct.clear();
        }
        if (alignmentToggleHasBeenChangedByStruct != null) {
            alignmentToggleHasBeenChangedByStruct.clear();
        }
        if (chainFluctuationsHasBeenChangedByStruct != null) {
            chainFluctuationsHasBeenChangedByStruct.clear();
        }

        // 5. Reset key generators
        if (seriesKeyGenerator != null) {
            seriesKeyGenerator.set(-1L);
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

        // 6. Reset state flags
        lastKnownToolTip = "";
        isRecomputingSelections = false;
        isRecomputingDataset = false;
        currentlyDisplayedStructure = null;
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
        synchronized (timerLock) {
            // Track if ANY call during debounce window requested mode change recomputation
            if (isActiveModeChanged) {
                pendingActiveModeChange = true;
            }

            if (recomputeDebounceTimer != null && recomputeDebounceTimer.isRunning()) {
                recomputeDebounceTimer.stop();
            }

            recomputeDebounceTimer = new Timer((int) RECOMPUTE_DEBOUNCE_MS, e -> {
                // Use the accumulated flag, then reset it
                boolean shouldForceRecompute = pendingActiveModeChange;
                pendingActiveModeChange = false;
                recomputeDatasetWithLock(shouldForceRecompute);
            });
            recomputeDebounceTimer.setRepeats(false);
            recomputeDebounceTimer.start();
        }
    }

    /**
     * Deterministic, guaranteed fluctuation rebuild driven from NMAController at the very end of a
     * workspace load, AFTER the active mode combination has been bound. Opens a bounded re-defer
     * window and kicks one authoritative recompute, so the final combination-aware build no longer
     * depends on the incidental (debounced) activeNMACombinationsChanged event winning a race.
     * Call on the EDT.
     */
    public void scheduleAuthoritativeLoadRebuild() {
        loadRebuildRetriesRemaining = LOAD_REBUILD_MAX_RETRIES;
        recomputeDataset(true);
    }

    // Pure decision: is a bounded load-rebuild re-defer still allowed?
    static boolean shouldDeferLoadRebuild(int retriesRemaining) {
        return retriesRemaining > 0;
    }

    /**
     * If an authoritative load-rebuild window is open, consume one retry, reschedule a one-shot
     * recompute, and report that the caller should defer (return) rather than blank the chart.
     * EDT-only (every caller runs on the EDT).
     */
    private boolean deferLoadRebuildIfPending() {
        if (shouldDeferLoadRebuild(loadRebuildRetriesRemaining)) {
            loadRebuildRetriesRemaining--;
            LOG_FLUCTS.debug("Deferring fluctuation rebuild during load; retries left: "
                    + loadRebuildRetriesRemaining);
            Timer retry = new Timer((int) LOAD_REBUILD_RETRY_MS, e -> recomputeDataset(true));
            retry.setRepeats(false);
            retry.start();
            return true;
        }
        return false;
    }

    // Pure decision: does any active mode NUMBER lack an available (computed) fluctuation entry?
    // Match by mode NUMBER, not NMA object identity: active modes reconstructed on workspace load can
    // carry a different internalId than the compute-time fluctuation-map keys, so an identity
    // containsKey() false-misses. Mirrors NMAController.determineModesToUse / areFluctuationsAvailable.
    static boolean anyActiveModeNumberMissing(Set<Integer> activeNumbers, Set<Integer> availableNumbers) {
        if (activeNumbers == null || activeNumbers.isEmpty()) {
            return false;
        }
        for (Integer number : activeNumbers) {
            if (availableNumbers == null || !availableNumbers.contains(number)) {
                return true;
            }
        }
        return false;
    }

    // Pure decision: are the active structure's fluctuations not yet ready (unknown or incomplete)?
    static boolean fluctuationsNotReady(Boolean completeFlag) {
        return completeFlag == null || !completeFlag;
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

    /**
     * The chart's title when a recompute draws no curve: plain, naming no structure and no modes (B2c-3, T39: an early
     * exit cleared the curves and kept the last structure's title).
     */
    private void clearTitleForNoCurve() {
        if (getChart() != null) {
            getChart().setTitle("Fluctuations");
        }
    }

    private void recomputeDatasetInternal(Boolean isActiveModeChanged) {
        Structure structure = getActiveStructure();

        // Track which structure is being displayed; the window's title follows it (B2c-3, T39)
        Structure previouslyDisplayed = this.currentlyDisplayedStructure;
        this.currentlyDisplayedStructure = structure;
        firePropertyChange("displayedStructure", previouslyDisplayed, structure);

        // ============ NEW: Wait for fluctuations if they're being computed ============
        if (structure != null && controller.isFluctuationComputationInProgress(structure)) {
            LOG_FLUCTS.info("Fluctuations computing for " + structure.getName() + " - waiting...");
            controller.waitForFluctuationsComputation(structure);
            LOG_FLUCTS.info("Fluctuation wait completed for " + structure.getName());
        }

        // ============ NEW: Verify fluctuations are actually available ============
        if (structure != null) {
            TreeSet<NMA> activeNMAs = nmaController.getActiveModes(structure);
            if (activeNMAs != null && !activeNMAs.isEmpty()) {
                Map<NMA, Map<Residue, Double>> fluctMap = nmaController.getFluctMapRawByMode(structure);

                // Check if fluctuations are missing. Compare by mode NUMBER, not NMA object identity:
                // active modes reconstructed on load can carry a different internalId than the
                // compute-time fluctuation-map keys, so an identity containsKey() false-misses and
                // blanks a chart whose data is present (this is how the 3D coloring path already
                // matches - see NMAController.determineModesToUse).
                Set<Integer> activeNumbers = new HashSet<>();
                for (NMA nma : activeNMAs) {
                    activeNumbers.add(nma.getNumber());
                }
                Set<Integer> availableNumbers = new HashSet<>();
                if (fluctMap != null) {
                    for (Map.Entry<NMA, Map<Residue, Double>> e : fluctMap.entrySet()) {
                        if (e.getValue() != null && !e.getValue().isEmpty()) {
                            availableNumbers.add(e.getKey().getNumber());
                        }
                    }
                }
                boolean anyMissing = anyActiveModeNumberMissing(activeNumbers, availableNumbers);

                if (anyMissing) {
                    // During load finalization, retry until the fluctuation map is populated
                    // instead of silently blanking the chart.
                    if (deferLoadRebuildIfPending()) {
                        return;
                    }
                    LOG_FLUCTS.warn("Fluctuations incomplete for " + structure.getName()
                            + " - deferring dataset creation");

                    MyXYPlot plot = (MyXYPlot) getChart().getPlot();
                    plot.setDataset(null);
                    clearTitleForNoCurve();
                    plot.isNoMessageDrawn = true;
                    return;
                }
            }
        }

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
            // During load finalization, retry until the active structure resolves
            // instead of silently blanking the chart.
            if (deferLoadRebuildIfPending()) {
                return;
            }
            LOG_FLUCTS.warn("No active structure found when recomputing Fluctuations dataset");

            plot.setDataset(null);
            clearTitleForNoCurve();
            plot.isNoMessageDrawn = true;

            return;
        }

        // The key generator is not reset here: a structure whose series is reused keeps its key, and a key given again
        // to another structure's new series put one curve out of the chart and styled it as the other (apply 128).
        // It restarts only where every series is dropped with it (the full clear above).

        // Check if fluctuations are ready. Comparative-mode-only safety net keyed on the ACTIVE
        // structure's completion flag. (The former structAllList.allMatch(...) sub-clause referenced
        // the outer `structure` instead of the stream var `s` -> dead code; and requiring ALL loaded
        // structures to be complete is wrong since not all loaded structures have fluctuations.)
        if (structure != null
                && fluctuationsNotReady(controller.getFluctuationsComputationCompleteByStruct(structure))
                && nmaController.isComparativeModeFlucts) {

            // During workspace loading, just return without error
            if (isWorkspaceLoading) {
                LOG_FLUCTS.debug("Fluctuations not ready during workspace loading - deferring dataset computation");
                plot.setDataset(null);
                clearTitleForNoCurve();
                plot.isNoMessageDrawn = true;
                return;
            }

            // Normal case - show message
            plot.setDataset(null);
            clearTitleForNoCurve();
            plot.isNoMessageDrawn = true;
            return;
        }

        // Build is committed past all readiness guards: close any authoritative load-rebuild window
        // so the bounded retries stop.
        loadRebuildRetriesRemaining = 0;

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

        log.info("CHART CREATE DATASET for " + structure.getName() + ":");
        log.info("  singleMode: " + (checkSingleMode == null ? "NULL" : "mode " + checkSingleMode.getNumber()));
        log.info("  combination: " + (checkCombination == null ? "NULL" : checkCombination.getNmaSet().size() + " modes"));

        try {
            // ============ CRITICAL: Only clear the JFreeChart collection, NOT the backing data caches ============
            // The caches (seriesByStruct, mappingResidueSequResidueIndexComparativeByStruct, etc.) 
            // must persist to support cache reuse and selection operations
            synchronized (mainCollectionLock) {
                if (mainCollection.getSeriesCount() > 0) {
                    LOG_FLUCTS.debug("Clearing " + mainCollection.getSeriesCount()
                            + " existing series from mainCollection");
                    mainCollection.removeAllSeries();
                }
            }

            // Clear series key tracking so keys can be reused for NEW series
            clearMainSeriesKeys();

            // NOTE: We intentionally do NOT clear these maps here:
            // - seriesByStruct (series cache for reuse)
            // - seriesKeyToChain (chain association for colors)
            // - mappingResidueSequResidueIndexComparativeByStruct (alignment mapping for selection)
            // - alignedResdiuesByAlignmentIndex (alignment index mapping for selection)
            // These are managed per-structure in createData/createDataComparative methods
            List<Structure> allComputedStructureList = structAllList.stream()
                    .filter(s -> nmaController.getFluctMapRawByMode(s) != null
                    && !nmaController.getFluctMapRawByMode(s).isEmpty())
                    .collect(Collectors.toList());

            // Comparative mode flucts + Structural alignment
            if (controller.isComparativeModeFlucts && controller.drawsAlignedView()) {
                StringBuilder sb = new StringBuilder("Comparative:");

                // each structure with its own modes, as its curve is drawn (B2c-3, T39: one structure's modes for all)
                String separator = " ";
                for (Structure struct : SharedMaps.values(savedStructuresForAlignmentMapByIndex)) {
                    sb.append(separator).append(struct.getName()).append(" Mode(s): ");
                    sb = getActiveModeStringBuider(struct, sb);
                    separator = ", ";
                }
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
            else if (controller.isComparativeModeFlucts && !controller.drawsAlignedView()) {
                StringBuilder sb = new StringBuilder("Comparative:");

                // Set xAxis label to AlignmentID
                plot.getDomainAxis().setLabel("Residue ID");

                // each structure with its own modes, as its curve is drawn (B2c-3, T39: one structure's modes for all)
                String separator = " ";
                for (Structure struct : allComputedStructureList) {
                    sb.append(separator).append(struct.getName()).append(" Mode(s): ");
                    sb = getActiveModeStringBuider(struct, sb);
                    separator = ", ";
                }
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
                                Color structureColor = getColorForStructure(struct, chain);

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
                Set<NMA> activeNMAs = nmaController.getActiveModes(structure);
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

                    // Force the tick units on the x-axis
                    configureFluctuationAxis();
                    updateChainAwareAxis();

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

                // ADD: Now add to mainCollection
                addSeriesToMainCollection(structure);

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
                    addSeriesToMainCollection(structure);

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

                    // ADD: Now add to mainCollection
                    addSeriesToMainCollection(structure);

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

                // ADD: Now add the newly computed series to mainCollection
                addSeriesToMainCollection(structure);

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
                    // Reuse existing series - add to mainCollection
                    addSeriesToMainCollection(structure);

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

                    // ADD: Now add the newly computed series to mainCollection
                    addSeriesToMainCollection(structure);

                    // Reset flags after recomputation
                    comparativeHasBeenChangedByStruct.put(structure, false);
                    alignmentToggleHasBeenChangedByStruct.put(structure, false);
                    chainFluctuationsHasBeenChangedByStruct.put(structure, false);
                }
            }
        }
    }

    /**
     * Adds all series for a structure from seriesByStruct to mainCollection.
     * Checks for duplicates before adding.
     */
    private void addSeriesToMainCollection(Structure structure) {
        ArrayList<Map.Entry<Long, XYSeries>> structureSeries = seriesByStruct.get(structure);
        if (structureSeries == null || structureSeries.isEmpty()) {
            return;
        }

        synchronized (mainCollectionLock) {
            for (Map.Entry<Long, XYSeries> seriesMapEntry : structureSeries) {
                if (seriesMapEntry != null && seriesMapEntry.getValue() != null) {
                    XYSeries series = seriesMapEntry.getValue();

                    // Check if series is already in collection to avoid duplicates
                    boolean alreadyExists = false;
                    for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                        if (mainCollection.getSeries(i).getKey().equals(series.getKey())) {
                            alreadyExists = true;
                            break;
                        }
                    }

                    if (!alreadyExists) {
                        try {
                            mainCollection.addSeries(series);
                        } catch (IllegalArgumentException e) {
                            LOG_FLUCTS.warn("Skipping duplicate series key during add: " + series.getKey());
                        }
                    }
                }
            }
        }
    }

    private void computeSeriesDataComparative(Structure structure, String alignedResidues) {
        int residueIndex = 0;
        ArrayList<Map.Entry<Long, XYSeries>> seriesList = new ArrayList<>();

        // REMOVED: mainCollection.setNotify(false);
        // Create a local list of series to add - we'll add to mainCollection later
        List<XYSeries> newSeries = new ArrayList<>();

        // One map for the whole structure rather than a lookup per residue; see
        // NMAController.getFluctuationsByStruct for why that mattered.
        Map<Residue, Double> fluctuationsByResidue = controller.getFluctuationsByStruct(structure);

        for (Chain chain : controller.getActiveChainFluctuationsListByStruct(structure)) {
            if (chain == null) {
                continue;
            }

            // 1. Get a guaranteed unique key for the FIRST series segment.
            long currentSeriesKey = getUniqueMainSeriesKey();
            XYSeries series = new XYSeries(currentSeriesKey);

            // IMPORTANT: Track chain for initial segment
            seriesKeyToChain.put(currentSeriesKey, chain);

            List<Residue> chainResidues = chain.getResidues().stream()
                    .filter(r -> NetworkNodes.isPolymerResidueWithCa(r))
                    .collect(Collectors.toList());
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
                        double value = fluctuationsByResidue.getOrDefault(residue, 0.0);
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
                            newSeries.add(series);  // CHANGED: Add to local list, not mainCollection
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
                newSeries.add(series);  // CHANGED: Add to local list, not mainCollection
            }
        }

        // Store in seriesByStruct - this is the CACHE
        seriesByStruct.put(structure, seriesList);

        // REMOVED: mainCollection.setNotify(true);
        // NOTE: Caller is responsible for adding to mainCollection if needed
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

    private synchronized void computeSeriesData(Structure structure) {
        if (controller.getFluctuationsComputationCompleteByStruct(structure) == null
                || !controller.getFluctuationsComputationCompleteByStruct(structure)) {
            LOG_FLUCTS.info("Fluctuations not ready for structure: " + structure.getName());
            return;
        }

        // CRITICAL: Verify fluctuation data is actually available
        List<NMA> activeNMAs = new ArrayList<>(controller.getActiveModes(structure));
        if (activeNMAs != null && !activeNMAs.isEmpty()) {
            if (!controller.areFluctuationsAvailable(structure, activeNMAs)) {
                LOG_FLUCTS.error("computeSeriesData called but fluctuations not ready for: "
                        + structure.getName());
                return; // Return empty series
            }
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
        // REMOVED: List<XYSeries> seriesToAdd = new ArrayList<>();

        try {
            // One map for the whole structure rather than a lookup per residue; see
            // NMAController.getFluctuationsByStruct for why that mattered.
            Map<Residue, Double> fluctuationsByResidue = controller.getFluctuationsByStruct(structure);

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
                        if (!NetworkNodes.isPolymerResidueWithCa(residue)) {
                            // No point for a residue that is no node; the chain offset still counts it
                            lastSequenceNumber = residue.getSequenceNumber();
                            continue;
                        }
                        double value = 0d;
                        try {
                            value = fluctuationsByResidue.getOrDefault(residue, 0.0);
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
                    // Log series bounds
                    LOG_FLUCTS.info("SERIES COMPLETE: structure=" + structure.getName()
                            + ", chain=" + chain.getIdentifier()
                            + ", key=" + uniqueKey
                            + ", itemCount=" + series.getItemCount()
                            + ", minY=" + series.getMinY()
                            + ", maxY=" + series.getMaxY());

                    // Store the series with its key - ONLY in seriesByStruct
                    seriesList.add(new SimpleEntry<>(uniqueKey, series));
                    // REMOVED: seriesToAdd.add(series);
                }

                offset += lastSequenceNumber; // Update the offset for the next chain
            }

            // REMOVED: synchronized block adding to mainCollection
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
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::recomputeSelections);
            return;
        }

        if (isRecomputingSelections) {
            LOG_FLUCTS.debug("Already recomputing selections - skipping");
            return;
        }

        // Get the selection renderer upfront
        XYPlot plot = (XYPlot) getChart().getPlot();
        XYLineAndShapeRenderer selectionRenderer = (XYLineAndShapeRenderer) plot.getRenderer(1);
        if (selectionRenderer == null) {
            LOG_FLUCTS.warn("Selection renderer is null - cannot render selections");
            return;
        }

        // CRITICAL: In non-comparative mode, determine displayed structure using unified logic
        if (!controller.isComparativeModeFlucts) {
            // ============ UNIFIED: Use FluctuationPanel's own logic to determine displayed structure ============
            Structure displayedStructure = getActiveStructure();

            // Fallback chain if getActiveStructure() returns null
            if (displayedStructure == null) {
                if (currentlyDisplayedStructure != null) {
                    displayedStructure = currentlyDisplayedStructure;
                } else {
                    HashSet<Structure> selectedStructures = controller.getSelectedStructuresFromFirst();
                    if (selectedStructures != null && !selectedStructures.isEmpty()) {
                        if (selectedStructures.size() > 1) {
                            displayedStructure = controller.getPreviousStructure();
                        } else {
                            displayedStructure = selectedStructures.iterator().next();
                        }
                    }
                }
            }

            if (displayedStructure == null) {
                LOG_FLUCTS.info("No structure currently displayed - clearing selections");
                selectedCollection.removeAllSeries();
                return;
            }

            // Wait if the displayed structure is still computing
            if (controller.isFluctuationComputationInProgress(displayedStructure)) {
                LOG_FLUCTS.debug("Displayed structure still computing - deferring selection recomputation");
                Timer retryTimer = new Timer(200, e -> recomputeSelections());
                retryTimer.setRepeats(false);
                retryTimer.start();
                return;
            }

            LOG_FLUCTS.info("=== NON-COMPARATIVE MODE: Processing selections for displayed structure: "
                    + displayedStructure.getName() + " ===");

            try {
                isRecomputingSelections = true;
                selectedCollection.removeAllSeries();
                resetSelectionKeys();

                // Process selections ONLY for the displayed structure
                List<ProcessedSeries> processedSeries = processAllSelections(displayedStructure);

                int seriesIndex = 0;
                for (ProcessedSeries ps : processedSeries) {
                    if (ps.series != null && ps.series.getItemCount() > 0) {
                        selectedCollection.addSeries(ps.series);

                        // Apply color and shape to the renderer
                        if (ps.color != null) {
                            selectionRenderer.setSeriesPaint(seriesIndex, ps.color.toColor());
                        }
                        if (ps.shape != null) {
                            selectionRenderer.setSeriesShape(seriesIndex, ps.shape);
                        }
                        selectionRenderer.setSeriesShapesVisible(seriesIndex, true);
                        selectionRenderer.setSeriesLinesVisible(seriesIndex, false);

                        LOG_FLUCTS.info("Added selection series: " + ps.series.getKey()
                                + " with " + ps.series.getItemCount() + " points"
                                + ", color=" + ps.color);
                        seriesIndex++;
                    }
                }

                LOG_FLUCTS.info("Selection recomputation complete for displayed structure: "
                        + displayedStructure.getName());

            } finally {
                isRecomputingSelections = false;
            }

        } else {
            // COMPARATIVE MODE: Process selections for all structures with computed fluctuations
            List<Structure> allStructures = structureController.getStructures();

            if (allStructures == null || allStructures.isEmpty()) {
                LOG_FLUCTS.info("No structures available - clearing selections");
                selectedCollection.removeAllSeries();
                return;
            }

            // Filter to structures that have computed fluctuations
            List<Structure> structuresWithFluctuations = allStructures.stream()
                    .filter(s -> controller.getFluctuationsComputationCompleteByStruct(s) != null
                    && controller.getFluctuationsComputationCompleteByStruct(s))
                    .collect(Collectors.toList());

            LOG_FLUCTS.info("=== COMPARATIVE MODE: Processing selections for "
                    + structuresWithFluctuations.size() + " structures ===");

            // Wait if any structure is computing
            for (Structure struct : structuresWithFluctuations) {
                if (controller.isFluctuationComputationInProgress(struct)) {
                    LOG_FLUCTS.debug("Structure " + struct.getName()
                            + " still computing - deferring selection recomputation");
                    Timer retryTimer = new Timer(200, e -> recomputeSelections());
                    retryTimer.setRepeats(false);
                    retryTimer.start();
                    return;
                }
            }

            try {
                isRecomputingSelections = true;
                selectedCollection.removeAllSeries();
                resetSelectionKeys();

                int seriesIndex = 0;

                for (Structure struct : structuresWithFluctuations) {
                    LOG_FLUCTS.info("Processing selections for structure: " + struct.getName());
                    List<ProcessedSeries> processedSeries = processAllSelections(struct);

                    for (ProcessedSeries ps : processedSeries) {
                        if (ps.series != null && ps.series.getItemCount() > 0) {
                            selectedCollection.addSeries(ps.series);

                            if (ps.color != null) {
                                selectionRenderer.setSeriesPaint(seriesIndex, ps.color.toColor());
                            }
                            if (ps.shape != null) {
                                selectionRenderer.setSeriesShape(seriesIndex, ps.shape);
                            }
                            selectionRenderer.setSeriesShapesVisible(seriesIndex, true);
                            selectionRenderer.setSeriesLinesVisible(seriesIndex, false);

                            LOG_FLUCTS.info("Added selection series: " + ps.series.getKey()
                                    + " with " + ps.series.getItemCount() + " points"
                                    + ", color=" + ps.color
                                    + ", structure=" + struct.getName());
                            seriesIndex++;
                        }
                    }
                }

                LOG_FLUCTS.info("Selection recomputation complete for all "
                        + structuresWithFluctuations.size() + " structures");

            } finally {
                isRecomputingSelections = false;
            }
        }

        // Log final state
        LOG_FLUCTS.info("=== SELECTION STATE AFTER RECOMPUTATION ===");
        LOG_FLUCTS.info("Selected collection series count: " + selectedCollection.getSeriesCount());
        LOG_FLUCTS.info("Main collection series count: " + mainCollection.getSeriesCount());
        LOG_FLUCTS.info("=========================================");
    }

    private Timer selectionRecomputeTimer = null;
    private final Object selectionTimerLock = new Object();

    /**
     * Schedules a selection recompute after the specified delay. Cancels any
     * pending recompute to avoid accumulation.
     *
     * @param delayMs Delay in milliseconds before recomputing
     */
    private void scheduleSelectionRecompute(int delayMs) {
        synchronized (selectionTimerLock) {
            // Cancel any pending timer
            if (selectionRecomputeTimer != null && selectionRecomputeTimer.isRunning()) {
                selectionRecomputeTimer.stop();
            }

            // Schedule new timer
            selectionRecomputeTimer = new Timer(delayMs, e -> {
                recomputeSelections();
            });
            selectionRecomputeTimer.setRepeats(false);
            selectionRecomputeTimer.start();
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
        loadRebuildRetriesRemaining = 0;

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
     * Process all active selections for the given structure and return
     * processed series. Only processes selections that are relevant to the
     * currently displayed structure.
     */
    private List<ProcessedSeries> processAllSelections(Structure structure) {
        List<ProcessedSeries> allProcessedSeries = new ArrayList<>();

        if (structure == null) {
            return allProcessedSeries;
        }

        // ============ NEW: In non-comparative mode, only process displayed structure ============
        if (!controller.isComparativeModeFlucts) {
            Structure displayedStructure = controller.getCurrentlyDisplayedFluctuationStructure();
            if (displayedStructure == null || !displayedStructure.equals(structure)) {
                LOG_FLUCTS.debug("Structure " + structure.getName()
                        + " is not displayed - skipping selection processing");
                return allProcessedSeries;
            }
        }

        List<GlobalSelection> activeSelections = selectionController.getActiveSelections();

        for (GlobalSelection selection : activeSelections) {
            if (selection == null || selection.isEmpty()) {
                continue;
            }

            List<ProcessedSeries> processedSeries;

            if (controller.isComparativeModeFlucts) {
                if (controller.drawsAlignedView()) {
                    processedSeries = processComparativeAlignedSelection(structure, selection);
                } else {
                    processedSeries = processComparativeNonAlignedSelection(selection);
                }
            } else {
                processedSeries = processNonComparativeSelection(structure, selection);
            }

            allProcessedSeries.addAll(processedSeries);
        }

        return allProcessedSeries;
    }

    /**
     * Process a selection in non-comparative mode CRITICAL: Only processes
     * residues from the currently displayed structure
     *
     * @param structure The structure to process (should match displayed
     * structure)
     * @param selection The global selection to process
     * @return List of processed series with rendering properties
     */
    private List<ProcessedSeries> processNonComparativeSelection(Structure structure,
            GlobalSelection selection) {

        List<ProcessedSeries> result = new ArrayList<>();

        if (structure == null) {
            LOG_FLUCTS.warn("processNonComparativeSelection called with null structure");
            return result;
        }

        // ============ UNIFIED FIX: Determine displayed structure using FluctuationPanel's own logic ============
        Structure displayedStructure = getActiveStructure();

        if (displayedStructure == null) {
            if (currentlyDisplayedStructure != null) {
                displayedStructure = currentlyDisplayedStructure;
            } else {
                HashSet<Structure> selectedStructures = controller.getSelectedStructuresFromFirst();
                if (selectedStructures != null && !selectedStructures.isEmpty()) {
                    if (selectedStructures.size() > 1) {
                        displayedStructure = controller.getPreviousStructure();
                    } else {
                        displayedStructure = selectedStructures.iterator().next();
                    }
                }
            }
        }

        if (displayedStructure == null) {
            LOG_FLUCTS.debug("Could not determine displayed structure in FluctuationPanel");
            return result;
        }

        if (!displayedStructure.equals(structure)) {
            LOG_FLUCTS.debug("Structure " + structure.getName() + " is not currently displayed "
                    + "(displayed: " + displayedStructure.getName() + ") - skipping selection rendering");
            return result;
        }

        LOG_FLUCTS.info("Processing selection for DISPLAYED structure: " + structure.getName());

        // Check if we have actual chart data
        boolean hasChartData = false;
        if (seriesByStruct.get(structure) != null && !seriesByStruct.get(structure).isEmpty()) {
            hasChartData = true;
        } else if (mainCollection != null && mainCollection.getSeriesCount() > 0) {
            hasChartData = true;
        }

        if (!hasChartData) {
            LOG_FLUCTS.warn("No chart data available for structure: " + structure.getName()
                    + " - skipping selection processing");
            return result;
        }

        // Get displayed chains with fallback
        List<Chain> displayedChainsList = controller.getActiveChainFluctuationsListByStruct(structure);
        if (displayedChainsList == null || displayedChainsList.isEmpty()) {
            List<String> tempChains = controller.getTempComputedForChainListByStruct(structure);
            if (tempChains != null && !tempChains.isEmpty()) {
                displayedChainsList = structure.getChains().stream()
                        .filter(c -> tempChains.contains(c.getIdentifier()))
                        .collect(Collectors.toList());
                LOG_FLUCTS.debug("Using fallback chain list for " + structure.getName() + ": " + tempChains);
            }
        }

        if (displayedChainsList == null || displayedChainsList.isEmpty()) {
            LOG_FLUCTS.info("processNonComparativeSelection: No displayed chains for " + structure.getName());
            return result;
        }

        Set<String> displayedChainSet = displayedChainsList.stream()
                .map(Chain::getIdentifier)
                .collect(Collectors.toSet());

        // Build chain offset map using EXACT same logic as computeSeriesData
        Map<String, Integer> chainOffsets = new HashMap<>();
        int currentOffset = 0;
        for (Chain chain : displayedChainsList) {
            chainOffsets.put(chain.getIdentifier(), currentOffset);

            int lastSequenceNumber = 0;
            for (Residue r : chain.getResidues()) {
                if (r.isAminoAcid() && !r.isSolvent()) {
                    lastSequenceNumber = r.getSequenceNumber();
                }
            }
            currentOffset += lastSequenceNumber;
        }

        // Get residues from the displayed structure
        // CRITICAL FIX: Get residues DIRECTLY from the structure's StructureSelection
        // This avoids TreeSet collision that can occur in getResidues()
        StructureSelection structureSelection = selection.getStructureSelections().get(structure);
        if (structureSelection == null) {
            LOG_FLUCTS.debug("No StructureSelection for " + structure.getName());
            return result;
        }
        List<Residue> residuesFromActiveStructureOnly = structureSelection.getResidues().stream()
                .filter(r -> r.isAminoAcid() && !r.isSolvent())
                .filter(r -> displayedChainSet.contains(r.getChain().getIdentifier()))
                .collect(Collectors.toList());

        if (residuesFromActiveStructureOnly.isEmpty()) {
            LOG_FLUCTS.debug("No residues from displayed structure " + structure.getName() + " in selection");
            return result;
        }

        LOG_FLUCTS.info("Found " + residuesFromActiveStructureOnly.size()
                + " residues from " + structure.getName() + " in selection");

        // ============ KEY FIX: Build list of (x, y) pairs, then sort by x before adding to series ============
        List<double[]> dataPoints = new ArrayList<>();

        // One map for the whole structure rather than a lookup per residue; see
        // NMAController.getFluctuationsByStruct for why that mattered.
        Map<Residue, Double> fluctuationsByResidue = controller.getFluctuationsByStruct(structure);

        for (Residue residue : residuesFromActiveStructureOnly) {
            if (!NetworkNodes.isPolymerResidueWithCa(residue)) {
                continue;
            }
            try {
                double fluctuation = 0.0;
                try {
                    fluctuation = fluctuationsByResidue.getOrDefault(residue, 0.0);
                } catch (Exception e) {
                    LOG_FLUCTS.debug("Could not get fluctuation for residue "
                            + residue.getSequenceNumber() + ": " + e.getMessage());
                    continue;
                }

                int chainOffset = chainOffsets.getOrDefault(residue.getChain().getIdentifier(), 0);
                double xCoordinate = residue.getSequenceNumber() + chainOffset;

                dataPoints.add(new double[]{xCoordinate, fluctuation});

            } catch (Exception e) {
                LOG_FLUCTS.error("Error processing residue: " + residue.getSequenceNumber(), e);
            }
        }

        // ============ CRITICAL: Sort by x-coordinate before adding to XYSeries ============
        dataPoints.sort(Comparator.comparingDouble(p -> p[0]));

        // Create series and add sorted points
        int uniqueKey = getUniqueSelectionKey();
        XYSeries series = new XYSeries(uniqueKey);

        for (double[] point : dataPoints) {
            series.add(point[0], point[1]);
        }

        // Only add non-empty series
        if (!series.isEmpty()) {
            ColoringStrategy uniform = selectionColorController.getColoringStrategy(
                    SelectionColorController.getDefault().UNIFORM_COLORING_TYPE,
                    SelectionUniformColoringStrategy.NAME);
            ColorProfile profile = selectionColorController.getColorProfile(
                    SelectionColoringGroup.ATOMS_AND_BONDS, selection);
            Color color = uniform.getColor(selection.getId(), profile);
            Shape shape = ShapeUtilities.createDiamond(5f);

            result.add(new ProcessedSeries(series, color, shape));

            LOG_FLUCTS.info("Created non-comparative selection series: structure=" + structure.getName()
                    + ", points=" + series.getItemCount()
                    + ", color=" + color);
        } else {
            LOG_FLUCTS.warn("No points added to selection series for structure " + structure.getName());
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

        // Process each structure independently with its own chain configuration
        for (Structure struct : structureController.getStructures()) {

            // FIX: Use activeChainFluctuationsListByStruct (display/filter chains)
            List<Chain> displayedChainsListForStruct = controller.getActiveChainFluctuationsListByStruct(struct);
            if (displayedChainsListForStruct == null || displayedChainsListForStruct.isEmpty()) {
                LOG_FLUCTS.info("processComparativeNonAlignedSelection: No displayed chains for " + struct.getName());
                continue;
            }

            Set<String> displayedChainSetForStruct = displayedChainsListForStruct.stream()
                    .map(Chain::getIdentifier)
                    .collect(Collectors.toSet());

            // Get chains DIRECTLY from the structure's StructureSelection
            StructureSelection structSelForStruct = selection.getStructureSelections().get(struct);
            if (structSelForStruct == null || structSelForStruct.getResidues().isEmpty()) {
                continue;
            }

            Map<String, Chain> chainMap = structSelForStruct.getResidues().stream()
                    .map(r -> r.getChain())
                    .filter(chain -> displayedChainSetForStruct.contains(chain.getIdentifier()))
                    .collect(Collectors.toMap(
                            chain -> chain.getStructure().getId() + "-" + chain.getId(),
                            Function.identity(),
                            (existing, replacement) -> existing));

            List<Chain> uniqueChainList = new ArrayList<>(chainMap.values());

            if (!uniqueChainList.isEmpty()
                    && controller.getActiveChainFluctuationsListByStruct(struct) != null
                    && uniqueChainList.stream().anyMatch(
                            controller.getActiveChainFluctuationsListByStruct(struct)::contains)) {

                // Get structure-specific residues FILTERED by displayed chains
                List<Residue> residuesStructureSelectionsFiltered = Collections.emptyList();
                if (selection.getStructureSelections().containsKey(struct)) {
                    residuesStructureSelectionsFiltered = selection.getStructureSelections()
                            .get(struct).getResidues().stream()
                            .filter(r -> r.isAminoAcid() && !r.isSolvent())
                            .filter(r -> displayedChainSetForStruct.contains(r.getChain().getIdentifier()))
                            .collect(Collectors.toList());
                }

                if (residuesStructureSelectionsFiltered.isEmpty()) {
                    continue;
                }

                // Create series with unique key
                int uniqueKey = getUniqueSelectionKey();
                XYSeries series = new XYSeries(uniqueKey);

                // FIX: Build chain offset map using EXACT same logic as computeSeriesData
                Map<String, Integer> chainOffsets = new HashMap<>();
                int currentOffset = 0;
                for (Chain chain : displayedChainsListForStruct) {
                    chainOffsets.put(chain.getIdentifier(), currentOffset);

                    // EXACT match to computeSeriesData logic
                    int lastSequenceNumber = 0;
                    for (Residue r : chain.getResidues()) {
                        if (r.isAminoAcid() && !r.isSolvent()) {
                            lastSequenceNumber = r.getSequenceNumber();
                        }
                    }
                    currentOffset += lastSequenceNumber;
                }

                // One map for the whole structure rather than a lookup per residue; see
                // NMAController.getFluctuationsByStruct for why that mattered.
                Map<Residue, Double> fluctuationsByResidue = controller.getFluctuationsByStruct(struct);

                // Add data points with proper offset calculation
                for (Residue residue : residuesStructureSelectionsFiltered) {
                    if (!NetworkNodes.isPolymerResidueWithCa(residue)) {
                        continue;
                    }
                    try {
                        double fluctuation = fluctuationsByResidue.getOrDefault(residue, 0.0);

                        // FIX: Calculate x-coordinate using the same logic as computeSeriesData
                        int chainOffset = chainOffsets.getOrDefault(residue.getChain().getIdentifier(), 0);
                        int xCoordinate = residue.getSequenceNumber() + chainOffset;

                        series.add(xCoordinate, fluctuation);
                    } catch (Exception e) {
                        LOG_FLUCTS.error("Error getting fluctuation for residue: "
                                + residue.getSequenceNumber(), e);
                    }
                }

                // Only add non-empty series
                if (!series.isEmpty()) {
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
     * Debug method to log current selection state
     */
    private void logSelectionState(String context) {
        LOG_FLUCTS.info("=== SELECTION STATE: " + context + " ===");
        LOG_FLUCTS.info("Selected collection series count: " + selectedCollection.getSeriesCount());
        LOG_FLUCTS.info("Main collection series count: " + mainCollection.getSeriesCount());
        LOG_FLUCTS.info("Active selections: " + selectionController.getActiveSelectionCount());
        LOG_FLUCTS.info("Comparative mode: " + controller.isComparativeModeFlucts);
        LOG_FLUCTS.info("Alignment mode: " + controller.drawsAlignedView());

        if (getChart() != null) {
            XYPlot plot = (XYPlot) getChart().getPlot();
            XYItemRenderer renderer1 = plot.getRenderer(1);
            LOG_FLUCTS.info("Selection renderer exists: " + (renderer1 != null));
            LOG_FLUCTS.info("Selection renderer type: " + (renderer1 != null ? renderer1.getClass().getSimpleName() : "null"));
        }
        LOG_FLUCTS.info("==============================");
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

        LOG_FLUCTS.info("processComparativeAlignedSelection: structure="
                + (structure != null ? structure.getName() : "null"));

        // Process each structure independently
        for (Structure struct : structureController.getStructures()) {

            // Use activeChainFluctuationsListByStruct (display/filter chains)
            List<Chain> displayedChainsListForStruct = controller.getActiveChainFluctuationsListByStruct(struct);
            if (displayedChainsListForStruct == null || displayedChainsListForStruct.isEmpty()) {
                LOG_FLUCTS.info("processComparativeAlignedSelection: No displayed chains for " + struct.getName());
                continue;
            }

            Set<String> displayedChainSetForStruct = displayedChainsListForStruct.stream()
                    .map(Chain::getIdentifier)
                    .collect(Collectors.toSet());

            // Get residues from selection filtered by displayed chains
            List<Residue> residuesStructureSelectionsFiltered = Collections.emptyList();
            if (selection.getStructureSelections().containsKey(struct)) {
                residuesStructureSelectionsFiltered = selection.getStructureSelections()
                        .get(struct).getResidues().stream()
                        .filter(r -> r.isAminoAcid() && !r.isSolvent())
                        .filter(r -> displayedChainSetForStruct.contains(r.getChain().getIdentifier()))
                        .collect(Collectors.toList());
            }

            if (residuesStructureSelectionsFiltered.isEmpty()) {
                continue;
            }

            int uniqueKey = getUniqueSelectionKey();
            XYSeries series = new XYSeries(uniqueKey);

            // Use alignment mapping
            // FIX: Synchronized access and null safety
            List<Map.Entry<Integer, Residue>> structMappingList;
            synchronized (mappingLock) {
                structMappingList = mappingResidueSequResidueIndexComparativeByStruct.get(struct);
                if (structMappingList != null) {
                    structMappingList = new ArrayList<>(structMappingList); // Defensive copy
                }
            }

            // One map for the whole structure rather than a lookup per residue; see
            // NMAController.getFluctuationsByStruct for why that mattered.
            Map<Residue, Double> fluctuationsByResidue = controller.getFluctuationsByStruct(struct);

            if (structMappingList != null && !structMappingList.isEmpty()) {
                for (Residue residue : residuesStructureSelectionsFiltered) {
                    int residueSeqNum = residue.getSequenceNumber();

                    Optional<Integer> alignmentIndexOpt = structMappingList.stream()
                            .filter(mapEntry -> mapEntry.getValue().getSequenceNumber() == residueSeqNum
                            && mapEntry.getValue().getChain().equals(residue.getChain()))
                            .map(Map.Entry::getKey)
                            .findFirst();

                    if (alignmentIndexOpt.isPresent()) {
                        try {
                            double fluctuation = fluctuationsByResidue.getOrDefault(residue, 0.0);
                            int alignmentIndex = alignmentIndexOpt.get();
                            series.add(alignmentIndex, fluctuation);

                            LOG_FLUCTS.debug("Alignment point: struct=" + struct.getName()
                                    + ", residue=" + residueSeqNum
                                    + ", chain=" + residue.getChain().getIdentifier()
                                    + ", alignIdx=" + alignmentIndex
                                    + ", fluct=" + fluctuation);
                        } catch (Exception e) {
                            LOG_FLUCTS.error("Error getting fluctuation for residue: "
                                    + residueSeqNum, e);
                        }
                    }
                }
            }

            // Only add non-empty series
            if (!series.isEmpty()) {
                ColoringStrategy uniform = selectionColorController.getColoringStrategy(
                        SelectionColorController.getDefault().UNIFORM_COLORING_TYPE,
                        SelectionUniformColoringStrategy.NAME);
                ColorProfile profile = selectionColorController.getColorProfile(
                        SelectionColoringGroup.ATOMS_AND_BONDS, selection);
                Color color = uniform.getColor(selection.getId(), profile);
                Shape shape = LINE_CHART_SHAPES[result.size() % LINE_CHART_SHAPES.length];

                result.add(new ProcessedSeries(series, color, shape));

                LOG_FLUCTS.info("Created alignment series: struct=" + struct.getName()
                        + ", points=" + series.getItemCount()
                        + ", color=" + color);
            } else {
                LOG_FLUCTS.warn("No points added to alignment series for struct=" + struct.getName());
            }
        }

        LOG_FLUCTS.info("processComparativeAlignedSelection returning " + result.size() + " series");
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

            drawChainBoundarySeparators(g2d, area);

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
                 */
                if (!controller.isComparativeModeFlucts) {
                    // ============ CRITICAL FIX: Only render selections for displayed structure ============
                    Structure displayedStructure = controller.getCurrentlyDisplayedFluctuationStructure();
                    if (displayedStructure == null) {
                        LOG_FLUCTS.debug("paintComponent: No structure displayed, skipping selection");
                        continue; // No structure displayed, skip this selection
                    }

                    // CRITICAL: Get residues DIRECTLY from the displayed structure's StructureSelection
                    StructureSelection displayedStructureSel = selection1.getStructureSelections().get(displayedStructure);
                    if (displayedStructureSel == null) {
                        LOG_FLUCTS.debug("No StructureSelection for displayed structure " + displayedStructure.getName());
                        continue;
                    }
                    Set<Residue> selectedResFromDisplayedStructure = displayedStructureSel.getResidues().stream()
                            .filter(r -> r.isAminoAcid() && !r.isSolvent())
                            .collect(Collectors.toSet());

                    if (selectedResFromDisplayedStructure.isEmpty()) {
                        LOG_FLUCTS.debug("Selection contains no residues from displayed structure "
                                + displayedStructure.getName() + " - skipping highlight bars");
                        continue; // This selection is for a different structure
                    }

                    // Get displayed chains for the displayed structure
                    List<String> displayedChains = controller.getTempComputedForChainListByStruct(displayedStructure);
                    Set<String> displayedChainSet = (displayedChains != null)
                            ? new HashSet<>(displayedChains)
                            : Collections.emptySet();

                    if (displayedChainSet.isEmpty()) {
                        continue;  // Skip - no chains displayed for this structure
                    }

                    // Further filter to only displayed chains
                    Set<Residue> selectedResFilteredByChains = selectedResFromDisplayedStructure.stream()
                            .filter(r -> displayedChainSet.contains(r.getChain().getIdentifier()))
                            .collect(Collectors.toSet());

                    if (selectedResFilteredByChains.isEmpty()) {
                        continue; // No residues in displayed chains
                    }

                    // Check if this structure has structure selections registered
                    if (selectionController.getStructureSelections(displayedStructure) != null
                            && !selectionController.getStructureSelections(displayedStructure).isEmpty()) {

                        // Build sequences using ONLY residues from displayed structure
                        sequences1 = getSequencesFiltered(selectedResFilteredByChains, displayedStructure);

                        if (sequences1 != null && !sequences1.isEmpty()) {
                            drawSelectionCases(sequences1, dataArea, g2d, color1, spaceX);
                        }
                    }

                    /**
                     * Comparative mode Fluctuations + NOT Structural Alignment
                     */
                } else {
                    // ========== FIX: Build filtered residue set per-structure ==========
                    // Each structure has its own chain configuration for NMA computation
                    Set<Residue> allStructResiduesFiltered = new HashSet<>();

                    for (Structure struct : structureController.getStructures()) {
                        // Get displayed chains for THIS specific structure
                        List<String> displayedChainsForStruct = controller.getTempComputedForChainListByStruct(struct);
                        if (displayedChainsForStruct == null || displayedChainsForStruct.isEmpty()) {
                            continue;
                        }
                        Set<String> displayedChainSetForStruct = new HashSet<>(displayedChainsForStruct);

                        // Get residues from this structure's selection, filtered by its displayed chains
                        if (selection1.getStructureSelections().containsKey(struct)
                                && selection1.getStructureSelections().get(struct) != null) {
                            Set<Residue> structResidues = selection1.getStructureSelections()
                                    .get(struct).getResidues().stream()
                                    .filter(r -> r.isAminoAcid() && !r.isSolvent())
                                    .filter(r -> displayedChainSetForStruct.contains(r.getChain().getIdentifier()))
                                    .collect(Collectors.toSet());
                            allStructResiduesFiltered.addAll(structResidues);
                        }
                    }

                    List<Residue> orderedResidues = new ArrayList<>(allStructResiduesFiltered);
                    orderedResidues.sort(Comparator.comparing((Residue res) -> res.getChain().getIdentifier())
                            .thenComparingInt(res -> res.getSequenceNumber()));

                    // Comparative Mode Flucts + NOT Structure alignment
                    if (!controller.drawsAlignedView()) {

                        // ========== FIXED: Build sequences with proper gap handling and chain-aware coordinates ==========
                        sequences1 = new HashSet<>();

                        // Group residues by structure first
                        Map<Structure, List<Residue>> residuesByStructure = new LinkedHashMap<>();
                        for (Residue r : orderedResidues) {
                            residuesByStructure.computeIfAbsent(r.getStructure(), k -> new ArrayList<>()).add(r);
                        }

                        // Process each structure's residues with proper filtering and coordinate calculation
                        for (Structure struct : residuesByStructure.keySet()) {
                            List<Residue> structResidues = residuesByStructure.get(struct);

                            // Get display/filter chains for this structure
                            List<Chain> displayedChainsList = controller.getActiveChainFluctuationsListByStruct(struct);
                            if (displayedChainsList == null || displayedChainsList.isEmpty()) {
                                continue;
                            }

                            Set<String> displayedChainSet = displayedChainsList.stream()
                                    .map(Chain::getIdentifier)
                                    .collect(Collectors.toSet());

                            // Filter to displayed chains and sort by filtered coordinates
                            List<Residue> filteredResidues = structResidues.stream()
                                    .filter(r -> displayedChainSet.contains(r.getChain().getIdentifier()))
                                    .sorted(Comparator.comparingInt(r -> resolveResidueSequenceFiltered(r, struct)))
                                    .collect(Collectors.toList());

                            if (filteredResidues.isEmpty()) {
                                continue;
                            }

                            // Build sequences with gap detection (original logic preserved)
                            int i = 0;
                            while (i < filteredResidues.size() && (!filteredResidues.get(i).isAminoAcid()
                                    || filteredResidues.get(i).isSolvent())) {
                                i++;
                            }

                            if (i < filteredResidues.size()) {
                                int startSeq = resolveResidueSequenceFiltered(filteredResidues.get(i), struct);
                                int currentSeq = startSeq;

                                for (i = i + 1; i < filteredResidues.size(); i++) {
                                    Residue currentResidue = filteredResidues.get(i);

                                    if (currentResidue.isAminoAcid() && !currentResidue.isSolvent()) {
                                        int prevSeq = resolveResidueSequenceFiltered(filteredResidues.get(i - 1), struct);
                                        currentSeq = resolveResidueSequenceFiltered(currentResidue, struct);

                                        // Gap detection: if not consecutive, close current sequence and start new one
                                        if (currentSeq - prevSeq != 1) {
                                            sequences1.add(new ResidueSequence(startSeq, prevSeq));
                                            startSeq = currentSeq;
                                        }
                                    }
                                }

                                // Add the final sequence
                                sequences1.add(new ResidueSequence(startSeq, currentSeq));
                            }
                        }

                        // Draw the sequences
                        if (!sequences1.isEmpty()) {
                            if (selectionController.getActiveSelectionCount() == 1) {
                                for (ResidueSequence sequence : sequences1) {
                                    drawSelection(dataArea, g2d, sequence, color1, spaceX);
                                }
                            } else {
                                // The selection is one selection across multiple structures
                                // ========== FIX: Filter per-structure by its own displayed chains ==========
                                for (Structure struct : structureController.getStructures()) {
                                    List<String> displayedChainsForStruct = controller.getTempComputedForChainListByStruct(struct);
                                    if (displayedChainsForStruct == null || displayedChainsForStruct.isEmpty()) {
                                        continue;
                                    }
                                    Set<String> displayedChainSetForStruct = new HashSet<>(displayedChainsForStruct);

                                    StructureSelection structSel = selection1.getStructureSelections().get(struct);
                                    Set<Residue> structureResidues;
                                    if (structSel != null) {
                                        structureResidues = structSel.getResidues().stream()
                                                .filter(r -> r.isAminoAcid() && !r.isSolvent())
                                                .filter(r -> displayedChainSetForStruct.contains(r.getChain().getIdentifier()))
                                                .collect(Collectors.toSet());
                                    } else {
                                        structureResidues = Collections.emptySet();
                                    }

                                    if (!structureResidues.isEmpty()) {
                                        sequences1 = getSequencesFiltered(structureResidues, struct);
                                        drawSelectionCases(sequences1, dataArea, g2d, color1, spaceX);
                                    }
                                }
                            }
                        }

                        /**
                         * Comparative mode Fluctuations + Structure Alignment
                         * Alignment Index starts at 0
                         */
                    } else {
                        // Alignment mode: use alignment indices, NOT chain-filtered coordinates
                        int i = 0;
                        sequences1 = new HashSet<>();

                        if (!orderedResidues.isEmpty()) {
                            // Skip non-amino acids at start
                            while (i < orderedResidues.size()
                                    && (!orderedResidues.get(i).isAminoAcid() || orderedResidues.get(i).isSolvent())) {
                                i++;
                            }

                            if (i < orderedResidues.size()
                                    && alignedResdiuesByAlignmentIndex.get(orderedResidues.get(i)) != null) {

                                int startSeq = alignedResdiuesByAlignmentIndex.get(orderedResidues.get(i));
                                int currentSeq = alignedResdiuesByAlignmentIndex.get(orderedResidues.get(i));

                                for (i = i + 1; i < orderedResidues.size(); i++) {
                                    if (orderedResidues.get(i).isAminoAcid() && !orderedResidues.get(i).isSolvent()) {

                                        if (alignedResdiuesByAlignmentIndex.get(orderedResidues.get(i - 1)) != null
                                                && alignedResdiuesByAlignmentIndex.get(orderedResidues.get(i)) != null) {

                                            int prevSeq = alignedResdiuesByAlignmentIndex.get(orderedResidues.get(i - 1));
                                            currentSeq = alignedResdiuesByAlignmentIndex.get(orderedResidues.get(i));

                                            // Gap detection in alignment
                                            if (currentSeq - prevSeq != 1) {
                                                sequences1.add(new ResidueSequence(startSeq, prevSeq));
                                                startSeq = currentSeq;
                                            }
                                        }
                                    }
                                }
                                sequences1.add(new ResidueSequence(startSeq, currentSeq));
                            }

                            // Draw sequences - alignment mode uses alignment coordinates directly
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

    /**
     * Resolves residue sequence number with proper chain offset calculation
     * Uses the DISPLAY/FILTER chains, not computation chains
     */
    private int resolveResidueSequenceFiltered(Residue residue, Structure structure) {
        // Use display/filter chains (same as chart data generation)
        List<Chain> displayedChainsList = controller.getActiveChainFluctuationsListByStruct(structure);
        if (displayedChainsList == null || displayedChainsList.isEmpty()) {
            return residue.getSequenceNumber();
        }

        // Build offset map using EXACT same logic as computeSeriesData
        Map<String, Integer> chainOffsets = new HashMap<>();
        int currentOffset = 0;
        for (Chain chain : displayedChainsList) {
            chainOffsets.put(chain.getIdentifier(), currentOffset);

            // EXACT match to computeSeriesData logic
            int lastSequenceNumber = 0;
            for (Residue r : chain.getResidues()) {
                if (r.isAminoAcid() && !r.isSolvent()) {
                    lastSequenceNumber = r.getSequenceNumber();
                }
            }
            currentOffset += lastSequenceNumber;
        }

        // Calculate coordinate
        int chainOffset = chainOffsets.getOrDefault(residue.getChain().getIdentifier(), 0);
        return residue.getSequenceNumber() + chainOffset;
    }

    /**
     * Get sequences for selection with proper filtering and diagnostic logging
     */
    private Set<ResidueSequence> getSequencesFiltered(Set<Residue> residues, Structure structure) {
        // Get display/filter chains
        List<Chain> displayedChainsList = controller.getActiveChainFluctuationsListByStruct(structure);
        if (displayedChainsList == null || displayedChainsList.isEmpty()) {
            // Fallback to tempComputedForChainList
            List<String> tempChains = controller.getTempComputedForChainListByStruct(structure);
            if (tempChains != null && !tempChains.isEmpty()) {
                displayedChainsList = structure.getChains().stream()
                        .filter(c -> tempChains.contains(c.getIdentifier()))
                        .collect(Collectors.toList());
            }
        }

        if (displayedChainsList == null || displayedChainsList.isEmpty()) {
            LOG_FLUCTS.warn("getSequencesFiltered: No displayed chains for " + structure.getName());
            return Collections.emptySet();
        }

        Set<String> displayedChainSet = displayedChainsList.stream()
                .map(Chain::getIdentifier)
                .collect(Collectors.toSet());

        // Build chain offset map ONCE - same logic as computeSeriesData
        Map<String, Integer> chainOffsets = new LinkedHashMap<>();
        int currentOffset = 0;
        for (Chain chain : displayedChainsList) {
            chainOffsets.put(chain.getIdentifier(), currentOffset);

            int lastSequenceNumber = 0;
            for (Residue r : chain.getResidues()) {
                if (r.isAminoAcid() && !r.isSolvent()) {
                    lastSequenceNumber = r.getSequenceNumber();
                }
            }
            currentOffset += lastSequenceNumber;

            LOG_FLUCTS.debug("Chain " + chain.getIdentifier() + " offset: "
                    + chainOffsets.get(chain.getIdentifier())
                    + ", lastSeqNum: " + lastSequenceNumber
                    + ", nextOffset: " + currentOffset);
        }

        // Filter and sort residues - CRITICAL: Group by chain first to handle cross-chain properly
        Map<String, List<Residue>> residuesByChain = residues.stream()
                .filter(r -> r.getStructure().equals(structure))
                .filter(r -> r.isAminoAcid() && !r.isSolvent())
                .filter(r -> displayedChainSet.contains(r.getChain().getIdentifier()))
                .collect(Collectors.groupingBy(r -> r.getChain().getIdentifier()));

        Set<ResidueSequence> sequences = new HashSet<>();

        // Process each chain's residues separately to handle gaps correctly
        for (Chain chain : displayedChainsList) {
            List<Residue> chainResidues = residuesByChain.get(chain.getIdentifier());
            if (chainResidues == null || chainResidues.isEmpty()) {
                continue;
            }

            int chainOffset = chainOffsets.get(chain.getIdentifier());

            // Sort by sequence number within this chain
            chainResidues.sort(Comparator.comparingInt(Residue::getSequenceNumber));

            LOG_FLUCTS.info("Chain " + chain.getIdentifier() + ": " + chainResidues.size()
                    + " residues, offset=" + chainOffset
                    + ", seqNums=" + chainResidues.stream()
                            .map(r -> String.valueOf(r.getSequenceNumber()))
                            .collect(Collectors.joining(",")));

            // Build sequences with gap detection for THIS chain
            int i = 0;
            while (i < chainResidues.size()) {
                Residue firstRes = chainResidues.get(i);
                int startSeq = firstRes.getSequenceNumber() + chainOffset;
                int endSeq = startSeq;

                // Find contiguous range
                int j = i + 1;
                while (j < chainResidues.size()) {
                    Residue currentRes = chainResidues.get(j);
                    Residue prevRes = chainResidues.get(j - 1);

                    // Check for gap (more than 1 difference in sequence numbers)
                    if (currentRes.getSequenceNumber() - prevRes.getSequenceNumber() > 1) {
                        break; // Gap found, end this sequence
                    }

                    endSeq = currentRes.getSequenceNumber() + chainOffset;
                    j++;
                }

                // Create sequence
                ResidueSequence seq = new ResidueSequence(startSeq, endSeq);
                sequences.add(seq);

                LOG_FLUCTS.info("Created sequence: chain=" + chain.getIdentifier()
                        + ", start=" + startSeq + ", end=" + endSeq
                        + " (raw: " + firstRes.getSequenceNumber() + "-"
                        + chainResidues.get(j - 1).getSequenceNumber() + ")");

                i = j; // Move to next gap
            }
        }

        return sequences;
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
                x1 = (int) domainAxis.valueToJava2D(sequence1.start, adjustedDataArea, RectangleEdge.BOTTOM);
                x2 = (int) domainAxis.valueToJava2D(sequence1.end, adjustedDataArea, RectangleEdge.BOTTOM);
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
                if (controller.drawsAlignedView()) {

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
                        x1 = (int) domainAxis.valueToJava2D(sequence1.start, adjustedDataArea, RectangleEdge.BOTTOM);
                        x2 = (int) domainAxis.valueToJava2D(sequence1.end, adjustedDataArea, RectangleEdge.BOTTOM);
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
    public void onStructuresAlignmentComputed() {

    }

    @Override
    public void onNMAActiveFluctuationsChainChanged() {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                structureController.getStructures().stream().forEach(s -> chainFluctuationsHasBeenChangedByStruct.put(s, true));

                updateChainAwareAxis();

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
        @SuppressWarnings("unchecked")
        List<String> tempComputedForChainList = (List<String>) controller.getTempComputedForChainListByStruct(s);

        if (tempComputedForChainList != null && tempComputedForChainList.size() > 1) {
            int offset = 0;
            String residueChainId = residue.getChain().getIdentifier();

            // FIX: Iterate through tempComputedForChainList (displayed chains in display order)
            // instead of s.getChains() which may have different content or ordering
            for (String chainId : tempComputedForChainList) {
                if (residueChainId.equals(chainId)) {
                    // Found the residue's chain - return with accumulated offset
                    return offset + resolver.applyAsInt(residue);
                }
                // This chain comes before residue's chain in display order - add to offset
                Chain chain = s.getChain(chainId);
                if (chain != null) {
                    offset += chain.getAminoAcidResidues().size();
                }
            }

            // Residue's chain not in displayed list - shouldn't happen if filtering is correct
            // Fall through to single-chain behavior as safeguard
        }

        // Single chain mode or fallback
        return resolver.applyAsInt(residue);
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

    /**
     * Draw vertical dotted lines at chain boundaries (similar to correlation
     * matrix style)
     */
    private void drawChainBoundarySeparators(Graphics2D g2d, Rectangle2D dataArea) {
        Structure structure = getActiveStructure();
        if (structure == null) {
            return;
        }

        // Only draw in non-comparative, non-alignment mode with multiple chains
        if (controller.isComparativeModeFlucts || controller.drawsAlignedView()) {
            return;
        }

        List<Chain> displayedChains = controller.getActiveChainFluctuationsListByStruct(structure);
        if (displayedChains == null || displayedChains.size() <= 1) {
            return; // No boundaries for single chain
        }

        // Calculate chain boundaries
        Map<String, Integer> chainOffsets = new LinkedHashMap<>();
        int currentOffset = 0;
        for (Chain chain : displayedChains) {
            chainOffsets.put(chain.getIdentifier(), currentOffset);

            int lastSequenceNumber = 0;
            for (Residue r : chain.getResidues()) {
                if (r.isAminoAcid() && !r.isSolvent()) {
                    lastSequenceNumber = r.getSequenceNumber();
                }
            }
            currentOffset += lastSequenceNumber;
        }

        // Get domain axis for coordinate conversion
        XYPlot plot = (XYPlot) getChart().getPlot();
        ValueAxis domainAxis = plot.getDomainAxis();

        // Calculate data area accounting for axis space
        ValueAxis rangeAxis = plot.getRangeAxis();
        AxisSpace domainAxisSpace = domainAxis.reserveSpace(g2d, plot, dataArea, RectangleEdge.BOTTOM, new AxisSpace());
        AxisSpace rangeAxisSpace = rangeAxis.reserveSpace(g2d, plot, dataArea, RectangleEdge.LEFT, new AxisSpace());

        Rectangle2D adjustedDataArea = new Rectangle2D.Double(
                dataArea.getX() + rangeAxisSpace.getLeft(),
                dataArea.getY(),
                dataArea.getWidth() - rangeAxisSpace.getLeft() - rangeAxisSpace.getRight(),
                dataArea.getHeight() - domainAxisSpace.getTop() - domainAxisSpace.getBottom()
        );

        // Save graphics state
        Graphics2D g2 = (Graphics2D) g2d.create();
        Stroke originalStroke = g2.getStroke();
        java.awt.Color originalColor = g2.getColor();

        // Set dotted line style
        float[] dashPattern = {3.0f, 3.0f}; // 3 pixels on, 3 pixels off
        g2.setStroke(new BasicStroke(1.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10.0f, dashPattern, 0.0f));
        g2.setColor(new java.awt.Color(200, 200, 200, 150)); // Light gray with transparency

        // Draw boundary line for each chain transition (skip first chain)
        for (int i = 1; i < displayedChains.size(); i++) {
            Chain chain = displayedChains.get(i);
            int boundaryValue = chainOffsets.get(chain.getIdentifier());

            // Convert to pixel coordinate
            double x = domainAxis.valueToJava2D(boundaryValue, adjustedDataArea, RectangleEdge.BOTTOM);

            // Draw line from below x-axis (at tick label level) through entire chart
            int startY = (int) adjustedDataArea.getMaxY() + 20; // Start below axis (at label level)
            int endY = (int) adjustedDataArea.getY();           // End at top of chart

            g2.drawLine((int) x, startY, (int) x, endY);
        }

        // Restore graphics state
        g2.setStroke(originalStroke);
        g2.setColor(originalColor);
        g2.dispose();
    }

    /**
     * Custom axis that displays residue numbers correctly for multi-chain
     * proteins. Shows actual residue numbers (1-99 per chain) instead of chart
     * coordinates (1-198).
     *
     * CRITICAL: This axis NEVER modifies its own state during the paint/refresh
     * cycle to prevent infinite repaint loops.
     */
    private class ChainAwareNumberAxis extends NumberAxis {

        private Structure structure;
        private Map<String, Integer> chainOffsets;
        private Map<String, Integer> chainEnds;
        private List<Chain> displayedChains;
        private boolean isMultiChain;

        // Track last known values to detect actual changes
        private double lastDataRangeLength = -1;
        private double lastTickUnitValue = -1;

        // Available tick unit values (residue counts) - denser options for better readability
        private final double[] TICK_UNIT_OPTIONS = {
            1, 2, 5, 10, 15, 20, 25, 30, 40, 50, 75, 100, 150, 200, 250, 500
        };

        public ChainAwareNumberAxis(String label) {
            super(label);
            setStandardTickUnits(NumberAxis.createIntegerTickUnits());
            setAutoRangeIncludesZero(false);
            updateChainConfiguration(null);
        }

        /**
         * Update chain configuration when structure or filter changes. This is
         * the ONLY place where tick units should be recalculated.
         */
        public void updateChainConfiguration(Structure newStructure) {
            this.structure = newStructure;

            if (structure == null) {
                this.displayedChains = Collections.emptyList();
                this.chainOffsets = Collections.synchronizedMap(Collections.emptyMap());
                this.chainEnds = Collections.synchronizedMap(Collections.emptyMap());
                this.isMultiChain = false;
                return;
            }

            this.displayedChains = controller.getActiveChainFluctuationsListByStruct(structure);
            if (displayedChains == null) {
                displayedChains = Collections.emptyList();
            }

            this.isMultiChain = displayedChains.size() > 1;
            calculateChainBoundaries();

            // Force tick unit recalculation on next configure() call
            lastDataRangeLength = -1;
        }

        private void calculateChainBoundaries() {
            chainOffsets = Collections.synchronizedMap(new LinkedHashMap<>());
            chainEnds = Collections.synchronizedMap(new LinkedHashMap<>());
            int currentOffset = 0;

            if (displayedChains != null) {
                for (Chain chain : displayedChains) {
                    chainOffsets.put(chain.getIdentifier(), currentOffset);

                    int lastSequenceNumber = 0;
                    for (Residue r : chain.getResidues()) {
                        if (r.isAminoAcid() && !r.isSolvent()) {
                            lastSequenceNumber = r.getSequenceNumber();
                        }
                    }
                    int chainEnd = currentOffset + lastSequenceNumber;
                    chainEnds.put(chain.getIdentifier(), chainEnd);
                    currentOffset = chainEnd;
                }
            }
        }

        @Override
        public String getLabel() {
            if (isMultiChain && structure != null && displayedChains != null && !displayedChains.isEmpty()) {
                String chainList = displayedChains.stream()
                        .map(Chain::getIdentifier)
                        .collect(Collectors.joining(", "));
                return "Residue ID (Chains: " + chainList + ")";
            }
            return super.getLabel();
        }

        /**
         * Override configure() - this is called when the plot is set up or data
         * changes, NOT during every paint. This is the safe place to update
         * tick units.
         */
        @Override
        public void configure() {
            super.configure();

            // Now update tick unit based on current range
            Range range = getRange();
            if (range != null) {
                double rangeLength = range.getLength();

                // Only update if range actually changed
                if (Math.abs(rangeLength - lastDataRangeLength) > 0.001) {
                    lastDataRangeLength = rangeLength;
                    double optimalTickUnit = calculateOptimalTickUnit(rangeLength);

                    // Only call setTickUnit if value actually changed
                    if (Math.abs(optimalTickUnit - lastTickUnitValue) > 0.001) {
                        lastTickUnitValue = optimalTickUnit;
                        setTickUnit(new NumberTickUnit(optimalTickUnit));
                    }
                }
            }
        }

        /**
         * Calculates the optimal tick unit based on data range. Aims for higher
         * density (around every 10-20 residues) while maintaining readability.
         *
         * @param dataRange Range of data values
         * @return Optimal tick unit value
         */
        private double calculateOptimalTickUnit(double dataRange) {
            if (dataRange <= 0) {
                return 10;
            }

            // Target approximately 15-25 ticks for good readability
            double idealTickUnit = dataRange / 20.0;

            // Find the best matching tick unit from our options
            double bestTickUnit = TICK_UNIT_OPTIONS[0];
            double bestDifference = Double.MAX_VALUE;

            for (double option : TICK_UNIT_OPTIONS) {
                double difference = Math.abs(option - idealTickUnit);
                if (difference < bestDifference) {
                    bestDifference = difference;
                    bestTickUnit = option;
                }
            }

            // Apply range-specific constraints for better density
            if (dataRange < 50) {
                // Very small proteins: every 5 residues
                bestTickUnit = Math.min(bestTickUnit, 5);
            } else if (dataRange < 100) {
                // Small proteins: every 10 residues max
                bestTickUnit = Math.min(bestTickUnit, 10);
            } else if (dataRange < 200) {
                // Medium proteins: every 10-20 residues
                bestTickUnit = Math.min(bestTickUnit, 15);
            } else if (dataRange < 400) {
                // Larger proteins: every 20 residues
                bestTickUnit = Math.min(bestTickUnit, 20);
            } else if (dataRange < 800) {
                // Large proteins: every 25-30 residues
                bestTickUnit = Math.min(bestTickUnit, 30);
            }
            // For very large proteins (>800), use calculated value

            return Math.max(1, bestTickUnit);
        }

        /**
         * Override refreshTicksHorizontal to provide custom tick labels.
         *
         * CRITICAL: This method must NOT modify any axis state (like tick
         * units) because it's called during the paint cycle. Modifying state
         * here causes an infinite repaint loop.
         */
        @Override
        protected List refreshTicksHorizontal(Graphics2D g2, Rectangle2D dataArea, RectangleEdge edge) {
            // DO NOT call any methods that modify axis state here!
            // Just get the ticks from parent and relabel them

            List ticks = super.refreshTicksHorizontal(g2, dataArea, edge);

            if (!isMultiChain || displayedChains == null || displayedChains.isEmpty()) {
                return ticks;
            }

            // Create custom labels for multi-chain display
            List<NumberTick> customTicks = new ArrayList<>();

            for (Object tickObj : ticks) {
                if (tickObj instanceof NumberTick) {
                    NumberTick tick = (NumberTick) tickObj;
                    String label = convertChartValueToResidueLabel(tick.getValue());

                    NumberTick customTick = new NumberTick(
                            tick.getTickType(),
                            tick.getValue(),
                            label,
                            tick.getTextAnchor(),
                            tick.getRotationAnchor(),
                            tick.getAngle()
                    );
                    customTicks.add(customTick);
                }
            }

            return customTicks;
        }

        /**
         * Convert chart coordinate to actual residue number with chain
         * identifier.
         */
        private String convertChartValueToResidueLabel(double chartValue) {
            int chartCoordinate = (int) Math.round(chartValue);

            if (chartCoordinate == 0 && !displayedChains.isEmpty()) {
                Chain firstChain = displayedChains.get(0);
                return firstChain.getIdentifier() + ":0";
            }

            for (Chain chain : displayedChains) {
                int chainOffset = chainOffsets.get(chain.getIdentifier());
                int chainEnd = chainEnds.get(chain.getIdentifier());

                if (chartCoordinate > chainOffset && chartCoordinate <= chainEnd) {
                    int actualResidueNumber = chartCoordinate - chainOffset;
                    return chain.getIdentifier() + ":" + actualResidueNumber;
                }

                if (chartCoordinate == chainEnd) {
                    int actualResidueNumber = chartCoordinate - chainOffset;
                    return chain.getIdentifier() + ":" + actualResidueNumber;
                }
            }

            return String.valueOf(chartCoordinate);
        }

        /**
         * Override setRange to trigger tick unit recalculation. This is called
         * when data changes, which is the right time to update ticks.
         */
        @Override
        public void setRange(Range range, boolean turnOffAutoRange, boolean notify) {
            // Mark that range changed - configure() will recalculate tick units
            lastDataRangeLength = -1;
            super.setRange(range, turnOffAutoRange, notify);
        }

        /**
         * Override autoAdjustRange - called when auto-range is enabled and data
         * changes. Safe to update tick units here since it's not in the paint
         * cycle.
         */
        @Override
        protected void autoAdjustRange() {
            super.autoAdjustRange();

            // Trigger tick unit recalculation via configure
            Range range = getRange();
            if (range != null) {
                double rangeLength = range.getLength();

                if (Math.abs(rangeLength - lastDataRangeLength) > 0.001) {
                    lastDataRangeLength = rangeLength;
                    double optimalTickUnit = calculateOptimalTickUnit(rangeLength);

                    if (Math.abs(optimalTickUnit - lastTickUnitValue) > 0.001) {
                        lastTickUnitValue = optimalTickUnit;
                        setTickUnit(new NumberTickUnit(optimalTickUnit));
                    }
                }
            }
        }
    }

//==============================================================================
// AbstractVisPanel
//==============================================================================
    /**
     * {@inheritDoc}
     */
    private ChainAwareNumberAxis chainAwareXAxis; // Add as class field

    @Override
    protected Plot generatePlot(DefaultDataset<DefaultDataItem_OLD> dataset) {
        // Create chain-aware axis instead of regular NumberAxis
        chainAwareXAxis = new ChainAwareNumberAxis("Residue ID");
        NumberAxis yAxis = new NumberAxis("Fluctuation");

        mainCollection = new ThreadSafeXYSeriesCollection();
        selectedCollection = new ThreadSafeXYSeriesCollection();

        // Main renderer for the fluctuation line.
        XYLineAndShapeRenderer mainRenderer = new XYLineAndShapeRenderer(true, false);
        MyXYPlot plot = new MyXYPlot(mainCollection, chainAwareXAxis, yAxis, mainRenderer);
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

            // ============ NEW: Validate coordinate bounds ============
            // Check if chart is properly initialized and coordinates are valid
            XYPlot plot = (XYPlot) getChart().getPlot();
            if (plot == null || plot.getDomainAxis() == null) {
                LOG_FLUCTS.debug("Chart not initialized - skipping selection");
                return;
            }

            // Get the actual data range from the domain axis
            Range domainRange = plot.getDomainAxis().getRange();
            if (domainRange == null) {
                LOG_FLUCTS.debug("Domain axis range is null - skipping selection");
                return;
            }

            // Sanity check: coordinates should be within the axis range (with some tolerance)
            int axisLowerBound = (int) Math.floor(domainRange.getLowerBound());
            int axisUpperBound = (int) Math.ceil(domainRange.getUpperBound());

            // If calculated bounds are way outside the axis range, the chart isn't ready
            if (minRes < axisLowerBound - 100 || maxRes > axisUpperBound + 100
                    || minRes > axisUpperBound + 100 || maxRes < axisLowerBound - 100) {
                LOG_FLUCTS.debug("Selection coordinates out of valid range: minRes=" + minRes
                        + ", maxRes=" + maxRes + ", axisRange=[" + axisLowerBound + ", " + axisUpperBound + "]");
                return;
            }

            // Clamp to valid range
            minRes = Math.max(minRes, axisLowerBound);
            maxRes = Math.min(maxRes, axisUpperBound);

            // Final sanity check: prevent unreasonably large loops
            // Maximum reasonable residue count is ~10000 for very large proteins
            if (maxRes - minRes > 50000 || maxRes < minRes) {
                LOG_FLUCTS.warn("Invalid selection range detected: minRes=" + minRes + ", maxRes=" + maxRes);
                return;
            }
            // ============ END: Validate coordinate bounds ============

            Set<Residue> residues = new HashSet<>();

            if (!controller.isComparativeModeFlucts) {
                // ============ FIXED: Chain-aware selection for multi-chain structures ============
                // Get the displayed chains in order
                List<Chain> displayedChainsList = controller.getActiveChainFluctuationsListByStruct(structure);
                if (displayedChainsList == null || displayedChainsList.isEmpty()) {
                    List<String> tempChains = controller.getTempComputedForChainListByStruct(structure);
                    if (tempChains != null && !tempChains.isEmpty()) {
                        displayedChainsList = structure.getChains().stream()
                                .filter(c -> tempChains.contains(c.getIdentifier()))
                                .collect(Collectors.toList());
                    }
                }

                if (displayedChainsList != null && !displayedChainsList.isEmpty()) {
                    // Build chain boundary map: chainId -> [startOffset, endOffset, baseOffset]
                    // This maps chart x-coordinates to chains
                    Map<String, int[]> chainBoundaries = new LinkedHashMap<>();
                    int currentOffset = 0;
                    for (Chain chain : displayedChainsList) {
                        int chainStart = currentOffset;
                        int lastSequenceNumber = 0;
                        for (Residue r : chain.getResidues()) {
                            if (r.isAminoAcid() && !r.isSolvent()) {
                                lastSequenceNumber = r.getSequenceNumber();
                            }
                        }
                        int chainEnd = currentOffset + lastSequenceNumber;
                        chainBoundaries.put(chain.getIdentifier(), new int[]{chainStart, chainEnd, currentOffset});
                        currentOffset = chainEnd;
                    }

                    // One map for the whole structure rather than a lookup per residue; see
                    // NMAController.getFluctuationsByStruct for why that mattered.
                    Map<Residue, Double> fluctuationsByResidue = controller.getFluctuationsByStruct(structure);

                    // Iterate through chart x-coordinates in the selection range
                    for (int chartX = minRes; chartX <= maxRes; chartX++) {
                        Residue residue = null;

                        // Find which chain this chart x-coordinate belongs to
                        for (Chain chain : displayedChainsList) {
                            int[] bounds = chainBoundaries.get(chain.getIdentifier());
                            int chainStartOffset = bounds[0];
                            int chainEndOffset = bounds[1];
                            int chainOffset = bounds[2];

                            // Check if chartX falls within this chain's range on the chart
                            if (chartX > chainStartOffset && chartX <= chainEndOffset) {
                                // Convert chart x-coordinate to actual residue sequence number
                                int actualSeqNum = chartX - chainOffset;

                                // Find the residue in this specific chain
                                for (Residue r : chain.getResidues()) {
                                    if (r.isAminoAcid() && !r.isSolvent()
                                            && r.getSequenceNumber() == actualSeqNum) {
                                        residue = r;
                                        break;
                                    }
                                }
                                break; // Found the chain, no need to check others
                            }
                        }

                        // Add residue to selection if it meets fluctuation criteria
                        if (residue != null && residue.isAminoAcid() && !residue.isSolvent()) {
                            double fluctuation = fluctuationsByResidue.getOrDefault(residue, 0.0);
                            if (fluctuation > minFluct && fluctuation < maxFluct) {
                                residues.add(residue);
                            }
                        }
                    }
                }
                // ============ END FIXED SECTION ============

            } else {
                // ============ COMPARATIVE MODE ============

                // Comparative Mode WITHOUT structural alignment
                if (!controller.drawsAlignedView()) {
                    for (Structure struct : structureController.getStructures()) {
                        if (struct == null || controller.getTempComputedForChainListByStruct(struct) == null) {
                            continue;
                        }

                        Set<Residue> structureResidues = new HashSet<>();

                        // Get displayed chains for THIS structure
                        List<Chain> displayedChainsList = controller.getActiveChainFluctuationsListByStruct(struct);
                        if (displayedChainsList == null || displayedChainsList.isEmpty()) {
                            List<String> tempChains = controller.getTempComputedForChainListByStruct(struct);
                            if (tempChains != null && !tempChains.isEmpty()) {
                                displayedChainsList = struct.getChains().stream()
                                        .filter(c -> tempChains.contains(c.getIdentifier()))
                                        .collect(Collectors.toList());
                            }
                        }

                        if (displayedChainsList == null || displayedChainsList.isEmpty()) {
                            continue;
                        }

                        // Build chain boundary map for THIS structure
                        Map<String, int[]> chainBoundaries = new LinkedHashMap<>();
                        int currentOffset = 0;
                        for (Chain chain : displayedChainsList) {
                            int chainStart = currentOffset;
                            int lastSequenceNumber = 0;
                            for (Residue r : chain.getResidues()) {
                                if (r.isAminoAcid() && !r.isSolvent()) {
                                    lastSequenceNumber = r.getSequenceNumber();
                                }
                            }
                            int chainEnd = currentOffset + lastSequenceNumber;
                            chainBoundaries.put(chain.getIdentifier(), new int[]{chainStart, chainEnd, currentOffset});
                            currentOffset = chainEnd;
                        }

                        // One map for the whole structure rather than a lookup per residue; see
                        // NMAController.getFluctuationsByStruct for why that mattered.
                        Map<Residue, Double> fluctuationsByResidue = controller.getFluctuationsByStruct(struct);

                        // Iterate through chart x-coordinates in the selection range
                        for (int chartX = minRes; chartX <= maxRes; chartX++) {
                            Residue residue = null;

                            // Find which chain this chart x-coordinate belongs to
                            for (Chain chain : displayedChainsList) {
                                int[] bounds = chainBoundaries.get(chain.getIdentifier());
                                int chainStartOffset = bounds[0];
                                int chainEndOffset = bounds[1];
                                int chainOffset = bounds[2];

                                // Check if chartX falls within this chain's range
                                if (chartX > chainStartOffset && chartX <= chainEndOffset) {
                                    // Convert chart x-coordinate to actual residue sequence number
                                    int actualSeqNum = chartX - chainOffset;

                                    // Find the residue in this specific chain
                                    for (Residue r : chain.getResidues()) {
                                        if (r.isAminoAcid() && !r.isSolvent()
                                                && r.getSequenceNumber() == actualSeqNum) {
                                            residue = r;
                                            break;
                                        }
                                    }
                                    break;
                                }
                            }

                            // Add residue to selection if it meets fluctuation criteria
                            if (residue != null && residue.isAminoAcid() && !residue.isSolvent()) {
                                double fluctuation = fluctuationsByResidue.getOrDefault(residue, 0.0);
                                if (fluctuation > minFluct && fluctuation < maxFluct) {
                                    structureResidues.add(residue);
                                }
                            }
                        }

                        residues.addAll(structureResidues);
                    }

                    // Comparative Mode WITH structural alignment
                } else if (controller.drawsAlignedView()) {
                    for (Structure struct : structureController.getStructures()) {
                        if (struct == null) {
                            continue;
                        }

                        // In alignment mode, chart x-coordinate IS the alignment index
                        // Use the mapping to look up residues directly - this handles all chains correctly
                        synchronized (mappingLock) {
                            List<Map.Entry<Integer, Residue>> structMapping
                                    = mappingResidueSequResidueIndexComparativeByStruct.get(struct);

                            if (structMapping == null || structMapping.isEmpty()) {
                                LOG_FLUCTS.debug("No alignment mapping for structure " + struct.getName()
                                        + " during drag selection");
                                continue;
                            }

                            // One map for the whole structure rather than a lookup per residue; see
                            // NMAController.getFluctuationsByStruct for why that mattered.
                            Map<Residue, Double> fluctuationsByResidue = controller.getFluctuationsByStruct(struct);

                            // Create a lookup map for faster access (alignmentIndex -> Residue)
                            Map<Integer, Residue> alignmentIndexToResidue = new HashMap<>();
                            for (Map.Entry<Integer, Residue> entry : structMapping) {
                                alignmentIndexToResidue.put(entry.getKey(), entry.getValue());
                            }

                            // Iterate through alignment indices (chart x-coordinates)
                            for (int alignmentIndex = minRes; alignmentIndex <= maxRes; alignmentIndex++) {
                                Residue residue = alignmentIndexToResidue.get(alignmentIndex);

                                if (residue != null && residue.isAminoAcid() && !residue.isSolvent()) {
                                    double fluctuation = fluctuationsByResidue.getOrDefault(residue, 0.0);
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
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                recomputeDataset(true);
            }
        });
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

                logSelectionState("selectionChanged");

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

    public Map<Structure, ArrayList<Map.Entry<Long, XYSeries>>> getSeriesByStruct() {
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

    /**
     * Returns the structure currently being displayed in the chart. In
     * comparative mode, returns null.
     *
     * @return The displayed structure, or null
     */
    public Structure getCurrentlyDisplayedStructure() {
        if (controller != null && controller.isComparativeModeFlucts) {
            return null;
        }
        return currentlyDisplayedStructure;
    }

    /**
     * Ensures selection renderer is properly configured and not corrupted. MUST
     * be called on EDT. Synchronized to prevent concurrent corruption.
     */
    private void validateSelectionRenderer() {
        // CRITICAL: Never block - use invokeLater if not on EDT
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::validateSelectionRenderer);
            return;
        }

        // DON'T use synchronized - it can cause deadlocks
        // Instead, just check and fix if needed
        if (getChart() == null) {
            return;
        }

        XYPlot plot = (XYPlot) getChart().getPlot();
        if (plot == null) {
            return;
        }

        try {
            XYItemRenderer renderer1 = plot.getRenderer(1);

            // Only create renderer if it doesn't exist or is wrong type
            if (renderer1 == null || !(renderer1 instanceof XYLineAndShapeRenderer)) {
                LOG_FLUCTS.debug("Creating selection renderer");
                XYLineAndShapeRenderer selectionRenderer = new XYLineAndShapeRenderer(false, true);
                plot.setRenderer(1, selectionRenderer);
            }

            // Only set dataset if it's different
            XYDataset dataset1 = plot.getDataset(1);
            if (dataset1 != selectedCollection) {
                LOG_FLUCTS.debug("Setting selection dataset");
                plot.setDataset(1, selectedCollection);
            }
        } catch (Exception e) {
            LOG_FLUCTS.error("Error validating selection renderer: " + e.getMessage(), e);
        }
    }

    /**
     * Clear selection rendering state when switching modes
     */
    private void clearSelectionRenderingState() {
        synchronized (selectedCollectionLock) {
            if (selectedCollection != null) {
                selectedCollection.removeAllSeries();
            }
            resetSelectionKeys();
        }

        LOG_FLUCTS.info("Cleared selection rendering state");
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> activeStructuresAdded(structures));
            return;
        }

        LOG_FLUCTS.info("=== activeStructuresAdded called ===");
        LOG_FLUCTS.info("Adding structures: " + structures.stream()
                .map(Structure::getName).collect(Collectors.joining(", ")));

        logSelectionState("activeStructuresAdded");

        // CRITICAL: Validate renderer state FIRST
        validateSelectionRenderer();

        if (structures.isEmpty()) {
            LOG_FLUCTS.info("=== activeStructuresAdded complete (empty) ===");
            return;
        }

        Structure newActiveStructure = structures.get(0);

        // Wait for fluctuations if they're computing
        if (controller.isFluctuationComputationInProgress(newActiveStructure)) {
            LOG_FLUCTS.info("Waiting for fluctuation computation to complete for: "
                    + newActiveStructure.getName());

            // Schedule retry after computation completes
            Timer retryTimer = new Timer(300, e -> {
                LOG_FLUCTS.info("Retrying activeStructuresAdded after fluctuation completion");
                activeStructuresAdded(structures);
            });
            retryTimer.setRepeats(false);
            retryTimer.start();
            return;
        }

        XYPlot plot = (XYPlot) getChart().getPlot();
        XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();

        // Set active chain fluctuations for newly active structures
        for (Structure struct : structures) {
            if (controller.getFluctuationsComputationCompleteByStruct(struct) != null
                    && controller.getFluctuationsComputationCompleteByStruct(struct)) {

                List<Chain> activeChains = controller.getActiveChainFluctuationsListByStruct(struct);
                if (activeChains == null || activeChains.isEmpty()) {
                    LOG_FLUCTS.info("Setting active chain fluctuations list for newly active structure: "
                            + struct.getName());

                    List<String> tempComputedChains = controller.getTempComputedForChainListByStruct(struct);
                    if (tempComputedChains != null && !tempComputedChains.isEmpty()) {
                        List<Chain> structChains = struct.getChains().stream()
                                .filter(c -> tempComputedChains.contains(c.getIdentifier()))
                                .collect(Collectors.toList());

                        if (!structChains.isEmpty()) {
                            boolean isFluctuationToggleOn = controller.getFluctuationBooleanStructMap()
                                    .getOrDefault(struct, false);
                            if (isFluctuationToggleOn) {
                                controller.setActiveChainFluctuationsListByStruct(struct, structChains, false);
                            }
                        }
                    }
                }
            }
        }

        // Compute series for structures that don't have it
        boolean hasPrecomputedData = structures.stream()
                .anyMatch(struct -> seriesByStruct.containsKey(struct)
                && seriesByStruct.get(struct) != null
                && !seriesByStruct.get(struct).isEmpty());

        if (!hasPrecomputedData) {
            for (Structure struct : structures) {
                if (!seriesByStruct.containsKey(struct) || seriesByStruct.get(struct) == null
                        || seriesByStruct.get(struct).isEmpty()) {
                    computeSeriesForStructure(struct);
                }
            }
        }

        // Reset stroke for all series
        if (renderer != null) {
            for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                renderer.setSeriesStroke(i, new BasicStroke(1.0f));
            }
        }

        // Update axis configuration
        updateChainAwareAxis();

        // Recompute dataset
        recomputeDataset(false);

        // CRITICAL: Force selection recomputation AFTER data is ready
        SwingUtilities.invokeLater(() -> {
            try {
                // Double-check fluctuations are ready before recomputing selections
                if (controller.areFluctuationsAvailable(newActiveStructure,
                        new ArrayList<>(controller.getActiveModes(newActiveStructure)))) {
                    recomputeSelections();
                    LOG_FLUCTS.info("Selections recomputed after structure switch");
                } else {
                    LOG_FLUCTS.warn("Fluctuations not ready - deferring selection recomputation");
                }
            } catch (Exception e) {
                LOG_FLUCTS.error("Error recomputing selections after structure switch", e);
            }
        });

        LOG_FLUCTS.info("=== activeStructuresAdded complete ===");
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                LOG_FLUCTS.info("=== activeStructuresRemoved called ===");

                logSelectionState("activeStructuresRemoved");

                // Validate renderer state
                validateSelectionRenderer();

                XYPlot plot = (XYPlot) getChart().getPlot();
                XYLineAndShapeRenderer renderer = (XYLineAndShapeRenderer) plot.getRenderer();

                for (int i = 0; i < mainCollection.getSeriesCount(); i++) {
                    renderer.setSeriesStroke(i, new BasicStroke(1.0f));
                }

                updateChainAwareAxis();
                recomputeDataset(false);

                // Force selection recomputation
                SwingUtilities.invokeLater(() -> {
                    try {
                        recomputeSelections();
                        LOG_FLUCTS.info("Selections recomputed after structure removal");
                    } catch (Exception e) {
                        LOG_FLUCTS.error("Error recomputing selections", e);
                    }
                });

                LOG_FLUCTS.info("=== activeStructuresRemoved complete ===");
            }
        });
    }

    @Override
    public void onNMAActiveChainChanged() {
    }

    @Override
    public void onComparativeModeActivated() {
        java.awt.EventQueue.invokeLater(() -> {
            // Mark all structures as needing recomputation
            structureController.getStructures().forEach(s
                    -> comparativeHasBeenChangedByStruct.put(s, true));

            // Clear alignment mappings - they need to be recomputed for comparative mode
            synchronized (mappingLock) {
                mappingResidueSequResidueIndexComparativeByStruct.clear();
                alignedResdiuesByAlignmentIndex.clear();
                // Note: Don't clear cachedMappingByStruct - it persists for restoration
            }

            clearSelectionRenderingState();
            updateChainAwareAxis();
            recomputeDataset(false);
        });
    }

    @Override
    public void onComparativeModeDeactivated() {
        java.awt.EventQueue.invokeLater(() -> {
            structureController.getStructures().forEach(s
                    -> comparativeHasBeenChangedByStruct.put(s, true));

            // Clear alignment mappings - not needed in non-comparative mode
            synchronized (mappingLock) {
                mappingResidueSequResidueIndexComparativeByStruct.clear();
                alignedResdiuesByAlignmentIndex.clear();
            }

            clearSelectionRenderingState();
            updateChainAwareAxis();
            recomputeDataset(false);
        });
    }

    @Override
    public void onStructuralAlignmentModeActivated() {
        java.awt.EventQueue.invokeLater(() -> {
            structureController.getStructures().forEach(s
                    -> alignmentToggleHasBeenChangedByStruct.put(s, true));

            // Force recomputation of alignment mappings
            synchronized (mappingLock) {
                mappingResidueSequResidueIndexComparativeByStruct.clear();
                alignedResdiuesByAlignmentIndex.clear();
            }

            clearSelectionRenderingState();
            updateChainAwareAxis();
            recomputeDataset(false);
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

        // Clean up all caches for this structure
        seriesByStruct.remove(struct);
        currentSeriesCacheKeyByStruct.remove(struct);

        // Clean up alignment-specific caches
        synchronized (mappingLock) {
            mappingResidueSequResidueIndexComparativeByStruct.remove(struct);
            cachedMappingByStruct.remove(struct);
            cachedSeriesKeyToChainByStruct.remove(struct);

            // Remove residue entries for this structure
            SharedMaps.removeEntriesIf(alignedResdiuesByAlignmentIndex,
                    entry -> entry.getKey().getStructure().equals(struct));
            cachedAlignedResiduesByAlignmentIndex.entrySet().removeIf(
                    entry -> entry.getKey().getStructure().equals(struct));
        }

        // Clean up seriesKeyToChain entries for this structure
        if (seriesKeyToChain != null) {
            SharedMaps.removeEntriesIf(seriesKeyToChain,
                    entry -> entry.getValue() != null
                    && entry.getValue().getStructure() != null
                    && entry.getValue().getStructure().equals(struct));
        }

        // Clean up change tracking flags
        comparativeHasBeenChangedByStruct.remove(struct);
        alignmentToggleHasBeenChangedByStruct.remove(struct);
        chainFluctuationsHasBeenChangedByStruct.remove(struct);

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
