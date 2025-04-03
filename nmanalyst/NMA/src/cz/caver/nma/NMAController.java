package cz.caver.nma;

import cz.caver.nma.util.PathResolver;
import cz.caver.nma.util.CrossPlatformWorkspaceManager;
import com.caversoft.loader.TrajectoryPlaceholderRegistry;
import algorithms.search.DijkstraTunnelComputation;
import algorithms.search.VoronoiDiagramSearches;
import algorithms.triangulation.VoronoiDiagram;
import caver.CalculationSettings;
import caver.api.MovingAtomsFromMemory;
import caver.ui.CalculationException;
import caver.ui.SettingsException;
import caver.util.CaverCounter;
import caver.util.FileOperations;
import chemistry.MolecularSystem;
import chemistry.pdb.SnapId;
import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.caverapi.caver3.api.Caver3CalculationSettingsBuilder;
import com.caversoft.caverapi.caver3.api.IncompleteDataException;
import com.caversoft.caverapi.caver3.api.MultipleFrameProvider;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.core.utilities.CodeUtils;
import com.caversoft.core.utilities.file.ZipUtils;
import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.AtomType;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.dynamics.DynamicsListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.tertiary.AtomPositions;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.StorableTunnel;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.google.common.util.concurrent.AtomicDouble;
import cz.caver.asymmetric.search.LiningResidues;
import cz.caver.caver2.graphs.EdgeWeighted;
import cz.caver.caver2.graphs.Graph;
import cz.caver.caver2.graphs.NodeDijkstra;
import cz.caver.caver2.graphs.algorithms.AStarSearch;
import cz.caver.caver2.graphs.convertor.GraphDTConvertor;
import cz.caver.caver2.holecomputation.HoleComputation;
import cz.caver.caver2.math.Distance;
import cz.caver.caver2.triangulations.DelaunayTriangulator;
import cz.caver.caver2.triangulations.Tetrahedron;
import cz.caver.caver2.triangulations.Triangulation;
import cz.caver.controller.labeling.CustomLabelingController;
import cz.caver.controller.labeling.CustomPointLabel;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.gui.AsyncStateHandler;
import cz.caver.nma.gui.GUIState;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.gui.correlation.CorrelationPanel;
import cz.caver.nma.gui.correlation.CorrelationPlot;
import cz.caver.nma.gui.correlation.CorrelationTopComponent;
import cz.caver.nma.model.ModeExploration;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.ModeType;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.nma.model.NMAsCorrelationChartResult;
import cz.caver.nma.model.ResidueKey;
import cz.caver.nma.model.TunnelChartResult;
import cz.caver.nma.properties.AmplitudeProperty;
import cz.caver.nma.properties.CorrelationProperty;
import cz.caver.nma.properties.ModePhaseProperty;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.nma.properties.NormalModeProperty;
import cz.caver.nma.properties.NormalModeRankProperty;
import cz.caver.nma.properties.SphereFluctuationProperty;
import cz.caver.nma.properties.SphereIdProperty;
import cz.caver.nma.properties.SphereOverlapProperty;
import cz.caver.nma.properties.SphereRadiusChangeProperty;
import cz.caver.nma.properties.SphereRadiusProperty;
import cz.caver.nma.renderer.NMAActiveChainListener;
import cz.caver.nma.renderer.NMACorrelationListener;
import cz.caver.nma.renderer.NMAFluctuationListener;
import cz.caver.nma.renderer.NMARenderingType;
import cz.caver.nma.renderer.NMAVoronoiListener;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.TunnelRenderingType;
import cz.caver.renderer.filter.StructureFilterManager;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.util.HighlightManager;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.controllers.AbstractVisController;
import cz.caver.visualization.data.molecule.ResidueDataItem;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.matrix.IMatrixDataset;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.properties.PropertyValue_OLD;
import cz.caver.visualization.shapes.AbstractDataItemShape;
import cz.caver.visualization.shapes.SimpleDataItemShape;
import cz.caver.visualization.workspace.old.StorableDataset;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import cz.visitlab.core.assertion.Assert;
import cz.visitlab.core.controller.AbstractController;
import cz.visitlab.core.controller.progress.ListenableRunnable;
import cz.visitlab.gui.molecule.structure.StructurePanel;
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import cz.visitlab.gui.molecule.tunnel.TunnelResultPanel;
import cz.visitlab.structure.controller.IStructureActivityListener;
import cz.visitlab.visualization.properties.PropertyID;
import geometry.primitives.Point;
import geometry.primitives.Sphere;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.SimpleDateFormat;
import java.util.AbstractMap;
import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.Stack;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import org.apache.commons.lang3.tuple.Pair;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.vecmath.Matrix3f;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import lombok.NonNull;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import one.util.streamex.StreamEx;
import org.apache.commons.collections4.iterators.IteratorIterable;
import org.apache.commons.collections4.iterators.ReverseListIterator;
import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.builder.HashCodeBuilder;
import org.apache.commons.math3.complex.Complex;
import org.apache.commons.math3.exception.NotStrictlyPositiveException;
import org.apache.commons.math3.linear.ArrayRealVector;
import org.apache.commons.math3.linear.CholeskyDecomposition;
import org.apache.commons.math3.linear.DecompositionSolver;
import org.apache.commons.math3.linear.EigenDecomposition;
import org.apache.commons.math3.linear.FieldMatrix;
import org.apache.commons.math3.linear.MatrixUtils;
import org.apache.commons.math3.linear.RealMatrix;
import org.apache.commons.math3.linear.RealVector;
import org.apache.commons.math3.linear.SingularValueDecomposition;
import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import org.ojalgo.matrix.decomposition.Eigenvalue;
import org.ojalgo.matrix.store.MatrixStore;
import org.ojalgo.matrix.store.Primitive64Store;
import org.openide.NotifyDescriptor;
import org.openide.awt.StatusDisplayer;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.WindowManager;
import com.caversoft.color.ColorProfile;
import com.caversoft.structure.color.strategy.ResidueColoringStrategy;
import com.caversoft.structure.tertiary.FastAtomPositions;
import cz.caver.nma.gui.fluctuation.FluctuationTopComponent;
import cz.caver.nma.model.NMAComputationContext;
import cz.caver.nma.util.CrossPlatformPathResolver;
import cz.caver.nma.util.PathResolverFactory;
import cz.caver.nma.util.PathSanitizer;
import cz.caver.renderer.util.CenteringUtils;
import cz.caver.workspace.WorkspaceStateListener;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.UUID;
import java.util.concurrent.CancellationException;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Cancellable;

enum ComputationState {
    NOT_STARTED,
    LOADING_NMA,
    NMA_LOADED,
    LOADING_MASS_DATA,
    MASS_DATA_LOADED,
    COMPUTING_FLUCTUATIONS,
    COMPLETED,
    FAILED,
    UNKNOWN
}

/**
 * An example controller that handles the example data.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ServiceProvider(service = NMAController.class)
@WorkspaceMember(uuid = "abcdab98-c1d7-4586-93b6-3d8e958ecb94", dependecies = {"com.caversoft.loader.LoaderController", "com.caversoft.tunnel.controller.TunnelController"})
public class NMAController extends AbstractVisController implements StructureListener, IStructureActivityListener, DynamicsListener, TunnelListener,
        NMAListener, WorkspaceListener, WorkspaceStateListener, NMACorrelationListener {

    /**
     * PRIVATE FINAL STATIC Variables
     */
    public final static NMAController getDefault() {
        return Lookup.getDefault().lookup(NMAController.class);
    }

    NMAConfiguration nmaConfiguration = NMAConfiguration.getDefault();

    private static final int MAX_HISTORY_SIZE = 10;
    private static final Map<String, Float> ATOMIC_MASSES;

    private static final int MIN_NMA_ID = 1;
    private static final int MIN_NMA_CORRELATION_RESULT_ID = 1;
    private static final int MIN_SINGLE_NMA_CHART_RESULT_ID = 1;
    private static final int MIN_COMBINE_NMA_CHART_RESULT_ID = 1;
    private static final int MIN_NMA_FLUCTUATION_RESULT_ID = 1;
    private static final int MIN_NMA_COMBINATION_ID = 1;
    private static final int MIN_NMA_RESULT_ID = 1;
    private static final int MIN_NMAS_ID = 1;

    static {
        ATOMIC_MASSES = new HashMap<>();
        ATOMIC_MASSES.put("C", 12.011f);
        ATOMIC_MASSES.put("H", 1.00784f);
        ATOMIC_MASSES.put("N", 14.0067f);
        ATOMIC_MASSES.put("O", 15.9994f);
        ATOMIC_MASSES.put("S", 32.065f);
    }

    static final Log LOG_NMA = new Log(Functions.class);

    private static RequestProcessor rp = new RequestProcessor("CA-GUI-Tasks", 1, true);
    private static RequestProcessor.Task task = null;

    /**
     * PRIVATE Variables
     */
    private float correlationThresholdPos = 0.95f;
    private float correlationThresholdNeg = 0.95f;
    private double highlightSphereId;
    // --- NMA Id Generators ---
    private int nmaResultIdCounter;
    private int nmaCorrelationResultIdCounter;
    private int singleNMAChartResultIdCounter;
    private int combineNMAChartResultIdCounter;
    private int nmaFluctuationResultIdCounter;
    private int NMAsIdCounter;
    private int NMAIdCounter;
    private int NMACombinationIdCounter;
    // -------------------------
    private final Map<Structure, Map.Entry<Integer, Integer>> modeSliderValuesByStruct = new HashMap();
    private final Map<Structure, Map.Entry<Integer, Integer>> modeSliderComparativeFluctsValuesByStruct = new HashMap();
    private int correlationFilterDistanceSelectionSlider = 0;
    private NMA highlightMode = null;
    private Map<Map.Entry<Integer, File>, Structure> activeModeFileStructMap = new HashMap<>();
    private boolean sorting = false;
    private boolean sortingByAverageOverlap = true;
    private boolean coloringByAverageOveralp = true;
    private Boolean isRMSDSel = false;
    private Boolean isSR = false;
    private boolean isAChainFilter = false;
    private boolean isVectorField = false;
    private boolean isWholeSet = false;
    private boolean isMassWeighted = false;
    private boolean isRawModes = false;
    private boolean isOnlyCalphas = false;
    private boolean isNmVecNormalized = false;
    private boolean trajToAllTunnels = false;
    private boolean trajMinimized = false;
    private boolean isScRebuildRMS = false;
    private boolean isInitializationCompleted = false;
    private boolean matrixSelectionFilterJButtonState = false;
    private boolean alignStructuresToggleButtonState = false;

    private Map<Integer, Structure> selectedStructuresForAlignmentMapByIndex = new HashMap<>();

    private MustangWrapper mustangWrapper = null;
    /**
     * Last active structure.
     */
    private Structure previousStructure;
    private boolean wereMultipleActiveStructure = false;
    private Structure structureWithShortestResidueSeq = null;
    private List<Double> activeSphereId = new ArrayList<>();
    private HighlightManager highlightManager;
    private RenderManager renderManager;

    private AsyncStateHandler asyncStateHandler = new AsyncStateHandler();

    // CONTROLLERS
    private StructureController structureController;
    private DynamicsController dynamicsController;
    private final SelectionController selectionController;
    private TunnelController tunnelController;
    private TunnelColorController tunnelColorController;
    private StructureColorController structureColorController;
    private StructureFilterManager filterManager;
    protected final WorkspaceController workspaceController;

    /**
     * PUBLIC STRUCTURE MAPS Variables
     */
    public Map<Structure, File> files = new HashMap<>();
    public Map<Structure, NMADataset> precomputedDatasets = new HashMap();
    public HashMap<Structure, Map<NMACombination, Double>> nmaCombinationMapByStruct = new HashMap<>();
    /**
     * PUBLIC TUNNEL MAPS Variables
     */
    public Map<TunnelChartResult, NMADataset> tunnelPrecomputedDatasets = new HashMap();
    public Map<TunnelChartResult, NMACombinationDataset> combinationPrecomputedDatasets = new HashMap<>();
    public Map<Tunnel, List<Residue>> precomputedTunnelLiningResidues = new HashMap();
    /**
     * PUBLIC NMA MAPS Variables
     */
    public Map<List<SimpleEntry<NMA, Float>>, Double> suggestModeMap = new HashMap<>();
    public Map<NMA, Double> nmaSortTunnelOverlapMap = new HashMap();

    /**
     * PRIVATE Double ARRAYS Variables for Normal Mode computation
     */
    private double[][] ks = null;
    private double[][] myEigenVectorsNOSlice = null;
    private double[] myEigenValuesNOSlice = null;

    /**
     * PRIVATE STATIC STRUCTURE MAPS Variables
     */
    private static HashMap<Structure, List<NMA>> nmasMapByStruct;
    private static HashMap<Structure, List<NMACombination>> nmaCombinationsMapByStruct;

    /**
     * PRIVATE STRUCTURE MAPS Variables
     */
    private Map<Structure, NMA> activeModeStructMap = new HashMap<>();
    final private Map<Structure, NMACombination> activeCombinationStructMap = new HashMap<>();
    private Map<Structure, Set<NMA>> previousActiveNmaListSelContentStructMap = new HashMap<>();
    private Map<Structure, String> activeTrajectoryModes = new HashMap<>();
    private Map<Structure, LinkedHashSet<ModeTrajectory>> activeModeTrajectoryStructSetMap = new HashMap<>();
    private Map<Structure, Tunnel> selTunnelChartMapByStruct = new HashMap<>();
    private Map<Structure, LinkedHashSet<TunnelResult>> activeTunnelResultStructSetMap = new HashMap<>();
    private HashMap<Structure, Integer> activeInitialStructureSnapshotIdMapByStruct = new HashMap<>();
    private Map<Structure, Tunnel> activeTunnelByStruct = new HashMap<>();
    private HashMap<Structure, HashMap<NMA, HashMap<Residue, Double>>> fluctMapByStruct = new HashMap<>();
    private ConcurrentHashMap<Structure, HashMap<Residue, Double>> fluctMapAllByStruct = new ConcurrentHashMap<>();
    private HashMap<Structure, HashMap<Vector4f, HashSet<Residue>>> sphereResidueMapByStruct = new HashMap<>();
    private HashMap<Structure, List<Integer>> listMissingMap = new HashMap<>();
    private HashMap<Structure, Boolean> isStructAlternateMap = new HashMap<>();
    private HashMap<Structure, List<com.caversoft.color.Color>> voronoiColorMap = new HashMap<>();
    private HashMap<Structure, HashMap<Atom, Vector3f>> posInitMapByStruct = new HashMap<>();
    private Map<Structure, List<String>> tempComputedForChainListByStruct = new HashMap<>();
    private HashMap<Structure, LinkedHashMap<NMA, Double>> returnSortedMapSingleModeByStruct = new HashMap<>();
    private HashMap<Structure, LinkedHashMap<NMA, Double>> returnSortedMapByStruct = new HashMap<>();
    private HashMap<Structure, GenericProperty> selPropChartMapByStruct = new HashMap<>();
    private HashMap<Structure, GenericProperty> selPropChartCombinedMapByStruct = new HashMap<>();
    final private Map<Structure, List<Chain>> activeChainListByStruct = new HashMap<>();
    final private Map<Structure, List<Chain>> activeChainFluctuationsListByStruct = new HashMap<>();
    final private Map<Structure, List<String>> activeChainCompSelListByStruct = new HashMap<>();
    final private Map<Structure, Set<Integer>> activeSelectedChainCompSelListIndicesByStruct = new HashMap<>();
    private final Map<Structure, List<NMA>> activeNmaListSelMapByStruct = new HashMap<>();
    private HashMap<Structure, Boolean> isCorrelationStickEnabledStructMap = new HashMap<>();
    private HashMap<Structure, Boolean> isFluctuationEnabledStructMap = new HashMap<>();
    private Map<Structure, Boolean> correlationStickBooleanStructMap = new HashMap<>();
    private Map<Structure, Boolean> fluctuationActionBooleanStructMap = new HashMap<>();
    private Map<Structure, Boolean> fluctuationBooleanStructMap = new HashMap<>();
    private Map<Structure, Boolean> vectorFieldBooleanStructMap = new HashMap<>();
    private final HashMap<Structure, Set<Integer>> nmaListSelIndexMapByStruct = new HashMap<>();
    private final HashMap<Structure, Set<Integer>> testListSelIndexMapByStruct = new HashMap<>();
    private Map<Structure, Map<Chain, List<Integer>>> sequenceIdComputedForChainMapByStruct = new HashMap<>();
    private Map<Structure, Boolean> isCorrelationFilteredMapByStruct = new HashMap<>();
    private Map<Structure, Boolean> isCorrelationResetMapByStruct = new HashMap<>();
    private Map<Structure, LinkedHashSet<Residue>> filteredResiduesCorrMatrixByStructMap = new HashMap<>();
    private final HashMap<Structure, GUIState> guiStateMapByStruct = new HashMap<>();
    private final HashMap<Structure, GUIState> previousGuiStateMapByStruct = new HashMap<>();
    private Map.Entry<List<Structure>, MustangWrapper> mustangWrapperMapByStructList = null;

    // PRIVATE FINAL THREAD COMPUTATION Variables
    private final Map<Structure, Promise<LinkedHashSet<NMAResult>>> activeNMAResultStructPromiseSetMap = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Structure, Map<Residue, Double>> myMassValuesMapByStruct = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Structure, NMAResult> latestCompletedNMAResultMap = new ConcurrentHashMap<>();

    private final CorrelationComputationManager correlationManager = new CorrelationComputationManager();
    private final ExecutorService computationExecutor = CorrelationComputationManager.createOptimizedExecutor();

    // New computation state tracking
    private final Map<Structure, AtomicReference<LifecycleState>> normalModeComputationStates = new ConcurrentHashMap<>();

    // Define a lifecycle state enum for better state tracking
    public enum LifecycleState {
        IDLE, RUNNING, CANCELING, COMPLETED, FAILED;

        @Override
        public String toString() {
            return name().charAt(0) + name().substring(1).toLowerCase();
        }
    }

    // For large structure throttling
    private final Semaphore largeStructureComputationLimiter = new Semaphore(2); // Limit to 2 large computations

    // For incremental progress reporting
    private final Map<Structure, Consumer<ComputationProgressInfo>> progressReporters = new ConcurrentHashMap<>();
    private static final int PROGRESS_STEPS = 5;

    // For progress reporting
    public static class ComputationProgressInfo {

        private final int step;
        private final int totalSteps;
        private final String message;
        private final int percentComplete;

        public ComputationProgressInfo(int step, int totalSteps, String message) {
            this.step = step;
            this.totalSteps = totalSteps;
            this.message = message;
            this.percentComplete = Math.min(100, step * 100 / totalSteps);
        }

        public int getPercentComplete() {
            return percentComplete;
        }

        public String getMessage() {
            return message;
        }

        @Override
        public String toString() {
            return String.format("[%d%%] %s", percentComplete, message);
        }
    }

    private ConcurrentHashMap<Structure, ModeExploration> singleModeExplorationByStruct = new ConcurrentHashMap<>();
    private ConcurrentHashMap<Structure, ModeExploration> combinedModeExplorationByStruct = new ConcurrentHashMap<>();

    private Map<Structure, Boolean> fluctuationsComputationComplete = new ConcurrentHashMap<>();
    private final Map<Structure, CompletableFuture<Void>> fluctuationComputationsByStruct = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<Structure, AtomicReference<ComputationState>> fluctuationComputationStates = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Structure, CompletableFuture<Void>> structureProcessingFutures = new ConcurrentHashMap<>();

    private volatile boolean isFromWorkspaceVolatile = false;
    private volatile boolean isGlobalLoadingFromWorkspace = false;

    private Map<Structure, AtomicBoolean> normalModeLoadingCompleteByStructure = new ConcurrentHashMap<>();

    private volatile boolean comingFromMainSlider = false;
    /**
     * For NMATopComponent: Add an explicit flag for comparative mode toggling
     */
    private volatile boolean isComparativeToggleSyncing = false;

    /**
     * PRIVATE TUNNEL MAPS Variables
     */
    private HashMap<Tunnel, Integer> activeInitialTunnelSnapshotIdMapByTunnel = new HashMap<>();

    /**
     * PUBLIC single/combined NMA charts Variables
     */
    public double singleBlockHeight = 0d;
    public double singleBlockWidth = 0d;
    public double combineBlockHeight = 0d;
    public double combineBlockWidth = 0d;

    /**
     * PUBLIC Boolean Variables
     */
    public boolean isSingleMatrixPlotChanged = false;
    public boolean isCombineMatrixPlotChanged = false;
    public boolean isColorStrategyFluctWanted = false;
    public boolean isComparativeModeFlucts = false;
    public boolean isStructuralAlignmentToggle = false;
    public boolean isAlignementButtonActivable = true;

    private HashMap<Entry<NMA, Double>, List<Vector3f>> snapMap = new HashMap<>();

    public Map<NMAsCorrelationChartResult, CorrelationDataset> precomputedCorrelationDatasetByStruct = new HashMap();
    private ConcurrentHashMap<NMAsCorrelationChartResult, Map<Residue, Map<Residue, Double>>> corrMapByStruct = new ConcurrentHashMap<>();
    private HashMap<NMAsCorrelationChartResult, List<Float>> corrListPosMapByStruct = new HashMap<>();
    private HashMap<NMAsCorrelationChartResult, List<Float>> corrListNegMapByStruct = new HashMap<>();

    private HashMap<Atom, Vector3f> sphereDispMap = new HashMap<>();
    private HashMap<Vector4f, ArrayList<Atom>> sphereAtomMap = new HashMap<>();

    private LinkedHashMap<SimpleEntry<Integer, Integer>, AbstractDataItemShape> shapeLinkedMap = new LinkedHashMap<>();

    private ArrayList<AbstractDataItemShape> shapeList = new ArrayList<>();

    private final CustomLabelingController customLabelingController;
    private HashMap<Integer, HashMap<Structure, List<Vector4f>>> voronoiSpheresSnapMap = new HashMap<>();
    private HashMap<Integer, HashMap<Integer, Vector4f>> selectedVdSphereMap = new HashMap<>();
    private HashMap<Integer, List<Integer>> selectedVdEdgeListMap = new HashMap<>();
    private HashMap<Integer, List<Integer>> selectedActualNodeListMap = new HashMap<>();
    private HashMap<Integer, List<Integer>> badActualNodeListMap = new HashMap<>();
    private HashMap<Integer, LinkedHashMap<Integer, Vector4f>> selectedSphereMap = new HashMap<>();
    private HashMap<Integer, LinkedHashMap<Integer, Vector4f>> selectedNewSphereMap = new HashMap<>();

    private HashMap<Integer, HashMap<Structure, List<com.caversoft.color.Color>>> voronoiSphereColorMap = new HashMap<>();
    private HashMap<Integer, HashMap<Integer, Vector4f>> selectedVdEdgeMap = new HashMap<>();

    private ArrayList<Atom> compSphereAtomList = new ArrayList<>();
    private Map<Vector4f, Vector3f> compSphereCenterMap = new LinkedHashMap<>();
    private HashMap<Integer, VoronoiDiagram> voronoiDiagramMap = new HashMap<>();
    private HashMap<Integer, List<Integer>> actualNodeListMap = new HashMap<>();
    private HashMap<Integer, HashMap<Integer, List<Integer>>> neighbourListByActualNodeMap = new HashMap<>();
    private String activeTunnelSolution;
    private double vertexThreshold;
    private int firstSnapshot = 0;
    private int secondSnapshot = 0;

    private HashMap<Integer, List<Vector4f>> tunnelSphereListBySnapId = new HashMap<>();
    HashMap<Tunnel, HashMap<Atom, Vector3f>> posInitTunnelMapByTunnel = new HashMap<>();

    List<List<Integer>> nodeTunnels = new ArrayList<List<Integer>>();
    LinkedHashMap<Integer, Double> listVecCostMap = new LinkedHashMap<>();

    private HashMap<File, List<String>> computedForChainFileListMap = new HashMap<>();

    private float amplitude2SliderValue = 0f;
    private int modeSliderValue = 0;
    //private int modeSliderComparativeFluctsValue = 0;

    private ModeExploration modeExplorationTest = null;

    private List<Residue> resdiuesFromComputedForChainList = new ArrayList<>();
    private Map<Structure, List<String>> returnAlignment = new HashMap<>();

    private Map<Tunnel, Boolean> tunnelsComputedByModeTrajMap = new HashMap<>();

    private Pair<Integer, Integer> structuresMinAndMaxResSeq = null;

    private final Map<CorrelationDataset, NMAResult> datasetCorrelationNMAResultMap = new HashMap<>();

    private final Map<Integer, Structure> structureIndicesFromWorkspace = new HashMap<>();

    private volatile HashMap<Structure, Integer> initialLowerSliderValueMapByStruct = new HashMap<>();
    private volatile HashMap<Structure, Integer> initialUpperSliderValueMapByStruct = new HashMap<>();

    private final AtomicBoolean cancellationRequested = new AtomicBoolean(false);
    private final HashMap<String, File> originalTrajectorySourceByStructName = new HashMap<>();
    /**
     * Tracking map to know when structures and normal modes are loaded
     */
    private final Map<String, TrajectoryLoadStatus> trajectoryLoadStatus = new ConcurrentHashMap<>();

    /**
     * Storage for trajectory information from manifests
     */
    private final Map<String, Map<String, String>> externalTrajectoryInfo = new ConcurrentHashMap<>();

    /**
     * Tracking map to know when structures and normal modes are loaded
     */
    private final Map<StorableStructure, StorableNMATrajectory> pendingTrajectories = new ConcurrentHashMap<>();

    private final Object correlationUpdateLock = new Object();

    /**
     * Set the cancellation flag
     */
    public void setCancellationRequested(boolean cancelled) {
        cancellationRequested.set(cancelled);
    }

    /**
     * Check if cancellation was requested
     */
    public boolean isCancellationRequested() {
        return cancellationRequested.get();
    }

    /**
     * Reset the cancellation flag
     */
    public void resetCancellationFlag() {
        cancellationRequested.set(false);
    }

    /**
     * Constructs a new controller with one asynchronous request allowed to run
     * in parallel.
     */
    public NMAController() {
        //super(1);

        propertyController.registerProperty(NMAPropertyID.MODE, new NormalModeProperty());
        propertyController.registerProperty(NMAPropertyID.AMPLITUDE, new AmplitudeProperty());
        propertyController.registerProperty(NMAPropertyID.PHASE, new ModePhaseProperty());
        propertyController.registerProperty(NMAPropertyID.SPHERE_ID, new SphereIdProperty());
        propertyController.registerProperty(NMAPropertyID.SPHERE_OVERLAP, new SphereOverlapProperty());
        propertyController.registerProperty(NMAPropertyID.SPHERE_RADIUS, new SphereRadiusProperty());
        propertyController.registerProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE, new SphereRadiusChangeProperty());
        propertyController.registerProperty(NMAPropertyID.SPHERE_FLUCTUATION, new SphereFluctuationProperty());
        propertyController.registerProperty(NMAPropertyID.NMA_RANK, new NormalModeRankProperty());
        propertyController.registerProperty(NMAPropertyID.CORRELATION, new CorrelationProperty());

        structureController = Lookup.getDefault().lookup(StructureController.class);
        dynamicsController = Lookup.getDefault().lookup(DynamicsController.class);
        nmaResultIdCounter = MIN_NMA_RESULT_ID;
        nmasMapByStruct = new HashMap<>();
        nmaCombinationsMapByStruct = new HashMap<>();
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        tunnelColorController = Lookup.getDefault().lookup(TunnelColorController.class);
        structureColorController = Lookup.getDefault().lookup(StructureColorController.class);
        highlightManager = Lookup.getDefault().lookup(HighlightManager.class);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        customLabelingController = Lookup.getDefault().lookup(CustomLabelingController.class);
        filterManager = Lookup.getDefault().lookup(StructureFilterManager.class);
        workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);
        init();
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        dynamicsController.registerListener(this);
        tunnelController.addTunnelEventListener(this);
        registerListener(this);

        workspaceController.addWorkspaceStateListener(this);

        // Register enhanced trajectory workspace listener
        // Create a single instance to use for both interfaces
        EnhancedTrajectoryWorkspaceListener trajectoryListener = new EnhancedTrajectoryWorkspaceListener();

        // Register for both interfaces
        workspaceController.addWorkspaceDataListener(trajectoryListener);
        workspaceController.addWorkspaceStateListener(trajectoryListener);

    }

    public Boolean checkInputModeFileIntegrity(@NonNull File file) throws IOException, InterruptedException {
        BufferedReader in = null;
        try {
            in = new BufferedReader(new FileReader(file));
        } catch (FileNotFoundException ex) {
            Exceptions.printStackTrace(ex);
            return false;
        }

        if (in == null) {
            Exception ex = new InterruptedException();
            LOG_NMA.error("Loading Normal Modes failed", ex);
            Dialogs.showMessageDialog("<html><body>No normal modes were found due to one of the following reasons:<br />   - file content is corrupted<br />Please, try again.</body></html>",
                    "NMA Computation",
                    NotifyDescriptor.ERROR_MESSAGE);
            return false;
        }
        String modeLine;
        int lineCount = 0;
        Boolean webnmaIntroList = false;
        Boolean webnmaRow5 = false;
        Boolean webnmaRow6 = false;
        Boolean webnmaRow7 = false;
        Boolean webnmaFirstEigenValue = false;
        while ((modeLine = in.readLine()) != null) {
            // check for cancellation
            if (Thread.interrupted()) {
                Exception ex = new InterruptedException();
                LOG_NMA.error("Loading Normal Modes failed", ex);
                Dialogs.showMessageDialog("<html><body>No normal modes were found due to one of the following reasons:<br />   - operation cancelled<br />Please, try again.</body></html>",
                        "NMA Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
                return false;
            }
            lineCount++;

            switch (lineCount) {
                case 1:
                    webnmaIntroList = modeLine.contains("Normal modes text file from WEBnma")
                            || modeLine.contains("Normal modes text file from NMAnalyst");
                    break;
                case 2:
                    webnmaRow5 = modeLine.contains("Row 5");
                    break;
                case 3:
                    webnmaRow6 = modeLine.contains("Row 6");
                    break;
                case 4:
                    webnmaRow7 = modeLine.contains("Row 7");
                    break;
                case 5:
                    webnmaFirstEigenValue = modeLine.startsWith("0") || modeLine.startsWith("-0");
                    break;
                default:
                    return webnmaIntroList && webnmaRow5 && webnmaRow6
                            && webnmaRow7 && webnmaFirstEigenValue;
            }
        }

        return false;
    }

    /**
     * load a normal mode file for a structure.
     *
     * @param structure the structure object?
     * @param file getSelectedFile from JFileChooser
     */
    public NMAResult loadFile(@NonNull Structure structure, @NonNull File file) throws InterruptedException {

        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedException("Thread was interrupted, exiting gracefully...");
        }

        try {
            if (!checkInputModeFileIntegrity(file)) {
                Dialogs.showMessageDialog("<html><body>No normal modes were found due to one of the following reasons:<br />   - selected Normal Mode file type is wrong<br />Please, try again.</body></html>",
                        "NMA Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
                return null;
            }
        } catch (IOException ex) {
            LOG_NMA.error("Loading Normal Modes failed", ex);
            Dialogs.showMessageDialog("<html><body>No normal modes were found due to one of the following reasons:<br />   - selected Normal Mode file type is wrong<br />Please, try again.</body></html>",
                    "NMA Computation",
                    NotifyDescriptor.ERROR_MESSAGE);
            return null;
        }

        System.err.println("\n\n ======= FILE LOADED ========");
        files.put(structure, file);

        structureController.lockStructureWrite(structure);

        NMAs modesObj = null;
        // create a nma result
        NMAResult nmaResult = null;

        try {
            // try calling Loading Class
            try (Loading r = new Loading(file, structure)) {
                modesObj = r.readMMTKModes();
            } catch (IOException ex) {
                LOG_NMA.error("Loading Normal Modes failed", ex);
                Dialogs.showMessageDialog("<html><body>No normal modes were found due to one of the following reasons:<br />   - selected Normal Mode file type is wrong<br />Please, try again.</body></html>",
                        "NMA Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
            } catch (InterruptedException ex) {
                LOG_NMA.error("This should never happen!");
            } catch (ExecutionException ex) {
                Throwable c = ex.getCause();
                if (c instanceof IllegalArgumentException) {
                    Dialogs.showMessageDialog("<html><body>No normal modes were found due to one of the following reasons:<br />   - results were computed on different structure<br />   - results were computed by an incompatible older version<br />    - selected Normal Mode file has the wrong amino acid sequence for the selected structure<br />Please, try again.</body></html>",
                            "NMA Computation",
                            NotifyDescriptor.ERROR_MESSAGE);
                }
                LOG_NMA.error("Loading Normal Modes mismatched", ex);
                //return;
            } catch (StackOverflowError ex) {
                Dialogs.showMessageDialog("<html><body>Normal mode file pattern matching overflowed! Please, try again.</body></html>",
                        "NMA Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
                LOG_NMA.error("Loading Normal Modes failed", ex);
                //return;
            } catch (Exception ex) {
                Dialogs.showMessageDialog("<html><body>No normal modes were found due to one of the following reasons:<br />   - results were computed on different structure<br />   - results were computed by an incompatible older version<br />    - selected Normal Mode file has the wrong amino acid sequence for the selected structure<br />Please, try again.</body></html>",
                        "NMA Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
                LOG_NMA.error("Loading Normal Modes failed", ex);
                //return;
            }
            // add the Structure to the mode Object
            if (modesObj != null) {
                modesObj.getUniverse().addObject(structure);
            } else {
                //clearActiveNMAResultSet(structure);
                NMATopComponent ntc = (NMATopComponent) WindowManager.getDefault().findTopComponent(NMATopComponent.UNIQUE_NAME);
                if (ntc != null) {
                    ntc.setComputationEnabled(true, getActiveChainCompSelectionByStruct(structure) != null
                            && !getActiveChainCompSelectionByStruct(structure).isEmpty());
                }
                return null;
            }

            try {
                nmaResult = new NMAResult(generateNMAResultId(), structure);
            } catch (IncompleteDataException ex1) {
                Exceptions.printStackTrace(ex1);
            }
            if (nmaResult == null) {
                // was caught earlier and avoid loading modes if there's a mismatch with the structure
                return null;
            }

            nmaResult.setComputationDirectory(file.getParentFile());
            nmaResult.setNMAs(modesObj);

            if (nmaResult.getNMACount() == 0) {
                Dialogs.showMessageDialog("<html><body>No normal modes were found in the given directory due to one of the following reasons:<br />   - results were computed on different structure<br />   - results were computed by an incompatible older version<br />Please, try again.</body></html>",
                        "NMA Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
                StatusDisplayer.getDefault().setStatusText("No results loaded.");
            } else {
                // NMAResult have already been loaded/computed before
                /*if (activeNMAResultStructSetMap.get(tr.getStructure()) != null) {
                        clearActiveNMAResultSet(tr.getStructure());
                        fireNMAResultRemovedEvent(tr.getStructure());
                        }
                        setActiveNMAResult(tr.getStructure(), tr);*/
                //addToActiveNMAResult(nmaResult.getStructure(), nmaResult);
                StatusDisplayer.getDefault().setStatusText("Normal Mode loading for structure " + structure + " finished successfully.");

                List<String> computedForChains = getTempComputedForChainListByStruct(nmaResult.getStructure());

                getAsyncStateHandler().signalStateChange();

                // Update the state
                GUIState updatedState = getGuiStateByStruct(nmaResult.getStructure()).withComputedForChains(computedForChains);
                setGuiStateByStruct(updatedState, nmaResult.getStructure());

                nmaResult.getNMAs().setComputedForChainList(computedForChains);
                getComputedForChainFileListMap().put(new File(nmaResult.getStructure().getName()), computedForChains);
                nmaResult.addFilename(getActiveInitialStructureSnapshotIdByStruct(structure), file.getPath());

                // Update the state
                List<NMA> modeList = modesObj.getNMAList();
                GUIState updatedStateAllAvailableModeList = getGuiStateByStruct(structure).withAllAvailableModeList(modeList);
                setGuiStateByStruct(updatedStateAllAvailableModeList, structure);

                getAsyncStateHandler().signalStateStable();

                setNmaListByStruct(nmaResult.getStructure(), modeList);
            }

        } catch (Exception ex) {
            // handle possible failure
            Throwable c = ex.getCause();
            if (c instanceof IOException) {
                Dialogs.fileManagementError();
            } else if (c instanceof OutOfMemoryError) {
                Dialogs.outOfMemoryError();
            } else if (c instanceof ClassNotFoundException) {
                Dialogs.showMessageDialog("<html><body>No normal modes were found in the given directory due to one of the following reasons:<br />   - results were computed on different structure<br />   - results were computed by an incompatible older version<br />Please, try again.</body></html>",
                        "NMA Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
            } else if (c instanceof IllegalArgumentException) {
                Dialogs.showMessageDialog("<html><body>No normal modes were found in the given directory due to one of the following reasons:<br />   - results were computed on different structure<br />   - results were computed by an incompatible older version<br />Please, try again.</body></html>",
                        "NMA Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
            } else if (c instanceof CalculationException) {
                Dialogs.showMessageDialog("<html><body>Channel computation failed!<br />" + c.getMessage() + "</body></html>",
                        "NMA Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
            } else if (c instanceof Exception) {
                if (c instanceof RuntimeException && c.getMessage() != null && c.getMessage().startsWith("java.lang.ClassNotFoundException")) {
                    Dialogs.showMessageDialog("<html><body>No normal modes were found in the given directory due to one of the following reasons:<br />   - results were computed on different structure<br />   - results were computed by an incompatible older version<br />Please, try again.</body></html>",
                            "NMA Computation",
                            NotifyDescriptor.ERROR_MESSAGE);
                } else {
                    Dialogs.genericException((Exception) c);
                }
                Dialogs.genericException((Exception) c);
            }
        } finally {
            structureController.unlockStructureWrite(structure);
        }

        return nmaResult;
    }

    public Promise<Void> computeCombineTrajFromChart() throws IllegalArgumentException, Exception {
        int workunits = 1; //just  1 mode selected at first
        ListenableRunnable runnable;

        Structure structure = getSelectedStructure();
        if (structure == null) {
            return null;
        }

        ModeTrajectory modeTraj = getTopCompModeTrajectory(structure);
        runnable = new ListenableRunnable(workunits) {
            @Override
            public void run() throws InterruptedException, IncompleteDataException, IOException {
                if (getActiveCombinationByStruct(structure) != null) {
                    try {
                        computeCombineFromChart(modeTraj, this::progress);
                    } catch (InterruptedException | IOException | IncompleteDataException ex) {
                        Exceptions.printStackTrace(ex);
                    }
                    //tunnelController.getParams().setEndFrame(structure.getSnapshotCount());
                    //structureController.updateStructure(structure);
                    if (getActiveTunnelByStruct(modeTraj.getStructure()) != null
                            || (isTrajToAllTunnels() && !tunnelController.getTunnelResults(modeTraj.getStructure()).isEmpty())) {
                        try {
                            fixTunnelSnapshotOnTrajectory(modeTraj, structure, false);
                        } catch (IndexOutOfBoundsException ex) {
                            Dialogs.showMessageDialog("<html><body>No tunnel residues were found due to one of the following reasons:<br />   - selected chains are not close to the active tunnel<br />   - results were computed by an incompatible older version<br />"
                                    + "Please, try again.</body></html>",
                                    "NMA trajectory Computation",
                                    NotifyDescriptor.ERROR_MESSAGE);
                            LOG_NMA.error("Tunnel chart computation error");
                            removeFirstActiveModeTrajectoryByStruct(structure);
                            return;
                        }
                    }
                }

                // Would be on a second for loop for all the snapshots of the trajectory
                RenderingRefresher.requestRefresh();
            }
        };
        // disable structure removal when a computation is being performed.
        StructureTopComponent stp = (StructureTopComponent) WindowManager.getDefault().findTopComponent("StructureTopComponent");
        if (stp != null) {
            stp.getStructurePanel(getSelectedStructure()).setCloseEnabled(false);
        }
        // TODO replace with runAsyncTask or change result type
        return computeAsyncTask("Computing Normal Mode trajectory.", runnable)
                .thenApply(r -> null);
    }

    /**
     * Handles token-based tracking of trajectory computations
     */
    public static class TrajectoryToken {

        private static final Map<Structure, TrajectoryToken> activeTokens = new ConcurrentHashMap<>();
        private final UUID id;
        private final AtomicBoolean canceled = new AtomicBoolean(false);
        private final AtomicBoolean completed = new AtomicBoolean(false);

        private TrajectoryToken() {
            this.id = UUID.randomUUID();
        }

        /**
         * Creates a new active token for the structure
         */
        public static TrajectoryToken create(Structure structure) {
            TrajectoryToken token = new TrajectoryToken();

            // Cancel any existing token first
            TrajectoryToken oldToken = activeTokens.put(structure, token);
            if (oldToken != null) {
                oldToken.cancel();
            }

            return token;
        }

        /**
         * Checks if this token is still the active token for the structure
         */
        public boolean isActiveFor(Structure structure) {
            TrajectoryToken active = activeTokens.get(structure);
            return active != null && active.id.equals(this.id);
        }

        /**
         * Marks this token as canceled
         */
        public void cancel() {
            canceled.set(true);
        }

        /**
         * Marks this token as completed
         */
        public void complete() {
            completed.set(true);
        }

        /**
         * Checks if this token is canceled
         */
        public boolean isCanceled() {
            return canceled.get();
        }

        /**
         * Checks if this token is completed
         */
        public boolean isCompleted() {
            return completed.get();
        }

        /**
         * Removes this token if it's the active one
         */
        public void remove(Structure structure) {
            if (isActiveFor(structure)) {
                activeTokens.remove(structure);
            }
        }

        /**
         * Gets the token's UUID
         */
        public UUID getId() {
            return id;
        }
    }

    /**
     * Computes a trajectory for the given structure based on the active normal
     * modes.
     *
     * @param structure The structure to compute the trajectory for
     * @param token The computation token
     * @return A promise representing the asynchronous computation
     * @throws IllegalArgumentException If the structure is null
     * @throws Exception If an error occurs during computation setup
     */
    public Promise<Void> computeTraj(Structure struct) throws IllegalArgumentException, Exception {
        LOG_NMA.info("NMAController.computeTraj called for " + (struct != null ? struct.getName() : "null"));

        if (struct == null) {
            LOG_NMA.warn("Cannot compute trajectory: structure is null");
            return null;
        }

        // Log active modes/combinations
        NMACombination activeCombination = getActiveCombinationByStruct(struct);
        NMA activeNma = getActiveModeByStruct(struct);

        // Check for the active tunnel before starting
        Tunnel activeTunnel = getActiveTunnelByStruct(struct);
        if (activeTunnel != null) {
            LOG_NMA.info("Active tunnel found: " + activeTunnel.getName());
        } else {
            LOG_NMA.info("No active tunnel found for structure");
        }

        ModeTrajectory modeTraj = getTopCompModeTrajectory(struct);
        LOG_NMA.info("ModeTrajectory created: " + modeTraj);

        ListenableRunnable runnable = new ListenableRunnable(1) {
            @Override
            public void run() throws InterruptedException, IncompleteDataException, IOException {
                try {
                    LOG_NMA.info("Starting trajectory computation runnable for " + struct.getName());

                    boolean isTrajectoryAborted = false;

                    // Check for interruption
                    if (Thread.currentThread().isInterrupted()) {
                        LOG_NMA.info("Thread interrupted at start of computation");
                        throw new InterruptedException("Computation interrupted");
                    }

                    if (activeCombination != null || activeNma != null) {
                        // Save tunnel snapshot if there's an active tunnel
                        if (activeTunnel != null) {
                            LOG_NMA.info("Saving current mid tunnel snapshot");
                            saveCurrentMidTunnelSnapshot(struct);
                        }

                        // Check for interruption
                        if (Thread.currentThread().isInterrupted()) {
                            LOG_NMA.info("Thread interrupted after saving tunnel snapshot");
                            throw new InterruptedException("Computation interrupted");
                        }

                        // Compute single mode or combined modes
                        if (activeNma != null) {
                            LOG_NMA.info("Computing trajectory for single mode: " + activeNma.getName());
                            isTrajectoryAborted = computeSingle(modeTraj, activeNma, this::progress);
                            LOG_NMA.info("Single mode trajectory computation result: "
                                    + (isTrajectoryAborted ? "aborted" : "completed"));
                            setActiveTrajectoryModes(struct, Arrays.asList(activeNma.getNumber() + 1));
                        } else if (activeCombination != null && activeCombination.getNmaSet().size() > 1) {
                            LOG_NMA.info("Computing trajectory for combined modes");
                            isTrajectoryAborted = computeCombine(modeTraj, this::progress);
                            LOG_NMA.info("Combined modes trajectory computation result: "
                                    + (isTrajectoryAborted ? "aborted" : "completed"));
                            List<Integer> listActiveModeNumbers = activeCombination.getNmaSet().stream()
                                    .map(m -> m.getNumber() + 1).collect(Collectors.toList());
                            setActiveTrajectoryModes(struct, listActiveModeNumbers);
                            LOG_NMA.info("Active trajectory modes set");
                        }

                        // Check for interruption
                        if (Thread.currentThread().isInterrupted()) {
                            LOG_NMA.info("Thread interrupted after trajectory computation");
                            throw new InterruptedException("Computation interrupted");
                        }

                        // Handle tunnel snapshot ONLY if there's an active tunnel and trajectory wasn't aborted
                        if (!isTrajectoryAborted && activeTunnel != null) {
                            LOG_NMA.info("Fixing tunnel snapshot on trajectory");
                            // Set a timeout for this operation
                            ExecutorService tunnelExecutor = Executors.newSingleThreadExecutor();
                            Future<Void> tunnelTask = tunnelExecutor.submit(() -> {
                                fixTunnelSnapshotOnTrajectory(modeTraj, struct, false);
                                return null;
                            });

                            try {
                                // Short timeout to prevent hanging
                                tunnelTask.get(2, TimeUnit.SECONDS);
                                LOG_NMA.info("Tunnel snapshot fixing completed in time");
                            } catch (TimeoutException e) {
                                LOG_NMA.warn("Tunnel snapshot fixing timed out, continuing without it");
                                tunnelTask.cancel(true);
                            } catch (Exception e) {
                                LOG_NMA.error("Error fixing tunnel snapshots", e);
                            } finally {
                                tunnelExecutor.shutdownNow();
                            }
                        } else if (activeTunnel == null) {
                            LOG_NMA.info("No active tunnel, skipping tunnel snapshot fixing");
                        }
                    } else {
                        LOG_NMA.warn("No active mode or combination found - cannot compute trajectory");
                    }

                    LOG_NMA.info("Requesting rendering refresh");
                    RenderingRefresher.requestRefresh();
                    LOG_NMA.info("Trajectory computation completed successfully");
                } catch (InterruptedException ex) {
                    LOG_NMA.error("Trajectory computation was interrupted");
                    throw ex;
                } catch (Exception ex) {
                    LOG_NMA.error("Error in trajectory computation", ex);
                    throw ex;
                } finally {
                    LOG_NMA.info("Runnable execution finished");
                }
            }
        };

        // Run the computation and return a promise
        LOG_NMA.info("Starting async task for trajectory computation");
        return trajControler.runAsyncTask("run trajetory", runnable).thenApply(r -> null);
    }

    /**
     * Checks if the current thread has been interrupted and throws an
     * InterruptedException if so.
     *
     * @throws InterruptedException if the thread has been interrupted
     */
    private void checkInterruption() throws InterruptedException {
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedException("Trajectory computation interrupted");
        }
    }

    /**
     * Checks if the current thread has been interrupted or if a token has been
     * canceled.
     *
     * @param token The token to check
     * @throws InterruptedException if the thread is interrupted or token is
     * canceled
     */
    private void checkInterruption(TrajectoryToken token) throws InterruptedException {
        if (Thread.currentThread().isInterrupted() || token.isCanceled()) {
            throw new InterruptedException("Trajectory computation interrupted");
        }
    }

    /**
     * Ensures the structure is in a consistent state for trajectory
     * computation.
     *
     * @param structure The structure to check
     * @return True if the structure is in a consistent state, false otherwise
     */
    private boolean ensureStructureConsistency(Structure structure) {
        if (structure == null) {
            return false;
        }

        // Verify the structure has atoms
        if (structure.getAtoms().isEmpty()) {
            LOG_NMA.warn("Structure has no atoms: " + structure.getName());
            return false;
        }

        // Check that atoms have bonds (prevent ATOM_NO_BONDS_FAIL)
        boolean hasAtomWithNoBonds = structure.getAtoms().stream()
                .anyMatch(atom -> atom.getBonds().isEmpty() && !atom.isHydrogen());

        if (hasAtomWithNoBonds) {
            LOG_NMA.warn("Structure contains non-hydrogen atoms without bonds: " + structure.getName());
            // We might want to attempt to fix this or return false
            // For now, log a warning but continue
        }

        return true;
    }

    public void setActiveTrajectoryModes(Structure structure, List<Integer> modeNumbers) {
        String modeInfo = modeNumbers.stream()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
        activeTrajectoryModes.put(structure, modeInfo);
    }

    public String getActiveTrajectoryModes(Structure structure) {
        return activeTrajectoryModes.get(structure);
    }

    /**
     * Gets the active modes used in the trajectory for a structure
     *
     * @param structure The structure
     * @return List of mode numbers (1-based)
     */
    public List<Integer> getActiveTrajectoryModeNumbers(Structure structure) {
        // Check for active modes or combinations
        List<Integer> activeModes = new ArrayList<>();

        // From active mode
        NMA activeMode = getActiveModeByStruct(structure);
        if (activeMode != null) {
            activeModes.add(activeMode.getNumber() + 1); // Convert to 1-based
        } // From active combination
        else if (getActiveCombinationByStruct(structure) != null) {
            NMACombination combination = getActiveCombinationByStruct(structure);
            activeModes = combination.getNmaSet().stream()
                    .map(nma -> nma.getNumber() + 1) // Convert to 1-based
                    .collect(Collectors.toList());
        }

        return activeModes;
    }

    /**
     * Get active NMA objects based on mode numbers
     */
    private List<NMA> getActiveNMAForTrajectory(Structure structure, List<Integer> modeNumbers) {
        List<NMA> activeModes = new ArrayList<>();

        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);
        if (!nmaResult.isPresent()) {
            return activeModes;
        }

        NMAs nmas = nmaResult.get().getNMAs();
        if (nmas == null) {
            return activeModes;
        }

        // Convert mode numbers to actual NMA objects
        for (Integer modeNumber : modeNumbers) {
            // Mode numbers are 1-based, but NMA internal numbers are 0-based
            NMA nma = nmas.getNMAList().get(modeNumber - 1);
            if (nma != null) {
                activeModes.add(nma);
            }
        }

        return activeModes;
    }

    public void removeActiveTrajectoryModes(Structure structure) {
        activeTrajectoryModes.remove(structure);
    }

    @Override
    public void onCorrelationThresholdChanged() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onCorrelationsComputed(Structure structure) {
        // Handle the correlation sticks
        /*Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);
        Boolean currentButtonStateForStruct = getCorrelationStickBooleanStructMap().getOrDefault(structure, false);

        if (currentButtonStateForStruct && nmaResult.isPresent()
                && getCorrMapByStruct(structure) != null) {
            if (!renderManager.isStructureRenderingTypePresent(NMARenderingType.NMA_CORRELATION)) {
                /*activateCorrelationStrategy(renderManager)
                .whenComplete((r, t) -> {
                // either fnished or failed, re-enable all GUI components
                //WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false, false));
                RenderingRefresher.requestRefresh();
                });*/

 /*renderManager.activateStructureRenderingType(structure, NMARenderingType.NMA_CORRELATION);
                RenderingRefresher.requestRefresh();
            }
        } else {
            // Check structure rendering status
            if (renderManager.isStructureRenderingTypePresent(NMARenderingType.NMA_CORRELATION)) {
                renderManager.deactivateStructureRenderingType(structure, NMARenderingType.NMA_CORRELATION);
            }
        }*/
    }

    @Override
    public void onCorrelationSticksChanged(Structure structure) {

    }

    //@Override
    protected void clear() {
    }

    @Override
    public void onWorkspaceSaveStarted() {

    }

    @Override
    public void onWorkspaceSaveFinished() {

    }

    @Override
    public void onWorkspaceLoadStarted() {
        // Clear trajectory tracking state
        trajectoryLoadStatus.clear();
        pendingTrajectories.clear();
        externalTrajectoryInfo.clear();
    }

    @Override
    public void onWorkspaceLoadFinished() {

    }

    private class ModeController extends AbstractController {

        public Promise<List<Void>> runComputation(ListenableRunnable runnable) {
            return computeAsyncTask("Computing Normal Modes.", runnable);
        }
    }
    private ModeController modeControler = new ModeController() {
    };

    /**
     * Controller for asynchronous trajectory computations
     */
    private class TrajectoryController extends AbstractController {

        public Promise<List<Void>> runAsyncTask(String message, ListenableRunnable runnable) {
            LOG_NMA.info("TrajectoryController.runAsyncTask: " + message);

            // Add timeout protection to the runnable with shorter timeout (5 seconds)
            ScheduledExecutorService timeoutExecutor = Executors.newSingleThreadScheduledExecutor();
            final AtomicBoolean completed = new AtomicBoolean(false);
            final AtomicReference<Thread> workerThread = new AtomicReference<>();

            ListenableRunnable wrappedRunnable = new ListenableRunnable(1) {
                @Override
                public void run() throws InterruptedException, IncompleteDataException, IOException, Exception {
                    // Store the current thread for potential interruption
                    workerThread.set(Thread.currentThread());

                    // Schedule a timeout that will interrupt if the computation takes too long
                    ScheduledFuture<?> future = timeoutExecutor.schedule(() -> {
                        if (!completed.get() && workerThread.get() != null) {
                            LOG_NMA.warn("Computation taking too long, interrupting thread");
                            workerThread.get().interrupt();
                        }
                    }, 5, TimeUnit.SECONDS);

                    try {
                        runnable.run();
                    } finally {
                        // Mark as completed and cancel the timeout
                        completed.set(true);
                        future.cancel(false);
                        timeoutExecutor.shutdownNow();
                        LOG_NMA.info("Wrapped runnable completed");
                    }
                }

            };

            return super.computeAsyncTask(message, wrappedRunnable);
        }
    }

    private TrajectoryController trajControler = new TrajectoryController() {
    };

    private class SNMVController extends AbstractController {

        public Promise<List<Void>> runComputation(ListenableRunnable runnable) {
            return computeAsyncTask("Computing Single Normal Mode View.", runnable);
        }
    }
    private SNMVController snmvControler = new SNMVController() {
    };

    public class CorrelationController extends AbstractController {

        public Promise<List<Void>> runComputation(ListenableRunnable runnable) {
            return computeAsyncTask("Computing Correlations.", runnable);
        }
    }
    public CorrelationController correlationController = new CorrelationController() {
    };

    public void fixTunnelSnapshotOnTrajectory(ModeTrajectory modeTraj, Structure struct, boolean isTunnelLoaded) {
        LOG_NMA.info("fixTunnelSnapshotOnTrajectory started for " + struct.getName());

        // Immediate return conditions
        Tunnel activeTunnel = getActiveTunnelByStruct(struct);
        if (activeTunnel == null) {
            LOG_NMA.info("No active tunnel found, returning immediately");
            return;
        }

        if (Thread.currentThread().isInterrupted()) {
            LOG_NMA.info("Thread interrupted, returning immediately");
            return;
        }
        tunnelController.getParams().setEndFrame(struct.getSnapshotCount());
        structureController.updateStructure(struct);
        int initialActiveTunnelSnapshotId = getActiveInitialTunnelSnapshotIdByTunnel(activeTunnel);
        if (activeTunnel != null || (isTrajToAllTunnels() && !tunnelController.getTunnelResults(struct).isEmpty())) {
            // detecting if the tunnels have been computed normally on a NMA trajectory
            List<TunnelSnapshot> tsList = new ArrayList<>();
            List<TunnelSnapshot> tsListBase = new ArrayList<>();
            List<TunnelSnapshot> tsListInitial = new ArrayList<>();
            if (activeTunnel != null) {
                tsListBase = activeTunnel.getTunnelSnapshots();
            } else if (isTrajToAllTunnels()) {
                // TODO If it is all Tunnels, why only taking the first one here??
                tsListBase = getLatestActiveTunnelResultByStruct(struct).getTunnel(0).getTunnelSnapshots();
            }
            for (TunnelSnapshot ts : tsListBase) {
                if (ts.getName() != null) {
                    String[] stts = ts.getName().split(".pdb");
                    if (stts.length > 1) {
                        if (stts[1].equals("0.0") || stts[1].equals("0")) {
                            tsList.add(ts);
                        }
                    } else if (stts[0] == null ? getSelectedStructure().getName() == null : stts[0].equals(getSelectedStructure().getName())) {
                        tsList.add(ts);
                    }
                }
            }
            if (activeTunnel != null && activeTunnel.getTunnelSnapshots().stream().anyMatch(s -> s.getSnapshotId() == initialActiveTunnelSnapshotId)) {
                tsListInitial = tsListBase.stream().filter(t -> t.getSnapshotId() == initialActiveTunnelSnapshotId).collect(Collectors.toList());
            }
            if (!tsList.isEmpty() || tsListInitial.size() == 1) {
                try {
                    recenterTunnelTrajectory(modeTraj, isTunnelLoaded);
                } catch (IndexOutOfBoundsException ex) {
                    Dialogs.showMessageDialog("<html><body>No tunnel residues were found due to one of the following reasons:<br />   - selected chains are not close to the active tunnel<br />   - results were computed by an incompatible older version<br />"
                            + "Please, try again.</body></html>",
                            "NMA trajectory Computation",
                            NotifyDescriptor.ERROR_MESSAGE);
                    LOG_NMA.error("Tunnel chart computation error");
                    removeFirstActiveModeTrajectoryByStruct(struct);
                    return;
                } catch (NullPointerException npe) {
                    Dialogs.showMessageDialog("<html><body>No tunnel residues were found due to one of the following reasons:<br />   - selected chains are not close to the active tunnel<br />   - results were computed by an incompatible older version<br />"
                            + "Please, try again.</body></html>",
                            "NMA trajectory Computation",
                            NotifyDescriptor.ERROR_MESSAGE);
                    LOG_NMA.error("Tunnel chart computation error");
                    return;
                }
            } else {
                /**
                 * TODO saving current mid tunnel snapshot in modeExploration??
                 *
                 * Useless here, there is no tunnel snapshot for the initial
                 * midpoint id (4)
                 */
                //saveCurrentMidTunnelSnapshot(struct);

                addTunnelSnapshsotFromTrajectory(modeTraj, getActiveTunnelByStruct(struct), isTunnelLoaded);
                // TODO fix saved mid tunnel snapshots for left over tunnels (neede only for computed tunnels?)

                for (Tunnel currentTunnel : getLatestActiveTunnelResultByStruct(modeTraj.getStructure()).getTunnels()) {
                    if (!currentTunnel.equals(getActiveTunnelByStruct(struct))) {
                        int midTunnelSnapshotId = getActiveInitialTunnelSnapshotIdByTunnel(getActiveTunnelByStruct(struct));
                        TunnelSnapshot midTunnelSnapshot = currentTunnel.getTunnelSnapshotById(midTunnelSnapshotId);
                        if (midTunnelSnapshot != null) {
                            midTunnelSnapshot.setSnapshotId(midTunnelSnapshotId + 1, midTunnelSnapshotId);
                            setTunnelComputedByModeTraj(getActiveTunnelByStruct(struct), true);
                        } else if (currentTunnel.getTunnelSnapshotById(midTunnelSnapshotId) != null) {
                            currentTunnel.getTunnelSnapshotById(midTunnelSnapshotId).setSnapshotId(midTunnelSnapshotId + 1, midTunnelSnapshotId);
                            setTunnelComputedByModeTraj(getActiveTunnelByStruct(struct), true);
                        }
                    } else if (currentTunnel.getTunnelSnapshotCount() > modeTraj.getStructure().getSnapshotCount()) {
                        duplicatingLastTunnelSnapshotForTrajectory(currentTunnel);
                    }
                }

                setActiveInitialStructureSnapshotIdFromModeTraj(modeTraj.getStructure());

                System.out.print("What if the tunnel has no snapshot in the base structure?");
            }
        }
    }

    public Promise<Void> renderCorrelationChart(IMatrixDataset dataset, Image buffer, Graphics2D offscreen,
            Rectangle2D offscreenArea) {

        CorrelationTopComponent ctc = (CorrelationTopComponent) WindowManager.getDefault().findTopComponent(CorrelationTopComponent.UNIQUE_NAME);

        ListenableRunnable runnable = new ListenableRunnable(1) {

            @Override
            public void run() {
                CorrelationPlot plotFromPanel = null;
                if (ctc != null) {
                    CorrelationPanel cPanel = ctc.getCorrelationPanel1();
                    if (cPanel != null) {
                        plotFromPanel = cPanel.getPlotFromPanel();
                    }
                }

                Graphics2D offscreen = (Graphics2D) buffer.getGraphics();

                List<PropertyValue_OLD> rowKeys = dataset.getRowKeys();
                List<PropertyValue_OLD> columnKeys = dataset.getColumnKeys();

                double BLOCK_WIDTH = offscreenArea.getWidth() / (float) columnKeys.size();
                double BLOCK_HEIGHT = offscreenArea.getHeight() / (float) rowKeys.size();

                int i = 1;
                for (PropertyValue_OLD columnKey : columnKeys) {
                    int j = 1;
                    for (PropertyValue_OLD rowKey : rowKeys) {
                        IDataItem_OLD pair = dataset.getPair(rowKey, columnKey);
                        Rectangle2D itemArea = new Rectangle2D.Double(offscreenArea.getMaxX() - i * BLOCK_WIDTH, offscreenArea.getMaxY() - j * BLOCK_HEIGHT, BLOCK_WIDTH - 1, BLOCK_HEIGHT - 1);
                        if (pair != null && pair.isVisible()) {
                            SimpleDataItemShape<? extends Shape> itemShape = plotFromPanel.getDataItemShape(pair, itemArea);
                            plotFromPanel.registerDataItemShape(itemShape);
                            itemShape.setRenderingStyle(true, true);
                            itemShape.draw(offscreen);
                        } else {
                            offscreen.setColor(new com.caversoft.color.Color(230, 230, 230).toColor());
                            offscreen.fill(itemArea);
                        }
                        j++;
                    }
                    i++;
                }
            }
        };

        return computeAsyncTask("Rendering Normal Mode Correlations.", runnable)
                .thenApply(r -> null);
    }

    public boolean resolveIsMidTunnelSnapshot(Tunnel tunnel, ModeTrajectory modeTraj, int i, int midStructureSnapshotId, int midTunnelSnapshotId) {
        boolean isTrajBeingComputed = false;
        int tunnelSnapCount = tunnel.getTunnelSnapshotCount();
        if (tunnelSnapCount > 1 && tunnelSnapCount < modeTraj.getTrajRange()) {
            isTrajBeingComputed = true;
        }

        boolean isTunnelModeTraj = false;
        boolean isIMidId = i == midStructureSnapshotId;
        if (getIsTunnelComputedByModeTraj(getActiveTunnelByStruct(modeTraj.getStructure()))) {
            // The Tunnel has already went through modeTraj
            isTunnelModeTraj = getIsTunnelComputedByModeTraj(getActiveTunnelByStruct(modeTraj.getStructure()));
        } else {
            isTunnelModeTraj = !getIsTunnelComputedByModeTraj(getActiveTunnelByStruct(modeTraj.getStructure()));
        }

        return isTunnelModeTraj && isTrajBeingComputed && isIMidId;
    }

    public TunnelSnapshot updateTunnelTrajectory(ModeTrajectory modeTraj, Tunnel currentTunnel, int i, Boolean isTunnelLoaded) {
        TunnelSnapshot newTunSnapTest = null;
        int midStructureSnapshotId = getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure());
        int midTunnelSnapshotId = getActiveInitialTunnelSnapshotIdByTunnel(currentTunnel);
        if (resolveIsMidTunnelSnapshot(currentTunnel, modeTraj, i, midStructureSnapshotId, midTunnelSnapshotId)) {
            TunnelSnapshot midTunnelSnapshot = currentTunnel.getTunnelSnapshotById(midTunnelSnapshotId);
            midTunnelSnapshot.setSnapshotId(i + 1, i);
            setTunnelComputedByModeTraj(getActiveTunnelByStruct(modeTraj.getStructure()), true);

            // Getting Latest ModeExploration by structure
            Optional<ModeExploration> latestModeExpl = getLatestModeExploration(currentTunnel.getStructure(), false);
            if (latestModeExpl != null && latestModeExpl.isPresent()) {
                latestModeExpl.get().setCurrentInitialTunnelSnapshot(midTunnelSnapshot);
            }
            return midTunnelSnapshot;
        } else {
            Map<Atom, Vector3f> snap = modeTraj.getCurrSnapMapBySnapId().get(i + 1);
            List<Vector4f> tunnelSpheres = new ArrayList<>();
            if (snap != null) {
                HashMap<Atom, Vector3f> snapTunnelMap = new HashMap<>();
                for (Atom atom : getInitialPositionMapByStruct(modeTraj.getStructure(), midStructureSnapshotId).get(modeTraj.getStructure()).keySet()) {
                    snapTunnelMap.put(atom, snap.get(atom));
                }

                /**
                 * =============================================================
                 * Computation of local sphere displacement
                 * =============================================================
                 */
                tunnelSpheres = compSphereVecLocal(currentTunnel,
                        tunnelInitialSelection(midTunnelSnapshotId, currentTunnel), snapTunnelMap, true);
            }

            if (i != midTunnelSnapshotId) {
                newTunSnapTest = new TunnelSnapshot(i + 1, i);
                newTunSnapTest.setName("testSnaphot_" + i);
                for (Vector4f sph : tunnelSpheres) {
                    newTunSnapTest.addSphere(sph);
                }
                currentTunnel.addTunnelSnapshot(newTunSnapTest);
            } else {
                throw new NullPointerException("TEST");
            }
        }

        return newTunSnapTest;
    }

    public void resolveTunnelLoadedFrames(Tunnel tunnel) {
        Set<Integer> frameSet = new HashSet<>();
        for (TunnelSnapshot ts : tunnel.getTunnelSnapshots()) {
            frameSet.add(ts.getSnapshotId());
        }
        tunnel.getTunnelResult().setLoadedFrames(frameSet);
    }

    public void addTunnelSnapshsotFromTrajectory(ModeTrajectory modeTraj, Tunnel currentTunnel, Boolean isTunnelLoaded) {
        List<TunnelSnapshot> tunnelSnapshotList = new ArrayList<>();
        int structureSnapshotCountId = modeTraj.getTrajRangeNegPos();
        final int tsCount = currentTunnel.getTunnelSnapshotCount();
        if (tsCount > modeTraj.getTrajRange()) {
            for (int i = 0; i < tsCount; i += 1) {
                final AtomicInteger tsCpt = new AtomicInteger(i);
                currentTunnel.getTunnelSnapshots().removeIf(t -> t.getSnapshotId() == tsCpt.get()
                        && t.getSnapshotId() != getActiveInitialTunnelSnapshotIdByTunnel(currentTunnel));
            }
        }

        if (currentTunnel.getTunnelSnapshots().stream()
                .anyMatch(s -> s.getSnapshotId() == getActiveInitialTunnelSnapshotIdByTunnel(currentTunnel))) {
            for (int i = 0; i <= structureSnapshotCountId; i += 1) {

                /**
                 * =============================================================
                 * The new tunnel trajectory is recomputed
                 * =============================================================
                 */
                TunnelSnapshot ts = updateTunnelTrajectory(modeTraj, currentTunnel, i, isTunnelLoaded);

                if (ts != null) {
                    tunnelSnapshotList.add(ts);
                }
            }
        }
        /**
         * Detect here if we are in the case of tl_007_1 of 1bn6.pdb, where the
         * tunnel has no tunnelSnapshot at the initial un-deformed structure
         */
        /*else if (tunnelSnapshotList.isEmpty() && !currentTunnel.getTunnelSnapshots().stream()
        .anyMatch(s -> s.getSnapshotId() == getActiveInitialTunnelSnapshotIdByTunnel(currentTunnel))) {
        for (int i = 0; i <= structureSnapshotCountId; i += 1) {
        
        //TunnelSnapshot ts = updateTunnelTrajectory(modeTraj, currentTunnel, i);
        TunnelSnapshot newTunSnapTest = null;
        int midStructureSnapshotId = getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure());
        int midTunnelSnapshotId = getActiveInitialTunnelSnapshotIdByTunnel(currentTunnel);
        
        // Test if the snapsshotId is the same as the available ones for the currentTunnel
        final int snapId = i + 1;
        if (currentTunnel.getTunnelSnapshots().stream().anyMatch(s -> s.getSnapshotId() == snapId)) {
        
        Map<Atom, Vector3f> snap = modeTraj.getCurrSnapMapBySnapId().get(i + 1);
        List<Vector4f> tunnelSpheres = new ArrayList<>();
        if (snap != null) {
        HashMap<Atom, Vector3f> snapTunnelMap = new HashMap<>();
        for (Atom atom : getInitialPositionMapByStruct(modeTraj.getStructure(), midStructureSnapshotId).get(modeTraj.getStructure()).keySet()) {
        snapTunnelMap.put(atom, snap.get(atom));
        }
        
        // find residues
        LiningResidues liningResidues = new LiningResidues();
        
        // it is possible that the given tunnel does not have enough snapshots than the referenceSnapshotCount
        Set<Residue> residues = liningResidues.getResidues(currentTunnel.getStructure(), currentTunnel, snapId);
        
        List<Residue> remain = new ArrayList<>(residues);
        // Get corresponding initialStructurePositions
        HashMap<Atom, Vector3f> tempTunnelAtomMap = new HashMap<>();
        for (Residue res : remain) {
        if (res.isAminoAcid() && !res.isSolvent()) {
        for (Atom at : res.getAtoms()) {
        // Be careful! getPosition() gets the current played Snapshot atom initialStructurePositions
        tempTunnelAtomMap.put(at, at.getPosition(snapId));
        }
        }
        }
        
        tunnelSpheres = compSphereVecLocal(modeTraj, currentTunnel, tempTunnelAtomMap, snapTunnelMap, true);
        }
        
        if (i != midTunnelSnapshotId) {
        newTunSnapTest = new TunnelSnapshot(i + 1, i);
        newTunSnapTest.setName("testSnaphot_" + i);
        for (Vector4f sph : tunnelSpheres) {
        newTunSnapTest.addSphere(sph);
        }
        currentTunnel.addTunnelSnapshot(newTunSnapTest);
        }
        
        if (newTunSnapTest != null) {
        tunnelSnapshotList.add(newTunSnapTest);
        }
        }
        }
        }*/

        Iterable<TunnelSnapshot> reverse = new IteratorIterable(new ReverseListIterator(tunnelSnapshotList));
        int counter = 0;
        for (TunnelSnapshot currentSnap : reverse) {
            if (counter == 0) {
                counter += 1;
                continue;
            }
            TunnelSnapshot newTunSnapTest = new TunnelSnapshot(tunnelSnapshotList.size() + counter, tunnelSnapshotList.size() - 1 + counter);
            newTunSnapTest.setName("testSnaphot_" + String.valueOf(tunnelSnapshotList.size() - 1 + counter));
            for (Vector4f sph : currentSnap.getSpheres()) {
                //if (tunnelSpheres.indexOf(sph) <= 93) {
                newTunSnapTest.addSphere(new Vector4f(sph.x, sph.y, sph.z, sph.w));
                //}
            }
            currentTunnel.addTunnelSnapshot(newTunSnapTest);
            //currentTunnel.getTunnelResult().getLoadedFrames().add(tunnelSnapshotList.size() + counter);        
            resolveTunnelLoadedFrames(currentTunnel);
            counter += 1;
        }
        setActiveInitialTunnelSnapshotId(currentTunnel);
    }

    public void saveCurrentMidTunnelSnapshot(Structure structure) {
        // getActiveTunnelByStruct(structure) is NOT null

        /**
         * This method is called as a memoization of tunnel snapshot before the
         * trajectory computation But it doesn't check if there was a tunnel
         * computation from before and neither if this trajectory was from
         * normal modes or MD and assumes 0 as a middle structure snapshotId
         */
        /**
         * TODO 21012024 To investigate about it here?
         */
        /*ModeTrajectory modeTraj = getLatestActiveModeTrajectoryByStruct(structure);
        if (modeTraj == null && structure.isDynamic()) {
        // case of MD and first mode trajectory
        if (activeInitialStructureSnapshotIdMapByStruct.get(structure) == null) {
        
        }
        }*/
        int currentMidStructureSnapshotId = getActiveInitialStructureSnapshotIdByStruct(structure);
        TunnelSnapshot currentMidTunnelSnapshot = getActiveTunnelByStruct(structure).getTunnelSnapshotById(currentMidStructureSnapshotId);
        if (currentMidTunnelSnapshot != null) {
            // TODO Why using ModeExploration vs. ModeTrajectory??
            // Getting Latest ModeExploration by structure
            Optional<ModeExploration> latestModeExpl = getLatestModeExploration(structure, false);
            if (latestModeExpl != null && latestModeExpl.isPresent()) {
                latestModeExpl.get().setCurrentInitialTunnelSnapshot(currentMidTunnelSnapshot);
            }
        }
    }

    public void recenterTunnelTrajectory(ModeTrajectory modeTraj, Boolean isTunnelLoaded) {
        //structureController.getFirstAmodeTraj.getTrajRange()ctiveStructure().getAtomPositions().getSnapshotCount();
        Structure structure = modeTraj.getStructure();
        if ((isTrajToAllTunnels() && !tunnelController.getTunnelResults(structure).isEmpty())) {
            for (Tunnel currentTunnel : getLatestActiveTunnelResultByStruct(modeTraj.getStructure()).getTunnels()) {
                saveCurrentMidTunnelSnapshot(structure);

                /**
                 * =============================================================
                 * Reconstruction of the tunnel spheres
                 * =============================================================
                 */
                addTunnelSnapshsotFromTrajectory(modeTraj, currentTunnel, isTunnelLoaded);

                if (currentTunnel.getTunnelSnapshotCount() > modeTraj.getStructure().getSnapshotCount()) {
                    duplicatingLastTunnelSnapshotForTrajectory(currentTunnel);
                }
            }
        } else if (getActiveTunnelByStruct(structure) != null && getActiveTunnelByStruct(structure).getStructure().equals(modeTraj.getStructure())) {
            // TODO saving current mid tunnel snapshot in modeExploration
            saveCurrentMidTunnelSnapshot(structure);

            /**
             * =============================================================
             * Reconstruction of the tunnel spheres
             * =============================================================
             */
            addTunnelSnapshsotFromTrajectory(modeTraj, getActiveTunnelByStruct(structure), isTunnelLoaded);
            // TODO fix saved mid tunnel snapshots for left over tunnels (neede only for computed tunnels?)

            for (Tunnel currentTunnel : getLatestActiveTunnelResultByStruct(modeTraj.getStructure()).getTunnels()) {
                if (!currentTunnel.equals(getActiveTunnelByStruct(structure))) {
                    int midTunnelSnapshotId = getActiveInitialTunnelSnapshotIdByTunnel(getActiveTunnelByStruct(structure));
                    TunnelSnapshot midTunnelSnapshot = currentTunnel.getTunnelSnapshotById(midTunnelSnapshotId);
                    if (midTunnelSnapshot != null) {
                        midTunnelSnapshot.setSnapshotId(midTunnelSnapshotId + 1, midTunnelSnapshotId);
                        setTunnelComputedByModeTraj(getActiveTunnelByStruct(structure), true);
                    } else if (currentTunnel.getTunnelSnapshotById(midTunnelSnapshotId) != null) {
                        currentTunnel.getTunnelSnapshotById(midTunnelSnapshotId).setSnapshotId(midTunnelSnapshotId + 1, midTunnelSnapshotId);
                        setTunnelComputedByModeTraj(getActiveTunnelByStruct(structure), true);
                    }
                } else if (currentTunnel.getTunnelSnapshotCount() > modeTraj.getStructure().getSnapshotCount()) {
                    duplicatingLastTunnelSnapshotForTrajectory(currentTunnel);
                }
            }
        }

        setActiveInitialStructureSnapshotIdFromModeTraj(modeTraj.getStructure());
    }

    private void duplicatingLastTunnelSnapshotForTrajectory(Tunnel currentTunnel) {
        // TODO Tunnels have been computed by caver3, last duplicated snapshot is needed?
        TunnelSnapshot lastTs = currentTunnel.getTunnelSnapshotById(currentTunnel.getTunnelSnapshotCount() - 1);
        TunnelSnapshot newTunSnapTest = new TunnelSnapshot(lastTs.getId() + 1, lastTs.getSnapshotId() + 1);
        newTunSnapTest.setName("testSnaphot_" + String.valueOf(lastTs.getSnapshotId() + 1));
        for (Vector4f sph : lastTs.getSpheres()) {
            newTunSnapTest.addSphere(new Vector4f(sph.x, sph.y, sph.z, sph.w));
        }
        currentTunnel.addTunnelSnapshot(newTunSnapTest);
        resolveTunnelLoadedFrames(currentTunnel);
    }

    private void computeCombineFromChart(ModeTrajectory modeTraj, Consumer<Integer> progress) throws InterruptedException, IOException, IncompleteDataException {
        // Support for cancellation
        if (Thread.interrupted()) {
            throw new InterruptedException();
        }
        if (progress != null) {
            progress.accept(1);
        }

        Structure structure = modeTraj.getStructure();
        if (structure == null) {
            return;
        }

        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);
        if (nmaResult.isPresent() && nmaResult.get().getNMAs().getResidueMassHashMap().isEmpty()) {
            nmaResult.get().getNMAs().loadMassesDataFromFile();
        }
        structureController.lockStructureWrite(structure);
        try {
            // Perform Traj computation
            modeTraj.compTrajectoryUnified(getActiveCombinationByStruct(getSelectedStructure()).getNmaSet());
        } catch (Exception ex) {
            Dialogs.showMessageDialog("<html><body>Mode(s) trajectory computation failed due to one of the following reasons:<br />   - selected mode amplitude is too high<br />   - results were computed by an incompatible older version<br />Please, try again.</body></html>",
                    "NMA Trajectory Computation",
                    NotifyDescriptor.ERROR_MESSAGE);
            LOG_NMA.error("NMA Trajectory Computation error");
            Exceptions.printStackTrace(ex);
            return;
        } finally {
            structureController.unlockStructureWrite(structure);
            // Would be on a second for loop for all the snapshots of the trajectory
            tunnelController.getParams().setEndFrame(structure.getSnapshotCount());
            structureController.updateStructure(structure);
        }

        RenderingRefresher.requestRefresh();
        if (getDataset(NMADataType.COMBINE) != null) {
            getDataset(NMADataType.COMBINE).repaintJFreeChart();
        }
    }

    public boolean computeCombine(ModeTrajectory modeTraj, Consumer<Integer> progress) throws InterruptedException, IOException, IncompleteDataException {
        LOG_NMA.info("computeCombine called for " + modeTraj.getStructure().getName());

        // Support for cancellation
        if (Thread.interrupted()) {
            LOG_NMA.info("Thread interrupted at start of computeCombine");
            throw new InterruptedException();
        }

        if (progress != null) {
            progress.accept(1);
        }

        Structure structure = getSelectedStructure();
        if (structure == null) {
            LOG_NMA.warn("Selected structure is null in computeCombine");
            return true;
        }

        LOG_NMA.info("Getting active combination for " + structure.getName());
        NMACombination activeCombination = getActiveCombinationByStruct(structure);

        if (activeCombination == null) {
            LOG_NMA.warn("No active combination found for " + structure.getName());
            return true;
        }

        boolean isTrajectoryAborted = false;

        try {
            LOG_NMA.info("Loading masses data if needed");
            NMA firstMode = activeCombination.getNmaSet().iterator().next();
            if (firstMode.getNmas().getResidueMassHashMap().isEmpty()) {
                LOG_NMA.info("Loading masses data from file for mode " + firstMode.getName());
                firstMode.getNmas().loadMassesDataFromFile();
            }

            LOG_NMA.info("Clearing phases if needed");
            if (!activeCombination.getPhases().isEmpty()) {
                activeCombination.setPhases(new ArrayList<Float>());
            }

            // Perform Traj computation - this doesn't touch the UI, so it can be done on the worker thread
            LOG_NMA.info("About to call compTrajectoryUnified");
            try {
                isTrajectoryAborted = modeTraj.compTrajectoryUnified(activeCombination.getNmaSet());
                LOG_NMA.info("compTrajectoryUnified returned: " + isTrajectoryAborted);
            } catch (Exception e) {
                LOG_NMA.error("Error in compTrajectoryUnified", e);
                throw new IncompleteDataException(e.getMessage());
            }

            // Move structure update to EDT to avoid concurrent modification
            CompletableFuture<Void> updateFuture = new CompletableFuture<>();

            WindowManager.getDefault().invokeWhenUIReady(() -> {
                try {
                    LOG_NMA.info("Setting params and updating structure on EDT");
                    tunnelController.getParams().setEndFrame(structure.getSnapshotCount());

                    // Do the update directly on the EDT to avoid concurrency issues
                    LOG_NMA.info("Calling updateStructure on EDT");
                    structureController.updateStructure(structure);
                    LOG_NMA.info("updateStructure completed on EDT");

                    LOG_NMA.info("Structure updated, snapshot count: " + structure.getSnapshotCount());
                    updateFuture.complete(null);
                } catch (Exception ex) {
                    LOG_NMA.error("Error during structure update on EDT", ex);
                    updateFuture.completeExceptionally(ex);
                }
            });

            // Wait for the update to complete with timeout
            try {
                LOG_NMA.info("Waiting for structure update to complete");
                updateFuture.get(10, TimeUnit.SECONDS);
                LOG_NMA.info("Structure update completed");
            } catch (TimeoutException e) {
                LOG_NMA.warn("Timed out waiting for structure update, continuing anyway");
            } catch (Exception e) {
                LOG_NMA.error("Error waiting for structure update", e);
            }

            LOG_NMA.info("Requesting rendering refresh");
            RenderingRefresher.requestRefresh();
            LOG_NMA.info("computeCombine completed successfully");
            return isTrajectoryAborted;
        } catch (Exception ex) {
            LOG_NMA.error("Error in computeCombine", ex);
            throw ex;
        } finally {
            LOG_NMA.info("computeCombine finalization");
        }
    }

    /**
     * Cancels any running computations
     */
    public void cancelRunningComputations() {
        LOG_NMA.info("Canceling all running computations");

        // Cancel any running async tasks
        if (trajControler.isAsyncTaskPending()) {
            LOG_NMA.info("Canceling pending trajectory task");
            trajControler.cancelAsyncTask();
        }
    }

    private boolean computeSingle(ModeTrajectory modeTraj, NMA nma, Consumer<Integer> progress) throws InterruptedException, IncompleteDataException, IOException {
        // Support for cancellation
        if (Thread.interrupted()) {
            throw new InterruptedException();
        }
        if (progress != null) {
            progress.accept(1);
        }
        // Would be necessary to check computation parameter file
        // modeTrajectory object construction
        Structure structure = getSelectedStructure();
        if (structure == null) {
            return true;
        }

        boolean isTrajectoryAborted = false;

        if (nma.getNmas().getResidueMassHashMap().isEmpty()) {
            nma.getNmas().loadMassesDataFromFile();
        }
        // Perform Traj computation
        structureController.lockStructureWrite(structure);
        try {
            isTrajectoryAborted = modeTraj.compTrajectoryUnified(new HashSet<>(Arrays.asList(nma)));
        } catch (Exception e) {
            throw new IncompleteDataException(e.getMessage());
        } finally {
            structureController.unlockStructureWrite(structure);
        }

        // Would be on a second for loop for all the snapshots of the trajectory
        tunnelController.getParams().setEndFrame(structure.getSnapshotCount());
        structureController.updateStructure(structure);

        RenderingRefresher.requestRefresh();
        return isTrajectoryAborted;
    }

    public static SortedMap<Integer, File> GetSnapshotSources(Structure structure, List<Integer> snapshotIds) {
        SortedMap<Integer, File> sources = new TreeMap<>();

        for (Integer sid : snapshotIds) {
            String filename = structure.getSourceFileName(sid).replaceFirst("^0+(?!$)", "");

            if (filename.equals("")) {
                filename = structure.toString();
                sources.put(sid, new File(filename));
            } else {
                sources.put(sid, structure.getSources().get(sid));
            }
        }
        return sources;
    }

    public HashMap<Integer, Vector3f> mapSort(HashMap<Integer, Vector3f> map) {
        // sort map by keys and transform to list
        HashMap<Integer, Vector3f> newMapSortedByKey = map.entrySet().stream()
                .sorted(Map.Entry.<Integer, Vector3f>comparingByKey())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
        return newMapSortedByKey;
    }

    private static List<HashMap<NMA, Float>> AssociateInAll(List<HashMap<NMA, Float>> orig, NMA key, Float val) {
        LinkedList<HashMap<NMA, Float>> result = new LinkedList<>();
        for (HashMap<NMA, Float> m : orig) {
            HashMap<NMA, Float> mCopy = new HashMap<>(m);
            mCopy.put(key, val);
            result.add(mCopy);
        }
        return result;
    }

    private static List<HashMap<NMA, Float>> Combinations2(List<HashMap<NMA, Float>> acc, List<Entry<NMA, List<Float>>> pairs) {
        if (!pairs.isEmpty()) {
            Entry<NMA, List<Float>> first = pairs.get(0);
            NMA myKey = first.getKey();
            List<Float> myVals = first.getValue();
            LinkedList<Entry<NMA, List<Float>>> rest = new LinkedList<>(pairs);
            rest.removeFirst();
            LinkedList<HashMap<NMA, Float>> results = new LinkedList<>();
            for (Float myVal : myVals) {
                List<HashMap<NMA, Float>> newBaseMaps = AssociateInAll(acc, myKey, myVal);
                List<HashMap<NMA, Float>> subcombinations = Combinations2(newBaseMaps, rest);
                results.addAll(subcombinations);
            }
            return results;
        }
        return acc;
    }

    private static List<HashMap<NMA, Float>> Combinations(HashMap<NMA, List<Float>> map) {
        LinkedList<HashMap<NMA, Float>> baseMaps = new LinkedList<>();
        baseMaps.add(new HashMap<>());
        LinkedList<Entry<NMA, List<Float>>> pairs = new LinkedList<>(map.entrySet());
        return Combinations2(baseMaps, pairs);
    }

    public Map<Atom, Vector3f> computeCombination(List<NMA> nma1, List<Atom> calphaAtoms, List<Float> floatList, ModeTrajectory modeTraj) throws IOException, IncompleteDataException {
        //Map<Atom, Vector3f> caSnapMap = modeExpl.computeSnapshot(calphaAtoms, nma1, floatList);
        //Map<Atom, Vector3f> allAtomSnapMap = modeExpl.rebuildSCReloaded(caSnapMap, calphaAtoms);
        Optional<NMAResult> nmaRes = getLatestCompletedNMAResultByStructure(getSelectedStructure());
        if (nmaRes.isPresent()) {
            ModeExploration modeExpl = getOrCreateModeExploration(nmaRes.get().getStructure(), false);
            final HashMap<Atom, Vector3f> tunnelSnapMap = modeExpl.localCompSnapshotRebuildSC(calphaAtoms, nma1, floatList);

            return tunnelSnapMap;
        } else {
            return new HashMap<Atom, Vector3f>();
        }
    }

    public LinkedHashMap<NMA, Double> computeSuggestOverlapMode(NMA selectedMode, List<NMA> allModes, List<Float> floatList, ModeTrajectory modeTraj) throws IOException {
        Structure structure = modeTraj.getStructure();
        AtomPositions ap = structure.getAtomPositions();

        List<Atom> calphaAtomList = getStructureCAlphaAtomsByChainString(getTempComputedForChainListByStruct(structure), getStructureAllAtoms(structure));
        HashMap<NMA, Double> modeOverlapMap = new HashMap<>();
        if (selectedMode != null) {
            for (NMA mode : allModes) {
                double temp_ol = 0;
                for (Atom at : calphaAtomList) {
                    Vector3f displacedMode = new Vector3f(mode.getVibrationalAtomMap().get(at));
                    Vector3f displacedSelected = new Vector3f(selectedMode.getVibrationalAtomMap().get(at));
                    displacedSelected.normalize();
                    temp_ol += displacedSelected.dot(displacedMode);
//                System.out.println(temp_ol);
                }
                modeOverlapMap.put(mode, temp_ol);
            }
        }
        // Sort the allModeOverlap map by absolute values
        LinkedHashMap<NMA, Double> linkedMap = new LinkedHashMap<>();
        modeOverlapMap.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(Comparator.comparingDouble(Math::abs))).forEachOrdered(x -> linkedMap.put(x.getKey(), x.getValue()));

        return linkedMap;
    }

    public LinkedHashMap<NMA, Double> computeSuggestOverlapTunnel(List<NMA> allModes, List<Atom> calphaTunnelAtomList, List<Float> floatList, ModeTrajectory modeTraj, Tunnel tunnel) throws IOException, IncompleteDataException {
        final AtomicInteger sphereCpt = new AtomicInteger(0);
        List<Map<NMA, Double>> nmaAllTunnelOverlapMapList = new ArrayList();
        HashMap<NMA, Double> tunnelOverlapMap = new HashMap<>();
        AtomPositions ap = modeTraj.getStructure().getAtomPositions();
        final List<Vector3f> positions;
        if (getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure()) < ap.getSnapshotCount()) {
            positions = new ArrayList<>(ap.getSnapshot(getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure())));
        } else {
            positions = new ArrayList<>(0);
        }
        for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(modeTraj.getTunnel())).getSpheres()) {
            tunnelOverlapMap.clear();
            for (NMA mode : allModes) {
                List<NMA> modeList = new ArrayList<>();
                modeList.add(mode);
                // Single mode is applied in Local SC Rebuild with amplitude=1f
                HashMap<Atom, Vector3f> allAtomSnapTunnelMap = modeTraj.localCompSnapshotRebuildSC(calphaTunnelAtomList, modeList, floatList);
                sphereCpt.set(0);
                double temp_ol = 0;
                Vector3f sphereCenter = new Vector3f(sphere.x, sphere.y, sphere.z);
                for (Atom at : getSphereAtomMap().get(sphere)) {
                    if (at.getResidue().isAminoAcid()
                            && modeTraj.getChains().contains(at.getChain())) {
                        Vector3f sphereOptimalVec = new Vector3f(at.getPosition(getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure())));
                        sphereOptimalVec.sub(sphereCenter);
                        sphereOptimalVec.normalize();
                        if (at.isAlphaCarbon()) {
                            temp_ol += sphereOptimalVec.dot(mode.getVibrationalAtomMap().get(at));
                        } else {
                            Vector3f displaced = allAtomSnapTunnelMap.get(at);
                            Vector3f original = positions.get(at.getId());
                            temp_ol += sphereOptimalVec.dot(new Vector3f(displaced.x - original.x, displaced.y - original.y, displaced.z - original.z));
                        }
                    }
                }
                tunnelOverlapMap.put(mode, temp_ol);
            }
            nmaAllTunnelOverlapMapList.add(new HashMap<>(tunnelOverlapMap));
            sphereCpt.addAndGet(1);
        }
        // Sort the allModeOverlap map by absolute values
        List<LinkedHashMap<NMA, Double>> mapLinkedList = new ArrayList<>();
        for (Map<NMA, Double> map : nmaAllTunnelOverlapMapList) {
            LinkedHashMap<NMA, Double> sortedNewMap = new LinkedHashMap<>();
            map.entrySet().stream()
                    .sorted(Map.Entry.comparingByValue(Comparator.comparingDouble(Math::abs))).forEachOrdered(x -> sortedNewMap.put(x.getKey(), x.getValue()));
            mapLinkedList.add(sortedNewMap);
        }
        LinkedHashMap<NMA, Double> sortedFinalMap = new LinkedHashMap<>();
        double temp = 0d;
        for (LinkedHashMap<NMA, Double> linkedMap : mapLinkedList) {
            for (Entry<NMA, Double> entry : linkedMap.entrySet()) {
                if (sortedFinalMap.get(entry.getKey()) != null) {
                    temp = sortedFinalMap.get(entry.getKey());
                }
                sortedFinalMap.put(entry.getKey(), temp + entry.getValue());
            }
        }
        Map<NMA, Double> result = sortedFinalMap.entrySet().stream()
                .collect(Collectors.toMap(Entry::getKey, e -> e.getValue() / sphereCpt.get()));
        LinkedHashMap<NMA, Double> sortedResultMap = new LinkedHashMap<>();
        result.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(Comparator.comparingDouble(Math::abs))).forEachOrdered(x -> sortedResultMap.put(x.getKey(), x.getValue()));
        return sortedResultMap;
    }

    @Deprecated
    public void computeSuggestOverlap2(List<NMA> nma1, List<Atom> calphaTunnelAtomList, List<Float> floatList, ModeTrajectory modeTraj,
            Tunnel tunnel) throws IOException, IncompleteDataException {
//        List<Vector3f> caSnap = modeExpl.computeSnapshot(calphaTunnelAtomList, nma1, floatList);
//        Map<Atom, Vector3f> caDispMap = IntStream.range(0, calphaTunnelAtomList.size())
//            .boxed()
//            .collect(Collectors.toMap(i -> calphaTunnelAtomList.get(i), i -> caSnap.get(i)));
        HashMap<Atom, Vector3f> allAtomSnapTunnelMap = modeTraj.localCompSnapshotRebuildSC(calphaTunnelAtomList, nma1, floatList);
        double overlap = 0d;
        HashMap<Atom, Vector3f> sphereOptVecMap = new HashMap<>();
        for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(modeTraj.getTunnel())).getSpheres()) {
            // set sphere Overlap
            for (Atom at : getSphereAtomMap().get(sphere)) {
                if (at.getResidue().isAminoAcid() && !at.getResidue().isSolvent()) {
                    Vector3f sphereOptimalVec = new Vector3f(at.getPosition(getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure())));
                    sphereOptimalVec.sub(new Vector3f(sphere.x, sphere.y, sphere.z));
                    // Here only the true cAlpha mode vector is taken not the corresponding atom motion?
//                    double temp_ol = sphereOptimalVec.dot(modeExpl.getSnapCompDisplMap().get(at.getResidue().getAlphaCarbon()));
                    sphereOptVecMap.put(at, sphereOptimalVec);
//                    overlap += temp_ol * temp_ol;
                }
            }
//            HashMap<Atom, Vector3f> mwModeCombVecMap = _mass_weight_normalize_vector(nma1.get(0), allAtomSnapTunnelMap);
//            HashMap<Atom, Vector3f> mwSphereOptVecMap = _mass_weight_normalize_vector(nma1.get(0), sphereOptVecMap);
            // Be careful, mwModeCombVec has all structureAllAtoms / spereOptVecList only the sphere structureAllAtoms
//            double temp_ol = massWeightedDotProduct(nma1.get(0), mwSphereOptVecMap, mwModeCombVecMap);
//            overlap += temp_ol * temp_ol;
        }
        // Mode suggection based on Overlap threshold?
//        if (overlap >= 50.) {
        List<SimpleEntry<NMA, Float>> entryList = new ArrayList<>();
        for (int j = 0; j < floatList.size(); j++) {
            SimpleEntry<NMA, Float> resultMapEntry = new SimpleEntry(nma1.get(j), floatList.get(j));
            entryList.add(resultMapEntry);
        }
        suggestModeMap.put(entryList, overlap);
//        }
    }

    @Deprecated
    public void computeSuggestOverlap(List<NMA> nma1, List<Atom> calphaAtoms, List<Float> floatList, ModeTrajectory modeTraj,
            HashMap<Atom, Vector3f> posInitTunnel, Tunnel tunnel) throws IOException, IncompleteDataException {
        HashMap<Atom, Vector3f> testSnapMap = new HashMap<>();
        Map<Atom, Vector3f> caSnapMap = modeTraj.computeSnapshot(calphaAtoms, nma1, floatList);
        Map<Atom, Vector3f> allAtomSnapMap = modeTraj.testRebuildSC(caSnapMap, calphaAtoms);

        for (Atom atom : modeTraj.getStructure().getAtoms()) {
            if (atom.getResidue().isAminoAcid() && !atom.getResidue().isSolvent()) {
                testSnapMap.put(atom, allAtomSnapMap.get(atom.getId()));
                // Mass weight normalize the combined mode
//                unitCompDispMap.put(atom, modeExpl.getUnitCompDisplMap().get(atom));
//                unitCompDispMap.put(atom, modeExpl.getSnapCompDisplMap().get(atom));
            }
        }
        // Create the reconstructed spheres (to get Sphere Atom map)
        //compSphereVec(tunnel, posInitTunnel, testSnapMap);
        double overlap = 0d;
        HashMap<Atom, Vector3f> sphereOptVecMap = new HashMap<>();
        for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(modeTraj.getTunnel())).getSpheres()) {
            // set sphere Overlap
            for (Atom at : getSphereAtomMap().get(sphere)) {
                if (at.getResidue().isAminoAcid() && !at.getResidue().isSolvent()) {
                    Vector3f sphereOptimalVec = new Vector3f(at.getPosition(getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure())));
                    sphereOptimalVec.sub(new Vector3f(sphere.x, sphere.y, sphere.z));
                    // Here only the true cAlpha mode vector is taken not the corresponding atom motion?
//                    double temp_ol = sphereOptimalVec.dot(modeExpl.getSnapCompDisplMap().get(at.getResidue().getAlphaCarbon()));
                    sphereOptVecMap.put(at, sphereOptimalVec);
//                    overlap += temp_ol * temp_ol;
                }
            }
//            HashMap<Atom, Vector3f> mwModeCombVecMap = _mass_weight_normalize_vector(nma1.get(0), unitCompDispMap);
            // Be careful, mwModeCombVec has all structureAllAtoms / spereOptVecList only the sphere structureAllAtoms
//            double temp_ol = massWeightedDotProduct(nma1.get(0), sphereOptVecMap, mwModeCombVecMap);
//            overlap += temp_ol * temp_ol;
        }
        // Mode suggection based on Overlap threshold?
        if (overlap >= 50.) {
            List<SimpleEntry<NMA, Float>> entryList = new ArrayList<>();
            for (int j = 0; j < floatList.size(); j++) {
                SimpleEntry<NMA, Float> resultMapEntry = new SimpleEntry(nma1.get(j), floatList.get(j));
                entryList.add(resultMapEntry);
            }
            suggestModeMap.put(entryList, overlap);
        }
    }

    @Deprecated
    public void iterate_combinations_2(List<NMA> nma1, NMA[] elems, List<Atom> calphaAtoms, Float[] coeffList, ModeTrajectory modeTraj,
            Tunnel tunnel) throws IOException, IncompleteDataException {
        int n = elems.length;
        for (int num = 0; num < (1 << n); num++) {
            List<NMA> combination = new ArrayList<>();
            for (int ndx = 0; ndx < n; ndx++) {
                // (is the bit "on" in this number?)
                if ((num & (1 << ndx)) != 0) {
                    // then it's included in the list
                    combination.add(elems[ndx]);
                }
            }
            if (!combination.isEmpty()) {
                NMA nmaSel = nma1.get(0);
                List<NMA> combList = new ArrayList<>();
                combList.addAll(combination);
                combList.add(nmaSel);
                List<Boolean[]> bitList = new ArrayList<>();
                // Combination of combination
                for (int i = 0; i <= (Math.pow(2, combList.size()) - 1); i++) {
                    int mask = (int) Math.pow(2, combList.size() - 1);
                    List<Float> combinationFloat = new ArrayList<>();
                    Boolean[] combBit = new Boolean[(int) Math.pow(2, combList.size())];
                    Boolean[] compCombBit = new Boolean[(int) Math.pow(2, combList.size())];
                    int bitCpt = 0;
                    while (mask > 0) {
                        if ((mask & i) == 0) {
                            combinationFloat.add(coeffList[0]);
                            combBit[bitCpt] = false;
                        } else {
                            combinationFloat.add(coeffList[1]);
                            combBit[bitCpt] = true;
                        }
                        bitCpt++;
                        mask = mask >> 1;
                    }
                    for (int j = 0; j < combBit.length; j++) {
                        if (combBit[j] != null) {
                            compCombBit[j] = !combBit[j];
                        }
                    }
                    // Opposite coeff combination yields same Sqaured Overlap
                    if (!bitList.parallelStream().anyMatch(a -> Arrays.equals(a, compCombBit))) {
                        computeSuggestOverlap2(combList, calphaAtoms, combinationFloat, modeTraj, tunnel);
                        bitList.add(combBit);
                    }
                }
            }
        }
    }

    public void iterate_combinations(List<NMA> nma1, NMA[] elems, List<Atom> calphaAtoms, Float[] coeffList, ModeTrajectory modeTraj,
            Tunnel tunnel) throws IOException, IncompleteDataException {
        int n = elems.length;
//        for (int num = 0; num < (1 << n); num++) {
        BigInteger b1 = new BigInteger("2");
        Set<BigInteger> biSet = new HashSet<>();
        // Duets
        for (int i = 0; i < n; i++) {
            biSet.add(b1.pow(i));
        }
        // Triplets
        for (int j = 0; j < n; j++) {
            for (int k = 0; k < n; k++) {
                if (j != k) {
                    biSet.add(b1.pow(j).add(b1.pow(k)));
                }
            }
        }
        // Quartets
        for (int l = 0; l < n; l++) {
            for (int m = 0; m < n; m++) {
                for (int o = 0; o < n; o++) {
                    if (l != m && m != o && l != o) {
                        biSet.add(b1.pow(l).add(b1.pow(m)).add(b1.pow(o)));
                    }
                }
            }
        }
//        IntStream.range(0, n).map(i -> BigInteger.valueOf(2).pow(i)).parallel().forEach(num -> {
//        biSet.stream().parallel().forEach(num -> {
        for (BigInteger num : biSet) {
            List<NMA> combination = new ArrayList<>();
            for (int ndx = 0; ndx < n; ndx++) {
                // (is the bit "on" in this number?)
                if ((num.and(new BigInteger("1").shiftLeft(ndx))).compareTo(BigInteger.ZERO) != 0) {
                    // then it's included in the list
                    combination.add(elems[ndx]);
                }
            }
            if (!combination.isEmpty()) {
                NMA nmaSel = nma1.get(0);
                List<NMA> combList = new ArrayList<>();
                combList.addAll(combination);
                combList.add(nmaSel);
                List<Boolean[]> bitList = new ArrayList<>();
                // Combination of combination
                for (int i = 0; i <= (Math.pow(2, combList.size()) - 1); i++) {
                    int mask = (int) Math.pow(2, combList.size() - 1);
                    List<Float> combinationFloat = new ArrayList<>();
                    Boolean[] combBit = new Boolean[(int) Math.pow(2, combList.size())];
                    Boolean[] compCombBit = new Boolean[(int) Math.pow(2, combList.size())];
                    int bitCpt = 0;
                    while (mask > 0) {
                        if ((mask & i) == 0) {
                            combinationFloat.add(coeffList[0]);
                            combBit[bitCpt] = false;
                        } else {
                            combinationFloat.add(coeffList[1]);
                            combBit[bitCpt] = true;
                        }
                        bitCpt++;
                        mask = mask >> 1;
                    }
                    for (int j = 0; j < combBit.length; j++) {
                        if (combBit[j] != null) {
                            compCombBit[j] = !combBit[j];
                        }
                    }
                    // Opposite coeff combination yields same Sqaured Overlap
                    if (!bitList.parallelStream().anyMatch(a -> Arrays.equals(a, compCombBit))) {
                        try {
                            computeSuggestOverlap2(combList, calphaAtoms, combinationFloat, modeTraj, tunnel);
                        } catch (IOException ex) {
                            Exceptions.printStackTrace(ex);
                        }
                        bitList.add(combBit);
                    }
                }
            }
//        });
        }
        assert (suggestModeMap.size() == n * 2) : String.format("suggestModeMap %d size is wrong", suggestModeMap.size());
    }

    public HashMap<Atom, Vector3f> tunnelInitialSelection(int referenceSnapshotCount, Tunnel tunnel) {

        if (tunnel != null && tunnel.getTunnelSnapshots().stream().anyMatch(s -> s.getSnapshotId() == referenceSnapshotCount)) {
            if (posInitTunnelMapByTunnel.get(tunnel) == null) {
                selectionController.removeEmptySelections();
                GlobalSelection ge = new GlobalSelection(selectionController.generateSelectionId(), "residues of " + tunnel.getName());
                // find residues
                LiningResidues liningResidues = new LiningResidues();

                // it is possible that the given tunnel does not have enough snapshots than the referenceSnapshotCount              
                Set<Residue> residues = liningResidues.getResidues(tunnel.getStructure(), tunnel, referenceSnapshotCount);
                for (Residue element : residues) {
                    ge.select(element);
                }
                List<Residue> remain = new ArrayList<>(residues);
                // Get corresponding initialStructurePositions
                HashMap<Atom, Vector3f> tempTunnelAtomMap = new HashMap<>();
                for (Residue res : remain) {
                    if (res.isAminoAcid() && !res.isSolvent()) {
                        for (Atom at : res.getAtoms()) {
                            // Be careful! getPosition() gets the current played Snapshot atom initialStructurePositions                      
                            tempTunnelAtomMap.put(at, at.getPosition(referenceSnapshotCount));
                        }
                    }
                }
                posInitTunnelMapByTunnel.put(tunnel, tempTunnelAtomMap);
            }
            return posInitTunnelMapByTunnel.get(tunnel);
        } else {
            return new HashMap<>();
        }
    }

    public List<Atom> tunnelCalphaSelection(int referenceSnapshotCount, Tunnel tunnel) {
        List<Atom> atomInitTunnelList = new ArrayList<>();
        if (tunnel != null) {
            selectionController.removeEmptySelections();
            GlobalSelection ge = new GlobalSelection(selectionController.generateSelectionId(), "residues of " + tunnel.getName());
            // find residues
            LiningResidues liningResidues = new LiningResidues();
            //Set<Atom> structureAllAtoms = liningResidues.getAtoms(structure, tunnel, 0);
            Set<Residue> residues = liningResidues.getResidues(tunnel.getStructure(), tunnel, 0);
            for (Residue element : residues) {
                ge.select(element);
            }
            List<Residue> remain = new ArrayList<>(residues);
            // Get corresponding initialStructurePositions
            for (Residue res : remain) {
                if (res.getAlphaCarbon() != null) {
                    Atom calpha = res.getAlphaCarbon();
                    atomInitTunnelList.add(calpha);
                }
            }
        }
        return atomInitTunnelList;
    }

    static void PermutingArray(List<Float> arrayList, int element) {
        for (int i = element; i < arrayList.size(); i++) {
            Collections.swap(arrayList, i, element);
            PermutingArray(arrayList, element + 1);
            Collections.swap(arrayList, element, i);
        }
        if (element == arrayList.size() - 1) {
//            coeffPermutations.add(new ArrayList<>(arrayList));
        }
    }

    public LinkedHashMap<NMA, Double> getReturnSortedMapSingleModeMapByStruct(Structure struct) {
        if (returnSortedMapSingleModeByStruct.get(struct) != null) {
            return returnSortedMapSingleModeByStruct.get(struct);
        }
        return null;
    }

    public Promise<Void> suggestEnhanceChartTunnel(@NonNull NMAResult nmaRes, List<Chain> chains, Tunnel tunnel) throws IllegalArgumentException {
        // Getting Latest ModeExploration by structure
        Optional<ModeExploration> modeTraj = getLatestModeExploration(nmaRes.getStructure(), false);
        ListenableRunnable runnable;
        runnable = new ListenableRunnable(1) {
            @Override
            public void run() throws InterruptedException, IncompleteDataException, IOException {
                Structure structure = getSelectedStructure();
                if (structure == null) {
                    return;
                }

                // Check mass weighting
                NMAs nma_s = nmaRes.getNMAs();

                if (nma_s.getResidueMassHashMap().isEmpty()) {
                    nma_s.loadMassesDataFromFile();
                }
                float amplitude = 5f;
                List<Float> coeffArrayInit = new ArrayList<>();
                coeffArrayInit.add(amplitude);

                List<NMA> extractModeList = nmaRes.getNMAs().getNMAList().stream().skip(6).limit(94).filter(m -> !m.equals(getActiveModeByStruct(structure)))
                        .collect(Collectors.toList());
                // TODO: Be careful gere, modeExpl has a structure which can be different from getSelectedStructure!
                if (modeTraj != null & modeTraj.isPresent()) {
                    returnSortedMapSingleModeByStruct.put(structure,
                            computeSuggestOverlapMode(getActiveModeByStruct(structure),
                                    extractModeList, coeffArrayInit, modeTraj.get()));
                }

                // Process return sorted map
                // Random Color qualitative for combination
                List<Color> colorList = new ArrayList<>();
                colorList.add(new Color(0xff7f00));
                colorList.add(new Color(0xfdbf6f));
                colorList.add(new Color(0xcab2d6));
                colorList.add(new Color(0x6a3d9a));
                colorList.add(new Color(0xffff99));
                colorList.add(new Color(0xb15928));
                colorList.add(new Color(0x1f78b4));
                colorList.add(new Color(0x33a02c));
                colorList.add(new Color(0xfb9a99));
                colorList.add(new Color(0xe31a1c));

                NMACombination nmaComb = new NMACombination(
                        generateNMACombinationId(),
                        structure,
                        new LinkedHashSet<>(),
                        new Color(0, 0, 0));
                double value = 0;
                LinkedHashMap<NMA, Double> tempSortedMapSingleMode = getReturnSortedMapSingleModeMapByStruct(structure);
                for (int i = 1; i < 3; i++) {
                    Entry<NMA, Double> suggestEntry = (Entry<NMA, Double>) tempSortedMapSingleMode.entrySet().toArray()[getReturnSortedMapSingleModeMapByStruct(structure).size() - i];
                    nmaComb.addToNmaSet(Collections.singleton(suggestEntry.getKey()));
                    if (Math.signum(suggestEntry.getValue()) == 1) {
                        nmaComb.getPhases().add(1f);
                    } else if (Math.signum(suggestEntry.getValue()) == -1) {
                        nmaComb.getPhases().add(-1f);
                    }
                    value += suggestEntry.getValue();
                    nmaComb.setColor(colorList.get(i - 1));
                }
                HashMap<NMACombination, Double> tempNmaCombinationMap = new HashMap<>();
                tempNmaCombinationMap.put(nmaComb, value);
                NMACombination nmaComb2 = new NMACombination(
                        generateNMACombinationId(),
                        structure,
                        new LinkedHashSet<>(),
                        new Color(0, 0, 0));
                double value2 = 0;
                for (int i = 1; i < 4; i++) {
                    Entry<NMA, Double> suggestEntry = (Entry<NMA, Double>) getReturnSortedMapSingleModeMapByStruct(structure).entrySet().toArray()[getReturnSortedMapSingleModeMapByStruct(structure).size() - i];
                    nmaComb2.addToNmaSet(Collections.singleton(suggestEntry.getKey()));
                    if (Math.signum(suggestEntry.getValue()) == 1) {
                        nmaComb2.getPhases().add(1f);
                    } else if (Math.signum(suggestEntry.getValue()) == -1) {
                        nmaComb2.getPhases().add(-1f);
                    }
                    value2 += suggestEntry.getValue();
                    nmaComb2.setColor(colorList.get((i + 2) - 1));
                }
                tempNmaCombinationMap.put(nmaComb2, value2);
                NMACombination nmaComb3 = new NMACombination(
                        generateNMACombinationId(),
                        structure,
                        new LinkedHashSet<>(),
                        new Color(0, 0, 0));
                double value3 = 0;
                for (int i = 1; i < 5; i++) {
                    Entry<NMA, Double> suggestEntry = (Entry<NMA, Double>) getReturnSortedMapSingleModeMapByStruct(structure).entrySet().toArray()[getReturnSortedMapSingleModeMapByStruct(structure).size() - i];
                    nmaComb3.addToNmaSet(Collections.singleton(suggestEntry.getKey()));
                    if (Math.signum(suggestEntry.getValue()) == 1) {
                        nmaComb3.getPhases().add(1f);
                    } else if (Math.signum(suggestEntry.getValue()) == -1) {
                        nmaComb3.getPhases().add(-1f);
                    }
                    value3 += suggestEntry.getValue();
                    nmaComb3.setColor(colorList.get((i + 5) - 1));
                }
                tempNmaCombinationMap.put(nmaComb3, value3);
                nmaCombinationMapByStruct.put(structure, tempNmaCombinationMap);
                NMAController.this.getDataset(NMADataType.NMA).repaintJFreeChart();
            }
        };
        // TODO replace with runAsyncTask or change result type
        return computeAsyncTask(
                "Suggesting Normal Mode enhancement.", runnable)
                .thenApply(r -> null);
    }

    public LinkedHashMap<NMA, Double> getReturnSortedMapByStruct(Structure struct) {
        if (returnSortedMapByStruct.get(struct) != null) {
            return returnSortedMapByStruct.get(struct);
        }
        return null;
    }

    public Promise<Void> suggestCompositionChartTunnel(@NonNull NMAResult nmaRes, Tunnel tunnel) throws IllegalArgumentException {
        // Getting Latest ModeExploration by structure
        Optional<ModeExploration> modeTrajOpt = getLatestModeExploration(nmaRes.getStructure(), false);
        ListenableRunnable runnable;
        runnable = new ListenableRunnable(1) {
            @Override
            public void run() throws InterruptedException, IncompleteDataException, IOException {
                Structure selectedStructure = getSelectedStructure();
                if (selectedStructure == null) {
                    return;
                }

                // Check mass weighting
                NMAs nma_s = nmaRes.getNMAs();

                if (nma_s.getResidueMassHashMap().isEmpty()) {
                    nma_s.loadMassesDataFromFile();
                }

                // Tunnel selection
                if (tunnel != null) {
                    modeTrajOpt.ifPresent(modeTraj -> {
                        try {
                            float amplitude = modeTraj.getAmplitude();
                            List<Float> coeffArrayInit = new ArrayList<>();
                            coeffArrayInit.add(amplitude);
                            HashMap<Atom, Vector3f> tunnelAllAtomMap = tunnelInitialSelection(getActiveInitialTunnelSnapshotIdByTunnel(modeTraj.getTunnel()), tunnel);

                            List<Atom> calphaInitTunnelList = getStructureCAlphaAtomsByChainString(
                                    getTempComputedForChainListByStruct(selectedStructure), new ArrayList<>(tunnelAllAtomMap.keySet()));

                            List<Atom> tunnelAllAtomList = new ArrayList<>(tunnelAllAtomMap.keySet());
                            sphereAtomMap = new HashMap<>();
                            HashMap<Vector4f, HashSet<Residue>> sphereResidueMapByStructTemp = new HashMap<>();
                            // Old Sphere atom detection
                            for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(modeTraj.getTunnel())).getSpheres()) {
                                Vector3f realCenter = new Vector3f(sphere.getX(), sphere.getY(), sphere.getZ());
                                ArrayList<Atom> atomList = new ArrayList<>();
                                HashSet<Residue> resSet = new HashSet<>();
                                for (Atom atom : tunnelAllAtomList) {
                                    double dist = Math.abs(VecmathUtils.distance(realCenter, atom.getPosition(getActiveInitialTunnelSnapshotIdByTunnel(modeTraj.getTunnel()))));
                                    double epsilon = 0.;
                                    if (dist >= sphere.getW()) {
                                        epsilon = 3;
                                    } else {
                                        epsilon = 1e-30 * dist;
                                    }
                                    if (Math.abs(dist - sphere.getW()) <= epsilon) {
                                        atomList.add(atom);
                                        resSet.add(atom.getResidue());
                                    }
                                }
                                sphereAtomMap.put(sphere, atomList);
                                sphereResidueMapByStructTemp.put(sphere, resSet);
                                sphereResidueMapByStruct.put(selectedStructure, sphereResidueMapByStructTemp);
                            }
                            List<NMA> extractModeList = nmaRes.getNMAs().getNMAList().stream().skip(6).limit(94).collect(Collectors.toList());
                            returnSortedMapByStruct.put(selectedStructure, computeSuggestOverlapTunnel(extractModeList, calphaInitTunnelList, coeffArrayInit, modeTraj, tunnel));

                            // Process return sorted map
                            // Random Color qualitative for combination
                            /*List<Color> colorList = new ArrayList<>();
                    colorList.add(new Color(0x1f78b4));
                    colorList.add(new Color(0x33a02c));
                    colorList.add(new Color(0xfb9a99));
                    colorList.add(new Color(0xe31a1c));
                    colorList.add(new Color(0xfdbf6f));
                    colorList.add(new Color(0xff7f00));
                    colorList.add(new Color(0xcab2d6));
                    colorList.add(new Color(0x6a3d9a));
                    colorList.add(new Color(0xffff99));
                    colorList.add(new Color(0xb15928));

                    //getNmaCombinationMapByStruct(selectedStructure).clear();
                    NMACombination nmaComb = new NMACombination(new LinkedHashSet<>(), new Color(0, 0, 0));
                    double value = 0;
                    for (int i = 1; i < 3; i++) {
                        Entry<NMA, Double> suggestEntry = (Entry<NMA, Double>) getReturnSortedMapByStruct(selectedStructure).entrySet().toArray()[getReturnSortedMapByStruct(selectedStructure).size() - i];
                        nmaComb.getNmaSet().add(suggestEntry.getKey());
                        if (Math.signum(suggestEntry.getValue()) == 1) {
                            nmaComb.getPhases().add(1f);
                        } else if (Math.signum(suggestEntry.getValue()) == -1) {
                            nmaComb.getPhases().add(-1f);
                        }
                        value += suggestEntry.getValue();
                        nmaComb.setColor(colorList.get(i - 1));
                    }
                    HashMap<NMACombination, Double> tempNmaCombinationMap = new HashMap<>();
                    tempNmaCombinationMap.put(nmaComb, value);
                    NMACombination nmaComb2 = new NMACombination(new LinkedHashSet<>(), new Color(0, 0, 0));
                    double value2 = 0;
                    for (int i = 1; i < 4; i++) {
                        Entry<NMA, Double> suggestEntry = (Entry<NMA, Double>) getReturnSortedMapByStruct(selectedStructure).entrySet().toArray()[getReturnSortedMapByStruct(selectedStructure).size() - i];
                        nmaComb2.getNmaSet().add(suggestEntry.getKey());
                        if (Math.signum(suggestEntry.getValue()) == 1) {
                            nmaComb2.getPhases().add(1f);
                        } else if (Math.signum(suggestEntry.getValue()) == -1) {
                            nmaComb2.getPhases().add(-1f);
                        }
                        value2 += suggestEntry.getValue();
                        nmaComb2.setColor(colorList.get((i + 2) - 1));
                    }
                    tempNmaCombinationMap.put(nmaComb2, value2);
                    NMACombination nmaComb3 = new NMACombination(new LinkedHashSet<>(), new Color(0, 0, 0));
                    double value3 = 0;
                    for (int i = 1; i < 5; i++) {
                        Entry<NMA, Double> suggestEntry = (Entry<NMA, Double>) getReturnSortedMapByStruct(selectedStructure).entrySet().toArray()[getReturnSortedMapByStruct(selectedStructure).size() - i];
                        nmaComb3.getNmaSet().add(suggestEntry.getKey());
                        if (Math.signum(suggestEntry.getValue()) == 1) {
                            nmaComb3.getPhases().add(1f);
                        } else if (Math.signum(suggestEntry.getValue()) == -1) {
                            nmaComb3.getPhases().add(-1f);
                        }
                        value3 += suggestEntry.getValue();
                        nmaComb3.setColor(colorList.get((i + 5) - 1));
                    }
                    tempNmaCombinationMap.put(nmaComb3, value3);
                    nmaCombinationMapByStruct.put(selectedStructure, tempNmaCombinationMap);*/
                            NMAController.this.getDataset(NMADataType.NMA).repaintJFreeChart();
                        } catch (Exception e) {
                            LOG_NMA.error("Error in suggestCompositionChartTunnel", e);
                        }
                    });
                }
            }
        };
        // TODO replace with runAsyncTask or change result type
        return computeAsyncTask(
                "Suggesting Normal Mode combination.", runnable)
                .thenApply(r -> null);
    }

    public Promise<Void> computeCompositionChart_Auto(Structure struct) throws IllegalArgumentException {
        // Getting Latest ModeExploration by structure
        Optional<ModeExploration> modeTrajOpt = getLatestModeExploration(struct, false);

        ListenableRunnable runnable;
        runnable = new ListenableRunnable(1) {
            @Override
            public void run() throws InterruptedException, IncompleteDataException, IOException {
                NMACombinationDataset mergedCombineSphereDataset = new NMACombinationDataset();
                modeTrajOpt.ifPresent(modeTraj -> {
                    try {
                        Structure struct = modeTraj.getStructure();

                        // Check mass weighting
                        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(struct);
                        if (nmaResult.isPresent()) {
                            NMAs nma_s = nmaResult.get().getNMAs();
                            if (nma_s.getResidueMassHashMap().isEmpty()) {
                                nma_s.loadMassesDataFromFile();
                            }
                        }
                        // Get 2 lists: allAtoms and calphaAtoms
                        List<Atom> calphaAtoms = getStructureCAlphaAtomsByChain(struct, modeTraj.getChains(), getStructureAllAtoms(struct));

                        // Compute mode displacements of Calphas for the mode combination
                        float amplitude = (float) modeTraj.getAmplitude();
                        Float[] coeffArrayInit = new Float[]{amplitude, -amplitude};
                        AtomPositions ap = struct.getAtomPositions();
                        final List<Vector3f> positions;
                        if (getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure()) < ap.getSnapshotCount()) {
                            positions = new ArrayList<>(ap.getSnapshot(getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure())));
                        } else {
                            positions = new ArrayList<>(0);
                        }
                        // Tunnel selection
                        if (getActiveTunnelByStruct(struct) != null) {
                            HashMap<Atom, Vector3f> posInitTunnel = tunnelInitialSelection(getActiveInitialTunnelSnapshotIdByTunnel(modeTraj.getTunnel()), getActiveTunnelByStruct(struct));
                            // compute the mode linear combination
                            HashMap<NMA, List<Float>> input = new HashMap<>();
                            for (NMA nm : getActiveCombinationByStruct(struct).getNmaSet()) {
                                input.put(nm, Arrays.asList(coeffArrayInit));
                            }
                            List<HashMap<NMA, Float>> out = Combinations(input);
                            TunnelChartResult tunnelChartResult = getTunnelChartResult(modeTraj);

                            if (!combinationPrecomputedDatasets.containsKey(tunnelChartResult)) {
                                List<NMADataItem> dataItems = new ArrayList<>();
                                List<NMACombination> nmaCombinationList = new ArrayList<>();
                                for (HashMap<NMA, Float> combMap : out) {
                                    //TODO Be careful with Map to List ordering!!
                                    List<NMA> combMapNMAList = new ArrayList<>(combMap.keySet());
                                    List<Float> combMapFloatList = new ArrayList<>(combMap.values());

                                    Map<Atom, Vector3f> testSnapMap = computeCombination(combMapNMAList, calphaAtoms, combMapFloatList, modeTraj);
                                    // Create the reconstructed spheres
                                    ArrayList<Vector4f> sphereVecList = compSphereVec(getActiveTunnelByStruct(struct), posInitTunnel, testSnapMap);
                                    // Create the modeCombination
                                    NMACombination modeComb = new NMACombination(
                                            generateNMACombinationId(),
                                            struct,
                                            new LinkedHashSet<>(getActiveCombinationByStruct(struct).getNmaSet()),
                                            Color.CYAN);
                                    modeComb.setPhases(combMapFloatList);
                                    nmaCombinationList.add(modeComb);
                                    for (Vector4f sphere : getActiveTunnelByStruct(struct).getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(modeTraj.getTunnel())).getSpheres()) {
                                        NMADataItem result = new NMADataItem(0., new HashMap<>(), amplitude, sphere, new HashMap<>(), new HashMap<>());
                                        result.setModeCombination(modeComb);

                                        int sphere_index = getActiveTunnelByStruct(struct).getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(modeTraj.getTunnel())).getSpheres().indexOf(sphere);
                                        SimpleEntry<Vector4f, Double> inSphereRadius = new SimpleEntry(sphere, (double) sphereVecList.get(sphere_index).getW());
                                        SimpleEntry<Vector4f, Double> inSphereRadiusChange = new SimpleEntry(sphere, (double) sphereVecList.get(sphere_index).getW()
                                                - sphere.getW());
                                        result.setSphereR(inSphereRadius);
                                        result.setSphereD(inSphereRadiusChange);
                                        // set sphere Overlap
                                        double overlap = 0d;
                                        double temp_ol = 0;
                                        Vector3f sphereCenter = new Vector3f(sphere.x, sphere.y, sphere.z);
                                        for (Atom at : getSphereAtomMap().get(sphere)) {
                                            if (at.getResidue().isAminoAcid()) {
                                                Vector3f sphereOptimalVec = new Vector3f(at.getPosition(getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure())));
                                                sphereOptimalVec.sub(sphereCenter);
                                                sphereOptimalVec.normalize();
                                                Vector3f displaced = testSnapMap.get(at);
                                                Vector3f original = positions.get(at.getId());
                                                temp_ol = sphereOptimalVec.dot(new Vector3f(displaced.x - original.x, displaced.y - original.y, displaced.z - original.z));
                                                overlap += temp_ol * temp_ol;
                                            }
                                        }
                                        // Normalized by Atom sphere number
                                        overlap = overlap / getSphereAtomMap().get(sphere).size();
                                        SimpleEntry<Vector4f, Double> inSphereOverlap = new SimpleEntry(sphere, overlap);
                                        result.setSphereO(inSphereOverlap);
                                        // set sphere Fluctuations
                                        if (nmaResult.isPresent() && getFluctMapByStruct(struct).isEmpty()) {
                                            compFlucts(nmaResult.get());
                                        }
                                        double fluctSum = 0d;
                                        for (NMA mode : combMapNMAList) {
                                            for (Residue res : getSphereResidueMap(struct).get(sphere)) {
                                                if (res.isAminoAcid()) {
                                                    fluctSum += getFluctMapByStruct(struct).get(mode).get(res);
                                                }
                                            }
                                        }
                                        SimpleEntry<Vector4f, Double> inSphereFluct = new SimpleEntry(sphere, fluctSum);
                                        result.setSphereF(inSphereFluct);
                                        dataItems.add(result);
                                    }
                                }
                                NMACombinationDataset sphereDataset = new NMACombinationDataset();

                                sphereDataset.addDataItems(dataItems);

                                combinationPrecomputedDatasets.put(tunnelChartResult, sphereDataset);
                                setNMACombinationListByStruct(struct, nmaCombinationList);
                            } else {
                                // dataset is already computed
                                progress(struct.getKeyframeCount());
                            }
                            mergedCombineSphereDataset.addDataItems(combinationPrecomputedDatasets.get(tunnelChartResult).getDataItems());
                            setDataset(NMADataType.COMBINE, mergedCombineSphereDataset);
                        }
                    } catch (Exception e) {
                        LOG_NMA.error("Error in suggestCompositionChartTunnel", e);
                    }
                });
            }
        };
        // TODO replace with runAsyncTask or change result type
        return computeAsyncTask(
                "Computing Normal Mode combination.", runnable)
                .thenApply(r -> null);
    }

    public Promise<Void> selectActiveTunnelLiningResidues(Tunnel tunnel) throws IllegalArgumentException {
        Structure struct = tunnel.getStructure();
        // Get the ModeExploration from the TopComponent settings
        ModeExploration modeExpl = getOrCreateModeExploration(struct, false);
        ListenableRunnable runnable;

        runnable = new ListenableRunnable(1) {
            @Override
            public void run() throws InterruptedException, IncompleteDataException, IOException {
                selectionController.removeEmptySelections();
                GlobalSelection ge = new GlobalSelection(selectionController.generateSelectionId(), "residues of " + tunnel.getName());
                // find residues
                LiningResidues liningResidues = new LiningResidues();

                //modeExplOpt.ifPresent(modeExpl -> {
                try {
                    Set<Residue> residues;
                    try {
                        residues = liningResidues.getResidues(tunnel.getStructure(), tunnel, getActiveInitialTunnelSnapshotIdByTunnel(modeExpl.getTunnel()));
                    } catch (NullPointerException npe) {
                        callLiningResiduesError(struct);
                        return;
                    }

                    Set<Chain> residuesChainsId = residues.stream().map(Residue::getChain).collect(Collectors.toSet());
                    if (residues.isEmpty() || Collections.disjoint(residuesChainsId, modeExpl.getChains())) {
                        callLiningResiduesError(struct);
                        return;
                    }

                    residues.forEach(ge::select);
                    List<Residue> remain = new ArrayList<>(residues);
                    selectionController.addSelection("residues of " + tunnel.getName(), ge);
                    if (!precomputedTunnelLiningResidues.containsKey(tunnel)) {

                        precomputedTunnelLiningResidues.put(tunnel, remain);
                    } else {
                        // dataset is already computed
                        progress(struct.getKeyframeCount());
                    }
                } catch (Exception e) {
                    LOG_NMA.error("Error in selectActiveTunnelLiningResidues", e);
                }
                //});

                //if (!modeExplOpt.isPresent()) {
                //    LOG_NMA.warn("No ModeExploration found for structure: " + struct.getName());
                //}
            }
        };

        // TODO replace with runAsyncTask or change result type
        return computeAsyncTask(
                "Selecting tunnel residues.", runnable)
                .thenApply(r -> null);
    }

    /**
     * Here, nmaList has only one mode selected for suggestion
     *
     * @param nmaRes
     * @param chains
     * @param nmaList
     * @param tunnel
     *
     * @return
     *
     * @throws IllegalArgumentException
     */
    public Promise<Object> computeCompositionChart_2(@NonNull NMAResult nmaRes, Tunnel tunnel) throws IllegalArgumentException {
        //return getOptionalTopCompModeExploration(nmaRes.getStructure(), true)
        //        .map(modeExpl -> computeAsyncTask("Computing Normal Mode combination.", new ListenableRunnable(1) {

        // Get the ModeExploration from the TopComponent settings
        ModeExploration modeExpl = getOrCreateModeExploration(nmaRes.getStructure(), true);
        ListenableRunnable runnable;
        runnable = new ListenableRunnable(1) {
            @Override
            public void run() throws InterruptedException, IncompleteDataException, IOException {
                NMACombinationDataset mergedCombineSphereDataset = new NMACombinationDataset();
                Structure struct = nmaRes.getStructure();

                // Stop computation for more than 6 modes
                int modeSize = getActiveCombinationByStruct(struct).getNmaSet().size();
                if (modeSize > 6 || modeSize < 2) {
                    LOG_NMA.error("Loading Normal Modes failed");
                    Dialogs.showMessageDialog("<html><body>Too many or too few selected normal modes:<br />   - So far, combinations from 2 to a maximum of 6 normal modes are supported<br />Please, try again.</body></html>",
                            "NMA Computation",
                            NotifyDescriptor.ERROR_MESSAGE);
                    return;
                }

                // Check mass weighting
                NMAs nma_s = nmaRes.getNMAs();
                if (nma_s.getResidueMassHashMap().isEmpty()) {
                    nma_s.loadMassesDataFromFile();
                }

                // Tunnel selection
                selectionController.removeEmptySelections();
                GlobalSelection ge = new GlobalSelection(selectionController.generateSelectionId(), "residues of " + tunnel.getName());

                // find residues
                LiningResidues liningResidues = new LiningResidues();
                Set<Residue> residues;
                try {
                    residues = liningResidues.getResidues(tunnel.getStructure(), tunnel, getActiveInitialTunnelSnapshotIdByTunnel(modeExpl.getTunnel()));
                } catch (NullPointerException npe) {
                    callLiningResiduesError(struct);
                    return;
                }
                Set<Chain> residuesChainsId = residues.stream().map(Residue::getChain).collect(Collectors.toSet());
                if (residues.isEmpty() || Collections.disjoint(residuesChainsId, modeExpl.getChains())) {
                    callLiningResiduesError(struct);
                    return;
                }
                residues.forEach(ge::select);
                List<Residue> remain = new ArrayList<>(residues);

                // Compute mode displacements of Calphas for the mode combination
                float amplitude = (float) modeExpl.getAmplitude();
                Float[] coeffArrayInit = new Float[]{amplitude, -amplitude};
                AtomPositions ap = struct.getAtomPositions();
                final List<Vector3f> positions;
                if (getActiveInitialStructureSnapshotIdByStruct(modeExpl.getStructure()) < ap.getSnapshotCount()) {
                    positions = new ArrayList<>(ap.getSnapshot(getActiveInitialStructureSnapshotIdByStruct(modeExpl.getStructure())));
                } else {
                    positions = new ArrayList<>(0);
                }

                // Get 2 lists: allAtoms and calphaAtoms
                HashMap<Atom, Vector3f> tempTunnelAtomMap = new HashMap<>();
                for (Residue res : remain) {
                    if (res.isAminoAcid()) {
                        List<Atom> allResAtoms = getIsStructAlternateMap().get(struct) != null && getIsStructAlternateMap().get(struct)
                                ? new ArrayList<>(res.getAllAtoms()) : new ArrayList<>(res.getAtoms());
                        for (Atom at : allResAtoms) {
                            if (getAtomIsAlternateLocationMatching(at)) {
                                // Be careful! getPosition() gets the current played Snapshot atom initialStructurePositions                      
                                tempTunnelAtomMap.put(at, at.getPosition(getActiveInitialStructureSnapshotIdByStruct(modeExpl.getStructure())));
                            }
                        }
                    }
                }

                final List<Atom> posInitTunnelCalphasList = getStructureCAlphaAtoms(struct, new ArrayList<>(tempTunnelAtomMap.keySet()));

                HashMap<NMA, List<Float>> input = new HashMap<>();
                for (NMA nm : getActiveCombinationByStruct(struct).getNmaSet()) {
                    input.put(nm, Arrays.asList(coeffArrayInit));
                }
                List<HashMap<NMA, Float>> out = Combinations(input);
                TunnelChartResult tunnelChartResult = getTunnelChartResult(modeExpl);

                // Compute snapshot per combination
                if (!combinationPrecomputedDatasets.containsKey(tunnelChartResult)) {
                    List<NMADataItem> dataItems = new ArrayList<>();
                    List<NMACombination> nmaCombinationList = new ArrayList<>();
                    for (HashMap<NMA, Float> combMap : out) {
                        //TODO Be careful with Map to List ordering!!
                        List<NMA> combMapNMAList = new ArrayList<>(combMap.keySet());
                        List<Float> combMapFloatList = new ArrayList<>(combMap.values());

                        Map<Atom, Vector3f> testSnapMap = computeCombination(combMapNMAList, posInitTunnelCalphasList, combMapFloatList, modeExpl);
                        // Create the reconstructed spheres
                        ArrayList<Vector4f> sphereVecList = compSphereVecLocal(tunnel, tempTunnelAtomMap, testSnapMap, false);
                        // Create the modeCombination
                        NMACombination modeComb = new NMACombination(
                                generateNMACombinationId(),
                                struct,
                                new LinkedHashSet<>(getActiveCombinationByStruct(struct).getNmaSet()),
                                Color.CYAN);
                        modeComb.setPhases(combMapFloatList);
                        nmaCombinationList.add(modeComb);

                        for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(modeExpl.getTunnel())).getSpheres()) {
                            NMADataItem result = createNMADataItem(struct, modeExpl, sphere, sphereVecList, testSnapMap, positions, modeComb, amplitude);
                            dataItems.add(result);
                        }
                    }
                    NMACombinationDataset sphereDataset = new NMACombinationDataset();
                    sphereDataset.addDataItems(dataItems);
                    combinationPrecomputedDatasets.put(tunnelChartResult, sphereDataset);
                    setNMACombinationListByStruct(struct, nmaCombinationList);
                } else {
                    // dataset is already computed
                    progress(nmaRes.getStructure().getKeyframeCount());
                }
                mergedCombineSphereDataset.addDataItems(combinationPrecomputedDatasets.get(tunnelChartResult).getDataItems());
                setDataset(NMADataType.COMBINE, mergedCombineSphereDataset);
            }
            /*}).thenApply(r -> null))
            .orElseGet(() -> {
            LOG_NMA.error("Failed to get ModeExploration for structure: " + nmaRes.getStructure().getName());
            return Promises.success(null);
            });*/
        };
        // TODO replace with runAsyncTask or change result type
        return computeAsyncTask(
                "Computing Normal Mode combination.", runnable)
                .thenApply(r -> null);
    }

    private NMADataItem createNMADataItem(Structure struct, ModeExploration modeExpl, Vector4f sphere, ArrayList<Vector4f> sphereVecList,
            Map<Atom, Vector3f> testSnapMap, List<Vector3f> positions, NMACombination modeComb, float amplitude) {
        NMADataItem result = new NMADataItem(0., new HashMap<>(), amplitude, sphere, new HashMap<>(), new HashMap<>());
        result.setModeCombination(modeComb);
        result.setMode(modeComb.getNmaSet().iterator().next());

        int sphere_index = modeExpl.getTunnel().getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(modeExpl.getTunnel())).getSpheres().indexOf(sphere);
        Vector4f sphereVec = sphereVecList.get(sphere_index);
        result.setSphereR(new SimpleEntry<>(sphere, (double) sphereVec.getW()));
        result.setSphereD(new SimpleEntry<>(sphere, (double) sphereVec.getW() - sphere.getW()));

        // set sphere Overlap
        double overlap = calculateSphereOverlap(sphere, testSnapMap, positions, modeExpl, struct);
        result.setSphereO(new SimpleEntry<>(sphere, overlap));

        // set sphere Fluctuation
        double fluctSum = calculateSphereFluctuation(sphere, modeComb.getNmaSet(), modeExpl, struct);
        result.setSphereF(new SimpleEntry<>(sphere, fluctSum));

        return result;
    }

    private double calculateSphereOverlap(Vector4f sphere, Map<Atom, Vector3f> testSnapMap, List<Vector3f> positions,
            ModeExploration modeExpl, Structure struct) {
        Vector3f sphereCenter = new Vector3f(sphere.x, sphere.y, sphere.z);
        return getSphereAtomMap().get(sphere).stream()
                .filter(at -> at.getResidue().isAminoAcid())
                .mapToDouble(at -> {
                    Vector3f sphereOptimalVec = new Vector3f(at.getPosition(getActiveInitialStructureSnapshotIdByStruct(modeExpl.getStructure())));
                    sphereOptimalVec.sub(sphereCenter);
                    sphereOptimalVec.normalize();
                    Vector3f displaced = testSnapMap.get(at);
                    Vector3f original = positions.get(at.getId());
                    double temp_ol = sphereOptimalVec.dot(new Vector3f(displaced.x - original.x, displaced.y - original.y, displaced.z - original.z));
                    return temp_ol * temp_ol;
                })
                .sum() / getSphereAtomMap().get(sphere).size();
    }

    private double calculateSphereFluctuation(Vector4f sphere, Set<NMA> modes, ModeExploration modeExpl, Structure struct) {
        if (getFluctMapByStruct(struct).isEmpty()) {
            try {
                compFlucts(getLatestCompletedNMAResultByStructure(struct).orElseThrow(() -> new RuntimeException("No NMA result found")));
            } catch (IOException ex) {
                LOG_NMA.error("Error computing fluctuations", ex);
            }
        }
        return modes.stream()
                .flatMap(mode -> getSphereResidueMap(struct).get(sphere).stream()
                .filter(res -> res.isAminoAcid() && modeExpl.getChains().contains(res.getChain()))
                .map(res -> getFluctMapByStruct(struct).get(mode).get(res)))
                .mapToDouble(Double::doubleValue)
                .sum();
    }

    public HashMap<Structure, HashMap<Atom, Vector3f>> getInitialPositionMapByStruct(Structure struct, int referenceSnapshotCount) {
        if (posInitMapByStruct.get(struct) == null) {
            HashMap<Atom, Vector3f> newInitialPositions = new HashMap<>();
            List<Atom> allAtoms = null;
            if (getIsStructAlternateMap().get(struct) != null && getIsStructAlternateMap().get(struct)) {
                allAtoms = new ArrayList<>(struct.getAllAtoms());
            } else {
                allAtoms = new ArrayList<>(struct.getAtoms());
            }
            // 09082020 Note: No chain filtering here as tunnel might spread over multiple chains 
            allAtoms.stream().filter(a -> a.getResidue().isAminoAcid()
                    && !a.getResidue().isSolvent()
                    && getAtomIsAlternateLocationMatching(a)).forEach((ato) -> {
                newInitialPositions.put(ato, ato.getPosition(referenceSnapshotCount));
            });
            posInitMapByStruct.put(struct, newInitialPositions);
        }
        return posInitMapByStruct;
    }

    public Optional<TunnelChartResult> getTunnelChartResultFromTunnelPrecomputedMap(Tunnel tunnel) {
        if (tunnelPrecomputedDatasets != null && tunnel != null) {
            LOG_NMA.debug("Searching for TunnelChartResult for tunnel: " + tunnel.getId());
            return tunnelPrecomputedDatasets.keySet().stream()
                    .filter(x -> {
                        if (x == null) {
                            LOG_NMA.debug("Skipping null TunnelChartResult");
                            return false;
                        }
                        List<String> tempComputedChains = getTempComputedForChainListByStruct(tunnel.getStructure());
                        if (tempComputedChains == null) {
                            LOG_NMA.debug("No computed chains found for structure: " + tunnel.getStructure().getName());
                            return false;
                        }
                        return x.getTunnel().equals(tunnel)
                                && x.getChainIds().containsAll(tempComputedChains)
                                && x.getStructure().equals(tunnel.getStructure())
                                && x.getAmplitude() == getAmplitude2SliderValue();
                    })
                    .findFirst();
        }
        LOG_NMA.debug("No TunnelChartResult found for tunnel: " + (tunnel != null ? tunnel.getId() : "null"));
        return Optional.empty();
    }

    public TunnelChartResult getTunnelChartResultFromModeExplorationAttributes(ModeExploration modeTrajExploration) {
        Objects.requireNonNull(modeTrajExploration, "ModeExploration cannot be null");
        LOG_NMA.debug(String.format("Getting TunnelChartResult for ModeExploration: id=%d, isCombined=%b, structure=%s",
                modeTrajExploration.getInternalId(), modeTrajExploration.isIsCombined(), modeTrajExploration.getStructure().getName()));

        TunnelChartResult newResult = new TunnelChartResult(modeTrajExploration);
        Map<TunnelChartResult, ?> relevantMap = modeTrajExploration.isIsCombined()
                ? combinationPrecomputedDatasets : tunnelPrecomputedDatasets;

        TunnelChartResult result = relevantMap.keySet().stream()
                .filter(existingResult -> existingResult.equals(newResult))
                .findFirst()
                .orElse(newResult);

        LOG_NMA.debug(String.format("TunnelChartResult: {}, found in existing map: {}", result, result != newResult));
        return result;
    }

    public TunnelChartResult getTunnelChartResult(ModeExploration modeTrajExploration) {
        TunnelChartResult tunnelChartResultTest = null;
        if (tunnelPrecomputedDatasets.isEmpty() && combinationPrecomputedDatasets.isEmpty()) {
            tunnelChartResultTest = new TunnelChartResult(modeTrajExploration);
        } else {
            if (!modeTrajExploration.isIsCombined()) {
                for (TunnelChartResult res : tunnelPrecomputedDatasets.keySet()) {
                    if (res.isModeExplorationEqual(modeTrajExploration) && res.getTunnel().equals(modeTrajExploration.getTunnel())) {
                        tunnelChartResultTest = res;
                    }
                }
                if (tunnelChartResultTest == null) {
                    tunnelChartResultTest = new TunnelChartResult(modeTrajExploration);
                }
            } else {
                // combined chart
                if (!combinationPrecomputedDatasets.isEmpty()) {
                    for (TunnelChartResult res : combinationPrecomputedDatasets.keySet()) {
                        if (res.isModeExplorationEqual(modeTrajExploration) && res.getTunnel().equals(modeTrajExploration.getTunnel())) {
                            tunnelChartResultTest = res;
                        }
                    }
                    if (tunnelChartResultTest == null) {
                        tunnelChartResultTest = new TunnelChartResult(modeTrajExploration);
                    }
                } else {
                    tunnelChartResultTest = new TunnelChartResult(modeTrajExploration);
                }
            }
        }
        return tunnelChartResultTest;
    }

    public double getSingleNMAPlotMaxModes() {
        NMADataset nmaDataset = getDataset(NMADataType.NMA);
        if (nmaDataset != null) {
            return (double) nmaDataset.getColumnKeys().size();
        }
        return 0d;
    }

    public double getCombineNMAPlotMaxModes() {
        NMADataset nmaDataset = getDataset(NMADataType.COMBINE);
        if (nmaDataset != null) {
            return (double) nmaDataset.getColumnKeys().size();
        }
        return 0d;
    }

    public NMAsCorrelationChartResult getNMAsCorrelationChartResult(NMAs nmas, Structure struct) {
        NMAsCorrelationChartResult nMAsCorrelationChartResultTest = null;
        if (precomputedCorrelationDatasetByStruct.isEmpty()) {
            nMAsCorrelationChartResultTest = new NMAsCorrelationChartResult(nmas, struct);
        } else {
            for (NMAsCorrelationChartResult res : precomputedCorrelationDatasetByStruct.keySet()) {
                if (res.getNmas().equals(nmas) && res.getStructure().equals(struct)) {
                    nMAsCorrelationChartResultTest = res;
                }
            }
            if (nMAsCorrelationChartResultTest == null) {
                nMAsCorrelationChartResultTest = new NMAsCorrelationChartResult(nmas, struct);
            }
        }
        return nMAsCorrelationChartResultTest;
    }

    public Map<NMAsCorrelationChartResult, CorrelationDataset> getPrecomputedCorrelationDatasetMap() {
        return precomputedCorrelationDatasetByStruct;
    }

    public CorrelationDataset getPrecomputedCorrelationDatasetByStruct(NMAs nmas, Structure structure) {
        return precomputedCorrelationDatasetByStruct.get(getNMAsCorrelationChartResult(nmas, structure));
    }

    public NMADataset getTunnelPrecomputedDataset(TunnelChartResult tunnelChartResult) {
        return tunnelPrecomputedDatasets.get(tunnelChartResult);
    }

    public NMACombinationDataset getCombinationPrecomputedDataset(TunnelChartResult tunnelChartResult) {
        return combinationPrecomputedDatasets.get(tunnelChartResult);
    }

    public Map<Structure, Boolean> getIsCorrelationMatrixFilteredMapByStruct() {
        return isCorrelationFilteredMapByStruct;
    }

    public Map<Structure, Boolean> getIsCorrelationResetMapByStruct() {
        return isCorrelationResetMapByStruct;
    }

    public HashSet<IDataItem_OLD> filterCorrelationChartComp(Structure structure, CorrelationDataset dataset) {
        getIsCorrelationMatrixFilteredMapByStruct().put(structure, true);

        SelectionController ssc = SelectionController.getDefault();
        HashSet<IDataItem_OLD> items = new HashSet<>();

        if (ssc.getActiveSelectionCount() > 0) {
            dataset.disableBroadcast();

            LinkedHashSet<Residue> residues = new LinkedHashSet<>();
            for (GlobalSelection selection : ssc.getActiveSelections()) {
                residues.addAll(selection.getResidues());
            }

            setFilteredResiduesCorrMatrixByStructMap(structure, residues);

            for (CorrelationDataItem item : dataset.getDataItems()) {
                items.add(item);
                if (residues.contains(item.getRowResidue().getResidue()) && residues.contains(item.getColumnResidue().getResidue())) {
                    item.setVisibility(true);
                } else {
                    item.setVisibility(false);
                }
            }

        }

        return items;
    }

    public Promise<Void> filterCorrelationChart(Structure structure) {
        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);

        if (nmaResult.isPresent()) {
            CorrelationDataset dataset = getPrecomputedCorrelationDatasetByStruct(nmaResult.get().getNMAs(), structure);

            final HashSet<IDataItem_OLD> itemsContainer = new HashSet<>();

            ListenableRunnable runnable = new ListenableRunnable(1) {
                @Override
                public void run() throws Exception {
                    itemsContainer.addAll(filterCorrelationChartComp(structure, dataset));
                }
            };

            return computeAsyncTask(
                    "Filter Correlation Chart based on selection.", runnable)
                    //return correlationController.runComputation(runnable)
                    .thenAccept(r -> {
                        //SwingUtilities.invokeLater(() -> {
                        dataset.restoreBroadcast();
                        dataset.updateRanges();
                        dataset.fireDatasetItemsVisibilityModifiedEvent(itemsContainer);
                        //}
                        //);
                    });
        }

        return null;
    }

    public void resetFilteredCorrelationChart(Structure structure, CorrelationDataset dataset) {
        dataset.disableBroadcast();
        HashSet<IDataItem_OLD> items = new HashSet<>();

        for (CorrelationDataItem item : dataset.getDataItems()) {
            items.add(item);
            item.setVisibility(true);
        }

        getIsCorrelationMatrixFilteredMapByStruct().put(structure, false);
        getIsCorrelationResetMapByStruct().put(structure, true);

        dataset.restoreBroadcast();
        dataset.updateRanges();
        dataset.fireDatasetItemsVisibilityModifiedEvent(items);
    }

    private void callLiningResiduesError(Structure struct) {
        Dialogs.showMessageDialog("<html><body>No residues were found due to one of the following reasons:<br />   - selected chains are not close to the active tunnel<br />   - results were computed by an incompatible older version<br />Please, try again.</body></html>",
                "Single NMA Chart Computation",
                NotifyDescriptor.ERROR_MESSAGE);
        LOG_NMA.error("Tunnel chart computation error");
        // TODO With memoization: removeFirstActiveModeExplorationByStruct(struct)
        singleModeExplorationByStruct.keySet().removeIf(k -> k.equals(struct));
        combinedModeExplorationByStruct.keySet().removeIf(k -> k.equals(struct));
        nmaCombinationsMapByStruct.keySet().removeIf(k -> k.equals(struct));
        activeInitialStructureSnapshotIdMapByStruct.keySet().removeIf(k -> k.equals(struct));
        nmaCombinationMapByStruct.keySet().removeIf(k -> k.equals(struct));
    }

    public HashMap<Atom, Vector3f> populateTunnelDataMaps(Structure struct, Tunnel tunnel, ModeExploration modeExpl,
            SelectionController selectionController, Map<Tunnel, HashMap<Atom, Vector3f>> posInitTunnelMapByTunnel) {
        // Tunnel selection
        selectionController.removeEmptySelections();
        GlobalSelection ge = new GlobalSelection(selectionController.generateSelectionId(), "residues of " + tunnel.getName());
        // find residues
        LiningResidues liningResidues = new LiningResidues();
        Set<Residue> residues = null;
        try {
            residues = liningResidues.getResidues(tunnel.getStructure(), tunnel, getActiveInitialTunnelSnapshotIdByTunnel(modeExpl.getTunnel()));
        } catch (NullPointerException npe) {
            callLiningResiduesError(struct);
            return null;
        }

        for (Residue element : residues) {
            ge.select(element);
        }
        List<Residue> remain = new ArrayList<>(residues);
        // Get corresponding initialStructurePositions
        List<Atom> allResAtoms = null;
        HashMap<Atom, Vector3f> tempTunnelAtomMap = new HashMap<>();
        for (Residue res : remain) {
            if (res.isAminoAcid()) {
                if (getIsStructAlternateMap().get(struct) != null && getIsStructAlternateMap().get(struct)) {
                    allResAtoms = new ArrayList<>(res.getAllAtoms());
                } else {
                    allResAtoms = new ArrayList<>(res.getAtoms());
                }
                for (Atom at : allResAtoms) {
                    if (getAtomIsAlternateLocationMatching(at)) {
                        // Be careful! getPosition() gets the current played Snapshot atom initialStructurePositions
                        tempTunnelAtomMap.put(at, at.getPosition(getActiveInitialStructureSnapshotIdByStruct(modeExpl.getStructure())));
                    }
                }
            }
        }
        posInitTunnelMapByTunnel.put(tunnel, tempTunnelAtomMap);
        return tempTunnelAtomMap;
    }

    public Promise<Void> computeLocalSpheresChart(@NonNull NMAResult nmaRes, @NonNull Tunnel tunnel, Boolean isWholeVectorSet,
            Boolean isMassWeighted, Boolean isRawModes, Boolean isOnlyCalphas, Boolean isNmNormalized) throws IllegalArgumentException {
        //Optional<ModeExploration> modeExpl = getOptionalTopCompModeExploration(nmaRes.getStructure(), false);

        // Get the ModeExploration from the TopComponent settings
        ModeExploration modeExpl = getOrCreateModeExploration(nmaRes.getStructure(), false);
        ListenableRunnable runnable;
        runnable = new ListenableRunnable(1) {
            @Override
            public void run() throws InterruptedException, IncompleteDataException, IOException {
                NMADataset mergedSphereDataset = new NMADataset();
                Structure struct = nmaRes.getStructure();
                AtomPositions ap = struct.getAtomPositions();
                final List<Vector3f> initialStructurePositions;
                if (getActiveInitialStructureSnapshotIdByStruct(modeExpl/*.get()*/.getStructure()) < ap.getSnapshotCount()) {
                    initialStructurePositions = new ArrayList<>(ap.getSnapshot(getActiveInitialStructureSnapshotIdByStruct(modeExpl/*.get()*/.getStructure())));
                } else {
                    initialStructurePositions = new ArrayList<>(0);
                }
                TunnelChartResult tunnelChartresult = null;
                posInitMapByStruct = getInitialPositionMapByStruct(struct, getActiveInitialStructureSnapshotIdByStruct(struct));
                NMAs nma_s = nmaRes.getNMAs();
                if (nma_s.getResidueMassHashMap().isEmpty()) {
                    nma_s.loadMassesDataFromFile();
                }
                // Tunnel selection
                HashMap<Atom, Vector3f> tempTunnelAtomMap = populateTunnelDataMaps(struct, tunnel, modeExpl/*.get()*/, selectionController, posInitTunnelMapByTunnel);

                float amplitude = (float) modeExpl/*.get()*/.getAmplitude();
                tunnelChartresult = getTunnelChartResult(modeExpl/*.get()*/);
                if (!tunnelPrecomputedDatasets.containsKey(tunnelChartresult)) {
                    List<NMADataItem> dataItems = new ArrayList<>();

                    final List<Atom> posInitTunnelCalphasList = getStructureCAlphaAtoms(struct, new ArrayList<>(tempTunnelAtomMap.keySet()));

                    final AtomicInteger i = new AtomicInteger(1);
                    final AtomicDouble d = new AtomicDouble();
                    final AtomicLong dur = new AtomicLong();
                    //==========================================================
                    //================= forEach NMA STREAM LOOP ================
                    //==========================================================
                    nma_s.getNMAList().stream().skip(6).limit(modeExpl/*.get()*/.getModeRange() - 6).forEach((NMA nma) -> {
                                i.getAndAdd(1);
                                List<Float> coeffArrayInit = new ArrayList<>();
                                coeffArrayInit.add((float) amplitude);
                                List<NMA> modeArrayInit = new ArrayList<>();
                                modeArrayInit.add(nma);
                                try {
                                    final HashMap<Atom, Vector3f> snapMap = modeExpl/*.get()*/.localCompSnapshotRebuildSC(posInitTunnelCalphasList, modeArrayInit, coeffArrayInit);

                                    //=========== Reconsctruct spheres =================
                                    //==================================================
                                    long startTime = System.nanoTime();
                                    ArrayList<Vector4f> sphereVecList = compSphereVecLocal(tunnel, tempTunnelAtomMap, snapMap, false);
                                    //ArrayList<Vector4f> sphereVecList = compSphereVec(tunnel, tempTunnelAtomMap, snapMap);
                                    long endTime = System.nanoTime();
                                    long duration = (endTime - startTime);
                                    dur.addAndGet(duration);
                                    HashMap<Atom, Vector3f> nmaVibrationalMap = new HashMap<>();
                                    for (Atom ato : snapMap.keySet()) {
                                        if (ato.getResidue().isAminoAcid()
                                                && getAtomIsAlternateLocationMatching(ato)) {
                                            if (ato.isAlphaCarbon()) {
                                                if (isRawModes) {
                                                    nmaVibrationalMap.put(ato, nma.getModeAtomMap().get(ato));
                                                } else {
                                                    nmaVibrationalMap.put(ato, nma.getVibrationalAtomMap().get(ato));
                                                }
                                            } else if (!isOnlyCalphas) {
                                                Vector3f displaced = snapMap.get(ato);
                                                Vector3f original = initialStructurePositions.get(ato.getId());
                                                nmaVibrationalMap.put(ato, new Vector3f(displaced.x - original.x, displaced.y - original.y, displaced.z - original.z));
                                            } else {
                                                nmaVibrationalMap.put(ato, new Vector3f(0.0f, 0.0f, 0.0f));
                                            }
                                        }
                                    }
                                    for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(modeExpl/*.get()*/.getTunnel())).getSpheres()) {
                                        //if (tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(modeExpl.getTunnel())).getSpheres().indexOf(sphere) <= 93) {
                                        // Get the neutral sphere radius (Or not if total scale)
                                        d.addAndGet(sphere.getW());
                                        NMADataItem result = new NMADataItem(0., new HashMap<>(), amplitude, sphere, new HashMap<>(), new HashMap<>());
                                        result.setMode(nma);

                                        int sphere_index = tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(modeExpl/*.get()*/.getTunnel())).getSpheres().indexOf(sphere);
                                        SimpleEntry<Vector4f, Double> inSphereRadius = new SimpleEntry(sphere, (double) sphereVecList.get(sphere_index).getW());
                                        SimpleEntry<Vector4f, Double> inSphereRadiusChange = new SimpleEntry(sphere, (double) sphereVecList.get(sphere_index).getW()
                                                - sphere.getW());
                                        result.setSphereR(inSphereRadius);
                                        result.setSphereD(inSphereRadiusChange);
                                        // Set sphere Overlap
                                        double overlap = 0d;
                                        double temp_ol = 0d;
                                        Vector3f sphereCenter = new Vector3f(sphere.x, sphere.y, sphere.z);
                                        HashMap<Atom, Vector3f> mapVecSphere = new HashMap<>();
                                        for (Atom at : snapMap.keySet()) {
                                            if (at.getResidue().isAminoAcid()) {
                                                if (getSphereAtomMap().get(sphere).contains(at)) {
                                                    Vector3f sphereOptimalVec = new Vector3f(at.getPosition(getActiveInitialStructureSnapshotIdByStruct(modeExpl/*.get()*/.getStructure())));
                                                    sphereOptimalVec.sub(sphereCenter);
                                                    if (!isMassWeighted) {
                                                        sphereOptimalVec.normalize();
                                                    }
                                                    mapVecSphere.put(at, sphereOptimalVec);
                                                } else {
                                                    mapVecSphere.put(at, new Vector3f(0.0f, 0.0f, 0.0f));
                                                }
                                            }
                                        }
                                        if (!isWholeVectorSet) {
                                            for (Atom at : getSphereAtomMap().get(sphere)) {
                                                if (at.getResidue().isAminoAcid()) {
                                                    Vector3f sphereOptimalVec = new Vector3f(at.getPosition(getActiveInitialStructureSnapshotIdByStruct(modeExpl/*.get()*/.getStructure())));
                                                    sphereOptimalVec.sub(sphereCenter);
                                                    if (isMassWeighted) {
                                                        sphereOptimalVec = _mass_weight_normalize_vector(nma, at, sphereOptimalVec);
                                                    } else {
                                                        sphereOptimalVec.normalize();
                                                    }
                                                    if (at.isAlphaCarbon()) {
                                                        if (isMassWeighted) {
                                                            if (isRawModes) {
                                                                temp_ol = massWeightedDotProduct(nma, at, sphereOptimalVec,
                                                                        _mass_weight_normalize_vector(nma, at, nma.getModeArrayList().get(at.getResidue().getId())));
                                                            } else {
                                                                temp_ol = massWeightedDotProduct(nma, at, sphereOptimalVec,
                                                                        _mass_weight_normalize_vector(nma, at, nma.getVibrationalArrayList().get(at.getResidue().getId())));
                                                            }
                                                        } else {
                                                            if (isRawModes) {
                                                                if (nma.getModeAtomMap().get(at) != null) {
                                                                    Vector3f displacedVec = new Vector3f(nma.getModeAtomMap().get(at));
                                                                    if (isNmNormalized) {
                                                                        displacedVec.normalize();
                                                                    }
                                                                    temp_ol = sphereOptimalVec.dot(displacedVec);
                                                                }
                                                            } else {
                                                                if (nma.getVibrationalAtomMap().get(at) != null) {
                                                                    Vector3f displacedVec = new Vector3f(nma.getVibrationalAtomMap().get(at));
                                                                    if (isNmNormalized) {
                                                                        displacedVec.normalize();
                                                                    }
                                                                    temp_ol = sphereOptimalVec.dot(displacedVec);
                                                                }
                                                            }
                                                        }
                                                    } else if (!isOnlyCalphas) {
                                                        Vector3f displacedAtom = snapMap.get(at);
                                                        Vector3f originalAtom = initialStructurePositions.get(at.getId());
                                                        if (isMassWeighted) {
                                                            temp_ol = massWeightedDotProduct(nma, at, sphereOptimalVec,
                                                                    _mass_weight_normalize_vector(nma, at, new Vector3f(displacedAtom.x - originalAtom.x, displacedAtom.y - originalAtom.y, displacedAtom.z - originalAtom.z)));
                                                        } else {
                                                            Vector3f displacedVec = new Vector3f(displacedAtom.x - originalAtom.x, displacedAtom.y - originalAtom.y, displacedAtom.z - originalAtom.z);
                                                            if (isNmNormalized) {
                                                                displacedVec.normalize();
                                                            }
                                                            temp_ol = sphereOptimalVec.dot(displacedVec);
                                                        }
                                                    }
                                                    overlap += temp_ol * temp_ol;
                                                }
                                            }
                                        } else {
                                            overlap = 0d;
                                            temp_ol = 0d;
                                            if (isMassWeighted) {
                                                HashMap<Atom, Vector3f> mapVecNMA_sphere = _mass_weight_normalize_vector(nma, mapVecSphere, false);
                                                HashMap<Atom, Vector3f> mapVecNMA = _mass_weight_normalize_vector(nma, nmaVibrationalMap, true);
                                                HashMap<Atom, Vector3f> myMap = mapVecNMA.entrySet().stream()
                                                        .filter(e -> e.getKey().isAlphaCarbon() && e.getKey().getSerialNumber() == 2)
                                                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (prev, next) -> next, HashMap::new));
                                                HashMap<Atom, Vector3f> myMap2 = mapVecNMA_sphere.entrySet().stream()
                                                        .filter(e -> e.getValue().x != 0.0f && e.getValue().y != 0.0f && e.getValue().z != 0.0f)
                                                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (prev, next) -> next, HashMap::new));
                                                overlap = massWeightedDotProduct(nma, mapVecNMA, mapVecNMA_sphere, false);
                                                overlap = overlap * overlap;
                                            } else {
//                                    HashMap<Atom, Vector3f> myMap = mapVecSphere.entrySet().stream()
//                                            .filter(e -> e.getValue().x != 0.0f && e.getValue().y != 0.0f && e.getValue().z != 0.0f)
//                                            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (prev, next) -> next, HashMap::new));
                                                for (Atom allAt : struct.getAllAtoms()) {
                                                    if (allAt.getResidue().isAminoAcid()) {
                                                        Vector3f nmVec = new Vector3f(nmaVibrationalMap.get(allAt));
                                                        if (isNmNormalized) {
                                                            nmVec.normalize();
                                                        }
                                                        temp_ol = mapVecSphere.get(allAt).dot(nmVec);
                                                        overlap += temp_ol * temp_ol;
                                                    }
                                                }
                                            }
                                        }
                                        // Normalized by Atom sphere number
                                        overlap = overlap / getSphereAtomMap().get(sphere).size();
                                        SimpleEntry<Vector4f, Double> inSphereOverlap = new SimpleEntry(sphere, overlap);
                                        result.setSphereO(inSphereOverlap);
                                        // Set sphere Fluctuations
                                        double fluctSum = 0d;
                                        if (getFluctMapByStruct(struct).isEmpty()) {
                                            try {
                                                compFlucts(nmaRes);
                                            } catch (IOException ex) {
                                                Exceptions.printStackTrace(ex);
                                            }
                                        }
                                        for (Residue res : getSphereResidueMap(struct).get(sphere)) {
                                            if (res.isAminoAcid()
                                                    && modeExpl/*.get()*/.getChains().contains(res.getChain())) {
                                                fluctSum += getFluctMapByStruct(struct).get(nma).get(res);
                                            }
                                        }

                                        // Normalized by Residue sphere number
                                        fluctSum = fluctSum / getSphereResidueMap(struct).get(sphere).size();
                                        SimpleEntry<Vector4f, Double> inSphereFluct = new SimpleEntry(sphere, fluctSum);
                                        result.setSphereF(inSphereFluct);

                                        dataItems.add(result);
                                        //}
                                    }
                                } catch (IOException ex) {
                                    Exceptions.printStackTrace(ex);
                                } catch (IncompleteDataException ex) {
                                    Exceptions.printStackTrace(ex);
                                }
                            });
                    // Timing 
                    System.err.println("COMP SPHERES TOOK " + (dur.doubleValue() / modeExpl/*.get()*/.getModeRange() - 6) + " NANOS");
                    // Set neutral sphere radius value (averaged here)
//                    double neutralRadius = d.get() / i.get();
//                    PropertyHelper.getQuantitativeProperty(NMAPropertyID.SPHERE_RADIUS).setNeutralValue(neutralRadius);
                    NMADataset sphereDataset = new NMADataset();

                    sphereDataset.addDataItems(dataItems);

                    tunnelPrecomputedDatasets.put(tunnelChartresult, sphereDataset);
                } else {
                    // dataset is already computed
                    progress(nmaRes.getStructure().getKeyframeCount());
                }
                mergedSphereDataset.addDataItems(tunnelPrecomputedDatasets.get(tunnelChartresult).getDataItems());
                setDataset(NMADataType.NMA, mergedSphereDataset);
            }
        };
        // TODO replace with runAsyncTask or change result type
        if (snmvControler.isAsyncTaskPending()) {
            snmvControler.cancelAsyncTask();
        }
        return snmvControler.runComputation(runnable).thenApply(r -> null);
    }

    public float getMaxDist(List<Vector3f> pos, Vector3f center) {
        float max = 0;
        for (int i = 0; i < pos.size(); i++) {
            float dist = Distance.dist(pos.get(i), center);

            if (dist > max) {
                max = dist;
            }
        }

        return max;
    }

    public float distRatio(Vector3f point, Vector3f center, float max) {
        float dist = Distance.dist(point, center);

        return dist / max;
    }

    public List<Vector3f> tunnelAtomsJittering(ModeTrajectory modeTraj, AtomPositions ap,
            List<Vector3f> snap, HashMap<Atom, Vector3f> posInitTunnel) {
        float jitterMin = 0.3f;
        float jitterMax = 0.8f;
        Random rand = new Random();
        float jitterRange = jitterMax - jitterMin;
        Vector3f center = ap.getCenter(getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure()));
        float max = getMaxDist(ap.getSnapshot(getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure())), center);

        List<Vector3f> currSnap = new ArrayList<>();
        for (int icpt = 0; icpt < snap.size(); icpt++) {
            Vector3f p = snap.get(icpt);
            float x = 0f;
            float y = 0f;
            float z = 0f;
            if (posInitTunnel.containsKey(getSelectedStructure().getAtom(icpt))) {
                x = (rand.nextFloat() - 0.5f) * jitterRange * distRatio(p, center, max);
                y = (rand.nextFloat() - 0.5f) * jitterRange * distRatio(p, center, max);
                z = (rand.nextFloat() - 0.5f) * jitterRange * distRatio(p, center, max);
            }

            currSnap.add(new Vector3f(p.x + x, p.y + y, p.z + z));
        }
        return currSnap;
    }

    public void addTunnelForSnapWithCompSphereLocal(Structure struct, AtomicInteger i, AtomicInteger snapId1, float amplitude,
            ModeTrajectory modeTraj, NMAs nma_s, Tunnel tunnel, List<Vector3f> positions, HashMap<Atom, Vector3f> posInitMap, HashMap<Atom, Vector3f> posInitTunnel) throws IncompleteDataException {
        // Add TunnelSnapshot at amplitude 0 for mode 7
        List<Vector3f> snapTest = new ArrayList<>();

        // Selecting all atoms position atom map
        final List<Atom> atoms;
        if (getIsStructAlternateMap().get(struct) != null && getIsStructAlternateMap().get(struct)) {
            atoms = struct.getAllAtoms();
        } else {
            atoms = struct.getAtoms();
        }
        Map<Atom, Vector3f> posAtomMap = modeTraj.zipToMap(atoms, positions);

        try {
            snapTest = modeTraj.compSnapshot(nma_s.getNMAList().get(6), amplitude, posAtomMap);
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        } catch (Exception e) {
            throw new IncompleteDataException(e.getMessage());
        }
        HashMap<Atom, Vector3f> snapMapTest = new HashMap<>();
        List<Vector3f> currSnapTest = snapTest;

        for (Atom atom : posInitMap.keySet()) {
            snapMapTest.put(atom, currSnapTest.get(atom.getId()));
        }
        struct.addSnapshot(currSnapTest);
        // Convert List<Vector3f> snap into a Map<Atom, Vector3f>
        Tunnel newTunTest = new Tunnel(tunnelController.generateTunnelId());
        ArrayList<Vector4f> sphereVecListTest = new ArrayList<>();
        Set<String> involvedTunnelsTest = new HashSet<>();
        involvedTunnelsTest.add(tunnel.getName() + "_test_" + i.get());
        TunnelResult newTunResultTest = new TunnelResult(tunnelController.generateTunnelResultId(),
                tunnel.getTunnelResult().getBindingSite(), involvedTunnelsTest);
        sphereVecListTest = compSphereVecVoronoiSolution5(getActiveTunnelByStruct(struct), posInitTunnel, snapMapTest, struct);
        TunnelSnapshot newTunSnapTest = new TunnelSnapshot(snapId1.get(), i.get());
        newTunSnapTest.setName("testSnaphot_" + i.get());
        newTunTest.addTunnelSnapshot(newTunSnapTest);
        i.addAndGet(1);
        snapId1.addAndGet(1);
        for (Vector4f vec4 : sphereVecListTest) {
            newTunSnapTest.addSphere(vec4);
        }
        newTunResultTest.addTunnel(newTunTest);//===================================================================
        tunnelController.addTunnelResult(struct, newTunResultTest, null);//=====================================
//                                tunnel.getTunnelResult().getLoadedFrames().add(i.updateAndGet(unaryOperator));
        structureController.updateStructure(struct);
        tunnelSphereListBySnapId.put(struct.getAtomPositions().getSnapshotCount() - 1, sphereVecListTest);
    }

    public Promise<Void> computeChart(@NonNull NMAResult nmaRes, List<String> chains, Tunnel tunnel) throws IllegalArgumentException {

        // Getting the latest ModeExploration by structure
        Optional<ModeExploration> modeTrajOpt = getLatestModeExploration(nmaRes.getStructure(), false);
        ListenableRunnable runnable;
        runnable = new ListenableRunnable(1) {
            @Override
            public void run() throws InterruptedException, IncompleteDataException, IOException {
                NMADataset mergedDataset = new NMADataset();
                Structure struct = nmaRes.getStructure();
                AtomPositions ap = struct.getAtomPositions();
                modeTrajOpt.ifPresent(modeTraj -> {
                    try {
                        final List<Vector3f> positions;
                        if (getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure()) < ap.getSnapshotCount()) {
                            positions = new ArrayList<>(ap.getSnapshot(getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure())));
                        } else {
                            positions = new ArrayList<>(0);
                        }
                        List<Atom> atoms = new ArrayList<>(struct.getAllAtoms());
                        HashMap<Atom, Vector3f> posInitMap = new HashMap<>();
                        for (Atom ato : atoms) {
                            posInitMap.put(ato, ato.getPosition(getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure())));
                        }
                        NMAs nma_s = nmaRes.getNMAs();
                        List<Chain> structChains = struct.getChains().stream()
                                .filter(c -> chains.contains(c.getIdentifier()))
                                .collect(Collectors.toList());
                        modeTraj.setChains(structChains);
                        if (nma_s.getResidueMassHashMap().isEmpty()) {
                            nma_s.loadMassesDataFromFile();
                        }

                        // Tunnel selection
                        HashMap<Atom, Vector3f> posInitTunnel = new HashMap<>();
                        if (tunnel != null) {
//                    selectionController.removeEmptySelections();
//                    GlobalSelection ge = new GlobalSelection(selectionController.generateSelectionId(), "residues of " + tunnel.getName());
                            // find residues
                            LiningResidues liningResidues = new LiningResidues();
                            //Set<Atom> structureAllAtoms = liningResidues.getAtoms(structure, tunnel, 0);
                            Set<Residue> residues = liningResidues.getResidues(tunnel.getStructure(), tunnel, 0);
                            Set<Chain> residuesChainsId = residues.stream().map(x -> x.getChain()).collect(Collectors.toSet());
                            if (residues.isEmpty() || Collections.disjoint(residuesChainsId, modeTraj.getChains())) {
                                Dialogs.showMessageDialog("<html><body>No residues were found due to one of the following reasons:<br />   - selected chains are not close to the active tunnel<br />   - results were computed by an incompatible older version<br />Please, try again.</body></html>",
                                        "Single NMA Chart Computation",
                                        NotifyDescriptor.ERROR_MESSAGE);
                                LOG_NMA.error("Tunnel chart computation error");
                                // TODO With memoization: removeFirstActiveModeExplorationByStruct(struct)
                                singleModeExplorationByStruct.keySet().removeIf(k -> k.equals(struct));
                                combinedModeExplorationByStruct.keySet().removeIf(k -> k.equals(struct));
                                return;
                            }
//                    for (Residue element : residues) {
//                        ge.select(element);
//                    }
                            List<Residue> remain = new ArrayList<>(residues);
                            // Get corresponding initialStructurePositions
                            for (Residue res : remain) {
                                for (Atom at : res.getAtoms()) {
                                    // Be careful! getPosition() gets the current played Snapshot atom initialStructurePositions
                                    posInitTunnel.put(at, at.getPosition(getActiveInitialStructureSnapshotIdByStruct(modeTraj.getStructure())));
                                }
                            }
                            List<Vector4f> initialTunnelSphereList = new ArrayList<>();
                            initialTunnelSphereList = tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(modeTraj.getTunnel())).getSpheres();
                            tunnelSphereListBySnapId.put(0, initialTunnelSphereList);
                        }
                        float amplitude = (float) modeTraj.getAmplitude();
                        if (!precomputedDatasets.containsKey(modeTraj.getStructure())) {
                            List<NMADataItem> dataItems = new ArrayList<>();

                            DoubleStream coeffListN = DoubleStream.iterate(-amplitude, i -> i + (amplitude / (modeTraj.getTrajRange() / 4.))).limit(modeTraj.getTrajRange() / 4);
                            DoubleStream coeffListP = DoubleStream.iterate(amplitude / (modeTraj.getTrajRange() / 4), i -> i + (amplitude / (modeTraj.getTrajRange() / 4))).limit(modeTraj.getTrajRange() / 4);
                            DoubleStream stream2 = DoubleStream.of(0);
                            DoubleStream coeffL = DoubleStream.concat(DoubleStream.concat(coeffListN, stream2), coeffListP);

                            final AtomicInteger i = new AtomicInteger(1);
                            final AtomicInteger snapId1 = new AtomicInteger(1);
                            ArrayList<Float> ampList = new ArrayList<>();
                            ampList.add(0f);
                            ampList.add(amplitude);

                            addTunnelForSnapWithCompSphereLocal(struct, i, snapId1, 0f, modeTraj, nma_s,
                                    tunnel, positions, posInitMap, posInitTunnel);
                            addTunnelForSnapWithCompSphereLocal(struct, i, snapId1, amplitude, modeTraj, nma_s,
                                    tunnel, positions, posInitMap, posInitTunnel);

                            // Selecting all atoms position atom map
                            Map<Atom, Vector3f> posAtomMap = modeTraj.zipToMap(atoms, positions);

                            nma_s.getNMAList().stream().skip(6).limit(1).forEach((NMA nma) -> {
//                    nma_s.getNMAList().stream().limit(94).forEach((nma) -> {
////                        DoubleStream.iterate(0, n -> n + 1).limit(10).forEach((double amp) -> {
//                        coeffL.forEach((double amp) -> {
//                        if (nma.getInternalId() >= 7) {
//                        for (double amp = -amplitude; amp <= amplitude; amp += 1f) {
                                for (float amp : ampList) {
//                        float amp = amplitude;                        
                                    List<Vector3f> snap = new ArrayList<>();
                                    if (amp == 0f) {
                                        // 0 => Reference Structure
                                        snap = positions;
                                    } else {
                                        try {
                                            snap = modeTraj.compSnapshot(nma, amp, posAtomMap);
                                        } catch (IOException ex) {
                                            Exceptions.printStackTrace(ex);
                                        } catch (Exception e) {
                                            try {
                                                throw new IncompleteDataException(e.getMessage());
                                            } catch (IncompleteDataException ex) {
                                                Exceptions.printStackTrace(ex);
                                            }
                                        }
                                    }
                                    // Convert List<Vector3f> snap into a Map<Atom, Vector3f>
                                    HashMap<Atom, Vector3f> snapMap = new HashMap<>();

                                    // Handle Tunnel BR if possible
                                    // Creating Tunnel feature maps
                                    NMADataItem result = new NMADataItem(0., new HashMap<>(), amp, new Vector4f(), new HashMap<>(), new HashMap<>());
                                    result.setMode(nma);
                                    if (tunnel != null) {
                                        // Small jitter for all tunnel structureAllAtoms
//                                List<Vector3f> currSnap = tunnelAtomsJittering(modeExpl, ap, snap, posInitTunnel);
                                        List<Vector3f> currSnap = snap;

                                        for (Atom atom : posInitMap.keySet()) {
                                            snapMap.put(atom, currSnap.get(atom.getId()));
                                        }
//                            SimpleEntry<Double, Double> rmsdEntry = compFeaturesFromAtoms(modeExpl, nma, amp, posInitMapByStruct, snapTunnelMap, posInitTunnel);

//                                ap.addSnapshot(currSnap); //==================
                                        struct.addSnapshot(currSnap);
                                        ArrayList<Vector4f> sphereVecList = new ArrayList<>();
                                        if (null != activeTunnelSolution) {
                                            if ("Solution 1: Avg + Vd corr".equals(activeTunnelSolution)) {
                                                sphereVecList = compSphereVecVoronoi(tunnel, posInitTunnel, snapMap, struct);
                                            } else if ("Solution 2: VdVert closest to 3".equals(activeTunnelSolution)) {
                                                sphereVecList = compSphereVecVoronoiSolution2(tunnel, posInitTunnel, snapMap, struct);
                                            } else if ("Solution 3: VdVert closest to 3,2,1".equals(activeTunnelSolution)) {
                                                sphereVecList = compSphereVecVoronoiSolution3(tunnel, posInitTunnel, snapMap, struct);
                                            } else if ("Solution 6: Threshold Proj".equals(activeTunnelSolution)) {
                                                try {
                                                    sphereVecList = compSphereVecVoronoiSolution6Proj(tunnel, posInitTunnel, snapMap, struct);
                                                } catch (IOException ex) {
                                                    Exceptions.printStackTrace(ex);
                                                } catch (CalculationException ex) {
                                                    Exceptions.printStackTrace(ex);
                                                }
                                            } else if ("Solution 4: Sol1 + Thresh + Vis".equals(activeTunnelSolution)) {
                                                sphereVecList = compSphereVecVoronoiSolution4(tunnel, posInitTunnel, snapMap, struct);
                                            }
                                        }
//                              ArrayList<Vector4f> sphereVecList = compSphereVec(tunnel, posInitTunnel, snapTunnelMap);
//                                ArrayList<Vector4f> sphereVecList = compSphereVecLocal(tunnel, posInitTunnel, snapTunnelMap);
                                        // Create new tunnel from new spheres
                                        Tunnel newTun = new Tunnel(tunnelController.generateTunnelId());
                                        Set<String> involvedTunnels = new HashSet<>();
                                        involvedTunnels.add(tunnel.getName() + "_test");
                                        TunnelResult newTunResult = new TunnelResult(tunnelController.generateTunnelResultId(),
                                                tunnel.getTunnelResult().getBindingSite(), involvedTunnels);
                                        TunnelSnapshot newTunSnap = new TunnelSnapshot(0, i.get());
                                        int sphereCpt = 0;
                                        float sphereRadiusSum = 0f;
                                        for (Vector4f vec4 : sphereVecList) {
                                            newTunSnap.addSphere(vec4);
                                            sphereRadiusSum += vec4.getZ();
                                            sphereCpt += 1;
                                        }
                                        newTun.addTunnelSnapshot(newTunSnap);
                                        tunnelSphereListBySnapId.put(struct.getAtomPositions().getSnapshotCount() - 1, sphereVecList);

//                            newTunSnap.addSphere(sphereVecList.get(0));
//                            sphereRadiusSum += sphereVecList.get(0).getZ();
//                            sphereCpt += 1;
//                            newTunSnap.addSphere(sphereVecList.get(10));
//                            sphereRadiusSum += sphereVecList.get(10).getZ();
//                            sphereCpt += 1;
                                        // Selct structureAllAtoms for sphere id 10
//                            selectionController.removeEmptySelections();
//                            GlobalSelection gs = new GlobalSelection(selectionController.generateSelectionId(), "Residues of " + tunnel.getName());
//                            for (Atom at : getSphereAtomMap().get(tunnel.getTunnelSnapshotById(0).getSphere(10))) {
//                                gs.select(at);
//                            }
//                            selectionController.addSelection("residues of " + tunnel.getName(), gs);
//                            newTunSnap.addSphere(sphereVecList.get(30));
//                            sphereRadiusSum += sphereVecList.get(30).getZ();
//                            sphereCpt += 1;
//
                                        newTunResult.addTunnel(newTun);//===================================================================
                                        tunnelController.addTunnelResult(struct, newTunResult, null);//=====================================
                                        tunnelColorController.setColor(newTun, TunnelColorController.getDefault().UNIFORM_COLORING_TYPE,
                                                newTun.getId(), com.caversoft.color.Color.randomBright());
                                        structureController.updateStructure(struct);//======================================================
                                        RenderingRefresher.requestRefresh();//==============================================================
                                        i.getAndAdd(1);//==================================================================================
//
//                            result = new NMADataItem(rmsdEntry.getKey(), rmsdEntry.getValue(), nma, amp, (double) newTunSnap.getBottleneckRadius());
//                                result.setRmsd(rmsdEntry.getKey());
//                                SimpleEntry<Tunnel, Double> inRmsd = new SimpleEntry(tunnel, rmsdEntry.getValue());
//                                result.setRmsdSel(inRmsd);
//                                SimpleEntry<Tunnel, Double> inBR = new SimpleEntry(tunnel, (double) newTunSnap.getBottleneckRadius());
//                                result.setBottleR(inBR);
//                                SimpleEntry<Tunnel, Double> inTR = new SimpleEntry(tunnel, (double) sphereRadiusSum);
//                                result.setTunnelR(inTR);
                                    } else {
//                                result.setRmsd(rmsdEntry.getKey());
                                    }
//                            dataItems.add(result);
//                            }
//                        });
//                    });
//                        }
                                }
                            });
//                    NMADataset dataset = new NMADataset();
//                    dataset.addDataItems(dataItems);
                            Entry<Float, Float> testError = calculateCorrectedTunnelError(tunnelSphereListBySnapId.get(firstSnapshot),
                                    tunnelSphereListBySnapId.get(secondSnapshot));
                            System.err.println(testError.getKey().toString() + "---" + testError.getValue().toString());
                        } else if (tunnel != null && precomputedDatasets.get(modeTraj.getStructure()).getDataItem(0).getBottleR().get(tunnel) == null) {
                            NMADataset dataSet = precomputedDatasets.get(modeTraj.getStructure());
                            final AtomicInteger i = new AtomicInteger(1);

                            Map<Atom, Vector3f> posAtomMap = new HashMap<>();

                            nma_s.getNMAList().stream().skip(6).limit(modeTraj.getModeRange() - 6).forEach((nma) -> {
//                        DoubleStream.iterate(0, n -> n + 1).limit(15).forEach((double amp) -> {
                                List<NMA> listNMA = new ArrayList<>();
                                listNMA.add(nma);
                                for (double amp = -amplitude; amp <= amplitude; amp += 1f) {
                                    List<Vector3f> snap = null;
                                    try {
                                        snap = modeTraj.compSnapshot(nma, amp, posAtomMap);
                                    } catch (IOException ex) {
                                        Exceptions.printStackTrace(ex);
                                    } catch (Exception e) {
                                        try {
                                            throw new IncompleteDataException(e.getMessage());
                                        } catch (IncompleteDataException ex) {
                                            Exceptions.printStackTrace(ex);
                                        }
                                    }
                                    // Convert List<Vector3f> snap into a Map<Atom, Vector3f>
                                    HashMap<Atom, Vector3f> snapMap = new HashMap<>();
                                    for (Atom atom : posInitMap.keySet()) {
                                        snapMap.put(atom, snap.get(atom.getId()));
                                    }
                                    Double rmsdTunnel = compTunnelRMSD(modeTraj, nma, amp, snapMap, posInitTunnel);

                                    //                            ap.addSnapshot(snapTest);
                                    ArrayList<Vector4f> sphereVecList = compSphereVec(tunnel, posInitTunnel, snapMap);

                                    // Create new tunnel from new spheres
                                    Tunnel newTun = new Tunnel(tunnelController.generateTunnelId());
                                    Set<String> involvedTunnels = new HashSet<>();
                                    involvedTunnels.add(tunnel.getName() + "_test");
                                    TunnelResult newTunResult = new TunnelResult(tunnelController.generateTunnelResultId(),
                                            tunnel.getTunnelResult().getBindingSite(), involvedTunnels);
                                    TunnelSnapshot newTunSnap = new TunnelSnapshot(0, i.get());
                                    newTun.addTunnelSnapshot(newTunSnap);
                                    int sphereCpt = 0;
                                    float sphereRadiusSum = 0f;
                                    for (Vector4f vec4 : sphereVecList) {
                                        newTunSnap.addSphere(vec4);
                                        sphereRadiusSum += vec4.getZ();
                                        sphereCpt += 1;
                                    }
                                    newTunResult.addTunnel(newTun);
//                            tunnelController.addTunnelResult(struct, newTunResult, null);
//                            structureController.updateStructure(struct);
//                            RenderingRefresher.requestRefresh();
                                    i.getAndAdd(1);

                                    SimpleEntry<Tunnel, Double> inRmsd = new SimpleEntry(tunnel, rmsdTunnel);
                                    SimpleEntry<Tunnel, Double> inBR = new SimpleEntry(tunnel, (double) newTunSnap.getBottleneckRadius());
                                    SimpleEntry<Tunnel, Double> inTR = new SimpleEntry(tunnel, (double) sphereRadiusSum);
                                    NMADataItem dataItem = dataSet.getDataItem(listNMA, amp);
                                    dataItem.setRmsdSel(inRmsd);
                                    //dataItem.setBottleR(inBR);
                                    dataItem.setTunnelR(inTR);
//                        });
                                }
                            });
                        } else {
                            // dataset is already computed
                            progress(nmaRes.getStructure().getKeyframeCount());
                        }
                    } catch (Exception e) {
                        LOG_NMA.error("Error in suggestCompositionChartTunnel", e);
                    }
                });
            }
        };
        // TODO replace with runAsyncTask or change result type
        return computeAsyncTask(
                "Computing structure chart.", runnable)
                .thenApply(r -> null);
    }

    public Entry<Float, Float> calculateCorrectedTunnelError(List<Vector4f> spheresInitialTunnel, List<Vector4f> spheresCorrectedTunnel) {
        assert (spheresInitialTunnel.size() == spheresCorrectedTunnel.size()) : String.format("Tunnels for error calculation have different sizes");
        Iterator list1It = spheresInitialTunnel.iterator();
        Iterator list2It = spheresCorrectedTunnel.iterator();
        float radiusSumError = 0f;
        float centerDistSumError = 0f;
        while (list1It.hasNext() && list2It.hasNext()) {
            Vector4f vec1 = (Vector4f) list1It.next();
            Vector4f vec2 = (Vector4f) list2It.next();
            radiusSumError += Math.abs(vec1.w - vec2.w);
            centerDistSumError += VecmathUtils.distance(new Vector3f(vec1.x, vec1.y, vec1.z), new Vector3f(vec2.x, vec2.y, vec2.z));
        }
        Entry<Float, Float> myResultEntry = new SimpleEntry<>(radiusSumError, centerDistSumError);
        return myResultEntry;
    }

    public Promise<Void> activateCorrelationStrategy(RenderManager renderManager) {
        ListenableRunnable runnable;
        runnable = new ListenableRunnable(1) {
            @Override
            public void run() throws InterruptedException, IncompleteDataException {
                List<Structure> structuresToActivate = correlationStickBooleanStructMap.entrySet().stream()
                        .filter(Map.Entry::getValue)
                        .map(Map.Entry::getKey)
                        .collect(Collectors.toList());

                for (Structure structure : structuresToActivate) {
                    Boolean isActivated = correlationStickBooleanStructMap.get(structure);
                    if (isActivated) {
                        enableCorrelationStrategy(structure);
                    } else {
                        disableCorrelationStrategy(structure);
                    }
                }
            }
        };
        // TODO replace with runAsyncTask or change result type
        return computeAsyncTask(
                "Selecting Mode correlations.", runnable)
                .thenApply(r -> {
                    //fireCorrelationSticksListeners();
                    return null;
                });
    }

    public Promise<Void> activateCorrelationStrategy(Structure structure, RenderManager renderManager) {
        return computeAsyncTask(
                "Selecting Mode correlations.", new ListenableRunnable(1) {
            @Override
            public void run() throws InterruptedException, IncompleteDataException {
                enableCorrelationStrategy(structure);
            }
        }).thenApply(r -> {
                    // Notify listeners
                    fireCorrelationSticksListeners(structure);
                    return null;
                });
    }

    public void fireCorrelationSticksListeners(Structure structure) {
        getSpecificListeners(NMACorrelationListener.class).forEach(listener -> {
            listener.onCorrelationSticksChanged(structure);
        });
    }

    public void fireFluctuationsChangedListeners(Structure structure) {
        getSpecificListeners(NMAFluctuationListener.class
        ).stream().forEach((listener) -> {
            listener.onFluctuationsChanged(structure);
        });
    }

    public void enableCorrelationStrategy(Structure structure) {
        renderManager.activateStructureRenderingType(structure, NMARenderingType.NMA_CORRELATION);
    }

    public void disableCorrelationStrategy(Structure structure) {
        renderManager.deactivateStructureRenderingType(structure, NMARenderingType.NMA_CORRELATION);
    }

    public boolean isAnyStructureCorrelationStickActive() {
        return correlationStickBooleanStructMap.values().stream().anyMatch(Boolean::booleanValue);
    }

    public CorrelationDataset setCorrelationDataset(CorrelationDataset dataset) {
        setDataset(NMADataType.CORRELATION, dataset);
        return dataset;
    }

    private ResidueDataItem getOrCreateResidueItem(Residue residue, Map<Residue, ResidueDataItem> localMap) {
        if (!localMap.containsKey(residue)) {
            localMap.put(residue, new ResidueDataItem(residue, PropertyID.RESIDUE_SEQUENCE_CHAIN_NUMBER));
        }
        return localMap.get(residue);
    }

    public int getNatomsFromModes(Structure structure) {
        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);
        if (nmaResult.isPresent()) {
            return nmaResult.get().getNMAs().getNMAList().get(0).getModeArrayList().size();
        } else {
            return 0;
        }
    }

    /**
     * Cancels correlation computation for a specific structure using
     * non-blocking approach to prevent UI freezes.
     *
     * @param structure The structure to cancel computation for
     * @return true if cancellation was requested, false otherwise
     */
    public boolean cancelCorrelationComputationForStructure(Structure structure) {
        if (correlationManager == null || structure == null) {
            return false;
        }

        LOG_NMA.info("Requesting cancellation of correlation computation for structure: "
                + structure.getName());

        // Use CompletableFuture to handle cancellation asynchronously 
        // This prevents UI freezing by moving the work off EDT
        CompletableFuture.runAsync(() -> {
            try {
                boolean cancelled = correlationManager.cancelExistingTask(structure);
                LOG_NMA.info("Cancellation result for " + structure.getName() + ": "
                        + (cancelled ? "successful" : "not needed/already completed"));
            } catch (Exception ex) {
                LOG_NMA.error("Error during cancellation for " + structure.getName(), ex);
            }
        });

        // Return immediately to prevent UI freezing
        return true;
    }

    /**
     * Cancels all correlation computations using non-blocking approach
     */
    public void cancelCorrelationComputation() {
        if (correlationManager == null) {
            return;
        }

        LOG_NMA.debug("Cancelling all correlation computations");

        // Make cancellation non-blocking
        CompletableFuture.runAsync(() -> {
            try {
                correlationManager.cancelAllComputations();
            } catch (Exception ex) {
                LOG_NMA.error("Error during batch cancellation", ex);
            }
        });
    }

    /**
     * Checks if correlation computation is active for the given structure.
     *
     * @param structure The structure to check
     * @return true if a correlation computation is in progress for this
     * structure
     */
    public boolean isCorrelationComputationActive(Structure structure) {
        return correlationManager != null && correlationManager.isComputationActive(structure);
    }

    private boolean isResidueOutOfRange(Residue residue) {
        int numProcessedResidues = this.getNatomsFromModes(residue.getStructure());

        // Index of the given residue in the chain, considering only non-solvent, base amino acid residues
        List<Residue> nonSolventResidues = residue.getChain().getResidues().stream()
                .filter(r -> r.isAminoAcid() && !r.isSolvent() && !r.isLigand())
                .collect(Collectors.toList());
        int residueIndex = nonSolventResidues.indexOf(residue);

        return residueIndex >= numProcessedResidues;
    }

    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

    /**
     * Computes correlations for a set of structures asynchronously, with
     * support for per-structure cancellation and concurrent calculations.
     *
     * @param structures The structures to compute correlations for
     * @param onCompleteAll Callback to run when all computations are complete
     * @return A Promise that resolves with the computation results
     */
    public Promise<List<Pair<Structure, CorrelationDataset>>> computeCorrelations(
            Set<Structure> structures, Runnable onCompleteAll) {

        if (structures == null || structures.isEmpty()) {
            LOG_NMA.debug("No structures provided for correlation computation");
            return Promises.success(Collections.emptyList());
        }

        LOG_NMA.info("Initial request to compute correlations for " + structures.size()
                + " structures: " + structures.stream().map(Structure::getName)
                        .collect(Collectors.joining(", ")));

        CompletableFuture<List<Pair<Structure, CorrelationDataset>>> batchFuture = new CompletableFuture<>();
        List<Pair<Structure, CorrelationDataset>> results = Collections.synchronizedList(new ArrayList<>());

        // Create an overall progress monitor for the batch - WITH PROPER WORK UNITS
        final String batchMessage = "Computing correlations for " + structures.size() + " structures";
        final ProgressHandle batchProgress = ProgressHandleFactory.createHandle(
                batchMessage,
                new Cancellable() {
            @Override
            public boolean cancel() {
                cancelCorrelationComputation();
                return true; // Indicate cancellation was successful
            }
        }
        );

        // Start with proper work units to prevent IllegalArgumentException
        batchProgress.start(structures.size());
        batchProgress.progress(batchMessage, 0);

        // Filter to only allow structures that aren't already computing or already computed
        final List<Structure> allowedStructures = new ArrayList<>();
        for (Structure structure : structures) {
            // Skip if already computed
            if (getCorrMapByStruct(structure) != null && !getCorrMapByStruct(structure).isEmpty()) {
                LOG_NMA.info("Structure " + structure.getName() + " already has correlation data - skipping computation");
                continue;
            }

            // Skip if already computing
            if (correlationManager.isComputationActive(structure)) {
                LOG_NMA.info("Structure " + structure.getName() + " already has active computation - skipping duplicate request");
                continue;
            }

            if (correlationManager.tryStartComputation(structure)) {
                allowedStructures.add(structure);
                LOG_NMA.info("Structure " + structure.getName() + " approved for correlation computation");
            } else {
                LOG_NMA.info("Structure " + structure.getName() + " rejected for correlation computation (debounced or locked)");
            }
        }

        LOG_NMA.info("After filtering, computing correlations for " + allowedStructures.size()
                + " structures: " + allowedStructures.stream().map(Structure::getName)
                        .collect(Collectors.joining(", ")));

        if (allowedStructures.isEmpty()) {
            LOG_NMA.debug("No allowed structures for correlation computation");
            // Clean up progress
            batchProgress.finish();

            WindowManager.getDefault().invokeWhenUIReady(() -> {
                if (onCompleteAll != null) {
                    onCompleteAll.run();
                }
            });
            return Promises.success(Collections.emptyList());
        }

        // Track completion status
        final AtomicInteger completedTasks = new AtomicInteger(0);

        // Process each structure independently
        for (Structure structure : allowedStructures) {
            processStructureCorrelation(structure, results, completedTasks, batchProgress,
                    batchFuture, onCompleteAll, allowedStructures.size());
        }

        return Promises.from(batchFuture);
    }

    /**
     * Processes correlation computation for a single structure with enhanced
     * error handling and progress tracking.
     */
    private void processStructureCorrelation(
            Structure structure,
            List<Pair<Structure, CorrelationDataset>> results,
            AtomicInteger completedTasks,
            ProgressHandle batchProgress,
            CompletableFuture<List<Pair<Structure, CorrelationDataset>>> batchFuture,
            Runnable onCompleteAll,
            int totalStructures) {

        // Check if structure is still valid
        if (!isStructureValid(structure)) {
            LOG_NMA.debug("Structure " + structure.getName() + " is no longer valid, abandoning computation");
            correlationManager.endComputation(structure);

            // Update batch progress
            int completed = completedTasks.incrementAndGet();
            batchProgress.progress(structure.getName() + " - skipped (invalid)", completed);

            if (completed >= totalStructures) {
                completeComputation(results, batchProgress, batchFuture, onCompleteAll);
            }
            return;
        }

        // Check for NMA result
        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);
        if (!nmaResult.isPresent()) {
            LOG_NMA.debug("No NMA result available for structure: " + structure.getName());
            correlationManager.endComputation(structure);

            // Update batch progress
            int completed = completedTasks.incrementAndGet();
            batchProgress.progress(structure.getName() + " - skipped (no NMA result)", completed);

            if (completed >= totalStructures) {
                completeComputation(results, batchProgress, batchFuture, onCompleteAll);
            }
            return;
        }

        // Check memory availability
        if (!hasEnoughMemoryForComputation(structure)) {
            LOG_NMA.warn("Skipping correlation computation for structure " + structure.getName()
                    + " due to insufficient memory");
            correlationManager.endComputation(structure);

            // Update batch progress
            int completed = completedTasks.incrementAndGet();
            batchProgress.progress(structure.getName() + " - skipped (insufficient memory)", completed);

            if (completed >= totalStructures) {
                completeComputation(results, batchProgress, batchFuture, onCompleteAll);
            }
            return;
        }

        // Create structure-specific progress handle with proper initialization
        ProgressHandle structureProgress = correlationManager.createProgressHandle(structure);

        // Create a task for this structure's computation
        final NMAResult currentNMAResult = nmaResult.get();
        Callable<Pair<Structure, CorrelationDataset>> task = () -> {
            try {
                LOG_NMA.debug("Starting correlation computation for structure: " + structure.getName());
                long startTime = System.currentTimeMillis();

                // Set up a progress handler to relay progress messages
                CorrelationProgressReporter reporter = new CorrelationProgressReporter(
                        structure, structureProgress, correlationManager);

                // Compute correlations with progress reporting
                CorrelationDataset dataset = compCorrs(currentNMAResult,
                        getTempComputedForChainListByStruct(structure), reporter);

                // Log computation details
                long elapsedTime = System.currentTimeMillis() - startTime;
                LOG_NMA.info("Completed correlation computation for structure: " + structure.getName()
                        + " in " + elapsedTime + "ms");

                return dataset.isEmpty() ? null : Pair.of(structure, dataset);
            } catch (Exception e) {
                if (e instanceof InterruptedException || Thread.currentThread().isInterrupted()) {
                    LOG_NMA.debug("Correlation computation cancelled for structure: " + structure.getName());
                    Thread.currentThread().interrupt();
                } else {
                    LOG_NMA.error("Error computing correlations for structure: " + structure.getName(), e);
                }
                return null;
            }
        };

        // Submit the task and register it
        Future<Pair<Structure, CorrelationDataset>> future = computationExecutor.submit(task);
        correlationManager.registerTask(structure, future);

        // Add completion handling
        CompletableFuture.supplyAsync(() -> {
            try {
                return future.get();
            } catch (InterruptedException e) {
                LOG_NMA.debug("Correlation computation interrupted for structure: " + structure.getName());
                Thread.currentThread().interrupt();
                return null;
            } catch (ExecutionException e) {
                LOG_NMA.error("Error during correlation computation for structure: " + structure.getName(), e.getCause());
                return null;
            } catch (CancellationException e) {
                LOG_NMA.debug("Correlation computation cancelled for structure: " + structure.getName());
                return null;
            }
        }, computationExecutor).thenAccept(result -> {
            try {
                // Process the result if valid
                if (result != null && result.getKey() != null && result.getValue() != null) {
                    LOG_NMA.debug("Successfully computed correlations for structure: " + structure.getName());
                    results.add(result);
                }
            } finally {
                // Always clean up resources and check batch completion
                correlationManager.endComputation(structure);

                // Update batch progress
                int completed = completedTasks.incrementAndGet();
                String message = structure.getName() + " - " + (result != null ? "completed" : "failed");
                batchProgress.progress(message, completed);

                if (completed >= totalStructures) {
                    completeComputation(results, batchProgress, batchFuture, onCompleteAll);
                }
            }
        });
    }

    /**
     * Completes the batch computation with proper cleanup
     */
    private void completeComputation(
            List<Pair<Structure, CorrelationDataset>> results,
            ProgressHandle batchProgress,
            CompletableFuture<List<Pair<Structure, CorrelationDataset>>> batchFuture,
            Runnable onCompleteAll) {

        // Finish the batch progress
        try {
            batchProgress.finish();
        } catch (Exception ex) {
            LOG_NMA.warn("Error finishing batch progress: " + ex.getMessage());
        }

        // Complete the future with the results
        batchFuture.complete(new ArrayList<>(results));

        // Execute the callback on the EDT
        WindowManager.getDefault().invokeWhenUIReady(() -> {
            if (onCompleteAll != null) {
                try {
                    onCompleteAll.run();
                } catch (Exception ex) {
                    LOG_NMA.error("Error in onCompleteAll callback", ex);
                }
            }
        });
    }

    /**
     * Enhanced memory check for correlation computation
     */
    private boolean hasEnoughMemoryForComputation(Structure structure) {
        // Get residue count as a proxy for computation size
        int residueCount = structure.getResidueCount();

        // Simple heuristic: memory needed is roughly proportional to residue count squared
        // For correlation matrix: residueCount × residueCount × 8 bytes (double precision)
        // Plus overhead for data structures
        long estimatedMemoryNeeded = (long) residueCount * residueCount * 16; // Conservative estimate

        // Add overhead for data structures (20% buffer)
        estimatedMemoryNeeded = (long) (estimatedMemoryNeeded * 1.2);

        // Check available memory
        Runtime runtime = Runtime.getRuntime();
        long maxMemory = runtime.maxMemory();
        long allocatedMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long availableMemory = maxMemory - allocatedMemory + freeMemory;

        // Need enough free memory with some safety margin
        boolean sufficient = availableMemory > estimatedMemoryNeeded * 1.5;

        LOG_NMA.info("Memory check for structure " + structure.getName()
                + " (" + residueCount + " residues): "
                + "Need ~" + (estimatedMemoryNeeded / (1024 * 1024)) + "MB, "
                + "Available: " + (availableMemory / (1024 * 1024)) + "MB, "
                + "Sufficient: " + sufficient);

        // If memory is tight but computation is still possible, suggest garbage collection
        if (sufficient && availableMemory < estimatedMemoryNeeded * 3) {
            LOG_NMA.info("Memory is sufficient but limited - suggesting garbage collection");
            System.gc();
        }

        return sufficient;
    }

    /**
     * Checks if a structure is still valid and active in the application.
     *
     * @param structure The structure to check
     * @return true if the structure is still valid, false otherwise
     */
    private boolean isStructureValid(Structure structure) {
        if (structure == null) {
            return false;
        }

        // Check if structure is still registered in the global list
        if (!getSelectedStructuresFromFirst().contains(structure)) {
            LOG_NMA.debug("Structure " + structure.getName() + " is no longer in the active structure list");
            return false;
        }

        // Check if structure is closed or disposed
        if (structure.isMarkedAsRemoved()) {
            LOG_NMA.debug("Structure " + structure.getName() + " is closed");
            return false;
        }

        return true;
    }

    /**
     * Shuts down all executors and cancels all active computations.
     */
    public void shutdownExecutors() {
        // Log the shutdown request
        LOG_NMA.info("Shutting down correlation computation executors");

        if (correlationManager != null) {
            try {
                correlationManager.cancelAllComputations();
                correlationManager.shutdown();
            } catch (Exception ex) {
                LOG_NMA.error("Error during correlation manager shutdown", ex);
            }
        }

        // Shutdown executor with timeout
        if (computationExecutor != null) {
            try {
                // Try graceful shutdown first
                computationExecutor.shutdown();
                if (!computationExecutor.awaitTermination(3, TimeUnit.SECONDS)) {
                    // Force shutdown if graceful shutdown takes too long
                    LOG_NMA.warn("Forcing executor shutdown after timeout");
                    computationExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                LOG_NMA.warn("Interrupted during executor shutdown");
                computationExecutor.shutdownNow();
            }
        }

        // For backward compatibility
        if (scheduler != null) {
            scheduler.shutdownNow();
        }

        LOG_NMA.info("Correlation computation resources cleaned up");
    }

    public CorrelationComputationManager getCorrelationManager() {
        return correlationManager;
    }

    /**
     * Process a correlation computation result for a structure
     */
    public void processComputationResult(CorrelationDataset correlationDataset, Structure structure) {
        if (correlationDataset == null || structure == null) {
            LOG_NMA.warn("Null correlation dataset or structure provided");
            return;
        }

        Optional<NMAResult> maybeNmaResult = getLatestCompletedNMAResultByStructure(structure);
        if (!maybeNmaResult.isPresent()) {
            LOG_NMA.warn("No NMA result available for structure: " + structure.getName());
            return;
        }

        setDatasetCorrelationNMAResultMap(correlationDataset, maybeNmaResult.get());
        setCorrelationDataset(correlationDataset);

        // Enable correlation rendering if we have data
        Map<CorrelationDataset, NMAResult> datasetMap = getDatasetCorrelationNMAResultMap();
        synchronized (datasetMap) {
            boolean isStructureInMap = datasetMap.keySet().stream()
                    .anyMatch(d -> !d.getDataItems().isEmpty()
                    && d.getDataItems().get(0) != null
                    && d.getDataItems().get(0).getRowResidue()
                            .getElement().getStructure()
                            .equals(maybeNmaResult.get().getStructure()));
            if (isStructureInMap) {
                renderManager.activateStructureRenderingType(
                        structure,
                        NMARenderingType.NMA_CORRELATION
                );
                LOG_NMA.info("Activated correlation rendering for structure: " + structure.getName());
            }
        }

        // Turn correlation "on" for this structure
        setCorrelationStickStateForStructure(structure, true);

        // Notify listeners that the computation is complete
        notifyListeners(getNMAsCorrelationChartResult(maybeNmaResult.get().getNMAs(), structure), structure);
    }

    public void shutdown() {
        scheduler.shutdownNow();
        computationExecutor.shutdownNow();
    }

    public List<Residue> getChainListResidues(Structure structure) {
        List<Chain> chainList = structure.getChains().stream()
                .filter(c -> {
                    List<String> compForChain = getTempComputedForChainListByStruct(structure);
                    if (compForChain != null) {
                        return compForChain.contains(c.getIdentifier());
                    } else {
                        return false;
                    }
                })
                .collect(Collectors.toList());

        List<Residue> chainListResidues = chainList.stream()
                .flatMap(c -> c.getResidues().stream())
                .filter(r -> {
                    return r.isAminoAcid() && !r.isSolvent() && !r.isLigand() && !isResidueOutOfRange(r);
                })
                .collect(Collectors.toList());

        return chainListResidues;

    }

    /**
     * Progress reporter for correlation computations
     */
    private static class CorrelationProgressReporter {

        private final Structure structure;
        private final ProgressHandle progressHandle;
        private final CorrelationComputationManager manager;

        public CorrelationProgressReporter(Structure structure, ProgressHandle progressHandle,
                CorrelationComputationManager manager) {
            this.structure = structure;
            this.progressHandle = progressHandle;
            this.manager = manager;
        }

        public void updateProgress(int percentage, String message) {
            if (percentage < 0) {
                progressHandle.switchToIndeterminate();
            } else {
                progressHandle.progress(message, percentage);
            }
            manager.updateProgress(structure, percentage, message);
        }
    }

    /**
     * Computes correlations with progress reporting
     */
    public CorrelationDataset compCorrs(NMAResult nmaRes, List<String> chains,
            CorrelationProgressReporter reporter)
            throws IOException, InterruptedException {
        // Early interruption check
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedException("Thread was interrupted, exiting gracefully...");
        }

        // Track start time for performance monitoring
        long startTime = System.currentTimeMillis();

        // Local, thread-confined map
        Map<Residue, ResidueDataItem> localResidueItems = new IdentityHashMap<>();
        Structure struct = nmaRes.getStructure();

        LOG_NMA.debug("Starting correlation computation for structure: " + struct.getName());
        reporter.updateProgress(0, "Starting correlation computation");

        try {
            // Process each mode and ensure vibrational state
            reporter.updateProgress(5, "Preparing vibrational modes");
            int modeCount = nmaRes.getNMAs().getNMAList().size();
            int modeCounter = 0;

            for (NMA mode : nmaRes.getNMAs().getNMAList()) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new InterruptedException("Thread was interrupted, exiting gracefully...");
                }

                if (!mode.getIsVibrational()) {
                    if (nmaRes.getNMAs().getResidueMassHashMap().isEmpty()) {
                        nmaRes.getNMAs().loadMassesDataFromFile();
                    }
                    mode.rawModeToVibrational();
                }

                // Progress updates for mode preparation
                if (++modeCounter % 10 == 0 || modeCounter == modeCount) {
                    int percentage = 5 + (modeCounter * 15 / modeCount);
                    reporter.updateProgress(percentage,
                            "Preparing modes: " + modeCounter + "/" + modeCount);
                }
            }

            CorrelationDataset mergedCorrelationDataset = new CorrelationDataset();

            List<Residue> chainListResidues = getChainListResidues(struct);
            if (chainListResidues.isEmpty()) {
                LOG_NMA.debug("No residues found for correlation computation for structure: " + struct.getName());
                reporter.updateProgress(100, "No residues found for correlation computation");
                return mergedCorrelationDataset;
            }

            int natomsFromChains = chainListResidues.size();
            reporter.updateProgress(20, "Analyzing " + natomsFromChains + " residues");
            LOG_NMA.debug("Processing " + natomsFromChains + " residues for correlation computation");

            //---- Beginning of Mode Correlations computation ---- 
            NMAsCorrelationChartResult nmasCorrelationChartResult = getNMAsCorrelationChartResult(nmaRes.getNMAs(), struct);
            if (nmasCorrelationChartResult == null) {
                LOG_NMA.debug("No correlation chart result available for structure: " + struct.getName());
                reporter.updateProgress(100, "No correlation chart result available");
                return mergedCorrelationDataset;
            }

            // Check if precomputed dataset exists
            if (precomputedCorrelationDatasetByStruct.containsKey(nmasCorrelationChartResult)) {
                LOG_NMA.debug("Using precomputed correlation dataset for structure: " + struct.getName());
                reporter.updateProgress(100, "Using precomputed correlation dataset");

                synchronized (precomputedCorrelationDatasetByStruct) {
                    CorrelationDataset precomputedDataset = precomputedCorrelationDatasetByStruct.get(nmasCorrelationChartResult);
                    if (precomputedDataset != null && !precomputedDataset.isEmpty()) {
                        mergedCorrelationDataset.addDataItems(precomputedDataset.getDataItems());
                        return mergedCorrelationDataset;
                    }
                }
            }

            // Compute correlations
            reporter.updateProgress(30, "Computing correlation matrix");
            LOG_NMA.debug("Computing correlation matrix for structure: " + struct.getName());
            double[][] corr = _expected_inner_product(nmaRes);

            // Interruption check
            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedException("Thread was interrupted after computing inner product");
            }

            reporter.updateProgress(50, "Standardizing correlation data");
            double[][] correlations = _standardize(corr, natomsFromChains);
            LOG_NMA.debug("Standardized correlation matrix for structure: " + struct.getName());

            // Initialize correlation map if needed
            synchronized (corrMapByStruct) {
                if (corrMapByStruct.get(nmasCorrelationChartResult) == null) {
                    Map<Residue, Map<Residue, Double>> tempCorrMap = new HashMap<>();
                    corrMapByStruct.put(nmasCorrelationChartResult, tempCorrMap);
                }
            }

            // Process correlation matrix
            reporter.updateProgress(60, "Processing correlation values");
            HashSet<CorrelationDataItem> items = new HashSet<>();
            List<Float> subListCorrValuesPos = new ArrayList<>();
            List<Float> subListCorrValuesNeg = new ArrayList<>();

            LOG_NMA.debug("Processing correlation values for structure: " + struct.getName());

            // For large structures, process in batches
            if (chainListResidues.size() > 1000) {
                reporter.updateProgress(65, "Processing large structure in batches");
                processCorrelationMatrixInBatches(
                        correlations,
                        chainListResidues,
                        nmasCorrelationChartResult,
                        struct,
                        items,
                        localResidueItems,
                        reporter
                );
            } else {
                // Standard processing for smaller structures
                int totalResidues = chainListResidues.size();
                for (int i = 0; i < totalResidues; i++) {
                    // Progress updates
                    if (i % 20 == 0 || i == totalResidues - 1) {
                        int percentage = 60 + (i * 30 / totalResidues);
                        reporter.updateProgress(percentage,
                                "Processing residue " + (i + 1) + "/" + totalResidues);
                    }

                    // Check for interruption regularly
                    if (i % 100 == 0 && Thread.currentThread().isInterrupted()) {
                        cleanupCorrelationData(nmasCorrelationChartResult);
                        throw new InterruptedException("Operation was cancelled during correlation processing");
                    }

                    Residue r1 = chainListResidues.get(i);
                    for (int j = 0; j < totalResidues; j++) {
                        Residue r2 = chainListResidues.get(j);
                        double corrValue = correlations[i][j];
                        float corrValueFloat = (float) corrValue;

                        if (r1.getAlphaCarbon() != null && r2.getAlphaCarbon() != null) {
                            synchronized (corrMapByStruct.get(nmasCorrelationChartResult)) {
                                CodeUtils.putToMapOfHashMaps(corrMapByStruct.get(nmasCorrelationChartResult), r1, r2, corrValue);
                            }

                            if (VecmathUtils.distance(
                                    r1.getAlphaCarbon().getPosition(getActiveInitialStructureSnapshotIdByStruct(struct)),
                                    r2.getAlphaCarbon().getPosition(getActiveInitialStructureSnapshotIdByStruct(struct))) > 8) {
                                if (corrValue > 0) {
                                    subListCorrValuesPos.add(corrValueFloat);
                                } else if (corrValue < 0) {
                                    subListCorrValuesNeg.add(corrValueFloat);
                                }
                            }

                            ResidueDataItem r1Item = getOrCreateResidueItem(r1, localResidueItems);
                            ResidueDataItem r2Item = getOrCreateResidueItem(r2, localResidueItems);
                            if (r1Item != null && r2Item != null) {
                                CorrelationDataItem item = new CorrelationDataItem(r1Item, r2Item, corrValueFloat);
                                items.add(item);
                            }
                        } else {
                            // Handle missing alpha carbon
                            corrValue = 0.0;
                            synchronized (corrMapByStruct.get(nmasCorrelationChartResult)) {
                                CodeUtils.putToMapOfHashMaps(corrMapByStruct.get(nmasCorrelationChartResult), r1, r2, corrValue);
                            }

                            ResidueDataItem r1Item = getOrCreateResidueItem(r1, localResidueItems);
                            ResidueDataItem r2Item = getOrCreateResidueItem(r2, localResidueItems);
                            if (r1Item != null && r2Item != null) {
                                items.add(new CorrelationDataItem(r1Item, r2Item, 0.0f));
                            }
                        }
                    }
                }
            }

            // Update global lists with thread safety
            reporter.updateProgress(90, "Finalizing correlation data");
            synchronized (corrListPosMapByStruct) {
                corrListPosMapByStruct.put(nmasCorrelationChartResult, subListCorrValuesPos);
                subListCorrValuesPos.sort(Comparator.comparingDouble(Math::abs));
            }

            synchronized (corrListNegMapByStruct) {
                corrListNegMapByStruct.put(nmasCorrelationChartResult, subListCorrValuesNeg);
                subListCorrValuesNeg.sort(Comparator.comparingDouble(Math::abs));
            }

            // Final interruption check before adding items
            if (Thread.currentThread().isInterrupted()) {
                cleanupCorrelationData(nmasCorrelationChartResult);
                throw new InterruptedException("Thread interrupted before adding data items");
            }

            // Add items to dataset in a single batch
            reporter.updateProgress(95, "Adding " + items.size() + " correlation items");
            LOG_NMA.debug("Adding " + items.size() + " correlation items for structure: " + struct.getName());
            mergedCorrelationDataset.addDataItems(items);

            // Update state and cache the dataset
            if (!items.isEmpty()) {
                synchronized (precomputedCorrelationDatasetByStruct) {
                    precomputedCorrelationDatasetByStruct.put(nmasCorrelationChartResult, mergedCorrelationDataset);
                }

                setIsCorrelationStickEnabledStructMap(struct, true);
                setCorrelationStickBooleanStructMap(struct, true);
            }

            // Complete progress
            reporter.updateProgress(100, "Correlation computation complete");

            // Log completion time
            long processingTime = System.currentTimeMillis() - startTime;
            LOG_NMA.info("Completed correlation computation for structure " + struct.getName()
                    + " in " + processingTime + "ms");

            return mergedCorrelationDataset;

        } catch (InterruptedException e) {
            LOG_NMA.debug("Correlation computation interrupted: " + e.getMessage());
            reporter.updateProgress(100, "Computation interrupted");
            Thread.currentThread().interrupt();  // Preserve interrupted status
            throw e;
        } catch (Exception e) {
            LOG_NMA.error("Error during correlation computation for " + struct.getName(), e);
            reporter.updateProgress(100, "Computation failed: " + e.getMessage());
            throw e;
        }
    }

    /**
     * Processes a large correlation matrix in batches to reduce memory
     * pressure.
     */
    private void processCorrelationMatrixInBatches(double[][] correlations, List<Residue> residues,
            NMAsCorrelationChartResult chartResult, Structure structure,
            HashSet<CorrelationDataItem> items, Map<Residue, ResidueDataItem> residueItems,
            CorrelationProgressReporter reporter)
            throws InterruptedException {

        final int BATCH_SIZE = 100; // Process 100 residues at a time
        final int totalResidues = residues.size();

        List<Float> positiveValues = new ArrayList<>();
        List<Float> negativeValues = new ArrayList<>();

        // Process correlation matrix in batches
        for (int batchStart = 0; batchStart < totalResidues; batchStart += BATCH_SIZE) {
            // Check for interruption at each batch
            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedException("Interrupted during batch processing");
            }

            int batchEnd = Math.min(batchStart + BATCH_SIZE, totalResidues);
            LOG_NMA.debug("Processing correlation batch " + batchStart + "-" + batchEnd
                    + " of " + totalResidues + " for structure " + structure.getName());

            // Update progress
            int percentage = 65 + (batchStart * 25 / totalResidues);
            reporter.updateProgress(percentage,
                    "Processing batch " + (batchStart / BATCH_SIZE + 1) + " of " + ((totalResidues + BATCH_SIZE - 1) / BATCH_SIZE));

            // Process this batch
            for (int i = batchStart; i < batchEnd; i++) {
                Residue r1 = residues.get(i);

                for (int j = 0; j < totalResidues; j++) {
                    Residue r2 = residues.get(j);
                    double corrValue = correlations[i][j];

                    // Skip processing if either residue doesn't have an alpha carbon
                    if (r1.getAlphaCarbon() == null || r2.getAlphaCarbon() == null) {
                        continue;
                    }

                    // Add to positive/negative lists for distant residues
                    if (VecmathUtils.distance(
                            r1.getAlphaCarbon().getPosition(getActiveInitialStructureSnapshotIdByStruct(structure)),
                            r2.getAlphaCarbon().getPosition(getActiveInitialStructureSnapshotIdByStruct(structure))) > 8) {
                        if (corrValue > 0) {
                            positiveValues.add((float) corrValue);
                        } else if (corrValue < 0) {
                            negativeValues.add((float) corrValue);
                        }
                    }

                    // Create correlation item
                    ResidueDataItem r1Item = getOrCreateResidueItem(r1, residueItems);
                    ResidueDataItem r2Item = getOrCreateResidueItem(r2, residueItems);
                    if (r1Item != null && r2Item != null) {
                        items.add(new CorrelationDataItem(r1Item, r2Item, (float) corrValue));
                    }
                }
            }

            // Trigger garbage collection if memory pressure is high
            if (Runtime.getRuntime().freeMemory() < Runtime.getRuntime().totalMemory() * 0.2) {
                LOG_NMA.debug("Memory pressure detected during correlation computation, suggesting GC");
                System.gc();
            }
        }

        // Update global collections
        synchronized (corrListPosMapByStruct) {
            positiveValues.sort(Comparator.comparingDouble(Math::abs));
            corrListPosMapByStruct.put(chartResult, positiveValues);
        }

        synchronized (corrListNegMapByStruct) {
            negativeValues.sort(Comparator.comparingDouble(Math::abs));
            corrListNegMapByStruct.put(chartResult, negativeValues);
        }
    }

    /**
     * Safely cleans up correlation data when a computation is interrupted or
     * fails.
     */
    public void cleanupCorrelationData(NMAsCorrelationChartResult nmasCorrelationChartResult) {
        if (nmasCorrelationChartResult == null) {
            return;
        }

        LOG_NMA.debug("Cleaning up correlation data for chart result ID: " + nmasCorrelationChartResult.getInternalId());

        synchronized (corrMapByStruct) {
            corrMapByStruct.remove(nmasCorrelationChartResult);
        }

        synchronized (corrListPosMapByStruct) {
            corrListPosMapByStruct.remove(nmasCorrelationChartResult);
        }

        synchronized (corrListNegMapByStruct) {
            corrListNegMapByStruct.remove(nmasCorrelationChartResult);
        }

        synchronized (precomputedCorrelationDatasetByStruct) {
            precomputedCorrelationDatasetByStruct.remove(nmasCorrelationChartResult);
        }

        // Clean up any data in the chart result itself
        nmasCorrelationChartResult.getOut().clear();
    }

    public void notifyListeners(NMAsCorrelationChartResult nmasCorrelationChartResult, Structure struct) {
        getSpecificListeners(NMACorrelationListener.class
        ).forEach(listener -> {
            // Listener notification logic
            listener.onCorrelationsComputed(struct);
        });
    }

    /**
     * Standardization rescales the data to have a mean(mu) of 0 and standard
     * deviation(omega) of 1 (unit variance). See Cauchy-Schwartz inequality for
     * correlations and sqrt of variances product relationship
     *
     * @param correlations
     *
     * @return
     */
    public double[][] _standardize(double[][] correlations, int natoms) throws InterruptedException {
        double[] diagonals = new double[natoms];
        for (int i = 0; i < natoms; i++) {
            for (int j = 0; j < natoms; j++) {
                if (i == j) {
                    diagonals[i] = correlations[i][j];
                }
            }
        }

        if (Thread.currentThread().isInterrupted()) {
            // Ensure maps or any other resources are cleared or reset as needed here
            throw new InterruptedException("Thread was interrupted, computation cancelled.");
        }

        double[][] correlation_matrix = new double[natoms][natoms];
        for (int i = 0; i < natoms; i++) {
            for (int j = 0; j < natoms; j++) {
                correlation_matrix[i][j] = correlations[i][j] / Math.sqrt(diagonals[i] * diagonals[j]);
            }
        }
        return correlation_matrix;
    }

    public double[][] _expected_inner_product(NMAResult nmaRes) throws InterruptedException {
        double[][] covariances = _calculate_covariance_matrix(nmaRes);

        if (Thread.currentThread().isInterrupted()) {
            // Ensure maps or any other resources are cleared or reset as needed here
            throw new InterruptedException("Thread was interrupted, computation cancelled.");
        }

        // Prepare exp_ip matrix
        int natoms = nmaRes.getNMAs().getNMAList().get(0).getModeArrayList().size();
        double[][] exp_ip = new double[natoms][natoms];
        for (int i = 0; i < natoms; i++) {
            for (int j = 0; j < natoms; j++) {
                exp_ip[i][j] = covariances[i * 3][j * 3]
                        + covariances[i * 3 + 1][j * 3 + 1] + covariances[i * 3 + 2][j * 3 + 2];
                exp_ip[j][i] = exp_ip[i][j];
            }
        }
        return exp_ip;
    }

    public double[][] _calculate_covariance_matrix(NMAResult nmaRes) throws InterruptedException {
        List<Double> eigenvalues = nmaRes.getNMAs().omegaSqToLambda(nmaRes.getNMAs().getEigenvalues());
        // Resize eigenArray
        for (int r = 0; r < 6; r++) {
            eigenvalues.remove(0);
        }

        if (Thread.currentThread().isInterrupted()) {
            // Ensure maps or any other resources are cleared or reset as needed here
            throw new InterruptedException("Thread was interrupted, computation cancelled.");
        }

        Double[] eigenArray = eigenvalues.toArray(new Double[0]);
        for (int i = 0; i < eigenArray.length; i++) {
            eigenArray[i] = 1f / (eigenArray[i] * eigenArray[i]);
        }
        double[][] eigenMatrix = new double[nmaRes.getNMACount() - 6][nmaRes.getNMACount() - 6];
        for (int jeig = 0; jeig < eigenArray.length; jeig++) {
            for (int ieig = 0; ieig < eigenArray.length; ieig++) {
                if (ieig == jeig) {
                    eigenMatrix[ieig][jeig] = eigenArray[jeig];
                } else {
                    eigenMatrix[ieig][jeig] = 0d;
                }
            }
        }

        if (Thread.currentThread().isInterrupted()) {
            // Ensure maps or any other resources are cleared or reset as needed here
            throw new InterruptedException("Thread was interrupted, computation cancelled.");
        }

        // Building modes matrix. Is vibrational??
        double[][] modesMatrix = new double[3 * nmaRes.getNMAs().getNMAList().get(0).getModeArrayList().size()][nmaRes.getNMACount() - 6];
//        int i = 2;
//        int j = 0;
//        for (NMA nm : nmaRes.getNMAs().getNMAList()) {
        final AtomicInteger i = new AtomicInteger(2);
        final AtomicInteger j = new AtomicInteger(0);
        nmaRes.getNMAs().getNMAList().stream().skip(6).limit(nmaRes.getNMACount() - 6).forEach((NMA nm) -> {
//            if (nm.getNumber() > 5) {
            for (Vector3f modeVec : nm.getModeArrayList()) {
                modesMatrix[i.intValue() - 2][j.intValue()] = modeVec.x;
                modesMatrix[i.intValue() - 1][j.intValue()] = modeVec.y;
                modesMatrix[i.intValue()][j.intValue()] = modeVec.z;
//                    i += 3;
                i.getAndAdd(3);
            }
//            }
//            j += 1;
            j.getAndAdd(1);
            i.set(2);
//        }
        });

        if (Thread.currentThread().isInterrupted()) {
            // Ensure maps or any other resources are cleared or reset as needed here
            throw new InterruptedException("Thread was interrupted, computation cancelled.");
        }

        RealMatrix modesMatrixT = MatrixUtils.createRealMatrix(modesMatrix).transpose();

        if (Thread.currentThread().isInterrupted()) {
            // Ensure maps or any other resources are cleared or reset as needed here
            throw new InterruptedException("Thread was interrupted, computation cancelled.");
        }

        RealMatrix modesMatrixR = MatrixUtils.createRealMatrix(modesMatrix);
        RealMatrix eigenMatrixR = MatrixUtils.createRealMatrix(eigenMatrix);
        RealMatrix temp_matrix = modesMatrixR.multiply(eigenMatrixR).multiply(modesMatrixT);
        return temp_matrix.getData();
    }

    public Promise<Void> computeFluctuations(@NonNull NMAResult nmaRes) {
        Structure structure = nmaRes.getStructure();

        return computeAsyncTask("Computing fluctuations for " + structure.getName(), () -> {
            try {
                compFlucts(nmaRes);
                // Ensure all fluctuation data structures are fully populated here
            } catch (Exception e) {
                LOG_NMA.error("Error during fluctuation computation for structure: " + structure.getName(), e);
                throw e;
            }
            return null;
        })
                .handle((result, ex) -> {
                    if (ex != null) {
                        LOG_NMA.error("Failed to computeFluctuations for structure: " + structure.getName(), ex);
                        setComputationState(structure, ComputationState.FAILED);

                        return Promises.failure(ex);
                    }
                    return Promises.success(result);
                })
                .thenRun(() -> {
                    // Now that computation is fully complete, set the flag and fire the event                   
                    setIsFluctuationEnabledStructMap(structure, true);

                    setFluctuationsComputationComplete(structure, true);
                    setComputationState(structure, ComputationState.COMPLETED);

                    LOG_NMA.info("Fluctuations marked as complete for structure: " + structure.getName());

                });
    }

    /*public void compFlucts(NMAResult nmaRes) throws IOException {
    Structure structure = nmaRes.getStructure();
    LOG_NMA.info("Starting fluctuation computation for structure: " + structure.getName());
    
    // Ensure mass data is loaded with retry mechanism
    int maxRetries = 3;
    for (int i = 0; i < maxRetries; i++) {
    if (nmaRes.getNMAs().getResidueMassHashMap().isEmpty()) {
    LOG_NMA.info("Loading mass data for structure: " + structure.getName() + " (Attempt " + (i + 1) + ")");
    nmaRes.getNMAs().getMassesData();
    if (!nmaRes.getNMAs().getResidueMassHashMap().isEmpty()) {
    break;
    }
    if (i == maxRetries - 1) {
    throw new IOException("Failed to load mass data for structure: " + structure.getName());
    }
    try {
    Thread.sleep(1000); // Wait before retrying
    } catch (InterruptedException e) {
    Thread.currentThread().interrupt();
    throw new IOException("Interrupted while waiting to retry mass data loading", e);
    }
    }
    }
    //waitForMassDataLoaded(structure);
    
    // Init fluctMapAllByStruct for all residues
    List<Double> eigenvalues = nmaRes.getNMAs().omegaSqToLambda(nmaRes.getNMAs().getEigenvalues());
    for (Residue res : structure.getResidues()) {
    if (res.isAminoAcid() && nmaRes.getNMAs().getComputedForChainList().contains(res.getChain().getIdentifier())) {
    getFluctMapAllByStruct(structure).put(res, 0d);
    }
    }
    
    nmaRes.getNMAs().getNMAList().stream().skip(6).forEach((NMA mode) -> {
    try {
    if (!mode.getIsVibrational()) {
    LOG_NMA.debug("Converting mode " + mode.getNumber() + " to vibrational for structure: " + structure.getName());
    mode.rawModeToVibrational();
    }
    
    if (mode.getVibrationalAtomMap() == null || mode.getVibrationalAtomMap().isEmpty()) {
    LOG_NMA.warn("Vibrational atom map is empty for mode " + mode.getNumber() + " in structure: " + structure.getName());
    return;
    }
    
    HashMap<Residue, Double> fluctResMap = new HashMap<>();
    double sum = 0d;
    for (Residue res : structure.getResidues()) {
    if (res.isAminoAcid() && nmaRes.getNMAs().getComputedForChainList().contains(res.getChain().getIdentifier()) && res.getAlphaCarbon() != null) {
    Vector3f modeVec = new Vector3f(mode.getVibrationalAtomMap().get(res.getAlphaCarbon()));
    if (modeVec != null) {
    double squaredLength = modeVec.length() * modeVec.length();
    fluctResMap.put(res, squaredLength);
    sum += squaredLength;
    
    // Compute for all Modes
    Vector3f modeVecRaw = new Vector3f(mode.getModeAtomMap().get(res.getAlphaCarbon()));
    if (modeVecRaw != null) {
    double f = getFluctMapAllByStruct(structure).getOrDefault(res, 0d);
    f += ((modeVecRaw.length() * modeVecRaw.length()) / Math.pow(eigenvalues.get(mode.getNumber()), 2));
    getFluctMapAllByStruct(structure).put(res, f);
    }
    }
    }
    }
    
    // Normalize the squared displacements
    for (Map.Entry<Residue, Double> sq_displ : fluctResMap.entrySet()) {
    double norm = 100d * sq_displ.getValue() / sum;
    fluctResMap.put(sq_displ.getKey(), norm);
    }
    getFluctMapByStruct(structure).put(mode, fluctResMap);
    } catch (IOException ex) {
    LOG_NMA.error("Error processing mode " + mode.getNumber() + " for structure " + structure.getName(), ex);
    }
    });
    
    // Compute across all modes
    Map<Residue, Double> residueMassMap = nmaRes.getNMAs().getResidueMassHashMap();
    for (Map.Entry<Residue, Double> entry : getFluctMapAllByStruct(structure).entrySet()) {
    Residue residue = entry.getKey();
    Double mass = residueMassMap.get(residue);
    if (mass != null && mass != 0) {
    double val = entry.getValue() / mass;
    getFluctMapAllByStruct(structure).put(residue, val);
    } else {
    LOG_NMA.warn("Missing or zero mass for residue " + residue + " in structure " + structure.getName());
    }
    }
    
    double temperature = nmaRes.getNMAs().getNMAList().get(0).getTemperature();
    getFluctMapAllByStruct(structure).replaceAll((k, v) -> v != null ? (v * (temperature / Math.pow(2 * Math.PI, 2))) : null);
    
    // Normalize across all modes
    double sumAll = getFluctMapAllByStruct(structure).values().stream()
    .mapToDouble(v -> v * v)
    .sum();
    
    for (Map.Entry<Residue, Double> displ : getFluctMapAllByStruct(structure).entrySet()) {
    double norm = 100d * displ.getValue() * displ.getValue() / sumAll;
    getFluctMapAllByStruct(structure).put(displ.getKey(), norm);
    }
    
    if (!getFluctMapAllByStruct(structure).isEmpty()) {
    LOG_NMA.info("Fluctuation computation completed for structure: " + structure.getName());
    getSpecificListeners(NMAFluctuationListener.class).forEach(listener -> listener.onFluctuationsComputed());
    } else {
    LOG_NMA.warn("No fluctuations computed for structure: " + structure.getName());
    }
    }*/
    public Promise<LinkedHashSet<NMAResult>> computeNormalModesAsyncForTesting(Structure structure) {
        long startTime = System.currentTimeMillis();
        Callable<LinkedHashSet<NMAResult>> computation = () -> {
            LinkedHashSet<NMAResult> resultSet = new LinkedHashSet<>();
            resultSet.add(compNormalModes(structure)); // Assume this directly computes and returns result
            long endTime = System.currentTimeMillis();
            System.out.println("[DIAGNOSTIC]: Computation for structure: " + structure.getId() + " started at: " + startTime + " and completed in " + (endTime - startTime) + "ms");
            return resultSet;
        };

        // Submit computation task and return a Promise
        return computeAsyncTask("Diagnostic Normal Modes Computation", computation);
    }

    /**
     * Gets the current computation state for a structure.
     *
     * @param structure The structure to check
     * @return The current computation state, or IDLE if no state is tracked
     */
    public LifecycleState getComputationState(Structure structure) {
        AtomicReference<LifecycleState> stateRef = normalModeComputationStates.get(structure);
        return stateRef != null ? stateRef.get() : LifecycleState.IDLE;
    }

    /**
     * Sets a progress reporter for a specific structure.
     *
     * @param structure The structure to report progress for
     * @param reporter The progress reporter callback
     */
    public void setProgressReporter(Structure structure, Consumer<ComputationProgressInfo> reporter) {
        if (structure != null && reporter != null) {
            progressReporters.put(structure, reporter);
        }
    }

    /**
     * Reports progress for a computation step.
     *
     * @param structure The structure being computed
     * @param step The current step number
     * @param totalSteps The total number of steps
     * @param message A descriptive message for this step
     */
    private void reportProgress(Structure structure, int step, int totalSteps, String message) {
        ComputationProgressInfo info = new ComputationProgressInfo(step, totalSteps, message);
        Consumer<ComputationProgressInfo> reporter = progressReporters.get(structure);
        if (reporter != null) {
            reporter.accept(info);
        }
        LOG_NMA.info(String.format("[%d/%d] %s for structure: %s",
                step, totalSteps, message, structure.getName()));
    }

    /**
     * Determines if a structure is considered "large" for computation purposes.
     *
     * @param structure The structure to check
     * @return True if it's a large structure
     */
    private boolean isLargeStructure(Structure structure) {
        return structure != null && structure.getResidueCount() > 500;
    }

    /**
     * Attempts to recover a failed computation by clearing resources.
     *
     * @param structure The structure to recover
     * @return True if recovery was attempted, false if not needed
     */
    public boolean attemptRecoveryForStructure(Structure structure) {
        AtomicReference<LifecycleState> stateRef = normalModeComputationStates.get(structure);
        if (stateRef != null && stateRef.get() == LifecycleState.FAILED) {
            LOG_NMA.info("Attempting recovery for structure: " + structure.getName());

            // Clear any remaining resources
            synchronized (activeNMAResultStructPromiseSetMap) {
                activeNMAResultStructPromiseSetMap.remove(structure);
            }

            // Reset the state
            stateRef.set(LifecycleState.IDLE);

            // Clear temporary data associated with this structure
            cleanupStructureComputationData(structure);

            return true;
        }
        return false;
    }

    /**
     * Cleans up temporary data associated with a structure's computation.
     *
     * @param structure The structure to clean up
     */
    private void cleanupStructureComputationData(Structure structure) {
        // Clear any structure-specific temporary data
        // This would depend on your specific implementation
        // Example:
        fluctuationsComputationComplete.remove(structure);
        // Any other temporary maps or data associated with the structure
    }

    /**
     * Cancels ongoing normal mode computations only for the specified
     * structures. This method is specifically designed to allow computations
     * for different structures to proceed independently.
     *
     * @param structures The structures whose computations should be canceled
     * @return true if any tasks were canceled, false otherwise
     */
    public boolean cleanupProgressMonitorsForStructures(Collection<Structure> structures) {
        if (structures == null || structures.isEmpty()) {
            return false;
        }

        boolean anyTasksCanceled = false;

        // Cancel structure-specific tasks
        for (Structure structure : structures) {
            AtomicReference<LifecycleState> stateRef = normalModeComputationStates.computeIfAbsent(
                    structure, k -> new AtomicReference<>(LifecycleState.IDLE));

            // Only cancel if the computation is running
            if (stateRef.get() == LifecycleState.RUNNING) {
                synchronized (activeNMAResultStructPromiseSetMap) {
                    Promise<LinkedHashSet<NMAResult>> existingTask = activeNMAResultStructPromiseSetMap.get(structure);
                    if (existingTask != null && !existingTask.isDone()) {
                        LOG_NMA.info("Canceling normal modes computation for structure: " + structure.getName());
                        stateRef.set(LifecycleState.CANCELING);
                        boolean canceled = existingTask.cancel(true);
                        anyTasksCanceled |= canceled;

                        if (canceled) {
                            activeNMAResultStructPromiseSetMap.remove(structure);
                            LOG_NMA.info("Canceled previous normal modes computation for structure: " + structure.getName());
                        }
                    }
                }
            }
        }

        return anyTasksCanceled;
    }

    /**
     * Computes normal modes for a structure asynchronously.
     *
     * @param structure The structure to compute normal modes for
     * @param callback Callback to execute when computation completes
     * successfully
     * @return A Promise representing the computation, or null if computation
     * couldn't be started
     */
    public Promise<LinkedHashSet<NMAResult>> computeNormalModesAsync(Structure structure, Consumer<NMAResult> callback) {
        if (structure == null) {
            LOG_NMA.warn("Cannot compute normal modes for null structure");
            return null;
        }

        // Initialize or get the state reference for this structure
        AtomicReference<LifecycleState> stateRef = normalModeComputationStates.computeIfAbsent(
                structure, k -> new AtomicReference<>(LifecycleState.IDLE));

        // For large structures, check if we need to throttle
        boolean isLarge = isLargeStructure(structure);
        if (isLarge && !largeStructureComputationLimiter.tryAcquire()) {
            LOG_NMA.info("Too many large structure computations in progress. "
                    + "Queueing computation for: " + structure.getName());
            // In a real implementation, you'd queue this for later execution
            // For now, just reject with a message
            SwingUtilities.invokeLater(() -> {
                Dialogs.showMessageDialog(
                        "Too many large structure computations in progress. Please try again later.",
                        "NMA Computation",
                        NotifyDescriptor.INFORMATION_MESSAGE
                );
            });
            return null;
        }

        synchronized (activeNMAResultStructPromiseSetMap) {
            // Check if there is already a computation in progress for this structure
            Promise<LinkedHashSet<NMAResult>> existingTask = activeNMAResultStructPromiseSetMap.get(structure);
            if (existingTask != null) {
                if (!existingTask.isDone()) {
                    // If a computation is already in progress, provide feedback and cancel it
                    LOG_NMA.info("Normal modes computation already in progress for structure "
                            + structure.getName() + ". Cancelling previous computation.");
                    stateRef.set(LifecycleState.CANCELING);
                    existingTask.cancel(true);
                    activeNMAResultStructPromiseSetMap.remove(structure);

                    // Let the user know what's happening
                    SwingUtilities.invokeLater(() -> {
                        Dialogs.showMessageDialog(
                                "Previous computation was cancelled. Starting a new computation for " + structure.getName(),
                                "NMA Computation",
                                NotifyDescriptor.INFORMATION_MESSAGE
                        );
                    });
                } else {
                    // If the previous task is done but still in the map, remove it
                    activeNMAResultStructPromiseSetMap.remove(structure);
                }
            }

            // Log the start of computation with memory information
            LOG_NMA.info("Starting normal modes computation for structure: " + structure.getName()
                    + " with " + structure.getResidueCount() + " residues. Memory - Free: "
                    + Runtime.getRuntime().freeMemory() / 1024 / 1024 + "MB, Total: "
                    + Runtime.getRuntime().totalMemory() / 1024 / 1024 + "MB");

            // Update state to running
            stateRef.set(LifecycleState.RUNNING);

            // Define the asynchronous computation as a Callable
            Callable<LinkedHashSet<NMAResult>> computation = () -> {
                LinkedHashSet<NMAResult> set = new LinkedHashSet<>();
                try {
                    long startTime = System.currentTimeMillis();
                    NMAResult result = compNormalModes(structure);
                    long endTime = System.currentTimeMillis();
                    LOG_NMA.info("Completed normal modes computation for: " + structure.getName()
                            + " in " + (endTime - startTime) + "ms");
                    set.add(result);
                } catch (Exception ex) {
                    LOG_NMA.error("Computing Normal Modes failed for structure " + structure.getName()
                            + " with exception type: " + ex.getClass().getName());

                    // Use SwingUtilities to ensure dialog is shown on EDT
                    SwingUtilities.invokeLater(() -> {
                        Dialogs.showMessageDialog("<html><body>No normal modes were found for structure " + structure.getName() + " due to one of the following reasons:"
                                + "<br />   - file content is corrupted<br />"
                                + "<br />   - computation matrix was invalid<br />"
                                + "<br />   - you chose to abort the normal mode computation<br />Please, try again.</body></html>",
                                "NMA Computation",
                                NotifyDescriptor.ERROR_MESSAGE);
                    });

                    // If the thread was interrupted, it was likely a cancellation
                    if (ex instanceof InterruptedException || Thread.currentThread().isInterrupted()) {
                        Thread.currentThread().interrupt(); // Restore the interrupted status
                        throw new CancellationException("Computation was cancelled");
                    }

                    // Rethrow to propagate the exception
                    throw ex;
                }
                return set;
            };

            // Start a new computation task using the computeAsyncTask method from AbstractController
            Promise<LinkedHashSet<NMAResult>> task = computeAsyncTask(
                    "Computing Normal Modes for " + structure.getName(), computation);

            // Store the task in the tasks map before it starts
            activeNMAResultStructPromiseSetMap.put(structure, task);

            // Add callbacks to handle the result and cleanup
            task.thenAccept(nmaResultSet -> {
                if (nmaResultSet != null && !nmaResultSet.isEmpty()) {
                    nmaResultSet.forEach(this::updateState);
                    NMAResult latestResult = nmaResultSet.iterator().next();
                    latestCompletedNMAResultMap.put(structure, latestResult);

                    // Ensure callback happens on EDT
                    SwingUtilities.invokeLater(() -> {
                        try {
                            callback.accept(latestResult);
                        } catch (Exception ex) {
                            LOG_NMA.error("Error in completion callback for structure "
                                    + structure.getName() + ": " + ex.getMessage());
                        }
                    });
                }
            }).whenComplete((result, error) -> {
                // Release the semaphore for large structures
                if (isLarge) {
                    largeStructureComputationLimiter.release();
                }

                // Ensure the task is removed from the map
                synchronized (activeNMAResultStructPromiseSetMap) {
                    // Only remove if it's still the same task (not a new one)
                    if (activeNMAResultStructPromiseSetMap.get(structure) == task) {
                        activeNMAResultStructPromiseSetMap.remove(structure);
                    }
                }

                // Remove the progress reporter
                progressReporters.remove(structure);

                // Update the computation state based on the outcome
                if (error != null) {
                    if (error instanceof CancellationException
                            || (error instanceof CompletionException
                            && error.getCause() instanceof CancellationException)) {
                        // This is an expected cancellation
                        stateRef.set(LifecycleState.IDLE);
                        LOG_NMA.info("Normal modes computation cancelled for structure " + structure.getName());
                    } else {
                        // This is an unexpected error
                        stateRef.set(LifecycleState.FAILED);
                        LOG_NMA.error("Error computing normal modes for structure " + structure.getName()
                                + ": " + error.getMessage());
                    }
                } else {
                    stateRef.set(LifecycleState.COMPLETED);
                    LOG_NMA.info("Normal modes computation completed successfully for structure "
                            + structure.getName());
                }

                // Log memory after computation
                LOG_NMA.info("Memory after computation - Free: "
                        + Runtime.getRuntime().freeMemory() / 1024 / 1024 + "MB, Total: "
                        + Runtime.getRuntime().totalMemory() / 1024 / 1024 + "MB");
            });

            return task;
        }
    }

    public void loadNormalModesAsync(Structure structure, File file, Consumer<NMAResult> callback) {
        // Check if there is already a computation in progress for this structure
        Promise<LinkedHashSet<NMAResult>> existingTask = activeNMAResultStructPromiseSetMap.get(structure);
        if (existingTask != null && !existingTask.isDone()) {
            // If a computation is already in progress, do nothing
            return;
        }

        // Reset Id generators regarding NMA related classes
        //resetNMAResultIdGenerator();
        //resetNMAsIdGenerator();
        //resetNMAIdGenerator();
        // Define the asynchronous computation as a Callable
        Callable<LinkedHashSet<NMAResult>> computation = () -> {
            NMAResult nmaRes = loadFile(structure, file);
            LinkedHashSet<NMAResult> set = new LinkedHashSet<>();
            if (nmaRes != null) {
                set.add(nmaRes);
            }
            return set; // Always return a set, even if it's empty
        };

        // Start a new computation task using the computeAsyncTask method from AbstractController
        Promise<LinkedHashSet<NMAResult>> task = computeAsyncTask("Loading Normal Modes", computation);

        task.thenAccept(nmaResultSet -> {
            if (nmaResultSet != null && !nmaResultSet.isEmpty()) {
                LOG_NMA.info("NMA Result set loaded for structure: " + structure.getName());
                nmaResultSet.forEach(this::updateState);
                NMAResult latestResult = nmaResultSet.iterator().next(); // Assuming the latest result is the next one
                latestCompletedNMAResultMap.put(structure, latestResult);
                // Safely call the callback on the Event Dispatch Thread with the result
                SwingUtilities.invokeLater(() -> callback.accept(latestResult));
            } else {
                LOG_NMA.warn("Failed to load NMA Result for structure: " + structure.getName());
                // If loading failed (set is empty or null), still call the callback to indicate failure
                // This ensures that the GUI is re-enabled even in case of failure
                SwingUtilities.invokeLater(() -> callback.accept(null));
            }
        });

        // Store the task in the tasks map
        activeNMAResultStructPromiseSetMap.put(structure, task);
    }

    public Promise<Void> minimizeNormalModes(Structure struct) {
        ListenableRunnable runnable;
        runnable = new ListenableRunnable(1) {
            @Override
            public void run() throws InterruptedException, IncompleteDataException, IOException {
                int structCpt = struct.getSnapshotCount();
                List<List<Vector3f>> structSnapshotList = new ArrayList<>();
                for (int i = 0; i < structCpt; i++) {
                    structSnapshotList.add(struct.getAtomPositions().getSnapshot(i));
                }
                miniNormalModeAllSnaps(struct, structSnapshotList);
            }
        };
        // TODO replace with runAsyncTask or change result type
        return computeAsyncTask(
                "Minimize strucutre following normal modes.", runnable)
                .thenApply(r -> null);
    }

    public Map<Atom, Vector3f> miniNormalModeAtomMap(Structure struct, Map<Atom, Vector3f> currSnapshotAtomMap) throws IOException, IncompleteDataException {
        int snapId = getActiveInitialStructureSnapshotIdByStruct(struct);
        Map<Atom, Vector3f> allAtomSnapshot_ref = getInitialPositionMapByStruct(struct, snapId).get(struct);
        List<Chain> activeChains = new ArrayList<>(struct.getChains(new HashSet(getTempComputedForChainListByStruct(struct))));
        List<Atom> CAs_refSortedAtomList = allAtomSnapshot_ref.entrySet().stream()
                .filter(f -> f.getKey().isAlphaCarbon()
                && f.getKey().getResidue().isAminoAcid()
                && activeChains.contains(f.getKey().getChain()))
                .sorted((e1, e2) -> e1.getKey().compareTo(e2.getKey())) // custom Comparator 
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
        List<Vector3f> CAs_refSortedVecList = CAs_refSortedAtomList.stream().map(a -> a.getPosition(snapId)).collect(Collectors.toList());
        List<Vector3f> currSnapshotVecList = currSnapshotAtomMap.entrySet().stream()
                .sorted((e1, e2) -> e1.getKey().compareTo(e2.getKey())) // custom Comparator 
                .map(Map.Entry::getValue)
                .collect(Collectors.toList());

        if (ks != null) {
            ArrayList<Vector3f> caAtomVectorList = new ArrayList<>(currSnapshotVecList);
            // TODO build_g introduces error
            double[] g = build_g(caAtomVectorList, CAs_refSortedVecList, ks);
            double[][] gProj = build_gProj(struct, g, myEigenVectorsNOSlice);

            double[] hNR = build_hNR(gProj, myEigenVectorsNOSlice, myEigenValuesNOSlice);

            return zipToMap(CAs_refSortedAtomList, projectStructure(CAs_refSortedVecList, hNR));
        }
        return null;
    }

    public <K, V> Map<K, V> zipToMap(List<K> keys, List<V> values) {
        Iterator<K> keyIter = keys.iterator();
        Iterator<V> valIter = values.iterator();

        if (keys.size() != values.size()) {
            return IntStream.range(0, keys.size())
                    .boxed()
                    .collect(Collectors.toMap(_i -> keyIter.next(), _i -> valIter.next(), (x, y) -> y, LinkedHashMap::new));
        } else {
            return IntStream.range(0, keys.size())
                    .boxed()
                    .collect(Collectors.toMap(_i -> keyIter.next(), _i -> valIter.next(), (x, y) -> y, LinkedHashMap::new));
        }
    }

    public List<Vector3f> miniNormalModeCurrSnap(Structure struct, List<Vector3f> currSnapshotList, boolean isOnlyCA) throws IOException, IncompleteDataException {
        Map<Atom, Vector3f> allAtomSnapshot_ref = getInitialPositionMapByStruct(struct, getActiveInitialStructureSnapshotIdByStruct(struct)).get(struct);
        List<Chain> activeChains = new ArrayList<>(struct.getChains(new HashSet(getTempComputedForChainListByStruct(struct))));
        List<Vector3f> CAs_refSortedList = allAtomSnapshot_ref.entrySet().stream()
                .filter(f -> f.getKey().isAlphaCarbon()
                && f.getKey().getResidue().isAminoAcid()
                && activeChains.contains(f.getKey().getChain()))
                .sorted((e1, e2) -> e1.getKey().compareTo(e2.getKey())) // custom Comparator
                .map(Map.Entry::getValue)
                .collect(Collectors.toList());
        List<Vector3f> filterCurrSnapshotList = null;
        if (!isOnlyCA) {
            List<Integer> indicesCa = new ArrayList<>();
            List<Atom> listAllAtomsRef = allAtomSnapshot_ref.entrySet().stream()
                    .filter(f -> f.getKey().getResidue().isAminoAcid()
                    && activeChains.contains(f.getKey().getChain()))
                    .map(Map.Entry::getKey)
                    .collect(Collectors.toList());
            int atomCpt = 0;
            for (Atom atom : listAllAtomsRef) {
                if (atom.isAlphaCarbon()) {
                    indicesCa.add(atomCpt);
                }
                atomCpt++;
            }
            //.mapToObj(i -> names[i])
            //.collect(Collectors.toList());
            filterCurrSnapshotList = indicesCa.stream()
                    .map(currSnapshotList::get)
                    .collect(Collectors.toList());
        } else {
            filterCurrSnapshotList = currSnapshotList;
        }

        if (ks != null) {
            double[] g = build_g(filterCurrSnapshotList, CAs_refSortedList, ks);
            double[][] gProj = build_gProj(struct, g, myEigenVectorsNOSlice);

            double[] hNR = build_hNR(gProj, myEigenVectorsNOSlice, myEigenValuesNOSlice);

            return projectStructure(currSnapshotList, hNR);
        }
        return null;
    }

    public List<List<Vector3f>> miniNormalModeAllSnaps(Structure struct, List<List<Vector3f>> currSnapshotList) throws IOException, IncompleteDataException {
        //int structCpt = struct.getSnapshotCount();
        List<List<Vector3f>> newSnapshotList = new ArrayList<>();
        int structCpt = currSnapshotList.size();
        for (int i = 0; i < structCpt; i++) {
            //List<Vector3f> currentCaModeDeformed = struct.getAtomPositions().getSnapshot(i);
            //Map<Atom, Vector3f> currentCaModeDeformed = modeTraj.getCurrSnapMapBySnapId().get(i + 1);
            List<Vector3f> currentCaModeDeformedSortedList = currSnapshotList.get(i);
            // TODO: Ensure atom order!
            /*List<Vector3f> currentCaModeDeformedSortedList = currentCaModeDeformed.entrySet().stream()
                    //.sorted(Comparator.comparing(Map.Entry::getKey::getSerilaNumber))
                    .sorted((e1, e2) -> e1.getKey().compareTo(e2.getKey())) // custom Comparator
                    .map(Map.Entry::getValue)
                    .collect(Collectors.toList());*/
            Map<Atom, Vector3f> CAs_ref = getInitialPositionMapByStruct(struct, getActiveInitialStructureSnapshotIdByStruct(struct)).get(struct);
            // TODO: Ensure atom order!
            List<Vector3f> CAs_refSortedList = CAs_ref.entrySet().stream()
                    //.sorted(Comparator.comparing(Map.Entry::getKey::getSerilaNumber))
                    .sorted((e1, e2) -> e1.getKey().compareTo(e2.getKey())) // custom Comparator
                    .map(Map.Entry::getValue)
                    .collect(Collectors.toList());
            if (ks != null) {
                double[] g = build_g(currentCaModeDeformedSortedList, CAs_refSortedList, ks);
                double[][] gProj = build_gProj(struct, g, myEigenVectorsNOSlice);

                double[] hNR = build_hNR(gProj, myEigenVectorsNOSlice, myEigenValuesNOSlice);

                newSnapshotList.add(projectStructure(currentCaModeDeformedSortedList, hNR));
            }
        }
        return newSnapshotList;
    }

    public List<Vector3f> projectStructure(List<Vector3f> currentCaModeDeformed, double[] hNR) {
        double[] hNRnm = MultiplyArrayByScalar(hNR, 10d);

        List<Vector3f> newCAs = new ArrayList<>();
        for (int i = 0; i < currentCaModeDeformed.size(); i++) {
            // TODO: Verify the size oh hNR, is it xyz and vertical?
            Vector3f newVec = new Vector3f((float) (currentCaModeDeformed.get(i).x + hNRnm[i]),
                    (float) (currentCaModeDeformed.get(i).y + hNRnm[i]),
                    (float) (currentCaModeDeformed.get(i).z + hNRnm[i]));
            newCAs.add(newVec);
        }

        // rewrite_pdb
        return newCAs;
    }

    public double[] build_hNR(double[][] gProj, double[][] eVectorsSlice, double[] eValuesSlice) throws IOException {
        double[][] gProjVe = new double[eVectorsSlice.length][eVectorsSlice[0].length - 6];
        double[] gProjVeSum = null;
        for (int j = 6; j < eVectorsSlice[0].length; j++) {
            SetColumnArray(gProjVe, DivideArrayByScalar(MultiplyArrays(GetColumn(gProj, j - 6), GetColumn(eVectorsSlice, j)), eValuesSlice[j]), j - 6);
        }
        gProjVeSum = MultiplyArrayByScalar(RowSumArray(gProjVe), -1d);
        return gProjVeSum;
    }

    public static double[] ColumnSumArray(double[][] array) {
        int size = array[0].length;
        double temp[] = new double[size];
        for (int i = 0; i < array.length; i++) {
            for (int j = 0; j < array[i].length; j++) {
                temp[j] += array[i][j];
            }
        }
        return temp;
    }

    public static double[] RowSumArray(double[][] array) {
        int size = array.length;
        double temp[] = new double[size];
        for (int i = 0; i < array.length; i++) {
            for (int j = 0; j < array[i].length; j++) {
                temp[i] += array[i][j];
            }
        }
        return temp;
    }

    public static double[] MultiplyArrays(double[] array1, double[] array2) {
        double[] g = new double[array1.length];
        for (int i = 0; i < array1.length; i++) {
            g[i] = array1[i] * array2[i];
        }
        return g;
    }

    public static double[] DivideArrayByScalar(double[] array1, double scalar) {
        double[] g = new double[array1.length];
        for (int i = 0; i < array1.length; i++) {
            g[i] = array1[i] / scalar;
        }
        return g;
    }

    public static double[] MultiplyArrayByScalar(double[] array1, double scalar) {
        double[] g = new double[array1.length];
        for (int i = 0; i < array1.length; i++) {
            g[i] = array1[i] * scalar;
        }
        return g;
    }

    public static double[][] Multiply2DArrayByScalar(double[][] array1, double scalar) {
        double[][] g = new double[array1.length][array1.length];
        for (int i = 0; i < array1.length; i++) {
            for (int j = 0; j < array1.length; j++) {
                g[i][j] = array1[i][j] * scalar;
            }
        }
        return g;
    }

    public double[][] build_gProj(Structure structure, double[] g, double[][] eVectorsSlice) throws IOException {
        double[][] gProj = new double[eVectorsSlice.length][eVectorsSlice[0].length - 6];
        List<Residue> orderedResidues = structure.getAminoAcidResidues()
                .stream().filter(r -> !r.isEmpty() && !r.isSolvent()).collect(Collectors.toList()); // Assuming this returns residues in the correct order
        Map<Residue, Double> massMap = getMassesDataByStruct(structure);

        if (massMap != null && orderedResidues != null) {
            double[] myWeightValuesArray = new double[orderedResidues.size()];

            for (int i = 0; i < orderedResidues.size(); i++) {
                Residue residue = orderedResidues.get(i);
                Double mass = massMap.get(residue);
                if (mass != null) {
                    // Compute the square root of the mass to get the weight
                    myWeightValuesArray[i] = Math.sqrt(mass);
                } else {
                    // Handle the case where a residue does not have a mass in the map, if necessary
                    myWeightValuesArray[i] = 0; // or throw an exception
                }
            }

            int m = 0;
            double[] myWeightValuesArray3 = new double[myWeightValuesArray.length * 3];
            for (int k = 0; k < myWeightValuesArray.length; k++) {
                for (int j = 0; j < 3; j++) {
                    myWeightValuesArray3[m++] = myWeightValuesArray[k];
                }
            }

            // TODO: ERROR would be in mass normalizing g
            double[] gMassNormalized = _mass_weight_normalize_array(g, myWeightValuesArray3);
            for (int j = 6; j < eVectorsSlice[0].length; j++) {
                double[] mode = _mass_weight_normalize_array(GetColumn(eVectorsSlice, j), myWeightValuesArray3);
                double massWeightedDotProduct = _mass_weighted_dot_product_other(mode, gMassNormalized, myWeightValuesArray3);
                SetScalarColumnArray(gProj, massWeightedDotProduct, j - 6);
            }
        }

        return gProj;
    }

    public static void SetColumnArray(double[][] array, double[] inputArray, int index) {
        for (int i = 0; i < array[0].length; i++) {
            array[i][index] = inputArray[i];
        }
    }

    public static void SetScalarColumnArray(double[][] array, double inputScalar, int index) {
        for (int i = 0; i < array[0].length; i++) {
            array[i][index] = inputScalar;
        }
    }

    public static double[] GetColumn(double[][] array, int index) {
        double[] column = new double[array[0].length];
        for (int i = 0; i < column.length; i++) {
            column[i] = array[i][index];
        }
        return column;
    }

    public static double _mass_weighted_dot_product(double[] g, double[] myWeightValuesArray) {
        double[] g_weight = new double[g.length];
        for (int i = 0; i < g.length; i++) {
            g_weight[i] = g[i] * g[i] * myWeightValuesArray[i];
        }
        double[] g_weight_flatten = flatten(g_weight);
        double massWeightedDotProduct = _addReduce(ArrayUtils.toObject(g_weight_flatten));
        return massWeightedDotProduct;
    }

    public static double _mass_weighted_dot_product_other(double[] array, double[] other, double[] myWeightValuesArray) {
        double[] array_weight = new double[array.length];
        for (int i = 0; i < array.length; i++) {
            array_weight[i] = array[i] * other[i] * myWeightValuesArray[i];
        }
        //double[] array_weight_flatten = flatten(array_weight);
        double massWeightedDotProduct = _addReduce(ArrayUtils.toObject(array_weight));
        return massWeightedDotProduct;
    }

    public static double[] _mass_weight_normalize_array(double[] g, double[] myWeightValuesArray) {
        double[] g_weight_norm = new double[g.length];

        // Mass weighted vector dot product
        double massWeightedDotProduct = _mass_weighted_dot_product(g, myWeightValuesArray);

        float mwDotProduct = (float) Math.sqrt(massWeightedDotProduct);
        // Mass weighted normalize vector
        for (int i = 0; i < g.length; i++) {
            g_weight_norm[i] = g[i] / mwDotProduct;
        }
        return g_weight_norm;
    }

    static double _addReduce(Double[] arr) {
        PriorityQueue<Double> priorityQueue = new PriorityQueue<>(Arrays.asList(arr));
        double sum = priorityQueue.poll();
        while (!priorityQueue.isEmpty()) {
            double currentElement = priorityQueue.poll();
            if (currentElement < sum) {
                priorityQueue.add(sum);
                sum = currentElement;
            } else {
                sum += currentElement;
                continue;
            }

            sum += priorityQueue.poll();
        }

        return sum;
    }

    public double[] build_g(List<Vector3f> currentCaModeDeformedSortedList, List<Vector3f> CAs_refSortedList, double[][] kconsts) {
        double[][] r = new double[currentCaModeDeformedSortedList.size()][3];
        double[][] rBDdouble = new double[currentCaModeDeformedSortedList.size()][3];
        double[][] kconstsBDdouble = new double[kconsts.length][kconsts[0].length];

        int i = 0;

        //for (Entry<Atom, Vector3f> entry : currentCaModeDeformed.entrySet()) {
        //if (CAs_ref.containsKey(entry.getKey())) {
        for (Vector3f entryVec : currentCaModeDeformedSortedList) {
            Vector3f newVec = new Vector3f(entryVec);
            Vector3f newVecCAref = new Vector3f(CAs_refSortedList.get(i));
            newVec.scale(1.0f / 10.0f);
            newVecCAref.scale(1.0f / 10.0f);
            newVec.sub(newVecCAref);
            r[i][0] = newVec.x;
            r[i][1] = newVec.y;
            r[i][2] = newVec.z;

            rBDdouble[i][0] = BigDecimal.valueOf(newVec.x).setScale(9, BigDecimal.ROUND_HALF_UP).doubleValue();
            rBDdouble[i][1] = BigDecimal.valueOf(newVec.y).setScale(9, BigDecimal.ROUND_HALF_UP).doubleValue();
            rBDdouble[i][2] = BigDecimal.valueOf(newVec.z).setScale(9, BigDecimal.ROUND_HALF_UP).doubleValue();

            i++;
            //}
        }

        for (int k = 0; k < kconsts.length; k++) {
            for (int l = 0; l < kconsts[0].length; l++) {
                kconstsBDdouble[k][l] = BigDecimal.valueOf(kconsts[k][l]).setScale(9, BigDecimal.ROUND_HALF_UP).doubleValue();
            }
        }

        // TODO pain point here!
        RealMatrix realMatR = MatrixUtils.createRealMatrix(r);
        RealMatrix realMatKs = MatrixUtils.createRealMatrix(kconsts);
        RealMatrix g = realMatKs.multiply(realMatR);
        double[][] g_data = g.getData();

        // 9 significative numbers refactoring
        RealMatrix realMatRBDdouble = MatrixUtils.createRealMatrix(rBDdouble);
        RealMatrix realMatKsBDdouble = MatrixUtils.createRealMatrix(kconstsBDdouble);
        RealMatrix gBDdouble = realMatKsBDdouble.multiply(realMatRBDdouble);
        double[][] g_dataBDdouble = gBDdouble.getData();

        // OjAlgo refactoring      
        Primitive64Store mtrxR = Primitive64Store.FACTORY.columns(r);
        Primitive64Store mtrxKs = Primitive64Store.FACTORY.columns(kconsts);
        MatrixStore<Double> mtrxG = mtrxKs.multiply(mtrxR);
        double[][] mtrxG_data = mtrxG.toRawCopy2D();

        Primitive64Store mtrxRBDdouble = Primitive64Store.FACTORY.columns(rBDdouble);
        Primitive64Store mtrxKsBDdouble = Primitive64Store.FACTORY.columns(kconstsBDdouble);
        MatrixStore<Double> mtrxGBDdouble = mtrxKsBDdouble.multiply(mtrxRBDdouble);
        double[][] mtrxG_dataBDdouble = mtrxGBDdouble.toRawCopy2D();

        double[] ojAlgoG_ravel = flatten(mtrxG_data);

        double[] g_ravel = flatten(g_data);
        return ojAlgoG_ravel;
    }

    static void flatten(Object object, List<Double> list) {
        if (object.getClass().isArray()) {
            for (int i = 0; i < Array.getLength(object); ++i) {
                flatten(Array.get(object, i), list);
            }
        } else {
            list.add((double) object);
        }
    }

    static double[] flatten(Object object) {
        List<Double> list = new ArrayList<>();
        flatten(object, list);
        int size = list.size();
        double[] result = new double[size];
        for (int i = 0; i < size; ++i) {
            result[i] = list.get(i);
        }
        return result;
    }

    /**
     * Computes normal modes for a structure.
     *
     * @param selectedStructure The structure to compute normal modes for
     * @return The computed NMAResult
     * @throws IOException If an I/O error occurs
     * @throws IncompleteDataException If the computation data is incomplete
     * @throws InterruptedException If the computation is interrupted
     * @throws NotStrictlyPositiveException If a matrix is not strictly positive
     * definite
     */
    /**
     * Modified compNormalModes method with progress reporting
     */
    public NMAResult compNormalModes(Structure selectedStructure) throws Exception {
        // Create a context specific to this computation
        NMAComputationContext context = new NMAComputationContext(selectedStructure);
        LOG_NMA.info("Created computation context for structure: " + selectedStructure.getName());

        try {
            // Step 1: Filter and prepare alpha carbon atoms
            reportProgress(selectedStructure, 1, PROGRESS_STEPS, "Preparing alpha carbon atoms");
            List<String> activeChains = getActiveChainCompSelectionByStruct(selectedStructure);
            List<Atom> caAtomListFilter = getStructureCAlphaAtomsByChainString(
                    activeChains, getStructureAllAtoms(selectedStructure));

            if (caAtomListFilter == null || caAtomListFilter.isEmpty()) {
                throw new IllegalStateException("No alpha carbon atoms found for structure: "
                        + selectedStructure.getName());
            }

            LOG_NMA.info("Found " + caAtomListFilter.size() + " alpha carbon atoms for structure: "
                    + selectedStructure.getName());
            context.putData("caAtomCount", caAtomListFilter.size());

            if (caAtomListFilter.size() >= 1000) {
                int reply = JOptionPane.showConfirmDialog(null,
                        "<html><body>The computation of the normal modes for structure " + selectedStructure
                        + " exceeds 1000 residues, it might take some time. Would you like to continue?</body></html>",
                        "NMA Computation",
                        JOptionPane.YES_NO_OPTION);
                if (reply == JOptionPane.NO_OPTION) {
                    throw new InterruptedException("Thread was interrupted, exiting gracefully...");
                }
            }

            int activeInitialIndex = getActiveInitialStructureSnapshotIdByStruct(selectedStructure);
            List<Vector3f> caAtomVecList = caAtomListFilter.stream()
                    .map(a -> new Vector3f(a.getPosition(activeInitialIndex)))
                    .collect(Collectors.toList());

            checkInterruption();

            // Scale vectors
            caAtomVecList.forEach(v -> v.scale(1.0f / 10.0f));

            // Step 2: Compute distance matrix
            reportProgress(selectedStructure, 2, PROGRESS_STEPS, "Computing distance matrix");
            double[][] diss = cdist(caAtomVecList);
            LOG_NMA.info("Computed distance matrix for structure: " + selectedStructure.getName());

            // Step 3: Compute force constants
            reportProgress(selectedStructure, 3, PROGRESS_STEPS, "Computing force constants");
            double[][] ks = konradForceCons(diss);
            context.setKs(ks);
            LOG_NMA.info("Computed force constants for structure: " + selectedStructure.getName());

            checkInterruption();

            // Step 4: Build Hessian matrix and perform eigenvalue decomposition
            reportProgress(selectedStructure, 4, PROGRESS_STEPS, "Building Hessian matrix");
            RealMatrix h;
            try {
                h = buildH(selectedStructure, caAtomListFilter, caAtomVecList, context.getKs(), diss);
                LOG_NMA.info("Built Hessian matrix for structure: " + selectedStructure.getName());
            } catch (NotStrictlyPositiveException e) {
                LOG_NMA.error("Not strictly positive matrix for structure: " + selectedStructure.getName(), e);
                throw e;
            }

            Primitive64Store mtrxA = Primitive64Store.FACTORY.columns(h.getData());

            // Eigenvalue decomposition
            Eigenvalue.Generalised<Double> generalisedEvD = Eigenvalue.PRIMITIVE.makeGeneralised(mtrxA);
            generalisedEvD.decompose(mtrxA);
            LOG_NMA.info("Completed eigenvalue decomposition for structure: " + selectedStructure.getName());

            checkInterruption();

            // Process eigenvectors and eigenvalues
            MatrixStore<Double> mtrxV = generalisedEvD.getV();
            double[][] myEigenVectors = mtrxV.toRawCopy2D();

            // Revert rows of eigenvector 2d array
            for (int i = 0; i < myEigenVectors.length; i++) {
                ArrayUtils.reverse(myEigenVectors[i]);
            }

            checkInterruption();

            // Process eigenvalues
            MatrixStore<Double> mtrxD = generalisedEvD.getD();
            double[] myEigenValues = mtrxD.sliceDiagonal().toRawCopy1D();
            ArrayUtils.reverse(myEigenValues);

            // Store in context instead of class variables
            context.setEigenVectorsNOSlice(Arrays.copyOfRange(myEigenVectors, 0, myEigenVectors.length));
            context.setEigenValuesNOSlice(Arrays.copyOfRange(myEigenValues, 0, myEigenValues.length));
            LOG_NMA.info("Stored eigenvectors and eigenvalues in context for structure: "
                    + selectedStructure.getName());

            checkInterruption();

            // Step 5: Create NMA result object and initialize modes
            reportProgress(selectedStructure, 5, PROGRESS_STEPS, "Creating NMA objects");
            NMAResult nmaResult = new NMAResult(generateNMAResultId(), selectedStructure);
            nmaResult.setIsComputed(true);
            nmaResult.setNMAs(new NMAs(generateNMAsId(), nmaResult, ModeType.COMPUTED));

            // Set eigenvalues
            Double[] doubleArray = ArrayUtils.toObject(context.getEigenValuesNOSlice());
            List<Double> listVal = Arrays.asList(doubleArray);
            nmaResult.getNMAs().setEigenvalues(new ArrayList<>(listVal));

            // Create NMA objects
            ArrayList<NMA> modeList = new ArrayList<>();
            for (int cpt = 0; cpt < nmaResult.getNMAs().getEigenvaluesLen(); cpt++) {
                NMA t = new NMA(generateNMAId(), cpt, nmaResult.getNMAs());
                nmaResult.getNMAs().add(t);
                modeList.add(t);
            }
            LOG_NMA.info("Created " + modeList.size() + " NMA objects for structure: "
                    + selectedStructure.getName());

            // Set amino acid letters
            List<String> r = new ArrayList<>();
            List<Residue> residues = selectedStructure.getResidues();
            for (int g = 0; g < residues.size(); g++) {
                if (residues.get(g).isAminoAcid() && !residues.get(g).isSolvent()) {
                    r.add(String.format("%s.%s%d", residues.get(g).getChain().getIdentifier(),
                            StringUtils.capitalize(residues.get(g).getIdentifier().toLowerCase()),
                            residues.get(g).getSequenceNumber()) + " ");
                }
            }
            nmaResult.getNMAs().setAaLetters(r);

            checkInterruption();

            // Log the dimensions for debugging
            LOG_NMA.info("Eigenvector matrix dimensions for structure " + selectedStructure.getName() + ": "
                    + context.getEigenVectorsNOSlice().length + " rows, "
                    + context.getEigenVectorsNOSlice()[0].length + " columns");
            LOG_NMA.info("Alpha carbon count for structure " + selectedStructure.getName() + ": "
                    + caAtomListFilter.size());

            // Initialize each mode with eigenvectors
            final double[][] finalEigenVectors = context.getEigenVectorsNOSlice();
            nmaResult.getNMAs().getNMAList().forEach((mode) -> {
                try {
                    mode.initModeAtomMapFromVectors(finalEigenVectors, caAtomListFilter);
                } catch (Exception e) {
                    LOG_NMA.error("Error initializing mode " + mode.getNumber() + " for structure "
                            + selectedStructure.getName() + ": " + e.getMessage());
                    throw new RuntimeException("Error initializing mode: " + e.getMessage(), e);
                }
            });
            LOG_NMA.info("Initialized mode atom maps for structure: " + selectedStructure.getName());

            // Set the chains for which the modes have initially been computed
            List<String> chainList = nmaResult.getNMAs().getNMAList().get(0).getModeAtomMap().entrySet()
                    .stream().map(x -> x.getKey().getChain().getIdentifier())
                    .collect(Collectors.toList());
            setTempComputedForChainListByStruct(nmaResult.getStructure(), chainList);
            Set<String> set = new HashSet<>(getTempComputedForChainListByStruct(nmaResult.getStructure()));
            getTempComputedForChainListByStruct(nmaResult.getStructure()).clear();
            getTempComputedForChainListByStruct(nmaResult.getStructure()).addAll(set);

            List<String> computedForChains = getTempComputedForChainListByStruct(nmaResult.getStructure());

            getAsyncStateHandler().signalStateChange();

            // Update the state
            GUIState updatedState = getGuiStateByStruct(nmaResult.getStructure())
                    .withComputedForChains(computedForChains);
            setGuiStateByStruct(updatedState, nmaResult.getStructure());

            nmaResult.getNMAs().setComputedForChainList(computedForChains);
            getComputedForChainFileListMap().put(new File(nmaResult.getStructure().getName()), chainList);

            // Update the state
            GUIState updatedStateAllAvailableModeList = getGuiStateByStruct(nmaResult.getStructure())
                    .withAllAvailableModeList(modeList
                            .stream()
                            .filter(NMA.class::isInstance)
                            .filter(p -> p.getNumber() > 5)
                            .map(NMA.class::cast)
                            .collect(Collectors.toList())
                    );
            setGuiStateByStruct(updatedStateAllAvailableModeList, nmaResult.getStructure());

            getAsyncStateHandler().signalStateStable();

            setNmaListByStruct(nmaResult.getStructure(), modeList);
            LOG_NMA.info("Successfully completed normal mode computation for structure: "
                    + selectedStructure.getName());

            return nmaResult;
        } finally {
            // Clean up the context once completed
            if (context != null) {
                LOG_NMA.info("Starting cleanup for structure: " + selectedStructure.getName());
                context.cleanup();

                // Add explicit hints to the garbage collector for large computations
                if (selectedStructure.getResidueCount() > 500) {
                    System.gc(); // Request garbage collection for very large structures
                }
                LOG_NMA.info("Completed cleanup for structure: " + selectedStructure.getName());
            }
        }
    }

    /**
     * Checks if a computation is in progress for the specified structure.
     *
     * @param structure The structure to check
     * @return true if a computation is in progress, false otherwise
     */
    public boolean isComputationInProgress(Structure structure) {
        Promise<LinkedHashSet<NMAResult>> existingTask = activeNMAResultStructPromiseSetMap.get(structure);
        return existingTask != null && !existingTask.isDone();
    }

    /**
     * Cancels the computation for the specified structure if it is in progress.
     *
     * @param structure The structure to cancel computation for
     * @return true if the computation was cancelled, false otherwise
     */
    public boolean cancelComputationForStructure(Structure structure) {
        Promise<LinkedHashSet<NMAResult>> existingTask = activeNMAResultStructPromiseSetMap.get(structure);
        if (existingTask != null && !existingTask.isDone()) {
            boolean wasCancelled = existingTask.cancel(true);
            if (wasCancelled) {
                LOG_NMA.info("Successfully cancelled computation for: " + structure.getName());
                activeNMAResultStructPromiseSetMap.remove(structure);
            }
            return wasCancelled;
        }
        return false;
    }

    public void updateState(NMAResult nmaResult) {
        Structure structure = nmaResult.getStructure();

        Promise<LinkedHashSet<NMAResult>> existingTasks = activeNMAResultStructPromiseSetMap.get(structure);
        if (existingTasks != null && !existingTasks.isDone()) {
            Dialogs.showMessageDialog("<html><body>A computation is still ongoing for structure " + structure + ". Ignoring update request.</body></html>",
                    "NMA Computation",
                    NotifyDescriptor.ERROR_MESSAGE);
            LOG_NMA.warn("A computation is still ongoing for structure " + structure + ". Ignoring update request.");
            return;
        }

        addToActiveNMAResult(structure, nmaResult);
        fireNMAResultAddedEvent(structure, nmaResult);

        StatusDisplayer.getDefault().setStatusText("Normal Mode loading for structure " + structure + " finished successfully.");
    }

    public void addToActiveNMAResult(@NonNull Structure struct, @NonNull NMAResult nmaResult) {
        // Check if there's already an ongoing or completed computation for the given structure
        Promise<LinkedHashSet<NMAResult>> existingPromise = activeNMAResultStructPromiseSetMap.get(struct);

        if (existingPromise != null) {
            // If there's an existing computation, add the new result to it once it's done
            existingPromise.thenAcceptAsync(set -> {
                synchronized (set) {
                    set.add(nmaResult);

                    // Enforce memory limit if necessary
                    while (set.size() > MAX_HISTORY_SIZE) {
                        Iterator<NMAResult> iterator = set.iterator();
                        iterator.next(); // skip the first (newest) entry
                        iterator.remove(); // remove the second (oldest) entry
                    }
                }
            });
        } else {
            // If there's no computation for this structure, create a new set and wrap it in a new Promise
            LinkedHashSet<NMAResult> newSet = new LinkedHashSet<>();
            newSet.add(nmaResult);
            // Since Promise does not have a direct way to create a completed promise,
            // we use a workaround by immediately completing a new async task
            Callable<LinkedHashSet<NMAResult>> callable = () -> newSet;
            Promise<LinkedHashSet<NMAResult>> newPromise = computeAsyncTask("Creating NMAResult Set", callable);
            activeNMAResultStructPromiseSetMap.put(struct, newPromise);
        }
    }

    public void loadNMAinNMAResultNMAs(NMAResult nmaResult, List<Double> myEigenValues, double[][] myEigenVec) {
        int num_line = 0;
        for (int line_cpt = 0; line_cpt < myEigenVec.length; line_cpt++) {
            for (int j = 0; j < myEigenVec.length; j++) {
                switch (num_line) {
                    case 1:
                        // set X for the objects Vec3f
                        int resCptX = (int) (line_cpt / 3);

                        NMA nX = nmaResult.getNMAs().getNMAList().get(j);
                        nX.setX(resCptX, (float) myEigenVec[resCptX][j]);

                        break;
                    case 2:
                        int resCptY = (int) (line_cpt / 3);

                        NMA nY = nmaResult.getNMAs().getNMAList().get(j);
                        nY.setY(resCptY, (float) myEigenVec[resCptY][j]);

                        break;
                    case 3:
                        int resCptZ = (int) (line_cpt / 3);

                        NMA nZ = nmaResult.getNMAs().getNMAList().get(j);
                        nZ.setZ(resCptZ, (float) myEigenVec[resCptZ][j]);

                        num_line = 0;
                        break;
                    default:
                        break;
                }
            }
            num_line += 1;
            /*switch (num_line) {
                case 1:
                    // set X for the objects Vec3f
                    int resCptX = (int) (line_cpt / 3);
                    for (final ListIterator<Double> it = myEigenValues.listIterator(); it.hasNext();) {
                        int i = it.nextIndex();
                        NMA nX = nmaResult.getNMAs().getNMAList().get(i);
                        nX.setX(resCptX, (float) myEigenVec[i][resCptX]);
                    }
                    break;
                case 2:
                    int resCptY = (int) (line_cpt / 3);
                    for (final ListIterator<Double> it = myEigenValues.listIterator(); it.hasNext();) {
                        int i = it.nextIndex();
                        NMA nY = nmaResult.getNMAs().getNMAList().get(i);
                        nY.setY(resCptY, (float) myEigenVec[i][resCptY]);
                    }
                    break;
                case 3:
                    int resCptZ = (int) (line_cpt / 3);
                    for (final ListIterator<Double> it = myEigenValues.listIterator(); it.hasNext();) {
                        int i = it.nextIndex();
                        NMA nZ = nmaResult.getNMAs().getNMAList().get(i);
                        nZ.setZ(resCptZ, (float) myEigenVec[i][resCptZ]);
                    }
                    num_line = 0;
                    break;
                default:
                    break;
            }*/
        }
    }

    public RealMatrix buildH(
            Structure structure,
            List<Atom> caAtomListFilter,
            List<Vector3f> caAtomVecList,
            double[][] ks,
            double[][] diss
    ) throws FileNotFoundException, IOException, NotStrictlyPositiveException {
        int n = caAtomListFilter.size();
        double[][][][] h = new double[n][n][3][3];
        // double[][] H = new double[3 * n][3 * n];
        RealMatrix HMatrix = MatrixUtils.createRealMatrix(3 * n, 3 * n);

        // Fetch the original mass data without modifying it
        Map<Residue, Double> massMap = getMassesDataByStruct(structure);

        // Create a new map for mass weights (square roots of masses)
        Map<Residue, Double> massWeights = new HashMap<>();
        for (Map.Entry<Residue, Double> entry : massMap.entrySet()) {
            massWeights.put(entry.getKey(), Math.sqrt(entry.getValue()));
        }

        // Proceed with the computation using massWeights
        for (int i = 0; i < caAtomListFilter.size(); i++) {
            for (int j = 0; j < i; j++) {
                h[i][j] = Hij(caAtomVecList.get(i), caAtomVecList.get(j), diss[i][j], ks[i][j]);
                h[j][i] = h[i][j];

                HMatrix.setSubMatrix(h[i][j], i * 3, j * 3);
                HMatrix.setSubMatrix(h[i][j], j * 3, i * 3);
            }
        }

        RealMatrix row_sumMatrix;
        for (int k = 0; k < n; k++) {
            row_sumMatrix = MatrixUtils.createRealMatrix(3, 3);
            for (int l = 0; l < n; l++) {
                if (l != k) {
                    RealMatrix hMatrix = MatrixUtils.createRealMatrix(h[k][l]);
                    row_sumMatrix = row_sumMatrix.add(hMatrix);
                }
            }
            h[k][k] = row_sumMatrix.scalarMultiply(-1).getData();

            HMatrix.setSubMatrix(h[k][k], k * 3, k * 3);
        }

        // Use massWeights instead of massMap
        for (int k = 0; k < n; k++) {
            for (int l = 0; l < n; l++) {
                double massWeightK = massWeights.get(caAtomListFilter.get(k).getResidue());
                double massWeightL = massWeights.get(caAtomListFilter.get(l).getResidue());

                HMatrix.setSubMatrix(
                        HMatrix.getSubMatrix(k * 3, k * 3 + 2, l * 3, l * 3 + 2)
                                .scalarMultiply(1 / massWeightK)
                                .scalarMultiply(1 / massWeightL)
                                .getData(),
                        k * 3, l * 3
                );
            }
        }

        return HMatrix;
    }

    public double[][] Hij(Vector3f i, Vector3f j, double d, double k) {
        double[][] r0d = new double[1][3];
        r0d[0][0] = j.x - i.x;
        r0d[0][1] = j.y - i.y;
        r0d[0][2] = j.z - i.z;
        RealMatrix r_0 = MatrixUtils.createRealMatrix(r0d);
        RealMatrix r_0T = r_0.transpose().multiply(r_0);
        double kTemp = -k / (d * d);
        double[][] hij = r_0T.scalarMultiply(kTemp).getData();
        return hij;
    }

    /**
     * Calculates the distance matrix between all atoms. This implementation is
     * optimized for parallel processing of large matrices.
     *
     * @param caAtomListVec List of atom vectors
     * @return The distance matrix
     */
    public double[][] cdist(List<Vector3f> caAtomListVec) {
        int size = caAtomListVec.size();
        double[][] A = new double[size][size];

        // For smaller matrices, use the sequential approach
        if (size < 100) {
            for (int i = 0; i < size; i++) {
                for (int j = 0; j <= i; j++) {
                    Vector3f ivec = caAtomListVec.get(i);
                    Vector3f jvec = caAtomListVec.get(j);
                    A[i][j] = VecmathUtils.distance(ivec, jvec);
                    A[j][i] = A[i][j];
                }
            }
        } else {
            // For larger matrices, use parallel processing
            IntStream.range(0, size).parallel().forEach(i -> {
                for (int j = 0; j <= i; j++) {
                    Vector3f ivec = caAtomListVec.get(i);
                    Vector3f jvec = caAtomListVec.get(j);
                    A[i][j] = VecmathUtils.distance(ivec, jvec);
                    A[j][i] = A[i][j];
                }
            });
        }

        return A;
    }

    /**
     * Calculates the force constants matrix. This implementation is optimized
     * for parallel processing of large matrices.
     *
     * @param diss The distance matrix
     * @return The force constants matrix
     */
    public double[][] konradForceCons(double[][] diss) {
        int size = diss.length;
        double[][] ks = new double[size][size];

        // For smaller matrices, use the sequential approach
        if (size < 100) {
            for (int i = 0; i < size; i++) {
                for (int j = 0; j < i; j++) {
                    double r = diss[i][j];
                    if (r < 0.4) {
                        double rConstAB = (8.6 * 100000) * r - (2.39 * 100000);
                        ks[i][j] = rConstAB;
                    } else {
                        double rConstC = (1.28 * 100) * Math.pow(r, -6);
                        ks[i][j] = rConstC;
                    }
                    ks[j][i] = ks[i][j];
                }
            }
        } else {
            // For larger matrices, use parallel processing
            IntStream.range(0, size).parallel().forEach(i -> {
                for (int j = 0; j < i; j++) {
                    double r = diss[i][j];
                    if (r < 0.4) {
                        double rConstAB = (8.6 * 100000) * r - (2.39 * 100000);
                        ks[i][j] = rConstAB;
                    } else {
                        double rConstC = (1.28 * 100) * Math.pow(r, -6);
                        ks[i][j] = rConstC;
                    }
                    ks[j][i] = ks[i][j];
                }
            });
        }

        return ks;
    }

    public Map<Residue, Double> getMassesDataByStruct(Structure structure) {
        return myMassValuesMapByStruct.computeIfAbsent(structure, this::loadMassDataForStructure);
    }

    private Map<Residue, Double> loadMassDataForStructure(Structure structure) {
        Map<Residue, Double> myMassValuesMap = new HashMap<>();
        File currentDirectory = new File("");
        String myPath = currentDirectory.getAbsolutePath();
        List<String> myPathList = new LinkedList<>(Arrays.asList(myPath.split(Pattern.quote(File.separator))));
        if (!myPathList.get(myPathList.size() - 1).equals("caver_analyst")) {
            myPathList.remove(myPathList.size() - 1);
        }
        myPathList.add("cz.caver.nma");
        myPath = String.join(File.separator, myPathList);
        File dir = new File(myPath + File.separator + "data" + File.separator + "residues");
        File[] directoryListing = dir.listFiles();

        if (directoryListing == null) {
            LOG_NMA.error("Directory not found or is not a directory: " + dir.getAbsolutePath());
            return myMassValuesMap;
        }

        for (Residue res : structure.getAminoAcidResidues()) {
            boolean massFound = false;
            for (File child : directoryListing) {
                if (res.getType().getName().toLowerCase().replaceAll(" ", "_").equals(child.getName())) {
                    try (BufferedReader br = new BufferedReader(new FileReader(child))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            if (line.startsWith("mass")) {
                                Double mass = Double.parseDouble(line.replaceAll("[^0-9?!\\.]", ""));
                                myMassValuesMap.put(res, mass);
                                massFound = true;
                                break;
                            }
                        }
                    } catch (IOException e) {
                        LOG_NMA.error("Error reading mass data for residue: " + res.getType().getName(), e);
                    }
                    break;
                }
            }
            if (!massFound) {
                LOG_NMA.warn("No mass data found for residue: " + res.getType().getName());
            }
        }

        return myMassValuesMap;
    }

    @Deprecated
    public HashMap<Residue, Double> normalize_fluct(HashMap<Residue, Double> fluct) {
        // Calculate squared sum for normalization
        double sum = 0d;
        HashMap<Residue, Double> normFluct = new HashMap<>();
        for (Double j : fluct.values()) {
            Double squared_fluct = j * j;
            sum += squared_fluct;
        }
        // Normalize the squared fluctuations
        for (Entry<Residue, Double> j : fluct.entrySet()) {
            Double normalized_fluct = 100 * j.getValue() * j.getValue() / sum;
            normFluct.put(j.getKey(), normalized_fluct);
        }
        return normFluct;
    }

    // Function select an element base on index and return 
    // an element 
    public ArrayList<Atom> getRandomElement(ArrayList<Atom> list,
            int totalItems) {
        Random rand = new Random();
        // create a temporary list for storing 
        // selected element 
        ArrayList<Atom> newList = new ArrayList<>();
        for (int i = 0; i < totalItems; i++) {
            // take a raundom index between 0 to size  
            // of given List 
            int randomIndex = rand.nextInt(list.size());
            // add element in temporary list 
            newList.add(list.get(randomIndex));
            // Remove selected element from orginal list 
            list.remove(randomIndex);
        }
        return newList;
    }

    /**
     * Method unit dealing with the computation of local displaced sphere
     * objects
     *
     * @param tunnel active tunnel is taken as an input in the form of a list of
     * contiguous sphere objects, each represented by a 4D vector (3D
     * coordinates and radius)
     * @param posTunnel currently active tunnel object(imported from Caver3.0
     * computations) atom positions in the initial structure snapshot
     * @param snapTempMap current snapshot atom list and their corresponding
     * position in the deformed structure snapshot
     * @param isTraj true if the method is being used for tunnel trajectory
     * reconstruction
     * @return list of tunnel sphere objects
     */
    public ArrayList<Vector4f> compSphereVecLocal(Tunnel tunnel, HashMap<Atom, Vector3f> posTunnel, Map<Atom, Vector3f> snapTempMap, Boolean isTraj) {
        ArrayList<Vector4f> newSphereList = new ArrayList<>();
        HashMap<Vector4f, HashSet<Residue>> sphereResidueMapByStructTemp = new HashMap<>();
        /**
         * Input Tunnel Representation Iterating over the temporary tunnelSnap
         * and corresponding initial position tunnel
         */
        HashMap<Atom, Vector3f> displMap = new HashMap<>();
        for (Atom atom : posTunnel.keySet()) {
            Vector3f temp = new Vector3f(snapTempMap.get(atom));
            temp.sub(posTunnel.get(atom));
            displMap.put(atom, temp);
        }

        int midTunnelSnapshotId = getActiveInitialTunnelSnapshotIdByTunnel(tunnel);
        if (tunnel.getTunnelSnapshots().stream().anyMatch(s -> s.getSnapshotId() == midTunnelSnapshotId)) {
            for (Vector4f sphere : tunnel.getTunnelSnapshotById(midTunnelSnapshotId).getSpheres()) {
                /**
                 * Residue Isolation Compute the distance from the sphere to
                 * know which atom position belong to which sphere
                 */
                Vector3f realCenter = new Vector3f(sphere.getX(), sphere.getY(), sphere.getZ());
                // Sphere atom detection
                ArrayList<Atom> atomList = new ArrayList<>();
                HashSet<Residue> resSet = new HashSet<>();
                for (Atom atom : posTunnel.keySet()) {
                    double dist = Math.abs(VecmathUtils.distance(realCenter, posTunnel.get(atom)));
                    double epsilon = 0.;
                    if (dist >= sphere.getW()) {
                        epsilon = 2.8;
                    } else {
                        epsilon = 1e-30 * dist;
                    }
                    if (Math.abs(dist - sphere.getW()) <= epsilon) {
                        atomList.add(atom);
                        resSet.add(atom.getResidue());
                        Vector3f centerDispl = new Vector3f(displMap.get(atom));
                        sphereDispMap.put(atom, centerDispl);
                    }
                }
                sphereResidueMapByStructTemp.put(sphere, resSet);
                /**
                 * Average Displacement Calculation Get sphere structureAllAtoms
                 * and compute there local avg displacemnt
                 */
                double vecX = 0.;
                double vecY = 0.;
                double vecZ = 0.;
                for (Atom at : atomList) {
                    vecX += displMap.get(at).x;
                    vecY += displMap.get(at).y;
                    vecZ += displMap.get(at).z;
                }
                Vector3f aveDispl = new Vector3f((float) vecX / atomList.size(), (float) vecY / atomList.size(), (float) vecZ / atomList.size());
                /**
                 * New Sphere Center Creation
                 */
                Vector3f newCenter = new Vector3f(realCenter.x + aveDispl.x, realCenter.y + aveDispl.y, realCenter.z + aveDispl.z);
                /**
                 * Radius Computation
                 */
                float minDist = Float.MAX_VALUE;
                HashMap<Atom, Float> atomDistMap = new HashMap<>();
                for (Atom atom : atomList) {
                    float dist = Math.abs(VecmathUtils.distance(newCenter, snapTempMap.get(atom)));
                    float rad = Math.abs(dist - atom.getType().getVDWRadius());
                    atomDistMap.put(atom, rad);
                    if (rad < minDist) {
                        minDist = rad;
                    }
                }
                LinkedHashMap<Atom, Float> topThree = atomDistMap.entrySet().stream()
                        .sorted(Map.Entry.comparingByValue())
                        .limit(5)
                        .collect(Collectors.toMap(
                                Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
                ArrayList<Atom> atomSel = new ArrayList<>();
                ArrayList<Vector3f> atomPos = new ArrayList<>();
                ArrayList<Float> radiusList = new ArrayList<>();
                Vector4f newSphere = null;
                float radius = 0f;
                Vector3f radVecDist = null;
                for (Entry<Atom, Float> entryMap : topThree.entrySet()) {
                    Vector3f atomVec = snapTempMap.get(entryMap.getKey());
                    // Atom VdW taken into account
                    Vector3f radVec = new Vector3f(newCenter.x - atomVec.x, newCenter.y - atomVec.y, newCenter.z - atomVec.z);
                    radVec.normalize();
                    float distRad = entryMap.getKey().getType().getVDWRadius();
                    radVecDist = new Vector3f(atomVec.x + (radVec.x * distRad),
                            atomVec.y + (radVec.y * distRad),
                            atomVec.z + (radVec.z * distRad));
                    atomPos.add(radVecDist);
                    atomSel.add(entryMap.getKey());
                    radius = new Vector3f(radVecDist.x - newCenter.x, radVecDist.y - newCenter.y, radVecDist.z - newCenter.z).length();
                    radiusList.add(radius);
                }
                // sorting the radiusLisst by value to select the smallest fitting
                Collections.sort(radiusList);
                sphereAtomMap.put(sphere, atomSel);
                if (!isTraj) {
                    if (atomPos.size() != 1 && !atomPos.isEmpty()) {
                        newSphere = optimalSphereFitting(atomPos);
                    } else if (atomPos.size() == 1) {
                        newSphere = new Vector4f(newCenter.x, newCenter.y, newCenter.z, radVecDist.length());
                    }
                } else {
                    newSphere = new Vector4f(newCenter.x, newCenter.y, newCenter.z, radiusList.get(0));
                }
                newSphereList.add(newSphere);
            }
        }
        /**
         * If empty, the current active tunnel did NOT have any snapshot at an
         * un-deformed initial pdb structure state
         */
        /**
         * TODO 21/01/2024: Attention here, only the active tunnel is taken into
         * account, otherwise the map sphereResidueMapByStruct would be
         * overridden since it is by structure
         */
        sphereResidueMapByStruct.put(getSelectedStructure(), sphereResidueMapByStructTemp);
        return newSphereList;
    }

    public float calculateAtomRadiusVdw(Entry<Atom, Float> entryMap, HashMap<Atom, Vector3f> snapTempMap, Vector3f newCenter) {
        Vector3f atomVec = snapTempMap.get(entryMap.getKey());
        float dist = VecmathUtils.distance(newCenter, atomVec);
        float vdwScaleFactor = RenderingOptionsPanelController.getVdwScaleFactor();
        return dist - (vdwScaleFactor * Chemistry.getElementVDWRadius(entryMap.getKey()));
    }

    public float calculateAtomRadius(Entry<Atom, Float> entryMap, HashMap<Atom, Vector3f> snapTempMap, Vector3f newCenter) {
        Vector3f atomVec = snapTempMap.get(entryMap.getKey());
        // Atom VdW taken into account
        Vector3f radVec = new Vector3f(newCenter.x - atomVec.x, newCenter.y - atomVec.y, newCenter.z - atomVec.z);
        radVec.normalize();
        float distRad = entryMap.getKey().getType().getVDWRadius();
        Vector3f radVecDist = new Vector3f(atomVec.x + (radVec.x * distRad),
                atomVec.y + (radVec.y * distRad),
                atomVec.z + (radVec.z * distRad));
        float radius = new Vector3f(radVecDist.x - newCenter.x, radVecDist.y - newCenter.y, radVecDist.z - newCenter.z).length();
        return radius;
    }

    public ArrayList<Vector4f> compSphereVecVoronoiSolution5(Tunnel tunnel, HashMap<Atom, Vector3f> posTunnel, HashMap<Atom, Vector3f> snapTempMap,
            Structure struct) {
        HashMap<Vector4f, HashSet<Residue>> sphereResidueMapByStructTemp = new HashMap<>();
        // Iterating over temp tunnelSnap and corresponding initial position tunnel
        HashMap<Atom, Vector3f> displMap = new HashMap<>();
        for (Atom atom : posTunnel.keySet()) {
            Vector3f temp = new Vector3f(snapTempMap.get(atom));
            temp.sub(posTunnel.get(atom));
            displMap.put(atom, temp);
        }
        // Becareful, tunnelSnapshot is a Lsit for Trajectories!
        // Once the displaced sphere sphere is obtained, recalculate the closest structureAllAtoms for the new tunnel (sphere fitting)
        compSphereAtomList = new ArrayList<>();
        HashMap<Vector4f, List<Atom>> sphereAtomListMap = new HashMap<>();
        ArrayList<Vector4f> sphereList = new ArrayList<>();
        for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(tunnel)).getSpheres()) {
            // Compute the distance from the sphere to know which atom position belong to which sphere
            Vector3f realCenter = new Vector3f(sphere.getX(), sphere.getY(), sphere.getZ());
            // Old Sphere atom detection
            List<Atom> sphereAtomList = new ArrayList<>();
            HashSet<Residue> resSet = new HashSet<>();
            for (Atom atom : posTunnel.keySet()) {
                double dist = Math.abs(VecmathUtils.distance(realCenter, posTunnel.get(atom)));
                double epsilon = 0.;
                if (dist >= sphere.getW()) {
                    epsilon = 2.8;
                } else {
                    epsilon = 1e-30 * dist;
                }
                if (Math.abs(dist - sphere.getW()) <= epsilon) {
                    compSphereAtomList.add(atom);
                    resSet.add(atom.getResidue());
                    Vector3f centerDispl = new Vector3f(displMap.get(atom));
                    sphereDispMap.put(atom, centerDispl);
                    sphereAtomList.add(atom);
                }
            }
            sphereAtomListMap.put(sphere, sphereAtomList);
            sphereResidueMapByStructTemp.put(sphere, resSet);
            // Get sphere structureAllAtoms and compute there local avg displacemnt
            double vecX = 0.;
            double vecY = 0.;
            double vecZ = 0.;
            for (Atom at : sphereAtomList) {
                vecX += displMap.get(at).x;
                vecY += displMap.get(at).y;
                vecZ += displMap.get(at).z;
            }
            Vector3f aveDispl = new Vector3f((float) vecX / sphereAtomList.size(), (float) vecY / sphereAtomList.size(), (float) vecZ / sphereAtomList.size());
            Vector3f newCenter = new Vector3f(realCenter.x + aveDispl.x, realCenter.y + aveDispl.y, realCenter.z + aveDispl.z);
            compSphereCenterMap.put(sphere, newCenter);
        }
        sphereResidueMapByStruct.put(getSelectedStructure(), sphereResidueMapByStructTemp);
        computeVoronoiDiagram(struct, compSphereAtomList);
        visualizeVoronoiDiagram(struct, struct.getAtomPositions().getSnapshotCount() - 1);
        List<Integer> selectedActualNodeList = new ArrayList<>();
        for (Vector4f sphere : compSphereCenterMap.keySet()) {
            // newRadius: Re-identify structureAllAtoms closest to the newly placed sphere
            // Here tpoDist has limit(1)
            Vector3f newCenter = compSphereCenterMap.get(sphere);
            float minDist = Float.MAX_VALUE;
            HashMap<Atom, Float> atomDistMap = new HashMap<>();
            for (Atom atom : compSphereAtomList) {
                float dist = Math.abs(VecmathUtils.distance(newCenter, snapTempMap.get(atom)));
                float rad = Math.abs(dist - atom.getType().getVDWRadius());
                atomDistMap.put(atom, rad);
                if (rad < minDist) {
                    minDist = rad;
                }
            }
            Map<Atom, Float> topDistAtom = atomDistMap.entrySet().stream()
                    //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                    .sorted(Map.Entry.comparingByValue())
                    .limit(1)
                    .collect(Collectors.toMap(
                            Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
            ArrayList<Atom> atomSel = new ArrayList<>();
            float radius = 0f;
            for (Entry<Atom, Float> entryAtom : topDistAtom.entrySet()) {
                atomSel.add(entryAtom.getKey());
                radius = calculateAtomRadius(entryAtom, snapTempMap, newCenter);
            }
            Vector4f newSphere = new Vector4f(newCenter.x, newCenter.y, newCenter.z, radius);
            sphereList.add(newSphere);
            sphereAtomMap.put(sphere, atomSel);
            // Centerline Visualisation
            Point point = new Point(newCenter.x, newCenter.y, newCenter.z);
            int actualNode = getVoronoiDiagramMap().get(struct.getAtomPositions().getSnapshotCount() - 1).getClosestNode(point);
            selectedActualNodeList.add(actualNode);
            selectedActualNodeListMap.put(struct.getAtomPositions().getSnapshotCount() - 1, selectedActualNodeList);
        }
        return sphereList;
    }

    public Vector3f getBetweenVdEdgesVec(Vector3f sphereBeforeNewCenter, Vector3f sphereAfterNewCenter) {
        return new Vector3f(sphereAfterNewCenter.x - sphereBeforeNewCenter.x,
                sphereAfterNewCenter.y - sphereBeforeNewCenter.y, sphereAfterNewCenter.z - sphereBeforeNewCenter.z);
    }

    // computeTunnelsBlock removed from the public copy

    public void removeActiveTunnelFromMaps(Tunnel currentActiveTunnel) {
        activeInitialTunnelSnapshotIdMapByTunnel.remove(currentActiveTunnel);
        posInitTunnelMapByTunnel.remove(currentActiveTunnel);
        selTunnelChartMapByStruct.remove(currentActiveTunnel.getStructure());
        this.activeTunnelByStruct.remove(currentActiveTunnel.getStructure());
    }

    public void handleLoadedTunnelsWrtStructureDynamics(Structure structure, ModeTrajectory activeModeTraj, Tunnel activeTunnel) {
        saveCurrentMidTunnelSnapshot(structure);

        /**
         * From the ComputeCombine / compTrajectoryUnified
         */
        int mainindex = activeModeTraj.getTrajRangeNegPos() / 2;

        if (activeTunnel.getStructure().equals(structure)
                || (isTrajToAllTunnels() && !tunnelController.getActiveTunnelResults().isEmpty())) {
            if (!getIsTunnelComputedByModeTraj(activeTunnel)
                    && activeTunnel.getTunnelSnapshotCount() > 1) {

                activeModeTraj.resolveCaver3ComputedTunnelsBeforeTrajectory(mainindex);
            }
        }

        setActiveInitialStructureSnapshotIdFromModeTraj(structure);

        removeAllNonMidSnapshotsFromActiveTunnel(structure, mainindex, false);

        if (isTrajToAllTunnels()) {
            for (Tunnel tunnel : getLatestActiveTunnelResultByStruct(structure).getTunnels()) {
                setActiveInitialTunnelSnapshotId(tunnel);
            }
        } else {
            setActiveInitialTunnelSnapshotId(getActiveTunnelByStruct(structure));
        }

        setActiveInitialStructureSnapshotIdFromModeTraj(structure);

        fixTunnelSnapshotOnTrajectory(activeModeTraj, structure, true);
    }

    public void removeAllNonMidSnapshotsFromActiveTunnel(Structure structure, int trajIdToKeep, Boolean isActiveTunnelDisregarded) {
        if ((getActiveTunnelByStruct(structure) != null && getActiveTunnelByStruct(structure).getStructure().equals(structure))
                || (isTrajToAllTunnels() && !tunnelController.getActiveTunnelResults().isEmpty())) {
            // No Caver3 trajectory has been computed before this traj.
            // TODO Tunnel trajectory has been computed for a specific modeCombination/singleMode, should detect this

            //if ((!tunnelsComputedForModeComp.equals(nmaController.getActiveCombinationByStruct(structure)) && !nmaController.getActiveCombinationByStruct(structure).getNmaSet().isEmpty())
            //        || !tunnelsComputedForMode.equals(nmaController.getActiveModeByStruct(structure))) 
            TunnelResult myTunnelResult = getLatestActiveTunnelResultByStruct(structure);
            for (Tunnel tun : myTunnelResult.getTunnels()) {
                Iterator snapIt = tun.getTunnelSnapshots().iterator();
                while (snapIt.hasNext()) {
                    TunnelSnapshot ts = (TunnelSnapshot) snapIt.next();
                    if (tun.getTunnelSnapshotCount() == 1) {
                        ts.setSnapshotId(trajIdToKeep + 1, trajIdToKeep);
                    } else if (ts.getSnapshotId() != trajIdToKeep
                            && (isActiveTunnelDisregarded || (!tun.equals(getActiveTunnelByStruct(structure))
                            || isTrajToAllTunnels()))) {
                        snapIt.remove();
                    }
                }
            }
        }
    }

    public Tunnel setFirstTunnelActiveFromTunnelResult(TunnelResult currentTunnelResult) {
        // Set the first tunnel as active, although it is nopt selected in the structure/tunnel topComp??
        Tunnel firstActiveTunnel = currentTunnelResult.getTunnel(0);

        // Initialize the tunnelComputedByModeTraj map 
        for (Tunnel tunn : currentTunnelResult.getTunnels()) {
            setTunnelComputedByModeTraj(tunn, false);
        }

        // Also activate the first tunnel on the structure panel and 3D View
        setActiveTunnel(firstActiveTunnel, true);

        StructureTopComponent ntc = (StructureTopComponent) WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);
        if (ntc != null) {
            TunnelResult tunnelResult = firstActiveTunnel.getTunnelResult();
            StructurePanel structurePanel = ntc.getStructurePanel(firstActiveTunnel.getStructure());
            TunnelResultPanel tunnelResultPanel = structurePanel.getTunnelResultPanel(tunnelResult);

            structurePanel.refreshTunnelSetPanels(tunnelResult);
        }

        LinkedHashSet<TunnelResult> newSet = new LinkedHashSet<>();
        newSet.add(currentTunnelResult);
        activeTunnelResultStructSetMap.put(currentTunnelResult.getStructure(), newSet);

        return firstActiveTunnel;
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        // Set the first tunnel as active, although it is nopt selected in the structure/tunnel topComp??
        TunnelResult currentTunnelResult = e.getTunnelResult();
        if (currentTunnelResult == null) {
            return;
        }

        Tunnel firstActiveTunnel = setFirstTunnelActiveFromTunnelResult(currentTunnelResult);

        /**
         * =====================================================================
         * Call the the tunnel trajectory fix if Loaded tunnel(s)
         * =====================================================================
         */
        Structure structure = e.getStructure();
        if (structure == null) {
            return;
        }

        // TODO How to check that it is a ModeTrajectory and not a MD import?
        if ( // it is an import from Caver3
                ((currentTunnelResult.getCaver3SettingsData() != null
                && !currentTunnelResult.getCaver3SettingsData().isEmpty()
                && currentTunnelResult.getCaver3SettingsData().contains("load_tunnels yes"))
                || currentTunnelResult.getCaver3SettingsData() == null)) {

            // retreive currently active Tunnel
            Tunnel activeTunnel = getActiveTunnelByStruct(structure);
            if (activeTunnel == null) {
                return;
            }

            if (structure.isDynamic()) {

                // retreive latest active ModeTrajector
                ModeTrajectory activeModeTraj = getLatestActiveModeTrajectoryWithSnapshotsByStruct(structure);
                if (activeModeTraj == null) {
                    return;
                }

                // tunnel(s) is/are dynamic
                if (firstActiveTunnel.getTunnelSnapshotCount() > 1) {
                    /**
                     * =========================================================
                     * S5 - T4 T5 T6 CASES
                     * =========================================================
                     */
                    if (structure.getSnapshotCount() == firstActiveTunnel.getTunnelSnapshotCount()) {
                        /**
                         * =====================================================
                         * S5 - T5 CASE ------------------------------------- OK
                         * =====================================================
                         */
                    } else if (structure.getSnapshotCount() != firstActiveTunnel.getTunnelSnapshotCount()) {
                        /**
                         * =====================================================
                         * S5 - T4 T6 CASES --------------------------------- OK
                         * =====================================================
                         */
                        JOptionPane.showMessageDialog(null, "<html><body>The tunnel trajectory is conflicting:"
                                + "<br />You are loading a dynamic tunnel with [%s] snapshots<br />"
                                + "<br />on a dynamic structure with [%s] snapshots<br />"
                                + "<br />The tunnel snapshots are filled in sequentially into your structure trajectory without any gap.<br />"
                                + "</body></html>", "Tunnel loading for structure: %s", JOptionPane.OK_OPTION);
                        /* The tunnel snapshots are loaded sequentially (OK) */
                        // Just Load (L) but detect it later on when Trajectory is recomputed

                    }

                } else if (firstActiveTunnel.getTunnelSnapshotCount() == 1) {
                    /**
                     * =========================================================
                     * S5 - T1 CASE ----------------------------------------- OK
                     * =========================================================
                     */
                    int reply = JOptionPane.showConfirmDialog(null, "<html><body>The tunnel trajectory is conflicting:"
                            + "<br />You are loading a single tunnel snapshot on a dynamic structure.<br />"
                            + "<br />A tunnel trajectory is going to be computed for your tunnel."
                            + "<br />Choosing \"No\" will ressult in the tunnel snapshot being loaded into key-frames with a deformation of (0) if possible.<br />"
                            + "<br />Would you like to continue?<br />"
                            + "</body></html>", "Tunnel loading for structure: %s", JOptionPane.YES_NO_OPTION);
                    if (reply == JOptionPane.NO_OPTION) {
                        // Load (L) on Snapshot (midSnapshotId)
                        saveCurrentMidTunnelSnapshot(structure);

                        /**
                         * From the ComputeCombine / compTrajectoryUnified
                         */
                        int mainindex = activeModeTraj.getTrajRangeNegPos() / 2;

                        if (activeTunnel.getStructure().equals(structure)
                                && !getIsTunnelComputedByModeTraj(activeTunnel)) {

                            //activeTunnel.getTunnelSnapshotByIndex(0).setSnapshotId(0, getActiveInitialTunnelSnapshotIdByTunnel(activeTunnel));
                            for (int i = 0; i <= mainindex; i += 1) {
                                TunnelSnapshot newTunSnapTest = new TunnelSnapshot(i + 1, i);
                                newTunSnapTest.setName("fakeSnaphot_" + i);
                                List<Vector4f> tunnelSpheres = activeTunnel.getTunnelSnapshotByIndex(0).getSpheres();
                                for (Vector4f sph : tunnelSpheres) {
                                    newTunSnapTest.addSphere(sph);
                                }
                                activeTunnel.addTunnelSnapshot(newTunSnapTest);
                            }

                        }

                        setActiveInitialStructureSnapshotIdFromModeTraj(structure);

                        activeModeTraj.resolveCaver3ComputedTunnelsBeforeTrajectory(mainindex);

                        if (isTrajToAllTunnels()) {
                            for (Tunnel tunnel : getLatestActiveTunnelResultByStruct(structure).getTunnels()) {
                                setActiveInitialTunnelSnapshotId(tunnel);
                            }
                        } else {
                            setActiveInitialTunnelSnapshotId(getActiveTunnelByStruct(structure));
                        }

                        return;
                    } else if (reply == JOptionPane.YES_OPTION) {
                        handleLoadedTunnelsWrtStructureDynamics(structure, activeModeTraj, activeTunnel);
                    }
                }
            } else if (!structure.isDynamic() && firstActiveTunnel.getTunnelSnapshotCount() == 1) {
                /**
                 * =============================================================
                 * S1 - T1 CASE --------------------------------------------- OK
                 * =============================================================
                 */

                // Just Load (L) but detect it later on when Trajectory is recomputed
            } else if (!structure.isDynamic() && firstActiveTunnel.getTunnelSnapshotCount() > 1) {
                /**
                 * =============================================================
                 * S1 - TX CASE --------------------------------------------- OK
                 * =============================================================
                 */
                JOptionPane.showMessageDialog(null, "<html><body>The tunnel trajectory is conflicting:"
                        + "<br />You are loading a dynamic tunnel with [%s] snapshots on a static structure.<br />"
                        + "<br />Warning: It might cause tuunel and structure clashes.<br />"
                        + "<br />The first tunnel snapshot is going to be loaded into your structure.<br />"
                        + "</body></html>", "Tunnel loading for structure: %s", JOptionPane.OK_OPTION);
                // Just Load (L) but detect it later on when Trajectory is recomputed
                removeAllNonMidSnapshotsFromActiveTunnel(structure, 0, true);
            }
        }
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        Tunnel currentActiveTunnel = getActiveTunnelByStruct(e.getStructure());
        if (getActiveTunnelByStruct(e.getStructure()) != null && e.getTunnelResult().getTunnels().contains(currentActiveTunnel)) {
            removeActiveTunnelFromMaps(currentActiveTunnel);
        }
        if (tunnelController.getActiveTunnelResults().isEmpty()) {
            for (Tunnel tunn : e.getTunnelResult().getTunnels()) {
                getTunnelsComputedByModeTrajMap().keySet().removeIf(k -> k.equals(tunn));
            }
        }
        activeTunnelResultStructSetMap.keySet().removeIf(k -> k.equals(e.getStructure()));
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        Structure structure = e.getStructure();
        if (structure == null) {
            return;
        }

        Tunnel currentActiveTunnel = getActiveTunnelByStruct(structure);
        if (getActiveTunnelByStruct(structure) != null && e.getTunnel().equals(currentActiveTunnel)) {
            removeActiveTunnelFromMaps(currentActiveTunnel);
            clearDataset(NMADataType.NMA);
            //getDataset(NMADataType.NMA).repaintJFreeChart();
            //setActiveTunnel();
        }

        // If the tunnel removed was the active one, set the first tunnel active
        if (getActiveTunnelByStruct(structure) == null) {
            TunnelResult tunnelResult = getLatestActiveTunnelResultByStruct(structure);
            if (tunnelResult != null) {
                setFirstTunnelActiveFromTunnelResult(tunnelResult);
            }
        }
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        Tunnel tunnel = e.getTunnel();
        if (tunnel == null) {
            return;
        }

        setActiveInitialStructureSnapshotIdFromModeTraj(e.getStructure());
        setActiveInitialTunnelSnapshotId(e.getTunnel());
    }

    @Override
    public void activeTunnelSetsChanged() {
        setActiveInitialStructureSnapshotIdFromModeTraj(getSelectedStructure());
        setActiveInitialTunnelSnapshotId(getActiveTunnelByStruct(getSelectedStructure()));
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {

    }

    @Override
    public void nmaResultAdded(NMAEvent e) {
        Structure structure = e.getStructure();
        if (structure == null) {
            return;
        }

        // Check if the fluctuation chart is toggled on for this structure
        boolean isFluctuationToggleOn = getFluctuationBooleanStructMap().getOrDefault(structure, false);

        // Check if fluctuations have been computed for this structure
        boolean isFluctuationsComputed = fluctuationsComputationComplete.getOrDefault(structure, false);

        // Check if the new NMA result is for the same chains
        boolean isSameChains = false;
        NMAResult nmaResult = e.getNMAResult();
        if (nmaResult != null) {
            HashMap<NMA, HashMap<Residue, Double>> fluctuationMap = getFluctMapByStruct(structure);
            if (fluctuationMap != null && !fluctuationMap.isEmpty()) {
                HashMap<Residue, Double> fluctuationResiduesMap = fluctuationMap.values().iterator().next();

                Set<String> fluctuationChainIdentifiers = fluctuationResiduesMap.keySet().stream()
                        .map(r -> r.getChain().getIdentifier())
                        .collect(Collectors.toSet());

                Set<String> computedChainIdentifiers = new HashSet<>(nmaResult.getNMAs().getComputedForChainList());

                isSameChains = fluctuationChainIdentifiers.equals(computedChainIdentifiers);
            }
        } else {
            // No NMAResult found for the structure
            // Handle this case if necessary
            return;
        }

        // If fluctuations are already computed and chains are the same, no action is needed
        if (isFluctuationsComputed && isSameChains) {
            return;
        }

        if (isFluctuationToggleOn) {
            // Recompute fluctuations because the NMA result has changed or chains are different
            structureController.lockStructureWrite(structure);
            try {
                // Usual fluctuations computation; isFromWorkspace is false
                setIsFromWorkspaceVolatile(false);
                //List<String> activeChainStringList = getTempComputedForChainListByStruct(structure);
                computeFluctuations(nmaResult)
                        .whenComplete((r, t) -> {
                            // Moving the fluctuation fireing at whenComplete
                            fireFluctuationsComputed(Collections.singletonList(structure));

                            // Either finished or failed; re-enable all GUI components
                            WindowManager.getDefault().invokeWhenUIReady(() -> {
                                // Apply the Normal Mode Coloring Strategy
                                ColoringStrategy nmaColoringStrategy = structureColorController
                                        .getColoringStrategy(structureColorController.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");
                                try {
                                    structureColorController.applyColoringStrategy(nmaColoringStrategy);
                                    setIsColorStrategyFluctWanted(true);
                                    colorChangeForStructuresAndRefresh();
                                } catch (Exception ex) {
                                    // Log the exception
                                    LOG_NMA.error("Error applying Normal Mode Coloring Strategy", ex);
                                }

                                List<Chain> structChains = structure.getChains().stream()
                                        .filter(c -> {
                                            if (getTempComputedForChainListByStruct(structure) != null) {
                                                return getTempComputedForChainListByStruct(structure).contains(c.getIdentifier());
                                            } else {
                                                return true;
                                            }
                                        })
                                        .collect(Collectors.toList());
                                // Active chains flucts IS fired
                                setActiveChainFluctuationsListByStruct(structure, structChains, true);
                            });
                        });
            } finally {
                structureController.unlockStructureWrite(structure);
            }
        } else {
            // Fluctuation toggle is off; ensure coloring strategy is updated if necessary
            if (getFluctMapByStruct(structure) != null) {
                Set<ColorProfile> profiles = structureColorController.getActiveColorProfiles();
                boolean isFluctuationStrategyActive = profiles.stream().anyMatch(c
                        -> c.getColoringStrategy() instanceof ResidueColoringStrategy
                        && c.getColoringStrategy().getName().equals("NormalModeColoringStrategy")
                );
                if (isFluctuationStrategyActive) {
                    ColoringStrategy defaultColoringStrategy = structureColorController
                            .getColoringStrategy(structureColorController.ATOM_COLORING_TYPE, "Atom element (structure)");
                    try {
                        structureColorController.applyColoringStrategy(defaultColoringStrategy);
                        setIsColorStrategyFluctWanted(false);
                        colorChangeForStructuresAndRefresh();
                    } catch (Exception ex) {
                        LOG_NMA.error("Error applying default coloring strategy", ex);
                        RenderingRefresher.requestRefresh();
                    } finally {
                        setIsColorStrategyFluctWanted(false);
                    }
                }
            }
            setIsColorStrategyFluctWanted(false);
        }
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
        removeFromModeDataMapsByStruct(e.getStructure());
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
        return NMADataType.NMA;
    }

    @Override
    public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset) {
        // Particular case when loading computed Dataset, unselect all selected modes?
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                Structure currentStructure = null;
                if (visType instanceof NMADataType && NMADataType.CORRELATION.equals(visType)) {
                    currentStructure = datasetCorrelationNMAResultMap.get((CorrelationDataset) dataset).getStructure();
                } else {
                    currentStructure = getSelectedStructure();
                }
                if (currentStructure != null) { // TODO fix
                    List<NMA> listSelNma = getActiveNmaListSelMapByStruct(currentStructure);
                    if (listSelNma != null && listSelNma.size() > 0) {
                        if (getActiveCombinationByStruct(currentStructure) != null) {
                            Set<NMA> activeCombNmas = getActiveCombinationByStruct(currentStructure).getNmaSet();
                            if (!activeCombNmas.isEmpty()) {
                                if (activeCombNmas.containsAll(listSelNma)) {
                                    for (NMA nm : activeCombNmas) {
                                        toggleModeIfNotSelDeselectedWithoutSelEvent(nm, false);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        });

    }

    class MyDijkstraNode implements Comparable<MyDijkstraNode> {

        private Integer label;
        private double minCost = Double.MAX_VALUE;
        private MyDijkstraNode pre;

        public MyDijkstraNode(Integer u) {
            this.label = u;
        }

        public Integer getLabel() {
            return label;
        }

        public double getMinCost() {
            return minCost;
        }

        public MyDijkstraNode getPre() {
            return pre;
        }

        public void setPre(MyDijkstraNode pre) {
            this.pre = pre;
        }

        public void setMinCost(double minCost) {
            this.minCost = minCost;
        }

        @Override
        public boolean equals(Object obj) {
            if (!(obj instanceof MyDijkstraNode)) {
                return false;
            }
            MyDijkstraNode other = (MyDijkstraNode) obj;
            if (!Objects.equals(this.label, other.getLabel())) {
                return false;
            }
            return true;
        }

        @Override
        public int hashCode() {
            return new HashCodeBuilder(). // two randomly chosen prime numbers
                    // if deriving: appendSuper(super.hashCode()).
                    append(label).
                    toHashCode();
        }

        @Override
        public int compareTo(MyDijkstraNode o) {
            return Comparator.comparing(MyDijkstraNode::getMinCost)
                    .compare(this, o);
        }
    }

    public Map<Integer, Double> myDijkstraTest2(Structure struct, Vector3f sphereBeforeCenter, Vector3f sphereAfterCenter) {
        Map<Node, MyDijkstraNode> result = new HashMap<>(); // can be an array if vertices are integer-indexed. 
        //PriorityQueue<MyDijkstraNode> pq = new PriorityQueue<>(Comparator.comparingInt(MyDijkstraNode::getMinCost));

        int snapId = struct.getAtomPositions().getSnapshotCount() - 1;
        VoronoiDiagram vd = getVoronoiDiagramMap().get(snapId);
        Point beforeNewPoint = new Point(sphereBeforeCenter.x, sphereBeforeCenter.y, sphereBeforeCenter.z);
        Point afterNewPoint = new Point(sphereAfterCenter.x, sphereAfterCenter.y, sphereAfterCenter.z);
        int closeBeforeNode = vd.getClosestNode(beforeNewPoint);
        int closeAfterNode = vd.getClosestNode(afterNewPoint);

        MyDijkstraNode resultSource = new MyDijkstraNode(closeBeforeNode);
        resultSource.setPre(null);
        resultSource.setMinCost(0);
        //pq.add(resultSource);
        //result.put(source, resultSource);

        Set<Node> btdt = new HashSet<>(); // can be a boolean array if vertices are integer-indexed.
        /*while (!pq.isEmpty()) {
            MyDijkstraNode uNode = pq.poll();
            Node u = uNode.getU();
            if (btdt.contains(u)) {
                continue;
            }
            btdt.add(u);
            Map<Node, Integer> edges = u.getNeighbours();
            for (Map.Entry<Node, Integer> e : edges.entrySet()) {
                Node v = e.getKey();
                int w = e.getValue();
                if (btdt.contains(v)) {
                    continue;
                }
                MyDijkstraNode existingNode = result.get(v);
                if (existingNode == null || existingNode.getMinCost() > uNode.getMinCost() + w) {
                    MyDijkstraNode newNode = new MyDijkstraNode(v);
                    newNode.setMinCost(uNode.getMinCost() + w);
                    newNode.setPre(uNode);
                    pq.add(newNode);
                    result.put(v, existingNode);
                }
            }
        }
        MyDijkstraNode targetDijkstraNode = result.get(target);
        if (targetDijkstraNode == null) {
            throw new RuntimeException("no path found");
        }
        return targetDijkstraNode.getMinCost();
        // or return targetDijkstraNode to get full path. */
        return null;
    }

    public Map<Integer, Double> myDijkstraTest(Structure struct, Vector3f sphereBeforeCenter, Vector3f sphereAfterCenter) {
        int snapId = struct.getAtomPositions().getSnapshotCount() - 1;
        VoronoiDiagram vd = getVoronoiDiagramMap().get(snapId);
        Point beforeNewPoint = new Point(sphereBeforeCenter.x, sphereBeforeCenter.y, sphereBeforeCenter.z);
        Point afterNewPoint = new Point(sphereAfterCenter.x, sphereAfterCenter.y, sphereAfterCenter.z);
        int closeBeforeNode = vd.getClosestNode(beforeNewPoint);
        int closeAfterNode = vd.getClosestNode(afterNewPoint);

        PriorityQueue<MyDijkstraNode> pq = new PriorityQueue<>(Comparator.comparingDouble(MyDijkstraNode::getMinCost));
        listVecCostMap = new LinkedHashMap<>();
        if (closeBeforeNode == closeAfterNode) {
            listVecCostMap.put(closeAfterNode, 0d);
            return listVecCostMap;
        }

        MyDijkstraNode resultSource = new MyDijkstraNode(closeBeforeNode);
        Map<Integer, MyDijkstraNode> result = new HashMap<>();
        resultSource.setPre(null);
        resultSource.setMinCost(0);
        pq.add(resultSource);
        MyDijkstraNode c = null;
        Set<MyDijkstraNode> btdt = new HashSet<>();
        do {
//        while (!pq.isEmpty() || c.getLabel() != closeAfterNode) {
            c = pq.poll();
            Map<Integer, Double> mapDistances = new HashMap<>();
            Point cPoint = vd.getPoint(c.getLabel());
            for (Integer i : vd.getNeighbours(c.getLabel())) {
                mapDistances.put(i, (double) dist_sq((float) cPoint.getX(),
                        (float) cPoint.getY(), (float) cPoint.getZ(),
                        (float) vd.getPoint(i).getX(),
                        (float) vd.getPoint(i).getY(),
                        (float) vd.getPoint(i).getZ()));
            }
            for (Map.Entry<Integer, Double> neighEntry : mapDistances.entrySet()) {
                MyDijkstraNode neighNode = new MyDijkstraNode(neighEntry.getKey());
                Double w = neighEntry.getValue();
                if (!btdt.contains(neighNode)) {
                    if (result.get(neighNode.getLabel()) == null || neighNode.getMinCost() > c.getMinCost() + w) {
                        neighNode.setMinCost(c.getMinCost() + w);
                        neighNode.setPre(c);
                        pq.add(neighNode);
                        result.put(neighNode.getLabel(), neighNode);
                    }
                }
            }
            btdt.add(c);
        } while (!pq.isEmpty());
//        }
        MyDijkstraNode targetDijkstraNode = result.get(closeAfterNode);
        if (targetDijkstraNode == null) {
            return listVecCostMap;
        }
        getDijkstraPath(targetDijkstraNode);
        return listVecCostMap;

    }

    class DijkstraPathNode {

        private Node u;
        private double minCost;
        private DijkstraPathNode pre;

        public DijkstraPathNode(Node u) {
            this.u = u;
        }

        public Node getU() {
            return u;
        }

        public double getMinCost() {
            return minCost;
        }

        public DijkstraPathNode getPre() {
            return pre;
        }

        public void setPre(DijkstraPathNode pre) {
            this.pre = pre;
        }

        public void setMinCost(double minCost) {
            this.minCost = minCost;
        }
    }

    public Map<Integer, Double> shortestPathDijkstra(Structure struct, Vector3f sphereBeforeCenter, Vector3f sphereAfterCenter) {
        int snapId = struct.getAtomPositions().getSnapshotCount() - 1;
        VoronoiDiagram vd = getVoronoiDiagramMap().get(snapId);
        Point beforeNewPoint = new Point(sphereBeforeCenter.x, sphereBeforeCenter.y, sphereBeforeCenter.z);
        Point afterNewPoint = new Point(sphereAfterCenter.x, sphereAfterCenter.y, sphereAfterCenter.z);
        int closeBeforeNode = vd.getClosestNode(beforeNewPoint);
        int closeAfterNode = vd.getClosestNode(afterNewPoint);
        Node source = new Node(closeBeforeNode, vd);
        Node target = new Node(closeAfterNode, vd);
        Map<Node, DijkstraPathNode> result = new HashMap<>(); // can be an array if vertices are integer-indexed. 
        PriorityQueue<DijkstraPathNode> pq = new PriorityQueue<>(Comparator.comparingDouble(DijkstraPathNode::getMinCost));

        DijkstraPathNode resultSource = new DijkstraPathNode(source);
        resultSource.setPre(null);
        resultSource.setMinCost(0);
        pq.add(resultSource);
        result.put(source, resultSource);

        Set<Node> btdt = new HashSet<>(); // can be a boolean array if vertices are integer-indexed.
        do {
            DijkstraPathNode uNode = pq.poll();
            Node u = uNode.getU();
            if (btdt.contains(u)) {
                continue;
            }
            btdt.add(u);
            Map<Node, Double> edges = u.getNeighbours();
            for (Map.Entry<Node, Double> e : edges.entrySet()) {
                Node v = e.getKey();
                double w = e.getValue();
                if (btdt.contains(v)) {
                    continue;
                }
                DijkstraPathNode existingNode = result.get(v);
                if (existingNode == null || existingNode.getMinCost() > uNode.getMinCost() + w) {
                    DijkstraPathNode newNode = new DijkstraPathNode(v);
                    newNode.setMinCost(uNode.getMinCost() + w);
                    newNode.setPre(uNode);
                    pq.add(newNode);
                    result.put(v, existingNode);
                }
            }
        } while (!pq.isEmpty());
        DijkstraPathNode targetDijkstraNode = result.get(target);
        if (targetDijkstraNode == null) {
            throw new RuntimeException("no path found");
        }

        return listVecCostMap;

    }

    class Node {

        private VoronoiDiagram vdNode;
        private final int label;
        private final Map<Node, Double> neighbours;

        public Node(int label, VoronoiDiagram vd) {
            this.label = label;
            this.vdNode = vd;
            neighbours = new HashMap<>();
        }

        public void addNeighbour(Node node, double distance) {
            neighbours.put(node, distance);
        }

        public int getLabel() {
            return label;
        }

        public Map<Node, Double> getNeighbours() {
            Point cPoint = vdNode.getPoint(label);
            for (Integer i : vdNode.getNeighbours(label)) {
                neighbours.put(this, (double) dist_sq((float) cPoint.getX(),
                        (float) cPoint.getY(), (float) cPoint.getZ(),
                        (float) vdNode.getPoint(i).getX(),
                        (float) vdNode.getPoint(i).getY(),
                        (float) vdNode.getPoint(i).getZ()));
            }
            return neighbours;
        }
    }

    public void getDijkstraPath(MyDijkstraNode c) {
        if (c.getPre() != null) {
            getDijkstraPath(c.getPre());
        }
        listVecCostMap.put(c.getLabel(), c.getMinCost());
    }

    // getBetweenVecListDijkstraBubble removed from the public copy

    public List<Vector3f> getBetweenVecListAstarApi(List<Atom> atomList, HashMap<Atom, Vector3f> snapMap, Structure struct, Vector3f sphereBeforeNewCenter, Vector3f sphereAfterNewCenter) {
        int snapId = struct.getAtomPositions().getSnapshotCount() - 1;
        VoronoiDiagram voronoi = getVoronoiDiagramMap().get(snapId);
        Point beforeNewPoint = new Point(sphereBeforeNewCenter.x, sphereBeforeNewCenter.y, sphereBeforeNewCenter.z);
        Point afterNewPoint = new Point(sphereAfterNewCenter.x, sphereAfterNewCenter.y, sphereAfterNewCenter.z);
        int closeBeforeNode = voronoi.getClosestNode(beforeNewPoint);
        int closeAfterNode = voronoi.getClosestNode(afterNewPoint);
// Convert Atom, Vector3f snapTunnelMap to Vecotr3f[] initialStructurePositions
        List<Vector3f> listVec = snapMap.entrySet().stream().filter(o -> atomList.contains(o.getKey())).map(Map.Entry::getValue).collect(Collectors.toList());
        Vector3f[] positions = new Vector3f[listVec.size()];
        positions = listVec.toArray(positions);
        DelaunayTriangulator triangulator = new DelaunayTriangulator();

        Triangulation triangulation = triangulator.computeTriangulation(positions);

        List<Float> listRadii = snapMap.entrySet().stream().filter(o -> atomList.contains(o.getKey()))
                .map(Map.Entry::getKey).map(Atom::getType).map(AtomType::getVDWRadius).collect(Collectors.toList());
        float[] radii = ArrayUtils.toPrimitive(listRadii.toArray(new Float[0]), 0.0F);
        // Holes computation?
        HoleComputation.computeHoles(triangulation, radii);

        Graph<NodeDijkstra, EdgeWeighted> g = GraphDTConvertor.convert(triangulation, EdgeWeighted.class
        );
//        NarrowestSearch<NodeDijkstra, EdgeWeighted> ns = GraphDTConvertor.convert(triangulation, EdgeWeighted.class);
        NodeDijkstra activeSiteNode = null;
        NodeDijkstra endNode = null;
        for (NodeDijkstra n : g) {
            Tetrahedron t = (Tetrahedron) n.getReferenceObject();
            if (triangulation.vertexInside(t, sphereBeforeNewCenter)) {
                activeSiteNode = n;
            }
            if (triangulation.vertexInside(t, sphereAfterNewCenter)) {
                endNode = n;
            }
        }
//        List<List<NodeDijkstra>> pp = AdaptiveComputation.compute(g, ns, initialStructurePositions, activeSiteNode, endNode);
        AStarSearch<NodeDijkstra, EdgeWeighted> astar = new AStarSearch<NodeDijkstra, EdgeWeighted>();
        List<NodeDijkstra> path = astar.search(g, null, positions, activeSiteNode, endNode);
        List<Vector4f> listSpheres = new ArrayList<>();
        List<Integer> listEdges = new ArrayList<>();
        NodeDijkstra previous = null;
        for (NodeDijkstra n : path) {
            if (previous != null) {
                Tetrahedron t1 = (Tetrahedron) previous.getReferenceObject();
                Tetrahedron t2 = (Tetrahedron) n.getReferenceObject();
                // suppose these are neighbours
                Vector4f hole = t1.getHole(t2);
                if (hole != null) {
                    Vector4f sphere = t1.getHole(t2);
                    listSpheres.add(sphere);
                } else {
                    System.out.println("ERROR: Caver2TunnelSnapshot.createFrom");
                }
            }
            previous = n;
        }
        for (Vector4f sph : listSpheres) {
            Point point = new Point(sph.x, sph.y, sph.z);
            listEdges.add(voronoi.getClosestNode(point));
        }
        List<Vector3f> pathVecList = new ArrayList<>();
        if (listEdges.contains(closeBeforeNode) && listEdges.contains(closeAfterNode)) {
            if (Math.signum(listEdges.indexOf(closeBeforeNode) - listEdges.indexOf(closeAfterNode)) == -1.0) {
                for (int i = listEdges.indexOf(closeBeforeNode); i <= listEdges.indexOf(closeAfterNode); i += 1) {
                    Point newPoint = voronoi.getPoint(listEdges.get(i));
                    pathVecList.add(new Vector3f((float) newPoint.getX(), (float) newPoint.getY(), (float) newPoint.getZ()));
                }
            } else {
                for (int i = listEdges.indexOf(closeAfterNode); i <= listEdges.indexOf(closeBeforeNode); i += 1) {
                    Point newPoint = voronoi.getPoint(listEdges.get(i));
                    pathVecList.add(new Vector3f((float) newPoint.getX(), (float) newPoint.getY(), (float) newPoint.getZ()));
                }
            }
        }
        return pathVecList;
    }

    public List<Vector3f> getBetweenVecTunnelsDijkstra(List<Atom> atomList, Structure struct, Vector3f sphereBeforeNewCenter, Vector3f sphereAfterNewCenter) throws IOException, CalculationException {
        int snapId = struct.getAtomPositions().getSnapshotCount() - 1;
        VoronoiDiagram voronoi = getVoronoiDiagramMap().get(snapId);
        Point beforeNewPoint = new Point(sphereBeforeNewCenter.x, sphereBeforeNewCenter.y, sphereBeforeNewCenter.z);
        Point afterNewPoint = new Point(sphereAfterNewCenter.x, sphereAfterNewCenter.y, sphereAfterNewCenter.z);
        int closeBeforeNode = voronoi.getClosestNode(beforeNewPoint);
        int closeAfterNode = voronoi.getClosestNode(afterNewPoint);
        DijkstraTunnelComputation tc = new DijkstraTunnelComputation();
        Caver3 c3 = new Caver3();
        // nastaveni vypoctu - pro VD dulezite approximation radius
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class
        );
        File caver3Dir = new File((String) configuration.getParameter("CAVER_HOME_DIR"), Caver3.CAVER_3_DIR);
        File configFile = new File(caver3Dir.getAbsoluteFile(), Caver3.CONFIG_FILE);
        CalculationSettings cs = Caver3CalculationSettingsBuilder.initCalculationSettings(caver3Dir, caver3Dir, configFile);
        try {
            cs.readFile();
        } catch (Exception ex) {
        }
        cs.setNumberOfSpheres(1);
        cs.setShellRadius(10.0d);
        cs.setShellDepth(1.0d);
        // Or getCurrentKeyFramSafe() /!\
        MultipleFrameProvider rmd = new MultipleFrameProvider(struct.getSources(), atomList, Arrays.asList(struct.getAtomPositions().getSnapshotCount() - 1), cs);
        SnapId snap = SnapId.create(struct.getSources().get(0));
        MovingAtomsFromMemory ma = new MovingAtomsFromMemory(cs.getPeriodicTable(), cs, rmd);
        CaverCounter counter = new CaverCounter(1);
        MolecularSystem ms = ma.getMolecularSystem(snap);
//        double proteinR = ms.getProteinRadius(beforeNewPoint);
//        List<Vector3f> sphereList = new ArrayList<>();
//        Map<Point, Float> closeSphereMap = new HashMap<>();
//        computeTunnelsBlock(cs, vd, vd.getPoint(closeBeforeNode), snap, counter);
        voronoi.getDisbledNodes().clear();
        computeTunnelsBlock(cs, voronoi, beforeNewPoint, snap, counter);
//        for (caver.tunnels.Tunnel tunnel : tunnels.getTunnels()) {
//            Sphere sphere = tunnel.getBottleneck();
//            float dist = (float) sphere.distance(afterNewPoint);
//            closeSphereMap.put(sphere.getS(), dist);
//        }
//        Map<Point, Float> topDist = closeSphereMap.entrySet().stream()
//                .sorted(Map.Entry.comparingByValue())
//                .limit(1)
//                .collect(Collectors.toMap(
//                        Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
        List<Vector3f> pathVecList = new ArrayList<>();
        for (List<Integer> nodeList : nodeTunnels) {
            if (nodeList.contains(closeBeforeNode) && nodeList.contains(closeAfterNode)) {
                if (Math.signum(nodeList.indexOf(closeBeforeNode) - nodeList.indexOf(closeAfterNode)) == -1.0) {
                    for (int i = nodeList.indexOf(closeBeforeNode); i <= nodeList.indexOf(closeAfterNode); i += 1) {
                        Point newPoint = voronoi.getPoint(nodeList.get(i));
                        pathVecList.add(new Vector3f((float) newPoint.getX(), (float) newPoint.getY(), (float) newPoint.getZ()));
                    }
                } else {
                    for (int i = nodeList.indexOf(closeAfterNode); i <= nodeList.indexOf(closeBeforeNode); i += 1) {
                        Point newPoint = voronoi.getPoint(nodeList.get(i));
                        pathVecList.add(new Vector3f((float) newPoint.getX(), (float) newPoint.getY(), (float) newPoint.getZ()));
                    }
                }
            } else if (nodeList.contains(closeAfterNode)) {
                for (int neigh : voronoi.getNeighbours(closeBeforeNode)) {
                    if (nodeList.contains(neigh)) {
                        if (Math.signum(nodeList.indexOf(neigh) - nodeList.indexOf(closeAfterNode)) == -1.0) {
                            for (int i = nodeList.indexOf(neigh); i <= nodeList.indexOf(closeAfterNode); i += 1) {
                                Point newPoint = voronoi.getPoint(nodeList.get(i));
                                pathVecList.add(new Vector3f((float) newPoint.getX(), (float) newPoint.getY(), (float) newPoint.getZ()));
                            }
                        } else {
                            for (int i = nodeList.indexOf(closeAfterNode); i <= nodeList.indexOf(neigh); i += 1) {
                                Point newPoint = voronoi.getPoint(nodeList.get(i));
                                pathVecList.add(new Vector3f((float) newPoint.getX(), (float) newPoint.getY(), (float) newPoint.getZ()));
                            }
                        }
                    }
                }
            }
        }
//        return getVector(beforeNewPoint, topDist.entrySet().iterator().next().getKey());
        return pathVecList;
    }

    public Vector3f getVecBetweenSelectedVdvert(Structure structure, Vector3f sphereBeforeNewCenter, Vector3f sphereAfterNewCenter,
            Vector3f newSphereCenterToProject) {
        int snapId = structure.getAtomPositions().getSnapshotCount() - 1;
        List<Vector4f> spheres = getVoronoiSpheresSnapMap().get(snapId).get(structure);
        List<Integer> selectedNodeIndices = getSelectedActualNodeListMap().get(snapId);
        Map<Vector3f, Float> distMap = new HashMap<>();
        List<Vector3f> listVec = new ArrayList<>();
        Point point1 = null;
        Point point2 = null;
        for (int i = 0; i < spheres.size() - spheres.size() % 2; i += 2) {
            Vector4f s1 = spheres.get(i);
            Vector4f s2 = spheres.get(i + 1);
            Vector3f startPoint = new Vector3f(s1.x, s1.y, s1.z);
            Vector3f endPoint = new Vector3f(s2.x, s2.y, s2.z);

            point1 = new Point(s1.x, s1.y, s1.z);
            point2 = new Point(s2.x, s2.y, s2.z);
            int startActualNode = 0;
            int endActualNode = 0;
            if (NMAController.getDefault().getVoronoiDiagramMap().get(structure.getCurrentKeyframe()) != null) {
                startActualNode = NMAController.getDefault().getVoronoiDiagramMap().get(snapId).getClosestNode(point1);
                endActualNode = NMAController.getDefault().getVoronoiDiagramMap().get(snapId).getClosestNode(point2);
            }
            if (getNeighbourListByActualNodeMap().get(snapId) != null) {
                for (int j = 0; j < selectedNodeIndices.size() - 1; j += 1) {
                    if ((selectedNodeIndices.get(j) == startActualNode && selectedNodeIndices.get(j + 1) == endActualNode)
                            || (selectedNodeIndices.get(j) == endActualNode && selectedNodeIndices.get(j + 1) == startActualNode)) {
                        listVec.add(new Vector3f((float) point2.getX() - (float) point1.getX(),
                                (float) point2.getY() - (float) point1.getY(), (float) point2.getZ() - (float) point1.getZ()));
                    }
                }
            }
        }
        for (Vector3f vec : listVec) {
            distMap.put(vec, dist_to_segment_squared(newSphereCenterToProject.x, newSphereCenterToProject.y, newSphereCenterToProject.z,
                    (float) point1.getX(), (float) point1.getY(), (float) point1.getZ(),
                    (float) point2.getX(), (float) point2.getY(), (float) point2.getZ()));
        }
        Map<Vector3f, Float> topDist = distMap.entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .limit(1)
                .collect(Collectors.toMap(
                        Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
        return topDist.entrySet().iterator().next().getKey();
    }

    public Vector3f getVdSelectedVdLines(Structure struct, Vector3f sphereBeforeNewCenter, Vector3f sphereAfterNewCenter,
            Vector3f newSphereCenterToProject) {
        int snapId = struct.getAtomPositions().getSnapshotCount() - 1;
        List<List<Vector3f>> lineList = new ArrayList<>();
        VoronoiDiagram voronoiDiagram = getVoronoiDiagramMap().get(snapId);
        // outer nodes to start search from
        SortedSet<Integer> outerNodes = new TreeSet<>(voronoiDiagram.getOuterNodes());
        Point beforeNewPoint = new Point(sphereBeforeNewCenter.x, sphereBeforeNewCenter.y, sphereBeforeNewCenter.z);
        Point afterNewPoint = new Point(sphereAfterNewCenter.x, sphereAfterNewCenter.y, sphereAfterNewCenter.z);
        /**
         * Number of node in voronoi diagram is a key. Value is vector computed
         * from actual node and his parent
         */
        Map<Integer, Vector3f> vectorMap = new HashMap<>();

        Set<Integer> visited = new HashSet<>();
        Stack<Integer> toVisit = new Stack<>();
        toVisit.addAll(outerNodes); // initialize - add all outer nodes

        Vector3f previousVector = null;
        int step = 0;

        while (!toVisit.isEmpty()) {
            Integer actualNode = toVisit.pop();
            visited.add(actualNode);

            // Reset settings for each starting of new line from outer node
            if (outerNodes.contains(actualNode)) {

                previousVector = null;
                step = 0;
            }

            // Get neighbours
            for (int neighbour : voronoiDiagram.getNeighbours(actualNode)) {

                if (!visited.contains(neighbour)) {

                    Point actualPoint = voronoiDiagram.getPoint(actualNode);
                    Point neighbourPoint = voronoiDiagram.getPoint(neighbour);

                    Vector3f actualVector = getVector(actualPoint, neighbourPoint);

                    // Chose suitable. The one that is going towards the center of molecule
                    boolean pointIsCloserToAfterPoint = neighbourPoint.distance(afterNewPoint) < actualPoint.distance(afterNewPoint);
                    if (previousVector == null || (isDeviationLowerThan60Degrees(previousVector, actualVector) && pointIsCloserToAfterPoint
                            && actualVector.length() > 1)) {
                        previousVector = actualVector;
                        toVisit.add(neighbour);

                        List<Vector3f> pointList = new ArrayList<>();
                        pointList.add(new Vector3f((float) actualPoint.getX(), (float) actualPoint.getY(), (float) actualPoint.getZ()));
                        pointList.add(new Vector3f((float) neighbourPoint.getX(), (float) neighbourPoint.getY(), (float) neighbourPoint.getZ()));
                        lineList.add(pointList);
                        step++;
                        break;
                    }
                }
            }
        }
        List<List<Vector3f>> listSelectedLines = new ArrayList<>();
        List<Vector3f> listSelectedPoints = new ArrayList<>();
        for (List<Vector3f> listP : lineList) {
//            if (listP.contains(sphereBeforeNewCenter) || listP.contains(sphereAfterNewCenter)) {
            listSelectedPoints.addAll(listP);
            listSelectedLines.add(listSelectedPoints);
//            }
        }
        Map<Vector3f, Float> mapTest = new HashMap<>();
        if (!listSelectedLines.isEmpty()) {
            for (int i = 0; i < listSelectedLines.size(); i += 1) {
                for (int j = 0; j < listSelectedLines.get(i).size() - 1; j += 2) {
                    Vector3f vec1 = listSelectedLines.get(i).get(j);
                    Vector3f vec2 = listSelectedLines.get(i).get(j + 1);
                    Vector3f edgeVec = new Vector3f(vec2.x - vec1.x, vec2.y - vec1.y, vec2.z - vec1.z);
//                    mapTest.put(edgeVec, pDistance(newSphereCenterToProject.x, newSphereCenterToProject.y, newSphereCenterToProject.z,
//                            edgeVec.x, edgeVec.y, edgeVec.z));
                    mapTest.put(edgeVec, VecmathUtils.distance(vec1, sphereAfterNewCenter));
                }
            }
            Map<Vector3f, Float> topDist = mapTest.entrySet().stream()
                    .sorted(Map.Entry.comparingByValue())
                    .limit(1)
                    .collect(Collectors.toMap(
                            Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
            return topDist.entrySet().iterator().next().getKey();
        }
//        else {
//            Map<Vector3f, Float> mapTest2 = new HashMap<>();
//            for (List<Vector3f> listP : lineList) {
//                Vector3f vec1 = new Vector3f(listP.get(0).x, listP.get(0).y, listP.get(0).z);
//                Vector3f vec2 = new Vector3f(listP.get(1).x, listP.get(1).y, listP.get(1).z);
//                Vector3f edgeVec = new Vector3f(vec2.x - vec1.x, vec2.y - vec1.y, vec2.z - vec1.z);
//                mapTest2.put(edgeVec, pDistance(newSphereCenterToProject.x, newSphereCenterToProject.y, newSphereCenterToProject.z,
//                        edgeVec.x, edgeVec.y, edgeVec.z));
//            }
//            Map<Vector3f, Float> topDist2 = mapTest2.entrySet().stream()
//                    .sorted(Map.Entry.comparingByValue())
//                    .limit(1)
//                    .collect(Collectors.toMap(
//                            Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
//            return topDist2.entrySet().iterator().next().getKey();
//        }
        return new Vector3f();
    }

    public float dist_sq(float x1, float y1, float z1, float x2, float y2, float z2) {
        return ((x2 - x1) * (x2 - x1)) + ((y2 - y1) * (y2 - y1)) + ((z2 - z1) * (z2 - z1));
    }

    public float dist_to_segment_squared(float px, float py, float pz, float lx1, float ly1, float lz1, float lx2, float ly2, float lz2) {
        float line_dist = dist_sq(lx1, ly1, lz1, lx2, ly2, lz2);
        if (line_dist == 0) {
            return dist_sq(px, py, pz, lx1, ly1, lz1);
        }
        float t = ((px - lx1) * (lx2 - lx1) + (py - ly1) * (ly2 - ly1) + (pz - lz1) * (lz2 - lz1)) / line_dist;
        return dist_sq(px, py, pz, lx1 + t * (lx2 - lx1), ly1 + t * (ly2 - ly1), lz1 + t * (lz2 - lz1));
    }

    public Vector3f getBetweenNeighbourVdEdgesVec(Structure struct, Vector3f sphereBeforeNewCenter, Vector3f sphereAfterNewCenter) {
        VoronoiDiagram voronoi = getVoronoiDiagramMap().get(struct.getAtomPositions().getSnapshotCount() - 1);
        Point beforeNewPoint = new Point(sphereBeforeNewCenter.x, sphereBeforeNewCenter.y, sphereBeforeNewCenter.z);
        int closeBeforeNode = voronoi.getClosestNode(beforeNewPoint);
        List<Integer> neighsBefore = voronoi.getNeighbours(closeBeforeNode);
//        Vector3f betweenVector = new Vector3f(sphereAfterNewCenter.x - sphereBeforeNewCenter.x, sphereAfterNewCenter.y - sphereBeforeNewCenter.y,
//                sphereAfterNewCenter.z - sphereBeforeNewCenter.z);
        Map<Integer, Float> vecBNMap = new HashMap<>();
        Map<Integer, Vector3f> neighNewVecMap = new HashMap<>();
        for (Integer neigh : neighsBefore) {
//            float neighBn = vd.getBottleneckByNodes(closeBeforeNode, neigh).floatValue();
            float neighVertexRad = (float) voronoi.getVertexRadius(neigh);
            Point neighPoint = voronoi.getPoint(neigh);
            Vector3f newVec = new Vector3f((float) neighPoint.getX() - (float) beforeNewPoint.getX(),
                    (float) neighPoint.getY() - (float) beforeNewPoint.getY(),
                    (float) neighPoint.getZ() - (float) beforeNewPoint.getZ());
            vecBNMap.put(neigh,
                    neighVertexRad);
            neighNewVecMap.put(neigh, newVec);
        }
        Map<Integer, Float> topDist = vecBNMap.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                .limit(1)
                .collect(Collectors.toMap(
                        Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
        Map<Integer, Float> vecBNMap2 = new HashMap<>();
        Map<Integer, Vector3f> neighNewVecMap2 = new HashMap<>();
        Map<Integer, Float> topDist2 = new HashMap<>();
        if (neighNewVecMap.get(topDist.entrySet().iterator().next().getKey()).length() < 1) {
            List<Integer> neighNeighs = voronoi.getNeighbours(topDist.entrySet().iterator().next().getKey());
            for (Integer neigh : neighNeighs) {
//            float neighBn = vd.getBottleneckByNodes(closeBeforeNode, neigh).floatValue();
                float neighVertexRad = (float) voronoi.getVertexRadius(neigh);
                Point neighPoint = voronoi.getPoint(neigh);
                Vector3f newVec = new Vector3f((float) neighPoint.getX() - (float) beforeNewPoint.getX(),
                        (float) neighPoint.getY() - (float) beforeNewPoint.getY(),
                        (float) neighPoint.getZ() - (float) beforeNewPoint.getZ());
                vecBNMap2.put(neigh,
                        neighVertexRad);
                neighNewVecMap2.put(neigh, newVec);
            }
            topDist2 = vecBNMap.entrySet().stream()
                    .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                    .limit(11)
                    .collect(Collectors.toMap(
                            Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
            return neighNewVecMap2.get(topDist2.entrySet().iterator().next().getKey());
        }
        return neighNewVecMap.get(topDist2.entrySet().iterator().next().getKey());
    }

    public ArrayList<Vector4f> compSphereVecVoronoiSolution6Proj(Tunnel tunnel, HashMap<Atom, Vector3f> posTunnel, HashMap<Atom, Vector3f> snapTempMap,
            Structure struct) throws IOException, CalculationException {
        HashMap<Vector4f, HashSet<Residue>> sphereResidueMapByStructTemp = new HashMap<>();
        // Iterating over temp tunnelSnap and corresponding initial position tunnel
        HashMap<Atom, Vector3f> displMap = new HashMap<>();
        for (Atom atom : posTunnel.keySet()) {
            Vector3f temp = new Vector3f(snapTempMap.get(atom));
            temp.sub(posTunnel.get(atom));
            displMap.put(atom, temp);
        }
        // Becareful, tunnelSnapshot is a Lsit for Trajectories!
        // Once the displaced sphere sphere is obtained, recalculate the closest structureAllAtoms for the new tunnel (sphere fitting)
        compSphereAtomList = new ArrayList<>();
        HashMap<Vector4f, List<Atom>> sphereAtomListMap = new HashMap<>();
        for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(tunnel)).getSpheres()) {
            // Compute the distance from the sphere to know which atom position belong to which sphere
            Vector3f realCenter = new Vector3f(sphere.getX(), sphere.getY(), sphere.getZ());
            // Old Sphere atom detection
            List<Atom> sphereAtomList = new ArrayList<>();
            HashSet<Residue> resSet = new HashSet<>();
            for (Atom atom : posTunnel.keySet()) {
                double dist = Math.abs(VecmathUtils.distance(realCenter, posTunnel.get(atom)));
                double epsilon = 0.;
                if (dist >= sphere.getW()) {
                    epsilon = 2.8;
                } else {
                    epsilon = 1e-30 * dist;
                }
                if (Math.abs(dist - sphere.getW()) <= epsilon) {
                    compSphereAtomList.add(atom);
                    resSet.add(atom.getResidue());
                    Vector3f centerDispl = new Vector3f(displMap.get(atom));
                    sphereDispMap.put(atom, centerDispl);
                    sphereAtomList.add(atom);
                }
            }
            sphereAtomListMap.put(sphere, sphereAtomList);
            sphereResidueMapByStructTemp.put(sphere, resSet);
            // Get sphere structureAllAtoms and compute there local avg displacemnt
            double vecX = 0.;
            double vecY = 0.;
            double vecZ = 0.;
            for (Atom at : sphereAtomList) {
                vecX += displMap.get(at).x;
                vecY += displMap.get(at).y;
                vecZ += displMap.get(at).z;
            }
            Vector3f aveDispl = new Vector3f((float) vecX / sphereAtomList.size(), (float) vecY / sphereAtomList.size(), (float) vecZ / sphereAtomList.size());
            Vector3f newCenter = new Vector3f(realCenter.x + aveDispl.x, realCenter.y + aveDispl.y, realCenter.z + aveDispl.z);
            compSphereCenterMap.put(sphere, newCenter);
        }
        sphereResidueMapByStruct.put(getSelectedStructure(), sphereResidueMapByStructTemp);
        computeVoronoiDiagram(struct, compSphereAtomList);
        visualizeVoronoiDiagram(struct, struct.getAtomPositions().getSnapshotCount() - 1/*, tunnel.getTunnelSnapshotById(0).getSpheres()*/);
        // Get closest Voronoi Vertex from average displaced Sphere center
        HashMap<Vector4f, Double> centerDistMap = new HashMap<>();
        ArrayList<Vector4f> sphereList = new ArrayList<>();
        List<Integer> selectedActualNodeList = new ArrayList<>();
        LinkedHashMap<Integer, Vector4f> selectedSphereListMap = new LinkedHashMap<>();
        LinkedHashMap<Integer, Vector4f> selectedNewSphereListMap = new LinkedHashMap<>();
        int sphereCpt = 0;
        for (Vector4f sphere : compSphereCenterMap.keySet()) {
            for (Vector4f vdVertex : getVoronoiSpheresSnapMap().get(struct.getAtomPositions().getSnapshotCount() - 1).get(struct)) {
                double dist = Math.abs(VecmathUtils.distance(compSphereCenterMap.get(sphere), new Vector3f(vdVertex.x, vdVertex.y, vdVertex.z)));
                centerDistMap.put(vdVertex, dist);
            }
            Map<Vector4f, Double> topDist = centerDistMap.entrySet().stream()
                    //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                    .sorted(Map.Entry.comparingByValue())
                    //                    .filter(o -> o.getValue() <= vertexThreshold)
                    .limit(1)
                    .collect(Collectors.toMap(
                            Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
            // newRadius: Re-identify structureAllAtoms closest to the newly placed sphere
            // Here tpoDist has limit(1)
            for (Entry<Vector4f, Double> entryMap : topDist.entrySet()) {
                if (entryMap.getValue() <= vertexThreshold) {
                    Vector3f newCenter = new Vector3f(entryMap.getKey().x, entryMap.getKey().y, entryMap.getKey().z);
                    float minDist = Float.MAX_VALUE;
                    HashMap<Atom, Float> atomDistMap = new HashMap<>();
                    for (Atom atom : compSphereAtomList) {
                        float dist = Math.abs(VecmathUtils.distance(newCenter, snapTempMap.get(atom)));
                        float rad = Math.abs(dist - atom.getType().getVDWRadius());
                        atomDistMap.put(atom, rad);
                        if (rad < minDist) {
                            minDist = rad;
                        }
                    }
                    Map<Atom, Float> topDistAtom = atomDistMap.entrySet().stream()
                            //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                            .sorted(Map.Entry.comparingByValue())
                            .limit(1)
                            .collect(Collectors.toMap(
                                    Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
                    ArrayList<Atom> atomSel = new ArrayList<>();
                    float radius = 0f;
                    for (Entry<Atom, Float> entryAtom : topDistAtom.entrySet()) {
                        atomSel.add(entryAtom.getKey());
                        radius = calculateAtomRadiusVdw(entryAtom, snapTempMap, newCenter);
                    }
                    Vector4f newSphere = new Vector4f(newCenter.x, newCenter.y, newCenter.z, radius);
                    sphereList.add(newSphere);
                    sphereAtomMap.put(sphere, atomSel);

                    // Add selected vdVertices to vd colorMap
                    Point point = new Point(newCenter.x, newCenter.y, newCenter.z);
                    int actualNode = getVoronoiDiagramMap().get(struct.getAtomPositions().getSnapshotCount() - 1).getClosestNode(point);
                    selectedActualNodeList.add(actualNode);
                    selectedSphereListMap.put(sphereCpt, sphere);
                    selectedNewSphereListMap.put(sphereCpt, newSphere);
                    selectedActualNodeListMap.put(struct.getAtomPositions().getSnapshotCount() - 1, selectedActualNodeList);
                    selectedSphereMap.put(struct.getAtomPositions().getSnapshotCount() - 1, selectedSphereListMap);
                    selectedNewSphereMap.put(struct.getAtomPositions().getSnapshotCount() - 1, selectedNewSphereListMap);
                }
            }
            sphereCpt += 1;
        }
        Vector4f sphereNewAfter;
        Vector4f sphereAfter;
        Vector3f sphereBeforeNewCenter;
        Vector3f sphereAfterNewCenter;
        Vector3f sphereBeforeCenter;
        Vector3f sphereAfterCenter;
        Vector3f betweenVec = null;
        for (Vector4f sphere : compSphereCenterMap.keySet()) {
            Vector4f sphereNewBefore = new Vector4f();
            Vector4f sphereBefore = new Vector4f();
            if (!selectedSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1).containsValue(sphere)) {
                int pos = new ArrayList<>(compSphereCenterMap.keySet()).indexOf(sphere);
                LinkedHashMap<Integer, Vector4f> testMapBefore = selectedSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1).entrySet().stream()
                        .sorted(Map.Entry.comparingByKey(Comparator.reverseOrder()))
                        .filter(o -> o.getKey() <= pos)
                        .limit(1)
                        .collect(Collectors.toMap(
                                Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
                LinkedHashMap<Integer, Vector4f> testMapAfter = selectedSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1).entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .filter(o -> o.getKey() >= pos)
                        .limit(1)
                        .collect(Collectors.toMap(
                                Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
                LinkedHashMap<Integer, Vector4f> testMapNewBefore = selectedNewSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1).entrySet().stream()
                        .sorted(Map.Entry.comparingByKey(Comparator.reverseOrder()))
                        .filter(o -> o.getKey() <= pos)
                        .limit(2)
                        .collect(Collectors.toMap(
                                Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
                LinkedHashMap<Integer, Vector4f> testMapNewAfter = selectedNewSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1).entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .filter(o -> o.getKey() >= pos)
                        .limit(1)
                        .collect(Collectors.toMap(
                                Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
                if (!testMapAfter.isEmpty() && !testMapAfter.containsValue(null)) {
                    sphereNewAfter = testMapNewAfter.values().iterator().next();
                    sphereAfter = testMapAfter.values().iterator().next();
                } else {
                    sphereNewBefore = selectedNewSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1)
                            .get(selectedNewSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1).size() - 2);
                    sphereNewAfter = selectedNewSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1)
                            .get(selectedNewSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1).size() - 1);
                    Entry<Integer, Vector4f> myEntryAfter = (Entry<Integer, Vector4f>) selectedSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1)
                            .entrySet().toArray()[selectedSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1).size() - 1];
                    sphereAfter = myEntryAfter.getValue();
                    testMapAfter.put(pos, sphereAfter);
                    Entry<Integer, Vector4f> myEntryBefore = (Entry<Integer, Vector4f>) selectedSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1)
                            .entrySet().toArray()[selectedSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1).size() - 2];
                    sphereBefore = myEntryBefore.getValue();
                }
                if (!testMapBefore.isEmpty() && sphereBefore.w == 0.0f) {
                    sphereNewBefore = testMapNewBefore.values().iterator().next();
                    sphereBefore = testMapBefore.values().iterator().next();
                }
//                    else if (!testMapAfter.isEmpty() && !testMapAfter.containsValue(null)) {
//                    Iterator mapItNew = selectedNewSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1).values().iterator();
//                    sphereNewBefore = (Vector4f) mapItNew.next();
//                    sphereNewAfter = (Vector4f) mapItNew.next();
//                    Iterator mapIt = selectedSphereMap.get(struct.getAtomPositions().getSnapshotCount() - 1).values().iterator();
//                    sphereBefore = (Vector4f) mapIt.next();
//                    sphereAfter = (Vector4f) mapIt.next();
//                }
                sphereBeforeNewCenter = new Vector3f(sphereNewBefore.x, sphereNewBefore.y, sphereNewBefore.z);
                sphereAfterNewCenter = new Vector3f(sphereNewAfter.x, sphereNewAfter.y, sphereNewAfter.z);
                sphereBeforeCenter = new Vector3f(sphereBefore.x, sphereBefore.y, sphereBefore.z);
                sphereAfterCenter = new Vector3f(sphereAfter.x, sphereAfter.y, sphereAfter.z);
//                betweenVec = getBetweenVdEdgesVec(sphereBeforeNewCenter, sphereAfterNewCenter);
//                betweenVec = getBetweenNeighbourVdEdgesVec(struct, sphereBeforeNewCenter, sphereAfterNewCenter);
//                betweenVec = getBetweenVecTunnelsDijkstra(compSphereAtomList, struct, sphereBeforeNewCenter, sphereAfterNewCenter);
//                betweenVec = getVdSelectedVdLines(struct, sphereBeforeNewCenter, sphereAfterNewCenter, compSphereCenterMap.get(sphere));
//                betweenVec = getVecBetweenSelectedVdvert(struct, sphereBeforeNewCenter, sphereAfterNewCenter, compSphereCenterMap.get(sphere));
                int snapId = struct.getAtomPositions().getSnapshotCount() - 1;
                VoronoiDiagram voronoi = getVoronoiDiagramMap().get(snapId);
                Point beforePoint = new Point(sphereBeforeCenter.x, sphereBeforeCenter.y, sphereBeforeCenter.z);
                Point afterPoint = new Point(sphereAfterCenter.x, sphereAfterCenter.y, sphereAfterCenter.z);
                int closeBeforeNode = 0;
                int closeAfterNode = 0;
                if (voronoi.getClosestNode(beforePoint) != null) {
                    closeBeforeNode = voronoi.getClosestNode(beforePoint);
                }
                if (voronoi.getClosestNode(afterPoint) != null) {
                    closeAfterNode = voronoi.getClosestNode(afterPoint);
                }
                if (voronoi.areConnected(closeAfterNode, closeBeforeNode)) {
                    // The two spheres are consecutive
                    betweenVec = getBetweenVdEdgesVec(sphereBeforeNewCenter, sphereAfterNewCenter);
                } //                else {
                //                    betweenVec = getBetweenVdEdgesVec(sphereBeforeNewCenter, sphereAfterNewCenter);
                //                }
                else {
//                    computeVoronoiDiagram(struct, compSphereAtomList);
//                    List<Vector3f> betweenVecList = getBetweenVecTunnelsDijkstra(compSphereAtomList, struct, sphereBeforeCenter, sphereAfterCenter);
//                    List<Vector3f> betweenVecList = getBetweenVecListAstarApi(compSphereAtomList, snapTempMap, struct, sphereBeforeCenter, sphereAfterCenter);
//                    List<Vector3f> betweenVecList = getBetweenVecListDijkstraBubble(compSphereAtomList, snapTempMap, struct, sphereBeforeCenter, sphereAfterCenter);
//                    List<Vector3f> betweenVecList = shortestPathDijkstraTest(struct, sphereBeforeCenter, sphereAfterCenter);
                    List<Integer> betweenVecListLabel = new ArrayList<>(myDijkstraTest(struct, sphereBeforeCenter, sphereAfterCenter).keySet());
                    List<Integer> betweenVecListLabelTest = new ArrayList<>(shortestPathDijkstra(struct, sphereBeforeCenter, sphereAfterCenter).keySet());

                    badActualNodeListMap.put(struct.getAtomPositions().getSnapshotCount() - 1, betweenVecListLabel);
                    List<Vector3f> betweenVecList = new ArrayList<>();
                    Map<Vector3f, Entry<Point, Point>> betweenPointMap = new HashMap<>();
                    Point start = null;
                    Point end = null;
                    for (int j = 0; j < betweenVecListLabel.size() - 1; j += 1) {
                        start = voronoi.getPoint(betweenVecListLabel.get(j));
                        end = voronoi.getPoint(betweenVecListLabel.get(j + 1));
                        betweenVecList.add(new Vector3f((float) end.getX() - (float) start.getX(), (float) end.getY() - (float) start.getY(),
                                (float) end.getZ() - (float) start.getZ()));
                        betweenPointMap.put(new Vector3f((float) end.getX() - (float) start.getX(), (float) end.getY() - (float) start.getY(),
                                (float) end.getZ() - (float) start.getZ()), new SimpleEntry<>(start, end));
                    }
                    Map<Vector3f, Float> closestVecToNewSphereMap = new HashMap<>();
                    for (Vector3f vec : betweenVecList) {
//                        closestVecToNewSphereMap.put(vec, dist_to_segment_squared(compSphereCenterMap.get(sphere).x, compSphereCenterMap.get(sphere).y, compSphereCenterMap.get(sphere).z,
//                                (float) start.getX(), (float) start.getY(), (float) start.getZ(),
//                                (float) end.getX(), (float) end.getY(), (float) end.getZ()));
                        if (!vec.equals(getBetweenVdEdgesVec(sphereBeforeNewCenter, sphereAfterNewCenter))
                                && !getDeviation(vec, getBetweenVdEdgesVec(sphereBeforeNewCenter, sphereAfterNewCenter)).isNaN()) {
                            closestVecToNewSphereMap.put(vec, getDeviation(vec, getBetweenVdEdgesVec(sphereBeforeNewCenter, sphereAfterNewCenter)).floatValue());
                        } else if (vec.equals(getBetweenVdEdgesVec(sphereBeforeNewCenter, sphereAfterNewCenter))
                                || getDeviation(vec, getBetweenVdEdgesVec(sphereBeforeNewCenter, sphereAfterNewCenter)).isNaN()) {
                            closestVecToNewSphereMap.put(vec, 0f);
                        }
                    }
                    Comparator<Vector3f> vecCopmparator = (p1, p2) -> {
                        final Point startP1 = betweenPointMap.get(p1).getKey();
                        final Point endP1 = betweenPointMap.get(p1).getValue();
                        Double distP1 = (double) dist_to_segment_squared(compSphereCenterMap.get(sphere).x, compSphereCenterMap.get(sphere).y, compSphereCenterMap.get(sphere).z,
                                (float) startP1.getX(), (float) startP1.getY(), (float) startP1.getZ(),
                                (float) endP1.getX(), (float) endP1.getY(), (float) endP1.getZ());
                        final Point startP2 = betweenPointMap.get(p2).getKey();
                        final Point endP2 = betweenPointMap.get(p2).getValue();
                        Double distP2 = (double) dist_to_segment_squared(compSphereCenterMap.get(sphere).x, compSphereCenterMap.get(sphere).y, compSphereCenterMap.get(sphere).z,
                                (float) startP2.getX(), (float) startP2.getY(), (float) startP2.getZ(),
                                (float) endP2.getX(), (float) endP2.getY(), (float) endP2.getZ());
                        return distP1.compareTo(distP2);
                    };

                    Map<Vector3f, Float> topDistVec = closestVecToNewSphereMap.entrySet().stream()
                            .sorted(Map.Entry.<Vector3f, Float>comparingByValue()
                                    .thenComparing(Map.Entry.comparingByKey(vecCopmparator)))
                            //                            .sorted(Map.Entry.<Vector3f, Float>comparingByKey(vecCopmparator)
                            //                                    .thenComparing(Map.Entry.comparingByValue()))
                            //                                    .sorted(Map.Entry.comparingByKey(vecCopmparator))
                            //                            .sorted(Map.Entry.comparingByValue())
                            //                            .filter(o -> o.getKey().length() < 0.01)
                            //                            .limit(3)
                            .collect(Collectors.toMap(
                                    Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
                    if (betweenVecListLabel.size() == 1) {
                        betweenVec = getBetweenVdEdgesVec(sphereBeforeNewCenter, sphereAfterNewCenter);
                    } else if (!topDistVec.isEmpty()) {
                        betweenVec = topDistVec.keySet().iterator().next();
                    } else {
                        betweenVec = null;
                    }
//                    if (!betweenVecList.isEmpty()) {
//                        betweenVec = betweenVecList.get(2);
//                    } else {
//                        betweenVec = getBetweenVdEdgesVec(sphereBeforeNewCenter, sphereAfterNewCenter);
//                    }
                }
                // Project Bad sphere onto Vec between 2 good spheres
                // A + dot(AP,AB) / dot(AB,AB) * AB
                Vector3f ap = new Vector3f(compSphereCenterMap.get(sphere));
                ap.sub(sphereBeforeNewCenter);
                float dot = ap.dot(betweenVec) / betweenVec.dot(betweenVec);
                Vector3f test = new Vector3f(betweenVec.x * dot, betweenVec.y * dot, betweenVec.z * dot);
                Vector3f projCenter = new Vector3f(sphereBeforeNewCenter.x + test.x, sphereBeforeNewCenter.y + test.y, sphereBeforeNewCenter.z + test.z);
                float minDist = Float.MAX_VALUE;
                HashMap<Atom, Float> atomDistMap = new HashMap<>();
                for (Atom atom : compSphereAtomList) {
                    float dist = Math.abs(VecmathUtils.distance(projCenter, snapTempMap.get(atom)));
                    float rad = Math.abs(dist - atom.getType().getVDWRadius());
                    atomDistMap.put(atom, rad);
                    if (rad < minDist) {
                        minDist = rad;
                    }
                }
                Map<Atom, Float> topDistAtom = atomDistMap.entrySet().stream()
                        .sorted(Map.Entry.comparingByValue())
                        .limit(1)
                        .collect(Collectors.toMap(
                                Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
                ArrayList<Atom> atomSel = new ArrayList<>();
                float radius = 0f;
                for (Entry<Atom, Float> entryAtom : topDistAtom.entrySet()) {
                    atomSel.add(entryAtom.getKey());
                    radius = calculateAtomRadiusVdw(entryAtom, snapTempMap, projCenter);
                }
                Vector4f newSphere = new Vector4f(projCenter.x, projCenter.y, projCenter.z, radius);
                sphereList.add(pos, newSphere);
                sphereAtomMap.put(sphere, atomSel);
                // Centerline Visualisation
                Point point = new Point(projCenter.x, projCenter.y, projCenter.z);
                int actualNode = 0;
                if (getVoronoiDiagramMap().get(struct.getAtomPositions().getSnapshotCount() - 1).getClosestNode(point) != null) {
                    actualNode = getVoronoiDiagramMap().get(struct.getAtomPositions().getSnapshotCount() - 1).getClosestNode(point);
                }
                selectedActualNodeList.add(pos, actualNode);
//                selectedSphereListMap.put(pos, sphere);
                selectedNewSphereListMap.put(pos, newSphere);
                selectedActualNodeListMap.put(struct.getAtomPositions().getSnapshotCount() - 1, selectedActualNodeList);
//                selectedSphereMap.put(struct.getAtomPositions().getSnapshotCount() - 1, selectedSphereListMap);
                selectedNewSphereMap.put(struct.getAtomPositions().getSnapshotCount() - 1, selectedNewSphereListMap);
            }
        }
        return sphereList;
    }

    public ArrayList<Vector4f> compSphereVecVoronoiSolution4(Tunnel tunnel, HashMap<Atom, Vector3f> posTunnel, HashMap<Atom, Vector3f> snapTempMap,
            Structure struct) {
        HashMap<Vector4f, HashSet<Residue>> sphereResidueMapByStructTemp = new HashMap<>();
        // Iterating over temp tunnelSnap and corresponding initial position tunnel
        HashMap<Atom, Vector3f> displMap = new HashMap<>();
        for (Atom atom : posTunnel.keySet()) {
            Vector3f temp = new Vector3f(snapTempMap.get(atom));
            temp.sub(posTunnel.get(atom));
            displMap.put(atom, temp);
        }
        // Becareful, tunnelSnapshot is a Lsit for Trajectories!
        // Once the displaced sphere sphere is obtained, recalculate the closest structureAllAtoms for the new tunnel (sphere fitting)
        compSphereAtomList = new ArrayList<>();
        HashMap<Vector4f, List<Atom>> sphereAtomListMap = new HashMap<>();
        for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(tunnel)).getSpheres()) {
            // Compute the distance from the sphere to know which atom position belong to which sphere
            Vector3f realCenter = new Vector3f(sphere.getX(), sphere.getY(), sphere.getZ());
            // Old Sphere atom detection
            List<Atom> sphereAtomList = new ArrayList<>();
            HashSet<Residue> resSet = new HashSet<>();
            for (Atom atom : posTunnel.keySet()) {
                double dist = Math.abs(VecmathUtils.distance(realCenter, posTunnel.get(atom)));
                double epsilon = 0.;
                if (dist >= sphere.getW()) {
                    epsilon = 2.8;
                } else {
                    epsilon = 1e-30 * dist;
                }
                if (Math.abs(dist - sphere.getW()) <= epsilon) {
                    compSphereAtomList.add(atom);
                    resSet.add(atom.getResidue());
                    Vector3f centerDispl = new Vector3f(displMap.get(atom));
                    sphereDispMap.put(atom, centerDispl);
                    sphereAtomList.add(atom);
                }
            }
            sphereAtomListMap.put(sphere, sphereAtomList);
            sphereResidueMapByStructTemp.put(sphere, resSet);
            // Get sphere structureAllAtoms and compute there local avg displacemnt
            double vecX = 0.;
            double vecY = 0.;
            double vecZ = 0.;
            for (Atom at : sphereAtomList) {
                vecX += displMap.get(at).x;
                vecY += displMap.get(at).y;
                vecZ += displMap.get(at).z;
            }
            Vector3f aveDispl = new Vector3f((float) vecX / sphereAtomList.size(), (float) vecY / sphereAtomList.size(), (float) vecZ / sphereAtomList.size());
            Vector3f newCenter = new Vector3f(realCenter.x + aveDispl.x, realCenter.y + aveDispl.y, realCenter.z + aveDispl.z);
            compSphereCenterMap.put(sphere, newCenter);
        }
        sphereResidueMapByStruct.put(struct, sphereResidueMapByStructTemp);
        computeVoronoiDiagram(struct, compSphereAtomList);
        visualizeVoronoiDiagram(struct, struct.getAtomPositions().getSnapshotCount() - 1/*, tunnel.getTunnelSnapshotById(0).getSpheres()*/);
        // Get closest Voronoi Vertex from average displaced Sphere center
        HashMap<Vector4f, Double> centerDistMap = new HashMap<>();
        ArrayList<Vector4f> sphereList = new ArrayList<>();
        HashMap<Integer, Vector4f> selectedVertexIndexMap = new HashMap<>();
        List<Integer> selectedEdgeIndexList = new ArrayList<>();
        List<Integer> selectedActualNodeList = new ArrayList<>();
        for (Vector4f sphere : compSphereCenterMap.keySet()) {
            for (Vector4f vdVertex : getVoronoiSpheresSnapMap().get(struct.getAtomPositions().getSnapshotCount() - 1).get(struct)) {
                double dist = Math.abs(VecmathUtils.distance(compSphereCenterMap.get(sphere), new Vector3f(vdVertex.x, vdVertex.y, vdVertex.z)));
                centerDistMap.put(vdVertex, dist);
            }
            Map<Vector4f, Double> topDist = centerDistMap.entrySet().stream()
                    //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                    .sorted(Map.Entry.comparingByValue())
                    .filter(o -> o.getValue() <= vertexThreshold)
                    .limit(1)
                    .collect(Collectors.toMap(
                            Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
            // newRadius: Re-identify structureAllAtoms closest to the newly placed sphere
            // Here tpoDist has limit(1)
            for (Entry<Vector4f, Double> entryMap : topDist.entrySet()) {
                Vector3f newCenter = new Vector3f(entryMap.getKey().x, entryMap.getKey().y, entryMap.getKey().z);
                float minDist = Float.MAX_VALUE;
                HashMap<Atom, Float> atomDistMap = new HashMap<>();
                for (Atom atom : compSphereAtomList) {
                    float dist = Math.abs(VecmathUtils.distance(newCenter, snapTempMap.get(atom)));
                    float rad = Math.abs(dist - atom.getType().getVDWRadius());
                    atomDistMap.put(atom, rad);
                    if (rad < minDist) {
                        minDist = rad;
                    }
                }
                Map<Atom, Float> topDistAtom = atomDistMap.entrySet().stream()
                        //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                        .sorted(Map.Entry.comparingByValue())
                        .limit(1)
                        .collect(Collectors.toMap(
                                Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
                ArrayList<Atom> atomSel = new ArrayList<>();
                float radius = 0f;
                for (Entry<Atom, Float> entryAtom : topDistAtom.entrySet()) {
                    atomSel.add(entryAtom.getKey());
                    radius = calculateAtomRadiusVdw(entryAtom, snapTempMap, newCenter);
                }
                Vector4f newSphere = new Vector4f(newCenter.x, newCenter.y, newCenter.z, radius);
                sphereList.add(newSphere);
                sphereAtomMap.put(sphere, atomSel);

                // Add selected vdVertices to vd colorMap
                selectedVertexIndexMap.put(getVoronoiSpheresSnapMap().get(struct.getAtomPositions().getSnapshotCount() - 1)
                        .get(struct).indexOf(entryMap.getKey()), entryMap.getKey());
                selectedEdgeIndexList.add(getVoronoiSpheresSnapMap().get(struct.getAtomPositions().getSnapshotCount() - 1)
                        .get(struct).indexOf(entryMap.getKey()));
                Point point = new Point(newCenter.x, newCenter.y, newCenter.z);
                int actualNode = getVoronoiDiagramMap().get(struct.getAtomPositions().getSnapshotCount() - 1).getClosestNode(point);
                selectedActualNodeList.add(actualNode);
                selectedVdSphereMap.put(struct.getAtomPositions().getSnapshotCount() - 1, selectedVertexIndexMap);
                selectedVdEdgeListMap.put(struct.getAtomPositions().getSnapshotCount() - 1, selectedEdgeIndexList);
                selectedActualNodeListMap.put(struct.getAtomPositions().getSnapshotCount() - 1, selectedActualNodeList);
            }
        }
        return sphereList;
    }

    public ArrayList<Vector4f> compSphereVecVoronoiSolution3(Tunnel tunnel, HashMap<Atom, Vector3f> posTunnel, HashMap<Atom, Vector3f> snapTempMap,
            Structure struct) {
        // Get 3 closest atomsto the initial sphere
        // Iterating over temp tunnelSnap and corresponding initial position tunnel
        HashMap<Atom, Vector3f> displMap = new HashMap<>();
        for (Atom atom : posTunnel.keySet()) {
            Vector3f temp = new Vector3f(snapTempMap.get(atom));
            temp.sub(posTunnel.get(atom));
            displMap.put(atom, temp);
        }
        // Becareful, tunnelSnapshot is a Lsit for Trajectories!
        // Once the displaced sphere sphere is obtained, recalculate the closest structureAllAtoms for the new tunnel (sphere fitting)
        compSphereAtomList = new ArrayList<>();
        HashMap<Vector4f, List<Atom>> sphereAtomListMap = new HashMap<>();
        HashMap<Vector4f, List<Atom>> sphereClosestAtomMap = new HashMap<>();
        for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(tunnel)).getSpheres()) {
            // Compute the distance from the sphere to know which atom position belong to which sphere
            Vector3f realCenter = new Vector3f(sphere.getX(), sphere.getY(), sphere.getZ());
            // Old Sphere atom detection
            HashSet<Residue> resSet = new HashSet<>();
            HashMap<Atom, Float> atomDistMap = new HashMap<>();
            List<Atom> sphereAtomList = new ArrayList<>();
            for (Atom atom : posTunnel.keySet()) {
                double dist = Math.abs(VecmathUtils.distance(realCenter, posTunnel.get(atom)));
                double epsilon = 0.;
                if (dist >= sphere.getW()) {
                    epsilon = 2.8;
                } else {
                    epsilon = 1e-30 * dist;
                }
                if (Math.abs(dist - sphere.getW()) <= epsilon) {
                    compSphereAtomList.add(atom);
                    resSet.add(atom.getResidue());
                    Vector3f centerDispl = new Vector3f(displMap.get(atom));
                    sphereDispMap.put(atom, centerDispl);
                    atomDistMap.put(atom, (float) Math.abs(dist - sphere.getW()));
                    sphereAtomList.add(atom);
                }
            }
            sphereAtomListMap.put(sphere, sphereAtomList);
            Map<Atom, Float> topDistAtom = atomDistMap.entrySet().stream()
                    //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                    .sorted(Map.Entry.comparingByValue())
                    .limit(3)
                    .collect(Collectors.toMap(
                            Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
            Iterator distAtomIt = topDistAtom.entrySet().iterator();
            List<Atom> atomList = new ArrayList<>();
            while (distAtomIt.hasNext()) {
                Entry<Atom, Float> entry = (Entry<Atom, Float>) distAtomIt.next();
                atomList.add(entry.getKey());
            }
            sphereClosestAtomMap.put(sphere, atomList);
        }
        computeVoronoiDiagram(struct, compSphereAtomList);
        visualizeVoronoiDiagram(struct, struct.getAtomPositions().getSnapshotCount() - 1);
        ArrayList<Vector4f> sphereList = new ArrayList<>();
        List<Integer> selectedActualNodeList = new ArrayList<>();
        HashMap<Vector4f, Map<Vector4f, Float>> vertexDistMap = new HashMap<>();
        HashMap<Vector4f, ArrayList<Atom>> vertexClosestAtomMap = new HashMap<>();
        for (Vector4f vdVertex : getVoronoiSpheresSnapMap().get(struct.getAtomPositions().getSnapshotCount() - 1).get(struct)) {
            HashMap<Atom, Float> atomDistanceMap = new HashMap<>();
            Vector3f vdVertexVec = new Vector3f(vdVertex.x, vdVertex.y, vdVertex.z);
            for (Atom atom : compSphereAtomList) {
                float dist = Math.abs(VecmathUtils.distance(vdVertexVec, snapTempMap.get(atom)));
                float rad = Math.abs(dist - atom.getType().getVDWRadius());
                atomDistanceMap.put(atom, rad);
            }
            Map<Atom, Float> topDistAtom = atomDistanceMap.entrySet().stream()
                    //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                    .sorted(Map.Entry.comparingByValue())
                    .limit(3)
                    .collect(Collectors.toMap(
                            Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
            // Loop over the 3 closest structureAllAtoms to the vdVertex and test if they are 3 in the sphere closest structureAllAtoms
            vertexClosestAtomMap.put(vdVertex, new ArrayList<>(topDistAtom.keySet()));
            HashMap<Vector4f, Float> sphereVertexDistMap = new HashMap<>();
            for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(tunnel)).getSpheres()) {
                if (sphereClosestAtomMap.get(sphere).containsAll(topDistAtom.keySet())) {
                    // Best Match, all 3 structureAllAtoms closest to current vdVertex are also closest to given sphere
                    Vector3f newCenter = new Vector3f(vdVertex.x, vdVertex.y, vdVertex.z);
                    Float radius = calculateRadiusFromCenter(newCenter, snapTempMap);
                    sphereList.add(new Vector4f(vdVertex.x, vdVertex.y, vdVertex.z, radius));
                    Point point = new Point(newCenter.x, newCenter.y, newCenter.z);
                    int actualNode = getVoronoiDiagramMap().get(struct.getAtomPositions().getSnapshotCount() - 1).getClosestNode(point);
                    selectedActualNodeList.add(actualNode);
                } else {
                    // Find the 2 closest structureAllAtoms VD vertex to the newCenter
                    // Get average sphere center displacement
                    double vecX = 0.;
                    double vecY = 0.;
                    double vecZ = 0.;
                    for (Atom at : sphereAtomListMap.get(sphere)) {
                        vecX += displMap.get(at).x;
                        vecY += displMap.get(at).y;
                        vecZ += displMap.get(at).z;
                    }
                    Vector3f aveDispl = new Vector3f((float) vecX / sphereAtomListMap.get(sphere).size(),
                            (float) vecY / sphereAtomListMap.get(sphere).size(),
                            (float) vecZ / sphereAtomListMap.get(sphere).size());
                    Vector3f realCenter = new Vector3f(sphere.getX(), sphere.getY(), sphere.getZ());
                    Vector3f newCenter = new Vector3f(realCenter.x + aveDispl.x, realCenter.y + aveDispl.y, realCenter.z + aveDispl.z);
                    float dist = Math.abs(VecmathUtils.distance(vdVertexVec, newCenter));
                    sphereVertexDistMap.put(sphere, dist);
                }
            }
            if (!sphereVertexDistMap.isEmpty()) {
                Map<Vector4f, Float> topDistSphereVertex = sphereVertexDistMap.entrySet().stream()
                        //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                        .sorted(Map.Entry.comparingByValue())
                        .limit(1)
                        .collect(Collectors.toMap(
                                Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
                vertexDistMap.put(vdVertex, topDistSphereVertex);
            }
        }
        for (Vector4f vert : vertexDistMap.keySet()) {
            List<Atom> common = new ArrayList<>(sphereClosestAtomMap.get(vertexDistMap.get(vert).keySet().iterator().next()));
            common.retainAll(vertexClosestAtomMap.get(vert));
            if (common.size() == 2) {
                Vector3f newCenter = new Vector3f(vert.x, vert.y, vert.z);
                Float radius = calculateRadiusFromCenter(newCenter, snapTempMap);
                Vector4f newSphere = new Vector4f(vert.x, vert.y, vert.z, radius);
                if (!sphereList.contains(newSphere)) {
                    sphereList.add(newSphere);
                    Point point = new Point(newCenter.x, newCenter.y, newCenter.z);
                    int actualNode = getVoronoiDiagramMap().get(struct.getAtomPositions().getSnapshotCount() - 1).getClosestNode(point);
                    selectedActualNodeList.add(actualNode);
                }
            } else if (common.size() == 1) {
                Vector3f newCenter = new Vector3f(vert.x, vert.y, vert.z);
                Float radius = calculateRadiusFromCenter(newCenter, snapTempMap);
                Vector4f newSphere = new Vector4f(vert.x, vert.y, vert.z, radius);
                if (!sphereList.contains(newSphere)) {
                    sphereList.add(newSphere);
                    Point point = new Point(newCenter.x, newCenter.y, newCenter.z);
                    int actualNode = getVoronoiDiagramMap().get(struct.getAtomPositions().getSnapshotCount() - 1).getClosestNode(point);
                    selectedActualNodeList.add(actualNode);
                }
            }
        }
        // Centerline Visualisation           
        selectedActualNodeListMap.put(struct.getAtomPositions().getSnapshotCount() - 1, new ArrayList(new LinkedHashSet(selectedActualNodeList)));
        Set<Vector4f> sphereSet = new LinkedHashSet(sphereList);
        return new ArrayList(sphereSet);
//        return sphereList;
    }

    public ArrayList<Vector4f> compSphereVecVoronoiSolution2(Tunnel tunnel, HashMap<Atom, Vector3f> posTunnel, HashMap<Atom, Vector3f> snapTempMap,
            Structure struct) {
        HashMap<Vector4f, HashSet<Residue>> sphereResidueMapByStructTemp = new HashMap<>();
        // Iterating over temp tunnelSnap and corresponding initial position tunnel
        HashMap<Atom, Vector3f> displMap = new HashMap<>();
        for (Atom atom : posTunnel.keySet()) {
            Vector3f temp = new Vector3f(snapTempMap.get(atom));
            temp.sub(posTunnel.get(atom));
            displMap.put(atom, temp);
        }
        // Becareful, tunnelSnapshot is a Lsit for Trajectories!
        // Once the displaced sphere sphere is obtained, recalculate the closest structureAllAtoms for the new tunnel (sphere fitting)
        compSphereAtomList = new ArrayList<>();
        HashMap<Vector4f, List<Atom>> sphereClosestAtomMap = new HashMap<>();
        for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(tunnel)).getSpheres()) {
            // Compute the distance from the sphere to know which atom position belong to which sphere
            Vector3f realCenter = new Vector3f(sphere.getX(), sphere.getY(), sphere.getZ());
            // Old Sphere atom detection
            HashSet<Residue> resSet = new HashSet<>();
            HashMap<Atom, Float> atomDistMap = new HashMap<>();
            for (Atom atom : posTunnel.keySet()) {
                double dist = Math.abs(VecmathUtils.distance(realCenter, posTunnel.get(atom)));
                double epsilon = 0.;
                if (dist >= sphere.getW()) {
                    epsilon = 2.8;
                } else {
                    epsilon = 1e-30 * dist;
                }
                if (Math.abs(dist - sphere.getW()) <= epsilon) {
                    compSphereAtomList.add(atom);
                    resSet.add(atom.getResidue());
                    Vector3f centerDispl = new Vector3f(displMap.get(atom));
                    sphereDispMap.put(atom, centerDispl);
                    atomDistMap.put(atom, (float) Math.abs(dist - sphere.getW()));
                }
            }
            Map<Atom, Float> topDistAtom = atomDistMap.entrySet().stream()
                    //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                    .sorted(Map.Entry.comparingByValue())
                    .limit(3)
                    .collect(Collectors.toMap(
                            Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
            Iterator distAtomIt = topDistAtom.entrySet().iterator();
            List<Atom> atomList = new ArrayList<>();
            while (distAtomIt.hasNext()) {
                Entry<Atom, Float> entry = (Entry<Atom, Float>) distAtomIt.next();
                atomList.add(entry.getKey());
            }
            sphereClosestAtomMap.put(sphere, atomList);
        }
        computeVoronoiDiagram(struct, compSphereAtomList);
        visualizeVoronoiDiagram(struct, struct.getAtomPositions().getSnapshotCount() - 1);
        HashMap<Vector4f, Double> vertexToAtomDistMap = new HashMap<>();
        ArrayList<Vector4f> sphereList = new ArrayList<>();
        List<Integer> selectedActualNodeList = new ArrayList<>();
        for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(tunnel)).getSpheres()) {
            for (Vector4f vdVertex : getVoronoiSpheresSnapMap().get(struct.getAtomPositions().getSnapshotCount() - 1).get(struct)) {
                Vector3f vdVertexVec = new Vector3f(vdVertex.x, vdVertex.y, vdVertex.z);
                double dist1 = Math.abs(VecmathUtils.distance(vdVertexVec, snapTempMap.get(sphereClosestAtomMap.get(sphere).get(0))));
                double dist2 = Math.abs(VecmathUtils.distance(vdVertexVec, snapTempMap.get(sphereClosestAtomMap.get(sphere).get(1))));
                double dist3 = Math.abs(VecmathUtils.distance(vdVertexVec, snapTempMap.get(sphereClosestAtomMap.get(sphere).get(2))));
                vertexToAtomDistMap.put(vdVertex, dist1 + dist2 + dist3);
            }
            // Get the VDvertex closest to the 3 tracked structureAllAtoms
            Map<Vector4f, Double> topDistVertex = vertexToAtomDistMap.entrySet().stream()
                    //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                    .sorted(Map.Entry.comparingByValue())
                    .limit(3)
                    .collect(Collectors.toMap(
                            Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
            Vector4f firstVDvertex = topDistVertex.entrySet().iterator().next().getKey();
            Vector3f newCenter = new Vector3f(firstVDvertex.x, firstVDvertex.y, firstVDvertex.z);
            // Get closest structureAllAtoms to this newCenter
            HashMap<Atom, Float> atomDistMap = new HashMap<>();
            for (Atom atom : compSphereAtomList) {
                float dist = Math.abs(VecmathUtils.distance(newCenter, snapTempMap.get(atom)));
                float rad = Math.abs(dist - atom.getType().getVDWRadius());
                atomDistMap.put(atom, rad);
            }
            Map<Atom, Float> topDistAtom = atomDistMap.entrySet().stream()
                    //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                    .sorted(Map.Entry.comparingByValue())
                    .limit(1)
                    .collect(Collectors.toMap(
                            Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
            ArrayList<Atom> atomSel = new ArrayList<>();
            float radius = 0f;
            for (Entry<Atom, Float> entryAtom : topDistAtom.entrySet()) {
                atomSel.add(entryAtom.getKey());
                radius = calculateAtomRadius(entryAtom, snapTempMap, newCenter);
            }
            Vector4f newSphere = new Vector4f(newCenter.x, newCenter.y, newCenter.z, radius);
            sphereList.add(newSphere);
            sphereAtomMap.put(sphere, atomSel);

            // Centerline Visualisation
            Point point = new Point(newCenter.x, newCenter.y, newCenter.z);
            int actualNode = getVoronoiDiagramMap().get(struct.getAtomPositions().getSnapshotCount() - 1).getClosestNode(point);
            selectedActualNodeList.add(actualNode);
            selectedActualNodeListMap.put(struct.getAtomPositions().getSnapshotCount() - 1, selectedActualNodeList);
        }
        return sphereList;
    }

    public Float calculateRadiusFromCenter(Vector3f newCenter, HashMap<Atom, Vector3f> snapTempMap) {
        // Get closest structureAllAtoms to this newCenter
        HashMap<Atom, Float> atomDistMap = new HashMap<>();
        for (Atom atom : compSphereAtomList) {
            float dist = Math.abs(VecmathUtils.distance(newCenter, snapTempMap.get(atom)));
            float rad = Math.abs(dist - atom.getType().getVDWRadius());
            atomDistMap.put(atom, rad);
        }
        Map<Atom, Float> topDistAtom = atomDistMap.entrySet().stream()
                //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                .sorted(Map.Entry.comparingByValue())
                .limit(1)
                .collect(Collectors.toMap(
                        Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
        ArrayList<Atom> atomSel = new ArrayList<>();
        float radius = 0f;
        for (Entry<Atom, Float> entryAtom : topDistAtom.entrySet()) {
            atomSel.add(entryAtom.getKey());
            radius = calculateAtomRadius(entryAtom, snapTempMap, newCenter);
        }
        return radius;
    }

    public ArrayList<Vector4f> compSphereVecVoronoi(Tunnel tunnel, HashMap<Atom, Vector3f> posTunnel, HashMap<Atom, Vector3f> snapTempMap,
            Structure struct) {
        HashMap<Vector4f, HashSet<Residue>> sphereResidueMapByStructTemp = new HashMap<>();
        // Iterating over temp tunnelSnap and corresponding initial position tunnel
        HashMap<Atom, Vector3f> displMap = new HashMap<>();
        for (Atom atom : posTunnel.keySet()) {
            Vector3f temp = new Vector3f(snapTempMap.get(atom));
            temp.sub(posTunnel.get(atom));
            displMap.put(atom, temp);
        }
        // Becareful, tunnelSnapshot is a Lsit for Trajectories!
        // Once the displaced sphere sphere is obtained, recalculate the closest structureAllAtoms for the new tunnel (sphere fitting)
        compSphereAtomList = new ArrayList<>();
        HashMap<Vector4f, List<Atom>> sphereAtomListMap = new HashMap<>();
        for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(tunnel)).getSpheres()) {
            // Compute the distance from the sphere to know which atom position belong to which sphere
            Vector3f realCenter = new Vector3f(sphere.getX(), sphere.getY(), sphere.getZ());
            // Old Sphere atom detection
            List<Atom> sphereAtomList = new ArrayList<>();
            HashSet<Residue> resSet = new HashSet<>();
            for (Atom atom : posTunnel.keySet()) {
                double dist = Math.abs(VecmathUtils.distance(realCenter, posTunnel.get(atom)));
                double epsilon = 0.;
                if (dist >= sphere.getW()) {
                    epsilon = 2.8;
                } else {
                    epsilon = 1e-30 * dist;
                }
                if (Math.abs(dist - sphere.getW()) <= epsilon) {
                    compSphereAtomList.add(atom);
                    resSet.add(atom.getResidue());
                    Vector3f centerDispl = new Vector3f(displMap.get(atom));
                    sphereDispMap.put(atom, centerDispl);
                    sphereAtomList.add(atom);
                }
            }
            sphereAtomListMap.put(sphere, sphereAtomList);
            sphereResidueMapByStructTemp.put(sphere, resSet);
            // Get sphere structureAllAtoms and compute there local avg displacemnt
            double vecX = 0.;
            double vecY = 0.;
            double vecZ = 0.;
            for (Atom at : sphereAtomList) {
                vecX += displMap.get(at).x;
                vecY += displMap.get(at).y;
                vecZ += displMap.get(at).z;
            }
            Vector3f aveDispl = new Vector3f((float) vecX / sphereAtomList.size(), (float) vecY / sphereAtomList.size(), (float) vecZ / sphereAtomList.size());
            Vector3f newCenter = new Vector3f(realCenter.x + aveDispl.x, realCenter.y + aveDispl.y, realCenter.z + aveDispl.z);
            compSphereCenterMap.put(sphere, newCenter);
        }
        sphereResidueMapByStruct.put(struct, sphereResidueMapByStructTemp);
//        List<Atom> compSphereAtomListTest = new ArrayList<>();
////        compSphereAtomListTest.add(compSphereAtomList.get(0));
////        compSphereAtomListTest.add(compSphereAtomList.get(1));
////        compSphereAtomListTest.add(compSphereAtomList.get(2));
////        compSphereAtomListTest.add(compSphereAtomList.get(3));
        computeVoronoiDiagram(struct, compSphereAtomList);

        visualizeVoronoiDiagram(struct, struct.getAtomPositions().getSnapshotCount() - 1/*, tunnel.getTunnelSnapshotById(0).getSpheres()*/);

        // Get closest Voronoi Vertex from average displaced Sphere center
        HashMap<Vector4f, Double> centerDistMap = new HashMap<>();
        List<Integer> selectedActualNodeList = new ArrayList<>();
        ArrayList<Vector4f> sphereList = new ArrayList<>();
        for (Vector4f sphere : compSphereCenterMap.keySet()) {
            for (Vector4f vdVertex : getVoronoiSpheresSnapMap().get(struct.getAtomPositions().getSnapshotCount() - 1).get(struct)) {
                double dist = Math.abs(VecmathUtils.distance(compSphereCenterMap.get(sphere), new Vector3f(vdVertex.x, vdVertex.y, vdVertex.z)));
                centerDistMap.put(vdVertex, dist);
            }
            Map<Vector4f, Double> topDist = centerDistMap.entrySet().stream()
                    //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                    .sorted(Map.Entry.comparingByValue())
                    .limit(1)
                    .collect(Collectors.toMap(
                            Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
//            Iterator<Entry<Vector4f, Double>> entryMapIt = topDist.entrySet().iterator();
//            while (entryMapIt.hasNext()) {
//                Vector3f center = new Vector3f(entryMapIt.next().getKey().x, entryMapIt.next().getKey().y, entryMapIt.next().getKey().z);
//                Vector4f newSphere = new Vector4f(center.x, center.y, center.z, sphere.getW());
//                if (!sphereList.contains(newSphere)) {
//                    sphereList.add(newSphere);
//                } else {
//                    Vector4f newSphereNext = new Vector4f(entryMapIt.next().getKey().x, entryMapIt.next().getKey().y, entryMapIt.next().getKey().z, sphere.getW());
//                    sphereList.add(newSphereNext);
//                }
//            }
            // newRadius: Re-identify structureAllAtoms closest to the newly placed sphere
            // Here tpoDist has limit(1)
            for (Entry<Vector4f, Double> entryMap : topDist.entrySet()) {
                Vector3f newCenter = new Vector3f(entryMap.getKey().x, entryMap.getKey().y, entryMap.getKey().z);
                float minDist = Float.MAX_VALUE;
                HashMap<Atom, Float> atomDistMap = new HashMap<>();
                for (Atom atom : compSphereAtomList) {
                    float dist = Math.abs(VecmathUtils.distance(newCenter, snapTempMap.get(atom)));
                    float rad = Math.abs(dist - atom.getType().getVDWRadius());
                    atomDistMap.put(atom, rad);
                    if (rad < minDist) {
                        minDist = rad;
                    }
                }
                Map<Atom, Float> topDistAtom = atomDistMap.entrySet().stream()
                        //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                        .sorted(Map.Entry.comparingByValue())
                        .limit(1)
                        .collect(Collectors.toMap(
                                Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
                ArrayList<Atom> atomSel = new ArrayList<>();
                float radius = 0f;
                for (Entry<Atom, Float> entryAtom : topDistAtom.entrySet()) {
                    atomSel.add(entryAtom.getKey());
                    radius = calculateAtomRadius(entryAtom, snapTempMap, newCenter);
                }
                Vector4f newSphere = new Vector4f(newCenter.x, newCenter.y, newCenter.z, radius);
                sphereList.add(newSphere);
                sphereAtomMap.put(sphere, atomSel);
                // Centerline Visualisation
                Point point = new Point(newCenter.x, newCenter.y, newCenter.z);
                int actualNode = getVoronoiDiagramMap().get(struct.getAtomPositions().getSnapshotCount() - 1).getClosestNode(point);
                selectedActualNodeList.add(actualNode);
                selectedActualNodeListMap.put(struct.getAtomPositions().getSnapshotCount() - 1, selectedActualNodeList);
            }
        }
//        for (Sphere s : sphereList) {
//            Vector4f vec = new Vector4f((float) s.getS().getX(), (float) s.getS().getY(), (float) s.getS().getZ(), (float) s.getR());
//            newSphereList.add(vec);
//        }
        return sphereList;
    }

    public void computeVoronoiDiagram(Structure struct, List<Atom> atomList) {
        Caver3 c3 = new Caver3();
        // nastaveni vypoctu - pro VD dulezite approximation radius
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class
        );
        File caver3Dir = new File((String) configuration.getParameter("CAVER_HOME_DIR"), Caver3.CAVER_3_DIR);
        File configFile = new File(caver3Dir.getAbsoluteFile(), Caver3.CONFIG_FILE);
        CalculationSettings cs = Caver3CalculationSettingsBuilder.initCalculationSettings(caver3Dir, null, configFile);
        try {
            cs.readFile();
        } catch (Exception ex) {
        }
        cs.setNumberOfSpheres(1);
        // Or getCurrentKeyFramSafe() /!\
        MultipleFrameProvider rmd = new MultipleFrameProvider(struct.getSources(), atomList, Arrays.asList(struct.getAtomPositions().getSnapshotCount() - 1), cs);
        SnapId snapId = SnapId.create(struct.getSources().get(0));
        MovingAtomsFromMemory ma = new MovingAtomsFromMemory(cs.getPeriodicTable(), cs, rmd);
        VoronoiDiagram voronoiDiagram = c3.computeVoronoi(ma, snapId, cs);
        voronoiDiagramMap.put(struct.getAtomPositions().getSnapshotCount() - 1, voronoiDiagram);

//        selectionController.removeEmptySelections();
//        GlobalSelection gs = new GlobalSelection(selectionController.generateSelectionId(), "Residues of ");
//        for (Atom at : atomList) {
//            gs.select(at);
//        }
//        selectionController.addSelection("residues of ", gs);
    }

    public void clearVoronoiDiagram(Structure structure, Integer snapId) {
        voronoiSpheresSnapMap.get(snapId).get(structure).clear();
        voronoiColorMap.get(structure).clear();
        voronoiSphereColorMap.get(structure).clear();
        voronoiDiagramMap.clear();
        renderManager.deactivateStructureRenderingType(NMARenderingType.NMA_VORONOI);
        renderManager.deactivateStructureRenderingType(NMARenderingType.NMA_VORONOI_VERTICES);
        renderManager.refresh();
        RenderingRefresher.requestRefresh();
    }

    public void setActiveTunnelSolution(Object obj) {
        activeTunnelSolution = (String) obj;
    }

    public void setVertexThreshold(double vertexThreshold) {
        this.vertexThreshold = vertexThreshold;
    }

    public void setFirstSnapshotForComparison(int firstsnap) {
        this.firstSnapshot = firstsnap;
    }

    public void setSecondSnapshotForComparison(int secondsnap) {
        this.secondSnapshot = secondsnap;
    }

    public void visualizeVoronoiDiagram(Structure structure, Integer snapId) {
        // Empty Voronoi Spheres and Colors
        if (voronoiSpheresSnapMap.get(snapId) != null && voronoiSpheresSnapMap.get(snapId).get(structure) != null) {
            voronoiSpheresSnapMap.get(snapId).get(structure).clear();
        }
        if (voronoiSphereColorMap.get(snapId) != null && voronoiSphereColorMap.get(snapId).get(structure) != null) {
            voronoiSphereColorMap.get(snapId).get(structure).clear();
        }
        if (actualNodeListMap.get(snapId) != null) {
            actualNodeListMap.get(snapId).clear();
        }
        voronoiColorMap.get(structure).clear();
        if (voronoiDiagramMap.get(snapId) != null) {
            // compute centre of molecule
//        final Point center = getDiagramCenter();
//        Vector4f initialTunnelStart = initialTunnelSpheres.get(0);
//        Vector4f initialTunnelEnd = initialTunnelSpheres.get(initialTunnelSpheres.size() - 1);
//        Vector3f initialTunnelStartPoint = new Vector3f(initialTunnelStart.x, initialTunnelStart.y, initialTunnelStart.z);
//        Vector3f initialTunnelEndPoint = new Vector3f(initialTunnelEnd.x, initialTunnelEnd.y, initialTunnelEnd.z);
//        initialTunnelEndPoint.sub(initialTunnelStartPoint);
//        final Point center = new Point(initialTunnelCenter.x, initialTunnelCenter.y, initialTunnelCenter.z);
            // outer nodes to start search from
            SortedSet<Integer> outerNodes = new TreeSet<>(voronoiDiagramMap.get(snapId).getOuterNodes());
            // map of list of probe radius for each outer node (node number as key)
            Map<Integer, List<PoreLinePoint>> radiusMap = new HashMap<>();
            List<Sphere> spheres = new ArrayList<>();
            /**
             * Number of node in voronoi diagram is a key. Value is vector
             * computed from actual node and his parent
             */
            Map<Integer, Vector3f> vectorMap = new HashMap<>();
            Set<Integer> visited = new HashSet<>();
            Stack<Integer> toVisit = new Stack<>();
            toVisit.addAll(outerNodes); // initialize - add all outer nodes
            Vector3f previousVector = null;
            int step = 0;
            List<PoreLinePoint> radiuses = new ArrayList<>();
            while (!toVisit.isEmpty()) {
                Integer actualNode = toVisit.pop();
                visited.add(actualNode);
                // Reset settings for each starting of new line from outer node
                if (outerNodes.contains(actualNode)) {
                    if (!radiuses.isEmpty()) {
                        radiusMap.put(actualNode, radiuses);
                        radiuses = new ArrayList<>();
                    }
                    previousVector = null;
                    step = 0;
                }
                storeActualNode(actualNode, snapId);
                // Get neighbours
                for (int neighbour : voronoiDiagramMap.get(snapId).getNeighbours(actualNode)) {
                    if (!visited.contains(neighbour)) {
                        Point actualPoint = voronoiDiagramMap.get(snapId).getPoint(actualNode);
                        Point neighbourPoint = voronoiDiagramMap.get(snapId).getPoint(neighbour);
                        Vector3f actualVector = getVector(actualPoint, neighbourPoint);
                        // Chose suitable. The one that is going towards the center of molecule
//                    boolean pointIsCloserToCenter = neighbourPoint.distance(center) < actualPoint.distance(center);
//                        if (previousVector == null || (isDeviationLowerThan90Degrees(previousVector, actualVector) 
//                                /*&&*/ /*pointIsCloserToCenter*/ /*isDeviationLowerThan90Degrees(initialTunnelEndPoint, actualVector)*/)) {
//                            previousVector = actualVector;
//                            toVisit.add(neighbour);
//                            /* adding of radiuses */
//                            // some vertices has negative radius. Temporarily fix by absolute value
//                            double vertexRadius = Math.abs(voronoiDiagramMap.get(snapId).getVertexRadius(actualNode));
//                            radiuses.add(new PoreLinePoint(vertexRadius, step));

//                        VE segmentByNodes = voronoiDiagram.getSegmentByNodes(actualNode, neighbour);
//                        if (segmentByNodes.getA() == null) {
//                            System.out.println("Null point found");
//                            break;
//                        } else {
//                            if (segmentByNodes.getNodeA() != actualNode) {
//                                segmentByNodes = segmentByNodes.flip(); //flipWithNull()
//                            }
//                            spheres = new ArrayList<>();
//                            segmentByNodes.getSpheres(0.1, 0, spheres);
////                            segmentByNodes.getSpheres(0.1, (Math.PI / 2), spheres);
//                            for (Sphere sphere : spheres) {
//                                radiuses.add(new PoreLinePoint(sphere.getR(), null));
//                            }
//                        }
                        // Try to project the initial sphere on the closest VE
//                        Vector4f initialTunnelSphere = new Vector4f();
//                        if (sphereCpt < initialTunnelSpheres.size()) {
//                            initialTunnelSphere = initialTunnelSpheres.get(sphereCpt);
//                        } else {
//                            initialTunnelSphere = initialTunnelSpheres.get(initialTunnelSpheres.size() - 1);
//                        }
//                        Vector3f initialCenter = new Vector3f(initialTunnelSphere.x, initialTunnelSphere.y, initialTunnelSphere.z);
//                        // A + dot(AP,AB) / dot(AB,AB) * AB
//                        Vector3f actualVec = new Vector3f((float) actualPoint.getX(), (float) actualPoint.getY(), (float) actualPoint.getZ());
//                        Vector3f neighbourVec = new Vector3f((float) neighbourPoint.getX(), (float) neighbourPoint.getY(), (float) neighbourPoint.getZ());
//                        Vector3f actualNeighbourVec = new Vector3f(neighbourVec);
//                        actualNeighbourVec.sub(actualVec);
//                        Vector3f ap = new Vector3f(initialCenter);
//                        ap.sub(actualVec);
//                        Vector3f test = new Vector3f(actualNeighbourVec);
//                        test.scale(ap.dot(actualNeighbourVec) / actualNeighbourVec.dot(actualNeighbourVec));
//                        Vector3f proj = new Vector3f(actualVec);
//                        proj.add(test);
//                        float dist = (float) Math.sqrt(Math.pow(initialCenter.x - proj.x, 2)
//                                + Math.pow(initialCenter.y - proj.y, 2)
//                                + Math.pow(initialCenter.z - proj.z, 2));
//                        if (dist <= 5.0f) {
//                            Sphere newSphere = new Sphere(proj.x, proj.y, proj.z, initialTunnelSphere.getW());
//                            spheres.add(newSphere);
//                        }
//                        drawLine(dsm, actualPoint, neighbourPoint);
//                            storeLine(actualPoint, neighbourPoint, structure, snapId);
//                            storeColor(structure, com.caversoft.color.Color.RED);
//                            step++;
//                        break;
//                        } else {
                        previousVector = actualVector;
                        toVisit.add(neighbour);
                        /* adding of radiuses */
                        // some vertices has negative radius. Temporarily fix by absolute value
                        double vertexRadius = Math.abs(voronoiDiagramMap.get(snapId).getVertexRadius(actualNode));
                        radiuses.add(new PoreLinePoint(vertexRadius, step));
                        storeLine(actualPoint, neighbourPoint, structure, snapId);
                        storeNeighboursByActualNode(actualNode, neighbour, snapId);
//                        storeColor(structure, com.caversoft.color.Color.GRAY);
//                        if (getSelectedVdEdgeListMap().get(snapId) != null) {
//                            List<Integer> selectedVdVertexSphereList = getSelectedVdEdgeListMap().get(snapId);
//                            if (selectedVdVertexSphereList.contains((neighbour * 2) + 1)) {
//                                storeSphereColor(structure, com.caversoft.color.Color.YELLOW, snapId);
//                            } else {
//                                storeSphereColor(structure, com.caversoft.color.Color.GRAY, snapId);
//                            }
//                        }
                        step++;
//                        }
                    }
                }
            }
            // TODO Change vdEdge color for selected edges
            if (selectedVdEdgeMap.get(snapId) != null) {
                for (Integer ind : selectedVdEdgeMap.get(snapId).keySet()) {
                    voronoiSphereColorMap.get(snapId).get(structure).set(ind, com.caversoft.color.Color.YELLOW);
                }
            }
            this.clearVoronoiBuffers();
            renderManager.activateStructureRenderingType(NMARenderingType.NMA_VORONOI);
            renderManager.activateStructureRenderingType(NMARenderingType.NMA_VORONOI_VERTICES);
            renderManager.refresh();
            RenderingRefresher.requestRefresh();
        }
    }

    private Point getDiagramCenter(Integer snapId) {
        Point center = new Point(0f, 0f, 0f);
        int diagramSize = voronoiDiagramMap.get(snapId).countNodes();
        for (int i = 0; i < diagramSize; i++) {
            Point point = voronoiDiagramMap.get(snapId).getPoint(i);
            center = center.plus(point);
        }
        return new Point(center.getX() / diagramSize, center.getY() / diagramSize, center.getZ() / diagramSize);
    }

    private void storeLine(Point x, Point y, Structure structure, Integer snapId) {
        if (voronoiSpheresSnapMap.get(snapId) != null) {
            voronoiSpheresSnapMap.get(snapId).get(structure).add(new Vector4f((float) x.getX(), (float) x.getY(), (float) x.getZ(), 0.1f));
            voronoiSpheresSnapMap.get(snapId).get(structure).add(new Vector4f((float) y.getX(), (float) y.getY(), (float) y.getZ(), 0.1f));
        } else {
            HashMap<Structure, List<Vector4f>> myMap = new HashMap<>();
            myMap.put(structure, new ArrayList<Vector4f>());
            myMap.get(structure).add(new Vector4f((float) x.getX(), (float) x.getY(), (float) x.getZ(), 0.1f));
            myMap.get(structure).add(new Vector4f((float) y.getX(), (float) y.getY(), (float) y.getZ(), 0.1f));
            voronoiSpheresSnapMap.put(snapId, myMap);
        }
    }

    private void storeColor(Structure structure, com.caversoft.color.Color col) {
        voronoiColorMap.get(structure).add(col);
    }

    private void storeSphereColor(Structure structure, com.caversoft.color.Color col, Integer snapId) {
        if (voronoiSphereColorMap.get(snapId) != null) {
            voronoiSphereColorMap.get(snapId).get(structure).add(col);
        } else {
            List<com.caversoft.color.Color> myColorList = new ArrayList<>();
            myColorList.add(col);
            HashMap<Structure, List<com.caversoft.color.Color>> myMap = new HashMap<>();
            myMap.put(structure, myColorList);
            voronoiSphereColorMap.put(snapId, myMap);
        }
    }

    private Vector3f getVector(final Point firstPoint, final Point secondPoint) {

        double x = secondPoint.getX() - firstPoint.getX();
        double y = secondPoint.getY() - firstPoint.getY();
        double z = secondPoint.getZ() - firstPoint.getZ();

        return new Vector3f((float) x, (float) y, (float) z);
    }

    private Double getDeviation(Vector3f first, Vector3f second) {
        double numerator = first.getX() * second.getX() + first.getY() * second.getY() + first.getZ() * second.getZ();

        double squareRootFirst = Math.sqrt((first.getX() * first.getX()) + (first.getY() * first.getY()) + (first.getZ() * first.getZ()));
        double squareRootSecond = Math.sqrt((second.getX() * second.getX()) + (second.getY() * second.getY()) + (second.getZ() * second.getZ()));

        double denominator = squareRootFirst * squareRootSecond;

        Double arc = Math.acos(numerator / denominator);
        return arc;
    }

    private boolean isDeviationLowerThan90Degrees(Vector3f first, Vector3f second) {
        return getDeviation(first, second) < (Math.PI / 2);
    }

    private boolean isDeviationLowerThan60Degrees(Vector3f first, Vector3f second) {
        return getDeviation(first, second) < (Math.PI / 3);
    }

    @Override
    public void onDynamicsStateChanged(Structure structure
    ) {
        // TODO change for tunnel testing
        //visualizeVoronoiDiagram(structure, structure.getCurrentKeyframe());
    }

    private class PoreLinePoint {

        private Double radius;
        private Integer number;

        private PoreLinePoint(Double radius, Integer number) {
            this.radius = radius;
            this.number = number;
        }

        private Double getRadius() {
            return radius;
        }

        private void setRadius(Double radius) {
            this.radius = radius;
        }

        private Integer getNumber() {
            return number;
        }

        private void setNumber(Integer number) {
            this.number = number;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }

            PoreLinePoint that = (PoreLinePoint) o;

            if (number != null ? !number.equals(that.number) : that.number != null) {
                return false;
            }
            if (radius != null ? !radius.equals(that.radius) : that.radius != null) {
                return false;
            }

            return true;
        }
    }

    private void drawLabel(String value, Vector3f point, int fontSize, com.caversoft.color.Color color, Structure structure) {
        point.add(renderManager.getRenderableStructure(structure).getCenteringTranslation());
        this.customLabelingController.addCustomLabel(new CustomPointLabel(point, value, fontSize, color));
    }

    private Vector3f toVector3f(Point point) {
        return new Vector3f(new float[]{(float) point.getX(), (float) point.getY(), (float) point.getZ()});
    }

    public HashMap<Integer, VoronoiDiagram> getVoronoiDiagramMap() {
        return voronoiDiagramMap;
    }

    public HashMap<Integer, List<Integer>> getActualNodeListMap() {
        return actualNodeListMap;
    }

    private void storeActualNode(Integer actualNode, Integer snapId) {
        if (actualNodeListMap.get(snapId) != null) {
            actualNodeListMap.get(snapId).add(actualNode);
        } else {
            List<Integer> myList = new ArrayList<>();
            myList.add(actualNode);
            actualNodeListMap.put(snapId, myList);
        }
    }

    private void storeNeighboursByActualNode(Integer actualNode, Integer neighbour, Integer snapId) {
        if (neighbourListByActualNodeMap.get(snapId) != null) {
            if (neighbourListByActualNodeMap.get(snapId).get(actualNode) != null) {
                neighbourListByActualNodeMap.get(snapId).get(actualNode).add(neighbour);
            } else {
                List<Integer> myNeighList = new ArrayList<>();
                myNeighList.add(neighbour);
                neighbourListByActualNodeMap.get(snapId).put(actualNode, myNeighList);
            }
        } else {
            List<Integer> myList = new ArrayList<>();
            myList.add(neighbour);
            HashMap<Integer, List<Integer>> neighByActualNode = new HashMap<>();
            neighByActualNode.put(actualNode, myList);
            neighbourListByActualNodeMap.put(snapId, neighByActualNode);
        }
    }

    public HashMap<Integer, HashMap<Integer, List<Integer>>> getNeighbourListByActualNodeMap() {
        return neighbourListByActualNodeMap;
    }

    public ArrayList<Vector4f> compSphereVec(Tunnel tunnel, HashMap<Atom, Vector3f> posTunnel, Map<Atom, Vector3f> snapTempMap) {
        ArrayList<Vector4f> newSphereList = new ArrayList<>();
        HashMap<Vector4f, HashSet<Residue>> sphereResidueMapByStructTemp = new HashMap<>();
        // iterating over temp tunnelSnap and corresponding initial position tunnel
        HashMap<Atom, Vector3f> displMap = new HashMap<>();
        for (Atom atom : posTunnel.keySet()) {
            Vector3f temp = new Vector3f(snapTempMap.get(atom));
            temp.sub(posTunnel.get(atom));
            displMap.put(atom, temp);
        }
        // Becareful, tunnelSnapshot is a Lsit for Trajectories!
        // Once the displaced sphere sphere is obtained, recalculate the closest structureAllAtoms for the new tunnel (sphere fitting)
        Vector3f newCenter;
        for (Vector4f sphere : tunnel.getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(tunnel)).getSpheres()) {
            // compute the distance from the sphere to know which atom position belong to which sphere
            Vector3f realCenter = new Vector3f(sphere.getX(), sphere.getY(), sphere.getZ());
            // Old Sphere atom detection
            ArrayList<Atom> atomList = new ArrayList<>();
            HashSet<Residue> resSet = new HashSet<>();
            for (Atom atom : posTunnel.keySet()) {
                double dist = Math.abs(VecmathUtils.distance(realCenter, posTunnel.get(atom)));
                double epsilon = 0.;
                if (dist >= sphere.getW()) {
                    epsilon = 2.8;
                } else {
                    epsilon = 1e-30 * dist;
                }
                if (Math.abs(dist - sphere.getW()) <= epsilon) {
                    atomList.add(atom);
                    resSet.add(atom.getResidue());
                    Vector3f centerDispl = new Vector3f(displMap.get(atom));
                    sphereDispMap.put(atom, centerDispl);
                }
            }
            if (atomList.isEmpty()) {
                for (Atom atom : posTunnel.keySet()) {
                    double dist = Math.abs(VecmathUtils.distance(realCenter, posTunnel.get(atom)));
                    double epsilon = 0.;
                    if (dist >= sphere.getW()) {
                        epsilon = 10;
                    } else {
                        epsilon = 1e-30 * dist;
                    }
                    if (Math.abs(dist - sphere.getW()) <= epsilon) {
                        atomList.add(atom);
                        resSet.add(atom.getResidue());
                        Vector3f centerDispl = new Vector3f(displMap.get(atom));
                        sphereDispMap.put(atom, centerDispl);
                    }
                }
            }
//            sphereAtomMap.put(sphere, atomList);
            sphereResidueMapByStructTemp.put(sphere, resSet);
            // Get sphere structureAllAtoms and compute there local avg displacemnt
            double vecX = 0.;
            double vecY = 0.;
            double vecZ = 0.;
            for (Atom at : atomList) {
                vecX += displMap.get(at).x;
                vecY += displMap.get(at).y;
                vecZ += displMap.get(at).z;
            }
            Vector3f aveDispl = new Vector3f((float) vecX / atomList.size(), (float) vecY / atomList.size(), (float) vecZ / atomList.size());
            newCenter = new Vector3f(realCenter.x + aveDispl.x, realCenter.y + aveDispl.y, realCenter.z + aveDispl.z);
            float minDist = Float.MAX_VALUE;
            HashMap<Atom, Float> atomDistMap = new HashMap<>();
//            for (Atom atom : posTunnel.keySet()) {
            for (Atom atom : atomList) {
                float dist = Math.abs(VecmathUtils.distance(newCenter, snapTempMap.get(atom)));
                float rad = Math.abs(dist - atom.getType().getVDWRadius());
                atomDistMap.put(atom, rad);
                if (rad < minDist) {
                    minDist = rad;
                }
            }
            // Detect small radius artifacts
            Vector4f newSphere = null;
//            if (minDist <= 0.4f) {
            Map<Atom, Float> topThree = atomDistMap.entrySet().stream()
                    //                        .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                    .sorted(Map.Entry.comparingByValue())
                    .limit(5)
                    .collect(Collectors.toMap(
                            Map.Entry::getKey, Map.Entry::getValue, (e1, e2) -> e1, LinkedHashMap::new));
            ArrayList<Vector3f> atomPos = new ArrayList<>();
            ArrayList<Atom> atomSel = new ArrayList<>();
//            ArrayList<Atom> randomAtomList = getRandomElement(new ArrayList<>(topThree.keySet()), topThree.size());
//            Vector3f prevVec = null;
            Vector3f radVecDist = null;
            for (Entry<Atom, Float> entryMap : topThree.entrySet()) {
//            for (Atom atom : atomList) {
//            for (Atom atom : randomAtomList) {
                // Take into account the atom raidus instead of its center?
                Vector3f atomVec = snapTempMap.get(entryMap.getKey());
//                Vector3f atomVec = snapTempMap.get(atom);
                // Closest Atom sphere quadrant selection
//                if (prevVec != null) {
//                    float dot = new Vector3f(atomVec.x - newCenter.x, atomVec.x - newCenter.x, atomVec.x - newCenter.x)
//                            .dot(new Vector3f(prevVec.x - newCenter.x, prevVec.x - newCenter.x, prevVec.x - newCenter.x));
//                    if (dot <= 0.1) {
//                        Vector3f radVec = new Vector3f(newCenter.x - atomVec.x, newCenter.y - atomVec.y, newCenter.z - atomVec.z);
//                        radVec.normalize();
//                        float distRad = entryMap.getKey().getType().getVDWRadius();
////                float distRad = atom.getType().getVDWRadius();
//                        Vector3f radVecDist = new Vector3f(atomVec.x + (radVec.x * distRad),
//                                atomVec.y + (radVec.y * distRad),
//                                atomVec.z + (radVec.z * distRad));
//                        atomPos.add(radVecDist);
//                        atomSel.add(entryMap.getKey());
//                    }
//                } else {
                // Atom VdW taken into account
                Vector3f radVec = new Vector3f(newCenter.x - atomVec.x, newCenter.y - atomVec.y, newCenter.z - atomVec.z);
                radVec.normalize();
                float distRad = entryMap.getKey().getType().getVDWRadius();
//                float distRad = atom.getType().getVDWRadius();
                radVecDist = new Vector3f(atomVec.x + (radVec.x * distRad + 0.18f),
                        atomVec.y + (radVec.y * distRad + 0.18f),
                        atomVec.z + (radVec.z * distRad + 0.18f));
                atomPos.add(radVecDist);
                atomSel.add(entryMap.getKey());
//                }
//                prevVec = new Vector3f(atomVec);
            }
            sphereAtomMap.put(sphere, atomSel);
//            newSphere = leastSquaresSphereFit(atomPos);
            if (atomPos.size() != 1 && !atomPos.isEmpty()) {
                newSphere = optimalSphereFitting(atomPos);
            } else if (atomPos.size() == 1) {
                newSphere = new Vector4f(newCenter.x, newCenter.y, newCenter.z, radVecDist.length());
            }
//            newSphere = sphereGeometricFitting(atomPos);
//                newSphere = matlabSphereFitting(atomPos);
//            } else {
//                newSphere = new Vector4f(newCenter.x, newCenter.y, newCenter.z, minDist);
//            }
            if (newSphere == null) {
                newSphere = sphere;
            }
            newSphereList.add(newSphere);
        }
        sphereResidueMapByStruct.put(getSelectedStructure(), sphereResidueMapByStructTemp);
        return newSphereList;
    }

//            public ArrayList<Float> residuals(Vector4f parameters, ArrayList<Vector3f> dataPoint) {
////    xc,yc,Ri = parameters
////    distance = [np.sqrt( (x-xc)**2 + (y-yc)**2 ) for x,y in dataPoint]
//        ArrayList<Float> distance = new ArrayList<>();
//        for (Vector3f vec : dataPoint) {
//            distance.add(vec.length());
//        }
////    res = [(Ri-dist)**2 for dist in distance]
//        ArrayList<Float> res = new ArrayList<>();
//        for (Float dist : distance) {
//            res.add((parameters.w - dist) * (parameters.w - dist));
//        }
//        return res;
//    }
//           
//         public ArrayList<Float> residualsLim(Vector4f parameters, ArrayList<Vector3f> dataPoint, float rMin,float rMax) {
////    xc,yc,rP = parameters
//    float Ri = (float) ((float) rMin+(rMax-rMin)*0.5f*(1+ Math.tanh(parameters.w)));
////    distance = [np.sqrt( (x-xc)**2 + (y-yc)**2 ) for x,y in dataPoint]
//    ArrayList<Float> distance = new ArrayList<>();
//        for (Vector3f vec : dataPoint) {
//            distance.add(vec.length());
//        }
////    res = [(Ri-dist)**2 for dist in distance]
////    return res 
//ArrayList<Float> res = new ArrayList<>();
//        for (Float dist : distance) {
//            res.add((Ri - dist) * (Ri - dist));
//        }
//        return res;
//            }
//         
//         public Vector3f f0(float theta, float phi, Vector4f param0) {
//             // spherical coordinates
////    return [x0+r*np.cos(phi),y0+r*np.sin(phi)]
//            Vector3f res = new Vector3f(((float) param0.x+param0.w*Math.sin(theta)*Math.cos(phi)),
//                    ((float) param0.y+param0.w*Math.sin(theta)*Math.sin(phi)),
//            ((float) param0.y+param0.w*Math.cos(theta))); // or cos phi ???????
//            return res;
//         }
//         
//         public Vector3f f_lim(float phi, float rMin, float rMax, Vector4f param0, float x) {
////    rr=(rMin+(rMax-rMin)*0.5*(1+np.tanh(x)))         
////    return [x0+rr*np.cos(phi), y0+rr*np.sin(phi)]
//         }
//         
//    public void sphereFitConstrainedRadius(ArrayList<Vector3f> listVecLabel) {
//data=np.array([random_arcpoint(2.1,-1.2,11,1.0,3.144,.61) for s in range(200)])
//
//estimate = [0, 0, 10]
//bestFitValues_01, ier_01 = optimize.leastsq(residuals, estimate,args=(data))
//print bestFitValues_01
//bestFitValues_02, ier_02 = optimize.leastsq(residualsLim, estimate,args=(data,2,15))
//print bestFitValues_02, 2+(15-2)*0.5*(1+np.tanh(bestFitValues_02[-1]))
//bestFitValues_03, ier_03 = optimize.leastsq(residualsLim, estimate,args=(data,2,8))
//print bestFitValues_03, 2+(8-2)*0.5*(1+np.tanh(bestFitValues_03[-1]))
//bestFitValues_04, ier_04 = optimize.leastsq(residualsLim, estimate,args=(data,14,24))
//print bestFitValues_04, 14+(24-14)*0.5*(1+np.tanh(bestFitValues_04[-1]))
//
//pList=np.linspace(0,2*np.pi,35)
//rList_01=np.array([f0(p,*bestFitValues_01) for p in pList])
//
//
//rList_02=np.array([f_lim(p,2,15,*bestFitValues_02) for p in pList])
//rList_03=np.array([f_lim(p,2,8,*bestFitValues_03) for p in pList])
//rList_04=np.array([f_lim(p,14,24,*bestFitValues_04) for p in pList])
//
//
//fig = plt.figure()
//ax = fig.add_subplot(111)
//ax.scatter(data[:,0],data[:,1])
//ax.plot(rList_01[:,0],rList_01[:,1])
//ax.plot(rList_02[:,0],rList_02[:,1],linestyle="--")
//    }
    public Vector4f leastSquaresSphereFit(ArrayList<Vector3f> listVec) {
        List<Float> x = listVec.stream()
                .map(Vector3f::getX)
                .collect(Collectors.toList());
        List<Float> y = listVec.stream()
                .map(Vector3f::getY)
                .collect(Collectors.toList());
        List<Float> z = listVec.stream()
                .map(Vector3f::getZ)
                .collect(Collectors.toList());
        double[][] A = new double[x.size()][4];
        for (int i = 0; i < x.size(); i++) {
            A[i][0] = x.get(i) * 2;
            A[i][1] = y.get(i) * 2;
            A[i][2] = z.get(i) * 2;
            A[i][3] = 1;
        }
        double[] f = new double[x.size()];
        for (int j = 0; j < x.size(); j++) {
            f[j] = (x.get(j) * x.get(j)) + (y.get(j) * y.get(j)) + (z.get(j) * z.get(j));
        }
        RealMatrix A_Matrix = MatrixUtils.createRealMatrix(A);
        RealVector f_Vector = MatrixUtils.createRealVector(f);
        SingularValueDecomposition svd = new SingularValueDecomposition(A_Matrix);
        DecompositionSolver ds = svd.getSolver();
        RealVector solution = ds.solve(f_Vector);
        // solve for the radius?
        double[] C = solution.toArray();
        double t = (C[0] * C[0]) + (C[1] * C[1]) + (C[2] * C[2]) + C[3];
        double radius = Math.sqrt(t);

        return new Vector4f((float) C[0], (float) C[1], (float) C[2], (float) radius);
    }

    public Vector4f matlabSphereFitting(ArrayList<Vector3f> listVec) {
        // X: n * 3 matrix of cartesian data
        List<Float> x = listVec.stream()
                .map(Vector3f::getX)
                .collect(Collectors.toList());
        List<Float> y = listVec.stream()
                .map(Vector3f::getY)
                .collect(Collectors.toList());
        List<Float> z = listVec.stream()
                .map(Vector3f::getZ)
                .collect(Collectors.toList());

        double[][] A = new double[3][3];
        DescriptiveStatistics stats = new DescriptiveStatistics();
        x.stream().forEach(x1 -> stats.addValue(x1));
        double x_mean = stats.getMean();
        DescriptiveStatistics stats2 = new DescriptiveStatistics();
        x.stream().forEach(x2 -> stats2.addValue(x2 * (x2 - x_mean)));
        double x1_mean = stats2.getMean();
        A[0][0] = x1_mean;
        DescriptiveStatistics statsY = new DescriptiveStatistics();
        y.stream().forEach(y1 -> statsY.addValue(y1));
        double y_mean = statsY.getMean();
        DescriptiveStatistics statsY1 = new DescriptiveStatistics();
        Iterator<Float> xIterator = x.iterator();
        Iterator<Float> yIterator = y.iterator();
        while (xIterator.hasNext() && yIterator.hasNext()) {
            statsY1.addValue(xIterator.next() * (yIterator.next() - y_mean));
        }
        double y1_mean = statsY1.getMean();
        A[0][1] = 2d * y1_mean;
        DescriptiveStatistics statsZ = new DescriptiveStatistics();
        z.stream().forEach(z1 -> statsZ.addValue(z1));
        double z_mean = statsZ.getMean();
        DescriptiveStatistics statsZ1 = new DescriptiveStatistics();
        Iterator<Float> zIterator = z.iterator();
        Iterator<Float> x1Iterator = x.iterator();
        while (x1Iterator.hasNext() && zIterator.hasNext()) {
            statsZ1.addValue(x1Iterator.next() * (zIterator.next() - z_mean));
        }
        double z1_mean = statsZ1.getMean();
        A[0][2] = 2d * z1_mean;
        A[1][0] = 0d;
        DescriptiveStatistics statsY2 = new DescriptiveStatistics();
        y.stream().forEach(y3 -> statsY2.addValue(y3 * (y3 - y_mean)));
        double y2_mean = stats2.getMean();
        A[1][1] = y2_mean;
        DescriptiveStatistics statsZ2 = new DescriptiveStatistics();
        Iterator<Float> z1_Iterator = z.iterator();
        Iterator<Float> y1_Iterator = y.iterator();
        while (y1_Iterator.hasNext() && z1_Iterator.hasNext()) {
            statsZ2.addValue(y1_Iterator.next() * (z1_Iterator.next() - z_mean));
        }
        double z2_mean = statsZ2.getMean();
        A[1][2] = 2d * z2_mean;
        A[2][0] = 0d;
        A[2][1] = 0d;
        DescriptiveStatistics statsZ3 = new DescriptiveStatistics();
        z.stream().forEach(elem -> statsZ3.addValue(elem * (elem - z_mean)));
        double z3_mean = statsZ3.getMean();
        A[2][2] = z3_mean;

//        A=[mean(X(:,1).*(X(:,1)-mean(X(:,1)))), ...
//    2*mean(X(:,1).*(X(:,2)-mean(X(:,2)))), ...
//    2*mean(X(:,1).*(X(:,3)-mean(X(:,3)))); ...
//    0, ...
//    mean(X(:,2).*(X(:,2)-mean(X(:,2)))), ...
//    2*mean(X(:,2).*(X(:,3)-mean(X(:,3)))); ...
//    0, ...
//    0, ...
//    mean(X(:,3).*(X(:,3)-mean(X(:,3))))];
        RealMatrix A_Matrix = MatrixUtils.createRealMatrix(A);
        RealMatrix AT_Matrix = MatrixUtils.createRealMatrix(A).transpose();
        RealMatrix A_p = A_Matrix.add(AT_Matrix);
        // Building Matrix B
        double[] B = new double[3];
//        DoubleStream x_2 = x.stream().mapToDouble(s -> s * s);
        List<Float> x_2 = new ArrayList<>();
        for (Float xf : x) {
            x_2.add(xf * xf);
        }
//        DoubleStream y_2 = y.stream().mapToDouble(s -> s * s);
        List<Float> y_2 = new ArrayList<>();
        for (Float yf : y) {
            y_2.add(yf * yf);
        }
//        DoubleStream z_2 = z.stream().mapToDouble(s -> s * s);
        List<Float> z_2 = new ArrayList<>();
        for (Float zf : z) {
            z_2.add(zf * zf);
        }
        DescriptiveStatistics stats_B1 = new DescriptiveStatistics();

//        PrimitiveIterator.OfDouble x3_Iterator = x_2.iterator();
        Iterator<Float> x3_Iterator = x_2.iterator();
//        PrimitiveIterator.OfDouble y3_Iterator = y_2.iterator();
        Iterator<Float> y3_Iterator = y_2.iterator();
//        PrimitiveIterator.OfDouble z3_Iterator = z_2.iterator();
        Iterator<Float> z3_Iterator = z_2.iterator();
        Iterator<Float> x_Iterator = x.iterator();
        while (x3_Iterator.hasNext() && y3_Iterator.hasNext() && z3_Iterator.hasNext() && x_Iterator.hasNext()) {
            stats_B1.addValue((x3_Iterator.next() + y3_Iterator.next() + z3_Iterator.next())
                    * (x_Iterator.next() - x_mean));
        }
        double b00 = stats_B1.getMean();
        B[0] = b00;
        DescriptiveStatistics stats_B2 = new DescriptiveStatistics();
//        DoubleStream x_22 = x.stream().mapToDouble(s -> s * s);
//        DoubleStream y_22 = y.stream().mapToDouble(s -> s * s);
//        DoubleStream z_22 = z.stream().mapToDouble(s -> s * s);
//        PrimitiveIterator.OfDouble x32_Iterator = x_22.iterator();
        Iterator<Float> x32_Iterator = x_2.iterator();
//        PrimitiveIterator.OfDouble y32_Iterator = y_22.iterator();
        Iterator<Float> y32_Iterator = y_2.iterator();
//        PrimitiveIterator.OfDouble z32_Iterator = z_22.iterator();
        Iterator<Float> z32_Iterator = z_2.iterator();
        Iterator<Float> yelem_Iterator = y.iterator();
        while (x32_Iterator.hasNext() && y32_Iterator.hasNext() && z32_Iterator.hasNext() && yelem_Iterator.hasNext()) {
            stats_B2.addValue((x32_Iterator.next() + y32_Iterator.next() + z32_Iterator.next())
                    * (yelem_Iterator.next() - y_mean));
        }
        double b10 = stats_B2.getMean();
        B[1] = b10;
        DescriptiveStatistics stats_B3 = new DescriptiveStatistics();
//        DoubleStream x_23 = x.stream().mapToDouble(s -> s * s);
//        DoubleStream y_23 = y.stream().mapToDouble(s -> s * s);
//        DoubleStream z_23 = z.stream().mapToDouble(s -> s * s);
//        PrimitiveIterator.OfDouble x33_Iterator = x_23.iterator();
        Iterator<Float> x33_Iterator = x_2.iterator();
//        PrimitiveIterator.OfDouble y33_Iterator = y_23.iterator();
        Iterator<Float> y33_Iterator = y_2.iterator();
//        PrimitiveIterator.OfDouble z33_Iterator = z_23.iterator();
        Iterator<Float> z33_Iterator = z_2.iterator();
        Iterator<Float> zelem_Iterator = z.iterator();
        while (x33_Iterator.hasNext() && y33_Iterator.hasNext() && z33_Iterator.hasNext() && zelem_Iterator.hasNext()) {
            stats_B3.addValue((x33_Iterator.next() + y33_Iterator.next() + z33_Iterator.next())
                    * (zelem_Iterator.next() - z_mean));
        }
        double b20 = stats_B3.getMean();
        B[2] = b20;
        RealVector B_Vec = MatrixUtils.createRealVector(B);
//        RealMatrix tempAB_T = MatrixUtils.createRealMatrix(tempAB.getData()).transpose();
        // Solve underdetermined system of equations
        // for Ax = y : x = AT(AAT)−1 * y
        // only in the case (AAT)−1 is invertible. In other case one must use the SVD 
        RealMatrix A_pT = MatrixUtils.createRealMatrix(A_p.getData()).transpose();
        RealMatrix AA_pT = A_p.multiply(A_pT);
        RealMatrix AA_pT_Inv = MatrixUtils.inverse(AA_pT);
        RealMatrix Ap_TAA_pT_Inv = A_pT.multiply(AA_pT_Inv);
        RealVector CenterB = Ap_TAA_pT_Inv.operate(B_Vec);

//        double[][] Center = tempAB_T.getData();
        double[] Center = CenterB.toArray();
        DescriptiveStatistics stats_Center = new DescriptiveStatistics();
//        Iterator<Float> xCenterIterator = x.iterator();
//        Iterator<Float> yCenterIterator = y.iterator();
//        Iterator<Float> zCenterIterator = z.iterator();
//        while (xCenterIterator.hasNext() && yCenterIterator.hasNext() && zCenterIterator.hasNext()) {
//            stats_Center.addValue(((xCenterIterator.next() - Center[0]) * (xCenterIterator.next() - Center[0]))
//                    + ((yCenterIterator.next() - Center[1]) * (yCenterIterator.next() - Center[1]))
//                    + ((zCenterIterator.next() - Center[2]) * (zCenterIterator.next() - Center[2])));
//        }
        for (int k = 0; k < x.size(); k++) {
            stats_Center.addValue(((x.get(k) - Center[0]) * (x.get(k) - Center[0]))
                    + ((y.get(k) - Center[1]) * (y.get(k) - Center[1]))
                    + ((z.get(k) - Center[2]) * (z.get(k) - Center[2])));
        }
        double Radius = Math.sqrt(stats_Center.getMean());
        return new Vector4f((float) Center[0], (float) Center[1], (float) Center[2], (float) Radius);

//A=A+A.';
//B=[mean((X(:,1).^2+X(:,2).^2+X(:,3).^2).*(X(:,1)-mean(X(:,1))));...
//    mean((X(:,1).^2+X(:,2).^2+X(:,3).^2).*(X(:,2)-mean(X(:,2))));...
//    mean((X(:,1).^2+X(:,2).^2+X(:,3).^2).*(X(:,3)-mean(X(:,3))))];
//Center=(A\B).';
//Radius=sqrt(mean(sum([X(:,1)-Center(1),X(:,2)-Center(2),X(:,3)-Center(3)].^2,2)));
    }

    public Vector4f optimalSphereFitting(ArrayList<Vector3f> listVec) {
        // Build data matrix D
        double[][] D = new double[5][listVec.size()];
        int k = 0;
        for (Vector3f vec : listVec) {
            D[0][k] = vec.getX();
            D[1][k] = vec.getY();
            D[2][k] = vec.getZ();
            D[3][k] = 1d;
            D[4][k] = 0.5 * (vec.lengthSquared());
            k += 1;
        }
        // Build M matrix
        int n = 3;
        int dimension = n + 2;
        RealMatrix identity = MatrixUtils.createRealIdentityMatrix(dimension);
        double[][] M = identity.getData();
        M[dimension - 2][dimension - 1] = -1d;
        M[dimension - 1][dimension - 2] = -1d;
        M[dimension - 2][dimension - 2] = 0d;
        // Calculate P matrix
        RealMatrix DMatrix = MatrixUtils.createRealMatrix(D);
        RealMatrix DMatrixT = MatrixUtils.createRealMatrix(D).transpose();
        RealMatrix MMatrix = MatrixUtils.createRealMatrix(M);
        RealMatrix test1 = DMatrix.multiply(DMatrixT);
        RealMatrix test0 = test1.multiply(MMatrix);
        RealMatrix test3 = test0.scalarMultiply(1d / listVec.size());
        // Solve eigen P
        EigenDecomposition dec = new EigenDecomposition(test3);
        // Normalize x* n-1
        double[] eigArray = dec.getEigenvector(0).toArray();
        double norm = eigArray[eigArray.length - 2];
        RealVector eigVec = MatrixUtils.createRealVector(eigArray);
        RealVector eigVec2 = eigVec.mapDivide(norm);

        Vector3f centerVec = new Vector3f((float) eigVec2.getEntry(0), (float) eigVec2.getEntry(1), (float) eigVec2.getEntry(2));
        double radius = Math.sqrt(Math.abs(centerVec.lengthSquared() - (2 * eigVec2.getEntry(4))));

        return new Vector4f((float) eigVec2.getEntry(0), (float) eigVec2.getEntry(1), (float) eigVec2.getEntry(2), (float) radius);
    }

    public void motionModellingOjAlgo() {
        NMA mode = getActiveModeByStruct(getSelectedStructure());
        List<Atom> caAtomListFilter = filterManager.filterAtoms(structureController.getFirstStructure());
        // filter Calpha
        List<String> activeChains = getActiveChainCompSelectionByStruct(getSelectedStructure());
        caAtomListFilter = caAtomListFilter.stream().filter((atom) -> atom.isAlphaCarbon()
                && activeChains.contains(atom.getChain().getIdentifier())
                && !atom.getResidue().isSolvent()
                && atom.getResidue().isAminoAcid()
                && atom.getResidue().getSequenceNumber() >= 400
                && atom.getResidue().getSequenceNumber() <= 600
                && getAtomIsAlternateLocationMatching(atom)
        ).collect(Collectors.toList());

        double[][] caAtomListFilterArray = TransformListAtomTo2DArray(caAtomListFilter,
                getActiveInitialStructureSnapshotIdByStruct(getSelectedStructure()));

        List<Vector3f> positionsInit = structureController.getFirstStructure().getCurrentAtomPositions();
        double[][] positionsInitArray = TransformListVector3fTo2DArray(positionsInit);

        /*double[][] AjM =*/ motionModelAjMOjAlgo(mode, caAtomListFilterArray, positionsInitArray);

        // Primitive64Store mtrxatomPos = Primitive64Store.FACTORY.rows(atomPosArray);
    }

    public void motionModelling() {
        NMA mode = getActiveModeByStruct(getSelectedStructure());
        List<Atom> caAtomListFilter = filterManager.filterAtoms(structureController.getFirstStructure());
        // filter Calpha
        List<String> activeChains = getActiveChainCompSelectionByStruct(getSelectedStructure());
        caAtomListFilter = caAtomListFilter.stream().filter((atom) -> atom.isAlphaCarbon()
                && activeChains.contains(atom.getChain().getIdentifier())
                && !atom.getResidue().isSolvent()
                && atom.getResidue().isAminoAcid()
                && atom.getResidue().getSequenceNumber() >= 400
                && atom.getResidue().getSequenceNumber() <= 600
                && getAtomIsAlternateLocationMatching(atom)
        ).collect(Collectors.toList());
        List<Vector3f> positionsInit = structureController.getFirstStructure().getCurrentAtomPositions();
        RealMatrix AjM = motionModelAjM(mode, caAtomListFilter, positionsInit);

        // The vectors of the group' points depend on the current position of the points, their trajectory is determined by:
        // xi(t) = exp(tAj)xi(0)
        Map<Atom, List<Vector3f>> pointTrajectoryMap = new HashMap<>();
        HashMap<Structure, List<Vector4f>> structureSpheresMap = new HashMap<>();
        // Trajectory creation with Transformation division    
        List<Vector4f> spheresPerAtomTrajectoryList = new ArrayList<>();
        double[] atomPosArray = new double[4];
        for (Atom ato : caAtomListFilter) {
            List<Vector4f> spheresTrajectoryList = new ArrayList<>();
            // TODO Becareful for structure with id holes!
            Vector3f atoPos = new Vector3f(positionsInit.get(ato.getId()));
            for (double pitch = 0d; pitch <= 1d; pitch = pitch + 0.1d) {
                atomPosArray[0] = atoPos.x;
                atomPosArray[1] = atoPos.y;
                atomPosArray[2] = atoPos.z;
                atomPosArray[3] = 1d;
                RealMatrix atomPosMat = MatrixUtils.createColumnRealMatrix(atomPosArray);
                RealMatrix AjMt = MatrixUtils.createRealMatrix(AjM.scalarMultiply(pitch).getData());
                RealMatrix AjMTexp = computeMatrixExp(AjMt);
                RealMatrix AjMTexp2 = compMatrixExpGnoatto(AjMt);
                RealMatrix trajResArray = MatrixUtils.createRealMatrix(AjMTexp.multiply(atomPosMat).getData());

                // f(x) = M(x) + t. Try first solution: Getting M and t (Matrix and vector) from AjMexp
                double[] trajXiArray = new double[3];
                trajXiArray[0] = trajResArray.getEntry(0, 0) / trajResArray.getEntry(3, 0);
                trajXiArray[1] = trajResArray.getEntry(1, 0) / trajResArray.getEntry(3, 0);
                trajXiArray[2] = trajResArray.getEntry(2, 0) / trajResArray.getEntry(3, 0);
                RealMatrix trajXi = MatrixUtils.createColumnRealMatrix(trajXiArray);

//                double[][] Marray = new double[3][3];
//                Marray[0][0] = AjM.getEntry(0, 0);
//                Marray[0][1] = AjM.getEntry(0, 1);
//                Marray[0][2] = AjM.getEntry(0, 2);
//                Marray[1][0] = AjM.getEntry(1, 0);
//                Marray[1][1] = AjM.getEntry(1, 1);
//                Marray[1][2] = AjM.getEntry(1, 2);
//                Marray[2][0] = AjM.getEntry(2, 0);
//                Marray[2][1] = AjM.getEntry(2, 1);
//                Marray[2][2] = AjM.getEntry(2, 2);
//                RealMatrix MjR = MatrixUtils.createRealMatrix(Marray);
//                double[] tjArray = new double[3];
//                tjArray[0] = AjM.getEntry(0, 3);
//                tjArray[0] = AjM.getEntry(1, 3);
//                tjArray[0] = AjM.getEntry(2, 3);
//                RealMatrix tjMat = MatrixUtils.createColumnRealMatrix(tjArray);
//                RealMatrix MjexpRXi = MatrixUtils.createRealMatrix(MjR.multiply(trajXi).getData());
//                RealMatrix MjexpRXiTj = MatrixUtils.createRealMatrix(MjexpRXi.add(tjMat).getData());
                Vector3f startXi = new Vector3f((float) trajXiArray[0], (float) trajXiArray[1], (float) trajXiArray[2]);
//                Vector3f fjXi = new Vector3f(startXi.x + (float) MjexpRXiTj.getEntry(0, 0), startXi.y + (float) MjexpRXiTj.getEntry(1, 0),
//                        startXi.z + (float) MjexpRXiTj.getEntry(2, 0));
//                spheresTrajectoryList.add(new Vector4f(fjXi.x, fjXi.y, fjXi.z, 0.2f));
                spheresTrajectoryList.add(new Vector4f(startXi.x, startXi.y, startXi.z, 0.2f));
            }
            spheresPerAtomTrajectoryList.addAll(spheresTrajectoryList);
            break;
        }
        structureSpheresMap.put(getSelectedStructure(), spheresPerAtomTrajectoryList);
        voronoiSpheresSnapMap.put(getActiveInitialStructureSnapshotIdByStruct(getSelectedStructure()), structureSpheresMap);
        // Handle visualization of atom trajectory points
        renderManager.activateStructureRenderingType(NMARenderingType.NMA_VORONOI_VERTICES);
        renderManager.activateStructureRenderingType(NMARenderingType.NMA_VORONOI);
        renderManager.refresh();
        RenderingRefresher.requestRefresh();
    }

    public RealMatrix compMatrixExpGnoatto(RealMatrix realM) {
        // Method from Alessandro Gnoatto
        Complex A00 = new Complex(realM.getEntry(0, 0), 0.0);
        Complex A01 = new Complex(realM.getEntry(0, 1), 0.0);
        Complex A02 = new Complex(realM.getEntry(0, 2), 0.0);
        Complex A03 = new Complex(realM.getEntry(0, 3), 0.0);
        Complex A10 = new Complex(realM.getEntry(1, 0), 0.0);
        Complex A11 = new Complex(realM.getEntry(1, 1), 0.0);
        Complex A12 = new Complex(realM.getEntry(1, 2), 0.0);
        Complex A13 = new Complex(realM.getEntry(1, 3), 0.0);
        Complex A20 = new Complex(realM.getEntry(2, 0), 0.0);
        Complex A21 = new Complex(realM.getEntry(2, 1), 0.0);
        Complex A22 = new Complex(realM.getEntry(2, 2), 0.0);
        Complex A23 = new Complex(realM.getEntry(2, 3), 0.0);
        Complex A30 = new Complex(realM.getEntry(3, 0), 0.0);
        Complex A31 = new Complex(realM.getEntry(3, 1), 0.0);
        Complex A32 = new Complex(realM.getEntry(3, 2), 0.0);
        Complex A33 = new Complex(realM.getEntry(3, 3), 0.0);
        Complex[][] data = {{A00, A01, A02, A03}, {A10, A11, A12, A13}, {A20, A21, A22, A23}, {A30, A31, A32, A33}};
        FieldMatrix<Complex> myMatrix = MatrixUtils.createFieldMatrix(data);
        FieldMatrix<Complex> resAjMexp = MatrixExponential.compute(myMatrix);

        int row = resAjMexp.getRowDimension();
        int col = resAjMexp.getColumnDimension();
        double[][] realData = new double[row][col];
        for (int i = 0; i <= row - 1; i++) {
            for (int j = 0; j <= col - 1; j++) {
                realData[i][j] = resAjMexp.getEntry(i, j).getReal();
            }
        }
        return MatrixUtils.createRealMatrix(realData);
    }

    public RealMatrix computeMatrixExp(RealMatrix A) {
        double j = Math.max(0, 1 + (Math.floor(Math.log(pNorm(A, 2)))));
        A = A.scalarMultiply(Math.pow(2, -j));
        RealMatrix I = MatrixUtils.createRealIdentityMatrix(A.getColumnDimension());
        RealMatrix D = MatrixUtils.createRealMatrix(I.getData());
        RealMatrix N = MatrixUtils.createRealMatrix(I.getData());
        RealMatrix X = MatrixUtils.createRealMatrix(I.getData());
        double c = 1d;
        for (int k = 1; k <= 6; k++) {
            c = c * (6 - k + 1) / (k * (12 - k + 1));
            X = A.multiply(X);
            N = N.add(X.scalarMultiply(c));
            D = D.add(X.scalarMultiply(Math.pow(-1, k) * c));
        }
        RealMatrix Dinv = MatrixUtils.inverse(D);
        X = Dinv.multiply(N);
//        X = Math.pow(X, Math.pow(2, j));
        double[][] baseArray = matrixPower(X.getData(), (long) Math.pow(2, j));
        RealMatrix retMat = MatrixUtils.createRealMatrix(baseArray);
        return retMat;
    }

    /**
     * compute pow(base, pow) O(N^3) * logN
     *
     */
    public double[][] matrixPower(double[][] base, long pow) {
        int N = base.length;
        double[][] ans = new double[N][N];
        // generate identity matrix
        for (int i = 0; i < N; i++) {
            ans[i][i] = 1;
        }
        // binary exponentiation
        while (pow != 0) {
            if ((pow & 1) != 0) {
                ans = multiplyMatrix(ans, base);
            }
            base = multiplyMatrix(base, base);
            pow >>= 1;
        }
        return ans;
    }

    /**
     * compute m * m2 O(N^3)
     *
     */
    public double[][] multiplyMatrix(double[][] m, double[][] m2) {
        int N = m.length;
        double[][] ans = new double[N][N];
        for (int i = 0; i < N; i++) {
            for (int j = 0; j < N; j++) {
                ans[i][j] = 0;
                for (int k = 0; k < N; k++) {
                    ans[i][j] += m[i][k] * m2[k][j];
                }
            }
        }
        return ans;
    }

    public RealMatrix computeMatrixLog(RealMatrix Aj) {
        int k = 0;
        RealMatrix I = MatrixUtils.createRealIdentityMatrix(Aj.getColumnDimension());
        while (pNorm(Aj.subtract(I), 2) > 0.5) {
            Aj = computeMatrixSqrt(Aj);
            k = k + 1;
        }
        Aj = I.subtract(Aj);
        RealMatrix Z = MatrixUtils.createRealMatrix(Aj.getData());
        RealMatrix X = MatrixUtils.createRealMatrix(Aj.getData());
        int i = 1;
        double epsilon = 0.0001;
        while (pNorm(Z, 2) > epsilon) {
            Z = Z.multiply(Aj);
            i = i + 1;
            X = X.add(Z.scalarMultiply(1 / i));
        }
        X = X.scalarMultiply(Math.pow(2, k));
        return X;
    }

    public RealMatrix computeMatrixSqrt(RealMatrix A) {
        RealMatrix I = MatrixUtils.createRealIdentityMatrix(A.getColumnDimension());
        RealMatrix X = MatrixUtils.createRealMatrix(A.getData());
        RealMatrix Y = MatrixUtils.createRealMatrix(I.getData());
        double epsilon = 0.0001;
        while (pNorm(X.multiply(X).subtract(A), 2) > epsilon) {
            X = (X.add(MatrixUtils.inverse(Y))).scalarMultiply(0.5);
            Y = (Y.add(MatrixUtils.inverse(X))).scalarMultiply(0.5);
        }
        return X;
    }

    /**
     * Compute sum(abs(v).^p)^(1/p).
     *
     * @param myArray
     * @param p
     *
     * @return
     */
    private static double pNorm(RealMatrix A, int p) {
        double mySum = 0;
        for (int i = 0; i < A.getRowDimension(); i++) {
            for (int j = 0; j < A.getColumnDimension(); j++) {
                Double entry = A.getEntry(i, j);
                mySum += Math.pow(entry, p);
            }
        }
        return Math.pow(mySum, 1.0 / p);
    }

    public void motionModelAjMOjAlgo(NMA mode, double[][] caAtomListFilter,
            double[][] positionsInit) {
        // TODO double[][] return statement
        double[][] modeVecArray = TransformListVector3fTo2DArray(mode.getModeArrayList());

        // compute the right hand side for 0 (x)
        double[][] scaledXi2DArray = new double[caAtomListFilter.length][4];
        double[] posArrayXi = new double[4];
        double[] xi = new double[4];

        for (int i = 0; i < caAtomListFilter[0].length; i++) {
            for (int j = 0; j < caAtomListFilter.length; j++) {
                double modeVecX = modeVecArray[j][i];

                double[] atomPosX = caAtomListFilter[j];
                posArrayXi[0] = atomPosX[0];
                posArrayXi[1] = atomPosX[1];
                posArrayXi[2] = atomPosX[2];
                posArrayXi[3] = 1d;

                xi[0] = posArrayXi[0] * modeVecX;
                xi[1] = posArrayXi[1] * modeVecX;
                xi[2] = posArrayXi[2] * modeVecX;
                xi[3] = posArrayXi[3] * modeVecX;

                scaledXi2DArray[i][0] = scaledXi2DArray[i][0] + xi[0];
                scaledXi2DArray[i][1] = scaledXi2DArray[i][1] + xi[1];
                scaledXi2DArray[i][2] = scaledXi2DArray[i][2] + xi[2];
                scaledXi2DArray[i][3] = scaledXi2DArray[i][3] + xi[3];
            }
        }

        // compute the position outer product: 4x4 Matrix
        double[] vecArray = new double[4];
        double[][] Xi = new double[4][4];
        Primitive64Store mtrxOuterXi = Primitive64Store.FACTORY.rows(Xi);
        for (int j = 0; j < caAtomListFilter.length; j++) {

            double[] atomPosX = caAtomListFilter[j];
            vecArray[0] = atomPosX[0];
            vecArray[1] = atomPosX[1];
            vecArray[2] = atomPosX[2];
            vecArray[3] = 1d;

            Primitive64Store vecXi = Primitive64Store.FACTORY.row(vecArray);

        }

        // TODO change the atomPsoList, XI, outerXi variables here
        List<Vector3f> atomPosList = new ArrayList<>();
        double[][] XI = new double[4][4];
        RealMatrix outerXi = MatrixUtils.createRealMatrix(XI);

        for (Vector3f atomPosVec : atomPosList) {
            vecArray[0] = atomPosVec.x;
            vecArray[1] = atomPosVec.y;
            vecArray[2] = atomPosVec.z;
            vecArray[3] = 1d;
            RealVector xiVec = new ArrayRealVector(vecArray);
            RealMatrix xiOuterMartix = xiVec.outerProduct(xiVec);
            outerXi = outerXi.add(xiOuterMartix);
        }

        // Primitive64Store mtrxatomPos = Primitive64Store.FACTORY.rows(atomPosArray);
        //MatrixStore<Double> mtrxCompRotVRotV_centerOfMassNeg = mtrxCompRotVRotV.multiply(mtrxCenterOfMassNeg);
        //double[] compRotVRotV_centerOfMassNeg = mtrxCompRotVRotV_centerOfMassNeg.toRawCopy1D();
    }

    public RealMatrix motionModelAjM(/*Set<Atom> caAtomSet, NMA mode)*/NMA mode, List<Atom> caAtomListFilter, List<Vector3f> positionsInit) {

        List<Vector3f> atomPosList = new ArrayList<>();
        List<Vector3f> modeVecList = new ArrayList<>(mode.getModeArrayList());

        for (Atom ato : caAtomListFilter) {
            if (ato.isAlphaCarbon()) {
                Vector3f atoPos = new Vector3f(positionsInit.get(ato.getId()));
                atomPosList.add(atoPos);
            }
        }

        // compute the right hand side for 0 (x)
        double[] scaledXiArray = new double[4];
        double[] posArrayXi = new double[4];
        RealVector scaledXi = new ArrayRealVector(scaledXiArray);
        for (Atom atomX : caAtomListFilter) {
            float modeVecX = modeVecList.get(caAtomListFilter.indexOf(atomX)).x;
            Vector3f atomPosX = atomX.getPosition(getActiveInitialStructureSnapshotIdByStruct(getSelectedStructure()));
            posArrayXi[0] = atomPosX.x;
            posArrayXi[1] = atomPosX.y;
            posArrayXi[2] = atomPosX.z;
            posArrayXi[3] = 1d;
            RealVector xi = new ArrayRealVector(posArrayXi);
            xi = xi.mapMultiply(modeVecX);
            scaledXi = scaledXi.add(xi);
        }
        double[] scaledYiArray = new double[4];
        double[] posArrayYi = new double[4];
        RealVector scaledYi = new ArrayRealVector(scaledYiArray);
        for (Atom atomY : caAtomListFilter) {
            float modeVecY = modeVecList.get(caAtomListFilter.indexOf(atomY)).y;
            Vector3f atomPosY = atomY.getPosition(getActiveInitialStructureSnapshotIdByStruct(getSelectedStructure()));
            posArrayYi[0] = atomPosY.x;
            posArrayYi[1] = atomPosY.y;
            posArrayYi[2] = atomPosY.z;
            posArrayYi[3] = 1d;
            RealVector yi = new ArrayRealVector(posArrayYi);
            yi = yi.mapMultiply(modeVecY);
            scaledYi = scaledYi.add(yi);
        }
        double[] scaledZiArray = new double[4];
        double[] posArrayZi = new double[4];
        RealVector scaledZi = new ArrayRealVector(scaledZiArray);
        for (Atom atomZ : caAtomListFilter) {
            float modeVecZ = modeVecList.get(caAtomListFilter.indexOf(atomZ)).z;
            Vector3f atomPosZ = atomZ.getPosition(getActiveInitialStructureSnapshotIdByStruct(getSelectedStructure()));
            posArrayZi[0] = atomPosZ.x;
            posArrayZi[1] = atomPosZ.y;
            posArrayZi[2] = atomPosZ.z;
            posArrayZi[3] = 1d;
            RealVector zi = new ArrayRealVector(posArrayZi);
            zi = zi.mapMultiply(modeVecZ);
            scaledZi = scaledZi.add(zi);
        }

        // Compute 4th row of Aj in Equation 3
        double[] scaledWiArray = new double[4];
        double[] posArrayWi = new double[4];
        RealVector scaledWi = new ArrayRealVector(scaledWiArray);
        for (Atom atomW : caAtomListFilter) {
            float modeVecW = 1f;
            Vector3f atomPosW = atomW.getPosition(getActiveInitialStructureSnapshotIdByStruct(getSelectedStructure()));
            posArrayWi[0] = atomPosW.x;
            posArrayWi[1] = atomPosW.y;
            posArrayWi[2] = atomPosW.z;
            posArrayWi[3] = 1d;
            RealVector wi = new ArrayRealVector(posArrayWi);
            wi = wi.mapMultiply(modeVecW);
            scaledWi = scaledWi.add(wi);
        }

        // compute the position outer product: 4x4 Matrix
        double[] vecArray = new double[4];
        double[][] XI = new double[4][4];
        RealMatrix outerXi = MatrixUtils.createRealMatrix(XI);
        for (Vector3f atomPosVec : atomPosList) {
            vecArray[0] = atomPosVec.x;
            vecArray[1] = atomPosVec.y;
            vecArray[2] = atomPosVec.z;
            vecArray[3] = 1d;
            RealVector xi = new ArrayRealVector(vecArray);
            RealMatrix xiOuterMartix = xi.outerProduct(xi);
            outerXi = outerXi.add(xiOuterMartix);
        }

        // Cholesky decomposition to get X: [0Aj]T
        double[] xiArray = new double[4];
        xiArray[0] = scaledXi.getEntry(0);
        xiArray[1] = scaledXi.getEntry(1);
        xiArray[2] = scaledXi.getEntry(2);
        xiArray[3] = scaledXi.getEntry(3);
        RealVector xiReal = new ArrayRealVector(xiArray);
        CholeskyDecomposition cholesky = new CholeskyDecomposition(outerXi);
        RealVector AjTZero = cholesky.getSolver().solve(xiReal);
        double[] yiArray = new double[4];
        yiArray[0] = scaledYi.getEntry(0);
        yiArray[1] = scaledYi.getEntry(1);
        yiArray[2] = scaledYi.getEntry(2);
        yiArray[3] = scaledYi.getEntry(3);
        RealVector yiReal = new ArrayRealVector(yiArray);
        CholeskyDecomposition choleskyY = new CholeskyDecomposition(outerXi);
        RealVector AjTOne = choleskyY.getSolver().solve(yiReal);
        double[] ziArray = new double[4];
        ziArray[0] = scaledZi.getEntry(0);
        ziArray[1] = scaledZi.getEntry(1);
        ziArray[2] = scaledZi.getEntry(2);
        ziArray[3] = scaledZi.getEntry(3);
        RealVector ziReal = new ArrayRealVector(ziArray);
        CholeskyDecomposition choleskyZ = new CholeskyDecomposition(outerXi);
        RealVector AjTTwo = choleskyZ.getSolver().solve(ziReal);
        double[] wiArray = new double[4];
        wiArray[0] = scaledWi.getEntry(0);
        wiArray[1] = scaledWi.getEntry(1);
        wiArray[2] = scaledWi.getEntry(2);
        wiArray[3] = scaledWi.getEntry(3);
        RealVector wiReal = new ArrayRealVector(wiArray);
        CholeskyDecomposition choleskyW = new CholeskyDecomposition(outerXi);
        RealVector AjTThree = choleskyW.getSolver().solve(wiReal);

//        // Solve the whole 4x4 linear system of equation with CholeskyDecomposition?
//        RealMatrix scaledXiMatrix = MatrixUtils.createColumnRealMatrix(scaledXiArray);
//        RealMatrix scaledYiMatrix = MatrixUtils.createColumnRealMatrix(scaledYiArray);
//        RealMatrix scaledZiMatrix = MatrixUtils.createColumnRealMatrix(scaledZiArray);
//        RealMatrix scaledWiMatrix = MatrixUtils.createColumnRealMatrix(scaledWiArray);
//        CholeskyDecomposition choleskyAll = new CholeskyDecomposition(combineMatricesVertically(outerXi));
//        RealMatrix AjTAll = choleskyAll.getSolver().solve(combineSubmatrices(scaledXiMatrix, scaledYiMatrix, scaledZiMatrix, scaledWiMatrix));
        // Get the AjT (Transpose) to Aj??
        // Build Aj Matrix
        double[][] Aj = new double[4][4];
        Aj[0][0] = AjTZero.getEntry(0);
        Aj[0][1] = AjTZero.getEntry(1);
        Aj[0][2] = AjTZero.getEntry(2);
        Aj[0][3] = AjTZero.getEntry(3);
        Aj[1][0] = AjTOne.getEntry(0);
        Aj[1][1] = AjTOne.getEntry(1);
        Aj[1][2] = AjTOne.getEntry(2);
        Aj[1][3] = AjTOne.getEntry(3);
        Aj[2][0] = AjTTwo.getEntry(0);
        Aj[2][1] = AjTTwo.getEntry(1);
        Aj[2][2] = AjTTwo.getEntry(2);
        Aj[2][3] = AjTTwo.getEntry(3);
        Aj[3][0] = AjTThree.getEntry(0);
        Aj[3][1] = AjTThree.getEntry(1);
        Aj[3][2] = AjTThree.getEntry(2);
        Aj[3][3] = AjTThree.getEntry(3);

        RealMatrix AjM = MatrixUtils.createRealMatrix(Aj);
        return AjM;
    }

    public RealMatrix combineMatricesVertically(RealMatrix matToCombine1) {
        double firsQuadrant[][] = matToCombine1.getData();
        int totalRowLength = matToCombine1.getRowDimension() * 4;
        int totalColumnLength = matToCombine1.getColumnDimension();
        double[][] finalMatrix = new double[totalRowLength][totalColumnLength];
        int rowCpt = 0;
        int inputMatrixCpt = 0;
        for (int i = 0; i <= totalRowLength - 1; i++) {
            if (rowCpt != 0 && rowCpt % 4 == 0) {
                inputMatrixCpt++;
            }
            for (int j = 0; j <= totalColumnLength - 1; j++) {
                finalMatrix[i][j] = firsQuadrant[i - (4 * inputMatrixCpt)][j];
            }
            rowCpt++;
        }
        return MatrixUtils.createRealMatrix(finalMatrix);
    }

    public RealMatrix combineSubmatrices(RealMatrix matToCombine1, RealMatrix matToCombine2,
            RealMatrix matToCombine3, RealMatrix matToCombine4) {
        double leftSuperiorQuadrant[][] = matToCombine1.getData();
        double rightSuperiorQuadrant[][] = matToCombine2.getData();
        double leftInferiorQuadrant[][] = matToCombine3.getData();
        double rightInferiorQuadrant[][] = matToCombine4.getData();
        double m_intermediate_left[][] = new double[leftSuperiorQuadrant.length + leftInferiorQuadrant.length][];
        double m_intermediate_right[][] = new double[rightSuperiorQuadrant.length + rightInferiorQuadrant.length][];
        // Concat leftSuperiorQuadrant and leftInferiorQuadrant in column
        System.arraycopy(leftSuperiorQuadrant, 0, m_intermediate_left, 0, leftSuperiorQuadrant.length);
        System.arraycopy(leftInferiorQuadrant, 0, m_intermediate_left, leftSuperiorQuadrant.length, leftInferiorQuadrant.length);
        // Concat rightSuperiorQuadrant and rightInferiorQuadrant in column
        System.arraycopy(rightSuperiorQuadrant, 0, m_intermediate_right, 0, rightSuperiorQuadrant.length);
        System.arraycopy(rightInferiorQuadrant, 0, m_intermediate_right, rightSuperiorQuadrant.length, rightInferiorQuadrant.length);
        double m_final[][] = new double[m_intermediate_left.length][m_intermediate_left[0].length + m_intermediate_right[0].length];
        // For each row of the final matrix
        for (int i = 0; i < m_final.length; i++) {
            // For each column of the final matrix     
            for (int j = 0; j < m_final[0].length; j++) {
                // If j corresponds to the left columns, add left matrix values 
                if (j < m_intermediate_left[0].length) {
                    m_final[i][j] = m_intermediate_left[i][j];
                } // If j corresponds to the right columns, add the right matrix values
                else {
                    m_final[i][j] = m_intermediate_right[i][j - m_intermediate_left[0].length];
                }
            }
        }
        return MatrixUtils.createRealMatrix(m_final);
    }

    public Vector4f sphereGeometricFitting(ArrayList<Vector3f> listVec) {
//        function (xc, yc, zc, R)= sphere_fit(x,y,z)
//      .* is element-wise multiplication
        List<Float> x = listVec.stream()
                .map(Vector3f::getX)
                .collect(Collectors.toList());
        List<Float> y = listVec.stream()
                .map(Vector3f::getY)
                .collect(Collectors.toList());
        List<Float> z = listVec.stream()
                .map(Vector3f::getZ)
                .collect(Collectors.toList());
        int N = listVec.size();
        float Sx = (float) x.stream().mapToDouble(n -> n).sum();
        float Sy = (float) y.stream().mapToDouble(n -> n).sum();
        float Sz = (float) z.stream().mapToDouble(n -> n).sum();
        float Sxx = (float) x.stream().mapToDouble(s -> s * s).reduce(0.0, Double::sum);
        float Syy = (float) y.stream().mapToDouble(s -> s * s).reduce(0.0, Double::sum);
        float Szz = (float) z.stream().mapToDouble(s -> s * s).reduce(0.0, Double::sum);
        float Sxy = (float) IntStream.range(0, Math.min(x.size(), y.size()))
                .mapToDouble(i -> x.get(i) * y.get(i)).sum();
        float Sxz = (float) IntStream.range(0, Math.min(x.size(), z.size()))
                .mapToDouble(i -> x.get(i) * z.get(i)).sum();
        float Syz = (float) IntStream.range(0, Math.min(y.size(), z.size()))
                .mapToDouble(i -> y.get(i) * z.get(i)).sum();
        float Sxxx = (float) x.stream().mapToDouble(s -> s * s * s).reduce(0.0, Double::sum);
        float Syyy = (float) y.stream().mapToDouble(s -> s * s * s).reduce(0.0, Double::sum);
        float Szzz = (float) z.stream().mapToDouble(s -> s * s * s).reduce(0.0, Double::sum);
        float Sxyy = (float) IntStream.range(0, Math.min(x.size(), y.size()))
                .mapToDouble(i -> x.get(i) * y.get(i) * y.get(i)).sum();
        float Sxzz = (float) IntStream.range(0, Math.min(x.size(), z.size()))
                .mapToDouble(i -> x.get(i) * z.get(i) * z.get(i)).sum();
        float Sxxy = (float) IntStream.range(0, Math.min(x.size(), y.size()))
                .mapToDouble(i -> x.get(i) * x.get(i) * y.get(i)).sum();
        float Sxxz = (float) IntStream.range(0, Math.min(x.size(), z.size()))
                .mapToDouble(i -> x.get(i) * x.get(i) * z.get(i)).sum();
        float Syyz = (float) IntStream.range(0, Math.min(y.size(), z.size()))
                .mapToDouble(i -> y.get(i) * y.get(i) * z.get(i)).sum();
        float Syzz = (float) IntStream.range(0, Math.min(y.size(), z.size()))
                .mapToDouble(i -> y.get(i) * z.get(i) * z.get(i)).sum();
        float A1 = Sxx + Syy + Szz;
        float a = 2 * Sx * Sx - 2 * N * Sxx;
        float b = 2 * Sx * Sy - 2 * N * Sxy;
        float c = 2 * Sx * Sz - 2 * N * Sxz;
        float d = -N * (Sxxx + Sxyy + Sxzz) + A1 * Sx;

        float e = 2 * Sx * Sy - 2 * N * Sxy;
        float f = 2 * Sy * Sy - 2 * N * Syy;
        float g = 2 * Sy * Sz - 2 * N * Syz;
        float h = -N * (Sxxy + Syyy + Syzz) + A1 * Sy;
        float j = 2 * Sx * Sz - 2 * N * Sxz;
        float k = 2 * Sy * Sz - 2 * N * Syz;
        float l = 2 * Sz * Sz - 2 * N * Szz;
        float m = -N * (Sxxz + Syyz + Szzz) + A1 * Sz;
        float delta = a * (f * l - g * k) - e * (b * l - c * k) + j * (b * g - c * f);

        float xc = (d * (f * l - g * k) - h * (b * l - c * k) + m * (b * g - c * f)) / delta;
        float yc = (a * (h * l - m * g) - e * (d * l - m * c) + j * (d * g - h * c)) / delta;
        float zc = (a * (f * m - h * k) - e * (b * m - d * k) + j * (b * h - d * f)) / delta;
        float R = (float) Math.sqrt((xc * xc) + (yc * yc) + (zc * zc) + (A1 - 2 * (xc * Sx + yc * Sy + zc * Sz)) / N);

        return new Vector4f(xc, yc, zc, R);
    }

    public Double compTunnelRMSD(ModeTrajectory m, NMA nma, double amp, HashMap<Atom, Vector3f> snapMap,
            HashMap<Atom, Vector3f> posInitTunnel) {
        Set<Chain> set = new HashSet(m.getChains());
        HashMap<Atom, Vector3f> mapPosChain = new HashMap<>();
        HashMap<Atom, Vector3f> mapPosTunnel = new HashMap<>();
        double rmsdTunnel = 0.;
        if (!posInitTunnel.isEmpty()) {

            // Need to detect if posInitMapByStruct Atom selection span across multiple chains
            for (Atom atSel : posInitTunnel.keySet()) {
                if (!set.contains(atSel.getChain())) {
                    set.add(atSel.getChain());
                }
            }
            for (Atom at : snapMap.keySet()) {
                if (set.contains(at.getChain()) && at.getResidue().isAminoAcid()) {
                    mapPosChain.put(at, snapMap.get(at));
                }
            }
            // compute RMSD for sub list of Tunnel initialStructurePositions
            for (Atom atInit : posInitTunnel.keySet()) {
                if (mapPosChain.containsKey(atInit)) {
                    mapPosTunnel.put(atInit, mapPosChain.get(atInit));
                }
            }
            rmsdTunnel = m.computeRMSD2(posInitTunnel, mapPosTunnel);
        }
        return rmsdTunnel;
    }

    public SimpleEntry<Double, Double> compFeaturesFromAtoms(ModeTrajectory m, NMA nma, double amp, HashMap<Atom, Vector3f> posInit, HashMap<Atom, Vector3f> snapMap,
            HashMap<Atom, Vector3f> posInitTunnel) {
        Set<Chain> set = new HashSet(m.getChains());
        HashMap<Atom, Vector3f> inPosChain = new HashMap<>();
        HashMap<Atom, Vector3f> mapPosChain = new HashMap<>();
        HashMap<Atom, Vector3f> mapPosTunnel = new HashMap<>();
        // atom filtering in case posInitMapByStruct selection is smaller (Tunnel case)
//        HashMap<Atom, Vector3f> tunnelInitMap = new HashMap<>();
        double rmsdTunnel = 0.;
        double rmsd = 0.;
        if (!posInitTunnel.isEmpty()) {
            // Need to remove non-AA structureAllAtoms in tunnel surrounding
            Iterator<Map.Entry<Atom, Vector3f>> itr = posInitTunnel.entrySet().iterator();
            while (itr.hasNext()) {
                Map.Entry<Atom, Vector3f> entry = itr.next();
                if (!entry.getKey().getResidue().isAminoAcid()) {
                    itr.remove();
                }
            }
            // Need to detect if posInitMapByStruct Atom selection span across multiple chains
            for (Atom atSel : posInitTunnel.keySet()) {
                if (!set.contains(atSel.getChain())) {
                    set.add(atSel.getChain());
                }
            }
            // chain filtering (works only if tunnel doesnt span across multiple chains
            for (Atom at : posInit.keySet()) {
                if (set.contains(at.getChain()) && at.getResidue().isAminoAcid()) {
                    inPosChain.put(at, posInit.get(at));
                }
            }
            for (Atom at : snapMap.keySet()) {
                if (set.contains(at.getChain()) && at.getResidue().isAminoAcid()) {
                    mapPosChain.put(at, snapMap.get(at));
                }
            }
            // compute RMSD for sub list of Tunnel initialStructurePositions
            for (Atom atInit : posInitTunnel.keySet()) {
                if (mapPosChain.containsKey(atInit)) {
                    mapPosTunnel.put(atInit, mapPosChain.get(atInit));
                }
            }
            rmsdTunnel = m.computeRMSD2(posInitTunnel, mapPosTunnel);
            rmsd = m.computeRMSD2(inPosChain, mapPosChain);
        } else {
            // chain filtering (works only if tunnel doesnt span across multiple chains
            for (Atom at : posInit.keySet()) {
                if (set.contains(at.getChain()) && at.getResidue().isAminoAcid()) {
                    inPosChain.put(at, posInit.get(at));
                }
            }
            for (Atom at : snapMap.keySet()) {
                if (set.contains(at.getChain()) && at.getResidue().isAminoAcid()) {
                    mapPosChain.put(at, snapMap.get(at));
                }
            }
            rmsd = m.computeRMSD2(inPosChain, mapPosChain);
        }
//        if (!tunnelInitMap.isEmpty()) {
//            rmsdTunnel = m.computeRMSD2(tunnelInitMap, mapPosChain);
//            rmsd = m.computeRMSD2(inPosChain, mapPosChain);
//        } else {
//            rmsd = m.computeRMSD2(inPosChain, mapPosChain);
//        }
//        NMADataItem result = new NMADataItem(rmsd, rmsdTunnel, nma, amp, 0.);
        return new SimpleEntry<>(rmsd, rmsdTunnel);
    }

    @Deprecated
    public List<NMADataItem> compRMSDFromSnaps(ModeTrajectory m, HashMap<Entry<NMA, Double>, List<Vector3f>> snaps, HashMap<Integer, Vector3f> posMap) {
        for (Entry<NMA, Double> entry : snaps.keySet()) {
            if (entry.getValue() == 0) {
                List<Vector3f> position = snaps.get(entry);

                for (int k = 0; k < position.size(); k++) {
                    double epsilon = 0.01;

                    Vector3f tmp = new Vector3f(posMap.get(k));
                    tmp.sub(position.get(k));

                    if (tmp.x > epsilon || tmp.z > epsilon || tmp.y > epsilon) {
                        int i = 0;
                    }
                }
                int b = 0;
            }
        }
        List<NMADataItem> result = new ArrayList<>();
        Structure struct = m.getStructure();
        Set<String> set = new HashSet(m.getChains());
        List<Vector3f> inPosChain = new ArrayList<>();
        for (Chain ch : struct.getChains(set)) {
            for (Atom at : ch.getAtoms()) {
                if (at.getResidue().isAminoAcid()) {
                    inPosChain.add(at.getPosition(getActiveInitialStructureSnapshotIdByStruct(struct)));
                }
            }
        }
        for (Map.Entry<Entry<NMA, Double>, List<Vector3f>> entry : snaps.entrySet()) {
            List<Vector3f> tunnelSnapList = new ArrayList<>();
            // compute RMSD for sub list of Tunnel initialStructurePositions
            for (int i = 0; i < entry.getValue().size(); i++) {
                if (posMap.containsKey(i)) {
                    tunnelSnapList.add(entry.getValue().get(i));
                }
            }
            double rmsdTunnel = m.computeRMSD(tunnelSnapList, new ArrayList<>(posMap.values()));
            double rmsd = m.computeRMSD(entry.getValue(), inPosChain);
//            result.add(new NMADataItem(rmsd, rmsdTunnel, entry.getKey().getKey(), entry.getKey().getValue()));
        }
        return result;
    }

    private Promise<Object> loadAndApplyStructuralAlignment(StorableNMAResultsAndActiveModes storableNMAResultsAndActiveModes, LoadContext context) {
        // Prepare the wrapping of Mustang
        ListenableRunnable runnable = new ListenableRunnable(1) {
            @Override
            public void run() throws Exception {
                try {
                    File alignmentDir = storableNMAResultsAndActiveModes.structureAlignmentComputationDirectory;
                    if (alignmentDir == null || !alignmentDir.exists()) {
                        throw new IOException("Structural alignment directory not found");
                    }

                    // Load alignment files
                    File afastFile = new File(alignmentDir, "testMustang.afasta");
                    File rmsRotFile = new File(alignmentDir, "testMustang.rms_rot");

                    if (!afastFile.exists() || !rmsRotFile.exists()) {
                        throw new IOException("One or more alignment files are missing");
                    }

                    // Get the list of structures
                    Set<Structure> selectedStructSet = getSelectedStructuresFromFirst();
                    List<Structure> structList = structureController.getStructures();

                    // Check if we have any structures to work with
                    if (structList.isEmpty()) {
                        LOG_NMA.warn("No structures available for alignment");
                        return;
                    }

                    List<Structure> filteredSelectedStructList = new ArrayList<>();
                    if (selectedStructSet != null && !selectedStructSet.isEmpty()) {
                        // Only include structures that are both in the selection set and in the loaded structures list
                        filteredSelectedStructList = structList.stream()
                                .filter(s -> selectedStructSet.contains(s))
                                .collect(Collectors.toList());
                        LOG_NMA.info("Selected structures for alignment: " + filteredSelectedStructList.size());
                    } else {
                        // Detect aligned structures from the .afasta file
                        LOG_NMA.info("No structure selection found, detecting from alignment file");
                        List<String> alignedStructurePaths = new ArrayList<>();
                        try (BufferedReader reader = new BufferedReader(new FileReader(afastFile))) {
                            String line;
                            while ((line = reader.readLine()) != null) {
                                if (line.startsWith(">")) {
                                    // Remove the '>' and trim whitespace to obtain the structure's file path
                                    String filePath = line.substring(1).trim();
                                    alignedStructurePaths.add(filePath);
                                    LOG_NMA.info("Found aligned structure path: " + filePath);
                                }
                            }
                        } catch (IOException e) {
                            LOG_NMA.error("Error reading the alignment file: " + e.getMessage(), e);
                            throw new RuntimeException("Error reading the alignment file: " + e.getMessage(), e);
                        }

                        // Match structures by path
                        if (!alignedStructurePaths.isEmpty()) {
                            Map<String, Structure> structPathMap = new HashMap<>();
                            for (Structure s : structList) {
                                if (!s.getSources().isEmpty()) {
                                    String path = s.getSources().get(0).getAbsolutePath();
                                    structPathMap.put(path, s);
                                    // Also add just the filename for more flexible matching
                                    File file = new File(path);
                                    structPathMap.put(file.getName(), s);
                                }
                            }

                            // Find structures matching the aligned paths
                            for (String alignedPath : alignedStructurePaths) {
                                Structure matchedStruct = null;

                                // Try direct path matching
                                if (structPathMap.containsKey(alignedPath)) {
                                    matchedStruct = structPathMap.get(alignedPath);
                                } else {
                                    // Try matching just by filename
                                    File file = new File(alignedPath);
                                    String fileName = file.getName();
                                    if (structPathMap.containsKey(fileName)) {
                                        matchedStruct = structPathMap.get(fileName);
                                    } else {
                                        // Try more fuzzy matching
                                        for (Map.Entry<String, Structure> entry : structPathMap.entrySet()) {
                                            if (entry.getKey().endsWith(fileName)) {
                                                matchedStruct = entry.getValue();
                                                break;
                                            }
                                        }
                                    }
                                }

                                if (matchedStruct != null && !filteredSelectedStructList.contains(matchedStruct)) {
                                    filteredSelectedStructList.add(matchedStruct);
                                    LOG_NMA.info("Matched structure from alignment: " + matchedStruct.getName());
                                } else {
                                    LOG_NMA.warn("Could not find structure matching path: " + alignedPath);
                                }
                            }
                        }
                    }

                    // Verify we have structures to align
                    if (filteredSelectedStructList.isEmpty()) {
                        LOG_NMA.warn("No structures matched for alignment");
                        return;
                    }

                    LOG_NMA.info("Processing " + filteredSelectedStructList.size() + " structures for alignment");

                    // Get the absolute paths of the selected structures
                    String[] absPathStructArray = filteredSelectedStructList.stream()
                            .filter(s -> !s.getSources().isEmpty()) // Only include structures with sources
                            .map(struct -> struct.getSources().get(0).getAbsolutePath())
                            .toArray(String[]::new);

                    if (absPathStructArray.length < filteredSelectedStructList.size()) {
                        LOG_NMA.warn("Some structures don't have source files and will be excluded from alignment");
                    }

                    if (absPathStructArray.length == 0) {
                        LOG_NMA.warn("No structures with source files found for alignment");
                        return;
                    }

                    // Create MustangWrapper with the list of structures and alignment directory
                    mustangWrapper = new MustangWrapper(absPathStructArray, filteredSelectedStructList, new File(alignmentDir, "testMustang"));
                    setMustangWrapperMapByStructList(filteredSelectedStructList, mustangWrapper);

                    // Read the alignment results from the output file
                    Map<Structure, List<String>> returnAlign = mustangWrapper.readAlignmentFromFile(afastFile.getAbsolutePath());
                    if (returnAlign.isEmpty()) {
                        LOG_NMA.warn("No alignment data could be read from file");
                        return;
                    }

                    returnAlignment = returnAlign;
                    LOG_NMA.info("Read alignment data for " + returnAlignment.size() + " structures");

                    // Only proceed with parsing rotation/translation if we have alignment data
                    if (!returnAlignment.isEmpty()) {
                        // Parse Mustang output files
                        MustangParser mustangParser = new MustangParser(filteredSelectedStructList);
                        mustangParser.parse(rmsRotFile.getAbsolutePath());

                        // Retrieve rotations and translations mapped by Structure
                        Map<Structure, double[][]> rotationMatrices = mustangParser.getRotations();
                        Map<Structure, double[][]> translationMatrices = mustangParser.getTranslations();

                        if (rotationMatrices.isEmpty() || translationMatrices.isEmpty()) {
                            LOG_NMA.warn("No rotation or translation matrices found");
                            return;
                        }

                        // Output of RMSD
                        Map<Pair<Structure, Structure>, Double> rmsd = mustangParser.getRmsds();
                        LOG_NMA.info("RMSD data available for " + rmsd.size() + " structure pairs");

                        // Align visualized molecules - only include structures with rotation/translation data
                        List<Structure> structuresToAlign = filteredSelectedStructList.stream()
                                .filter(s -> rotationMatrices.containsKey(s) && translationMatrices.containsKey(s))
                                .collect(Collectors.toList());

                        if (structuresToAlign.isEmpty()) {
                            LOG_NMA.warn("No structures have complete alignment data");
                            return;
                        }

                        LOG_NMA.info("Applying alignment to " + structuresToAlign.size() + " structures");
                        alignVisualizedMolecules(structuresToAlign, rotationMatrices, translationMatrices);

                        StatusDisplayer.getDefault().setStatusText("Alignment computation for structures finished successfully.");

                        // Notify listeners
                        getSpecificListeners(NMAFluctuationListener.class
                        ).forEach(listener -> {
                            listener.onStructuresAlignmentComputed();
                        });
                    }
                } catch (IOException | IllegalArgumentException e) {
                    LOG_NMA.error("Error applying structural alignment", e);
                    throw e; // Re-throw to ensure Promise is completed exceptionally
                }
            }
        };

        return computeAsyncTask("Apply Mustang Multiple Structure Alignment.", runnable)
                .thenApply(r -> null);
    }

    private void alignVisualizedMolecules(List<Structure> structures, Map<Structure, double[][]> rotationMatrices, Map<Structure, double[][]> translationMatrices) throws IOException {
        for (int i = 1; i < structures.size(); i++) {
            Structure prevStruct = structures.get(i - 1);
            Structure currentStruct = structures.get(i);

            // Get translation matrices for prevStruct and currentStruct
            double[][] transMatPrev = translationMatrices.get(prevStruct);
            double[][] transMatCurr = translationMatrices.get(currentStruct);

            // Ensure that the translation matrices are available
            if (transMatPrev == null || transMatCurr == null) {
                throw new IOException("Translation matrix not found for one of the structures.");
            }

            double[] doubleArrayTrans1 = transMatPrev[0];
            double[] doubleArrayTrans2 = transMatCurr[0];

            Vector3f vecTransA = new Vector3f(toFloatArray(doubleArrayTrans1));
            Vector3f vecTransB = new Vector3f(toFloatArray(doubleArrayTrans2));

            // Get rotation matrix for currentStruct
            double[][] rotationMatrixAB = rotationMatrices.get(currentStruct);

            if (rotationMatrixAB == null) {
                throw new IOException("Rotation matrix not found for structure: " + currentStruct.getName());
            }

            Matrix4f matrix4fAB = toMatrix4f(rotationMatrixAB);

            applyStructuralMustangStructuralAlignmentTest(vecTransB, matrix4fAB, prevStruct, currentStruct);
        }
    }

    private float[] toFloatArray(double[] doubleArray) {
        float[] floatArray = new float[doubleArray.length];
        for (int i = 0; i < doubleArray.length; i++) {
            floatArray[i] = (float) doubleArray[i];
        }
        return floatArray;
    }

    private Matrix4f toMatrix4f(double[][] rotationMatrix) {
        return new Matrix4f(
                (float) rotationMatrix[0][0], (float) rotationMatrix[0][1], (float) rotationMatrix[0][2], 0.0f,
                (float) rotationMatrix[1][0], (float) rotationMatrix[1][1], (float) rotationMatrix[1][2], 0.0f,
                (float) rotationMatrix[2][0], (float) rotationMatrix[2][1], (float) rotationMatrix[2][2], 0.0f,
                0.0f, 0.0f, 0.0f, 1.0f
        );
    }

    public Promise<List<List<String>>> applyMustangMultipleStructureAlignment(List<Structure> structList) throws IOException {

        // Prepare the wrapping of mustang
        ListenableRunnable runnable = new ListenableRunnable(1) {
            @Override
            public void run() throws Exception {
                compAlign(structList);
            }
        };
        return computeAsyncTask(
                "Apply Mustang Multiple Structure Alignment.", runnable)
                .thenApply(r -> null);

    }

    public Map<Structure, List<String>> compAlign(List<Structure> inputStructList) throws IOException, InterruptedException {

        String[] absPathStructArray = inputStructList.stream()
                .map(inputStruct -> {
                    String absolutePath = "";
                    int sizeSources = inputStruct.getSources().size();
                    if (sizeSources == 1) {
                        absolutePath = inputStruct.getSources().get(0).getAbsolutePath();
                    } else if (sizeSources > 1) {
                        String absPathTemp = inputStruct.getSources()
                                .get(getActiveInitialStructureSnapshotIdByStruct(inputStruct)).getAbsolutePath();

                        // Check if path ends with "0.0" or similar pattern
                        if (absPathTemp.matches(".*\\d+\\.\\d+$")) {
                            // Remove the trailing decimal number
                            absolutePath = absPathTemp.replaceAll("\\d+\\.\\d+$", "");
                        } else {
                            absolutePath = absPathTemp;
                        }
                    }
                    return absolutePath;
                })
                .collect(Collectors.toList()).toArray(new String[0]);

        mustangWrapper = new MustangWrapper(
                absPathStructArray, inputStructList,
                new File("testMustang")
        );

        setMustangWrapperMapByStructList(inputStructList, mustangWrapper);

        try {
            returnAlignment = mustangWrapper.runAlignmentReloaded();
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }

        // parse mustang output files
        MustangParser mustangParser = new MustangParser(inputStructList);
        mustangParser.parse(mustangWrapper.getOutputFile().getAbsolutePath() + ".rms_rot");

        Map<Structure, double[][]> rotationMatrices = mustangParser.getRotations();
        Map<Structure, double[][]> translationMatrices = mustangParser.getTranslations();

        // align visualized molecules
        int structCpt = 0;
        Structure prevStruct = null;
        for (Structure struct : inputStructList) {
            if (struct.equals(inputStructList.get(0))) {
                structCpt++;
                prevStruct = struct;
                continue;
            }
            double[] doubleArrayTrans1 = translationMatrices.get(struct)[0];
            double[] doubleArrayTrans2 = null;
            Vector3f vecTransB = null;
            if (structCpt < translationMatrices.size()) {
                doubleArrayTrans2 = translationMatrices.get(struct)[0];
                float[] floatArrayTrans2 = new float[doubleArrayTrans2.length];
                for (int i = 0; i < doubleArrayTrans2.length; i++) {
                    floatArrayTrans2[i] = (float) doubleArrayTrans2[i];
                }
                vecTransB = new Vector3f(floatArrayTrans2);
            }
            float[] floatArrayTrans1 = new float[doubleArrayTrans1.length];
            for (int i = 0; i < doubleArrayTrans1.length; i++) {
                floatArrayTrans1[i] = (float) doubleArrayTrans1[i];
            }

            Vector3f vecTransA = new Vector3f(floatArrayTrans1);
            Matrix4f matrix4fAB = null;
            if (structCpt < rotationMatrices.size()) {
                double[][] rotationMatrixAB = rotationMatrices.get(struct);
                matrix4fAB = new Matrix4f(
                        (float) rotationMatrixAB[0][0], (float) rotationMatrixAB[0][1], (float) rotationMatrixAB[0][2], 0.0f,
                        (float) rotationMatrixAB[1][0], (float) rotationMatrixAB[1][1], (float) rotationMatrixAB[1][2], 0.0f,
                        (float) rotationMatrixAB[2][0], (float) rotationMatrixAB[2][1], (float) rotationMatrixAB[2][2], 0.0f,
                        0.0f, 0.0f, 0.0f, 1.0f
                );
            }

            //renderManager.applyAlignment(/*sa.getTranslationA(), sa.getTranslationB(),
            //                sa.getRotationMatrix(), s1, s2*/
            //        vecTransA, vecTransB, matrix4fAB, prevStruct, struct);
            applyStructuralMustangStructuralAlignmentTest(vecTransB, matrix4fAB, prevStruct, struct);

            structCpt++;
            //prevStruct = struct;
        }
        StatusDisplayer.getDefault().setStatusText("Alignment computation for structures finished successfully.");

        CenteringUtils.centerStructures(inputStructList);

        renderManager.activateStructureRenderingType(NMARenderingType.ALIGNMENT_DEBUG);
        renderManager.refresh();
        // Request refresh of the rendering
        RenderingRefresher.requestRefresh();

        getSpecificListeners(NMAFluctuationListener.class
        ).stream().forEach((listener) -> {
            listener.onStructuresAlignmentComputed();
        });

        return returnAlignment;
    }

    public Vector3f calculateCenterOfMass(Structure protein, Map<Residue, Double> residueMasses) {
        Vector3f centerOfMass = new Vector3f();
        float totalMass = 0;

        for (Chain chain : protein.getChains()) {
            for (Residue residue : chain.getAminoAcidResidues()) {
                if (!residue.isSolvent()) {
                    Vector3f residueCenter = getResidueCenter(residue);
                    //Vector3f residueCenter = residue.getAlphaCarbonPosition();
                    double mass = residueMasses.get(residue);

                    Vector3f weightedCenter = new Vector3f(residueCenter);
                    weightedCenter.scale((float) mass);
                    centerOfMass.add(weightedCenter);

                    totalMass += mass;
                }
            }
        }

        if (totalMass > 0) {
            centerOfMass.scale(1.0f / totalMass);
        }

        return centerOfMass;
    }

    public Vector3f getResidueCenter(Residue residue) {
        Vector3f center = new Vector3f();
        float totalMass = 0;

        for (Atom atom : residue.getAtoms()) {
            Vector3f atomCoords = new Vector3f(atom.getPosition());
            float mass = ATOMIC_MASSES.get(atom.getType().getIdentifier());

            Vector3f weightedAtomCoords = new Vector3f(atomCoords);
            weightedAtomCoords.scale(mass);
            center.add(weightedAtomCoords);

            totalMass += mass;
        }

        if (totalMass > 0) {
            center.scale(1.0f / totalMass);
        }

        return center;
    }

    public Vector3f calculateCenterOfGeometry(Structure protein) {
        Vector3f centerOfMass = new Vector3f();
        int atomCount = 0;

        for (Atom atom : protein.getAtoms()) {
            Vector3f atomCoords = new Vector3f(atom.getPosition());
            centerOfMass.add(atomCoords);
            atomCount++;
        }

        if (atomCount > 0) {
            centerOfMass.scale(1.0f / atomCount);
        }

        return centerOfMass;
    }

    public void applyStructuralMustangStructuralAlignmentTest(Vector3f translationB, Matrix4f rotationB, Structure s1, Structure s2) throws IOException {
        if (translationB == null || rotationB == null) {
            return;
        }
        // TODO: Take into account the initial getTranslation and getRotation for the renderables??

        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class
        );
        RenderableStructure rs1 = rm.getRenderableStructure(s1);
        RenderableStructure rs2 = rm.getRenderableStructure(s2);

        // Neutralize centeringTranslation and sceneCenter
        rs1.setCenteringTranslation(new Vector3f(0, 0, 0));
        rs1.setSceneCenter(new Vector3f(0, 0, 0));
        rs2.setCenteringTranslation(new Vector3f(0, 0, 0));
        rs2.setSceneCenter(new Vector3f(0, 0, 0));

        Matrix4f translation = new Matrix4f();
        translation.setIdentity();
        translation.setTranslation(translationB);

        /*        Map<Residue, Double> myMassValuesMapS1 = getMassesDataByStruct(s1);
        Map<Residue, Double> massValuesMapS1 = null;
        if (myMassValuesMapS1 != null) {
        massValuesMapS1 = myMassValuesMapS1;
        } else {
        massValuesMapS1 = getMassesDataByStruct(s1);
        }
        Map<Residue, Double> myMassValuesMapS2 = getMassesDataByStruct(s2);
        Map<Residue, Double> massValuesMapS2 = null;
        if (myMassValuesMapS2 != null) {
        massValuesMapS2 = myMassValuesMapS2;
        } else {
        massValuesMapS2 = getMassesDataByStruct(s2);
        }
        Vector3f com1 = calculateCenterOfMass(s1, massValuesMapS1);
        Vector3f com2 = calculateCenterOfMass(s2, massValuesMapS2);*/
        Vector3f com1 = calculateCenterOfGeometry(s1);
        Vector3f com2 = calculateCenterOfGeometry(s2);

        // Store debug data
        setReferenceStructure(s1);
        Matrix4f referenceRotation = new Matrix4f();
        referenceRotation.setIdentity();
        // Reference structure barely moves
        setAlignmentDebugData(s1, com1, new Vector3f(0, 0, 0), referenceRotation);

        // Structure to align - store its full transformation
        Vector3f totalTranslation = new Vector3f(translationB);
        totalTranslation.add(com1);  // Include movement to reference structure
        setAlignmentDebugData(s2, com2, totalTranslation, rotationB);

        Matrix3f rotScale = new Matrix3f();
        rotationB.getRotationScale(rotScale);
        if (rotScale.determinant() < 0) {
            // fix improper rotation calculated by alignment
            rotScale.setScale(-1f);
        }
        Matrix4f rotation = new Matrix4f(rotationB);
        rotation.setRotationScale(rotScale);
        rotation.mul(rotation, rs1.getRotation());

        // Create translation matrices to move structures to the origin
        Matrix4f moveToOrigin1 = new Matrix4f();
        moveToOrigin1.setIdentity();
        Vector3f negatedCom1 = new Vector3f(com1);
        negatedCom1.negate();
        moveToOrigin1.setTranslation(negatedCom1);

        Matrix4f moveToOrigin2 = new Matrix4f();
        moveToOrigin2.setIdentity();
        Vector3f negatedCom2 = new Vector3f(com2);
        negatedCom2.negate();
        moveToOrigin2.setTranslation(negatedCom2);

        // Create translation matrices to move structures back to their original positions
        Matrix4f moveBack1 = new Matrix4f();
        moveBack1.setIdentity();
        moveBack1.setTranslation(com1);

        Matrix4f moveBack2 = new Matrix4f();
        moveBack2.setIdentity();
        moveBack2.setTranslation(com2);

        // Apply the rotation and translation obtained from MUSTANG to structure 2
        Matrix4f transformationMatrix2 = new Matrix4f(rotation);
        transformationMatrix2.setTranslation(translationB);

        // Translate structure 1 to the origin, and then back to its original position
        Matrix4f finalTransformationMatrix1 = new Matrix4f();
        finalTransformationMatrix1.mul(moveBack1, moveToOrigin1);

        // Translate structure 2 to the origin, apply the transformation, and then translate it back to its original position
        Matrix4f finalTransformationMatrix2 = new Matrix4f();
        finalTransformationMatrix2.mul(moveBack2, transformationMatrix2);
        finalTransformationMatrix2.mul(finalTransformationMatrix2, moveToOrigin2);

        finalTransformationMatrix1.transpose();
        finalTransformationMatrix2.transpose();

        Vector3f translation1 = new Vector3f();
        Matrix4f rotation1 = new Matrix4f(finalTransformationMatrix1);
        rotation1.get(translation1);
        rotation1.setTranslation(new Vector3f(0, 0, 0));

        Vector3f translation2 = new Vector3f();
        Matrix4f rotation2 = new Matrix4f(finalTransformationMatrix2);
        rotation2.get(translation2);
        rotation2.setTranslation(new Vector3f(0, 0, 0));

        // Set the rotations and translations separately
        rs1.setRotation(rotation1);
        rs1.setTranslation(translation1);
        rs2.setRotation(rotation2);
        rs2.setTranslation(translation2);

        RenderingRefresher.requestRefresh();
    }

    // Getters and setters for debug information
    public void setAlignmentDebugData(Structure structure, Vector3f com,
            Vector3f translation, Matrix4f rotation) {
        structureCOMs.put(structure, com);
        structureTranslations.put(structure, translation);
        structureRotations.put(structure, rotation);
    }

    // Debug fields for alignment visualization
    private Map<Structure, Vector3f> structureCOMs = new ConcurrentHashMap<>();
    private Map<Structure, Vector3f> structureTranslations = new ConcurrentHashMap<>();
    private Map<Structure, Matrix4f> structureRotations = new ConcurrentHashMap<>();
    private Structure referenceStructure;

    public void setReferenceStructure(Structure reference) {
        this.referenceStructure = reference;
    }

    public Vector3f getStructureCOM(Structure structure) {
        return structureCOMs.get(structure);
    }

    public Vector3f getStructureTranslation(Structure structure) {
        return structureTranslations.get(structure);
    }

    public Matrix4f getStructureRotation(Structure structure) {
        return structureRotations.get(structure);
    }

    public Structure getReferenceStructure() {
        return referenceStructure;
    }

    public void clearAlignmentDebugData() {
        structureCOMs.clear();
        structureTranslations.clear();
        structureRotations.clear();
        referenceStructure = null;
    }

    public void applyStructuralMustangStructuralAlignment(Vector3f translationB, Matrix4f rotationB, Structure s1, Structure s2) {
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class
        );
        RenderableStructure rs1 = rm.getRenderableStructure(s1);
        RenderableStructure rs2 = rm.getRenderableStructure(s2);

        // Step 1: Calculate the center of mass for both structures A and B
        Vector3f centerOfMassA = calculateCenterOfGeometry(s1);
        Vector3f centerOfMassB = calculateCenterOfGeometry(s2);

        // Step 2: Create a new translation vector for protein B
        Vector3f translationToOriginB = new Vector3f(centerOfMassB);
        translationToOriginB.negate();

        // Step 3: Apply the rotation matrix and the translation vector for protein B
        for (Atom atom : s2.getAtoms()) {
            Vector3f atomCoords = new Vector3f(atom.getPosition());

            // Translate the atom to the origin
            atomCoords.add(translationToOriginB);

            // Apply the rotation matrix
            rotationB.transform(atomCoords);

            // Apply the translation vector from Mustang
            atomCoords.add(translationB);

            // Update the atom coordinates in protein B
            atom.setPosition(atomCoords);
        }

        // Step 4: Calculate the new center of mass for protein B
        Vector3f newCenterOfMassB = calculateCenterOfGeometry(s2);

        // Step 5: Translate the new center of mass of protein B to match the center of mass of protein A
        Vector3f translationToMatchA = new Vector3f(centerOfMassA);
        translationToMatchA.sub(newCenterOfMassB);

        for (Atom atom : s2.getAtoms()) {
            Vector3f atomCoords = new Vector3f(atom.getPosition());

            // Translate the atom to match the center of mass of protein A
            atomCoords.add(translationToMatchA);

            // Update the atom coordinates in protein B
            atom.setPosition(atomCoords);
        }

        RenderingRefresher.requestRefresh();
    }

    public Map<Structure, List<String>> getReturnAlignment() {
        return returnAlignment;
    }

    public HashMap<Structure, List<Integer>> getListMissingMap() {
        return listMissingMap;
    }

    public HashMap<Structure, Boolean> getIsStructAlternateMap() {
        return isStructAlternateMap;
    }

    /**
     * Generates a new unique tunnel result ID.
     *
     * @return new tunnel result ID
     */
    public int generateNMACorrelationResultId() {
        return nmaCorrelationResultIdCounter++;
    }

    public int generateSingleNMAChartResultId() {
        return singleNMAChartResultIdCounter++;
    }

    public int generateCombineNMAChartResultId() {
        return combineNMAChartResultIdCounter++;
    }

    public int generateNMAFluctuationResultId() {
        return nmaFluctuationResultIdCounter++;
    }

    public int generateNMAResultId() {
        return nmaResultIdCounter++;
    }

    public int generateNMAsId() {
        return NMAsIdCounter++;
    }

    public int generateNMAId() {
        return NMAIdCounter++;
    }

    public int generateNMACombinationId() {
        return NMACombinationIdCounter++;
    }

//    /**
//     * Returns all channel sets (= set of tunnels obtained by single
//     * computation) belonging to the structure.
//     *
//     * @param structure
//     *
//     * @return
//     */
//    public List<NMAResult> getNMAResults(Structure structure) {
//        return nmaResults.get(structure);
//    }
//    /**
//     * Adds given nma event listener to collection of listeners.
//     *
//     * @param el given nma event listener to be added
//     */
//    public void addNMAEventListener(NMAListener el){
//        nmaEventListeners.add(el);
//    }
//    /**
//     * Removes given nma event listener to collection of listeners.
//     *
//     * @param el given nma event listener to be removed
//     */
//    public void removeNMAEventListener(NMAListener el){
//        nmaEventListeners.remove(el);
//    }
    /**
     * Gets all active NMAs.
     *
     * @return active NMAs
     */
    public NMA getActiveModeByStruct(Structure struct) {
        if (activeModeStructMap != null && activeModeStructMap.get(struct) != null) {
            return activeModeStructMap.get(struct);
        }
        return null;
    }

    public void toggleModeIfNotSelDeselectedWithoutSelEvent(NMA activeMode, Boolean willBeSelected) {
        if (activeMode != null) {
            if (willBeSelected) {
                if (!activeMode.isSelected()) {
                    activeMode.setSelected(true, true);
                }
            } else {
                if (activeMode.isSelected()) {
                    activeMode.setSelected(false, true);
                }
            }
        }
    }

    public void removeModeInActiveModeStructMap(Structure struct,
            Boolean checkModeObjectsSelectedForCombination) {
        if (activeModeStructMap.containsKey(struct)) {
            NMA currentNMA = activeModeStructMap.get(struct);
            toggleModeIfNotSelDeselectedWithoutSelEvent(currentNMA, false);
        }
        activeModeStructMap.remove(struct);

        // TOOD check later if this was necessary here (separation of concerns)
        // removeStructInNmaListSelIndexMapByStruct(struct);
        if (checkModeObjectsSelectedForCombination) {
            checkModeObjectSelectedForCombinationByStruct(struct, null);
        }

        // Color change for FLuctuations
        try {
            colorChangedFluctuations(struct);
        } catch (NullPointerException ex) {
            RenderingRefresher.requestRefresh();
            LOG_NMA.error(ex.getMessage());
        }
    }

    public void colorChangedFluctuations(Structure struct) {
        if (isColorStrategyFluctWanted
                && struct != null
                && hasFluctuations(struct)) {
            ColoringStrategy nmaColoringStrategy = structureColorController
                    .getColoringStrategy(structureColorController.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");
            try {
                structureColorController.applyColoringStrategy(nmaColoringStrategy);
            } catch (NullPointerException ex) {
                LOG_NMA.error(ex.getMessage());
            }

            colorChangeForStructuresAndRefresh();
        }
    }

    /**
     * Determines whether given NMA is active.
     *
     * @param NMA
     *
     * @return true if structure is active, false otherwise
     */
    public boolean isActiveByStruct(Structure struct, NMA nma) {
        if (getActiveModeByStruct(struct) != null) {
            return getActiveModeByStruct(struct).equals(nma);
        } else {
            return false;
        }
    }

    /**
     * Sets given NMA as the only active NMA.
     *
     * @param NMA
     */
    public void setActiveModeByStruct(Structure struct, NMA nma, boolean isActiveNmaChangedFired) {
        if (struct == null) {
            return;
        }

        // 1. Update the active mode map
        activeModeStructMap.put(struct, nma);
        // 2. Handle potential unselected status
        toggleModeIfNotSelDeselectedWithoutSelEvent(nma, true);

        // 3. Handle the still active mode combination before removing it
        NMACombination activeCombination = getActiveCombinationByStruct(struct);
        if (activeCombination != null) {
            // Deselect other NMAs in the active combination without triggering events
            activeCombination.getNmaSet().stream()
                    .filter(nm -> !nm.equals(nma))
                    .forEach(nm -> toggleModeIfNotSelDeselectedWithoutSelEvent(nm, false));
        }

        // 4. Clear the mode combination nma list without any change event
        removeActiveCombination(struct, false);

        // 5. Fire events
        if (isActiveNmaChangedFired) {
            fireActiveNMAsChangedEvent(nma);

            // 6. Update colors
            colorChangeForStructuresAndRefresh();
        }
    }

    public void colorChangeForStructuresAndRefresh() {
        // Color change for Fluctuations
        try {
            structureColorController.fireColoringChanged();
        } catch (NullPointerException ex) {
            LOG_NMA.error(ex.getMessage());
        } finally {
            RenderingRefresher.requestRefresh();
        }
    }

    public int getActiveInitialStructureSnapshotIdByStruct(Structure struct) {
        Assert.nonNullArgument(activeInitialStructureSnapshotIdMapByStruct, "activeInitialSnapshotId");
        if (activeInitialStructureSnapshotIdMapByStruct.get(struct) != null) {
            return activeInitialStructureSnapshotIdMapByStruct.get(struct);
        } else {
            return 0;
        }
    }

    public int getActiveInitialTunnelSnapshotIdByTunnel(Tunnel tunnel) {
        Assert.nonNullArgument(activeInitialTunnelSnapshotIdMapByTunnel, "activeInitialSnapshotId");
        if (activeInitialTunnelSnapshotIdMapByTunnel.get(tunnel) != null) {
            return activeInitialTunnelSnapshotIdMapByTunnel.get(tunnel);
        } else {
            return 0;
        }
    }

    public HashMap<Tunnel, Integer> getActiveInitialTunnelSnapshotIdMapByTunnel() {
        return activeInitialTunnelSnapshotIdMapByTunnel;
    }

    public boolean isActiveByStruct(Structure struct, int snapId) {
        return getActiveInitialStructureSnapshotIdByStruct(struct) == snapId;
    }

    public void setActiveInitialStructureSnapshotIdFromModeTraj(Structure struct) {
        ModeTrajectory modeTraj = getLatestActiveModeTrajectoryByStruct(struct);
        if (modeTraj != null) {
            //if (getActiveTunnelByStruct(struct) != null || (isTrajToAllTunnels() && !tunnelController.getActiveTunnelResults().isEmpty())) {
            if ((modeTraj.getStructure().getSnapshotCount() == modeTraj.getTrajRange() + 1)) {
                activeInitialStructureSnapshotIdMapByStruct.put(struct, (int) Math.ceil((double) modeTraj.getTrajRange() / 4));
            } else {
                // This should correspond to the MD OR Imported case
                activeInitialStructureSnapshotIdMapByStruct.put(struct, 0);
            }
            //}
        }
    }

    public void setActiveInitialTunnelSnapshotId(Tunnel tunnel) {
        if (tunnel != null) {
            ModeTrajectory modeTraj = getLatestActiveModeTrajectoryByStruct(tunnel.getStructure());
            if (modeTraj != null) {
                Structure structure = modeTraj.getStructure();
                if (getActiveTunnelByStruct(structure) != null && getActiveTunnelByStruct(structure) == tunnel) {
                    if (modeTraj.getStructure().getSnapshotCount() == modeTraj.getTrajRange() + 1
                            // What if the tunnel has been found in only few snapshots?
                            && modeTraj.getStructure().getSnapshotCount() == getActiveTunnelByStruct(structure).getTunnelSnapshotCount()) {
                        activeInitialTunnelSnapshotIdMapByTunnel.put(tunnel, (int) Math.ceil((double) modeTraj.getTrajRange() / 4));
                    } else if (getActiveTunnelByStruct(structure).getTunnelSnapshotCount() == 1) {
                        activeInitialTunnelSnapshotIdMapByTunnel.put(tunnel, getActiveTunnelByStruct(structure).getTunnelSnapshots().get(0).getSnapshotId());
                    } else if (getActiveTunnelByStruct(structure).getTunnelSnapshotCount() >= 1
                            && (getActiveTunnelByStruct(structure).getTunnelSnapshotCount() < modeTraj.getStructure().getSnapshotCount()
                            || getActiveTunnelByStruct(structure).getTunnelSnapshotCount() > modeTraj.getStructure().getSnapshotCount())) {
                        tunnel.getTunnelSnapshots().forEach(ts -> {
                            if (ts.getName() != null) {
                                String[] stts = ts.getName().split(".pdb");
                                if (stts.length > 1) {
                                    if (stts[1].equals("0.0")) {
                                        if (getActiveTunnelByStruct(structure).getTunnelSnapshotCount() < modeTraj.getStructure().getSnapshotCount()) {
                                            activeInitialTunnelSnapshotIdMapByTunnel.put(tunnel, ts.getSnapshotId() - 1);
                                        } else if (getActiveTunnelByStruct(structure).getTunnelSnapshotCount() > modeTraj.getStructure().getSnapshotCount()) {
                                            activeInitialTunnelSnapshotIdMapByTunnel.put(tunnel, ts.getSnapshotId());
                                        }
                                    }
                                } else if (stts[0] == null ? getSelectedStructure().getName() == null : stts[0].equals(getSelectedStructure().getName())) {
                                    activeInitialTunnelSnapshotIdMapByTunnel.put(tunnel, ts.getSnapshotId());
                                }
                            }
                            /*else {
                                activeInitialTunnelSnapshotIdMapByTunnel.put(tunnel, ts.getSnapshotId());
                            }*/
                        });
                    } else {
                        activeInitialTunnelSnapshotIdMapByTunnel.put(tunnel, 0);
                    }
                } else {
                    if (modeTraj.getStructure().getSnapshotCount() == modeTraj.getTrajRange() + 1) {
                        activeInitialTunnelSnapshotIdMapByTunnel.put(tunnel, (int) Math.ceil((double) modeTraj.getTrajRange() / 4));
                    }
                }
            }
        }
    }

    /**
     * Sets given NMA as the highlighted NMA.
     *
     * @param NMA
     */
    public void setHighlightedNMA(NMA nma) {
        highlightMode = nma;
    }

    /**
     * Sets given NMA as the highlighted NMA.
     *
     * @param NMA
     */
    public void setHighlightedSphereId(double sphereId) {
        highlightSphereId = sphereId;
    }

    /**
     * Determines whether given NMA is highlighted.
     *
     * @param NMA
     *
     * @return true if structure is active, false otherwise
     */
    public boolean isHighlighted(NMA nma) {
        return highlightMode.equals(nma);
    }

    /**
     * Determines whether given Sphere is highlighted.
     *
     * @param Sphere
     *
     * @return true if structure is active, false otherwise
     */
    public boolean isHighlighted(double sphereId) {
        return highlightSphereId == sphereId;
    }

    public NMA getHighlightedMode() {
        return highlightMode;
    }

    public double getHighlightedSphere() {
        return highlightSphereId;
    }

    public LinkedHashMap<SimpleEntry<Integer, Integer>, AbstractDataItemShape> getShapeLinkedMap() {
        return shapeLinkedMap;
    }

    public void setShapeLinkedMap(LinkedHashMap<SimpleEntry<Integer, Integer>, AbstractDataItemShape> shapeLinkedMap) {
        this.shapeLinkedMap = shapeLinkedMap;
    }

    public void addToShapeLinkedMap(SimpleEntry<Integer, Integer> entry, AbstractDataItemShape shape) {
        this.shapeLinkedMap.put(entry, shape);
    }

    public ArrayList<AbstractDataItemShape> getShapeList() {
        return shapeList;
    }

    public void setShapeList(ArrayList<AbstractDataItemShape> shapeList) {
        this.shapeList = shapeList;
    }

    public void addToShapeList(AbstractDataItemShape shape) {
        this.shapeList.add(shape);
    }

    public void emptyShapeLit() {
        this.shapeList.clear();
    }

    /**
     * Determines whether given NMACombination is active.
     *
     * @param NMACombination
     *
     * @return true if structure is active, false otherwise
     */
    public boolean isCombinationActiveByStruct(Structure struct, NMACombination nmaCombination) {
        return getActiveCombinationByStruct(struct).equals(nmaCombination);
    }

    /**
     * Sets given NMACombination as the only active NMACombination.
     *
     * @param NMACombination
     */
    public void setActiveCombinationByStruct(Structure struct, NMACombination nmaCombination, boolean fireEvent, boolean isFromWorkspace) {
        if (struct == null || nmaCombination == null) {
            return;
        }

        if (nmaCombination.getNmaSet().size() > 1) {
            if (getActiveCombinationByStruct(struct) != null) {
                getActiveCombinationStructMap().replace(struct, nmaCombination);
            } else {
                getActiveCombinationStructMap().put(struct, nmaCombination);
            }
            checkModeObjectSelectedForCombinationByStruct(struct, null);

            removeModeInActiveModeStructMap(struct, true);

            if (fireEvent) {
                fireActiveNMACombinationsChangedEvent(struct, getActiveCombinationByStruct(struct), isFromWorkspace);
            }
        }
    }

    /**
     *
     * @param struct
     */
    public Set<NMA> checkModeObjectSelectedForCombinationByStruct(Structure struct, Set<NMA> nmaSetFromArgs) {
        List<NMA> activeNmaListSel = getActiveNmaListSelMapByStruct(struct);

        if (getActiveCombinationByStruct(struct) == null || activeNmaListSel == null || activeNmaListSel.isEmpty()) {
            return null;
        }

        // Use nmaSetFromArgs if not null, otherwise get from the active combination.
        Set<NMA> nmaSetFromComb = nmaSetFromArgs != null ? nmaSetFromArgs : getActiveCombinationByStruct(struct).getNmaSet();

        // Determine if update is needed based on the size, containment, and selection status.
        boolean updateNeeded = !nmaSetFromComb.isEmpty() && (nmaSetFromComb.size() != activeNmaListSel.size()
                || !nmaSetFromComb.containsAll(activeNmaListSel)
                || nmaSetFromComb.stream().anyMatch(m -> !m.isSelected()));

        if (updateNeeded) {
            // Update selection status for NMAs.
            activeNmaListSel.forEach(nma -> toggleModeIfNotSelDeselectedWithoutSelEvent(nma, nmaSetFromComb.contains(nma)));
        }

        return nmaSetFromComb;
    }

    private Structure findStructureWithShortestResidueSequence() {
        return structureController.getStructures().stream()
                .min(Comparator.comparingInt(Structure::getResidueCount))
                .orElse(null);
    }

    public Structure getStructureWithShortestResidueSeq() {
        if (structureWithShortestResidueSeq == null) {
            structureWithShortestResidueSeq = findStructureWithShortestResidueSequence();
        }
        return structureWithShortestResidueSeq;
    }

    public void setStructuresMinAndMaxResSeq() {
        int minRes = Integer.MAX_VALUE;
        int maxRes = Integer.MIN_VALUE;

        for (Structure struct : structureController.getStructures()) {
            for (Chain chain : struct.getChains()) {
                for (Residue residue : chain.getResidues()) {
                    if (residue.isAminoAcid() && !residue.isSolvent()) {
                        if (residue.getSequenceNumber() < minRes) {
                            minRes = residue.getSequenceNumber();
                        }
                        if (residue.getSequenceNumber() > maxRes) {
                            maxRes = residue.getSequenceNumber();
                        }
                    }
                }
            }
        }

        structuresMinAndMaxResSeq = Pair.of(minRes, maxRes);
    }

    public Pair<Integer, Integer> getStructuresMinAndMaxResSeq() {
        if (structuresMinAndMaxResSeq == null) {
            setStructuresMinAndMaxResSeq();
        }
        return structuresMinAndMaxResSeq;
    }

    public void addModeInActiveCombinationOrCreate(Structure struct, List<NMA> nmaList) {
        List<NMA> nmaListForStruct = nmaList.stream().filter(p -> p.getStructure().equals(struct)).collect(Collectors.toList());
        if (!nmaListForStruct.isEmpty()) {
            NMACombination activeCombination = getActiveCombinationByStruct(struct);
            if (activeCombination != null) {
                if (!activeCombination.getNmaSet().containsAll(nmaListForStruct)) {
                    addAllToActiveCombinationByStruct(struct, nmaListForStruct);

                    checkModeObjectSelectedForCombinationByStruct(struct, null);

                    fireActiveNMACombinationsChangedEvent(struct, activeCombination, false);
                } else if (activeCombination.getNmaSet().isEmpty()) {
                    // The case where the combination is NOT null but empty, coming from addModeButtonActionPerformed only?
                    addAllToActiveCombinationByStruct(struct, nmaListForStruct);

                    checkModeObjectSelectedForCombinationByStruct(struct, null);
                } else {
                    // Signal that the state is stable
                    getAsyncStateHandler().signalStateStable();
                }
            } else {
                LinkedHashSet<NMA> nmaSet = new LinkedHashSet<>();
                nmaSet.addAll(nmaListForStruct);
                replaceOrCreateModeListInActiveCombination(struct, nmaListForStruct, false, true);
            }
        }
        if (getDataset(NMADataType.NMA) != null) {
            getDataset(NMADataType.NMA).repaintJFreeChart();
        }
    }

    /**
     * Replaces the mode list of an active combination for the specified
     * structure.
     * <ul>
     * <li>Filters the provided mode list to those corresponding to the
     * specified structure.</li>
     * <li>If the structure has an active combination:
     * <ul>
     * <li>Updates its mode list with the filtered modes.</li>
     * <li>Checks mode selections for that combination.</li>
     * </ul>
     * </li>
     * <li>If no active combination exists for the structure:
     * <ul>
     * <li>Creates a new combination with the filtered modes and sets it as
     * active with a default color of MAGENTA.</li>
     * </ul>
     * </li>
     * <li>If {@code isNMACombinationChangedFired} is true, fires an event
     * signaling the active mode combination has changed.</li>
     * <li>If a dataset of type {@code NMADataType.NMA} exists, repaints the
     * associated JFreeChart.</li>
     * </ul>
     *
     * @param struct The structure for which the active combination's mode list
     * is to be replaced.
     * @param nmaList The list of modes to replace the current list with.
     * @param isNMACombinationChangedFired Indicates if an event should be fired
     * when the active mode combination changes.
     */
    public void replaceOrCreateModeListInActiveCombination(Structure struct, List<NMA> nmaList, boolean isFromWorkspace, boolean fireEvent) {
        List<NMA> nmaListForStruct = nmaList.stream()
                .filter(p -> p.getStructure().equals(struct))
                .collect(Collectors.toList());
        if (nmaListForStruct.size() < 2) {
            if (nmaListForStruct.size() == 1) {
                // Only one mode, set it as the active mode
                NMA singleNMA = nmaListForStruct.get(0);
                setActiveModeByStruct(struct, singleNMA, fireEvent);
            } else {
                // No modes, remove active combination and mode
                removeActiveCombination(struct, true);
                removeModeInActiveModeStructMap(struct, false);
            }
            return;
        }

        // Create a new NMACombination
        NMACombination newCombination = new NMACombination(
                generateNMACombinationId(),
                struct,
                new LinkedHashSet<>(nmaListForStruct),
                Color.MAGENTA // Or any desired color
        );
        setActiveCombinationByStruct(struct, newCombination, fireEvent, isFromWorkspace);

        if (getDataset(NMADataType.NMA) != null) {
            getDataset(NMADataType.NMA).repaintJFreeChart();
        }
    }

    public void removeModeInActiveCombination(Structure struct, List<NMA> nmaList) {
        NMACombination activeCombination = getActiveCombinationByStruct(struct);
        if (activeCombination == null) {
            return;
        }

        synchronized (activeCombination) {
            if (activeCombination.getNmaSet().containsAll(nmaList)) {
                activeCombination.getNmaSet().removeAll(nmaList);
            }

            fireActiveNMACombinationsChangedEvent(struct, activeCombination, false);

            if (getDataset(NMADataType.NMA) != null) {
                getDataset(NMADataType.NMA).repaintJFreeChart();
            }
        }
    }

    public void removeActiveCombination(Structure struct, boolean isActiveNmaCombinationChangedFired) {
        synchronized (activeCombinationStructMap) {
            NMACombination activeCombination = getActiveCombinationByStruct(struct);
            if (activeCombination != null) {
                // Remove the active combination
                activeCombinationStructMap.remove(struct);

                // Fire event if required
                if (isActiveNmaCombinationChangedFired) {
                    fireActiveNMACombinationsChangedEvent(struct, null, false); // Pass null to indicate no active combination
                }

                // Repaint chart if necessary
                if (getDataset(NMADataType.NMA) != null) {
                    getDataset(NMADataType.NMA).repaintJFreeChart();
                }
            }
        }
    }

    public ModeExploration testModeExploration(Structure structure, boolean isCombined) {
        if (structure == null || getTempComputedForChainListByStruct(structure) == null) {
            LOG_NMA.warn("testModeExploration called with null structure");
            return null;
        }

        Tunnel activeTunnel = getActiveTunnelByStruct(structure);

        ModeExploration.Builder modeExplorationBuilder = new ModeExploration.Builder(structure, activeTunnel)
                .isCombined(isCombined)
                .chains(new ArrayList<>(structure.getChains(new HashSet(getTempComputedForChainListByStruct(structure)))))
                .amplitude((float) getAmplitude2SliderValue())
                .modeRange(getTrajectoryAmplitudeSliderValue());

        int currentInitialTunnelSnapshotId = getActiveInitialTunnelSnapshotIdByTunnel(activeTunnel);
        if (activeTunnel != null) {
            TunnelSnapshot currentInitialTunnelSnapshot = activeTunnel.getTunnelSnapshotById(currentInitialTunnelSnapshotId);
            if (currentInitialTunnelSnapshot != null) {
                modeExplorationBuilder.currentInitialTunnelSnapshot(currentInitialTunnelSnapshot);
            }
        }

        this.modeExplorationTest = modeExplorationBuilder.build();

        NMATopComponent ntc = (NMATopComponent) WindowManager.getDefault().findTopComponent(NMATopComponent.UNIQUE_NAME);
        if (ntc != null) {
            List<String> tempComputedChains = getTempComputedForChainListByStruct(structure);
            if (tempComputedChains == null || tempComputedChains.isEmpty()) {
                LOG_NMA.warn("No computed chains found for structure: " + structure.getName());
            } else {
                List<Chain> structChains = structure.getChains().stream()
                        .filter(c -> tempComputedChains.contains(c.getIdentifier()))
                        .collect(Collectors.toList());

                if (structChains.isEmpty()) {
                    LOG_NMA.warn("No matching chains found for structure: " + structure.getName() + ". Computed chains: " + tempComputedChains);
                } else {
                    // TODO check .chains().build() VS setChains()
                    this.modeExplorationTest.setChains((List<Chain>) structChains);
                }
            }
        } else {
            LOG_NMA.warn("NMATopComponent not found");
        }

        Optional<ModeExploration> existingModeExploration = getLatestModeExploration(structure, isCombined);

        // Update or add the ModeExploration
        if (existingModeExploration.isPresent()) {
            // Update the existing ModeExploration
            ModeExploration updatedModeExploration = updateExistingModeExploration(existingModeExploration.get(), modeExplorationTest);
            putLatestModeExploration(structure, updatedModeExploration, isCombined);
            LOG_NMA.info("Updated existing ModeExploration for structure: " + structure.getName() + ", isCombined: " + isCombined);
            return updatedModeExploration;
        } else if (!modeExplorationTest.getChains().isEmpty()) {
            // Add new ModeExploration
            putLatestModeExploration(structure, modeExplorationTest, isCombined);
            LOG_NMA.info("Added new ModeExploration for structure: " + structure.getName() + ", isCombined: " + isCombined);
            return modeExplorationTest;
        }

        LOG_NMA.warn("Unable to create or update ModeExploration for structure: " + structure.getName() + ", isCombined: " + isCombined);
        return null;
    }

    private ModeExploration updateExistingModeExploration(ModeExploration existing, ModeExploration newExploration) {
        // Update properties of the existing ModeExploration with the new one
        existing.setChains(newExploration.getChains());
        existing.setAmplitude(newExploration.getAmplitude());
        existing.setCurrentInitialTunnelSnapshot(newExploration.getCurrentInitialTunnelSnapshot());
        // Add any other properties that need to be updated
        existing.setIsCombined(newExploration.isIsCombined());
        existing.setModeRange(newExploration.getModeRange());
        return existing;
    }

    private void putLatestModeExploration(Structure structure, ModeExploration modeExploration, boolean isCombined) {
        if (isCombined) {
            combinedModeExplorationByStruct.put(structure, modeExploration);
        } else {
            singleModeExplorationByStruct.put(structure, modeExploration);
        }
    }

    public Map<Structure, NMACombination> getActiveCombinationStructMap() {
        return activeCombinationStructMap;
    }

    public NMACombination getActiveCombinationByStruct(Structure struct) {
        return activeCombinationStructMap.get(struct);
    }

    public Set<NMA> getPreviousActiveNmaListSelContentSetStructMap(Structure structure) {
        return previousActiveNmaListSelContentStructMap.get(structure);
    }

    public void setPreviousActiveNmaListSelContentSetStructMap(Structure structure, Set<NMA> previousActiveNmaListSelContentSet) {
        this.previousActiveNmaListSelContentStructMap.put(structure, previousActiveNmaListSelContentSet);
    }

    public void addAllToActiveCombinationByStruct(Structure struct, List<NMA> nmaListForStruct) {
        getActiveCombinationByStruct(struct).addToNmaSet(nmaListForStruct);
    }

    public TreeSet<NMA> getActiveModes(Structure struct) {
        TreeSet<NMA> result = new TreeSet<>();
        if (getActiveModeByStruct(struct) != null) {
            result.add(getActiveModeByStruct(struct));
        } else if (getActiveCombinationByStruct(struct) != null) {
            for (NMA nma : getActiveCombinationByStruct(struct).getNmaSet()) {
                result.add(nma);
            }
        }
        return result;
    }

    public int getActiveCombinationNMACountByStruct(Structure struct) {
        if (getActiveCombinationByStruct(struct) != null) {
            return getActiveCombinationByStruct(struct).getNmaSet().size();
        } else {
            return 0;
        }
    }

    public void clearActiveCombinationNmaList(Structure struct) {
        if (getActiveCombinationByStruct(struct) != null) {
            if (getActiveCombinationByStruct(struct).getNmaSet() != null) {
                getActiveCombinationByStruct(struct).getNmaSet().clear();
            }
        }
    }

    public void addActiveModeTrajectorySet(Structure struct, ModeTrajectory modeTrajectory) {
        if (activeModeTrajectoryStructSetMap.get(struct) != null) {
            if (!activeModeTrajectoryStructSetMap.get(struct).isEmpty()) {
                LinkedHashSet<ModeTrajectory> tempSet = activeModeTrajectoryStructSetMap.get(struct);
                // BE CAREFUL here duplicates are removed! Equals is only on amplitude, chains, structure!
                tempSet.add(modeTrajectory);
                activeModeTrajectoryStructSetMap.replace(struct, tempSet);
            }
        } else {
            LinkedHashSet<ModeTrajectory> newSet = new LinkedHashSet<>();
            newSet.add(modeTrajectory);
            activeModeTrajectoryStructSetMap.put(struct, newSet);
        }
        //fireActiveModetrajectroriesChangedEvent(struct, activeModeTrajectoryStructSetMap.get(struct));
    }

    /*    public void addActiveModeExplorationSet(Structure struct, ModeExploration modeExploration) {
    Map<Structure, LinkedHashSet<ModeExploration>> currentModeExplorationStructSetMap = getActiveModeExplorationStructSetMap();
    if (currentModeExplorationStructSetMap.get(struct) != null) {
    if (!currentModeExplorationStructSetMap.get(struct).isEmpty()) {
    LinkedHashSet<ModeExploration> tempSet = currentModeExplorationStructSetMap.get(struct);
    tempSet.add(modeExploration);
    currentModeExplorationStructSetMap.replace(struct, tempSet);
    }
    } else {
    LinkedHashSet<ModeExploration> newSet = new LinkedHashSet<>();
    newSet.add(modeExploration);
    currentModeExplorationStructSetMap.put(struct, newSet);
    }
    }*/
    public boolean isActiveByStruct(Structure struct, ModeTrajectory modeTrajectory) {
        return getTopCompModeTrajectory(struct).equals(modeTrajectory);
    }

    public void setModeTrajectorySetInActiveStructSetMap(Structure struct, HashSet<ModeTrajectory> modeTrajSet) {
        if (activeModeTrajectoryStructSetMap.get(struct) != null) {
            if (!activeModeTrajectoryStructSetMap.get(struct).containsAll(modeTrajSet)) {
                activeModeTrajectoryStructSetMap.get(struct).addAll(modeTrajSet);
            }
            //fireActiveModetrajectroriesChangedEvent(struct, getFirstActiveModeTrajectoryByStruct(struct));
        } else {
            activeModeTrajectoryStructSetMap.put(struct, new LinkedHashSet<>(modeTrajSet));
        }
        if (getDataset(NMADataType.NMA) != null) {
            getDataset(NMADataType.NMA).repaintJFreeChart();
        }
        if (getDataset(NMADataType.COMBINE) != null) {
            getDataset(NMADataType.COMBINE).repaintJFreeChart();
        }
    }

    /**
     *
     * @param struct
     * @param modeTrajList
     */
    public void removeModeInActiveModeTrajectory(Structure struct, List<ModeTrajectory> modeTrajList) {
        if (activeModeTrajectoryStructSetMap.get(struct) != null) {
            if (activeModeTrajectoryStructSetMap.get(struct).containsAll(modeTrajList)) {
                activeModeTrajectoryStructSetMap.get(struct).removeAll(modeTrajList);
            }
            //fireActiveModetrajectroriesChangedEvent(struct, getFirstActiveModeTrajectoryByStruct(struct));
            if (getDataset(NMADataType.NMA) != null) {
                getDataset(NMADataType.NMA).repaintJFreeChart();
            }
            if (getDataset(NMADataType.COMBINE) != null) {
                getDataset(NMADataType.COMBINE).repaintJFreeChart();
            }
        }
    }

    public Map<Structure, LinkedHashSet<ModeTrajectory>> getActiveModeTrajectoryStructSetMap() {
        return activeModeTrajectoryStructSetMap;
    }

    public ModeExploration getOrCreateModeExploration(Structure structure, Tunnel tunnel, boolean isCombined) {
        Map<Structure, ModeExploration> explorationMap = isCombined ? combinedModeExplorationByStruct : singleModeExplorationByStruct;
        return explorationMap.computeIfAbsent(structure, k -> {

            ModeExploration.Builder modeExplorationBuilder = new ModeExploration.Builder(structure, tunnel)
                    .isCombined(isCombined)
                    .chains(new ArrayList<>(structure.getChains(new HashSet(getTempComputedForChainListByStruct(structure)))))
                    .amplitude((float) getAmplitude2SliderValue())
                    .modeRange(getTrajectoryAmplitudeSliderValue());

            int currentInitialTunnelSnapshotId = getActiveInitialTunnelSnapshotIdByTunnel(tunnel);
            TunnelSnapshot currentInitialTunnelSnapshot = tunnel.getTunnelSnapshotById(currentInitialTunnelSnapshotId);
            if (currentInitialTunnelSnapshot != null) {
                modeExplorationBuilder.currentInitialTunnelSnapshot(currentInitialTunnelSnapshot);
            }

            return modeExplorationBuilder.build();
        });
    }

    public Optional<ModeExploration> getLatestModeExploration(Structure structure, boolean isCombined) {
        Map<Structure, ModeExploration> explorationMap = isCombined ? combinedModeExplorationByStruct : singleModeExplorationByStruct;
        return Optional.ofNullable(explorationMap.get(structure));
    }

    public ModeExploration getOrCreateModeExploration(Structure struct, boolean isCombine) {
        NMATopComponent ntc = (NMATopComponent) WindowManager.getDefault().findTopComponent(NMATopComponent.UNIQUE_NAME);

        if (ntc != null) {
            ntc.setGUIEnabled(true, false, false);
        }

        Optional<ModeExploration> existingModeExploration = getLatestModeExploration(struct, isCombine);

        if (existingModeExploration.isPresent()) {
            // Update existing ModeExploration with current GUI settings
            ModeExploration updatedModeExpl = updateModeExplorationFromGUI(existingModeExploration.get(), isCombine);
            putLatestModeExploration(struct, updatedModeExpl, isCombine);
            return updatedModeExpl;
        } else {
            // Create new ModeExploration
            return testModeExploration(struct, isCombine);
        }
    }

    private ModeExploration updateModeExplorationFromGUI(ModeExploration modeExpl, boolean isCombine) {
        // Update ModeExploration properties based on current GUI settings
        Structure structure = modeExpl.getStructure();
        modeExpl.setAmplitude((float) getAmplitude2SliderValue());
        modeExpl.setChains(new ArrayList<>(structure.getChains(new HashSet(getTempComputedForChainListByStruct(structure)))));
        // Update other properties as needed
        return modeExpl;
    }

    /*public Optional<ModeExploration> getOptionalTopCompModeExploration(Structure structure, boolean isCombine) {
    Objects.requireNonNull(structure, "Structure cannot be null");
    LOG_NMA.debug(String.format("Getting TopComponent ModeExploration for structure: %s, isCombine: %s", structure.getName(), isCombine));
    
    ModeExploration currentExploration = testModeExploration(structure, isCombine);
    
    Map<Structure, LinkedHashSet<ModeExploration>> activeModeExplorationMap = getActiveModeExplorationStructSetMap();
    LinkedHashSet<ModeExploration> structureExplorations = activeModeExplorationMap.getOrDefault(structure, new LinkedHashSet<>());
    
    LOG_NMA.debug(String.format("Current exploration from getOptionalTopCompModeExploration, testModeExploration: %s", currentExploration));
    LOG_NMA.debug(String.format("Number of existing explorations from getOptionalTopCompModeExploration for structure: %d", structureExplorations.size()));
    
    structureExplorations.forEach(me
    -> LOG_NMA.debug(String.format("Existing ModeExploration: id=%d, isCombined=%s, amplitude=%f",
    me.getInternalId(), me.isIsCombined(), me.getAmplitude()))
    );
    
    Optional<ModeExploration> result;
    if (currentExploration != null) {
    result = Optional.of(currentExploration);
    if (!structureExplorations.contains(currentExploration)) {
    structureExplorations.add(currentExploration);
    activeModeExplorationMap.put(structure, structureExplorations);
    LOG_NMA.info(String.format("Added new ModeExploration to active set for structure: %s, isCombined: %s", structure.getName(), isCombine));
    }
    } else {
    result = structureExplorations.stream()
    .filter(me -> me.isIsCombined() == isCombine)
    .max(Comparator.comparingInt(ModeExploration::getInternalId));
    }
    
    result.ifPresent(me -> LOG_NMA.debug(String.format("Returning ModeExploration: id=%d, isCombined=%s, amplitude=%f, structure=%s",
    me.getInternalId(), me.isIsCombined(), me.getAmplitude(), structure.getName())));
    
    if (!result.isPresent()) {
    LOG_NMA.warn(String.format("No matching ModeExploration found for structure: %s, isCombine: %s", structure.getName(), isCombine));
    }
    
    return result;
    }*/
    public ModeTrajectory getTopCompModeTrajectory(Structure struct) {
        NMATopComponent ntc = (NMATopComponent) WindowManager.getDefault().findTopComponent(NMATopComponent.UNIQUE_NAME);
        ModeTrajectory modeTraj;
        if (ntc != null) {
            ntc.setGUIEnabled(true, false, true);
            modeTraj = ntc.testModeTrajectory();
        } else {
            modeTraj = getLatestActiveModeTrajectoryByStruct(struct);
        }
        return modeTraj;
    }

    public ModeTrajectory getFirstActiveModeTrajectoryByStruct(Structure struct) {
        if (activeModeTrajectoryStructSetMap.get(struct) != null) {
            return activeModeTrajectoryStructSetMap.get(struct).iterator().next();
        }
        return null;
    }

    public ModeTrajectory getLatestActiveModeTrajectoryByStruct(Structure struct) {
        if (activeModeTrajectoryStructSetMap.get(struct) != null) {
            ModeTrajectory last = null;
            for (ModeTrajectory e : activeModeTrajectoryStructSetMap.get(struct)) {
                last = e;
            }
            return last;
        }
        return null;
    }

    public ModeTrajectory getLatestActiveModeTrajectoryWithSnapshotsByStruct(Structure struct) {
        // Check if the map contains the struct key and its value is not null.
        if (activeModeTrajectoryStructSetMap.containsKey(struct)) {
            ModeTrajectory lastValid = null;
            for (ModeTrajectory e : activeModeTrajectoryStructSetMap.get(struct)) {
                // Check if currSnapMapBySnapId is not null and not empty.
                if (e.getCurrSnapMapBySnapId() != null && !e.getCurrSnapMapBySnapId().isEmpty()) {
                    lastValid = e;
                }
            }
            return lastValid;
        }
        return null;
    }

    private void forceChartUpdate(Structure structure) {
        SwingUtilities.invokeLater(() -> {
            NMADataset nmaDataset = getDataset(NMADataType.NMA);
            NMACombinationDataset combineDataset = getDataset(NMADataType.COMBINE);

            if (nmaDataset != null) {
                nmaDataset.repaintJFreeChart();
                LOG_NMA.info(String.format("Forced repaint of NMA chart for structure: %s", structure.getName()));
            }

            if (combineDataset != null) {
                combineDataset.repaintJFreeChart();
                LOG_NMA.info(String.format("Forced repaint of COMBINE chart for structure: %s", structure.getName()));
            }
        });
    }

    public void removeFirstActiveModeTrajectoryByStruct(Structure struct) {
        if (getFirstActiveModeTrajectoryByStruct(struct) != null) {
            activeModeTrajectoryStructSetMap.remove(struct, getFirstActiveModeTrajectoryByStruct(struct));
        }
    }

    public int getActiveModeTrajectoryNMACountByStruct(Structure struct) {
        if (activeModeTrajectoryStructSetMap.get(struct) != null) {
            return activeModeTrajectoryStructSetMap.get(struct).size();
        } else {
            return 0;
        }
    }

    public void clearActiveModeTrajectorySet(Structure struct) {
        if (activeModeTrajectoryStructSetMap.get(struct) != null) {
            if (!activeModeTrajectoryStructSetMap.get(struct).isEmpty()) {
                activeModeTrajectoryStructSetMap.get(struct).clear();
            }
        }
    }

    @Deprecated
    public void removeModeInActiveNMAResult(Structure struct, List<NMAResult> nmaResultList) {
        // First, attempt to cancel any running task for the given structure.
        for (Promise<?> promiseTask : new ArrayList<>(tasks)) {
            if (promiseTask != null) {
                promiseTask.cancel(true);
                tasks.remove(promiseTask);
            }
        }

        synchronized (activeNMAResultStructPromiseSetMap) {
            Promise<LinkedHashSet<NMAResult>> futureResultSet = activeNMAResultStructPromiseSetMap.get(struct);
            if (futureResultSet != null) {
                // Define the computation to be performed asynchronously
                Callable<LinkedHashSet<NMAResult>> computation = () -> {
                    try {
                        LinkedHashSet<NMAResult> resultSet = futureResultSet.get();
                        resultSet.removeAll(nmaResultList);
                        return resultSet;
                    } catch (InterruptedException | ExecutionException e) {
                        throw new CompletionException(e);
                    }
                };

                // Use the computeAsyncTask method from AbstractController
                Promise<LinkedHashSet<NMAResult>> task = computeAsyncTask("Removing mode in active NMA result", computation);

                task.thenAccept(resultSet -> {
                    if (resultSet.isEmpty()) {
                        activeNMAResultStructPromiseSetMap.remove(struct);
                    } else {
                        // Re-insert the updated result set into the map

                        activeNMAResultStructPromiseSetMap.put(struct, task);

                    }

                    //fireActiveNMAResultsChangedEvent(struct, getFirstActiveNMAResultByStruct(struct));
                    if (getDataset(NMADataType.NMA) != null) {
                        getDataset(NMADataType.NMA).repaintJFreeChart();
                    }
                }).exceptionally(ex -> {
                    Throwable cause = ex.getCause();
                    // Handle the exception based on its cause
                    LOG_NMA.error("Error during operation", cause);
                    Dialogs.showMessageDialog("<html><body>An error occurred during the operation. Please, try again.</body></html>",
                            "NMA Computation",
                            NotifyDescriptor.ERROR_MESSAGE);
                    return null;
                });
            }
        }
    }

    public Optional<NMAResult> getLatestCompletedNMAResultByStructure(Structure struct) {
        if (struct != null) {
            // check cached result from previous computations first
            NMAResult result = latestCompletedNMAResultMap.get(struct);
            if (result != null) {
                return Optional.of(result);
            }

            Promise<LinkedHashSet<NMAResult>> futureResults = activeNMAResultStructPromiseSetMap.get(struct);

            if (futureResults != null) {
                try {
                    LinkedHashSet<NMAResult> resultSet = futureResults.get(0, TimeUnit.SECONDS);
                    if (resultSet != null && !resultSet.isEmpty()) {
                        return Optional.of(resultSet)
                                .map(set -> new ArrayList<>(set))
                                .filter(list -> !list.isEmpty())
                                .map(list -> list.get(list.size() - 1));
                    }
                } catch (InterruptedException e) {
                    // Handle interruption
                    Thread.currentThread().interrupt();
                    LOG_NMA.error("Operation interrupted", e);
                    Dialogs.showMessageDialog("<html><body>The operation was interrupted. Please, try again.</body></html>",
                            "NMA Computation",
                            NotifyDescriptor.ERROR_MESSAGE);
                } catch (ExecutionException e) {
                    // Handle execution exception
                    Throwable cause = e.getCause();
                    LOG_NMA.error("Error during operation", cause);
                    Dialogs.showMessageDialog("<html><body>An error occurred during operation. Please, try again.</body></html>",
                            "NMA Computation",
                            NotifyDescriptor.ERROR_MESSAGE);
                } catch (TimeoutException e) {
                    // Don't block if the result is not immediately available
                }
            }
        }
        return Optional.empty();
    }

    public Map<Structure, NMAResult> getAllLatestCompletedNMAResults() {
        Map<Structure, NMAResult> resultsMap = new HashMap<>();

        for (Structure struct : latestCompletedNMAResultMap.keySet()) {
            Optional<NMAResult> latestResult = getLatestCompletedNMAResultByStructure(struct);

            // Only add to map if the result is actually present, avoiding ongoing computations
            if (latestResult.isPresent()) {
                resultsMap.put(struct, latestResult.get());
            }
        }

        return resultsMap;
    }

    public Map<Structure, NMACorrelationResult> getAllNMACorrelationResults(Set<NMACorrelationResult> setNMACorrelationResults) {
        Map<Structure, NMACorrelationResult> resultsMap = new HashMap<>();

        Iterator nmaCorrIt = setNMACorrelationResults.iterator();

        while (nmaCorrIt.hasNext()) {
            NMACorrelationResult corrRes = (NMACorrelationResult) nmaCorrIt.next();

            if (corrRes != null && corrRes.getCorrMapByStructFromCorrRes() != null
                    && !corrRes.getCorrMapByStructFromCorrRes().isEmpty()) {
                resultsMap.put(corrRes.getStructure(), corrRes);
            }
        }

        return resultsMap;
    }

    public Map<Structure, SingleNMAChartResult> getAllSingleNMAChartResults(Set<SingleNMAChartResult> setSingleNMAChartResults) {
        Map<Structure, SingleNMAChartResult> resultsMap = new HashMap<>();

        Iterator<SingleNMAChartResult> nmaChartIt = setSingleNMAChartResults.iterator();

        while (nmaChartIt.hasNext()) {
            SingleNMAChartResult chartRes = nmaChartIt.next();

            if (chartRes != null /*&& chartRes.getDataset() != null
                    && !chartRes.getDataset().getDataItems().isEmpty()*/) {
                resultsMap.put(chartRes.getStructure(), chartRes);
            }
        }

        return resultsMap;
    }

    public Map<Structure, CombineNMAChartResult> getAllCombineNMAChartResults(Set<CombineNMAChartResult> setCombineNMAChartResults) {
        Map<Structure, CombineNMAChartResult> resultsMap = new HashMap<>();

        Iterator<CombineNMAChartResult> nmaChartIt = setCombineNMAChartResults.iterator();

        while (nmaChartIt.hasNext()) {
            CombineNMAChartResult chartRes = nmaChartIt.next();

            if (chartRes != null /* && chartRes.getDataset() != null && !chartRes.getDataset().getDataItems().isEmpty() */) {
                resultsMap.put(chartRes.getStructure(), chartRes);
            }
        }

        return resultsMap;
    }

    public Map<Structure, NMAFluctuationResult> getAllNMAFluctuationResults(Set<NMAFluctuationResult> setNMAFluctuationResults) {
        Map<Structure, NMAFluctuationResult> resultsMap = new HashMap<>();

        Iterator<NMAFluctuationResult> nmaFluctIt = setNMAFluctuationResults.iterator();

        while (nmaFluctIt.hasNext()) {
            NMAFluctuationResult fluctRes = nmaFluctIt.next();

            if (fluctRes != null) {
                resultsMap.put(fluctRes.getStructure(), fluctRes);
            }
        }

        return resultsMap;
    }

    public boolean hasNMAResults(Structure structure) {
        Optional<NMAResult> result = getLatestCompletedNMAResultByStructure(structure);
        if (result != null && result.isPresent()) {
            if (result.get().getNMACount() > 0) {
                return true;
            }
        }

        return false;
    }

    public boolean hasCorrelations(Structure structure) {
        Map<Residue, Map<Residue, Double>> result = getCorrMapByStruct(structure);
        if (result != null && !result.isEmpty()) {
            return true;
        }

        return false;
    }

    public boolean hasFluctuations(Structure structure) {
        HashMap<NMA, HashMap<Residue, Double>> result = getFluctMapByStruct(structure);
        Iterator resultIterator = result.values().iterator();
        if (!result.isEmpty()
                && resultIterator.hasNext()) {
            return true;
        }

        return false;
    }

    public boolean hasMustangWrapper(Structure structure) {
        Map.Entry<List<Structure>, MustangWrapper> resultMustangWrapper = getMustangWrapperMapByStructList();
        if (resultMustangWrapper != null && resultMustangWrapper.getKey().contains(structure)) {
            return true;
        }

        return false;
    }

    public Map.Entry<List<Structure>, MustangWrapper> getMustangWrapperMapByStructList() {
        return mustangWrapperMapByStructList;
    }

    public void setMustangWrapperMapByStructList(List<Structure> listStructure, MustangWrapper mustangWrapper) {
        mustangWrapperMapByStructList = new AbstractMap.SimpleEntry<List<Structure>, MustangWrapper>(listStructure, mustangWrapper);
    }

    public NMAResult getLatestCompletedNMAResultByStructureUnwrapped(Structure struct) {
        Optional<NMAResult> result = getLatestCompletedNMAResultByStructure(struct);
        if (result.isPresent()) {
            return result.get();
        } else {
            if (getIsInitializationCompleted()) {
                Dialogs.showMessageDialog(
                        "<html><body>No NMAResult available for structure " + struct + ". Please wait until the computation is complete.</body></html>",
                        "NMA Computation",
                        NotifyDescriptor.ERROR_MESSAGE);
            }
            return null; // or return a default NMAResult??
        }
    }

    public boolean getIsInitializationCompleted() {
        return isInitializationCompleted;
    }

    public void setIsInitializationCompleted(boolean isInitializationCompleted) {
        this.isInitializationCompleted = isInitializationCompleted;
    }

    public TunnelResult getFirstActiveTunnelResultByStruct(Structure struct) {
        if (activeTunnelResultStructSetMap.get(struct) != null) {
            //if (activeTunnelResultStructSetMap.get(struct).size() == 1) {
            Iterator<TunnelResult> resIterator = activeTunnelResultStructSetMap.get(struct).iterator();
            if (resIterator != null && resIterator.hasNext()) {
                return resIterator.next();
            } else {
                return null;
            }
            //}
        }
        return null;
    }

    public TunnelResult getLatestActiveTunnelResultByStruct(Structure struct) {
        if (activeTunnelResultStructSetMap.get(struct) != null) {
            if (!activeTunnelResultStructSetMap.get(struct).isEmpty()) {
                TunnelResult last = null;
                for (TunnelResult e : activeTunnelResultStructSetMap.get(struct)) {
                    last = e;
                }
                return last;
            } else {
                return getFirstActiveTunnelResultByStruct(struct);
            }
        }
        return null;
    }

    public Boolean getBoolRMSDSel() {
        return isRMSDSel;
    }

    public Boolean getBoolSR() {
        return isSR;
    }

    public void setBoolRMSDSel(Boolean isSel) {
        this.isRMSDSel = isSel;
    }

    public void setBoolSR(Boolean isSR) {
        this.isSR = isSR;
    }

    public HashMap<Vector4f, ArrayList<Atom>> getSphereAtomMap() {
        return sphereAtomMap;
    }

    public HashMap<Vector4f, HashSet<Residue>> getSphereResidueMap(Structure struct) {
        return sphereResidueMapByStruct.get(struct);
    }

    public HashMap<Atom, Vector3f> getSphereDispMap() {
        return sphereDispMap;

    }

    public Map<NMACombination, Double> getNmaCombinationMapByStruct(Structure struct) {
        if (nmaCombinationMapByStruct.get(struct) != null) {
            return nmaCombinationMapByStruct.get(struct);
        }
        return null;
    }

    public Map<Tunnel, List<Residue>> getPrecomputedTunnelLiningResidues() {
        return precomputedTunnelLiningResidues;
    }

    public void fireNMAActiveChainChanged() {
        getSpecificListeners(NMAActiveChainListener.class
        ).stream().forEach((listener) -> {
            listener.onNMAActiveChainChanged();
        });
    }

    public void fireNMAActiveChainFluctuationsChanged() {
        getSpecificListeners(NMAActiveChainListener.class
        ).stream().forEach((listener) -> {
            listener.onNMAActiveFluctuationsChainChanged();
        });
    }

    /**
     * Lets all the registered listeners know, that tunnels have been computed
     * or recomputed.
     *
     * @param structure structure for which the computation has been performed
     * @param result
     * @param tunnel
     */
    private void fireNMAResultAddedEvent(Structure structure, NMAResult result) {
//        if (!nmaEventListeners.isEmpty()) {
        NMAEvent event = new NMAEvent(this, structure, result, null);
        getSpecificListeners(NMAListener.class
        ).stream().forEach((listener) -> {
            listener.nmaResultAdded(event);
        });
//        }
    }

    private void fireNMAResultRemovedEvent(Structure structure) {
        NMAEvent event = new NMAEvent(this, structure, null, null);
        getSpecificListeners(NMAListener.class
        ).stream().forEach((listener) -> {
            listener.nmaResultRemoved(event);
        });
    }

    private void fireActiveNMAsChangedEvent(NMA nma) {
        NMAEvent event = new NMAEvent(this, nma.getStructure(), nma.getNmas().getNMAResult(), nma);
        getSpecificListeners(NMAListener.class
        ).stream().forEach((listener) -> {
            listener.activeNMAsChanged(event);
        });

        tunnelColorController.fireColoringChanged();

        colorChangeForStructuresAndRefresh();
    }

    public void fireActiveNMACombinationsChangedEvent(Structure struct, NMACombination nmaComb, boolean isFromWorkspace) {
        NMACombinationEvent event = new NMACombinationEvent(this, struct, nmaComb, isFromWorkspace);
        getSpecificListeners(NMACombinationListener.class
        ).forEach(listener -> {
            listener.activeNMACombinationsChanged(event);
        });
        changedRenderManager(struct);
    }

    public void changedRenderManager(Structure struct) {
        if (getActiveModeByStruct(struct) == null) {
            if (renderManager.isStructureRenderingTypePresent(NMARenderingType.NMA_ARROW_VECTORFIELD)) {
                renderManager.deactivateStructureRenderingType(NMARenderingType.NMA_ARROW_VECTORFIELD);
            }
        }
    }

    public void fireActiveNMASetsChanged() {
        getSpecificListeners(NMAListener.class
        ).stream().forEach((listener) -> {
            listener.activeNMASetsChanged();
        });
    }

    public void addActiveSphereId(double sphereId) {
        this.activeSphereId.add(Double.valueOf(sphereId));
        Double d = sphereId;
//        highlightManager.setHighlightedTunnelSphere(d.intValue());
        highlightManager.addHighlightedSphere(d.intValue());
//        highlightManager.setTunnel(activeTunnel);
        renderManager.activateTunnelRenderingType(getActiveTunnelByStruct(getSelectedStructure()), TunnelRenderingType.TUNNEL_SPHERES);
        selectActiveSphereResidues(sphereId);
        RenderingRefresher.requestRefresh();
    }

    public void removeActiveSphereId(double sphereId) {
        this.activeSphereId.remove(Double.valueOf(sphereId));
        Double d = sphereId;
        highlightManager.removeHighlightedSphere(d.intValue());
        renderManager.activateTunnelRenderingType(getActiveTunnelByStruct(getSelectedStructure()), TunnelRenderingType.TUNNEL_SPHERES);
        deselectRemovedActiveSphereResidues(sphereId);
        RenderingRefresher.requestRefresh();
    }

    public List<Double> getActiveSphereIds() {
        return activeSphereId;
    }

    /**
     * Sets a new active tunnel.
     *
     * @param tunnel the new tunnel
     */
    public void setActiveTunnel(Tunnel tunnel, Boolean isSetActiveTunnel) {
        if (tunnel == null) {
            LOG_NMA.warn("Attempted to set null as active tunnel");
            return;
        }

        Structure tunnelStructure = tunnel.getStructure();
        LOG_NMA.debug("Setting active tunnel: " + tunnel.getName() + " for structure: " + tunnelStructure.getName());

        Optional<ModeExploration> activeModeExplorationByStruct = getLatestModeExploration(tunnelStructure, false);
        Optional<ModeExploration> activeModeExplorationCombineByStruct = getLatestModeExploration(tunnelStructure, true);

        Tunnel currentActiveTunnel = getActiveTunnelByStruct(tunnelStructure);

        if (currentActiveTunnel != null && activeModeExplorationByStruct.isPresent()
                && tunnelStructure.equals(getSelectedStructure())) {
            TunnelChartResult singleChartResult = getTunnelChartResult(activeModeExplorationByStruct.get());
            if (singleChartResult != null && activeModeExplorationByStruct.get().getTunnel() == tunnel) {
                setDataset(NMADataType.NMA, tunnelPrecomputedDatasets.get(singleChartResult));
            } else {
                Optional<TunnelChartResult> memoizedResult = getTunnelChartResultFromTunnelPrecomputedMap(tunnel);
                if (memoizedResult != null && memoizedResult.isPresent()) {
                    setDataset(NMADataType.NMA, tunnelPrecomputedDatasets.get(memoizedResult.get()));
                } else {
                    clearDataset(NMADataType.NMA);
                }
            }

            if (!combinationPrecomputedDatasets.isEmpty() && activeModeExplorationCombineByStruct.isPresent()
                    && activeModeExplorationCombineByStruct.get().getTunnel() == tunnel) {
                TunnelChartResult combineChartResult = getTunnelChartResult(activeModeExplorationCombineByStruct.get());
                setDataset(NMADataType.COMBINE, combinationPrecomputedDatasets.get(combineChartResult));
            } else {
                clearDataset(NMADataType.COMBINE);
            }
        } else {
            clearDataset(NMADataType.NMA);
            clearDataset(NMADataType.COMBINE);
        }

        this.activeTunnelByStruct.put(tunnelStructure, tunnel);

        if (isSetActiveTunnel) {
            SwingUtilities.invokeLater(() -> {
                tunnelController.setActiveTunnel(tunnel);
                LOG_NMA.debug("Invoked setActiveTunnel on tunnelController for tunnel: " + tunnel.getName());
            });
        }

        verifyDatasetState(tunnelStructure);
        updateChartsIfNeeded(tunnelStructure);
    }

    private void updateChartsIfNeeded(Structure structure) {
        if (isDatasetValid(NMADataType.NMA)) {
            forceChartUpdate(structure, NMADataType.NMA);
        }
        if (isDatasetValid(NMADataType.COMBINE)) {
            forceChartUpdate(structure, NMADataType.COMBINE);
        }
    }

    private boolean isDatasetValid(NMADataType dataType) {
        IDataset dataset = getDataset(dataType);
        return dataset != null && !dataset.isEmpty();
    }

    private void forceChartUpdate(Structure structure, NMADataType dataType) {
        SwingUtilities.invokeLater(() -> {
            try {
                IDataset dataset = getDataset(dataType);
                if (dataset != null && !dataset.isEmpty()) {
                    dataset.repaintJFreeChart();
                    LOG_NMA.info(dataType + " Chart repainted for structure: " + structure.getName());
                }
            } catch (Exception e) {
                LOG_NMA.error("Error repainting " + dataType + " Chart for structure: " + structure.getName(), e);
            }
        });
    }

    private void setDatasetForType(Structure structure, Optional<ModeExploration> modeExploration, NMADataType dataType) {
        if (modeExploration.isPresent()) {
            TunnelChartResult chartResult = getTunnelChartResult(modeExploration.get());
            IDataset dataset = (dataType == NMADataType.NMA)
                    ? tunnelPrecomputedDatasets.get(chartResult)
                    : combinationPrecomputedDatasets.get(chartResult);

            if (dataset != null && !dataset.isEmpty()) {
                setDataset(dataType, dataset);
                LOG_NMA.debug("Set " + dataType + " dataset for structure: " + structure.getName() + ", Item count: " + dataset.getDataItems().size());
            } else {
                LOG_NMA.warn(dataType + " dataset is null or empty for structure: " + structure.getName());
            }
        }
    }

    private void verifyDatasetState(Structure structure) {
        NMADataset nmaDataset = getDataset(NMADataType.NMA);
        NMACombinationDataset combineDataset = getDataset(NMADataType.COMBINE);

        LOG_NMA.debug(String.format("Verifying dataset state for structure: %s", structure.getName()));
        LOG_NMA.debug(String.format("NMA dataset: %s, item count: %d",
                nmaDataset != null ? "present" : "null",
                nmaDataset != null ? nmaDataset.getDataItems().size() : 0));
        LOG_NMA.debug(String.format("COMBINE dataset: %s, item count: %d",
                combineDataset != null ? "present" : "null",
                combineDataset != null ? combineDataset.getDataItems().size() : 0));
    }

    public Tunnel getActiveTunnelByStruct(Structure structure) {
        return this.activeTunnelByStruct.get(structure);
    }

    /**
     * Sets a new active chart.
     *
     * @param e
     */
    public void setActiveModeFileStructMap(Map<Map.Entry<Integer, File>, Structure> modeFileStructMap) {
        activeModeFileStructMap = modeFileStructMap;
    }

    public boolean isActive(Map<File, Structure> modeFileStructMap) {
        return getActiveModeFileStructMap().equals(modeFileStructMap);
    }

    public Map<Map.Entry<Integer, File>, Structure> getActiveModeFileStructMap() {
        return activeModeFileStructMap;
    }

    public static List<NMA> getNmaListByStruct(Structure struct) {
        return nmasMapByStruct.get(struct);
    }

    public NMA getNMAbyNameByStruct(Structure struct, String name) {
        return nmasMapByStruct.get(struct).stream().filter(NMA -> name.equals(NMA.getName())).findFirst().orElse(null);
    }

    public void setNmaListByStruct(Structure struct, List<NMA> nmaList) {
        nmasMapByStruct.put(struct, nmaList.stream().collect(Collectors.toList()));
    }

    public static List<NMACombination> getNMACombinationListByStruct(Structure struct) {
        return nmaCombinationsMapByStruct.get(struct);
    }

    public void setNMACombinationListByStruct(Structure struct, List<NMACombination> nmaList) {
        nmaCombinationsMapByStruct.put(struct, nmaList.stream().collect(Collectors.toList()));
    }

    public void selectActiveSphereResidues(double sphereId) {
        selectionController.removeEmptySelections();
        GlobalSelection gs = null;
        Double sphereIdDouble = sphereId;
        if (!getActiveSphereIds().isEmpty()) {
            gs = new GlobalSelection(selectionController.generateSelectionId(), "Residues of " + getActiveTunnelByStruct(previousStructure).getName() + ", Sphere " + String.valueOf(sphereId));
            for (Atom at : getSphereAtomMap().get(getActiveTunnelByStruct(previousStructure).getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(getActiveTunnelByStruct(previousStructure))).getSphere(sphereIdDouble.intValue()))) {
                Residue res = at.getResidue();
                gs.select(res);
            }
            selectionController.addSelection(gs.getName(), gs);
            // To avoid adding to the selection
            selectionController.deactivateSelection(gs);
        }
    }

    public GenericProperty getSelGenericPropByStruct(Structure struct) {
        if (selPropChartMapByStruct.get(struct) != null) {
            return selPropChartMapByStruct.get(struct);
        } else {
            return (GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP);
        }
    }

    public void setSelGenericPropByStruct(Structure struct, GenericProperty genericProperty) {
        if (struct != null) {
            this.selPropChartMapByStruct.put(struct, genericProperty);
        }
    }

    public GenericProperty getSelGenericPropCombinedByStruct(Structure struct) {
        return selPropChartCombinedMapByStruct.get(struct);
    }

    public void setSelGenericPropCombinedByStruct(Structure struct, GenericProperty genericProperty) {
        this.selPropChartCombinedMapByStruct.put(struct, genericProperty);
    }

    public Structure getPreviousStructure() {
        return previousStructure;
    }

    public void setPreviousStructure(Structure previousStructure) {
        this.previousStructure = previousStructure;
    }

    public float getAmplitude2SliderValue() {
        return amplitude2SliderValue;
    }

    public void setAmplitude2SliderValue(float amplitude2SliderValue) {
        this.amplitude2SliderValue = amplitude2SliderValue;
    }

    public int getTrajectoryAmplitudeSliderValue() {
        return modeSliderValue;
    }

    public List<Atom> getStructureAllAtoms(Structure structure) {
        List<Atom> allAtoms;
        if (getIsStructAlternateMap().get(structure)) {
            allAtoms = structure.getAllAtoms();
        } else {
            allAtoms = structure.getAtoms();
        }

        return allAtoms;
    }

    public Pair<List<Atom>, List<Atom>> getResidueAllAtoms(Residue residue) {
        List<Atom> allResidueAtoms = null;
        if (getIsStructAlternateMap().get(residue.getStructure())) {
            allResidueAtoms = new ArrayList<>(residue.getAllAtoms());
        } else {
            allResidueAtoms = new ArrayList<>(residue.getAtoms());
        }

        List<Atom> residueAtoms = allResidueAtoms.stream().filter(atom -> {
            return !atom.getResidue().isSolvent()
                    && atom.getResidue().isAminoAcid()
                    && getAtomIsAlternateLocationMatching(atom);
        }).collect(Collectors.toList());

        List<Atom> residueAlternateLocationAtoms = allResidueAtoms.stream().filter(atom -> {
            return !atom.getResidue().isSolvent()
                    && atom.getResidue().isAminoAcid()
                    && !getAtomIsAlternateLocationMatching(atom);
        }).collect(Collectors.toList());

        return Pair.of(residueAtoms, residueAlternateLocationAtoms);
    }

    public List<Atom> getStructureCAlphaAtoms(Structure structure, List<Atom> allAtoms) {
        List<Atom> calphaAtoms = allAtoms.stream().filter(atom -> {

            return atom.isAlphaCarbon()
                    && !atom.getResidue().isSolvent()
                    && atom.getResidue().isAminoAcid()
                    && getAtomIsAlternateLocationMatching(atom);
        }).collect(Collectors.toList());

        return calphaAtoms;
    }

    public List<Atom> getStructureCAlphaAtomsByChainString(List<String> chainStrings, List<Atom> allAtoms) {
        List<Atom> calphaAtoms = allAtoms.stream().filter(atom -> {

            return atom.isAlphaCarbon()
                    && !atom.getResidue().isSolvent()
                    && atom.getResidue().isAminoAcid()
                    && chainStrings.contains(atom.getChain().getIdentifier())
                    && getAtomIsAlternateLocationMatching(atom);
        }).collect(Collectors.toList());

        return calphaAtoms;
    }

    public Boolean getAtomIsAlternateLocationMatching(Atom atom) {
        char atomAltLoc = atom.getAlternateLocation();
        char residuePreferredAltLoc = atom.getResidue().getPreferredAlternateLocation();

        /*LOG_NMA.debug("Atom " + atom.getName() + " of residue " + atom.getResidue().getIdentifier() + " "
        + atom.getResidue().getId() + " " + atom.getResidue().getChain().getIdentifier()
        + ": Atom alt location = '" + (atomAltLoc == '\0' ? "none" : atomAltLoc)
        + "', Residue preferred alt location = '" + (residuePreferredAltLoc == '\0' ? "none" : residuePreferredAltLoc) + "'");*/
        // If the atom has no alternate location, or if the residue has no preferred location, consider it a match
        if (atomAltLoc == '\0' || residuePreferredAltLoc == '\0') {
            return true;
        }

        // Otherwise, check if the atom's alternate location matches the residue's preferred location
        return atomAltLoc == residuePreferredAltLoc;
    }

    public List<Atom> getStructureCAlphaAtomsByChain(Structure structure, List<Chain> chains, List<Atom> allAtoms) {
        List<Atom> calphaAtoms = allAtoms.stream().filter(atom -> {

            return chains.contains(atom.getChain())
                    && atom.isAlphaCarbon()
                    && !atom.getResidue().isSolvent()
                    && atom.getResidue().isAminoAcid()
                    /*&& atom.getAlternateLocation() == atom.getResidue().getPreferredAlternateLocation();*/
                    && getAtomIsAlternateLocationMatching(atom);
        }).collect(Collectors.toList());

        return calphaAtoms;
    }

    public void setModeSliderValue(int modeSliderValue) {
        this.modeSliderValue = modeSliderValue;
    }

    public void setModeRangeSliderValue(Structure structure, int modeSliderValueLower, int modeSliderValueUpper) {
        this.modeSliderValuesByStruct.put(structure, new AbstractMap.SimpleEntry<>(modeSliderValueLower, modeSliderValueUpper));
    }

    public Map.Entry<Integer, Integer> getModeRangeSliderValue(Structure structure) {
        return this.modeSliderValuesByStruct.get(structure);
    }

    public void setModeRangeSliderComparativeFluctsValue(Structure structure, int modeSliderValueLower, int modeSliderValueUpper) {
        this.modeSliderComparativeFluctsValuesByStruct.put(structure, new AbstractMap.SimpleEntry<>(modeSliderValueLower, modeSliderValueUpper));
    }

    public Map.Entry<Integer, Integer> getModeRangeSliderComparativeFluctsValue(Structure structure) {
        return this.modeSliderComparativeFluctsValuesByStruct.get(structure);
    }

    public List<Chain> getActiveChainListByStruct(Structure struct) {
        return activeChainListByStruct.get(struct);
    }

    public List<Chain> getActiveChainFluctuationsListByStruct(Structure struct) {
        return activeChainFluctuationsListByStruct.get(struct);
    }

    public void setActiveChainListByStruct(Structure struct, List<Chain> activeChainList) {
        this.activeChainListByStruct.put(struct, activeChainList);

        LOG_NMA.debug("Set active chain list for structure: " + struct.getName()
                + ". Chain count: " + activeChainList.size()
                + ". Chain IDs: " + activeChainList.stream().map(Chain::getIdentifier).collect(Collectors.joining(", ")));

        this.fireNMAActiveChainChanged();
    }

    public void setActiveChainFluctuationsListByStruct(Structure struct, List<Chain> activeChainList, Boolean isActiveChainFluctsFired) {
        this.activeChainFluctuationsListByStruct.put(struct, activeChainList);

        if (isActiveChainFluctsFired) {
            this.fireNMAActiveChainFluctuationsChanged();
        }
    }

    public List<String> getActiveChainCompSelListByStruct(Structure structure) {
        synchronized (activeChainCompSelListByStruct) {
            return activeChainCompSelListByStruct.get(structure);
        }
    }

    public Set<Integer> getActiveSelectedChainCompSelListIndicesByStruct(Structure structure) {
        synchronized (activeSelectedChainCompSelListIndicesByStruct) {
            return activeSelectedChainCompSelListIndicesByStruct.get(structure);
        }
    }

    public List<String> getActiveChainCompSelectionByStruct(Structure structure) {
        synchronized (activeChainCompSelListByStruct) {
            List<String> extractedStrings = new ArrayList<>();
            if (activeChainCompSelListByStruct != null
                    && activeSelectedChainCompSelListIndicesByStruct != null) {
                List<String> currentChainCompSelList = getActiveChainCompSelListByStruct(structure);
                Set<Integer> currentSelectedChainCompSelListIndices = getActiveSelectedChainCompSelListIndicesByStruct(structure);
                if (currentChainCompSelList != null
                        && !currentChainCompSelList.isEmpty()
                        && currentSelectedChainCompSelListIndices != null) {
                    for (int index : currentSelectedChainCompSelListIndices) {
                        if (index >= 0 && index < currentChainCompSelList.size()) {
                            extractedStrings.add(currentChainCompSelList.get(index));
                        } else {
                            // Handle index out of bounds if needed
                            // throw new NullPointerException("Index " + index + " is out of bounds.");
                            return extractedStrings;
                        }
                    }
                }
            }
            return extractedStrings;
        }
    }

    public void setActiveSelectedChainCompSelListIndicesByStruct(Structure structure, Set<Integer> selectedChainCompSelListIndicies, Boolean isGUIStateUpdated) {
        synchronized (this.activeSelectedChainCompSelListIndicesByStruct) {
            Set<Integer> currentIndices = this.activeSelectedChainCompSelListIndicesByStruct.get(structure);
            boolean shouldPut = currentIndices == null
                    || !currentIndices.equals(selectedChainCompSelListIndicies);

            if (shouldPut) {
                activeSelectedChainCompSelListIndicesByStruct.put(structure, selectedChainCompSelListIndicies);

                // The GUIState is about to change
                if (isGUIStateUpdated) {
                    getAsyncStateHandler().signalStateChange();

                    GUIState guiStateStruct = getGuiStateByStruct(structure); // The state is about to get updated
                    if (guiStateStruct != null) {
                        GUIState updatedState = guiStateStruct.withSelectedChainCompSelListIndices(selectedChainCompSelListIndicies);
                        setGuiStateByStruct(updatedState, structure);
                    }

                    getAsyncStateHandler().signalStateStable(); // The state is stable
                }
            }
        }
    }

    public void deselectNmasInActiveNmaListSelMap(Structure structure) {
        List<NMA> activeNmaListSel = getActiveNmaListSelMapByStruct(structure);

        // Check if any NMA is selected
        boolean anySelected = activeNmaListSel.stream().anyMatch(NMA::isSelected);

        if (anySelected) {
            // Deselect only if at least one NMA is selected
            activeNmaListSel.forEach(nma -> {
                toggleModeIfNotSelDeselectedWithoutSelEvent(nma, false);
            });
        }
    }

    public void deselectSingleNmaInActiveNmaListSelMap(Structure structure, NMA nma) {
        getActiveNmaListSelMapByStruct(structure).stream()
                .filter(selNM -> selNM != nma)
                .forEach(d -> toggleModeIfNotSelDeselectedWithoutSelEvent(d, false));
    }

    public List<NMA> getActiveNmaListSelMapByStruct(Structure struct) {
        return activeNmaListSelMapByStruct.get(struct);
    }

    public void setActiveNmaListSelMapByStruct(Structure struct, List<NMA> activeNmaListSel, boolean isGUIStateUpdated) {
        if (struct == null) {
            return;
        }

        boolean shouldPut;
        synchronized (this.activeNmaListSelMapByStruct) {
            List<NMA> currentActiveList = this.activeNmaListSelMapByStruct.get(struct);
            shouldPut = currentActiveList == null || !currentActiveList.equals(activeNmaListSel);

            if (shouldPut) {
                this.activeNmaListSelMapByStruct.put(struct, activeNmaListSel);
            }
        }

        if (shouldPut && isGUIStateUpdated) {
            getAsyncStateHandler().signalStateChange(); // Signal that a state change is about to happen

            // Update the state
            GUIState guiState = getGuiStateByStruct(struct);
            if (guiState != null) {
                GUIState updatedState = guiState.withNmaListSel(activeNmaListSel);
                setGuiStateByStruct(updatedState, struct);
            }

            getAsyncStateHandler().signalStateStable();
        }
    }

    public void updateNMAState(Structure struct, List<NMA> nmaListSelModes, List<NMA> selectedModes, int[] selectedIndices) {
        asyncStateHandler.signalStateChange();
        try {
            GUIState currentState = guiStateMapByStruct.getOrDefault(struct, new GUIState());
            GUIState newState = currentState
                    .withNmaListSel(nmaListSelModes)
                    .withSelectedNmaListSelIndices(Arrays.stream(selectedIndices).boxed().collect(Collectors.toSet()));

            guiStateMapByStruct.put(struct, newState);

            SwingUtilities.invokeLater(() -> {
                NMACombination activeCombination = getActiveCombinationByStruct(struct);
                Set<NMA> currentNmas = new LinkedHashSet<>(activeCombination.getNmaSet());
                LinkedHashSet<NMA> selectedModesSet = new LinkedHashSet<>(selectedModes);
                if (!selectedModesSet.equals(currentNmas)) {
                    activeCombination.removeFromNmaSet(currentNmas);
                    activeCombination.addToNmaSet(selectedModesSet);
                    fireActiveNMACombinationsChangedEvent(struct, activeCombination, false);
                }
                colorChangedFluctuations(struct);
            });
        } finally {
            asyncStateHandler.signalStateStable();
        }
    }

    public void setActiveChainComplSelListByStruct(Structure struct, List<String> activeChainCompSelList) {
        if (struct == null) {
            return;
        }

        boolean shouldPut;
        synchronized (this.activeChainCompSelListByStruct) {
            List<String> currentActiveList = this.activeChainCompSelListByStruct.get(struct);
            shouldPut = currentActiveList == null || !currentActiveList.equals(activeChainCompSelList)
                    || (!struct.equals(getSelectedStructure()) && isGlobalLoadingFromWorkspace());

            if (shouldPut) {
                this.activeChainCompSelListByStruct.put(struct, activeChainCompSelList);
            }
        }

        if (shouldPut && struct.equals(getSelectedStructure())) {
            getAsyncStateHandler().signalStateChange(); // Signal that a state change is about to happen

            // Update the state
            GUIState guiState = getGuiStateByStruct(struct);
            if (guiState != null) {
                GUIState updatedState = guiState.withChainCompSelList(activeChainCompSelList);
                setGuiStateByStruct(updatedState, struct);
            }

            getAsyncStateHandler().signalStateStable();
        }
    }

    public boolean isIsWholeSet() {
        return isWholeSet;
    }

    public void setIsWholeSet(boolean isWholeSet) {
        this.isWholeSet = isWholeSet;
    }

    public boolean isIsMassWeighted() {
        return isMassWeighted;
    }

    public void setIsMassWeighted(boolean isMassWeighted) {
        this.isMassWeighted = isMassWeighted;
    }

    public boolean isIsRawModes() {
        return isRawModes;
    }

    public void setIsRawModes(boolean isRawModes) {
        this.isRawModes = isRawModes;
    }

    public boolean isIsOnlyCalphas() {
        return isOnlyCalphas;
    }

    public void setIsOnlyCalphas(boolean isOnlyCalphas) {
        this.isOnlyCalphas = isOnlyCalphas;
    }

    public boolean isIsNmVecNormalized() {
        return isNmVecNormalized;
    }

    public void setIsNmVecNormalized(boolean isNmVecNormalized) {
        this.isNmVecNormalized = isNmVecNormalized;
    }

    public HashMap<Structure, Boolean> getIsCorrelationStickEnabledStructMap() {
        return isCorrelationStickEnabledStructMap;
    }

    public void setIsCorrelationStickEnabledStructMap(Structure struct, boolean bool) {
        this.isCorrelationStickEnabledStructMap.put(struct, bool);
    }

    public HashMap<Structure, Boolean> getIsFluctuationEnabledStructMap() {
        return isFluctuationEnabledStructMap;
    }

    public void setIsFluctuationEnabledStructMap(Structure struct, boolean bool) {
        this.isFluctuationEnabledStructMap.put(struct, bool);
    }

    public Map<Structure, Boolean> getCorrelationStickBooleanStructMap() {
        return correlationStickBooleanStructMap;
    }

    public void setCorrelationStickBooleanStructMap(Structure struct, boolean bool) {
        correlationStickBooleanStructMap.put(struct, bool);

        fireCorrelationSticksListeners(struct);
    }

    public Map<Structure, Boolean> getFluctuationActionBooleanStructMap() {
        return fluctuationActionBooleanStructMap;
    }

    public void setActionFluctuationBooleanStructMap(Structure struct, boolean bool) {
        fluctuationActionBooleanStructMap.put(struct, bool);

        fireFluctuationsChangedListeners(struct);
    }

    public Map<Structure, Boolean> getFluctuationBooleanStructMap() {
        return fluctuationBooleanStructMap;
    }

    public void setFluctuationBooleanStructMap(Structure struct, boolean bool) {
        fluctuationBooleanStructMap.put(struct, bool);
    }

    public Map<Structure, Boolean> getVectorFieldBooleanStructMap() {
        return vectorFieldBooleanStructMap;
    }

    public void setVectorFieldBooleanStructMap(Structure struct, boolean bool) {
        vectorFieldBooleanStructMap.put(struct, bool);
    }

    public HashMap<Structure, GUIState> getGuiSateMapByStruct() {
        return guiStateMapByStruct;
    }

    public GUIState getGuiStateByStruct(Structure structure) {
        if (guiStateMapByStruct.containsKey(structure)) {
            return guiStateMapByStruct.get(structure);
        } else {
            return null;
        }
    }

    public GUIState getPreviousGuiStateByStruct(Structure structure) {
        if (previousGuiStateMapByStruct.containsKey(structure)) {
            return previousGuiStateMapByStruct.get(structure);
        } else {
            return null;
        }
    }

    public void setGuiStateByStruct(GUIState state, Structure structure) {
        guiStateMapByStruct.put(structure, state);
    }

    public boolean hasGuiStateChangedForStruct(Structure structure) {
        GUIState currentState = getGuiStateByStruct(structure);
        GUIState previousState = getPreviousGuiStateByStruct(structure);
        if (previousState != null && currentState != null && currentState.equals(previousState)) {
            return false;
        } else if (currentState != null) {
            previousGuiStateMapByStruct.put(structure, currentState); // Update the previous state
            return true;
        }
        return false;
    }

    public AsyncStateHandler getAsyncStateHandler() {
        return asyncStateHandler;
    }

    public void setAsyncStateHandler(AsyncStateHandler asyncStateHandler) {
        this.asyncStateHandler = asyncStateHandler;
    }

    public HashMap<Structure, Set<Integer>> getNmaListSelIndexMapByStruct() {
        return nmaListSelIndexMapByStruct;
    }

    public Set<Integer> getNmaListSelIndexSetByStruct(Structure struct) {
        synchronized (nmaListSelIndexMapByStruct) {
            return nmaListSelIndexMapByStruct.get(struct);
        }
    }

    public HashMap<Structure, Set<Integer>> getTestListSelIndexMapByStruct() {
        return testListSelIndexMapByStruct;
    }

    public Set<Integer> getTestListSelIndexSetByStruct(Structure struct) {
        synchronized (testListSelIndexMapByStruct) {
            return testListSelIndexMapByStruct.get(struct);
        }
    }

    public void removeModeIndexFromNmaListSelIndexSet(Structure struct, int index) {
        synchronized (nmaListSelIndexMapByStruct) {
            getAsyncStateHandler().signalStateChange(); // the state is about to change

            Set<Integer> indices = nmaListSelIndexMapByStruct.get(struct);
            if (indices != null) {
                // Create a new modifiable set if the current one is unmodifiable
                Set<Integer> modifiableIndices = new HashSet<>(indices);
                modifiableIndices.remove(index);
                nmaListSelIndexMapByStruct.put(struct, modifiableIndices);

                // Update state
                GUIState updatedState = getGuiStateByStruct(struct).withSelectedNmaListSelIndices(getNmaListSelIndexSetByStruct(struct));
                setGuiStateByStruct(updatedState, struct);
            }

            getAsyncStateHandler().signalStateStable();
        }
    }

    public void removeStructInNmaListSelIndexMapByStruct(Structure struct) {
        synchronized (nmaListSelIndexMapByStruct) {

            getAsyncStateHandler().signalStateChange();

            nmaListSelIndexMapByStruct.remove(struct);

            // Update state
            GUIState updatedState = getGuiStateByStruct(struct).withSelectedNmaListSelIndices(new HashSet<>());
            setGuiStateByStruct(updatedState, struct);

            getAsyncStateHandler().signalStateStable();
        }
    }

    public void removeStructInTestListSelIndexMapByStruct(Structure struct) {
        synchronized (testListSelIndexMapByStruct) {

            getAsyncStateHandler().signalStateChange();

            testListSelIndexMapByStruct.remove(struct);

            // Update state
            GUIState updatedState = getGuiStateByStruct(struct).withSelectedTestListSelIndices(new HashSet<>());
            setGuiStateByStruct(updatedState, struct);

            getAsyncStateHandler().signalStateStable();
        }
    }

    public void setNmaListSelIndexMapByStruct(Structure struct, Set<Integer> nmaListSelIndexSet) {
        synchronized (nmaListSelIndexMapByStruct) {
            Set<Integer> currentIndices = nmaListSelIndexMapByStruct.get(struct);
            boolean shouldPut = currentIndices == null
                    || !currentIndices.equals(nmaListSelIndexSet);

            if (shouldPut) {
                // The GUIState is about to change
                getAsyncStateHandler().signalStateChange();

                nmaListSelIndexMapByStruct.put(struct, nmaListSelIndexSet);

                // Update GUI state
                GUIState guiState = getGuiStateByStruct(struct);
                if (struct != null && guiState != null) {
                    GUIState updatedState = guiState.withSelectedNmaListSelIndices(nmaListSelIndexSet);
                    setGuiStateByStruct(updatedState, struct);
                }
                getAsyncStateHandler().signalStateStable(); // The GUIState is stable
            }
        }
    }

    public void setTestListSelIndexMapByStruct(Structure struct, Set<Integer> testListSelIndexSet) {
        synchronized (testListSelIndexMapByStruct) {
            Set<Integer> currentIndices = testListSelIndexMapByStruct.get(struct);
            boolean shouldPut = currentIndices == null || !currentIndices.equals(testListSelIndexSet);

            if (shouldPut) {
                getAsyncStateHandler().signalStateChange();
                testListSelIndexMapByStruct.put(struct, testListSelIndexSet);

                // Update GUI state
                GUIState guiState = getGuiStateByStruct(struct);
                if (struct != null && guiState != null) {
                    GUIState updatedState = guiState.withSelectedTestListSelIndices(testListSelIndexSet);
                    setGuiStateByStruct(updatedState, struct);
                }
                getAsyncStateHandler().signalStateStable();
            }
        }
    }

    public void addToNmaListSelIndex(Structure struct, Integer index) {
        synchronized (nmaListSelIndexMapByStruct) {
            Set<Integer> selectedIndexfromMapNmaListSel = nmaListSelIndexMapByStruct.get(struct);
            if (selectedIndexfromMapNmaListSel != null) {
                // The GUIState is about to change
                getAsyncStateHandler().signalStateChange();

                selectedIndexfromMapNmaListSel.add(index);

                // Update state
                GUIState updatedState = getGuiStateByStruct(struct).withSelectedNmaListSelIndices(selectedIndexfromMapNmaListSel);
                setGuiStateByStruct(updatedState, struct);

                getAsyncStateHandler().signalStateStable();
            }
        }
    }

    public void removeAllIndicesFromStructSelectedIndices(Structure struct, Set<Integer> indicesToRemove) {
        synchronized (nmaListSelIndexMapByStruct) {
            Set<Integer> selectedIndexfromMapNmaListSel = nmaListSelIndexMapByStruct.get(struct);
            if (selectedIndexfromMapNmaListSel != null) {
                getAsyncStateHandler().signalStateChange(); // The GUIState is about to change

                selectedIndexfromMapNmaListSel.removeAll(indicesToRemove);

                // Update state
                GUIState updatedState = getGuiStateByStruct(struct).withSelectedNmaListSelIndices(selectedIndexfromMapNmaListSel);
                setGuiStateByStruct(updatedState, struct);

                getAsyncStateHandler().signalStateStable(); // The GUIState is stable
            }
        }
    }

    public void userSelectedSingleMode(Structure structure, NMA mode) {
        // Setting an active mode clears out any combination
        setActiveModeByStruct(structure, mode, true);
        GUIState newState = getGuiStateByStruct(structure).withSelectedNmaListSelIndices(Collections.singleton(mode.getNumber() - 1));
        setGuiStateByStruct(newState, structure);
    }

    public void userSelectedModeCombination(Structure structure, List<NMA> modes) {

        // 1. Create and set active combination
        replaceOrCreateModeListInActiveCombination(structure, modes, false, true);

        Set<Integer> selectedIndices = modes.stream().map(m -> m.getNumber() - 1).collect(Collectors.toSet());
        GUIState newState = getGuiStateByStruct(structure).withSelectedNmaListSelIndices(selectedIndices);
        setGuiStateByStruct(newState, structure);
    }

    public void userClearedSelection(Structure structure) {
        // Retrieve the current working range from the GUI state.
        List<NMA> currentRange = getGuiStateByStruct(structure).getNmaListSel();

        // Check if we have enough modes to form a combination.
        if (currentRange == null || currentRange.size() < 2) {
            // Not enough items to form a valid combination.
            // Instead, clear any active combination (and active mode if needed).
            removeActiveCombination(structure, true);
            removeModeInActiveModeStructMap(structure, false);

            // Update the GUI state to show that nothing is selected.
            GUIState newState = getGuiStateByStruct(structure)
                    .withSelectedNmaListSelIndices(new HashSet<>());
            setGuiStateByStruct(newState, structure);

            return;
        }

        // If we have a valid current range (at least two modes), create the combination.
        NMACombination newCombination = new NMACombination(
                generateNMACombinationId(),
                structure,
                new LinkedHashSet<>(currentRange),
                Color.MAGENTA
        );
        // Setting an active combination clears out any active mode.
        setActiveCombinationByStruct(structure, newCombination, true, false);

        // Update the GUI state to indicate no visually selected indices.
        GUIState newState = getGuiStateByStruct(structure)
                .withSelectedNmaListSelIndices(new HashSet<>());
        setGuiStateByStruct(newState, structure);
    }

    /**
     * Called when a single normal mode is selected from the testListSel (full
     * list) Uses the actual testList index rather than mode.getNumber()-1.
     */
    public void userSelectedSingleModeFromTestList(Structure structure, NMA mode, int testListIndex) {
        // Setting an active mode clears any combination.
        setActiveModeByStruct(structure, mode, true);
        // Update GUI state for testListSel using the test list index.
        GUIState newState = getGuiStateByStruct(structure)
                .withSelectedTestListSelIndices(Collections.singleton(testListIndex));
        setGuiStateByStruct(newState, structure);
    }

    /**
     * Called when a combination is selected from testListSel. The selection is
     * taken directly from the testListSel indices.
     */
    public void userSelectedModeCombinationFromTestList(Structure structure, List<NMA> modes, Set<Integer> testListIndices) {
        // Create or update the active combination.
        replaceOrCreateModeListInActiveCombination(structure, modes, false, true);
        GUIState newState = getGuiStateByStruct(structure)
                .withSelectedTestListSelIndices(testListIndices);
        setGuiStateByStruct(newState, structure);
    }

    public void updateSliderRange(Structure structure, int lower, int upper) {
        setModeRangeSliderValue(structure, lower, upper); // Existing method, presumably
        GUIState updatedState = getGuiStateByStruct(structure).withModeRangeSliderValues(lower, upper);
        setGuiStateByStruct(updatedState, structure); // And existing method
    }

    public void updateActiveModeOrCombinationFromSlider(Structure structure, List<NMA> nmasInRange) {
        if (nmasInRange.isEmpty()) {
            removeActiveCombination(structure, true);
            removeModeInActiveModeStructMap(structure, true);
        } else if (nmasInRange.size() == 1) {
            setActiveModeByStruct(structure, nmasInRange.get(0), true);
            removeActiveCombination(structure, false);
        } else {
            NMACombination newCombination = new NMACombination(
                    generateNMACombinationId(),
                    structure,
                    new LinkedHashSet<>(nmasInRange), Color.MAGENTA);
            setActiveCombinationByStruct(structure, newCombination, true, false);
        }
    }

    /**
     * Synchronizes the fluctuation top component (ad-hoc) slider with the main
     * slider values. In comparative mode, this forces the active combination on
     * all active structures.
     */
    public void syncFluctuationTopComponent(int lower, int upper) {
        // In comparative mode, update all active structures:
        if (isComparativeModeFlucts) {
            // Get the selected structure, if any
            Structure selectedStruct = getSelectedStructure();

            // Check if the selected structure has a discontinuous combination
            boolean hasDiscontinuousSelection = selectedStruct != null
                    && getActiveCombinationByStruct(selectedStruct) != null
                    && isDiscontinuousCombinationNmaSet(getActiveCombinationByStruct(selectedStruct).getNmaSet());

            // If we have a discontinuous combination, don't force the slider span on all structures
            if (hasDiscontinuousSelection) {
                // Instead, propagate the actual combination to all structures
                propagateDiscontinuousCombination(selectedStruct);
                return;
            }

            // Proceed with normal slider synchronization for continuous ranges
            List<Structure> nmaFluctuationResults = structureController.getStructures().stream()
                    .filter(s -> hasFluctuations(s))
                    .collect(Collectors.toList());

            if (nmaFluctuationResults != null) {
                for (Structure s : nmaFluctuationResults) {
                    setModeRangeSliderComparativeFluctsValue(s, lower, upper);
                }

                FluctuationTopComponent fluctTop = (FluctuationTopComponent) WindowManager.getDefault().findTopComponent(FluctuationTopComponent.UNIQUE_NAME);
                if (fluctTop != null && fluctTop.isOpened()) {
                    fluctTop.syncComparativeSliderFromMain(lower, upper);
                }
            }
        }
    }

    public boolean hasFluctuationData(Structure structure) {
        // Example: correlation map is non-null & non-empty
        return getFluctMapByStruct(structure) != null
                && !getFluctMapByStruct(structure).isEmpty();
    }

    /**
     * Find the current global combination that's being applied to all
     * structures in comparative mode.
     *
     * @return The NMACombination being applied globally, or null if none exists
     */
    public NMACombination findGlobalComparativeCombination() {
        if (!isComparativeModeFlucts()) {
            return null;
        }

        // Get all structures with fluctuation data
        List<Structure> structuresWithData = structureController.getStructures().stream()
                .filter(this::hasFluctuationData)
                .collect(Collectors.toList());

        if (structuresWithData.isEmpty()) {
            return null;
        }

        // If the structures don't have the same combination, we need to determine the "most representative" one
        Map<String, Integer> combinationCounts = new HashMap<>();
        Map<String, NMACombination> combinationMap = new HashMap<>();

        // Count occurrences of each unique combination signature
        for (Structure struct : structuresWithData) {
            NMACombination combination = getActiveCombinationByStruct(struct);
            if (combination != null && !combination.getNmaSet().isEmpty()) {
                // Create a signature string that uniquely identifies the mode numbers in this combination
                List<Integer> modeNumbers = combination.getNmaSet().stream()
                        .map(NMA::getNumber)
                        .sorted()
                        .collect(Collectors.toList());
                String signature = modeNumbers.toString();

                // Count this signature
                combinationCounts.put(signature, combinationCounts.getOrDefault(signature, 0) + 1);
                combinationMap.put(signature, combination);
            }
        }

        // No combinations found
        if (combinationMap.isEmpty()) {
            return null;
        }

        // Find the most common combination
        String mostCommonSignature = combinationCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);

        if (mostCommonSignature != null) {
            return combinationMap.get(mostCommonSignature);
        }

        // Fallback: Just use the first valid combination we find
        for (Structure struct : structuresWithData) {
            NMACombination combination = getActiveCombinationByStruct(struct);
            if (combination != null && !combination.getNmaSet().isEmpty()) {
                return combination;
            }
        }

        return null;
    }

    public void propagateDiscontinuousCombination(Structure sourceStruct) {
        if (sourceStruct == null || !isComparativeModeFlucts) {
            return;
        }

        NMACombination sourceComb = getActiveCombinationByStruct(sourceStruct);
        if (sourceComb == null) {
            return;
        }

        // Get all structures with fluctuation data
        List<Structure> targetsWithFlucts = structureController.getStructures().stream()
                .filter(s -> s != sourceStruct && hasFluctuations(s))
                .collect(Collectors.toList());

        // For each target structure, create a similar combination with its own modes
        for (Structure targetStruct : targetsWithFlucts) {
            // Get corresponding modes from the target structure
            List<NMA> sourceNMAs = new ArrayList<>(sourceComb.getNmaSet());
            List<NMA> targetNMAs = new ArrayList<>();

            for (NMA sourceNMA : sourceNMAs) {
                // Find the equivalent mode by number in the target structure
                Optional<NMA> matchingNMA = getAllModesForAllAvailableModeList(targetStruct).stream()
                        .filter(nma -> nma.getNumber() == sourceNMA.getNumber())
                        .findFirst();

                if (matchingNMA.isPresent()) {
                    targetNMAs.add(matchingNMA.get());
                }
            }

            // Only create a combination if we found matching modes
            if (!targetNMAs.isEmpty()) {
                if (targetNMAs.size() == 1) {
                    // Single mode
                    setActiveModeByStruct(targetStruct, targetNMAs.get(0), false);
                } else {
                    // Multi-mode combination
                    NMACombination newComb = new NMACombination(
                            generateNMACombinationId(),
                            targetStruct,
                            new LinkedHashSet<>(targetNMAs),
                            Color.CYAN
                    );
                    setActiveCombinationByStruct(targetStruct, newComb, false, false);
                }
            }
        }

        // Update the UI in the FluctuationTopComponent
        FluctuationTopComponent fluctTop = (FluctuationTopComponent) WindowManager.getDefault().findTopComponent(FluctuationTopComponent.UNIQUE_NAME);
        if (fluctTop != null && fluctTop.isOpened()) {
            fluctTop.refreshWithoutSliderUpdate();
        }
    }

    public List<NMA> getAllModesForAllAvailableModeList(Structure structure) {
        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);
        List<NMA> tempNMAList = new ArrayList<>();
        if (nmaResult.isPresent()) {
            tempNMAList = nmaResult.get().getNMAs().getNMAList()
                    .stream()
                    .filter(NMA.class::isInstance)
                    .filter(p -> p.getNumber() > 5)
                    .map(NMA.class::cast)
                    .collect(Collectors.toList());
        }
        return tempNMAList;
    }

    public Map<Structure, LinkedHashSet<Residue>> getFilteredResiduesCorrMatrixByStructMap() {
        return filteredResiduesCorrMatrixByStructMap;
    }

    public void setFilteredResiduesCorrMatrixByStructMap(Structure structure, LinkedHashSet<Residue> residueSet) {
        this.filteredResiduesCorrMatrixByStructMap.put(structure, residueSet);
    }

    public void deselectRemovedActiveSphereResidues(double sphereId) {
        Double sphereIdDouble = sphereId;
        GlobalSelection toRemove = null;
        for (GlobalSelection globalSel : selectionController.getSelections()) {
            if (globalSel.getAtoms().containsAll(getSphereAtomMap().get(getActiveTunnelByStruct(previousStructure)
                    .getTunnelSnapshotById(getActiveInitialTunnelSnapshotIdByTunnel(getActiveTunnelByStruct(previousStructure))).getSphere(sphereIdDouble.intValue())))
                    && globalSel.getName().contains(String.valueOf(sphereId))) {
                toRemove = globalSel;
            }
        }
        selectionController.removeSelection(toRemove);
    }

    public static float invSqrt(float x) {
        float xhalf = 0.5f * x;
        int i = Float.floatToIntBits(x);
        i = 0x5f3759df - (i >> 1);
        x = Float.intBitsToFloat(i);
        x *= (1.5f - xhalf * x * x);
        return x;
    }

    public static List<Vector3f> _mass_weight_normalize_vector(NMA mode) {
        assert (mode.getIsVibrational() == true) : String.format("mode %s is not Vibrational", mode.toString());
        List<Vector3f> returnVecList = new ArrayList<>();
        float mwDotProduct = (float) Math.sqrt(massWeightedDotProduct(mode, mode));
        mode.getVibrationalArrayList().forEach((vec) -> {
            returnVecList.add(new Vector3f(vec.x / mwDotProduct, vec.y / mwDotProduct, vec.z / mwDotProduct));
        });
        return returnVecList;
    }

    public static Vector3f _mass_weight_normalize_vector(NMA mode, Atom atom, Vector3f vec) {
        assert (mode.getIsVibrational() == true) : String.format("mode %s is not Vibrational", mode.toString());
        float mwDotProduct = (float) Math.sqrt(massWeightedDotProduct(mode, atom, vec, vec));
        return new Vector3f(vec.x / mwDotProduct, vec.y / mwDotProduct, vec.z / mwDotProduct);
    }

//    public static List<Vector3f> _mass_weight_normalize_vector(NMA mode, List<Vector3f> combVecList) {
//        assert (mode.getIsVibrational() == true) : String.format("mode %s is not Vibrational", mode.toString());
//        float mwDotProduct = (float) Math.sqrt(massWeightedDotProduct(mode, combVecList, combVecList));
//        Math.s //        return new Vector3f(vec.x / mwDotProduct, vec.y / mwDotProduct, vec.z / mwDotProduct);
//                List
//        <Vector3f > mwCombVecList = new ArrayList<>();
//        combVecList.forEach((vec) -> {
//            mwCombVecList.add(new Vector3f(vec.x / mwDotProduct, vec.y / mwDotProduct, vec.z / mwDotProduct));
//        });
//        return mwCombVecList;
//    }
    public static HashMap<Atom, Vector3f> _mass_weight_normalize_vector(NMA mode, HashMap<Atom, Vector3f> combVecMap, Boolean isMode) {
        assert (mode.getIsVibrational() == true) : String.format("mode %s is not Vibrational", mode.toString());
        float mwDotProduct = (float) Math.sqrt(massWeightedDotProduct(mode, combVecMap, combVecMap, isMode));
//        return new Vector3f(vec.x / mwDotProduct, vec.y / mwDotProduct, vec.z / mwDotProduct);
        HashMap<Atom, Vector3f> mwCombVecMap = new HashMap<>();
        for (Entry<Atom, Vector3f> entry : combVecMap.entrySet()) {
            mwCombVecMap.put(entry.getKey(), new Vector3f(entry.getValue().x / mwDotProduct, entry.getValue().y / mwDotProduct, entry.getValue().z / mwDotProduct));
        }
        return mwCombVecMap;
    }

    public static float massWeightedDotProduct(NMA mode1, List<Vector3f> vecList) {
        assert (mode1.getIsVibrational() == true) : String.format("mode %s is not Vibrational", mode1.toString());
        float returnFloat = 0f;
        List<Vector3f> returnVecList;
        returnVecList = mode1.getVibrationalArrayList().stream()
                .flatMap(s1 -> vecList.stream().map(s2 -> new Vector3f(s1.x * s2.x, s1.y * s2.y, s1.z * s2.z)))
                .collect(Collectors.toList());
        returnVecList = returnVecList.stream()
                .flatMap((Vector3f s1) -> {
                    return mode1.getNmas().getResidueMassList().stream()
                            .map(s2 -> new Vector3f(s1.x * s2.floatValue(), s1.y * s2.floatValue(), s1.z * s2.floatValue()));
                })
                .collect(Collectors.toList());
        for (Vector3f test : returnVecList) {
            returnFloat += test.x + test.y + test.z;
        }
        return returnFloat;
    }

    public static float massWeightedDotProduct(NMA mode, Atom atom, Vector3f vec1, Vector3f vec2) {
        assert (mode.getIsVibrational() == true) : String.format("mode %s is not Vibrational", mode.toString());
        float returnFloat = 0f;
        List<Float> massList = mode.getNmas().getResidueMassList().stream().map(Double::floatValue).collect(Collectors.toList());
        Float mass = massList.get(atom.getResidue().getId());
        returnFloat = (vec1.x * vec2.x * mass) + (vec1.y * vec2.y * mass) + (vec1.z * vec2.z * mass);
        return returnFloat;
    }

    public static float massWeightedDotProduct(NMA mode1, NMA mode2) {
        assert (mode1.getIsVibrational() == true) : String.format("mode %s is not Vibrational", mode1.toString());
        assert (mode2.getIsVibrational() == true) : String.format("mode %s is not Vibrational", mode2.toString());
        List<Vector3f> returnVecList;
        returnVecList = mode1.getVibrationalArrayList().stream()
                .flatMap(s1 -> mode2.getVibrationalArrayList().stream().map(s2 -> new Vector3f(s1.x * s2.x, s1.y * s2.y, s1.z * s2.z)))
                .collect(Collectors.toList());
        returnVecList = returnVecList.stream()
                .flatMap((Vector3f s1) -> {
                    return mode1.getNmas().getResidueMassList().stream()
                            .map(s2 -> new Vector3f(s1.x * s2.floatValue(), s1.y * s2.floatValue(), s1.z * s2.floatValue()));
                })
                .collect(Collectors.toList());
        float returnFloat = 0f;
        for (Vector3f test : returnVecList) {
            returnFloat += test.x + test.y + test.z;
        }
        return returnFloat;
    }

    public static float massWeightedDotProduct(NMA mode, List<Vector3f> mode1, List<Vector3f> mode2) {
        float returnFloat = 0f;
        List<Float> massList = mode.getNmas().getResidueMassList().stream().map(Double::floatValue).collect(Collectors.toList());
        Iterator<Vector3f> it1 = mode1.iterator();
        Iterator<Vector3f> it2 = mode2.iterator();
        Iterator<Float> it3 = massList.iterator();
        while (it1.hasNext() && it2.hasNext() && it3.hasNext()) {
            returnFloat += (it1.next().x * it2.next().x * it3.next()) + (it1.next().y * it2.next().y * it3.next()) + (it1.next().z * it2.next().z * it3.next());
        }
        return returnFloat;
    }

    public static float massWeightedDotProduct(NMA mode, HashMap<Atom, Vector3f> mode1, HashMap<Atom, Vector3f> mode2, Boolean isMode) {
        assert (mode1.size() == mode2.size()) : String.format("NOT SAME SIZE");
        List<Float> massList = mode.getNmas().getResidueMassList().stream().map(Double::floatValue).collect(Collectors.toList());
        float sum = 0;
        for (Atom atom : mode1.keySet()) {
            if (atom.getResidue().isAminoAcid()) {
                if (isMode) {
                    if (atom.isAlphaCarbon()) {
                        sum += (mode1.get(atom).x * mode2.get(atom).x * massList.get(atom.getResidue().getId()))
                                + (mode1.get(atom).y * mode2.get(atom).y * massList.get(atom.getResidue().getId()))
                                + (mode1.get(atom).z * mode2.get(atom).z * massList.get(atom.getResidue().getId()));
                    }
                } else {
                    sum += (mode1.get(atom).x * mode2.get(atom).x * massList.get(atom.getResidue().getId()))
                            + (mode1.get(atom).y * mode2.get(atom).y * massList.get(atom.getResidue().getId()))
                            + (mode1.get(atom).z * mode2.get(atom).z * massList.get(atom.getResidue().getId()));
                }
            }
        }
        return sum;
    }

//    public static float massWeightedDotProduct(NMA mode, HashMap<Atom, Vector3f> mode1, HashMap<Atom, Vector3f> mode2) {
//        float returnFloat = 0f;
//        HashMap<Atom, Vector3f> tempMap = new HashMap<>();
//        List<Float> massList = getNMAsByNMA(mode).getResidueMassList().stream().map(Double::floatValue).collect(Collectors.toList());
////        assert (Sets.intersection(mode1.keySet(), mode2.keySet()).isEmpty() == false) : "No common atom keys between the 2 maps";
////        for (Atom key : Stream.concat(mode1.keySet().stream(),mode2.keySet().stream()).collect(Collectors.toSet())) {
////        for (Atom key : Sets.intersection(mode1.keySet(), mode2.keySet())) {
//        if (mode1.size() < mode2.size()) {
//            tempMap = mode1;
//        } else if (mode2.size() < mode1.size()) {
//            tempMap = mode2;
//        } else if (mode1.size() == mode2.size()) {
//            tempMap = mode1;
//        }
//        for (Atom key : tempMap.keySet()) {
//            // these could be null, if the maps don't share the same keys
//            Vector3f val1 = mode1.get(key);
//            Vector3f val2 = mode2.get(key);
//            Float mass = massList.get(key.getResidue().getId());
//            returnFloat += (val1.x * val2.x * mass) + (val1.y * val2.y * mass) + (val1.z * val2.z * mass);
//        }
//        return returnFloat;
//    }
    public static double[][] TransformListVector3fTo2DArray(List<Vector3f> listVector3f) {
        double[][] outputArray = new double[listVector3f.size()][3];
        for (int i = 0; i < listVector3f.size(); i++) {
            Vector3f vec = new Vector3f(listVector3f.get(i));
            outputArray[i][0] = vec.x;
            outputArray[i][1] = vec.y;
            outputArray[i][2] = vec.z;
        }
        return outputArray;
    }

    public static double[][] TransformListAtomTo2DArray(List<Atom> listAtom, int snapshotId) {
        double[][] outputArray = new double[listAtom.size()][3];
        for (int i = 0; i < listAtom.size(); i++) {
            Vector3f vec = new Vector3f(listAtom.get(i)
                    .getPosition(snapshotId));
            outputArray[i][0] = vec.x;
            outputArray[i][1] = vec.y;
            outputArray[i][2] = vec.z;
        }
        return outputArray;
    }

    public static double[][] TransformArrayVector3fTo2DArray(Vector3f[] vectorArray) {
        double[][] outputArray = new double[vectorArray.length][3];
        for (int i = 0; i < vectorArray.length; i++) {
            Vector3f vec = new Vector3f(vectorArray[i]);
            outputArray[i][0] = vec.x;
            outputArray[i][1] = vec.y;
            outputArray[i][2] = vec.z;
        }
        return outputArray;
    }

    public static Vector3f[] Transform2DArrayToArrayVector3f(double[][] vectorArray) {
        Vector3f[] outputArray = new Vector3f[vectorArray.length];
        for (int i = 0; i < vectorArray.length; i++) {
            Vector3f vec = new Vector3f((float) vectorArray[i][0], (float) vectorArray[i][1], (float) vectorArray[i][2]);
            outputArray[i] = vec;
        }
        return outputArray;
    }

    public static Vector3f SumOfVectorProductMass(Vector3f[] coordsB, int nbOfAtoms, double[] massOfAtoms) {
        Vector3f[] tempResultA = new Vector3f[nbOfAtoms];
        Vector3f tempVecSumResultA = new Vector3f();
        for (int i = 0; i < nbOfAtoms; i++) {
            Vector3f tempVec = new Vector3f(coordsB[i]);
            tempVec.scale((float) massOfAtoms[i]);
            tempResultA[i] = tempVec;
        }
        for (Vector3f vec : tempResultA) {
            tempVecSumResultA.add(vec);
        }

        return tempVecSumResultA;
    }

    public static Vector3f SumOf2DArrayProductMass(double[][] coordsA, int nbOfAtoms, double[] massOfAtoms) {
        Vector3f[] tempResultA = new Vector3f[nbOfAtoms];
        Vector3f tempVecSumResultA = new Vector3f();
        for (int i = 0; i < nbOfAtoms; i++) {
            double[] tempArray = coordsA[i];
            for (int j = 0; j < tempArray.length; j++) {
                tempArray[j] = tempArray[j] * ((float) massOfAtoms[i]);
            }
            tempResultA[i] = new Vector3f();
            tempResultA[i].x = (float) tempArray[0];
            tempResultA[i].y = (float) tempArray[1];
            tempResultA[i].z = (float) tempArray[2];
        }
        for (Vector3f vec : tempResultA) {
            tempVecSumResultA.add(vec);
        }

        return tempVecSumResultA;
    }

    public static double[][] Multiply1D2Darrays(double[] array1, double[][] array2) {
        double[][] array2Mod = new double[array2.length][array2[0].length];
        for (int i = 0; i < array1.length; i++) {
            double mul = array1[i];
            for (int j = 0; j < array2[i].length; j++) {
                array2Mod[i][j] = array2[i][j] * mul;
            }
        }
        return array2Mod;
    }

    @Override
    public void structureAdded(StructureEvent event) {
        Structure structure = event.getStructure();
        int currentKeyframe = structure.getCurrentKeyframe();

        // Update selected structure
        if (getSelectedStructure() == null) {
            setPreviousStructure(structure);
        }

        // Update listMissingMap
        List<Integer> serials = structure.getAtoms().stream()
                .mapToInt(Atom::getSerialNumber)
                .boxed()
                .collect(Collectors.toList());

        List<Integer> missingSerials = IntStream.range(0, serials.size() - 1)
                .flatMap(i -> IntStream.range(serials.get(i) + 1, serials.get(i + 1)))
                .boxed()
                .collect(Collectors.toList());

        listMissingMap.put(structure, missingSerials);

        // Init the lower and upper values of the Mode Range Slider (in case NMATopComponent is not opened)
        if (getModeRangeSliderValue(structure) == null) {
            setModeRangeSliderValue(structure, 7, 33);
        }

        // Update correlation maps
        isCorrelationFilteredMapByStruct.put(structure, false);
        isCorrelationResetMapByStruct.put(structure, false);

        // Update structAlternateMap
        boolean hasAlternateAtoms = structure.getAllAtoms().size() != structure.getAtoms().size();
        isStructAlternateMap.put(structure, hasAlternateAtoms);

        // Initialize Voronoi maps
        HashMap<Structure, List<Vector4f>> spheresMap = new HashMap<>();
        spheresMap.put(structure, new ArrayList<>());
        voronoiSpheresSnapMap.put(currentKeyframe, spheresMap);

        voronoiColorMap.put(structure, new ArrayList<>());

        HashMap<Structure, List<com.caversoft.color.Color>> colorMap = new HashMap<>();
        colorMap.put(structure, new ArrayList<>());
        voronoiSphereColorMap.put(currentKeyframe, colorMap);

        structureWithShortestResidueSeq = null;
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        // clear last structure if needed
        if (e.getStructure() == getPreviousStructure()) {
            setPreviousStructure(null);
        }
        removeFromModeDataMapsByStruct(e.getStructure());
        removeFromStructureDataMapsByStruct(e.getStructure());
        structureWithShortestResidueSeq = null;
    }

    public void removeFromStructureDataMapsByStruct(Structure struct) {
        activeInitialStructureSnapshotIdMapByStruct.keySet().removeIf(k -> k.equals(struct));

        listMissingMap.keySet().removeIf(k -> k.equals(struct));
        isStructAlternateMap.keySet().removeIf(k -> k.equals(struct));
        isCorrelationFilteredMapByStruct.keySet().removeIf(k -> k.equals(struct));
        isCorrelationResetMapByStruct.keySet().removeIf(k -> k.equals(struct));
        activeTunnelResultStructSetMap.keySet().removeIf(k -> k.equals(struct));
        posInitTunnelMapByTunnel.keySet().removeIf(k -> k.equals(getActiveTunnelByStruct(struct)));
        posInitMapByStruct.keySet().removeIf(k -> k.equals(struct));

        precomputedCorrelationDatasetByStruct.keySet().removeIf(k -> {
            return k.getStructure().equals(struct);
        });
        corrMapByStruct.keySet().removeIf(k -> k.getStructure().equals(struct));
        corrListNegMapByStruct.keySet().removeIf(k -> k.getStructure().equals(struct));
        corrListPosMapByStruct.keySet().removeIf(k -> k.getStructure().equals(struct));

        activeTunnelByStruct.keySet().removeIf(k -> k.equals(struct));
        filteredResiduesCorrMatrixByStructMap.keySet().removeIf(k -> k.equals(struct));

        datasetCorrelationNMAResultMap.values().removeIf(v -> v.getStructure().equals(struct));

        correlationStickBooleanStructMap.keySet().removeIf(k -> k.equals(struct));
        isCorrelationStickEnabledStructMap.keySet().removeIf(k -> k.equals(struct));
        fluctuationBooleanStructMap.keySet().removeIf(k -> k.equals(struct));
        if (vectorFieldBooleanStructMap != null && !vectorFieldBooleanStructMap.isEmpty()
                && !vectorFieldBooleanStructMap.containsKey(null)) {
            vectorFieldBooleanStructMap.keySet().removeIf(k -> k.equals(struct));
        }
        isCorrelationFilteredMapByStruct.keySet().removeIf(k -> k.equals(struct));
        isCorrelationResetMapByStruct.keySet().removeIf(k -> k.equals(struct));

        myMassValuesMapByStruct.keySet().removeIf(k -> k.equals(struct));
        sphereResidueMapByStruct.keySet().removeIf(k -> k.equals(struct));
        voronoiColorMap.keySet().removeIf(k -> k.equals(struct));
        tempComputedForChainListByStruct.keySet().removeIf(k -> k.equals(struct));
        if (selPropChartMapByStruct != null && !selPropChartMapByStruct.isEmpty()
                && !selPropChartMapByStruct.containsKey(null)) {
            selPropChartMapByStruct.keySet().removeIf(k -> k.equals(struct));
        }
        if (selPropChartCombinedMapByStruct != null && !selPropChartCombinedMapByStruct.isEmpty()
                && !selPropChartCombinedMapByStruct.containsKey(null)) {
            selPropChartCombinedMapByStruct.keySet().removeIf(k -> k.equals(struct));
        }
        activeChainListByStruct.keySet().removeIf(k -> k.equals(struct));
        activeChainFluctuationsListByStruct.keySet().removeIf(k -> k.equals(struct));
        activeChainCompSelListByStruct.keySet().removeIf(k -> k.equals(struct));
        activeSelectedChainCompSelListIndicesByStruct.keySet().removeIf(k -> k.equals(struct));
        activeNmaListSelMapByStruct.keySet().removeIf(k -> k.equals(struct));
        nmaListSelIndexMapByStruct.keySet().removeIf(k -> k.equals(struct));
        sequenceIdComputedForChainMapByStruct.keySet().removeIf(k -> k.equals(struct));

        fluctuationsComputationComplete.keySet().removeIf(k -> k.equals(struct));

        files.keySet().removeIf(k -> k.equals(struct));
        precomputedDatasets.keySet().removeIf(k -> k.equals(struct));
        nmaCombinationMapByStruct.keySet().removeIf(k -> k.equals(struct));

        latestCompletedNMAResultMap.keySet().removeIf(k -> k.equals(struct));
    }

    public void removeFromModeDataMapsByStruct(Structure struct) {
        precomputedDatasets.keySet().removeIf(k -> k.equals(struct));
        if (getActiveModeByStruct(struct) != null) {
            activeModeFileStructMap.keySet().removeIf(k -> k.getValue().equals(getActiveModeByStruct(struct).getNmas().getModesFile()));
        }
        Optional<ModeExploration> latestModeExplSingle = getLatestModeExploration(struct, false);
        if (latestModeExplSingle != null && latestModeExplSingle.isPresent()) {
            tunnelPrecomputedDatasets.keySet().removeIf(k -> k.equals(getTunnelChartResult(latestModeExplSingle.get())));
        }
        Optional<ModeExploration> latestModeExplCombine = getLatestModeExploration(struct, true);
        if (latestModeExplCombine != null && latestModeExplCombine.isPresent()) {
            combinationPrecomputedDatasets.keySet().removeIf(k -> k.equals(getTunnelChartResult(latestModeExplCombine.get())));
        }
        activeModeStructMap.keySet().removeIf(k -> k.equals(struct));
        getActiveCombinationStructMap().keySet().removeIf(k -> k.equals(struct));
        activeModeTrajectoryStructSetMap.keySet().removeIf(k -> k.equals(struct));

        // activeModeExplorationStructSetMap.keySet().removeIf(k -> k.equals(struct));
        singleModeExplorationByStruct.keySet().removeIf(k -> k.equals(struct));
        combinedModeExplorationByStruct.keySet().removeIf(k -> k.equals(struct));

        selTunnelChartMapByStruct.keySet().removeIf(k -> k.equals(struct));

        nmasMapByStruct.keySet().removeIf(k -> k.equals(struct));
        nmaCombinationsMapByStruct.keySet().removeIf(k -> k.equals(struct));

        fluctMapByStruct.keySet().removeIf(k -> {
            if (k != null) {
                return k.equals(struct);
            } else {
                return true;
            }
        });
        fluctMapAllByStruct.keySet().removeIf(k -> k.equals(struct));
        corrMapByStruct.keySet().removeIf(k -> k.getStructure().equals(struct));

        returnSortedMapSingleModeByStruct.keySet().removeIf(k -> k.equals(struct));
        returnSortedMapByStruct.keySet().removeIf(k -> k.equals(struct));
        nmaCombinationMapByStruct.keySet().removeIf(k -> k.equals(struct));

        activeNMAResultStructPromiseSetMap.keySet().removeIf(k -> k.equals(struct));

        guiStateMapByStruct.keySet().removeIf(k -> k.equals(struct));
        previousGuiStateMapByStruct.keySet().removeIf(k -> k.equals(struct));

        nmasMapByStruct.keySet().removeIf(k -> k.equals(struct));
        nmaCombinationsMapByStruct.keySet().removeIf(k -> k.equals(struct));

        fluctuationComputationsByStruct.keySet().removeIf(k -> k.equals(struct));
        fluctuationComputationStates.keySet().removeIf(k -> k.equals(struct));
        normalModeComputationStates.keySet().removeIf(k -> k.equals(struct));
        structureProcessingFutures.keySet().removeIf(k -> k.equals(struct));

        activeTrajectoryModes.keySet().removeIf(k -> k.equals(struct));
    }

    public HashSet<Structure> getSelectedStructuresFromFirst() {
        if (structureController != null) {
            if (structureController.getActiveStructureCount() == 0) {
                return null;
            }
            return structureController.getActiveStructures();
        } else {
            return Lookup.getDefault().lookup(StructureController.class
            ).getActiveDataItems();
        }
    }

    @Override
    public void structureChanged(StructureEvent e) {
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        if (structures.size() != 1) {
            LOG_NMA.debug("Multiple structures added or no structures added. Clearing datasets.");
            clearAllDatasets();
            return;
        }

        Structure structure = getSelectedStructure();
        if (structure == null) {
            LOG_NMA.warn("No structure selected. Clearing datasets.");
            clearAllDatasets();
            return;
        }

        LOG_NMA.debug("Processing active structure added: " + structure.getName());

        initializeGuiState(structure);
        processStructureDatasets(structure);
        updateCharts();
    }

    private void initializeGuiState(Structure structure) {
        if (!guiStateMapByStruct.containsKey(structure)) {
            guiStateMapByStruct.put(structure, new GUIState());
            LOG_NMA.debug("Initialized GUI state for structure: " + structure.getName());
        }
    }

    private void processStructureDatasets(Structure structure) {
        Tunnel activeTunnel = getActiveTunnelByStruct(structure);
        Optional<ModeExploration> activeModeExploration = getLatestModeExploration(structure, false);
        Optional<ModeExploration> activeModeExplorationCombine = getLatestModeExploration(structure, true);

        if (activeTunnel != null && activeModeExploration.isPresent()) {
            processSingleNMADataset(structure, activeModeExploration.get());
            processCombineNMADataset(structure, activeModeExplorationCombine);
        } else {
            LOG_NMA.debug("No active tunnel or mode exploration found for structure: " + structure.getName());
            clearAllDatasets();
        }
    }

    private void processSingleNMADataset(Structure structure, ModeExploration modeExploration) {
        TunnelChartResult chartResult = getTunnelChartResult(modeExploration);
        if (chartResult != null) {
            setDataset(NMADataType.NMA, tunnelPrecomputedDatasets.get(chartResult));
            fireActiveNMACombinationsChangedEvent(structure, getActiveCombinationByStruct(structure), false);
            LOG_NMA.debug("Set NMA dataset for structure: " + structure.getName());
        } else {
            clearDataset(NMADataType.NMA);
            LOG_NMA.debug("Cleared NMA dataset for structure: " + structure.getName());
        }
    }

    private void processCombineNMADataset(Structure structure, Optional<ModeExploration> modeExplorationCombine) {
        if (!combinationPrecomputedDatasets.isEmpty() && modeExplorationCombine.isPresent()) {
            TunnelChartResult chartResult = getTunnelChartResult(modeExplorationCombine.get());
            setDataset(NMADataType.COMBINE, combinationPrecomputedDatasets.get(chartResult));
            LOG_NMA.debug("Set COMBINE dataset for structure: " + structure.getName());
        } else {
            clearDataset(NMADataType.COMBINE);
            LOG_NMA.debug("Cleared COMBINE dataset for structure: " + structure.getName());
        }
    }

    private void updateCharts() {
        updateChartIfValid(NMADataType.NMA);
        updateChartIfValid(NMADataType.COMBINE);
    }

    private void updateChartIfValid(NMADataType dataType) {
        IDataset dataset = getDataset(dataType);
        if (dataset != null && !dataset.isEmpty()) {
            SwingUtilities.invokeLater(() -> {
                try {
                    dataset.repaintJFreeChart();
                    LOG_NMA.info(dataType + " Chart repainted successfully");
                } catch (Exception e) {
                    LOG_NMA.error("Error repainting " + dataType + " Chart", e);
                }
            });
        } else {
            LOG_NMA.debug(dataType + " dataset is null or empty. Skipping chart update.");
        }
    }

    private void clearAllDatasets() {
        clearDataset(NMADataType.NMA);
        clearDataset(NMADataType.COMBINE);
        LOG_NMA.debug("All datasets cleared");
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        if (structures.size() == 1) {
            setPreviousStructure(structures.get(0));
        }

        clearDataset(NMADataType.NMA);
        clearDataset(NMADataType.COMBINE);
    }

    public Structure getSelectedStructure() {
        if (structureController.getActiveDataItemsCount() == 1) {
            return structureController.getFirstActiveDataItem();
        }
        return null;
    }

    public Boolean wereMultipleActiveStructure() {
        return wereMultipleActiveStructure;
    }

    public void setWereMultipleActiveStructure(Boolean bool) {
        wereMultipleActiveStructure = bool;
    }

    public HashMap<NMA, HashMap<Residue, Double>> getFluctMapByStruct(Structure struct) {
        if (fluctMapByStruct.get(struct) == null) {
            HashMap<NMA, HashMap<Residue, Double>> outputFluctMap = new HashMap<>();
            fluctMapByStruct.put(struct, outputFluctMap);
        }
        return fluctMapByStruct.get(struct);
    }

    public HashMap<Structure, HashMap<NMA, HashMap<Residue, Double>>> getFluctMapByStruct() {
        return fluctMapByStruct;
    }

    public HashMap<Residue, Double> getFluctMapAllByStruct(Structure struct) {
        if (fluctMapAllByStruct.get(struct) == null) {
            HashMap<Residue, Double> outputFluctMap = new HashMap<>();
            fluctMapAllByStruct.put(struct, outputFluctMap);
        }
        return fluctMapAllByStruct.get(struct);
    }

    public double getFluctuationByStruct(Structure struct, Residue residue) {
        if (getTempComputedForChainListByStruct(struct) == null
                || !getLatestCompletedNMAResultByStructure(struct).isPresent()) {
            return 0;
        }

        if (residue == null || !residue.isAminoAcid() || residue.isSolvent()) {
            return 0;
        }

        List<Chain> activeChains = new ArrayList<>(struct.getChains(new HashSet(getTempComputedForChainListByStruct(struct))));
        if (activeChains == null || !activeChains.contains(residue.getChain())) {
            return 0;
        }

        HashMap<NMA, HashMap<Residue, Double>> fluctMap = getFluctMapByStruct(struct);
        if (fluctMap == null) {
            return 0;
        }

        NMA activeMode = getActiveModeByStruct(struct);
        if (activeMode != null && fluctMap.containsKey(activeMode)) {
            Double d = fluctMap.get(activeMode).get(residue);
            return d != null ? d : 0;
        }

        NMACombination activeCombination = getActiveCombinationByStruct(struct);
        if (activeCombination != null && fluctMap.keySet().containsAll(activeCombination.getNmaSet())) {
            return activeCombination.getNmaSet().stream()
                    .filter(nma -> fluctMap.get(nma) != null)
                    .mapToDouble(nma -> fluctMap.get(nma).getOrDefault(residue, 0.0))
                    .sum();
        }

        Map<Residue, Double> allFluctMap = getFluctMapAllByStruct(struct);
        if (allFluctMap != null && !allFluctMap.isEmpty()) {
            return allFluctMap.getOrDefault(residue, 0.0);
        }

        return 0;
    }

    public Map<NMAsCorrelationChartResult, List<Float>> getCorrListPosMap() {
        return corrListPosMapByStruct;
    }

    public Map<NMAsCorrelationChartResult, List<Float>> getCorrListNegMap() {
        return corrListNegMapByStruct;
    }

    private float getCorrelationPercentile(List<Float> N, float percent) {
        if (N != null && !N.isEmpty()) {
            int index = (int) Math.ceil(((double) percent) * (double) N.size());
            return N.get(index - 1);
        }

        return 0.0f;
    }

    public float getCorrelationThresholdPos(Structure struct) {
        if (struct != null) {
            Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(struct);
            if (nmaResult.isPresent()) {
                return getCorrelationPercentile(corrListPosMapByStruct.get(getNMAsCorrelationChartResult(nmaResult.get().getNMAs(), struct)), correlationThresholdPos);
            }
        }
        return 0f;
    }

    public float getCorrelationThresholdNeg(Structure struct) {
        if (struct != null) {
            Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(struct);
            if (nmaResult.isPresent()) {
                return getCorrelationPercentile(corrListNegMapByStruct.get(getNMAsCorrelationChartResult(nmaResult.get().getNMAs(), struct)), correlationThresholdNeg);
            }
        }
        return 0f;
    }

    public float getCorrelationThresholdPos() {
        // Add percentile handling based on the slider value
        Structure struct = getSelectedStructure();
        if (struct != null) {
            Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(struct);
            if (nmaResult.isPresent()) {
                return getCorrelationPercentile(corrListPosMapByStruct.get(getNMAsCorrelationChartResult(nmaResult.get().getNMAs(), struct)), correlationThresholdPos);
            }
        }
        return 0f;
    }

    public float getCorrelationThresholdNeg() {
        // Add percentile handling based on the slider value
        Structure struct = getSelectedStructure();
        if (struct != null) {
            Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(struct);
            if (nmaResult.isPresent()) {
                return getCorrelationPercentile(corrListNegMapByStruct.get(getNMAsCorrelationChartResult(nmaResult.get().getNMAs(), struct)), correlationThresholdNeg);
            }
        }
        return 0f;
    }

    public float getCorrelationThresholdNegSetVariable() {
        return this.correlationThresholdNeg;
    }

    public float getCorrelationThresholdPosSetVariable() {
        return this.correlationThresholdPos;
    }

    public void setCorrelationThresholdPos(float threshold) {
        this.correlationThresholdPos = threshold;

        getSpecificListeners(NMACorrelationListener.class
        ).stream().forEach((listener) -> {
            listener.onCorrelationThresholdChanged();
        });

    }

    public void setCorrelationThresholdNeg(float threshold) {
        this.correlationThresholdNeg = threshold;
        getSpecificListeners(NMACorrelationListener.class
        ).stream().forEach((listener) -> {
            listener.onCorrelationThresholdChanged();
        });
    }

    public Map<NMAsCorrelationChartResult, Map<Residue, Map<Residue, Double>>> getCorrMap() {
        return corrMapByStruct;
    }

    public Map<Residue, Map<Residue, Double>> getCorrMapByStruct(Structure struct) {
        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(struct);
        if (nmaResult.isPresent()) {
            NMAsCorrelationChartResult activeNMAsCorrChartRes = getNMAsCorrelationChartResult(nmaResult.get().getNMAs(), struct);
            return corrMapByStruct.get(activeNMAsCorrChartRes);
        } else {
            return new HashMap<Residue, Map<Residue, Double>>();
        }
    }

    public double getCorrelation(Structure struct, Residue residue1, Residue residue2) {
        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(struct);
        if (struct != null && nmaResult.isPresent()) {
            NMAsCorrelationChartResult activeNMAsCorrChartRes = getNMAsCorrelationChartResult(nmaResult.get().getNMAs(), struct);
            if (activeNMAsCorrChartRes != null && corrMapByStruct.get(activeNMAsCorrChartRes) != null) {
                if (corrMapByStruct.get(activeNMAsCorrChartRes).containsKey(residue1) && corrMapByStruct.get(activeNMAsCorrChartRes).get(residue1).containsKey(residue2)) {
                    return corrMapByStruct.get(activeNMAsCorrChartRes).get(residue1).get(residue2);
                }
                // checks the reverse order in case we would not store the values in both directions (which we do now)
                if (corrMapByStruct.get(activeNMAsCorrChartRes).containsKey(residue2) && corrMapByStruct.get(activeNMAsCorrChartRes).get(residue2).containsKey(residue1)) {
                    return corrMapByStruct.get(activeNMAsCorrChartRes).get(residue2).get(residue1);
                }
            }
        }
        return 0d;
    }

    public HashMap<Integer, HashMap<Structure, List<Vector4f>>> getVoronoiSpheresSnapMap() {
        return voronoiSpheresSnapMap;
    }

    public void setEmptyVoronoiSpheresSnapMap() {
        voronoiSpheresSnapMap = new HashMap<Integer, HashMap<Structure, List<Vector4f>>>();
    }

    public HashMap<Structure, List<com.caversoft.color.Color>> getVoronoiColorMap() {
        return voronoiColorMap;
    }

    public HashMap<Structure, List<com.caversoft.color.Color>> getVoronoiSphereColorMap(Integer snapId) {
        return voronoiSphereColorMap.get(snapId);
    }

    public void setVoronoiSphereColorMap(HashMap<Structure, List<com.caversoft.color.Color>> voronoiSphereColorMap, Integer snapId) {
        for (Entry<Structure, List<com.caversoft.color.Color>> entry : voronoiSphereColorMap.entrySet()) {
            this.voronoiSphereColorMap.get(snapId).put(entry.getKey(), entry.getValue());
        }
    }

    public HashMap<Integer, HashMap<Integer, Vector4f>> getSelectedVdSphereMap() {
        return selectedVdSphereMap;
    }

    public HashMap<Integer, List<Integer>> getSelectedVdEdgeListMap() {
        return selectedVdEdgeListMap;
    }

    public HashMap<Integer, List<Integer>> getSelectedActualNodeListMap() {
        return selectedActualNodeListMap;
    }

    public HashMap<Integer, List<Integer>> getBadActualNodeListMap() {
        return badActualNodeListMap;
    }

    public ArrayList<Atom> getCompSphereAtomList() {
        return compSphereAtomList;
    }

    public void clearVoronoiBuffers() {
        getSpecificListeners(NMAVoronoiListener.class
        ).stream().forEach((listener) -> {
            listener.onVoronoiDiagramComputed();
        });
    }

    public void clearSpheres(Structure structure, Integer snapId) {
        voronoiSpheresSnapMap.get(snapId).get(structure).clear();
    }

    /**
     * Processes NMA results, exports them, and handles directory operations.
     *
     * @param nmaResults The collection of NMAResult objects.
     * @param tmpNMADataDir The temporary NMA data directory.
     * @param workspaceController The workspace controller with a method to get
     * the temporary data folder.
     */
    public static Map<NMAResult, File> processNMAResults(Collection<NMAResult> nmaResults, File tmpNMADataDir, WorkspaceController workspaceController) {
        Map<NMAResult, File> nmaResultOutDirs = StreamEx.of(nmaResults)
                .mapToEntry(nr -> {
                    String structureName = nr.getStructure().getName();
                    File outDir = nr.getComputationDirectory();

                    if (outDir == null) {
                        outDir = new File(tmpNMADataDir, structureName);
                        outDir.mkdirs();

                        File outTempFile = new File(outDir, structureName + ".dat");

                        try {
                            NMAExport.exportNMAResult(nr, outTempFile);
                            System.out.println("Export successful. Data written to " + outTempFile.getAbsolutePath());
                        } catch (IOException e) {
                            System.err.println("Failed to write to file: " + e.getMessage());
                            return null;
                        }
                    }

                    Configuration cfg = Lookup.getDefault().lookup(Configuration.class
                    );
                    File caver3Dir = new File((String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR), Caver3.CAVER_3_DIR);

                    String outDirName = "out_" + new SimpleDateFormat("yyyyMMddHHmmss").format(new Date()) + "_" + structureName;
                    File tmpOutDir = FileOperations.safeSub(tmpNMADataDir, outDirName);
                    tmpOutDir.mkdirs();

                    try {
                        FileUtils.copyDirectory(outDir, tmpOutDir);
                        System.out.println("Directory COPY successful. Data written to " + tmpOutDir.getAbsolutePath());
                    } catch (IOException ex) {
                        LOG_NMA.error("Failed to save results for " + nr.getName() + " in structure " + structureName, ex);
                    }

                    return new File(caver3Dir, outDirName);
                }).toMap();

        if (!nmaResults.isEmpty()) {
            // ZIP temp CAVER 3 output dir if there were some data copied
            try {
                ZipUtils.zipFolder(workspaceController.getTempDataFolder(), tmpNMADataDir, false);
                System.out.println("Directory ZIP successful. Data written to " + tmpNMADataDir.getAbsolutePath());
            } catch (IOException e) {
                System.err.println("Failed to zip folder: " + e.getMessage());
            }
        }
        return nmaResultOutDirs;
    }

    private File saveAlignmentResults(Map.Entry<List<Structure>, MustangWrapper> mustangWrapperStructEntry) {
        // Generate saveable files for the alignments
        Map<List<Structure>, List<File>> fileAlignmentResultMap = new HashMap<>();
        String alignmentOutputBaseName = mustangWrapperStructEntry.getValue().getOutputFile().getName();
        File nmaDir = mustangWrapperStructEntry.getValue().getOutputFile().getParentFile();

        List<File> alignmentFiles = Arrays.asList(
                new File(nmaDir, alignmentOutputBaseName + ".afasta"),
                new File(nmaDir, alignmentOutputBaseName + ".pdb"),
                new File(nmaDir, alignmentOutputBaseName + ".rms_rot")
        );

        // TODO return the map somehow?
        fileAlignmentResultMap.put(mustangWrapperStructEntry.getKey(), alignmentFiles);

        Configuration cfg = Lookup.getDefault().lookup(Configuration.class
        );
        File caver3Dir = new File((String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR), Caver3.CAVER_3_DIR);

        // Create a unique directory name with timestamp
        String timestamp = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
        File outDir = new File(caver3Dir, "out_" + timestamp + "_testMustang");
        outDir.mkdirs();

        // Actually copy the alignment files from the NMA folder to the new timestamped directory
        for (File alignmentFile : alignmentFiles) {
            try {
                FileUtils.copyFileToDirectory(alignmentFile, outDir);
                System.out.println("File " + alignmentFile.getName() + " copied successfully to " + outDir.getAbsolutePath());
            } catch (IOException ex) {
                LOG_NMA.error("Failed to save results for ALIGNMENT file: " + alignmentFile.getName(), ex);
            }
        }

        return outDir;
    }

    public Map<Structure, Map.Entry<String, File>> makeNMAResultExportGlobalDir(File tmpNMADataDir) {

        Map<Structure, Map.Entry<String, File>> fileResultMap = new HashMap<>();

        structureController.getStructures().stream()
                .filter(s -> hasNMAResults(s))
                .forEach(s -> {
                    String outDirName = "out_" + new SimpleDateFormat("yyyyMMddHHmmss").format(new Date()) + "_" + s.getName();
                    File tmpOutDir = FileOperations.safeSub(tmpNMADataDir, outDirName);
                    tmpOutDir.mkdirs();
                    fileResultMap.put(s, new AbstractMap.SimpleEntry<>(outDirName, tmpOutDir));
                });

        return fileResultMap;
    }

    /**
     * Processes NMA and NMACorrelation results, exports them, and handles
     * directory operations with improved cross-platform compatibility.
     *
     * @param results The collection of NMAResultBase objects.
     * @param tmpNMADataDir The temporary NMA data directory.
     * @param returnedFileMap The map containing file mapping information.
     * @param workspaceController The workspace controller.
     * @param context The save context.
     * @return A map containing the results and their corresponding output
     * directories.
     */
    /**
     * Enhanced version of processNMAResultsGeneric with improved directory
     * structure and proper path handling.
     */
    public <T extends NMAResultBase> Map<T, File> processNMAResultsGeneric(
            Collection<T> results,
            File tmpNMADataDir,
            Map<Structure, Map.Entry<String, File>> returnedFileMap,
            WorkspaceController workspaceController,
            SaveContext context,
            String sharedTimestamp) {

        Map<T, File> resultOutDirs = new HashMap<>();
        String timestamp = sharedTimestamp;

        // Track files to be included in the final zip
        Set<File> filesToInclude = new HashSet<>();

        for (T result : results) {
            Structure structure = result.getStructure();
            String structureName = structure.getName();

            // Always use a clean, sanitized name for filesystem operations
            String cleanStructureName = PathSanitizer.sanitizeWorkspaceFilename(structureName);

            // Create a temporary directory for this result
            File outDir = result.getComputationDirectory();
            if (outDir == null) {
                // Create a flat directory structure with the cleaned structure name
                outDir = new File(tmpNMADataDir, cleanStructureName);
                if (!outDir.exists()) {
                    outDir.mkdirs();
                }

                // Export the data to the appropriate file
                File dataFile = null;
                try {
                    if (result instanceof NMAResult) {
                        dataFile = new File(outDir, cleanStructureName + "_nma.dat");
                        NMAExport.exportNMAResult((NMAResult) result, dataFile);
                    } else if (result instanceof NMACorrelationResult) {
                        dataFile = new File(outDir, cleanStructureName + "_corr.dat");
                        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);
                        if (nmaResult.isPresent()) {
                            CorrelationsExport.saveCorrelationData(
                                    structure,
                                    dataFile.getAbsolutePath(),
                                    getPrecomputedCorrelationDatasetByStruct(nmaResult.get().getNMAs(), structure),
                                    this
                            );
                        }
                    } else if (result instanceof SingleNMAChartResult) {
                        dataFile = new File(outDir, cleanStructureName + "_single-nma.dat");
                        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);
                        if (nmaResult.isPresent()) {
                            ModeExploration modeExpl = getOrCreateModeExploration(structure, false);
                            TunnelChartResult tunnelChartResultFromModeExpl = getTunnelChartResult(modeExpl);
                            SingleNMAChartExport.saveSingleNMAChart(
                                    dataFile.getAbsolutePath(),
                                    getTunnelPrecomputedDataset(tunnelChartResultFromModeExpl),
                                    ""
                            );
                        }
                    } else if (result instanceof CombineNMAChartResult) {
                        dataFile = new File(outDir, cleanStructureName + "_combine-nma.dat");
                        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);
                        if (nmaResult.isPresent()) {
                            ModeExploration modeExpl = getOrCreateModeExploration(structure, true);
                            TunnelChartResult tunnelChartResultFromModeExpl = getTunnelChartResult(modeExpl);
                            CombineNMAChartExport.saveCombineNMAChart(
                                    dataFile.getAbsolutePath(),
                                    getCombinationPrecomputedDataset(tunnelChartResultFromModeExpl),
                                    ""
                            );
                        }
                    }

                    if (dataFile != null && dataFile.exists()) {
                        LOG_NMA.info("Export successful. Data written to " + dataFile.getAbsolutePath());
                        filesToInclude.add(dataFile);
                    }
                } catch (IOException e) {
                    LOG_NMA.error("Failed to write to file: " + e.getMessage(), e);
                    continue;
                }
            }

            // Get caver3 directory path properly
            Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
            String caverHomeStr = (String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
            File caver3Dir = new File(caverHomeStr, Caver3.CAVER_3_DIR);

            // Create a simplified final output directory structure
            // Format: structureName_timestamp 
            File finalOutDir = new File(caver3Dir, cleanStructureName + "_" + timestamp);
            if (!finalOutDir.exists()) {
                finalOutDir.mkdirs();
            }

            // Copy data files to the final output directory
            try {
                // Copy only data files with proper naming
                for (String fileType : new String[]{"nma", "corr", "single-nma", "combine-nma"}) {
                    File sourceFile = new File(outDir, cleanStructureName + "_" + fileType + ".dat");
                    if (sourceFile.exists()) {
                        File targetFile = new File(finalOutDir, cleanStructureName + "_" + fileType + ".dat");
                        Files.copy(sourceFile.toPath(), targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        LOG_NMA.info("Copied file: " + sourceFile.getAbsolutePath() + " -> " + targetFile.getAbsolutePath());

                        // Add this target file to our tracking for documentation
                        filesToInclude.add(targetFile);
                    }
                }
            } catch (IOException e) {
                LOG_NMA.error("Failed to copy files for " + structure.getName() + ": " + e.getMessage(), e);
            }

            // Store the output directory for this result
            resultOutDirs.put(result, finalOutDir);
            LOG_NMA.info("Set final output directory: " + finalOutDir.getAbsolutePath());
        }

        // Only zip temp data dir if there were actual files created
        if (!filesToInclude.isEmpty()) {
            try {
                // Create a single zip file for the workspace data
                File zipFile = new File(workspaceController.getTempDataFolder(), "nma_data_" + timestamp + ".zip");

                // Use a targeted approach to zip only necessary files
                ZipUtils.zipFiles(zipFile, tmpNMADataDir.getParentFile(), filesToInclude);

                LOG_NMA.info("Files successfully zipped to: " + zipFile.getAbsolutePath());
            } catch (IOException e) {
                LOG_NMA.error("Failed to zip workspace data: " + e.getMessage(), e);
            }
        }

        return resultOutDirs;
    }

    public Set<Structure> getStructuresWithComputedCorrelations() {
        return structureController.getStructures().stream()
                .filter(s -> hasCorrelations(s))
                .collect(Collectors.toSet());
    }

    /**
     * Update to the NMAController.save() method to use the cross-platform
     * workspace components. This code should be integrated with the existing
     * save method.
     */
    @Override
    public Object save(SaveContext context) throws Exception {
        // Initialize the cross-platform workspace manager
        CrossPlatformWorkspaceManager workspaceManager = CrossPlatformWorkspaceManager.getInstance();

        // Generate a single timestamp for all processing
        String sharedTimestamp = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());

        // NMAs
        StorableNMAResultsAndActiveModes storableNMAResultsAndActiveModes = new StorableNMAResultsAndActiveModes();

        // Get all the NMAResults
        // starts from the NMAResult instead of structure(s). 1--1 relationship
        Set<NMAResult> nmaResults = structureController.getStructures().stream()
                .filter(s -> hasNMAResults(s))
                .map(s -> getLatestCompletedNMAResultByStructure(s).get())
                .collect(Collectors.toSet());

        // Get all the Correlations results
        Set<NMACorrelationResult> nmaCorrelationResults = getStructuresWithComputedCorrelations().stream()
                .map(s -> {
                    NMACorrelationResult newCorrRes = new NMACorrelationResult(generateNMACorrelationResultId(), s);
                    newCorrRes.setCorrMapByStructFromCorrRes(getCorrMapByStruct(s));
                    return newCorrRes;
                })
                .collect(Collectors.toSet());

        // Get all the FluctuationResults -- Placeholder here, only used for computing directory of structural alignment
        Set<NMAFluctuationResult> nmaFluctuationResults = structureController.getStructures().stream()
                .filter(s -> hasFluctuations(s))
                .map(s -> {
                    NMAFluctuationResult newFluctRes = new NMAFluctuationResult(generateNMAFluctuationResultId(), s);
                    return newFluctRes;
                })
                .collect(Collectors.toSet());

        // Get all the SingleNMAChart results
        Set<SingleNMAChartResult> singleNMAChartResults = structureController.getStructures().stream()
                .filter(s -> {
                    // Get the ModeExploration from the TopComponent settings
                    ModeExploration modeExpl = getOrCreateModeExploration(s, false);
                    if (hasNMAResults(s) && modeExpl != null) {
                        TunnelChartResult tunnelChartResultFromModeExpl = getTunnelChartResult(modeExpl);

                        return tunnelPrecomputedDatasets.keySet().contains(tunnelChartResultFromModeExpl);
                    }
                    return false;
                })
                .map(s -> {
                    SingleNMAChartResult newCorrRes = new SingleNMAChartResult(generateSingleNMAChartResultId(), s);
                    return newCorrRes;
                })
                .collect(Collectors.toSet());

        // Get all the CombineNMAChart results
        Set<CombineNMAChartResult> combineNMAChartResults = structureController.getStructures().stream()
                .filter(s -> {
                    // Get the ModeExploration from the TopComponent settings
                    ModeExploration modeExpl = getOrCreateModeExploration(s, true);
                    if (hasNMAResults(s) && modeExpl != null) {
                        TunnelChartResult tunnelChartResultFromModeExpl = getTunnelChartResult(modeExpl);

                        return combinationPrecomputedDatasets.keySet().contains(tunnelChartResultFromModeExpl);
                    }
                    return false;
                })
                .map(s -> {
                    CombineNMAChartResult newCorrRes = new CombineNMAChartResult(generateCombineNMAChartResultId(), s);
                    return newCorrRes;
                })
                .collect(Collectors.toSet());

        // Generate savable files of NMAResults and Corelations
        File tmpNMADataDir = workspaceController.createTempDirectory("data");

        Map<Structure, Map.Entry<String, File>> returnedFileMap = makeNMAResultExportGlobalDir(tmpNMADataDir);

        // Generate saveable files for the alignments
        Map.Entry<List<Structure>, MustangWrapper> mustangWrapperStructEntry = getMustangWrapperMapByStructList();
        if (mustangWrapperStructEntry != null && !mustangWrapperStructEntry.getKey().isEmpty()) {
            File alignmentResultsDir = saveAlignmentResults(mustangWrapperStructEntry);
            storableNMAResultsAndActiveModes.structureAlignmentComputationDirectory = alignmentResultsDir;
        }

        // Pass the shared timestamp to all calls
        Map<NMAResult, File> nmaResultOutDirs = processNMAResultsGeneric(nmaResults, tmpNMADataDir, returnedFileMap, workspaceController, context, sharedTimestamp);
        Map<NMACorrelationResult, File> nmaCorrelationResultOutDirs = processNMAResultsGeneric(nmaCorrelationResults, tmpNMADataDir, returnedFileMap, workspaceController, context, sharedTimestamp);
        Map<SingleNMAChartResult, File> singleNMAChartResultOutDirs = processNMAResultsGeneric(singleNMAChartResults, tmpNMADataDir, returnedFileMap, workspaceController, context, sharedTimestamp);
        Map<CombineNMAChartResult, File> combineNMAChartResultOutDirs = processNMAResultsGeneric(combineNMAChartResults, tmpNMADataDir, returnedFileMap, workspaceController, context, sharedTimestamp);

        // ========= Fluctuations ==============================================
        storableNMAResultsAndActiveModes.fluctuations = new HashMap<>();
        for (Structure structure : structureController.getStructures()) {
            StorableStructure storableStructure = context.getStorable(structure, StorableStructure.class);

            if (!nmaFluctuationResults.isEmpty() && nmaFluctuationResults.stream().anyMatch(n -> n.getStructure().equals(structure))) {
                StorableFluctuations storableFluctuations = new StorableFluctuations();

                storableFluctuations.toggleFluctuationsButtonState = getFluctuationBooleanStructMap().getOrDefault(structure, false);
                storableFluctuations.comparativeToggleButtonState = isComparativeModeFlucts();
                storableFluctuations.structuralAlignmentToggleButtonState = isStructuralAlignmentToggle();

                storableNMAResultsAndActiveModes.fluctuations.put(storableStructure, storableFluctuations);
            }
        }

        // ================= Structure index list ==============================
        storableNMAResultsAndActiveModes.structureListIndices = new HashMap<>();
        List<Structure> structureList = structureController.getStructures();
        for (Structure structure : structureList) {
            StorableStructure storableStructure = context.getStorable(structure, StorableStructure.class);
            storableNMAResultsAndActiveModes.structureListIndices.put(structureList.indexOf(structure), storableStructure);
        }

        // ================= NMAResult =========================================
        storableNMAResultsAndActiveModes.nmaResults = new HashMap<>();
        storableNMAResultsAndActiveModes.correlations = new HashMap<>();
        storableNMAResultsAndActiveModes.nmaCharts = new HashMap<>();
        storableNMAResultsAndActiveModes.combineNmaCharts = new HashMap<>();
        storableNMAResultsAndActiveModes.activeStorableModes = new HashMap<>();
        storableNMAResultsAndActiveModes.activeStorableCombinations = new HashMap<>();
        storableNMAResultsAndActiveModes.activeStorableNmaListSelContents = new HashMap<>();
        storableNMAResultsAndActiveModes.nmaTrajectories = new HashMap<>();

        for (Map.Entry<Structure, NMAResult> structureNMAResults : getAllLatestCompletedNMAResults().entrySet()) {
            // get storable structure previously saved by LoaderController
            Structure structure = structureNMAResults.getKey();
            StorableStructure storableStructure = context.getStorable(structure, StorableStructure.class);

            NMAResult nr = structureNMAResults.getValue();

            // Use cross-platform workspace manager to prepare result for saving
            StorableNMAResult snr = (StorableNMAResult) workspaceManager.prepareForSave(structure, nr);

            // update the computation directory if not already set
            if (nr.getComputationDirectory() == null) {
                snr.computationDirectory = nmaResultOutDirs.get(nr);

                // Also create a relative path for better cross-platform support
                if (snr.computationDirectory != null) {
                    // Use the enhanced createRelativePath method
                    snr.createRelativePath(snr.computationDirectory);
                }
            }

            // Slider NMA range
            if (getModeRangeSliderValue(structure) != null) {
                Map.Entry<Integer, Integer> modeRangeEntry = getModeRangeSliderValue(structure);
                snr.sliderNmaRangeMin = modeRangeEntry.getKey();
                snr.sliderNmaRangeMax = modeRangeEntry.getValue();
            }

            // add storable to context
            context.addStorable(nr, snr);

            storableNMAResultsAndActiveModes.nmaResults.put(storableStructure, snr);

            // save active nmaListSel contents
            Boolean persistStorableNMA = Boolean.valueOf(
                    nmaConfiguration.getParameter("PERSIST_STORABLE_NMA").toString());
            if (persistStorableNMA) {
                List<NMA> activeNmaListSelContent = getActiveNmaListSelMapByStruct(structure);
                if (activeNmaListSelContent != null && !activeNmaListSelContent.isEmpty()) {
                    List<StorableNMA> storableNmaListSel = new ArrayList<>();
                    for (NMA mode : activeNmaListSelContent) {
                        StorableNMA storableNma = new StorableNMA(mode.getNumber(), mode, null);
                        storableNmaListSel.add(storableNma);
                    }
                    storableNMAResultsAndActiveModes.activeStorableNmaListSelContents.put(storableStructure, storableNmaListSel);
                }
            }

            // save activeDataItems modes
            if (getActiveModeByStruct(structure) != null) {
                NMA activeMode = getActiveModeByStruct(structure);
                StorableNMA storableNma = new StorableNMA(activeMode.getNumber(), activeMode, null);
                storableNMAResultsAndActiveModes.activeStorableModes.put(storableStructure, storableNma);
            } else if (getActiveCombinationByStruct(structure) != null) {
                StorableNMACombination storableNMACombination = new StorableNMACombination(getActiveCombinationByStruct(structure));
                storableNMAResultsAndActiveModes.activeStorableCombinations.put(storableStructure, storableNMACombination);
            }

            // ================== Correlations =================================
            StorableCorrelations storableCorrelations = new StorableCorrelations();

            Map<Structure, NMACorrelationResult> nmaCorrelationResultMap = getAllNMACorrelationResults(nmaCorrelationResults);

            if (!nmaCorrelationResultMap.isEmpty()) {
                storableCorrelations.computationDirectory = nmaCorrelationResultOutDirs.get(nmaCorrelationResultMap.get(structure));

                // Add relative path information for better cross-platform support
                if (storableCorrelations.computationDirectory != null) {
                    storableCorrelations.createRelativePath(storableCorrelations.computationDirectory);
                    LOG_NMA.info("Created relative path for correlations of " + structure.getName()
                            + ": " + storableCorrelations.relativeComputationPath);
                }
            }

            storableCorrelations.correlationThresholdNeg = getCorrelationThresholdNegSetVariable();
            storableCorrelations.correlationThresholdPos = getCorrelationThresholdPosSetVariable();
            storableCorrelations.correlationStrategyButton1State = getCorrelationStickBooleanStructMap().getOrDefault(structure, false);
            storableCorrelations.correlationFilterDistanceSelectionSlider = getCorrelationFilterDistanceSelectionSlider();
            storableCorrelations.matrixSelectionFilterJButtonState = isMatrixSelectionFilterJButtonState();

            storableNMAResultsAndActiveModes.correlations.put(storableStructure, storableCorrelations);

            //=========== SingleNMA Chart ======================================
            StorableNMAChart storableNMAChart = new StorableNMAChart();

            Tunnel activeTunnel = getActiveTunnelByStruct(structure);

            // Get the currently active tunnel as a StorableTunnel.
            StorableTunnel storableActiveTunnel = context.getStorable(activeTunnel, StorableTunnel.class
            );

            //-------------------------------------------------------------------------
            if (activeTunnel != null) {
                // Set storable chart data
                storableNMAChart.structure = storableStructure;

                // Get the ModeExploration from the TopComponent settings
                ModeExploration modeExpl = getOrCreateModeExploration(structure, false);
                TunnelChartResult tunnelChartResultFromModeExpl = getTunnelChartResult(modeExpl);

                if (tunnelPrecomputedDatasets.containsKey(tunnelChartResultFromModeExpl)) {
                    storableNMAChart.activeTunnel = Optional.of(storableActiveTunnel);
                }

                // Stores all precomputed tunnels and their respective datasets.
                Map<StorableTunnel, StorableDataset> datasets = new HashMap<>();
                tunnelPrecomputedDatasets.keySet().forEach((tunnelChartResult) -> {

                    //========== StorableDataset ===============================
                    StorableTunnel storableTunnel = context.getStorable(tunnelChartResult.getTunnel(), StorableTunnel.class
                    );

                    NMADataset nmaDataset = tunnelPrecomputedDatasets.get(tunnelChartResult);

                    StorableDataset storableDataset = new StorableDataset(nmaDataset, context);
                    datasets.put(storableTunnel, storableDataset);

                    // add to save context
                    context.addStorable(nmaDataset, storableDataset);
                });
                storableNMAChart.datasets = datasets;

                //========= StorableNMAChart File Save =========================
                if (tunnelPrecomputedDatasets.containsKey(tunnelChartResultFromModeExpl)) {

                    Map<Structure, SingleNMAChartResult> singleNmaChartResultMap = getAllSingleNMAChartResults(singleNMAChartResults);

                    storableNMAChart.computationDirectory = singleNMAChartResultOutDirs.get(singleNmaChartResultMap.get(structure));
                }

                // ======== SingleNMATopComponent ==============================
                storableNMAChart.nmaSlider = getTrajectoryAmplitudeSliderValue();

                storableNMAChart.amplitudeSlider = getAmplitude2SliderValue();

                storableNMAChart.chartComboBoxString = getSelGenericPropByStruct(structure).toString();

                storableNMAChart.colorByAverageOverlapCheckBoxState = getColoringByAverageOverlap();

                storableNMAChart.sortByAverageOverlapCheckBoxState = getSortingByAverageOverlap();

                storableNMAChart.sortingJToggleButtonState = getSorting();

                // Stores the cursors. TODO currently support just for one
                /*cursors.keySet().forEach((cursor) -> {
        storableSettings.cursorPosition = cursor.getValue();
        });*/
                storableNMAResultsAndActiveModes.nmaCharts.put(storableStructure, storableNMAChart);
            }

            //=========== CombineNMA Chart ======================================
            StorableCombineNMAChart storableCombineNMAChart = new StorableCombineNMAChart();

            //-------------------------------------------------------------------------
            if (activeTunnel != null) {
                // Set storable chart data
                storableCombineNMAChart.structure = storableStructure;

                // Be careful: true is boolean for COMBINE chart
                // Get the ModeExploration from the TopComponent settings
                ModeExploration modeExpl = getOrCreateModeExploration(structure, true);
                TunnelChartResult tunnelChartResultFromModeExpl = getTunnelChartResult(modeExpl);

                if (combinationPrecomputedDatasets.containsKey(tunnelChartResultFromModeExpl)) {
                    storableCombineNMAChart.activeTunnel = Optional.of(storableActiveTunnel);
                }

                // Stores all precomputed tunnels and their respective datasets.
                Map<StorableTunnel, StorableDataset> datasets = new HashMap<>();
                combinationPrecomputedDatasets.keySet().forEach((tunnelChartResult) -> {

                    //========== StorableDataset ===============================
                    StorableTunnel storableTunnel = context.getStorable(tunnelChartResult.getTunnel(), StorableTunnel.class
                    );

                    NMADataset nmaDataset = combinationPrecomputedDatasets.get(tunnelChartResult);

                    StorableDataset storableDataset = new StorableDataset(nmaDataset, context);
                    datasets.put(storableTunnel, storableDataset);

                    // add to save context
                    context.addStorable(nmaDataset, storableDataset);
                });
                storableCombineNMAChart.datasets = datasets;

                //========= StorableNMAChart File Save =========================
                if (combinationPrecomputedDatasets.containsKey(tunnelChartResultFromModeExpl)) {

                    Map<Structure, CombineNMAChartResult> combineNMAChartResultMap = getAllCombineNMAChartResults(combineNMAChartResults);

                    storableCombineNMAChart.computationDirectory = combineNMAChartResultOutDirs.get(combineNMAChartResultMap.get(structure));
                }

                // ======== CombineNMATopComponent =============================
                storableCombineNMAChart.chartComboBoxString = getSelGenericPropCombinedByStruct(structure).toString();

                storableCombineNMAChart.amplitude = getAmplitude2SliderValue();

                // Stores the cursors. TODO currently support just for one
                /*cursors.keySet().forEach((cursor) -> {
                storableSettings.cursorPosition = cursor.getValue();
                });*/
                storableNMAResultsAndActiveModes.combineNmaCharts.put(storableStructure, storableCombineNMAChart);
            }

            // ======== Process and save trajectories ==========================
            // ======== SAFEGUARDING ===========================================
            LOG_NMA.info("Processing trajectories for saving");
            // Skip structures without computed trajectories
            if (structure.getSnapshotCount() <= 1) {
                continue;
            }

            // Get storable structure
            if (storableStructure == null) {
                LOG_NMA.warn("Could not get StorableStructure for " + structure.getName() + ", skipping trajectory");
                continue;
            }

            // Get trajectory information from structure
            int snapshotCount = structure.getSnapshotCount();

            // Get ModeTrajectory for this structure
            ModeTrajectory modeTraj = getTopCompModeTrajectory(structure);
            if (modeTraj == null) {
                LOG_NMA.warn("No ModeTrajectory found for " + structure.getName() + ", skipping trajectory");
                continue;
            }

            // Make sure the dynamic trajectory is not playing at saving time
            DynamicsController.getDefault().setStructure(structure);
            DynamicsController.getDefault().stop();

            // Get base source file pattern
            String sourcePattern = "";
            if (!structure.getSources().isEmpty()) {
                sourcePattern = structure.getSources().get(0).getAbsolutePath();
            }

            // Get initial snapshot ID
            int initialSnapshotId = getActiveInitialStructureSnapshotIdByStruct(structure);

            // Get active trajectory modes
            List<Integer> activeModes = getActiveTrajectoryModeNumbers(structure);
            if (activeModes == null) {
                activeModes = new ArrayList<>();
            }

            // Determine whether to persist full atom positions
            boolean persistPositions = shouldPersistAtomPositions(structure);

            // Get trajectory parameters
            float amplitude = modeTraj.getAmplitude();
            int trajRangeNegPos = modeTraj.getTrajRangeNegPos();

            // Create StorableTrajectory based on persistence strategy
            StorableNMATrajectory trajectory;
            if (persistPositions) {
                // Create with full atom positions
                trajectory = new StorableNMATrajectory(
                        amplitude,
                        trajRangeNegPos,
                        sourcePattern,
                        snapshotCount,
                        initialSnapshotId,
                        activeModes,
                        structure.getAtomPositions(),
                        shouldCompressTrajectory()
                );
            } else {
                // Create with minimal data for recomputation
                trajectory = new StorableNMATrajectory(
                        amplitude,
                        trajRangeNegPos,
                        sourcePattern,
                        snapshotCount,
                        initialSnapshotId,
                        activeModes
                );
            }

            // Add to trajectories map
            storableNMAResultsAndActiveModes.nmaTrajectories.put(storableStructure, trajectory);
            LOG_NMA.info("Saved trajectory for structure: " + structure.getName()
                    + (persistPositions ? " with full atom positions" : " for recomputation"));
        }

        return storableNMAResultsAndActiveModes;
    }

    /**
     * Memory-efficient version of applyTrajectoryData with enhanced
     * optimizations
     */
    private void applyTrajectoryDataBatchedOptimized(
            Structure structure,
            StorableNMATrajectory storableTrajectory,
            AdaptiveMemoryMonitor memoryMonitor,
            TrajectoryLoadStatus status) throws IOException {

        String structureName = structure.getName();
        LOG_NMA.info("Applying trajectory data with optimized batching for: " + structureName);

        // Decompress if necessary
        if (storableTrajectory.isCompressed) {
            LOG_NMA.info("Decompressing trajectory data");
            storableTrajectory.decompressAtomPositionsData();
        }

        try {
            int atomCount = structure.getAtomCount();
            int snapshotCount = storableTrajectory.snapshotCount;

            // Check for extremely large structure case
            if (atomCount > 100000 || snapshotCount > 1000) {
                if (!handleExtremelyLargeStructure(structure, storableTrajectory)) {
                    LOG_NMA.info("User chose to skip trajectory loading for large structure: " + structureName);
                    return;
                }
            }

            // Calculate initial batch size based on memory and structure size
            int initialBatchSize = memoryMonitor.calculateAdaptiveBatchSize(0);
            status.currentBatchSize = initialBatchSize;

            LOG_NMA.info("Processing " + snapshotCount + " snapshots with adaptive batching (initial size: "
                    + initialBatchSize + ")");

            // Create a FastAtomPositions to store trajectory data
            FastAtomPositions positions = new FastAtomPositions();

            // Track progress
            ProgressTracker tracker = new ProgressTracker(snapshotCount,
                    "Loading trajectory for " + structureName);

            // Process snapshots in batches with adaptive sizing
            int batchCount = 0;
            for (int batchStart = 0; batchStart < snapshotCount;) {
                // Check for cancellation
                if (status.isCancelled()) {
                    throw new CancellationException("Trajectory loading cancelled by user");
                }

                // Recalculate batch size based on memory usage and previous batches
                int currentBatchSize = memoryMonitor.calculateAdaptiveBatchSize(batchCount);

                // If memory pressure was detected, use the reduced size from status
                if (status.memoryPressureDetected) {
                    currentBatchSize = Math.min(currentBatchSize, status.currentBatchSize);
                }

                status.currentBatchSize = currentBatchSize;

                // Calculate batch boundaries
                int batchEnd = Math.min(batchStart + currentBatchSize, snapshotCount);
                LOG_NMA.debug("Processing batch " + batchCount + " (" + batchStart + " to " + (batchEnd - 1)
                        + ") with size " + currentBatchSize);

                // Process the batch
                for (int i = batchStart; i < batchEnd; i++) {
                    try {
                        List<Vector3f> snapshot = convertSerializableSnapshot(
                                storableTrajectory.atomPositionsData.get(i));
                        positions.addSnapshot(snapshot);

                        // Update progress every 5 snapshots or on last snapshot
                        if (i % 5 == 0 || i == batchEnd - 1) {
                            tracker.update(i + 1);
                            status.updateProgress(i + 1, snapshotCount);

                            // Report progress to UI periodically
                            if (i % 10 == 0 || i == batchEnd - 1) {
                                reportTrajectoryProgress(structure, i + 1, snapshotCount);
                            }
                        }
                    } catch (Exception e) {
                        LOG_NMA.warn("Error processing snapshot " + i + ", using interpolated data", e);

                        // Use interpolation for corrupted snapshots
                        if (positions.getSnapshotCount() > 0) {
                            positions.addSnapshot(new ArrayList<>(positions.getSnapshot(positions.getSnapshotCount() - 1)));
                        } else {
                            // Create empty snapshot as placeholder
                            List<Vector3f> emptySnapshot = new ArrayList<>(atomCount);
                            for (int j = 0; j < atomCount; j++) {
                                emptySnapshot.add(new Vector3f(0, 0, 0));
                            }
                            positions.addSnapshot(emptySnapshot);
                        }
                    }
                }

                // Move to next batch
                batchStart = batchEnd;
                batchCount++;

                // Check memory pressure after each batch
                if (memoryMonitor.isMemoryLow()) {
                    LOG_NMA.warn("Memory pressure detected after batch " + batchCount
                            + " - memory usage: " + String.format("%.1f%%", memoryMonitor.getCurrentMemoryUsage() * 100));
                    status.handleMemoryPressure();

                    // Request garbage collection and wait for it to complete
                    System.gc();
                    Thread.sleep(500);
                } else if (batchCount % 5 == 0) {
                    // Periodically request garbage collection
                    System.gc();
                }

                // Log progress information
                LOG_NMA.info("Batch " + batchCount + " complete: "
                        + String.format("%.1f%%", ((float) batchEnd / snapshotCount) * 100)
                        + " - Memory usage: "
                        + String.format("%.1f%%", memoryMonitor.getCurrentMemoryUsage() * 100));
            }

            // Update structure with loaded positions
            structure.setAtomPositions(positions);
            structure.setLastFrame(positions.getSnapshotCount() - 1);
            structure.setCurrentFrame(storableTrajectory.initialSnapshotId);

            LOG_NMA.info("Successfully applied trajectory data (" + positions.getSnapshotCount()
                    + " snapshots) to: " + structureName);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Trajectory loading was interrupted", e);
        }
    }

    /**
     * Helper method to convert a serializable snapshot to Vector3f list
     */
    private List<Vector3f> convertSerializableSnapshot(List<StorableNMATrajectory.SerializableVector3f> serializableSnapshot) {
        List<Vector3f> snapshot = new ArrayList<>(serializableSnapshot.size());

        for (StorableNMATrajectory.SerializableVector3f serVec : serializableSnapshot) {
            snapshot.add(serVec.toVector3f());
        }

        return snapshot;
    }

    /**
     * Computes a trajectory based on normal modes and parameters. This is used
     * when trajectory data wasn't persisted or needs to be recomputed.
     *
     * @param structure The structure to compute trajectory for
     * @param activeModes List of normal modes to use
     * @param amplitude Amplitude of the motion
     * @param trajRangeNegPos Number of snapshots in each direction (total =
     * 2*trajRangeNegPos + 1)
     * @return true if computation succeeded, false if aborted
     * @throws IOException If there's an error during computation
     * @throws IncompleteDataException If required data is missing
     * @throws InterruptedException If the process is interrupted
     */
    private boolean computeTrajectory(Structure structure, List<NMA> activeModes,
            float amplitude, int trajRangeNegPos)
            throws IOException, IncompleteDataException, InterruptedException {

        // Validate input parameters
        if (activeModes == null || activeModes.isEmpty()) {
            throw new IllegalArgumentException("Active modes cannot be null or empty");
        }

        LOG_NMA.info("Computing trajectory for structure: " + structure.getName()
                + " with " + activeModes.size() + " modes, amplitude: " + amplitude);

        if (amplitude <= 0) {
            throw new IllegalArgumentException("Amplitude must be positive");
        }

        if (trajRangeNegPos <= 0) {
            throw new IllegalArgumentException("Trajectory range must be positive");
        }

        // Make sure structure is ready for computation
        if (structure.getSnapshotCount() < 1) {
            throw new IncompleteDataException("Structure must have at least one snapshot");
        }

        // Get initial atom positions (snapshot 0)
        List<Vector3f> initialPositions = structure.getSnapshot(0);
        int atomCount = initialPositions.size();

        // Calculate total number of snapshots
        int totalSnapshots = 2 * trajRangeNegPos + 1;
        LOG_NMA.info("Creating trajectory with " + totalSnapshots + " snapshots");

        // Create atom positions storage
        FastAtomPositions atomPositions = new FastAtomPositions();
        atomPositions.addSnapshot(new ArrayList<>(initialPositions)); // Add initial snapshot (midpoint)

        // Calculate step size
        float step = amplitude / (float) trajRangeNegPos;

        // Use progress tracker for feedback
        ProgressTracker tracker = new ProgressTracker(totalSnapshots - 1,
                "Computing trajectory for " + structure.getName());

        // Pre-calculate mode vectors for each atom for performance
        Map<Atom, Map<NMA, Vector3f>> atomModeVectors = prepareAtomModeVectors(structure, activeModes);

        // Generate snapshots in positive direction
        for (int i = 1; i <= trajRangeNegPos; i++) {
            // Check for interruption
            if (Thread.currentThread().isInterrupted()) {
                LOG_NMA.warn("Trajectory computation interrupted");
                return false;
            }

            float currentAmplitude = i * step;
            List<Vector3f> deformedPositions = calculateDeformedPositionsParallel(
                    structure, activeModes, initialPositions, currentAmplitude, atomModeVectors);

            atomPositions.addSnapshot(deformedPositions);

            // Report progress
            tracker.update(i);
        }

        // Generate snapshots in negative direction
        for (int i = 1; i <= trajRangeNegPos; i++) {
            // Check for interruption
            if (Thread.currentThread().isInterrupted()) {
                LOG_NMA.warn("Trajectory computation interrupted");
                return false;
            }

            float currentAmplitude = -i * step;
            List<Vector3f> deformedPositions = calculateDeformedPositionsParallel(
                    structure, activeModes, initialPositions, currentAmplitude, atomModeVectors);

            atomPositions.addSnapshot(deformedPositions);

            // Report progress
            tracker.update(trajRangeNegPos + i);
        }

        // Set the computed positions and update structure properties
        structure.setAtomPositions(atomPositions);
        structure.setLastFrame(totalSnapshots - 1);
        structure.setCurrentFrame(trajRangeNegPos); // Middle frame is trajRangeNegPos

        // Notify controllers
        structureController.updateStructure(structure);

        LOG_NMA.info("Successfully computed trajectory for: " + structure.getName());
        return true;
    }

    /**
     * Pre-calculate mode vectors for each atom to optimize performance.
     */
    private Map<Atom, Map<NMA, Vector3f>> prepareAtomModeVectors(Structure structure, List<NMA> activeModes) {
        Map<Atom, Map<NMA, Vector3f>> atomModeVectors = new HashMap<>();

        for (Atom atom : structure.getAtoms()) {
            Map<NMA, Vector3f> modeVectors = new HashMap<>();
            for (NMA mode : activeModes) {
                Vector3f vector = mode.getModeAtomMap().get(atom);
                if (vector != null) {
                    modeVectors.put(mode, vector);
                }
            }
            atomModeVectors.put(atom, modeVectors);
        }

        return atomModeVectors;
    }

    /**
     * Optimized version of calculateDeformedPositions that uses parallel
     * streams for faster computation on multi-core systems.
     */
    private List<Vector3f> calculateDeformedPositionsParallel(
            Structure structure,
            List<NMA> activeModes,
            List<Vector3f> initialPositions,
            float amplitude,
            Map<Atom, Map<NMA, Vector3f>> atomModeVectors) {

        // Create a mapping from position index to atom for faster lookup
        Map<Integer, Atom> positionToAtom = new HashMap<>();
        for (int i = 0; i < structure.getAtomCount(); i++) {
            positionToAtom.put(i, structure.getAtom(i));
        }

        // Process positions in parallel using streams
        return IntStream.range(0, initialPositions.size())
                .parallel()
                .mapToObj(i -> {
                    Vector3f initial = initialPositions.get(i);
                    Vector3f deformed = new Vector3f(initial);

                    Atom atom = positionToAtom.get(i);
                    if (atom != null) {
                        Map<NMA, Vector3f> modeVectors = atomModeVectors.get(atom);
                        if (modeVectors != null) {
                            for (NMA mode : activeModes) {
                                Vector3f modeVector = modeVectors.get(mode);
                                if (modeVector != null) {
                                    Vector3f contribution = new Vector3f(modeVector);
                                    contribution.scale(amplitude);
                                    deformed.add(contribution);
                                }
                            }
                        }
                    }

                    return deformed;
                })
                .collect(Collectors.toList());
    }

    /**
     * Check if a trajectory should be recomputed rather than loaded from stored
     * data This considers factors like available memory, trajectory size, and
     * preferences
     */
    private boolean shouldRecomputeTrajectory(Structure structure, StorableNMATrajectory trajectory) {
        // If trajectory doesn't have persistAtomPositions set, we must recompute
        if (!trajectory.persistAtomPositions) {
            return true;
        }

        // Get memory monitor
        MemoryMonitor memoryMonitor = new MemoryMonitor(0.85f);

        // If very large trajectory, check memory
        int atomCount = structure.getAtomCount();
        int snapshotCount = trajectory.snapshotCount;

        // Estimate memory requirements (20 bytes per Vector3f * atoms * snapshots + overhead)
        long estimatedMemoryBytes = atomCount * snapshotCount * 20L + (1024 * 1024);
        long availableMemory = memoryMonitor.getAvailableMemory();

        if (estimatedMemoryBytes > availableMemory * 0.8) {
            LOG_NMA.info("Choosing to recompute trajectory for " + structure.getName()
                    + " due to memory constraints (need: " + formatBytes(estimatedMemoryBytes)
                    + ", available: " + formatBytes(availableMemory) + ")");
            return true;
        }

        // For small trajectories, direct loading is usually faster
        if (atomCount < 5000 && snapshotCount < 30) {
            return false;
        }

        // Check user preference (could be loaded from configuration)
        // boolean preferRecomputation = getUserPreference("trajectory.prefer_recomputation", false);
        boolean preferRecomputation = false;

        return preferRecomputation;
    }

    /**
     * Called when a structure is loaded - used to track readiness for
     * trajectory processing
     */
    public void onStructureLoaded(Structure structure) {
        if (structure == null) {
            return;
        }

        String structureName = structure.getName();
        TrajectoryLoadStatus status = trajectoryLoadStatus.get(structureName);

        if (status != null) {
            status.structureLoaded = true;
            LOG_NMA.info("Structure loaded for trajectory: " + structureName);

            // Check if we can process the trajectory
            checkAndProcessTrajectory(structure);
        }
    }

    /**
     * Check if prerequisites are met and process the trajectory if so
     */
    private void checkAndProcessTrajectory(Structure structure) {
        String structureName = structure.getName();
        TrajectoryLoadStatus status = trajectoryLoadStatus.get(structureName);

        if (status != null && status.structureLoaded && status.nmaDataLoaded && !status.trajectoryProcessed) {
            LOG_NMA.info("Prerequisites met - preparing to process trajectory for: " + structureName);

            // Mark as processed to avoid duplicate processing
            status.trajectoryProcessed = true;

            // Create a StorableNMATrajectory from the manifest data
            StorableNMATrajectory trajectory = createTrajectoryFromManifest(structure);

            if (trajectory != null) {
                // Add to the processing queue instead of processing directly
                // This will integrate with your existing trajectory processing pipeline
                queueTrajectoryForProcessing(structure, trajectory);
            }
        }
    }

    /**
     * Register trajectory information from manifest files
     */
    public void registerExternalTrajectoryInfo(Map<String, Map<String, String>> trajectoryInfoByStructure) {
        if (trajectoryInfoByStructure == null || trajectoryInfoByStructure.isEmpty()) {
            LOG_NMA.warn("No trajectory information to register");
            return;
        }

        LOG_NMA.info("Registering external trajectory information for " + trajectoryInfoByStructure.size() + " structures");

        // Store trajectory information
        for (Map.Entry<String, Map<String, String>> entry : trajectoryInfoByStructure.entrySet()) {
            String structureName = entry.getKey();
            Map<String, String> properties = entry.getValue();

            // Store trajectory information
            externalTrajectoryInfo.put(structureName, new HashMap<>(properties));

            // Find matching structure
            Structure structure = null;
            for (Structure s : structureController.getStructures()) {
                if (s.getName().equals(structureName)) {
                    structure = s;
                    break;
                }
            }

            // If structure is found and has NMA data, queue it for processing
            if (structure != null && getLatestCompletedNMAResultByStructure(structure).isPresent()) {
                StorableNMATrajectory trajectory = createTrajectoryFromManifest(structure);
                if (trajectory != null) {
                    StorableStructure storableStructure = new StorableStructure();
                    storableStructure.name = structureName;
                    storableStructure.sources = structure.getSources();
                    pendingTrajectories.put(storableStructure, trajectory);
                }
            }
        }

        // Note: No direct processing - this will be handled by processTrajectories()
    }

    /**
     * Create a StorableNMATrajectory from manifest data
     */
    private StorableNMATrajectory createTrajectoryFromManifest(Structure structure) {
        String structureName = structure.getName();
        Map<String, String> properties = externalTrajectoryInfo.get(structureName);

        if (properties == null || properties.isEmpty()) {
            LOG_NMA.warn("No trajectory properties found for structure: " + structureName);
            return null;
        }

        try {
            // Parse properties
            float amplitude = Float.parseFloat(properties.getOrDefault("AMPLITUDE", "10.0"));
            int trajRangeNegPos = Integer.parseInt(properties.getOrDefault("TRAJ_RANGE", "8"));
            int snapshotCount = Integer.parseInt(properties.getOrDefault("SNAPSHOT_COUNT", "17"));
            int initialSnapshotId = Integer.parseInt(properties.getOrDefault("INITIAL_SNAPSHOT_ID", "4"));

            // Parse active modes
            List<Integer> activeModes = new ArrayList<>();
            String activeModesStr = properties.get("ACTIVE_MODES");
            if (activeModesStr != null && !activeModesStr.isEmpty()) {
                for (String modeStr : activeModesStr.split(",")) {
                    try {
                        activeModes.add(Integer.parseInt(modeStr.trim()));
                    } catch (NumberFormatException e) {
                        LOG_NMA.warn("Invalid mode number: " + modeStr);
                    }
                }
            }

            // Get base source
            String sourcePattern = properties.get("BASE_SOURCE");
            if (sourcePattern == null || sourcePattern.isEmpty()) {
                sourcePattern = properties.get("ORIGINAL_PDB_FILENAME");
                if (sourcePattern == null || sourcePattern.isEmpty()) {
                    // Try to get from registry
                    sourcePattern = TrajectoryPlaceholderRegistry.getInstance()
                            .getSourcePattern(structureName);
                }
            }

            // Create StorableNMATrajectory
            StorableNMATrajectory trajectory = new StorableNMATrajectory(
                    amplitude,
                    trajRangeNegPos,
                    sourcePattern,
                    snapshotCount,
                    initialSnapshotId,
                    activeModes
            );

            LOG_NMA.info("Created trajectory object from manifest for: " + structureName
                    + " with " + activeModes.size() + " active modes");

            return trajectory;
        } catch (Exception e) {
            LOG_NMA.error("Failed to create trajectory from manifest for: " + structureName, e);
            return null;
        }
    }

    /**
     * Determines whether atom positions should be fully persisted for a
     * structure based on size and configuration.
     *
     * @param structure The structure to evaluate
     * @return true if atom positions should be persisted, false otherwise
     */
    private boolean shouldPersistAtomPositions(Structure structure) {
        // Get configuration preference if available
        Boolean persistAllTrajectories = Boolean.valueOf(
                nmaConfiguration.getParameter("PERSIST_ALL_TRAJECTORIES").toString());

        if (persistAllTrajectories) {
            return true;
        }

        // Get atom count threshold from configuration
        Integer atomThreshold = Integer.valueOf(
                nmaConfiguration.getParameter("TRAJECTORY_ATOM_THRESHOLD").toString());

        // Persist only for small structures
        return structure.getAtomCount() <= atomThreshold;
    }

    /**
     * Determines whether trajectory data should be compressed.
     *
     * @return true if trajectory data should be compressed, false otherwise
     */
    private boolean shouldCompressTrajectory() {
        // Almost always compress to save space
        Boolean compressTrajectories = Boolean.FALSE;
        try {
            Object value = nmaConfiguration.getParameter("PARAM_COMPRESS_TRAJECTORIES");
            if (value != null) {
                compressTrajectories = Boolean.valueOf(value.toString());
            }
        } catch (Exception e) {
            LOG_NMA.warn("Error reading compression configuration, using default (false)", e);
        }

        return compressTrajectories;
    }

    /**
     * Verifies trajectory data integrity before attempting to load
     */
    private boolean verifyTrajectoryData(Structure structure, StorableNMATrajectory trajectory) {
        // Check basic parameters
        if (trajectory.trajRangeNegPos <= 0 || trajectory.snapshotCount <= 0) {
            LOG_NMA.warn("Invalid trajectory parameters for " + structure.getName());
            return false;
        }

        // If persisting positions, verify data integrity
        if (trajectory.persistAtomPositions) {
            if (trajectory.atomPositionsData == null
                    && (trajectory.compressedAtomPositionsData == null || !trajectory.isCompressed)) {
                LOG_NMA.warn("Missing atom positions data for " + structure.getName());
                return false;
            }

            // If compressed, try decompression test
            if (trajectory.isCompressed) {
                try {
                    trajectory.decompressAtomPositionsData();
                    if (trajectory.atomPositionsData == null) {
                        LOG_NMA.warn("Failed to decompress atom positions for " + structure.getName());
                        return false;
                    }
                } catch (Exception e) {
                    LOG_NMA.error("Error decompressing trajectory data", e);
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Schedules asynchronous trajectory recomputation for a structure based on
     * stored trajectory parameters.
     *
     * @param structure The structure to compute trajectory for
     * @param trajectory The stored trajectory parameters
     */
    private void scheduleTrajectoryRecomputation(Structure structure, StorableNMATrajectory trajectory) {
        // Create a runnable task for recomputation
        Runnable recomputeTask = () -> {
            try {
                LOG_NMA.info("Recomputing trajectory for structure: " + structure.getName());

                // Set structure state for computation
                structureController.lockStructureWrite(structure);

                try {
                    // Find or create ModeTrajectory for this structure
                    ModeTrajectory modeTraj = getTopCompModeTrajectory(structure);
                    if (modeTraj == null) {

                        float amplitude = 0.0f;
                        NMATopComponent ntc = (NMATopComponent) WindowManager.getDefault().findTopComponent(NMATopComponent.UNIQUE_NAME);
                        if (ntc != null) {
                            amplitude = ntc.getAmplitudeSliderValue();
                        }

                        modeTraj = new ModeTrajectory.Builder(structure, getActiveTunnelByStruct(structure))
                                .chains(getActiveChainListByStruct(structure))
                                .amplitude(amplitude)
                                .build();
                        addActiveModeTrajectorySet(structure, modeTraj);
                    }

                    // Set properties from stored trajectory
                    modeTraj.setAmplitude(trajectory.amplitude);
                    modeTraj.setTrajRange(trajectory.trajRangeNegPos);

                    // Determine active modes/combinations for computation
                    boolean computed = false;

                    // Try with active mode first
                    if (getActiveModeByStruct(structure) != null) {
                        // Compute single mode trajectory
                        LOG_NMA.info("Computing single mode trajectory for " + structure.getName());
                        computed = !computeSingle(modeTraj, getActiveModeByStruct(structure), null);
                    } // If no active mode, try with active combination
                    else if (getActiveCombinationByStruct(structure) != null) {
                        // Compute combined mode trajectory
                        LOG_NMA.info("Computing combined mode trajectory for " + structure.getName());
                        computed = !computeCombine(modeTraj, null);
                    } // If neither exists, try to restore from active trajectory modes
                    else if (trajectory.activeTrajectoryModes != null && !trajectory.activeTrajectoryModes.isEmpty()) {
                        LOG_NMA.info("Attempting to restore from active trajectory modes");

                        // Try to find modes corresponding to stored mode numbers
                        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);
                        if (nmaResult.isPresent()) {
                            /* List<NMA> modes = nmaResult.get().getNMAs().getNMAList().stream()
                            .filter(mode -> {
                            String modeNumberStr = String.valueOf(mode.getNumber() + 1);
                            // This pattern looks for the exact number surrounded by non-digit characters or string boundaries
                            Pattern pattern = Pattern.compile("(^|\\D)" + modeNumberStr + "(\\D|$)");
                            Matcher matcher = pattern.matcher(trajectory.activeTrajectoryModes);
                            return matcher.find();
                            })
                            .collect(Collectors.toList());*/
                            List<NMA> modes = nmaResult.get().getNMAs().getNMAList().stream()
                                    .filter(mode -> trajectory.activeTrajectoryModes.contains(mode.getNumber() + 1))
                                    .collect(Collectors.toList());

                            if (!modes.isEmpty()) {
                                // If only one mode, set as active mode
                                if (modes.size() == 1) {
                                    setActiveModeByStruct(structure, modes.get(0), true);
                                    computed = !computeSingle(modeTraj, modes.get(0), null);
                                } else {
                                    // Otherwise create a combination
                                    addModeInActiveCombinationOrCreate(structure, modes);
                                    computed = !computeCombine(modeTraj, null);
                                }
                            }
                        }
                    }

                    // If computation was successful
                    if (computed) {
                        // Set source files
                        List<File> sources = trajectory.generateSourceFiles();
                        structure.setSources(sources);

                        // Set initial snapshot ID
                        activeInitialStructureSnapshotIdMapByStruct.put(structure, trajectory.initialSnapshotId);

                        // Update the structure to notify visualization components
                        structureController.updateStructure(structure);

                        LOG_NMA.info("Trajectory recomputation completed for: " + structure.getName());
                    } else {
                        LOG_NMA.warn("Failed to compute trajectory for " + structure.getName());
                    }

                } finally {
                    structureController.unlockStructureWrite(structure);
                }

                // Update related visualizations
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    RenderingRefresher.requestRefresh();

                    // Notify user of completion
                    StatusDisplayer.getDefault().setStatusText(
                            "Trajectory recomputation completed for " + structure.getName());
                });

            } catch (Exception ex) {
                LOG_NMA.error("Error recomputing trajectory for " + structure.getName(), ex);

                // Notify user of error
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    Dialogs.showMessageDialog(
                            "Error recomputing trajectory for " + structure.getName() + ": " + ex.getMessage(),
                            "Trajectory Recomputation Error",
                            NotifyDescriptor.ERROR_MESSAGE);
                });
            }
        };

        // Schedule the task for async execution
        RequestProcessor.getDefault().post(recomputeTask);
    }

    private long calculateTimeout(Structure structure) {
        int residueCount = structure.getResidueCount();
        // Base timeout of 20 seconds, plus 1 second per 100 residues
        return 20000 + (residueCount / 100) * 1000;
    }

    public void waitForFluctuationsComputation(Structure structure) {
        AtomicReference<ComputationState> stateRef = fluctuationComputationStates.get(structure);
        if (stateRef == null) {
            LOG_NMA.warn("No computation state found for structure: " + structure.getName());
            return;
        }

        long startTime = System.currentTimeMillis();
        long timeout = calculateTimeout(structure);

        while (System.currentTimeMillis() - startTime < timeout) {
            ComputationState state = stateRef.get();
            if (state == ComputationState.COMPLETED || state == ComputationState.FAILED) {
                LOG_NMA.info("Fluctuations computation " + (state == ComputationState.COMPLETED ? "completed" : "failed") + " for structure: " + structure.getName());
                return;
            }
            try {
                Thread.sleep(100);  // Increased sleep time to reduce CPU usage
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                LOG_NMA.warn("Interrupted while waiting for fluctuations computation for structure: " + structure.getName());
                return;
            }
        }
        LOG_NMA.warn("Timeout waiting for fluctuations computation for structure: " + structure.getName());
    }

    private void waitForMassDataLoaded(Structure structure) {
        int maxRetries = 3;
        long retryDelay = 3000; // 3 seconds
        long timeout = calculateTimeout(structure);

        for (int retry = 0; retry < maxRetries; retry++) {
            long startTime = System.currentTimeMillis();

            while (System.currentTimeMillis() - startTime < timeout) {
                NMAResult nmaResult = latestCompletedNMAResultMap.get(structure);
                if (nmaResult != null && nmaResult.getNMAs() != null) {
                    Map<ResidueKey, Double> massMap = nmaResult.getNMAs().getResidueMassHashMap();
                    if (massMap != null && !massMap.isEmpty()) {
                        LOG_NMA.info("Mass data loaded successfully for structure: " + structure.getName() + ". Mass map size: " + massMap.size());
                        return;
                    } else {
                        // Attempt to load mass data
                        try {
                            nmaResult.getNMAs().loadMassesDataFromFile();
                            // Verify mass data is loaded
                            Map<ResidueKey, Double> newMassMap = nmaResult.getNMAs().getResidueMassHashMap();
                            LOG_NMA.info("Mass data loaded for structure: " + structure.getName() + ". New mass map size: " + (newMassMap != null ? newMassMap.size() : "null"));
                            // Update the computation state to MASS_DATA_LOADED
                            setComputationState(structure, ComputationState.MASS_DATA_LOADED);
                            return;
                        } catch (IOException e) {
                            LOG_NMA.error("Failed to load mass data for structure: " + structure.getName(), e);
                            // Update the computation state to FAILED
                            setComputationState(structure, ComputationState.FAILED);
                            throw new RuntimeException("Failed to load mass data for structure: " + structure.getName(), e);
                        }
                    }
                } else {
                    LOG_NMA.debug("No NMA result found for structure: " + structure.getName() + ". LatestCompletedNMAResultMap size: " + latestCompletedNMAResultMap.size());
                }
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    LOG_NMA.warn("Interrupted while waiting for mass data to load for structure: " + structure.getName());
                    return;
                }
            }

            if (retry < maxRetries - 1) {
                LOG_NMA.warn("Timeout waiting for mass data to load for structure: " + structure.getName() + ". Retrying...");
                try {
                    Thread.sleep(retryDelay);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    LOG_NMA.warn("Interrupted while waiting to retry mass data loading for structure: " + structure.getName());
                    return;
                }
            }
        }
        // Update the computation state to FAILED if mass data could not be loaded
        setComputationState(structure, ComputationState.FAILED);
        throw new RuntimeException("Failed to load mass data for structure: " + structure.getName() + " after " + maxRetries + " attempts");
    }

    private void setFluctuationsComputationComplete(Structure structure, boolean complete) {
        fluctuationsComputationComplete.put(structure, complete);
    }

    public Boolean getFluctuationsComputationCompleteByStruct(Structure struct) {
        return fluctuationsComputationComplete.get(struct);
    }

    /*private Promise<Object> processStructure(Structure structure, StorableNMAResult snmar, Set<Structure> structuresWithFluctuations) {
        return computeAsyncTask("Processing " + structure.getName(), () -> {
            LOG_NMA.info("Starting processing for structure: " + structure.getName());
            setComputationState(structure, ComputationState.LOADING_NMA);

            return loadNormalModeFileFromWs(snmar.computationDirectory, structure)
                    .thenCompose(nmaResult -> {
                        if (nmaResult == null) {
                            LOG_NMA.error("NMA result is null for structure: " + structure.getName());
                            setComputationState(structure, ComputationState.FAILED);
                            return Promises.failure(new RuntimeException("NMA result is null for structure: " + structure.getName()));
                        }
                        // The computation state is updated to NMA_LOADED inside loadNormalModeFileFromWs

                        return Promises.success(null)
                                .thenCompose(v -> {
                                    try {
                                        waitForMassDataLoaded(structure);
                                        LOG_NMA.info("Mass data loaded for structure: " + structure.getName());
                                        // The computation state is updated to MASS_DATA_LOADED inside waitForMassDataLoaded

                                        // Set activeChainListByStruct
                                        List<String> tempComputedChains = getTempComputedForChainListByStruct(structure);
                                        if (tempComputedChains != null && !tempComputedChains.isEmpty()) {
                                            List<Chain> structChains = structure.getChains().stream()
                                                    .filter(c -> tempComputedChains.contains(c.getIdentifier()))
                                                    .collect(Collectors.toList());
                                            setActiveChainListByStruct(structure, structChains);
                                        }

                                        return Promises.success(null);
                                    } catch (Exception e) {
                                        LOG_NMA.error("Failed to load mass data for structure: " + structure.getName(), e);
                                        setComputationState(structure, ComputationState.FAILED);
                                        return Promises.failure(e);
                                    }
                                })
                                .handle((result, ex) -> {
                                    if (ex != null) {
                                        LOG_NMA.error("Failed to waitForMassDataLoaded for structure: " + structure.getName(), ex);
                                        return Promises.failure(ex);
                                    }
                                    return Promises.success(result);
                                })
                                .thenCompose(v -> {
                                    try {
                                        waitForActiveChainList(structure);
                                        return Promises.success(null);
                                    } catch (Exception e) {
                                        LOG_NMA.error("Failed to load active chain list for structure: " + structure.getName(), e);
                                        return Promises.failure(e);
                                    }
                                })
                                .handle((result, ex) -> {
                                    if (ex != null) {
                                        LOG_NMA.error("Failed to waitForActiveChainList for structure: " + structure.getName(), ex);
                                        return Promises.failure(ex);
                                    }
                                    return Promises.success(result);
                                })
                                .thenCompose(v -> {
                                    if (structuresWithFluctuations.contains(structure)) {
                                        return computeFluctuationsAsync(structure);
                                    } else {
                                        return Promises.success(null);
                                    }
                                })
                                .handle((result, ex) -> {
                                    if (ex != null) {
                                        LOG_NMA.error("Failed to computeFluctuationsAsync for structure: " + structure.getName(), ex);
                                        return Promises.failure(ex);
                                    }
                                    return Promises.success(result);
                                });
                    })
                    .handle((result, ex) -> {
                        if (ex != null) {
                            LOG_NMA.error("Failed to process structure: " + structure.getName(), ex);
                            setComputationState(structure, ComputationState.FAILED);
                            return Promises.failure(ex);
                        }
                        return Promises.success(result);
                    });
        }).handle((result, ex) -> {
            if (ex != null) {
                LOG_NMA.error("Unhandled exception in processStructure for " + structure.getName(), ex);
                return null;
            }
            return result;
        });
    }*/
    private List<String> waitForTempComputedForChains(Structure structure) {
        int maxRetries = 3;
        long retryDelay = 2000; // 2 seconds
        long timeout = calculateTimeout(structure);

        for (int retry = 0; retry < maxRetries; retry++) {
            long startTime = System.currentTimeMillis();

            while (System.currentTimeMillis() - startTime < timeout) {
                List<String> computedChains = getTempComputedForChainListByStruct(structure);
                if (computedChains != null && !computedChains.isEmpty()) {
                    return computedChains;
                } else {
                    LOG_NMA.debug("No temp computed chains found for structure: " + structure.getName() + ". Waiting...");
                }
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    LOG_NMA.warn("Interrupted while waiting for temp computed chains for structure: " + structure.getName());
                    return null;
                }
            }

            if (retry < maxRetries - 1) {
                LOG_NMA.warn("Timeout waiting for temp computed chains for structure: " + structure.getName() + ". Retrying...");
                try {
                    Thread.sleep(retryDelay);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    LOG_NMA.warn("Interrupted while waiting to retry temp computed chains retrieval for structure: " + structure.getName());
                    return null;
                }
            }
        }

        LOG_NMA.error("Failed to retrieve temp computed chains for structure: " + structure.getName() + " after " + maxRetries + " attempts");
        return null;
    }

    private Promise<Void> waitForNMAResultAdded(Structure structure) {
        CompletableFuture<Void> future = new CompletableFuture<>();

        NMAListener listener = new NMAListener() {
            @Override
            public void nmaResultAdded(NMAEvent e) {
                if (e.getStructure().equals(structure)) {
                    future.complete(null);
                    removeListener(this);
                }
            }

            // Implement other methods of NMAListener interface as no-ops
            @Override
            public void nmaResultRemoved(NMAEvent e) {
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
                return null;
            }

            @Override
            public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset) {
            }
        };

        registerListener(listener);

        // Check if the result is already added
        if (latestCompletedNMAResultMap.containsKey(structure)) {
            future.complete(null);
            removeListener(listener);
        }

        // Set up a timeout
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
        executor.schedule(() -> {
            if (!future.isDone()) {
                future.completeExceptionally(new TimeoutException("Timeout waiting for NMA result added for structure: " + structure.getName()));
                removeListener(listener);
            }
        }, calculateTimeout(structure), TimeUnit.SECONDS);

        return Promises.from(future).handle((v, ex) -> {
            executor.shutdownNow();
            if (ex != null) {
                LOG_NMA.error("Error waiting for NMA result added for structure: " + structure.getName(), ex);
                throw new CompletionException(ex);
            }
            return null;
        });
    }

    /**
     * Waits for either an active NMA or NMACombination to be changed for the
     * specified structure.
     *
     * @param struct The structure to monitor for changes
     * @param combination The NMACombination to wait for (can be null if waiting
     * for NMA only)
     * @param nma The NMA to wait for (can be null if waiting for NMACombination
     * only)
     * @return A Promise that completes when the appropriate event occurs
     */
    public Promise<Void> waitForActiveChanged(Structure struct, NMACombination combination, NMA nma) {
        CompletableFuture<Void> future = new CompletableFuture<>();

        // Create a flag to track if we need event handlers
        final boolean waitForCombination = combination != null;
        final boolean waitForNMA = nma != null;

        if (!waitForCombination && !waitForNMA) {
            throw new IllegalArgumentException("Either combination or nma must be provided");
        }

        // Reference holders for our listeners so we can remove them later
        final NMACombinationListener[] comboListenerRef = new NMACombinationListener[1];
        final NMAListener[] nmaListenerRef = new NMAListener[1];

        // Helper method to clean up all listeners
        final Runnable cleanup = new Runnable() {
            @Override
            public void run() {
                if (comboListenerRef[0] != null) {
                    removeListener(comboListenerRef[0]);
                }
                if (nmaListenerRef[0] != null) {
                    removeListener(nmaListenerRef[0]);
                }
            }
        };

        // Create and register the combination listener if needed
        if (waitForCombination) {
            NMACombinationListener comboListener = new NMACombinationListener() {
                @Override
                public void activeNMACombinationsChanged(NMACombinationEvent e) {
                    if (e.getStructure() == null || e.getNMACombination() == null) {
                        return;
                    }
                    // If the event matches our structure and combination
                    if (e.getStructure().equals(struct) && e.getNMACombination().equals(combination)) {
                        // Mark future complete and unregister
                        if (!future.isDone()) {
                            future.complete(null);
                            cleanup.run();
                        }
                    }
                }

                @Override
                public void activeNMACombinationSetsChanged() {
                    // Nothing to do here
                }

                @Override
                public IDataType getDataType() {
                    return null;
                }

                @Override
                public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset) {
                    // Nothing to do here
                }
            };

            comboListenerRef[0] = comboListener;
            registerListener(comboListener);

            // Check if the combination is already the active one
            if (getActiveCombinationByStruct(struct) != null
                    && getActiveCombinationByStruct(struct).equals(combination)) {
                future.complete(null);
                cleanup.run();
                return Promises.from(future);
            }
        }

        // Create and register the NMA listener if needed
        if (waitForNMA) {
            NMAListener nmaListener = new NMAListener() {
                @Override
                public void nmaResultAdded(NMAEvent e) {
                    // Not relevant for our use case
                }

                @Override
                public void nmaResultRemoved(NMAEvent e) {
                    // Not relevant for our use case
                }

                @Override
                public void nmaRemoved(NMAEvent e) {
                    // Not relevant for our use case
                }

                @Override
                public void activeNMAsChanged(NMAEvent e) {
                    if (e.getStructure() == null || e.getNMA() == null) {
                        return;
                    }
                    // If the event matches our structure and NMA
                    if (e.getStructure().equals(struct) && e.getNMA().equals(nma)) {
                        // Mark future complete and unregister
                        if (!future.isDone()) {
                            future.complete(null);
                            cleanup.run();
                        }
                    }
                }

                @Override
                public void activeNMASetsChanged() {
                    // Nothing to do here
                }

                @Override
                public void refreshNMAResultEvent(NMAEvent e) {
                    // Not relevant for our use case
                }

                @Override
                public IDataType getDataType() {
                    return null;
                }

                @Override
                public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset) {
                    // Nothing to do here
                }
            };

            nmaListenerRef[0] = nmaListener;
            registerListener(nmaListener);

            // Check if the NMA is already the active one
            if (getActiveModeByStruct(struct) != null
                    && getActiveModeByStruct(struct).equals(nma)) {
                future.complete(null);
                cleanup.run();
                return Promises.from(future);
            }
        }

        // Add a timeout so we don't hang forever
        long timeoutSec = 10; // or anything you prefer
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
        executor.schedule(() -> {
            if (!future.isDone()) {
                future.completeExceptionally(
                        new TimeoutException("Timeout waiting for active change for " + struct.getName()));
                cleanup.run();
            }
        }, timeoutSec, TimeUnit.SECONDS);

        // Return a Promise that also cleans up the executor
        return Promises.from(future).handle((val, ex) -> {
            executor.shutdownNow();
            if (ex != null) {
                LOG_NMA.error("Error waiting for active change for struct: " + struct.getName(), ex);
                throw new CompletionException(ex);
            }
            return null;
        });
    }

    /**
     * Convenience method to wait specifically for NMACombination changes
     * (maintains backward compatibility)
     */
    public Promise<Void> waitForActiveCombinationChanged(Structure struct, NMACombination combination) {
        return waitForActiveChanged(struct, combination, null);
    }

    /**
     * Convenience method to wait specifically for NMA changes
     */
    public Promise<Void> waitForActiveNMAChanged(Structure struct, NMA nma) {
        return waitForActiveChanged(struct, null, nma);
    }

    private Promise<NMAResult> loadNormalModeFileFromWs(File computationDirectory, String relativePath, Structure structure) {
        return computeAsyncTask("Load Normal Mode from workspace for " + structure.getName(), () -> {
            String structureName = structure.getName();
            LOG_NMA.info("Loading normal mode data for structure: " + structureName);

            // Use PathResolver for cross-platform path resolution
            PathResolver pathResolver = Lookup.getDefault().lookup(PathResolver.class);
            File file = null;

            if (pathResolver != null) {
                // Try to resolve the file path with multiple strategies
                Optional<File> resolvedFile = pathResolver.resolveFilePath(
                        new File(computationDirectory, structureName + "_nma.dat"),
                        relativePath,
                        "nma",
                        structureName
                );

                if (resolvedFile.isPresent()) {
                    file = resolvedFile.get();
                    LOG_NMA.info("Resolved NMA file path: " + file.getAbsolutePath());
                } else {
                    LOG_NMA.warn("Failed to resolve NMA file path for structure: " + structureName);
                }
            } else {
                // Fall back to previous method if PathResolver is not available
                try {
                    file = getResultFileFromType("nma", computationDirectory);
                } catch (IOException e) {
                    LOG_NMA.error("Error finding NMA file for structure: " + structureName, e);
                }
            }

            if (file == null || !file.exists()) {
                LOG_NMA.error("NMA file not found for structure: " + structureName);
                throw new IOException(String.format("No NMA files found for structure: %s", structureName));
            }

            CompletableFuture<NMAResult> future = new CompletableFuture<>();

            // Load the file using the existing loadNormalModesAsync method
            loadNormalModesAsync(structure, file, result -> {
                if (result != null) {
                    LOG_NMA.info("Successfully loaded NMA result for structure: " + structureName);
                    future.complete(result);
                    latestCompletedNMAResultMap.put(structure, result);
                    // Update the computation state to NMA_LOADED
                    setComputationState(structure, ComputationState.NMA_LOADED);
                } else {
                    LOG_NMA.error("Failed to load NMA result for structure: " + structureName);
                    future.completeExceptionally(new Exception("Failed to load NMA Result"));
                    // Update the computation state to FAILED
                    setComputationState(structure, ComputationState.FAILED);
                }
            });

            return future;
        }).thenCompose(futureFuture -> Promises.from(futureFuture))
                .thenCompose(this::verifyNormalModeData);
    }

    private Promise<NMAResult> verifyNormalModeData(NMAResult result) {
        return Promises.from(CompletableFuture.supplyAsync(() -> {
            Structure structure = result.getStructure();
            if (result.getNMAs().getResidueMassHashMap().isEmpty()) {
                LOG_NMA.warn(String.format("Residue mass map is empty for structure: %s", structure.getName()));
            }

            long nonVibrationalModes = result.getNMAs().getNMAList().stream()
                    .skip(6) // Skip the first 6 modes
                    .filter(mode -> !mode.getIsVibrational() || mode.getVibrationalAtomMap().isEmpty())
                    .count();

            if (nonVibrationalModes > 0) {
                LOG_NMA.warn(String.format("%d modes are not vibrational or have empty atom maps for structure: %s",
                        nonVibrationalModes, structure.getName()));
            }

            // The normal mode file is successfully loaded for a structure
            normalModeLoadingCompleteByStructure.get(structure).set(true);

            return result;
        }));
    }

    public Promise<Void> computeFluctuationsAsync(Structure structure) {
        return computeAsyncTask("Computing fluctuations for " + structure.getName(), () -> {
            LOG_NMA.info("Starting fluctuation computation for structure: " + structure.getName());

            setComputationState(structure, ComputationState.COMPUTING_FLUCTUATIONS);

            structureController.lockStructureWrite(structure);
            try {
                NMAResult nmaResultLatest = latestCompletedNMAResultMap.get(structure);
                if (nmaResultLatest == null) {
                    throw new RuntimeException("No NMA result found for structure: " + structure.getName());
                }

                waitForMassDataLoaded(structure);

                List<Chain> activeChains = waitForActiveChainList(structure);
                if (activeChains == null || activeChains.isEmpty()) {
                    throw new RuntimeException("No active chains found for structure: " + structure.getName());
                }

                setIsFromWorkspaceVolatile(true);
                computeFluctuations(nmaResultLatest)
                        .whenComplete((r, t) -> {
                            // Moving the fluctuation fireing at whenComplete
                            fireFluctuationsComputed(Collections.singletonList(structure));

                            // Either finished or failed; re-enable all GUI components
                            WindowManager.getDefault().invokeWhenUIReady(() -> {
                                setFluctuationsComputationComplete(structure, true);
                                setComputationState(structure, ComputationState.COMPLETED);
                            });
                        });

            } catch (Exception e) {
                LOG_NMA.error("Failed to compute fluctuations for structure: " + structure.getName(), e);
                setFluctuationsComputationComplete(structure, false);
                setComputationState(structure, ComputationState.FAILED);
                throw new RuntimeException("Fluctuation computation failed for " + structure.getName() + ": " + e.getMessage(), e);
            } finally {
                structureController.unlockStructureWrite(structure);
            }
            return null;
        });
    }

    private List<Chain> waitForActiveChainList(Structure structure) {
        int maxRetries = 3;
        long retryDelay = 3000; // 3 seconds
        long timeout = calculateTimeout(structure);

        for (int retry = 0; retry < maxRetries; retry++) {
            long startTime = System.currentTimeMillis();

            while (System.currentTimeMillis() - startTime < timeout) {
                if (normalModeLoadingCompleteByStructure.get(structure).get()) {
                    List<Chain> chains = getActiveChainListByStruct(structure);
                    if (chains != null && !chains.isEmpty()) {
                        return chains;
                    } else {
                        LOG_NMA.debug("No active chain list found for structure: " + structure.getName()
                                + ". activeChainListByStruct size: " + activeChainListByStruct.size()
                                + ". Contains keys: " + activeChainListByStruct.keySet().stream()
                                        .map(Structure::getName)
                                        .collect(Collectors.joining(", "))
                                + ". isFromGlobalWorkspace: " + isGlobalLoadingFromWorkspace()
                        );
                    }
                } else {
                    LOG_NMA.debug("Normal mode loading not complete for structure: " + structure.getName());
                }
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    LOG_NMA.warn("Interrupted while waiting for active chain list for structure: " + structure.getName());
                    return null;
                }
            }

            if (retry < maxRetries - 1) {
                LOG_NMA.warn("Timeout waiting for active chain list for structure: " + structure.getName() + ". Retrying...");
                try {
                    Thread.sleep(retryDelay);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    LOG_NMA.warn("Interrupted while waiting to retry active chain list retrieval for structure: " + structure.getName());
                    return null;
                }
            }
        }

        throw new RuntimeException("Failed to retrieve active chain list for structure: " + structure.getName()
                + " after " + maxRetries + " attempts. Normal mode loading complete: " + normalModeLoadingCompleteByStructure.get(structure).get()
                + ". activeChainListByStruct size: " + activeChainListByStruct.size()
                + ". Contains keys: " + activeChainListByStruct.keySet().stream()
                        .map(Structure::getName)
                        .collect(Collectors.joining(", ")));
    }

    private void setComputationState(Structure structure, ComputationState state) {
        fluctuationComputationStates.computeIfAbsent(structure, k -> new AtomicReference<>()).set(state);
    }

    public ComputationState getComputationStatesByStruct(Structure structure) {
        AtomicReference<ComputationState> stateRef = fluctuationComputationStates.get(structure);
        return stateRef != null ? stateRef.get() : ComputationState.UNKNOWN;
    }

    // Add this method to trigger the listener
    public void fireFluctuationsComputed(List<Structure> structureList) {
        for (NMAFluctuationListener listener : getSpecificListeners(NMAFluctuationListener.class
        )) {
            listener.onFluctuationsComputed(structureList);
        }
    }

    private void compFlucts(NMAResult nmaRes) throws IOException {
        Structure structure = nmaRes.getStructure();

        waitForMassDataLoaded(structure);

        // Initialize fluctuation maps
        initializeFluctuationMaps(structure, nmaRes);

        // Compute fluctuations for each mode
        nmaRes.getNMAs().getNMAList().stream().skip(6).forEach(mode -> {
            try {
                processMode(mode, structure, nmaRes);
            } catch (IOException ex) {
                LOG_NMA.error(String.format("Error processing mode {} for structure {}", mode.getNumber(), structure.getName()), ex);
            }
        });

        // Normalize and finalize fluctuations
        normalizeFluctuations(structure, nmaRes);
    }

    private void initializeFluctuationMaps(Structure structure, NMAResult nmaRes) {
        for (Residue res : structure.getResidues()) {
            // Filtering residues on getComputedForChainList
            if (res.isAminoAcid() && nmaRes.getNMAs().getComputedForChainList().contains(res.getChain().getIdentifier())) {
                getFluctMapAllByStruct(structure).put(res, 0d);
            }
        }
    }

    private void processMode(NMA mode, Structure structure, NMAResult nmaRes) throws IOException {
        if (!mode.getIsVibrational()) {
            if (nmaRes.getNMAs().getResidueMassHashMap().isEmpty()) {
                nmaRes.getNMAs().loadMassesDataFromFile();
            }
            if (nmaRes.getNMAs().getResidueMassHashMap().isEmpty()) {
                LOG_NMA.warn("Mass data missing for structure: " + structure.getName() + ". Reloading...");
                nmaRes.getNMAs().loadMassesDataFromFile();
            }

            mode.rawModeToVibrational();
        }

        if (mode.getVibrationalAtomMap() == null || mode.getVibrationalAtomMap().isEmpty()) {
            LOG_NMA.warn(String.format("Vibrational atom map is empty for mode {} in structure: {}", mode.getNumber(), structure.getName()));
            return;
        }

        HashMap<Residue, Double> fluctResMap = new HashMap<>();
        double sum = computeModeFluctuations(mode, structure, nmaRes, fluctResMap);

        // Normalize the squared displacements
        normalizeAndStoreModeFluctuations(fluctResMap, sum, structure, mode);
    }

    private double computeModeFluctuations(NMA mode, Structure structure, NMAResult nmaRes, HashMap<Residue, Double> fluctResMap) {
        double sum = 0d;
        List<Double> eigenvalues = nmaRes.getNMAs().omegaSqToLambda(nmaRes.getNMAs().getEigenvalues());

        for (Residue res : structure.getResidues()) {
            // Filtering residues on getComputedForChainList
            if (isResidueEligibleForFluctuation(res, nmaRes)) {
                if (mode.getVibrationalAtomMap().get(res.getAlphaCarbon()) != null) {
                    Vector3f modeVec = new Vector3f(mode.getVibrationalAtomMap().get(res.getAlphaCarbon()));
                    if (modeVec != null) {
                        double squaredLength = modeVec.lengthSquared();
                        fluctResMap.put(res, squaredLength);
                        sum += squaredLength;

                        updateAllModesFluctuation(res, mode, eigenvalues, structure);
                    }
                }
            }
        }
        return sum;
    }

    private boolean isResidueEligibleForFluctuation(Residue res, NMAResult nmaRes) {
        return res.isAminoAcid()
                && nmaRes.getNMAs().getComputedForChainList().contains(res.getChain().getIdentifier())
                && res.getAlphaCarbon() != null;
    }

    private void updateAllModesFluctuation(Residue res, NMA mode, List<Double> eigenvalues, Structure structure) {
        Vector3f modeVecRaw = new Vector3f(mode.getModeAtomMap().get(res.getAlphaCarbon()));
        if (modeVecRaw != null) {
            double f = getFluctMapAllByStruct(structure).getOrDefault(res, 0d);
            f += ((modeVecRaw.lengthSquared()) / Math.pow(eigenvalues.get(mode.getNumber()), 2));
            getFluctMapAllByStruct(structure).put(res, f);
        }
    }

    private void normalizeAndStoreModeFluctuations(HashMap<Residue, Double> fluctResMap, double sum, Structure structure, NMA mode) {
        for (Map.Entry<Residue, Double> entry : fluctResMap.entrySet()) {
            double norm = 100d * entry.getValue() / sum;
            fluctResMap.put(entry.getKey(), norm);
        }
        getFluctMapByStruct(structure).put(mode, fluctResMap);
    }

    private void normalizeFluctuations(Structure structure, NMAResult nmaRes) {
        double temperature = nmaRes.getNMAs().getNMAList().get(0).getTemperature();

        // Normalize by mass and temperature
        for (Map.Entry<Residue, Double> entry : getFluctMapAllByStruct(structure).entrySet()) {
            Residue residue = entry.getKey();
            Double mass = nmaRes.getNMAs().getMassForResidue(residue);
            if (mass != null && mass != 0) {
                double val = entry.getValue() / mass;
                val *= (temperature / Math.pow(2 * Math.PI, 2));
                getFluctMapAllByStruct(structure).put(residue, val);
            } else {
                LOG_NMA.warn(String.format("Missing or zero mass for residue {} in structure {}", residue, structure.getName()));
            }
        }

        // Final normalization
        double sumAll = getFluctMapAllByStruct(structure).values().stream()
                .mapToDouble(v -> v * v)
                .sum();
        getFluctMapAllByStruct(structure).replaceAll((k, v) -> 100d * v * v / sumAll);
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    // Reset ID generators
    private void resetIdGenerators() {
        resetNMAResultIdGenerator();
        resetNMACorrelationResultIdGenerator();
        resetSingleNMAChartResultIdGenerator();
        resetCombineNMAChartResultIdGenerator();
        resetNMAFluctuationResultIdGenerator();
        resetNMAsIdGenerator();
        resetNMAIdGenerator();
        resetNMACombinationIdGenerator();
    }

    // Reset volatiles
    private void resetVolatileFlags() {
        setIsFromWorkspaceVolatile(false);
        setGlobalLoadingFromWorkspace(false);
    }

    public boolean isFluctuationComputationPending(Structure structure) {
        return fluctuationComputationStates.get(structure) != null
                && fluctuationComputationStates.get(structure).get() == ComputationState.COMPUTING_FLUCTUATIONS;
    }

    private void clearStateForWorkspaceLoad() {
        latestCompletedNMAResultMap.clear();
        fluctuationComputationStates.clear();
        myMassValuesMapByStruct.clear();
    }

    @Override
    public void load(Object data, LoadContext context) throws Exception {
        LOG_NMA.info("Starting NMA Controller load process");
        setGlobalLoadingFromWorkspace(true);

        // Initialize the cross-platform workspace manager
        CrossPlatformWorkspaceManager workspaceManager = CrossPlatformWorkspaceManager.getInstance();

        StorableNMAResultsAndActiveModes storableNMAResultsAndActiveModes = (StorableNMAResultsAndActiveModes) data;

        resetIdGenerators();
        resetVolatileFlags();
        clearStateForWorkspaceLoad();

        // Show workspace experimental dialog if needed
        if (storableNMAResultsAndActiveModes.isWorkspaceExperimental) {
            JOptionPane.showMessageDialog(null, "<html><body>The workspace you are loading is EXPERIMENTAL:"
                    + "<br />You are loading an experimental workspace<br />"
                    + "<br />and it might take long time to process.<br />"
                    + "</body></html>", "Experimental worspace loading", JOptionPane.OK_OPTION);
        }

        Set<Structure> structuresWithFluctuations = new HashSet<>();
        Set<Map.Entry<StorableStructure, Structure>> storableStructuresWithNMAResult = new HashSet<>();
        List<Promise<Object>> allProcessingPromises = new ArrayList<>();

        // Load structure ordering from workspace
        if (storableNMAResultsAndActiveModes.structureListIndices != null
                && !storableNMAResultsAndActiveModes.structureListIndices.isEmpty()) {
            for (Map.Entry<Integer, StorableStructure> structureEntry : storableNMAResultsAndActiveModes.structureListIndices.entrySet()) {
                Structure structure = context.getObject(structureEntry.getValue(), Structure.class);
                getStructureIndicesFromWorkspace().put(structureEntry.getKey(), structure);
            }
        }

        for (Map.Entry<StorableStructure, StorableNMAResult> entry : storableNMAResultsAndActiveModes.nmaResults.entrySet()) {
            Structure structure = context.getObject(entry.getKey(), Structure.class);

            // Track structure as loaded for trajectories
            String structureName = structure.getName();
            TrajectoryLoadStatus status = trajectoryLoadStatus.computeIfAbsent(
                    structureName, k -> new TrajectoryLoadStatus());
            status.structureLoaded = true;

            StorableNMAResult snmar = entry.getValue();

            // initialize for structures to load
            normalModeLoadingCompleteByStructure.put(structure, new AtomicBoolean(false));

            // ========== Slider NMA Range Min/Max
            if (snmar.sliderNmaRangeMin != null && snmar.sliderNmaRangeMin != 0
                    && snmar.sliderNmaRangeMax != null && snmar.sliderNmaRangeMax != 0) {
                setModeRangeSliderValue(structure, snmar.sliderNmaRangeMin, snmar.sliderNmaRangeMax);
            }

            // ========== Structure with Fluctuations
            storableStructuresWithNMAResult.add(new AbstractMap.SimpleEntry<>(entry.getKey(), structure));
            if (storableNMAResultsAndActiveModes.fluctuations.containsKey(entry.getKey())) {
                structuresWithFluctuations.add(structure);
                boolean fluctuationJToggleButtonState = storableNMAResultsAndActiveModes.fluctuations.get(entry.getKey()).toggleFluctuationsButtonState;
                setFluctuationBooleanStructMap(structure, fluctuationJToggleButtonState);
            }

            // Use enhanced processStructure with cross-platform support
            Promise<Object> structurePromise = processStructureEnhanced(structure, snmar, structuresWithFluctuations, workspaceManager)
                    .thenApply(v -> {
                        // Mark NMA data as loaded
                        TrajectoryLoadStatus loadStatus = trajectoryLoadStatus.get(structureName);
                        if (loadStatus != null) {
                            loadStatus.nmaDataLoaded = true;
                        }
                        return null;
                    })
                    .handle((result, ex) -> {
                        if (ex != null) {
                            LOG_NMA.error("Error processing structure: " + structure.getName(), ex);
                            return null;
                        }
                        return result;
                    })
                    .thenCompose(v -> waitForNMAResultAdded(structure))
                    .handle((result, ex) -> {
                        if (ex != null) {
                            LOG_NMA.error("Error processing waitForNMAResultAdded: " + structure.getName(), ex);
                            return null;
                        }
                        return result;
                    })
                    .thenApply(v -> null);

            allProcessingPromises.add(structurePromise);
        }

        Promise<List<Object>> allStructuresProcessed = Promises.all(allProcessingPromises);

        allStructuresProcessed
                .thenCompose(v -> processAdditionalData(storableNMAResultsAndActiveModes, context))
                .handle((result, ex) -> {
                    if (ex != null) {
                        LOG_NMA.error("Error processing additional data", ex);
                    }
                    return null;
                })
                .thenRun(() -> {
                    // TODO Ensure all nmaResultAdded events have been handled?
                    SwingUtilities.invokeLater(() -> {
                        updateUIAndActiveModes(storableNMAResultsAndActiveModes, storableStructuresWithNMAResult, structuresWithFluctuations);
                        setGlobalLoadingFromWorkspace(false);
                        setIsFromWorkspaceVolatile(false);
                        LOG_NMA.info("Workspace loading process completed.");
                    });
                })
                .handle((result, ex) -> {
                    if (ex != null) {
                        LOG_NMA.error("Error during workspace loading", ex);
                    }
                    return null;
                });

        // Wait for all processing to complete before returning
        try {
            allStructuresProcessed.get();
        } catch (Exception e) {
            LOG_NMA.error("Error waiting for all workspace loading tasks to complete", e);
        }
    }

    /**
     * Enhanced version of processStructure that uses cross-platform components
     * with improved error handling and path resolution.
     */
    private Promise<Object> processStructureEnhanced(Structure structure, StorableNMAResult snmar,
            Set<Structure> structuresWithFluctuations, CrossPlatformWorkspaceManager workspaceManager) {

        return computeAsyncTask("Processing " + structure.getName(), () -> {
            LOG_NMA.info("Starting processing for structure: " + structure.getName());
            setComputationState(structure, ComputationState.LOADING_NMA);

            // Try to resolve the NMA file using the cross-platform workspace manager
            Optional<File> resolvedFile = workspaceManager.resolveFilePath(structure, snmar, "nma");

            if (!resolvedFile.isPresent()) {
                LOG_NMA.warn("Standard resolution failed, attempting comprehensive search for: " + structure.getName());

                // Get the PathResolver from the factory
                PathResolver pathResolver = PathResolverFactory.getInstance();

                // Get potential base directories
                List<File> baseDirectories = new ArrayList<>();
                baseDirectories.add(new File(System.getProperty("user.home"), "nmanalyst/caver3"));

                // Add other potential locations
                if (PathSanitizer.isWindowsOS()) {
                    baseDirectories.add(new File("C:\\nmanalyst\\caver3"));
                } else {
                    baseDirectories.add(new File("/Users/" + System.getProperty("user.name") + "/Documents/nmanalyst/caver3"));
                }

                // Search all base directories
                for (File baseDir : baseDirectories) {
                    if (!baseDir.exists() || !baseDir.isDirectory()) {
                        continue;
                    }

                    // Use a more robust search method
                    Optional<File> foundFile = ((CrossPlatformPathResolver) pathResolver)
                            .deepSearchForFile(structure.getName(), "nma");

                    if (foundFile.isPresent()) {
                        resolvedFile = foundFile;
                        LOG_NMA.info("Found file through comprehensive search: " + resolvedFile.get().getAbsolutePath());
                        break;
                    }
                }
            }

            if (!resolvedFile.isPresent()) {
                LOG_NMA.error("Failed to resolve NMA file for structure: " + structure.getName());
                setComputationState(structure, ComputationState.FAILED);

                // Show a more helpful error message
                showFileNotFoundDialog(structure.getName());
                return Promises.failure(new IOException("Failed to resolve NMA file for structure: " + structure.getName()));
            }

            File nmaFile = resolvedFile.get();
            LOG_NMA.info("Resolved NMA file: " + nmaFile.getAbsolutePath());

            // Verify the file is valid before attempting to load
            if (!verifyFileValidity(nmaFile)) {
                LOG_NMA.error("Invalid NMA file: " + nmaFile.getAbsolutePath());
                setComputationState(structure, ComputationState.FAILED);
                return Promises.failure(new IOException("Invalid NMA file: " + nmaFile.getAbsolutePath()));
            }

            return loadNormalModeFileFromFile(nmaFile, structure)
                    .thenCompose(nmaResult -> {
                        if (nmaResult == null) {
                            LOG_NMA.error("NMA result is null for structure: " + structure.getName());
                            setComputationState(structure, ComputationState.FAILED);
                            return Promises.failure(new RuntimeException("NMA result is null for structure: " + structure.getName()));
                        }

                        // Update computation directory to point to the correct location
                        if (nmaResult.getComputationDirectory() == null || !nmaResult.getComputationDirectory().exists()) {
                            nmaResult.setComputationDirectory(nmaFile.getParentFile());
                            LOG_NMA.info("Updated computation directory to: " + nmaFile.getParentFile().getAbsolutePath());
                        }

                        // Complete the loading process
                        return completeNormalModeLoading(structure, nmaResult, structuresWithFluctuations);

                    })
                    .handle((result, ex) -> {
                        if (ex != null) {
                            LOG_NMA.error("Failed to process structure: " + structure.getName(), ex);
                            setComputationState(structure, ComputationState.FAILED);
                            return Promises.failure(ex);
                        }
                        return Promises.success(result);
                    });
        }).handle((result, ex) -> {
            if (ex != null) {
                LOG_NMA.error("Unhandled exception in processStructure for " + structure.getName(), ex);
                return null;
            }
            return result;
        });
    }

    /**
     * Verify that a file is a valid NMA file before attempting to load it.
     */
    private boolean verifyFileValidity(File file) {
        if (file == null || !file.exists() || !file.isFile()) {
            return false;
        }

        // Check basic file properties
        if (file.length() < 100) {  // Too small to be valid
            return false;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            // Read first line which should be a specific header
            String firstLine = reader.readLine();
            if (firstLine == null || !firstLine.contains("Normal modes text file")) {
                return false;
            }

            // Read a few more lines to verify format
            for (int i = 0; i < 4; i++) {
                if (reader.readLine() == null) {
                    return false;
                }
            }

            return true;
        } catch (IOException e) {
            LOG_NMA.error("Error validating NMA file: " + e.getMessage());
            return false;
        }
    }

    /**
     * Show a detailed error dialog when a file is not found.
     */
    private void showFileNotFoundDialog(String structureName) {
        SwingUtilities.invokeLater(() -> {
            File nmanalystDir = new File(System.getProperty("user.home"), "nmanalyst/caver3");

            // Build a helpful message with available options
            StringBuilder message = new StringBuilder();
            message.append("Could not find NMA data file for structure: ").append(structureName).append("\n\n");
            message.append("Please check your nmanalyst directory at:\n");
            message.append(nmanalystDir.getAbsolutePath()).append("\n\n");

            // Add recommendations
            message.append("Recommendations:\n");
            message.append("1. Verify that the workspace was saved correctly\n");
            message.append("2. Check that the structure name matches exactly\n");
            message.append("3. Try re-computing the normal modes\n\n");

            // Add available files information
            message.append(findAvailableFileInfo(nmanalystDir, structureName));

            JOptionPane.showMessageDialog(null,
                    message.toString(),
                    "File Not Found",
                    JOptionPane.ERROR_MESSAGE);
        });
    }

    /**
     * Helper method to complete the normal mode loading process.
     */
    private Promise<Object> completeNormalModeLoading(Structure structure, NMAResult nmaResult,
            Set<Structure> structuresWithFluctuations) {
        try {
            // Wait for mass data to be loaded
            waitForMassDataLoaded(structure);
            LOG_NMA.info("Mass data loaded for structure: " + structure.getName());

            // Set active chain list
            List<String> tempComputedChains = getTempComputedForChainListByStruct(structure);
            if (tempComputedChains != null && !tempComputedChains.isEmpty()) {
                List<Chain> structChains = structure.getChains().stream()
                        .filter(c -> tempComputedChains.contains(c.getIdentifier()))
                        .collect(Collectors.toList());
                setActiveChainListByStruct(structure, structChains);
            }

            // Wait for active chain list to be set
            waitForActiveChainList(structure);

            // Compute fluctuations if needed
            if (structuresWithFluctuations.contains(structure)) {
                // Fix: Convert Promise<Void> to Promise<Object> 
                return computeFluctuationsAsync(structure)
                        .thenApply(v -> (Object) null); // Convert Void to Object
            } else {
                return Promises.success(null);
            }
        } catch (Exception e) {
            LOG_NMA.error("Error completing normal mode loading: " + e.getMessage(), e);
            return Promises.failure(e);
        }
    }

    /**
     * Finds all potential files that could match the structure and file type
     *
     * .
     */
    private File[] findPotentialFiles(File baseDir, String structureName, String fileType) {
        List<File> foundFiles = new ArrayList<>();

        // Clean names for consistent matching
        String cleanStructureName = structureName.replace('\\', '_').replace('/', '_');

        try {
            Files.walkFileTree(baseDir.toPath(), new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    String filename = file.getFileName().toString();
                    if (filename.contains(cleanStructureName) && filename.contains(fileType)) {
                        foundFiles.add(file.toFile());
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            LOG_NMA.error("Error searching for files: " + e.getMessage(), e);
        }

        return foundFiles.toArray(new File[0]);
    }

    /**
     * Generates a summary of available files for error messages.
     */
    private String findAvailableFileInfo(File baseDir, String structureName) {
        StringBuilder sb = new StringBuilder("Available files:\n");

        try {
            List<File> allFiles = new ArrayList<>();
            Files.walkFileTree(baseDir.toPath(), new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    String filename = file.getFileName().toString();
                    if (filename.contains(structureName)) {
                        allFiles.add(file.toFile());
                    }
                    return FileVisitResult.CONTINUE;
                }
            });

            if (allFiles.isEmpty()) {
                sb.append("No files found containing '").append(structureName).append("'\n");
            } else {
                for (File file : allFiles) {
                    sb.append("- ").append(file.getAbsolutePath()).append("\n");
                }
            }
        } catch (IOException e) {
            sb.append("Error scanning for files: ").append(e.getMessage());
        }

        return sb.toString();
    }

    /**
     * Helper method to load an NMA file directly.
     */
    private Promise<NMAResult> loadNormalModeFileFromFile(File file, Structure structure) {
        return computeAsyncTask("Loading NMA file for " + structure.getName(), () -> {
            if (file == null || !file.exists()) {
                throw new IOException("NMA file does not exist: " + (file != null ? file.getAbsolutePath() : "null"));
            }

            CompletableFuture<NMAResult> future = new CompletableFuture<>();

            loadNormalModesAsync(structure, file, result -> {
                if (result != null) {
                    future.complete(result);
                    latestCompletedNMAResultMap.put(structure, result);
                    // Update the computation state to NMA_LOADED
                    setComputationState(structure, ComputationState.NMA_LOADED);
                } else {
                    future.completeExceptionally(new Exception("Failed to load NMA Result"));
                    // Update the computation state to FAILED
                    setComputationState(structure, ComputationState.FAILED);
                }
            });

            return future;
        }).thenCompose(futureFuture -> Promises.from(futureFuture))
                .thenCompose(this::verifyNormalModeData);
    }

    // Helper method to find structure by name
    public Structure findStructureByName(String name) {
        StructureController structureController = Lookup.getDefault().lookup(StructureController.class
        );
        for (Structure s : structureController.getStructures()) {
            if (s.getName().equals(name)) {
                return s;
            }
        }
        return null;
    }

    public void registerTrajectory(String structureName, StorableNMATrajectory trajectory) {
        // Create or update tracking status
        TrajectoryLoadStatus status = trajectoryLoadStatus.computeIfAbsent(
                structureName, k -> new TrajectoryLoadStatus());

        // Store the trajectory for later processing if needed
        //status.pendingTrajectory = trajectory;
        // If prerequisites are already met, process it immediately
        if (status.structureLoaded && status.nmaDataLoaded && !status.trajectoryProcessed) {
            Structure structure = findStructureByName(structureName);
            if (structure != null) {
                queueTrajectoryForProcessing(structure, trajectory);
            }
        }
    }

    public void saveOriginalTrajectorySourceByStructName(String structureName, File sourceFileBeforeRemoval) {
        originalTrajectorySourceByStructName.put(structureName, sourceFileBeforeRemoval);
    }

    /**
     * Processes trajectories from workspace data, with improved error handling
     * and recovery
     */
    private List<Promise<Object>> processTrajectories(StorableNMAResultsAndActiveModes storableData, LoadContext context) {
        LOG_NMA.info("Processing trajectories from workspace");
        List<Promise<Object>> trajectoryPromises = new ArrayList<>();

        // Track which structures already have trajectory tasks
        Set<String> processedStructures = new HashSet<>();

        // Get overall memory monitor to help determine concurrency level
        MemoryMonitor globalMemoryMonitor = new MemoryMonitor(0.85f);

        // Adaptive concurrency based on available memory
        long availableMemory = globalMemoryMonitor.getAvailableMemory();
        int availableProcessors = Runtime.getRuntime().availableProcessors();

        int maxParallelTasks = calculateOptimalConcurrency(availableMemory, availableProcessors);

        LOG_NMA.info("Using up to " + maxParallelTasks + " parallel tasks for trajectory processing "
                + "(available memory: " + formatBytes(availableMemory) + ")");

        // Create a semaphore to limit concurrent processing
        final Semaphore concurrencyLimiter = new Semaphore(maxParallelTasks);

        // Reset cancellation flag
        resetCancellationFlag();

        // Process stored trajectories
        if (storableData.nmaTrajectories != null && !storableData.nmaTrajectories.isEmpty()) {
            // Sort trajectories by structure atom count (process smaller structures first)
            List<Map.Entry<StorableStructure, StorableNMATrajectory>> sortedTrajectories
                    = new ArrayList<>(storableData.nmaTrajectories.entrySet());

            sortedTrajectories.sort((e1, e2) -> {
                Structure s1 = context.getObject(e1.getKey(), Structure.class
                );
                Structure s2 = context.getObject(e2.getKey(), Structure.class
                );
                return Integer.compare(
                        s1 != null ? s1.getAtomCount() : Integer.MAX_VALUE,
                        s2 != null ? s2.getAtomCount() : Integer.MAX_VALUE);
            });

            // Process each trajectory
            for (Map.Entry<StorableStructure, StorableNMATrajectory> entry : sortedTrajectories) {
                try {
                    Structure structure = context.getObject(entry.getKey(), Structure.class
                    );
                    if (structure == null) {
                        LOG_NMA.warn("Could not resolve structure for trajectory, skipping");
                        continue;
                    }

                    String structureName = structure.getName();

                    StorableNMATrajectory storableTrajectory = entry.getValue();
                    if (storableTrajectory == null) {
                        LOG_NMA.warn("Null trajectory data for structure: " + structureName + ", skipping");
                        continue;
                    }

                    // Create a promise that acquires the semaphore before processing and releases it after
                    Promise<Object> trajectoryPromise = Promises.from(CompletableFuture.supplyAsync(() -> {
                        try {
                            // Acquire semaphore (wait if too many concurrent tasks)
                            concurrencyLimiter.acquire();
                            LOG_NMA.debug("Starting trajectory processing for " + structureName
                                    + " (active tasks: " + (maxParallelTasks - concurrencyLimiter.availablePermits())
                                    + "/" + maxParallelTasks + ")");

                            // Update the UI with processing status
                            SwingUtilities.invokeLater(() -> {
                                StatusDisplayer.getDefault().setStatusText(
                                        "Starting trajectory processing for " + structureName);
                            });

                            return structure;
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new CompletionException(e);
                        }
                    }))
                            .thenCompose(struct -> processTrajectory((Structure) struct, storableTrajectory))
                            .thenApply(v -> null)
                            .whenComplete((r, t) -> {
                                // Always release the semaphore
                                concurrencyLimiter.release();
                                if (t != null) {
                                    LOG_NMA.error("Error processing trajectory for " + structureName, t);

                                    // Update UI with error information
                                    SwingUtilities.invokeLater(() -> {
                                        StatusDisplayer.getDefault().setStatusText(
                                                "Error processing trajectory for " + structureName);
                                    });
                                } else {
                                    LOG_NMA.debug("Finished trajectory processing for " + structureName
                                            + " (active tasks: " + (maxParallelTasks - concurrencyLimiter.availablePermits())
                                            + "/" + maxParallelTasks + ")");

                                    // Update UI with completion status
                                    SwingUtilities.invokeLater(() -> {
                                        StatusDisplayer.getDefault().setStatusText(
                                                "Completed trajectory processing for " + structureName);
                                    });
                                }
                            });

                    processedStructures.add(structureName);

                    trajectoryPromises.add(trajectoryPromise);
                } catch (Exception e) {
                    LOG_NMA.error("Error setting up trajectory processing for structure: "
                            + entry.getKey().name, e);
                    // Continue with other trajectories even if one fails
                }
            }
        }

        // Process pending trajectories from manifests that aren't already being processed
        for (Map.Entry<StorableStructure, StorableNMATrajectory> entry : pendingTrajectories.entrySet()) {
            Structure structure = context.getObject(entry.getKey(), Structure.class
            );
            if (structure == null) {
                LOG_NMA.warn("Could not resolve structure for trajectory, skipping");
                continue;
            }

            String structureName = structure.getName();

            // Skip if we're already processing this structure
            if (processedStructures.contains(structureName)) {
                LOG_NMA.info("Skipping manifest trajectory for " + structureName
                        + " as it's already being processed from stored data");
                continue;
            }

            try {
                StorableNMATrajectory storableTrajectory = entry.getValue();
                if (storableTrajectory == null) {
                    LOG_NMA.warn("Null trajectory data for structure: " + structureName + ", skipping");
                    continue;
                }

                // Create a promise that acquires the semaphore before processing and releases it after
                Promise<Object> trajectoryPromise = Promises.from(CompletableFuture.supplyAsync(() -> {
                    try {
                        // Acquire semaphore (wait if too many concurrent tasks)
                        concurrencyLimiter.acquire();
                        LOG_NMA.debug("Starting trajectory processing for " + structureName
                                + " (active tasks: " + (maxParallelTasks - concurrencyLimiter.availablePermits())
                                + "/" + maxParallelTasks + ")");

                        return structure;
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new CompletionException(e);
                    }
                }))
                        .thenCompose(struct -> processTrajectory((Structure) struct, storableTrajectory))
                        .thenApply(v -> null)
                        .whenComplete((r, t) -> {
                            // Always release the semaphore
                            concurrencyLimiter.release();

                            if (t != null) {
                                LOG_NMA.error("Error processing trajectory for " + structureName, t);

                                // Update UI with error information
                                SwingUtilities.invokeLater(() -> {
                                    StatusDisplayer.getDefault().setStatusText(
                                            "Error processing trajectory for " + structureName);
                                });
                            } else {
                                LOG_NMA.debug("Finished trajectory processing for " + structureName
                                        + " (active tasks: " + (maxParallelTasks - concurrencyLimiter.availablePermits())
                                        + "/" + maxParallelTasks + ")");

                                // Update UI with completion status
                                SwingUtilities.invokeLater(() -> {
                                    StatusDisplayer.getDefault().setStatusText(
                                            "Completed trajectory processing for " + structureName);
                                });
                            }
                        });

                processedStructures.add(structureName);

                trajectoryPromises.add(trajectoryPromise);
            } catch (Exception e) {
                LOG_NMA.error("Error setting up trajectory processing for structure: "
                        + entry.getKey().name, e);
                // Continue with other trajectories even if one fails
            }
        }

        // Clear pending queue after processing
        pendingTrajectories.clear();

        LOG_NMA.info("Set up processing for " + trajectoryPromises.size() + " trajectories");
        return trajectoryPromises;
    }

    /**
     * Calculate optimal concurrency level based on available memory and
     * processors
     */
    private int calculateOptimalConcurrency(long availableMemory, int availableProcessors) {
        // Base concurrency on CPU cores
        int baseConcurrency = Math.max(1, availableProcessors / 2);

        // Adjust based on available memory
        if (availableMemory < 1073741824L) { // < 1GB
            return 1; // Single task for very limited memory
        } else if (availableMemory < 4294967296L) { // < 4GB
            return Math.min(2, baseConcurrency); // At most 2 concurrent tasks
        } else if (availableMemory < 8589934592L) { // < 8GB
            return Math.min(3, baseConcurrency); // At most 3 concurrent tasks
        } else {
            return Math.min(4, baseConcurrency); // At most 4 concurrent tasks
        }
    }

    /**
     * Queue a trajectory for processing in a non-blocking way
     */
    private void queueTrajectoryForProcessing(Structure structure, StorableNMATrajectory trajectory) {
        LOG_NMA.info("Queueing trajectory for processing: " + structure.getName());

        // Use a specific request processor for trajectory tasks
        RequestProcessor.getDefault().post(() -> {
            try {
                // Process the trajectory
                processTrajectory(structure, trajectory).get();
            } catch (Exception e) {
                LOG_NMA.error("Error processing queued trajectory for " + structure.getName(), e);
            }
        });

    }

    /**
     * Status tracking class for trajectory loading prerequisites with enhanced
     * memory management and batch processing support
     */
    private static class TrajectoryLoadStatus {
        // Basic loading status

        boolean structureLoaded = false;
        boolean nmaDataLoaded = false;
        boolean trajectoryProcessed = false;

        // Enhanced memory management tracking
        volatile boolean memoryPressureDetected = false;
        volatile int currentBatchSize = 0;
        volatile int totalBatches = 0;
        volatile int completedBatches = 0;
        volatile float progressPercentage = 0f;

        // Processing details
        volatile long processingStartTime = 0;
        volatile boolean processingCancelled = false;
        volatile boolean usingRecomputation = false;

        // Thread-safe progress update
        synchronized void updateProgress(int completed, int total) {
            this.completedBatches = completed;
            this.totalBatches = total;
            this.progressPercentage = (total > 0) ? ((float) completed / total) * 100f : 0f;
        }

        // Start processing
        synchronized void startProcessing(boolean useRecomputation, int initialBatchSize) {
            this.processingStartTime = System.currentTimeMillis();
            this.processingCancelled = false;
            this.usingRecomputation = useRecomputation;
            this.currentBatchSize = initialBatchSize;
            this.completedBatches = 0;
            this.progressPercentage = 0f;
        }

        // Check if processing can be started
        synchronized boolean canStartProcessing() {
            return structureLoaded && nmaDataLoaded && !trajectoryProcessed;
        }

        // Mark as completed
        synchronized void markCompleted() {
            this.trajectoryProcessed = true;
            this.progressPercentage = 100f;
        }

        // Handle memory pressure event
        synchronized void handleMemoryPressure() {
            this.memoryPressureDetected = true;
            this.currentBatchSize = Math.max(1, this.currentBatchSize / 2);
        }

        // Cancel processing
        synchronized void cancelProcessing() {
            this.processingCancelled = true;
        }

        // Check if cancelled
        synchronized boolean isCancelled() {
            return processingCancelled;
        }

        // Get processing duration in seconds
        synchronized long getProcessingDurationSeconds() {
            if (processingStartTime == 0) {
                return 0;
            }
            return (System.currentTimeMillis() - processingStartTime) / 1000;
        }

        // Get detailed status information for logging
        synchronized String getDetailedStatus() {
            StringBuilder status = new StringBuilder();
            status.append("Structure loaded: ").append(structureLoaded);
            status.append(", NMA data loaded: ").append(nmaDataLoaded);
            status.append(", Trajectory processed: ").append(trajectoryProcessed);
            status.append(", Progress: ").append(String.format("%.1f", progressPercentage)).append("%");

            if (processingStartTime > 0) {
                status.append(", Running for: ").append(getProcessingDurationSeconds()).append("s");
            }

            if (usingRecomputation) {
                status.append(" (recomputation mode)");
            } else {
                status.append(" (batch size: ").append(currentBatchSize).append(")");
            }

            if (memoryPressureDetected) {
                status.append(" [memory pressure detected]");
            }

            return status.toString();
        }
    }

    /**
     * Advanced memory monitor that adapts thresholds based on structure
     * characteristics
     */
    private class AdaptiveMemoryMonitor extends MemoryMonitor {

        private final int atomCount;
        private final int snapshotCount;
        private float currentThreshold;

        public AdaptiveMemoryMonitor(Structure structure, int snapshotCount) {
            // Start with base threshold
            super(0.8f);
            this.atomCount = structure.getAtomCount();
            this.snapshotCount = snapshotCount;

            // Adapt threshold based on structure size
            adjustThresholdForStructure();
        }

        private void adjustThresholdForStructure() {
            // For very large structures, be more conservative
            if (atomCount > 50000) {
                currentThreshold = 0.7f;
            } // For medium structures, use standard threshold
            else if (atomCount > 10000) {
                currentThreshold = 0.8f;
            } // For small structures, can be more aggressive
            else {
                currentThreshold = 0.85f;
            }

            // Adjust further based on snapshot count
            if (snapshotCount > 100) {
                currentThreshold -= 0.05f;
            }

            LOG_NMA.debug("Adjusted memory threshold to " + (currentThreshold * 100) + "% based on structure size");
        }

        @Override
        public boolean isMemoryLow() {
            return getCurrentMemoryUsage() > currentThreshold;
        }

        /**
         * Calculate appropriate batch size based on structure characteristics
         */
        public int calculateAdaptiveBatchSize(int currentBatch) {
            // Get available memory (with safety margin)
            long usableMemory = (long) (getAvailableMemory() * 0.8);

            // Bytes per atom per snapshot (Vector3f = 12 bytes + overhead)
            long bytesPerAtomPerSnapshot = 24;

            // First batch is small to establish baseline
            if (currentBatch == 0) {
                int initialBatchSize = Math.max(1, (int) (usableMemory / (bytesPerAtomPerSnapshot * atomCount * 2)));
                return Math.min(initialBatchSize, 50);
            }

            // Adjust subsequent batches based on memory pressure
            int standardBatchSize = Math.max(1, (int) (usableMemory / (bytesPerAtomPerSnapshot * atomCount)));

            // Increase gradually if no memory pressure detected
            if (!isMemoryLow()) {
                float growthFactor = Math.min(1.5f, 1.0f + (0.1f * currentBatch));
                return Math.min((int) (standardBatchSize * growthFactor), 100);
            } // Decrease if memory pressure detected
            else {
                return Math.max(1, standardBatchSize / 2);
            }
        }
    }

    /**
     * Handle the case where a structure has a trajectory but no NMA data This
     * can happen if the workspace was corrupted or partially loaded
     */
    private void handleOrphanedTrajectory(Structure structure, StorableNMATrajectory trajectory) {
        LOG_NMA.warn("Structure " + structure.getName() + " has trajectory data but no NMA data");

        // Get or create trajectory load status
        TrajectoryLoadStatus status = trajectoryLoadStatus.computeIfAbsent(
                structure.getName(), k -> new TrajectoryLoadStatus());

        // Check if we can still apply the trajectory without NMA data
        if (trajectory.persistAtomPositions) {

            // Create adaptive memory monitor
            AdaptiveMemoryMonitor memoryMonitor = new AdaptiveMemoryMonitor(
                    structure, trajectory.snapshotCount);
            memoryMonitor.start();

            try {
                LOG_NMA.info("Attempting to apply trajectory without NMA data");
                // Apply optimized batched loading
                applyTrajectoryDataBatchedOptimized(structure, trajectory, memoryMonitor, status);

                // Set active mode numbers for future reference
                if (trajectory.activeTrajectoryModes != null && !trajectory.activeTrajectoryModes.isEmpty()) {
                    setActiveTrajectoryModes(structure, trajectory.activeTrajectoryModes);
                }

                LOG_NMA.info("Successfully applied orphaned trajectory to " + structure.getName());
            } catch (Exception e) {
                LOG_NMA.error("Failed to apply orphaned trajectory", e);
            }
        } else {
            LOG_NMA.warn("Cannot apply orphaned trajectory without stored positions");

            // Show user notification
            SwingUtilities.invokeLater(() -> {
                JOptionPane.showMessageDialog(null,
                        "The trajectory for structure " + structure.getName()
                        + " could not be loaded because the normal mode data is missing.",
                        "Trajectory Loading Error",
                        JOptionPane.WARNING_MESSAGE);
            });
        }
    }

    /**
     * Enhanced trajectory processing method with memory management and adaptive
     * batch sizing
     *
     * @param structure The structure to process trajectory for
     * @param storableTrajectory The trajectory data to process
     * @return A Promise that completes when trajectory processing is done
     */
    private Promise<Void> processTrajectory(Structure structure, StorableNMATrajectory storableTrajectory) {
        String structureName = structure.getName();
        LOG_NMA.info("Processing trajectory for: " + structureName);

        // Get or create trajectory load status
        TrajectoryLoadStatus status = trajectoryLoadStatus.computeIfAbsent(
                structureName, k -> new TrajectoryLoadStatus());

        // Verify trajectory data integrity
        if (!verifyTrajectoryData(structure, storableTrajectory)) {
            LOG_NMA.error("Trajectory data verification failed for: " + structureName);
            return Promises.failure(new IllegalStateException("Invalid trajectory data"));
        }

        // Create a CompletableFuture to handle the asynchronous processing
        CompletableFuture<Void> future = new CompletableFuture<>();

        // Process on background thread
        RequestProcessor.getDefault().post(() -> {
            try {
                structureController.lockStructureWrite(structure);
                try {
                    // Check for orphaned trajectory (no NMA data)
                    Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);
                    if (!nmaResult.isPresent() && !storableTrajectory.persistAtomPositions) {
                        LOG_NMA.warn("No NMA data found for trajectory that requires recomputation: " + structureName);
                        handleOrphanedTrajectory(structure, storableTrajectory);
                        future.complete(null);
                        return;
                    }

                    // Decide whether to load or recompute based on memory and data
                    boolean shouldRecompute = shouldRecomputeTrajectory(structure, storableTrajectory);

                    // Update UI with processing information
                    updateTrajectoryProcessingUI(structure, shouldRecompute);

                    if (shouldRecompute) {
                        // Recomputation pathway
                        LOG_NMA.info("Recomputing trajectory for: " + structureName);
                        status.startProcessing(true, 0);

                        // Find active modes based on stored mode numbers
                        List<NMA> activeModes = findActiveModesFromTrajectory(structure, storableTrajectory);

                        if (activeModes.isEmpty()) {
                            LOG_NMA.error("No active modes found for trajectory recomputation: " + structureName);
                            future.completeExceptionally(new IllegalStateException("No active modes found"));
                            return;
                        }

                        // Compute the trajectory
                        boolean success = computeTrajectory(
                                structure,
                                activeModes,
                                storableTrajectory.amplitude,
                                storableTrajectory.trajRangeNegPos);

                        if (success) {
                            // Update structure properties
                            structure.setCurrentFrame(storableTrajectory.initialSnapshotId);
                            structureController.updateStructure(structure);
                            status.markCompleted();
                            future.complete(null);

                            // Update UI with success notification
                            SwingUtilities.invokeLater(() -> {
                                StatusDisplayer.getDefault().setStatusText(
                                        "Trajectory computation completed for " + structureName);
                            });
                        } else {
                            LOG_NMA.error("Trajectory computation failed for: " + structureName);
                            future.completeExceptionally(new Exception("Computation failed"));
                        }
                    } else {
                        // Loading pathway
                        LOG_NMA.info("Loading trajectory data for: " + structureName);

                        // Create adaptive memory monitor
                        AdaptiveMemoryMonitor memoryMonitor = new AdaptiveMemoryMonitor(
                                structure, storableTrajectory.snapshotCount);
                        memoryMonitor.start();

                        try {
                            // Apply optimized batched loading
                            applyTrajectoryDataBatchedOptimized(structure, storableTrajectory, memoryMonitor, status);

                            // Update structure properties
                            structure.setCurrentFrame(storableTrajectory.initialSnapshotId);
                            structureController.updateStructure(structure);

                            status.markCompleted();
                            future.complete(null);

                            // Update UI with success notification
                            SwingUtilities.invokeLater(() -> {
                                StatusDisplayer.getDefault().setStatusText(
                                        "Trajectory loading completed for " + structureName);
                            });
                        } finally {
                            memoryMonitor.stop();
                        }
                    }
                } catch (OutOfMemoryError oome) {
                    LOG_NMA.error("Out of memory during trajectory processing for: " + structureName, oome);

                    // Fall back to recomputation if we got OOM
                    try {
                        LOG_NMA.info("Memory error detected, falling back to recomputation");
                        scheduleTrajectoryRecomputation(structure, storableTrajectory);
                        future.complete(null);
                    } catch (Exception e) {
                        future.completeExceptionally(e);
                    }
                } catch (CancellationException ce) {
                    LOG_NMA.info("Trajectory processing cancelled for: " + structureName);
                    future.completeExceptionally(ce);
                } catch (Exception e) {
                    LOG_NMA.error("Error processing trajectory for: " + structureName, e);

                    // Try recovery strategies based on error type
                    if (e instanceof IOException) {
                        LOG_NMA.info("I/O error, retrying with minimal batch size");
                        try {
                            status.currentBatchSize = 1; // Minimal batch size

                            AdaptiveMemoryMonitor memoryMonitor = new AdaptiveMemoryMonitor(structure, storableTrajectory.snapshotCount);
                            memoryMonitor.start();

                            try {
                                // Try again with minimal batch size
                                applyTrajectoryDataBatchedOptimized(structure, storableTrajectory, memoryMonitor, status);

                                // Update structure properties
                                structure.setCurrentFrame(storableTrajectory.initialSnapshotId);
                                structureController.updateStructure(structure);

                                status.markCompleted();
                                future.complete(null);
                            } finally {
                                memoryMonitor.stop();
                            }
                        } catch (Exception retryEx) {
                            LOG_NMA.error("Recovery attempt failed", retryEx);
                            future.completeExceptionally(retryEx);
                        }
                    } else {
                        future.completeExceptionally(e);
                    }
                } finally {
                    structureController.unlockStructureWrite(structure);
                }
            } catch (Exception e) {
                LOG_NMA.error("Unexpected error in trajectory processing for: " + structureName, e);
                future.completeExceptionally(e);
            }
        });

        // Return a Promise that wraps the CompletableFuture
        return Promises.from(future);
    }

    /**
     * Find active modes from a stored trajectory for recomputation
     */
    private List<NMA> findActiveModesFromTrajectory(Structure structure, StorableNMATrajectory trajectory) {
        List<NMA> activeModes = new ArrayList<>();

        // Skip if no active trajectory modes
        if (trajectory.activeTrajectoryModes == null || trajectory.activeTrajectoryModes.isEmpty()) {
            return activeModes;
        }

        // Try to find latest NMA result
        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);
        if (!nmaResult.isPresent()) {
            LOG_NMA.warn("No NMA result found for trajectory recomputation for: " + structure.getName());
            return activeModes;
        }

        // Get all modes from NMA result
        List<NMA> allModes = nmaResult.get().getNMAs().getNMAList();

        // Filter modes based on trajectory mode numbers
        for (NMA mode : allModes) {
            // Note: Mode numbers in UI are 1-based, but internally 0-based
            int modeNumber = mode.getNumber() + 1;
            if (trajectory.activeTrajectoryModes.contains(modeNumber)) {
                activeModes.add(mode);
            }
        }

        LOG_NMA.info("Found " + activeModes.size() + " active modes for trajectory recomputation");
        return activeModes;
    }

    /**
     * Handle extremely large structures that might cause OutOfMemoryError even
     * with batched processing
     */
    private boolean handleExtremelyLargeStructure(Structure structure, StorableNMATrajectory trajectory) {
        int atomCount = structure.getAtomCount();
        int snapshotCount = trajectory.snapshotCount;

        // Calculate estimated memory requirements
        long estimatedMemoryPerSnapshot = atomCount * 20L + 1024; // 20 bytes per atom + overhead
        long totalMemoryRequired = estimatedMemoryPerSnapshot * snapshotCount;

        // Available memory
        Runtime runtime = Runtime.getRuntime();
        long maxMemory = runtime.maxMemory();

        // If structure would require more than 80% of max heap even with batching
        if (totalMemoryRequired > maxMemory * 0.8) {
            LOG_NMA.warn("Structure " + structure.getName() + " is extremely large and may cause memory issues");
            LOG_NMA.warn("Estimated memory requirement: " + formatBytes(totalMemoryRequired)
                    + ", available: " + formatBytes(maxMemory));

            // Prompt user for decision
            AtomicBoolean proceedWithLoading = new AtomicBoolean(false);

            try {
                SwingUtilities.invokeAndWait(() -> {
                    String message = "Structure " + structure.getName() + " has " + atomCount
                            + " atoms and " + snapshotCount + " snapshots.\n"
                            + "Loading this trajectory may require substantial memory ("
                            + formatBytes(totalMemoryRequired) + ").\n\n"
                            + "How would you like to proceed?";

                    Object[] options = {"Load Trajectory", "Recompute Trajectory", "Skip"};

                    int choice = JOptionPane.showOptionDialog(null, message,
                            "Large Trajectory Warning",
                            JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE,
                            null, options, options[1]);

                    if (choice == 0) {
                        // User chose to load anyway
                        proceedWithLoading.set(true);
                    } else if (choice == 1) {
                        // User chose to recompute
                        scheduleTrajectoryRecomputation(structure, trajectory);
                    }
                    // choice == 2 or -1 (closed dialog) means skip
                });
            } catch (Exception e) {
                LOG_NMA.error("Error showing large structure warning", e);
                return false;
            }

            return proceedWithLoading.get();
        }

        // Structure is large but manageable with batching
        return true;
    }

    /**
     * Update UI to show trajectory processing status
     */
    private void updateTrajectoryProcessingUI(Structure structure, boolean isRecomputing) {
        SwingUtilities.invokeLater(() -> {
            // Update status bar
            StatusDisplayer.getDefault().setStatusText(
                    (isRecomputing ? "Recomputing" : "Loading")
                    + " trajectory for " + structure.getName());

            // Find and update NMA TopComponent
            NMATopComponent nmaTC = (NMATopComponent) WindowManager.getDefault()
                    .findTopComponent(NMATopComponent.UNIQUE_NAME);

            if (nmaTC != null) {
                nmaTC.updateProgressBar(0,
                        (isRecomputing ? "Recomputing" : "Loading") + " trajectory");
            }
        });
    }

    /**
     * Report trajectory loading progress to the user.
     */
    private void reportTrajectoryProgress(Structure structure, int current, int total) {
        final int percentage = (int) ((current / (double) total) * 100);
        final String message = "Loading trajectory for " + structure.getName()
                + " (" + percentage + "%)";

        SwingUtilities.invokeLater(() -> {
            // Update status bar
            StatusDisplayer.getDefault().setStatusText(message);

            // Update any progress indicator in UI
            NMATopComponent nmaTC = (NMATopComponent) WindowManager.getDefault()
                    .findTopComponent(NMATopComponent.UNIQUE_NAME);
            if (nmaTC != null) {
                nmaTC.updateProgressBar(percentage, message);
            }
        });

    }

    /**
     * Enhanced progress tracking with estimated time remaining.
     */
    private class ProgressTracker {

        private final long startTimeMs;
        private final int totalSteps;
        private final String operationName;
        private int currentStep = 0;
        private long lastUpdateTimeMs = 0;
        private static final int UPDATE_INTERVAL_MS = 500; // Limit UI updates to every 500ms

        public ProgressTracker(int totalSteps, String operationName) {
            this.startTimeMs = System.currentTimeMillis();
            this.totalSteps = totalSteps;
            this.operationName = operationName;
            this.lastUpdateTimeMs = startTimeMs;
        }

        public void update(int step) {
            this.currentStep = step;

            // Limit frequency of UI updates to avoid overwhelming the EDT
            long currentTimeMs = System.currentTimeMillis();
            if (currentTimeMs - lastUpdateTimeMs < UPDATE_INTERVAL_MS && step < totalSteps) {
                return;
            }

            lastUpdateTimeMs = currentTimeMs;

            // Calculate percentage and estimate remaining time
            int percentage = (int) (100.0 * step / totalSteps);

            // Only estimate time if we have made some progress
            String timeEstimate = "";
            if (step > totalSteps / 10) {
                long elapsedMs = currentTimeMs - startTimeMs;
                long estimatedTotalMs = (long) ((double) elapsedMs * totalSteps / step);
                long remainingMs = Math.max(0, estimatedTotalMs - elapsedMs);

                // Format time remaining
                if (remainingMs > 60000) {
                    timeEstimate = String.format(" - About %d min remaining", remainingMs / 60000);
                } else {
                    timeEstimate = String.format(" - About %d sec remaining", remainingMs / 1000);
                }
            }

            final String statusMessage = operationName + ": " + percentage + "%" + timeEstimate;

            // Update UI on EDT
            SwingUtilities.invokeLater(() -> {
                StatusDisplayer.getDefault().setStatusText(statusMessage);

                // Update progress bar if available
                NMATopComponent nmaTC = (NMATopComponent) WindowManager.getDefault()
                        .findTopComponent(NMATopComponent.UNIQUE_NAME);
                if (nmaTC != null) {
                    nmaTC.updateProgressBar(percentage, statusMessage);
                }
            });
        }

        public void complete() {
            final String statusMessage = operationName + " completed successfully";

            SwingUtilities.invokeLater(() -> {
                StatusDisplayer.getDefault().setStatusText(statusMessage);

                // Complete progress bar if available
                NMATopComponent nmaTC = (NMATopComponent) WindowManager.getDefault()
                        .findTopComponent(NMATopComponent.UNIQUE_NAME);
                if (nmaTC != null) {
                    nmaTC.updateProgressBar(100, statusMessage);
                }
            });
        }
    }

    /**
     * Format bytes to human-readable string.
     */
    private String formatBytes(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        int exp = (int) (Math.log(bytes) / Math.log(1024));
        String pre = "KMGTPE".charAt(exp - 1) + "";
        return String.format("%.1f %sB", bytes / Math.pow(1024, exp), pre);
    }

    /**
     * Propagates a mode pattern (from a combination or single mode) to all
     * structures in comparative mode. This method centralizes the propagation
     * logic used by both TopComponents when changes need to be applied
     * globally.
     *
     * @param sourceStruct The structure from which the pattern originates
     * @param sourceCombination The combination to propagate (null if sourceMode
     * is provided)
     * @param sourceMode The single mode to propagate (null if sourceCombination
     * is provided)
     * @param lowerValue The lower slider value to use
     * @param upperValue The upper slider value to use
     * @param updateGUI Whether to update UI components after propagation
     * @return True if the propagation succeeded, false otherwise
     */
    public boolean propagateModePatternsInComparativeMode(Structure sourceStruct,
            NMACombination sourceCombination, NMA sourceMode,
            int lowerValue, int upperValue, boolean updateGUI) {

        // Only proceed if in comparative mode
        if (!isComparativeModeFlucts) {
            return false;
        }

        // Extract mode numbers from source (combination or single mode)
        List<Integer> patternModeNumbers = new ArrayList<>();
        if (sourceCombination != null && !sourceCombination.getNmaSet().isEmpty()) {
            patternModeNumbers = sourceCombination.getNmaSet().stream()
                    .map(NMA::getNumber)
                    .collect(Collectors.toList());
        } else if (sourceMode != null) {
            patternModeNumbers.add(sourceMode.getNumber());
        }

        if (patternModeNumbers.isEmpty()) {
            return false;  // No pattern to propagate
        }

        // Calculate slider bounds based on the pattern
        int minModeNumber = Collections.min(patternModeNumbers);
        int maxModeNumber = Collections.max(patternModeNumbers);

        // If no explicit slider values were provided, use pattern bounds
        if (lowerValue <= 0 || upperValue <= 0) {
            lowerValue = minModeNumber + 1;  // Add 1 for UI display (1-based)
            upperValue = maxModeNumber + 1;
        }

        // Get all structures with fluctuation data
        Set<Structure> structuresToUpdate = structureController.getStructures().stream()
                .filter(this::hasFluctuationData)
                .collect(Collectors.toSet());

        if (structuresToUpdate.isEmpty()) {
            return false;
        }

        // For each target structure
        for (Structure targetStruct : structuresToUpdate) {
            // Skip source structure if requested by caller
            if (targetStruct == sourceStruct && !updateGUI) {
                continue;
            }

            // Update slider values in the controller
            setModeRangeSliderComparativeFluctsValue(targetStruct, lowerValue, upperValue);
            initialLowerSliderValueMapByStruct.put(targetStruct, lowerValue);
            initialUpperSliderValueMapByStruct.put(targetStruct, upperValue);

            // Get modes matching the pattern for this structure
            List<NMA> newModeList;
            if (!patternModeNumbers.isEmpty()) {
                // Get all modes in range for this structure
                List<NMA> allModesInRange = loadModesFromSliderRange(targetStruct, lowerValue - 1, upperValue);

                // Filter to match pattern
                List<NMA> matchingModes = new ArrayList<>();
                for (NMA mode : allModesInRange) {
                    if (patternModeNumbers.contains(mode.getNumber())) {
                        matchingModes.add(mode);
                    }
                }

                // Use matching modes if found, otherwise use the full range
                newModeList = !matchingModes.isEmpty() ? matchingModes : allModesInRange;
            } else {
                // No pattern, use slider range
                newModeList = loadModesFromSliderRange(targetStruct, lowerValue - 1, upperValue);
            }

            // Create and set appropriate combination or mode
            if (newModeList.size() > 1) {
                LinkedHashSet<NMA> set = new LinkedHashSet<>(newModeList);
                NMACombination newComb = new NMACombination(
                        generateNMACombinationId(),
                        targetStruct,
                        set,
                        Color.CYAN
                );

                // Set without firing events to avoid loops
                setActiveCombinationByStruct(targetStruct, newComb, false, false);

                // Update list selection maps
                setActiveNmaListSelMapByStruct(targetStruct, newModeList, true);
                setNmaListSelIndexMapByStruct(targetStruct, new HashSet<>());
            } else if (newModeList.size() == 1) {
                // Set single mode
                setActiveModeByStruct(targetStruct, newModeList.get(0), false);

                // Update list selection maps
                setActiveNmaListSelMapByStruct(targetStruct, newModeList, true);
                setNmaListSelIndexMapByStruct(targetStruct, new HashSet<>());
            }
        }

        // Update UI if requested
        if (updateGUI) {
            updateTopComponentsAfterPropagation(lowerValue, upperValue);
        }

        return true;
    }

    /**
     * Propagates a null combination (clearing all selections) to all structures
     * in comparative mode.
     *
     * @param updateGUI Whether to update UI components after propagation
     * @return True if the propagation succeeded, false otherwise
     */
    public boolean propagateNullCombinationInComparativeMode(boolean updateGUI) {
        if (!isComparativeModeFlucts) {
            return false;
        }

        // Get all structures with fluctuation data
        Set<Structure> structuresToUpdate = structureController.getStructures().stream()
                .filter(this::hasFluctuationData)
                .collect(Collectors.toSet());

        if (structuresToUpdate.isEmpty()) {
            return false;
        }

        // Clear combinations for all structures
        for (Structure targetStruct : structuresToUpdate) {
            removeActiveCombination(targetStruct, false);

            // Also clear any active mode
            if (getActiveModeByStruct(targetStruct) != null) {
                removeModeInActiveModeStructMap(targetStruct, false);
            }

            // Clear selection indices
            setNmaListSelIndexMapByStruct(targetStruct, new HashSet<>());
        }

        // Update UI if requested
        if (updateGUI) {
            updateTopComponentsAfterPropagation(0, 0);
        }

        return true;
    }

    /**
     * Helper method to update both TopComponents after a propagation operation.
     * This ensures the UI reflects the changes made by propagation.
     *
     * @param lowerValue Lower value of the slider range
     * @param upperValue Upper value of the slider range
     */
    private void updateTopComponentsAfterPropagation(int lowerValue, int upperValue) {
        SwingUtilities.invokeLater(() -> {
            // Update NMATopComponent
            NMATopComponent nmaTC = (NMATopComponent) WindowManager.getDefault().findTopComponent(NMATopComponent.UNIQUE_NAME);
            if (nmaTC != null && nmaTC.isOpened()) {
                // If valid slider values were provided, update the slider
                if (lowerValue > 0 && upperValue > 0) {
                    nmaTC.syncComparativeSliderFromController(getSelectedStructure(), lowerValue, upperValue);
                }
                nmaTC.refreshAfterComparativePropagation();
            }

            // Update FluctuationTopComponent
            FluctuationTopComponent fluctTC = (FluctuationTopComponent) WindowManager.getDefault().findTopComponent(FluctuationTopComponent.UNIQUE_NAME);
            if (fluctTC != null && fluctTC.isOpened()) {
                if (lowerValue > 0 && upperValue > 0) {
                    fluctTC.syncComparativeSliderFromMain(lowerValue, upperValue);
                }
                fluctTC.refresh();
            }
        });
    }

    /**
     * Returns true if the provided combination is discontinuous (i.e. its modes
     * do not form a continuous sequence).
     */
    public boolean isDiscontinuousCombinationNmaSet(Set<NMA> activeCombModeSet) {
        if (activeCombModeSet == null || activeCombModeSet.size() < 2) {
            return false;
        }

        List<NMA> modes = new ArrayList<>(activeCombModeSet);
        modes.sort(Comparator.comparingInt(NMA::getNumber));

        for (int i = 1; i < modes.size(); i++) {
            if (modes.get(i).getNumber() > modes.get(i - 1).getNumber() + 1) {
                return true;
            }
        }
        return false;
    }

    /**
     * Determines whether to use a saved discontinuous combination or reload
     * from slider range. This method handles various slider interaction
     * scenarios with discontinuous selections, with special handling for range
     * expansion to add newly included modes.
     *
     * @param structure The protein structure
     * @param nmaCombination The current active combination (may be null)
     * @param lowerValue The lower bound of the slider
     * @param upperValue The upper bound of the slider
     * @return A list of NMAs to use based on the decision
     */
    public List<NMA> useSavedDiscontinuousCombOrReloadFromSlider(Structure structure, Set<NMA> nmaCombinationModeSet,
            Integer lowerValue, Integer upperValue) {
        // Check if we have a valid discontinuous combination
        boolean hasValidDiscontinuousComb = false;
        if (nmaCombinationModeSet != null) {
            hasValidDiscontinuousComb = isDiscontinuousCombinationNmaSet(nmaCombinationModeSet);
        }

        // Get the previous slider range for this structure, if available
        Integer previousLower = initialLowerSliderValueMapByStruct.get(structure);
        Integer previousUpper = initialUpperSliderValueMapByStruct.get(structure);

        // If we don't have previous values, use current values
        if (previousLower == null || previousUpper == null) {
            previousLower = lowerValue;
            previousUpper = upperValue;
        }

        // Get the resulting mode list based on the interaction
        List<NMA> newModeList;
        List<NMA> combinationModeLsitForStructure;

        // Check if the combination is from a different structure
        boolean isCrossStructureCombination = false;
        if (nmaCombinationModeSet != null && !nmaCombinationModeSet.isEmpty()) {
            NMA firstMode = nmaCombinationModeSet.iterator().next();
            if (firstMode.getStructure() != structure) {
                isCrossStructureCombination = true;
            }
        }

        if (isCrossStructureCombination) {
            // Special handling for cross-structure combination (in comparative mode)

            // Extract mode numbers from the source combination
            List<Integer> patternModeNumbers = new ArrayList<>();
            for (NMA mode : nmaCombinationModeSet) {
                patternModeNumbers.add(mode.getNumber());
            }

            // Get all modes in the slider range for this structure
            List<NMA> allModesInRange = loadModesFromSliderRange(structure, lowerValue - 1, upperValue);

            // Match modes by number
            combinationModeLsitForStructure = new ArrayList<>();
            for (NMA mode : allModesInRange) {
                if (patternModeNumbers.contains(mode.getNumber())) {
                    combinationModeLsitForStructure.add(mode);
                }
            }

            // If no matching modes found, fall back to all modes in range
            if (combinationModeLsitForStructure.isEmpty()) {
                combinationModeLsitForStructure = allModesInRange;
            }
        } else {
            combinationModeLsitForStructure = new ArrayList<>(nmaCombinationModeSet);
        }

        if (hasValidDiscontinuousComb) {
            // Normal case - same structure with valid discontinuous combination

            // Determine how the range changed
            boolean lowerDecreased = lowerValue < previousLower;
            boolean upperIncreased = upperValue > previousUpper;
            boolean rangeNarrowed = lowerValue > previousLower || upperValue < previousUpper;
            boolean rangeShifted = false;

            if (previousLower != null && previousUpper != null
                    && lowerValue != null && upperValue != null) {
                rangeShifted = (!lowerValue.equals(previousLower) && !upperValue.equals(previousUpper))
                        && (upperValue - lowerValue == previousUpper - previousLower);
            }

            // Process based on slider interaction type
            if (rangeShifted) {
                // If range was shifted, create a new continuous selection
                newModeList = loadModesFromSliderRange(structure, lowerValue - 1, upperValue);
            } else if ((lowerDecreased || upperIncreased) && !rangeNarrowed) {
                // Range expansion case (ensure it's not also narrowing)

                // Get all modes in the new range
                List<NMA> allModesInRange = loadModesFromSliderRange(structure, lowerValue - 1, upperValue);

                // If lower decreased, add newly included modes at the lower end
                if (lowerDecreased) {
                    for (NMA mode : allModesInRange) {
                        if (mode.getNumber() < previousLower - 1) {
                            combinationModeLsitForStructure.add(mode);
                        }
                    }
                }

                // If upper increased, add newly included modes at the upper end
                if (upperIncreased) {
                    for (NMA mode : allModesInRange) {
                        if (mode.getNumber() > previousUpper - 1) {
                            combinationModeLsitForStructure.add(mode);
                        }
                    }
                }

                // Convert back to list
                newModeList = new ArrayList<>(combinationModeLsitForStructure);
            } else if (rangeNarrowed) {
                // For narrowing, preserve discontinuous selection but respect bounds
                newModeList = new ArrayList<>();
                for (NMA mode : combinationModeLsitForStructure) {
                    if (mode != null && mode.getNumber() >= lowerValue - 1 && mode.getNumber() <= upperValue - 1) {
                        newModeList.add(mode);
                    }
                }

                // If no modes remain after narrowing, fallback to continuous selection
                if (newModeList.isEmpty()) {
                    newModeList = loadModesFromSliderRange(structure, lowerValue - 1, upperValue);
                }
            } else {
                // No change in range, maintain current selection
                newModeList = new ArrayList<>(combinationModeLsitForStructure);
            }
        } else {
            // Without a valid discontinuous combination, use continuous selection
            newModeList = loadModesFromSliderRange(structure, lowerValue - 1, upperValue);
        }

        // Update the stored range values for future reference
        initialLowerSliderValueMapByStruct.put(structure, lowerValue);
        initialUpperSliderValueMapByStruct.put(structure, upperValue);

        // Ensure we return a properly ordered list
        List<NMA> reorderedNewModeList = reorderListNmaContent(newModeList);

        return reorderedNewModeList;
    }

    public List<NMA> reorderListNmaContent(List<NMA> listNMA) {
        return listNMA.stream()
                .sorted(Comparator.comparingInt(NMA::getNumber))
                .collect(Collectors.toList());
    }

    public List<NMA> loadModesFromSliderRange(Structure structure, int adjustedLowerValue, int upperValue) {
        Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);
        if (!nmaResult.isPresent()) {
            return Collections.emptyList();
        }

        List<NMA> nmaList = nmaResult.get().getNMAs().getNMAList();

        // Safeguard: ensure upperValue doesn't exceed the size of the list
        int effectiveUpperValue = Math.min(upperValue, nmaList.size());

        // NOTE: subList: toIndex is EXCLUSIVE
        return new ArrayList<>(nmaList.subList(adjustedLowerValue, effectiveUpperValue));
    }

    /**
     * Checks whether the current active combination for the given structure is
     * continuous. A continuous combination means that its modes exactly cover
     * the range [lower, upper].
     */
    public boolean isActiveCombinationContinuous(Structure struct, int lower, int upper) {
        NMACombination activeComb = getActiveCombinationByStruct(struct);
        if (activeComb == null) {
            return true; // if none, treat as continuous
        }
        List<NMA> modes = new ArrayList<>(activeComb.getNmaSet());
        if (modes.isEmpty()) {
            return true;
        }
        modes.sort(Comparator.comparingInt(NMA::getNumber));
        int min = modes.get(0).getNumber();
        int max = modes.get(modes.size() - 1).getNumber();
        // Check if the span matches and if the number of modes equals (max - min + 1)
        return (min == lower && max == upper && modes.size() == (max - min + 1));
    }

    private Promise<Void> processAdditionalData(StorableNMAResultsAndActiveModes storableData, LoadContext context) {
        List<Promise<Object>> additionalDataPromises = new ArrayList<>();

        // Process NMA charts
        for (Map.Entry<StorableStructure, StorableNMAChart> entry : storableData.nmaCharts.entrySet()) {
            Structure structure = context.getObject(entry.getKey(), Structure.class
            );
            StorableNMAChart storableNMAChart = entry.getValue();
            additionalDataPromises.add(processNMAChart(structure, storableNMAChart));
        }

        // Process Combine NMA charts
        for (Map.Entry<StorableStructure, StorableCombineNMAChart> entry : storableData.combineNmaCharts.entrySet()) {
            Structure structure = context.getObject(entry.getKey(), Structure.class
            );
            StorableCombineNMAChart storableCombineNMAChart = entry.getValue();
            additionalDataPromises.add(processCombineNMAChart(structure, storableCombineNMAChart));
        }

        // Structural Alignment
        if (storableData.structureAlignmentComputationDirectory != null) {
            Promise<Object> alignmentPromise = loadAndApplyStructuralAlignment(storableData, context)
                    .thenRun(() -> LOG_NMA.info("Structural alignment loaded and applied successfully"))
                    .handle((result, ex) -> {
                        if (ex != null) {
                            LOG_NMA.error("Failed to load and apply structural alignment", ex);
                        }
                        return null;
                    });
            additionalDataPromises.add(alignmentPromise);
        }

        // Process correlations
        for (Map.Entry<StorableStructure, StorableCorrelations> entry : storableData.correlations.entrySet()) {
            Structure structure = context.getObject(entry.getKey(), Structure.class
            );
            StorableCorrelations storableCorrelations = entry.getValue();
            additionalDataPromises.add(processCorrelations(structure, storableCorrelations));
        }

        // NEW: Process trajectories
        List<Promise<Object>> trajectoryPromises = processTrajectories(storableData, context);
        additionalDataPromises.addAll(trajectoryPromises);

        return Promises.all(additionalDataPromises)
                .thenRun(() -> LOG_NMA.info("Additional data processing completed."));
    }

    /**
     * Updates correlation settings in a synchronized way to prevent concurrent
     * modifications. This method should be called from the EDT.
     */
    private void batchUpdateCorrelationSettings(
            Structure structure,
            float thresholdNeg,
            float thresholdPos,
            Boolean stickBooleanState,
            int filterDistanceSelection,
            Boolean matrixSelectionState) {

        // Use a lock to prevent concurrent access to the listener collection
        synchronized (correlationUpdateLock) {
            // First update the values without triggering notifications
            this.correlationThresholdNeg = thresholdNeg;
            this.correlationThresholdPos = thresholdPos;
            this.correlationFilterDistanceSelectionSlider = filterDistanceSelection;

            if (stickBooleanState != null) {
                setCorrelationStickBooleanStructMapSilently(structure, stickBooleanState);
            }

            if (matrixSelectionState != null) {
                this.matrixSelectionFilterJButtonState = matrixSelectionState;
            }

            // Then fire a single notification for all changes
            notifyCorrelationSettingsChanged();
        }
    }

    /**
     * Sets the correlation stick boolean map without triggering notifications.
     */
    private void setCorrelationStickBooleanStructMapSilently(Structure structure, boolean state) {
        if (correlationStickBooleanStructMap == null) {
            correlationStickBooleanStructMap = new HashMap<>();
        }
        correlationStickBooleanStructMap.put(structure, state);
    }

    /**
     * Notifies listeners that correlation settings have changed. This method
     * should be called after all settings have been updated.
     */
    private void notifyCorrelationSettingsChanged() {
        // Create a defensive copy of the listeners to avoid ConcurrentModificationException
        Set<NMACorrelationListener> listenersToNotify;
        synchronized (correlationUpdateLock) {
            try {
                listenersToNotify = new HashSet<>(getSpecificListeners(NMACorrelationListener.class));
            } catch (Exception e) {
                LOG_NMA.error("Error getting correlation listeners: " + e.getMessage(), e);
                return;
            }
        }

        // Notify all listeners outside the synchronized block
        for (NMACorrelationListener listener : listenersToNotify) {
            try {
                listener.onCorrelationThresholdChanged();
            } catch (Exception e) {
                LOG_NMA.error("Error notifying listener: " + e.getMessage(), e);
            }
        }
    }

    private Promise<Object> processCorrelations(Structure structure, StorableCorrelations storableCorrelation) {
        return Promises.from(CompletableFuture.runAsync(() -> {
            // First gather all the settings to be applied
            final float thresholdNeg = storableCorrelation.correlationThresholdNeg;
            final float thresholdPos = storableCorrelation.correlationThresholdPos;
            final Boolean stickBooleanState = storableCorrelation.correlationStrategyButton1State;
            final int filterDistanceSelection = storableCorrelation.correlationFilterDistanceSelectionSlider;
            final Boolean matrixSelectionState = storableCorrelation.matrixSelectionFilterJButtonState;

            // Schedule UI updates on the EDT, but use a safer approach
            SwingUtilities.invokeLater(() -> {
                try {
                    // Use a batch update pattern to avoid concurrent modifications
                    batchUpdateCorrelationSettings(
                            structure,
                            thresholdNeg,
                            thresholdPos,
                            stickBooleanState,
                            filterDistanceSelection,
                            matrixSelectionState
                    );
                } catch (Exception e) {
                    LOG_NMA.error("Error updating correlation settings: " + e.getMessage(), e);
                }
            });

            // Log path information for debugging
            LOG_NMA.info("Searching for correlation file for structure: " + structure.getName());
            LOG_NMA.info("Correlation directory from StorableCorrelations.computationDirectory: "
                    + (storableCorrelation.computationDirectory != null
                            ? storableCorrelation.computationDirectory.getAbsolutePath() : "null"));
            LOG_NMA.info("Relative computation path: " + storableCorrelation.relativeComputationPath);
            LOG_NMA.info("Originating OS: " + storableCorrelation.originatingOS);

            // 1. Find all potential correlation files without loading them
            List<File> candidateFiles = findPotentialCorrelationFiles(structure, storableCorrelation);

            // 2. Filter and rank candidates
            List<File> validCandidates = new ArrayList<>();
            for (File candidate : candidateFiles) {
                if (isLikelyCorrelationFile(candidate)) {
                    LOG_NMA.info("Validated correlation file: " + candidate.getAbsolutePath());
                    validCandidates.add(candidate);
                }
            }

            // If no valid candidates found, try including all candidates
            if (validCandidates.isEmpty()) {
                LOG_NMA.warn("No validated correlation files found, trying all candidates");
                validCandidates = new ArrayList<>(candidateFiles);
            }

            // Rank the candidates to find the best match
            validCandidates = rankCorrelationCandidates(validCandidates, structure, storableCorrelation);

            // 3. Try loading the best candidate
            if (!validCandidates.isEmpty()) {
                // Take the best candidate (highest ranked) and attempt to load it
                File bestCandidate = validCandidates.get(0);
                LOG_NMA.info("Attempting to load best candidate correlation file: " + bestCandidate.getAbsolutePath());

                try {
                    loadCorrelationFileFromWs(bestCandidate, structure);
                    LOG_NMA.info("Successfully initiated loading of correlation file");
                } catch (Exception e) {
                    LOG_NMA.error("Error loading correlation file: " + e.getMessage(), e);
                }
            } else {
                LOG_NMA.warn("No correlation files found for structure: " + structure.getName());
            }
        })).thenApply(v -> null);
    }

    /**
     * Ranks and sorts correlation file candidates based on multiple criteria.
     * Returns the sorted list with the best candidate first.
     */
    private List<File> rankCorrelationCandidates(
            List<File> candidates,
            Structure structure,
            StorableCorrelations storableCorrelation) {

        if (candidates.isEmpty()) {
            return candidates;
        }

        String structureName = structure.getName();
        String cleanName = PathSanitizer.sanitizeWorkspaceFilename(structureName);
        final String expectedFileName = cleanName + "_corr.dat";

        // Extract timestamp from original computation directory if available
        final String originalTimestamp = extractTimestampFromPath(
                storableCorrelation.computationDirectory != null
                        ? storableCorrelation.computationDirectory.getAbsolutePath()
                        : ""
        );

        // Initialize a map to store scores for each candidate
        Map<File, Integer> candidateScores = new HashMap<>();
        for (File candidate : candidates) {
            candidateScores.put(candidate, 0);
        }

        // Score each candidate based on multiple criteria
        for (File candidate : candidates) {
            // 1. Exact filename match (highest priority)
            if (candidate.getName().equals(expectedFileName)) {
                candidateScores.put(candidate, candidateScores.get(candidate) + 100);
            } // Partial filename match
            else if (candidate.getName().contains(cleanName) && candidate.getName().contains("_corr.dat")) {
                candidateScores.put(candidate, candidateScores.get(candidate) + 50);
            }

            // 2. Path contains structure name
            if (candidate.getParentFile() != null
                    && candidate.getParentFile().getName().contains(cleanName)) {
                candidateScores.put(candidate, candidateScores.get(candidate) + 30);
            }

            // 3. Timestamp matching (if available)
            if (originalTimestamp != null && !originalTimestamp.isEmpty()) {
                String candidateTimestamp = extractTimestampFromPath(candidate.getAbsolutePath());
                if (originalTimestamp.equals(candidateTimestamp)) {
                    candidateScores.put(candidate, candidateScores.get(candidate) + 80);
                }
            }

            // 4. Located in a path that contains parts of the original computation directory
            if (storableCorrelation.computationDirectory != null) {
                String originalPath = storableCorrelation.computationDirectory.getAbsolutePath();
                String[] originalPathParts = originalPath.split("[\\\\/]");
                String candidatePath = candidate.getAbsolutePath();

                int matchCount = 0;
                for (String part : originalPathParts) {
                    if (part.length() > 2 && candidatePath.contains(part)) {
                        matchCount++;
                    }
                }

                // Add points based on how many path components match
                candidateScores.put(candidate, candidateScores.get(candidate) + (matchCount * 5));
            }

            // 5. Located in a path that matches the relative computation path
            if (storableCorrelation.relativeComputationPath != null
                    && !storableCorrelation.relativeComputationPath.isEmpty()
                    && !"__ABSOLUTE_PATH__".equals(storableCorrelation.relativeComputationPath)) {

                String normalizedRelativePath = PathSanitizer.isWindowsOS()
                        ? storableCorrelation.relativeComputationPath.replace('/', '\\')
                        : storableCorrelation.relativeComputationPath.replace('\\', '/');

                if (candidate.getAbsolutePath().contains(normalizedRelativePath)) {
                    candidateScores.put(candidate, candidateScores.get(candidate) + 40);
                }
            }

            // 6. File is located in a standard NMAnalyst directory
            if (isInStandardNMAnalystDirectory(candidate)) {
                candidateScores.put(candidate, candidateScores.get(candidate) + 20);
            }

            // 7. Recent timestamp is generally better (when comparing different timestamps)
            if (originalTimestamp == null || originalTimestamp.isEmpty()) {
                String candidateTimestamp = extractTimestampFromPath(candidate.getAbsolutePath());
                if (candidateTimestamp != null && !candidateTimestamp.isEmpty()) {
                    try {
                        // Parse timestamp and compare to "now"
                        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMddHHmmss");
                        Date timestampDate = sdf.parse(candidateTimestamp);
                        long ageInDays = (System.currentTimeMillis() - timestampDate.getTime()) / (1000 * 60 * 60 * 24);

                        // More recent files get more points (up to 15 for files created today)
                        int recencyPoints = (int) Math.max(0, 15 - ageInDays);
                        candidateScores.put(candidate, candidateScores.get(candidate) + recencyPoints);
                    } catch (Exception e) {
                        // Ignore parsing errors
                    }
                }
            }

            // 8. Bonus for files we can validate contain correlation data
            try {
                if (validateCorrelationFileContent(candidate, structure)) {
                    candidateScores.put(candidate, candidateScores.get(candidate) + 60);
                }
            } catch (Exception e) {
                // Just skip validation if it fails
            }
        }

        // Sort candidates by score (descending)
        List<File> sortedCandidates = new ArrayList<>(candidates);
        sortedCandidates.sort((f1, f2) -> Integer.compare(
                candidateScores.getOrDefault(f2, 0),
                candidateScores.getOrDefault(f1, 0)));

        // Log the ranking results for debugging
        LOG_NMA.info("Ranked correlation candidates:");
        for (int i = 0; i < Math.min(sortedCandidates.size(), 5); i++) {
            File candidate = sortedCandidates.get(i);
            LOG_NMA.info("  #" + (i + 1) + ": " + candidate.getAbsolutePath()
                    + " (Score: " + candidateScores.get(candidate) + ")");
        }

        return sortedCandidates;
    }

    /**
     * Extracts a timestamp from a path (looks for patterns like
     * 20250401083735).
     */
    private String extractTimestampFromPath(String path) {
        if (path == null || path.isEmpty()) {
            return null;
        }

        Pattern pattern = Pattern.compile("(\\d{14})");
        Matcher matcher = pattern.matcher(path);
        if (matcher.find()) {
            return matcher.group(1);
        }

        return null;
    }

    /**
     * Checks if a file is in a standard NMAnalyst directory.
     */
    private boolean isInStandardNMAnalystDirectory(File file) {
        String path = file.getAbsolutePath().toLowerCase();
        return path.contains("nmanalyst")
                || path.contains("caver3")
                || path.contains("nma");
    }

    /**
     * Validates if a file is a valid correlation file by thoroughly checking
     * its content structure. This performs a comprehensive check of both the
     * header and data sections.
     */
    private boolean validateCorrelationFileContent(File file, Structure structure) {
        if (!file.exists() || !file.isFile()) {
            return false;
        }

        // Quick size check to exclude obviously wrong files
        if (file.length() < 100) {
            return false; // Too small to be a valid correlation file
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            // 1. Validate header
            String headerLine = reader.readLine();
            if (headerLine == null || !headerLine.contains("Cross-correlation matrix of normal modes")) {
                return false;
            }

            // 2. Check for matrix size
            String sizeLine = reader.readLine();
            if (sizeLine == null || !sizeLine.contains("Matrix size:")) {
                return false;
            }

            // Extract matrix size
            int matrixSize = 0;
            try {
                Pattern sizePattern = Pattern.compile("Matrix size:\\s*(\\d+)");
                Matcher sizeMatcher = sizePattern.matcher(sizeLine);
                if (sizeMatcher.find()) {
                    matrixSize = Integer.parseInt(sizeMatcher.group(1));
                }
            } catch (Exception e) {
                // Couldn't parse the matrix size, but continue validation
            }

            // 3. Check format line
            String formatLine = reader.readLine();
            if (formatLine == null || !formatLine.contains("Format: Residue1 Residue2 CorrelationValue")) {
                return false;
            }

            // 4. Validate data structure by checking a few sample lines
            boolean hasValidDataLines = false;
            int validLines = 0;

            // We'll check up to 5 data lines
            for (int i = 0; i < 5; i++) {
                String dataLine = reader.readLine();
                if (dataLine == null) {
                    break; // End of file
                }

                // Check if the line matches the expected format for correlation data
                // Format: two integers, a floating-point number, and a boolean
                if (isValidCorrelationDataLine(dataLine)) {
                    validLines++;
                }
            }

            // At least some of the checked lines should be valid
            hasValidDataLines = validLines > 0;

            // Calculate likelihood score based on all checks
            if (hasValidDataLines) {
                // We have a valid correlation file!

                // Optional extra verification: check if file size is reasonable for the declared matrix size
                if (matrixSize > 0) {
                    // Rough estimation: each line is about 50-80 bytes, and we should have ~matrixSize^2/2 lines
                    // for a full correlation matrix (though the file might store only non-zero values)
                    long expectedMinSize = matrixSize * 25; // Very conservative lower bound

                    if (file.length() < expectedMinSize) {
                        LOG_NMA.warn("Correlation file seems too small for declared matrix size: " + file.getAbsolutePath());
                        // Don't reject the file completely, but reduce its likelihood score
                        return true; // Still valid, but less likely to be the best
                    }
                }

                // If we get here, file passed all checks
                LOG_NMA.info("Validated correlation file with full format check: " + file.getAbsolutePath());
                return true;
            }

            return false;
        } catch (IOException e) {
            LOG_NMA.warn("Error validating correlation file: " + e.getMessage());
            return false;
        }
    }

    /**
     * Checks if a line matches the expected format for correlation data.
     * Expected format: two integers, a floating-point number, and a boolean.
     */
    private boolean isValidCorrelationDataLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return false;
        }

        // Split by whitespace
        String[] parts = line.trim().split("\\s+");

        // Check if we have at least 4 parts
        if (parts.length < 4) {
            return false;
        }

        try {
            // First two parts should be integers
            Integer.parseInt(parts[0]);
            Integer.parseInt(parts[1]);

            // Third part should be a floating-point number
            Double.parseDouble(parts[2]);

            // Fourth part should be a boolean ("true" or "false")
            Boolean.parseBoolean(parts[3]);

            // If we get here, the line matches the expected format
            return true;
        } catch (NumberFormatException e) {
            // Failed to parse as the expected types
            return false;
        }
    }

    /**
     * Validates if a file is likely a valid correlation file by checking its
     * header. This is done synchronously without loading the entire file.
     */
    private boolean isLikelyCorrelationFile(File file) {
        if (!file.exists() || !file.isFile()) {
            return false;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String firstLine = reader.readLine();
            return firstLine != null && firstLine.contains("Cross-correlation");
        } catch (IOException e) {
            LOG_NMA.warn("Error checking file header: " + e.getMessage());
            return false;
        }
    }

    /**
     * Finds potential correlation files without loading them. Returns a list of
     * candidates sorted by likelihood of being the correct file.
     */
    private List<File> findPotentialCorrelationFiles(Structure structure, StorableCorrelations storableCorrelation) {
        List<File> candidateFiles = new ArrayList<>();
        String structureName = structure.getName();
        String cleanName = PathSanitizer.sanitizeWorkspaceFilename(structureName);

        LOG_NMA.info("Finding potential correlation files for: " + structureName);

        // 1. First try with the provided computation directory
        if (storableCorrelation.computationDirectory != null) {
            // Check and fix concatenated paths
            String pathStr = storableCorrelation.computationDirectory.getAbsolutePath();
            File directoryToResolve = storableCorrelation.computationDirectory;

            if (PathSanitizer.containsConcatenatedPath(pathStr)) {
                LOG_NMA.warn("Detected concatenated path: " + pathStr);
                String cleanPath = PathSanitizer.extractDominantPath(pathStr);
                directoryToResolve = new File(cleanPath);
                LOG_NMA.info("Fixed concatenated path: " + pathStr + " -> " + cleanPath);
            }

            // Check if the directory exists
            if (directoryToResolve.exists() && directoryToResolve.isDirectory()) {
                File corrFile = new File(directoryToResolve, cleanName + "_corr.dat");
                if (corrFile.exists()) {
                    LOG_NMA.info("Found correlation file in specified directory: " + corrFile.getAbsolutePath());
                    candidateFiles.add(corrFile);
                } else {
                    // Look for any file that might be a correlation file
                    File[] potentialFiles = directoryToResolve.listFiles((dir, name)
                            -> name.endsWith("_corr.dat") || name.contains("correlation")
                    );

                    if (potentialFiles != null && potentialFiles.length > 0) {
                        for (File potentialFile : potentialFiles) {
                            LOG_NMA.info("Found potential correlation file: " + potentialFile.getAbsolutePath());
                            candidateFiles.add(potentialFile);
                        }
                    }
                }
            }

            // Use PathResolver to resolve the directory path
            try {
                PathResolver pathResolver = PathResolverFactory.getInstance();
                Optional<File> resolvedDir = pathResolver.resolveComputationDirectory(
                        directoryToResolve,
                        storableCorrelation.relativeComputationPath,
                        structureName);

                if (resolvedDir.isPresent() && !resolvedDir.get().equals(directoryToResolve)) {
                    File corrFile = new File(resolvedDir.get(), cleanName + "_corr.dat");
                    if (corrFile.exists()) {
                        LOG_NMA.info("Found correlation file in resolved directory: " + corrFile.getAbsolutePath());
                        candidateFiles.add(corrFile);
                    } else {
                        // Look for any file that might be a correlation file
                        File[] potentialFiles = resolvedDir.get().listFiles((dir, name)
                                -> name.endsWith("_corr.dat") || name.contains("correlation")
                        );

                        if (potentialFiles != null && potentialFiles.length > 0) {
                            for (File potentialFile : potentialFiles) {
                                LOG_NMA.info("Found potential correlation file: " + potentialFile.getAbsolutePath());
                                candidateFiles.add(potentialFile);
                            }
                        }
                    }
                }
            } catch (Exception ex) {
                LOG_NMA.warn("Error resolving computation directory: " + ex.getMessage());
            }
        }

        // 2. Try using the relative path
        if (storableCorrelation.relativeComputationPath != null
                && !storableCorrelation.relativeComputationPath.isEmpty()
                && !"__ABSOLUTE_PATH__".equals(storableCorrelation.relativeComputationPath)) {

            // Extract timestamp pattern if present
            AtomicReference<String> timestampPattern = new AtomicReference<String>();
            if (storableCorrelation.relativeComputationPath.contains("_202")) {
                Pattern pattern = Pattern.compile("(\\d{14})");
                Matcher matcher = pattern.matcher(storableCorrelation.relativeComputationPath);
                if (matcher.find()) {
                    timestampPattern.set(matcher.group(1));
                    LOG_NMA.info("Extracted timestamp pattern: " + timestampPattern.get());
                }
            }

            // Normalize path for current OS
            String normalizedPath = PathSanitizer.isWindowsOS()
                    ? storableCorrelation.relativeComputationPath.replace('/', '\\')
                    : storableCorrelation.relativeComputationPath.replace('\\', '/');

            // Try to resolve from standard locations
            for (File baseDir : getStandardSearchLocations()) {
                if (!baseDir.exists() || !baseDir.isDirectory()) {
                    continue;
                }

                // First try direct resolution
                File resolvedDir = new File(baseDir, normalizedPath);
                if (resolvedDir.exists() && resolvedDir.isDirectory()) {
                    File corrFile = new File(resolvedDir, cleanName + "_corr.dat");
                    if (corrFile.exists()) {
                        LOG_NMA.info("Found correlation file via relative path: " + corrFile.getAbsolutePath());
                        candidateFiles.add(corrFile);
                    }
                }

                // If we have a timestamp pattern, look for matching directories
                if (timestampPattern.get() != null) {
                    // Check various subdirectories that might contain the timestamp
                    for (String subdir : new String[]{"", "caver3", "import", "NMA"}) {
                        File searchDir = StringUtils.isEmpty(subdir) ? baseDir : new File(baseDir, subdir);
                        if (!searchDir.exists() || !searchDir.isDirectory()) {
                            continue;
                        }

                        // Look for directories containing the timestamp
                        File[] matchingDirs = searchDir.listFiles(dir
                                -> dir.isDirectory() && dir.getName().contains(timestampPattern.get())
                        );

                        if (matchingDirs != null) {
                            for (File matchingDir : matchingDirs) {
                                File corrFile = new File(matchingDir, cleanName + "_corr.dat");
                                if (corrFile.exists()) {
                                    LOG_NMA.info("Found correlation file in timestamp directory: " + corrFile.getAbsolutePath());
                                    candidateFiles.add(corrFile);
                                }
                            }
                        }

                        // Also look for directories with structure name
                        matchingDirs = searchDir.listFiles(dir
                                -> dir.isDirectory() && dir.getName().contains(cleanName)
                        );

                        if (matchingDirs != null) {
                            for (File matchingDir : matchingDirs) {
                                File corrFile = new File(matchingDir, cleanName + "_corr.dat");
                                if (corrFile.exists()) {
                                    LOG_NMA.info("Found correlation file in structure directory: " + corrFile.getAbsolutePath());
                                    candidateFiles.add(corrFile);
                                }

                                // Look for timestamp subdirectories
                                File[] timestampSubdirs = matchingDir.listFiles(dir
                                        -> dir.isDirectory() && dir.getName().contains(timestampPattern.get())
                                );

                                if (timestampSubdirs != null) {
                                    for (File timestampDir : timestampSubdirs) {
                                        corrFile = new File(timestampDir, cleanName + "_corr.dat");
                                        if (corrFile.exists()) {
                                            LOG_NMA.info("Found correlation file in timestamp subdirectory: " + corrFile.getAbsolutePath());
                                            candidateFiles.add(corrFile);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Look for correlation files in standard locations
        for (File baseDir : getStandardSearchLocations()) {
            if (!baseDir.exists() || !baseDir.isDirectory()) {
                continue;
            }

            // Look for structure-specific directories or files
            File[] structureDirs = baseDir.listFiles(dir
                    -> dir.isDirectory() && dir.getName().contains(cleanName)
            );

            if (structureDirs != null) {
                for (File structureDir : structureDirs) {
                    File corrFile = new File(structureDir, cleanName + "_corr.dat");
                    if (corrFile.exists()) {
                        LOG_NMA.info("Found correlation file in structure directory: " + corrFile.getAbsolutePath());
                        candidateFiles.add(corrFile);
                    }
                }
            }

            // Check for direct correlation file in this directory
            File corrFile = new File(baseDir, cleanName + "_corr.dat");
            if (corrFile.exists()) {
                LOG_NMA.info("Found correlation file in standard location: " + corrFile.getAbsolutePath());
                candidateFiles.add(corrFile);
            }
        }

        // 4. Look in the workspace's extraction directories
        WorkspaceController wc = Lookup.getDefault().lookup(WorkspaceController.class);
        if (wc != null) {
            File tempDir = wc.getTempDataFolder();
            if (tempDir != null && tempDir.exists()) {
                // Look for subfolders in the temp directory
                File[] subdirs = tempDir.listFiles(File::isDirectory);
                if (subdirs != null) {
                    for (File subdir : subdirs) {
                        // Search for correlation files
                        searchDirectoryForCorrelationFiles(subdir, cleanName, candidateFiles, 3);
                    }
                }
            }
        }

        // Check for duplicate files in the candidate list
        Set<String> seenPaths = new HashSet<>();
        List<File> uniqueCandidates = new ArrayList<>();

        for (File candidate : candidateFiles) {
            String canonicalPath;
            try {
                canonicalPath = candidate.getCanonicalPath();
                if (!seenPaths.contains(canonicalPath)) {
                    seenPaths.add(canonicalPath);
                    uniqueCandidates.add(candidate);
                }
            } catch (IOException e) {
                // If we can't get canonical path, use absolute path as fallback
                if (!seenPaths.contains(candidate.getAbsolutePath())) {
                    seenPaths.add(candidate.getAbsolutePath());
                    uniqueCandidates.add(candidate);
                }
            }
        }

        LOG_NMA.info("Found " + uniqueCandidates.size() + " potential correlation files");
        return uniqueCandidates;
    }

    /**
     * Recursively searches a directory for correlation files up to a maximum
     * depth.
     */
    private void searchDirectoryForCorrelationFiles(File directory, String cleanName, List<File> results, int maxDepth) {
        if (maxDepth <= 0 || !directory.exists() || !directory.isDirectory()) {
            return;
        }

        // Check for correlation file in this directory
        File corrFile = new File(directory, cleanName + "_corr.dat");
        if (corrFile.exists()) {
            LOG_NMA.info("Found correlation file in search: " + corrFile.getAbsolutePath());
            results.add(corrFile);
        }

        // Also look for any file ending with _corr.dat
        File[] corrFiles = directory.listFiles((dir, name) -> name.endsWith("_corr.dat"));
        if (corrFiles != null) {
            for (File file : corrFiles) {
                if (!results.contains(file)) {
                    LOG_NMA.info("Found correlation file by pattern: " + file.getAbsolutePath());
                    results.add(file);
                }
            }
        }

        // Search subdirectories
        File[] subdirs = directory.listFiles(File::isDirectory);
        if (subdirs != null) {
            for (File subdir : subdirs) {
                searchDirectoryForCorrelationFiles(subdir, cleanName, results, maxDepth - 1);
            }
        }
    }

    /**
     * Returns standard directories to search for files.
     */
    private List<File> getStandardSearchLocations() {
        List<File> locations = new ArrayList<>();

        // Add CAVER_HOME and related directories
        Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
        if (cfg != null) {
            String caverHomeStr = (String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
            if (caverHomeStr != null && !caverHomeStr.isEmpty()) {
                locations.add(new File(caverHomeStr));
                locations.add(new File(caverHomeStr, "caver3"));

                // Add import directory which might contain extracted workspace data
                locations.add(new File(caverHomeStr, "import"));
            }
        }

        // Add application dir if running from NetBeans
        String userDir = System.getProperty("netbeans.user");
        if (userDir != null && !userDir.isEmpty()) {
            locations.add(new File(userDir));
            File nmaDir = new File(userDir, "NMA");
            locations.add(nmaDir);
        }

        // Add current working directory and NMA subdirectory
        locations.add(new File("."));
        locations.add(new File("NMA"));

        // Add user home and common directories
        File userHome = new File(System.getProperty("user.home"));
        locations.add(userHome);
        locations.add(new File(userHome, "nmanalyst"));
        locations.add(new File(userHome, "nmanalyst/caver3"));

        // Common workspace locations
        locations.add(new File(userHome, "Documents"));
        locations.add(new File(userHome, "Documents/nmanalyst"));

        // Platform-specific directories
        if (PathSanitizer.isWindowsOS()) {
            locations.add(new File("C:\\nmanalyst"));
            locations.add(new File("C:\\nmanalyst\\caver3"));

            // Check drive letters for compatibility with macOS paths
            for (char drive : "CDEFG".toCharArray()) {
                locations.add(new File(drive + ":\\nmanalyst"));
                locations.add(new File(drive + ":\\nmanalyst\\caver3"));
                locations.add(new File(drive + ":\\Users\\" + System.getProperty("user.name") + "\\nmanalyst"));
            }
        } else {
            locations.add(new File("/Users/" + System.getProperty("user.name") + "/Documents/nmanalyst"));
            locations.add(new File("/Users/" + System.getProperty("user.name") + "/nmanalyst"));
            locations.add(new File("/Applications/nmanalyst"));

            // Add additional macOS specific locations
            locations.add(new File("/Applications/Caver/nmanalyst"));
            locations.add(new File("/var/folders")); // Temp directory root on macOS
        }

        return locations;
    }

    public boolean createNewActiveState(Structure structure, List<NMA> newModeList) {
        if (newModeList.size() >= 2) {
            // Create a new NMACombination
            NMACombination newCombination = new NMACombination(
                    generateNMACombinationId(),
                    structure,
                    new LinkedHashSet<>(newModeList),
                    Color.MAGENTA // Or any desired color
            );
            setActiveCombinationByStruct(structure, newCombination, true, false);
            // Remove any active mode
            removeModeInActiveModeStructMap(structure, false);
        } else if (newModeList.size() == 1) {
            // Only one mode, set it as the active mode
            NMA singleMode = newModeList.get(0);
            setActiveModeByStruct(structure, singleMode, true);
            // Remove any active combination
            removeActiveCombination(structure, true);
        } else {
            // No modes, remove any active mode or combination
            removeActiveCombination(structure, true);
            removeModeInActiveModeStructMap(structure, false);
        }
        return true;
    }

    private void updateUIAndActiveModes(StorableNMAResultsAndActiveModes storableNMAResultsAndActiveModes,
            Set<Map.Entry<StorableStructure, Structure>> storableStructuresWithNMAResult,
            Set<Structure> structuresWithFluctuations) {
        SwingUtilities.invokeLater(() -> {
            for (Map.Entry<StorableStructure, Structure> storableStructureEntry : storableStructuresWithNMAResult) {
                // Setting the combine / single selected modes from the saved workspace
                Structure structure = storableStructureEntry.getValue();
                StorableNMACombination activeStorableCombination = storableNMAResultsAndActiveModes.activeStorableCombinations.get(storableStructureEntry.getKey());
                StorableNMA activeStorableMode = storableNMAResultsAndActiveModes.activeStorableModes.get(storableStructureEntry.getKey());

                Optional<NMAResult> nmaResult = getLatestCompletedNMAResultByStructure(structure);
                if (nmaResult.isPresent()) {
                    // Create a HashMap for efficient lookup
                    Map<Integer, NMA> nmaMap = new HashMap<>();
                    for (NMA nma : nmaResult.get().getNMAs().getNMAList()) {
                        nmaMap.put(nma.getNumber(), nma);
                    }

                    if (activeStorableMode != null) {
                        try {
                            // First, repopulate the nmaListSel if needed
                            if (getActiveNmaListSelMapByStruct(structure) != null
                                    && getActiveNmaListSelMapByStruct(structure).isEmpty()) {
                                int adjustedLowerValue = getModeRangeSliderValue(structure).getKey() - 1;
                                int upperValue = getModeRangeSliderValue(structure).getValue();
                                List<NMA> newModeList = loadModesFromSliderRange(structure, adjustedLowerValue, upperValue);

                                NMATopComponent ntc = (NMATopComponent) WindowManager.getDefault().findTopComponent(NMATopComponent.UNIQUE_NAME);
                                if (ntc != null) {
                                    ntc.ADDModesToNmaListSelByStruct(structure, newModeList, true, false);
                                    ntc.reorderNmaListSelFromModel(structure); // TODO Already has State change/stable call
                                }
                            }
                        } finally {
                            getAsyncStateHandler().signalStateStable();
                        }

                        // Recreate the NMA using the lookup map
                        NMA nma = nmaMap.get(activeStorableMode.number);
                        if (nma != null) {
                            setActiveModeByStruct(structure, nma, true);
                        }

                        // Recreate the NMACombination using the lookup map
                    } else if (activeStorableCombination != null && !activeStorableCombination.nmaNumbers.isEmpty()) {
                        LinkedHashSet<NMA> recreatedNMAs = new LinkedHashSet<>();
                        for (Integer number : activeStorableCombination.nmaNumbers) {
                            NMA nma = nmaMap.get(number);
                            if (nma != null) {
                                recreatedNMAs.add(nma);
                            }
                        }
                        NMACombination activeNMACombination = activeStorableCombination.toNMACombination(recreatedNMAs);
                        setActiveCombinationByStruct(structure, activeNMACombination, true, true);
                        // Remove any active mode
                        removeModeInActiveModeStructMap(structure, false);
                    }

                }
            }

            for (Structure structure : structuresWithFluctuations) {
                structureController.lockStructureWrite(structure);
                try {
                    ColoringStrategy nmaColoringStrategy = structureColorController
                            .getColoringStrategy(structureColorController.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");
                    structureColorController.applyColoringStrategy(nmaColoringStrategy);
                    LOG_NMA.info("Coloring strategy applied for structure: " + structure.getName());
                } catch (Exception ex) {
                    LOG_NMA.error("Failed to apply coloring strategy for " + structure.getName(), ex);
                } finally {
                    structureController.unlockStructureWrite(structure);
                }
            }
            setIsColorStrategyFluctWanted(true);
            structureColorController.fireColoringChanged();
        });
    }

    private Promise<Object> processNMAChart(Structure structure, StorableNMAChart storableNMAChart) {
        return computeAsyncTask("Processing NMA Chart for " + structure.getName(), () -> {
            LOG_NMA.info("Starting to process NMA Chart for structure: " + structure.getName());

            List<String> computedChains = waitForTempComputedForChains(structure);
            if (computedChains == null || computedChains.isEmpty()) {
                throw new RuntimeException("No computed chains found for structure: " + structure.getName());
            }
            LOG_NMA.info("Computed chains found for structure: " + structure.getName() + ": " + String.join(", ", computedChains));

            Tunnel storedActiveTunnel = findStoredActiveTunnel(storableNMAChart, tunnelController.getTunnelResults());

            ModeExploration modeExpl = getOrCreateModeExploration(structure, storedActiveTunnel, false);
            TunnelChartResult tunnelChartResult = getTunnelChartResultFromModeExplorationAttributes(modeExpl);

            NMADataset existingDataset = getOrCreateNMADataset(tunnelChartResult);

            updateChartSettings(storableNMAChart, structure);

            if (storableNMAChart.computationDirectory != null) {
                File file = getResultFileFromType("single-nma", storableNMAChart.computationDirectory);
                if (file != null) {
                    return loadAndProcessSingleNMAFile(file, structure, storedActiveTunnel, modeExpl, storableNMAChart, tunnelChartResult);
                }
            }

            throw new RuntimeException("No single-nma files found or computation directory is null for structure: " + structure.getName());
        }).handle((result, ex) -> handleProcessingError(ex, "NMA Chart processing", structure.getName()));
    }

    private Promise<Object> processCombineNMAChart(Structure structure, StorableCombineNMAChart storableCombineNMAChart) {
        return computeAsyncTask("Processing Combine NMA Chart for " + structure.getName(), () -> {
            LOG_NMA.info("Starting to process Combine NMA Chart for structure: " + structure.getName());

            List<String> computedChains = waitForTempComputedForChains(structure);
            if (computedChains == null || computedChains.isEmpty()) {
                throw new RuntimeException("No computed chains found for structure: " + structure.getName());
            }
            LOG_NMA.info("Computed chains for structure " + structure.getName() + ": " + String.join(", ", computedChains));

            Tunnel storedCombineActiveTunnel = findStoredActiveTunnel(storableCombineNMAChart, tunnelController.getTunnelResults());

            ModeExploration modeExpl = getOrCreateModeExploration(structure, storedCombineActiveTunnel, true);
            TunnelChartResult tunnelChartResult = getTunnelChartResultFromModeExplorationAttributes(modeExpl);

            NMACombinationDataset existingDataset = getOrCreateCombineNMADataset(tunnelChartResult);

            updateCombineChartSettings(storableCombineNMAChart, structure);

            if (storableCombineNMAChart.computationDirectory != null) {
                File file = getResultFileFromType("combine-nma", storableCombineNMAChart.computationDirectory);
                if (file != null) {
                    return loadAndProcessCombineNMAFile(file, structure, storedCombineActiveTunnel, modeExpl, storableCombineNMAChart, tunnelChartResult);
                }
            }

            throw new RuntimeException("No combine-nma files found or computation directory is null for structure: " + structure.getName());
        }).handle((result, ex) -> handleProcessingError(ex, "Combine NMA Chart processing", structure.getName()));
    }

    private NMADataset getOrCreateNMADataset(TunnelChartResult tunnelChartResult) {
        NMADataset existingDataset = tunnelPrecomputedDatasets.get(tunnelChartResult);
        if (existingDataset == null) {
            existingDataset = new NMADataset();
            tunnelPrecomputedDatasets.put(tunnelChartResult, existingDataset);
            LOG_NMA.debug("Created new NMADataset for TunnelChartResult: " + tunnelChartResult);
        } else {
            LOG_NMA.debug("Using existing NMADataset for TunnelChartResult: " + tunnelChartResult);
        }
        return existingDataset;
    }

    private NMACombinationDataset getOrCreateCombineNMADataset(TunnelChartResult tunnelChartResult) {
        NMACombinationDataset existingDataset = combinationPrecomputedDatasets.get(tunnelChartResult);
        if (existingDataset == null) {
            existingDataset = new NMACombinationDataset();
            combinationPrecomputedDatasets.put(tunnelChartResult, existingDataset);
            LOG_NMA.debug("Created new Combine NMADataset for TunnelChartResult: " + tunnelChartResult);
        } else {
            LOG_NMA.debug("Using existing Combine NMADataset for TunnelChartResult: " + tunnelChartResult);
        }
        return existingDataset;
    }

    private void updateChartSettings(StorableNMAChart storableNMAChart, Structure structure) {
        setModeSliderValue(storableNMAChart.nmaSlider);
        setAmplitude2SliderValue(storableNMAChart.amplitudeSlider);
        setSelGenericPropByStruct(structure, (GenericProperty) PropertyController_OLD.getDefault().findProperty(storableNMAChart.chartComboBoxString));
    }

    private void updateCombineChartSettings(StorableCombineNMAChart storableCombineNMAChart, Structure structure) {
        setSelGenericPropByStruct(structure, (GenericProperty) PropertyController_OLD.getDefault().findProperty(storableCombineNMAChart.chartComboBoxString));
    }

    private Promise<Void> loadAndProcessSingleNMAFile(File file, Structure structure, Tunnel storedActiveTunnel, ModeExploration modeExpl,
            StorableNMAChart storableNMAChart, TunnelChartResult tunnelChartResult) {
        return loadSingleNMAFileFromWsAsync(file, structure, storedActiveTunnel, modeExpl, storableNMAChart.amplitudeSlider, tunnelChartResult)
                .thenCompose(loadedDataset -> {
                    if (loadedDataset == null) {
                        return Promises.failure(new NullPointerException("Loaded dataset is null"));
                    }
                    setDataset(NMADataType.NMA, loadedDataset);
                    verifyDatasetState(structure);
                    updateChartProperties(storableNMAChart);
                    return repaintAndForceChartUpdate(structure, NMADataType.NMA);
                });
    }

    private void updateChartProperties(StorableNMAChart storableNMAChart) {
        setColoringByAverageOverlap(storableNMAChart.colorByAverageOverlapCheckBoxState);
        setSortingByAverageOverlap(storableNMAChart.sortByAverageOverlapCheckBoxState);
        setSorting(storableNMAChart.sortingJToggleButtonState);
        LOG_NMA.info("Chart properties updated for structure: " + storableNMAChart.structure.name);
    }

    private Promise<Void> loadAndProcessCombineNMAFile(File file, Structure structure, Tunnel storedActiveTunnel, ModeExploration modeExpl,
            StorableCombineNMAChart storableCombineNMAChart, TunnelChartResult tunnelChartResult) {
        return loadCombineNMAFileFromWsAsync(file, structure, storedActiveTunnel, modeExpl, storableCombineNMAChart.amplitude, tunnelChartResult)
                .thenCompose(v -> {
                    NMACombinationDataset dataset = getDataset(NMADataType.COMBINE);
                    if (dataset == null) {
                        return Promises.failure(new NullPointerException("Combine NMA dataset is null"));
                    }
                    return repaintAndForceChartUpdate(structure, NMADataType.COMBINE);
                });
    }

    private Promise<Void> repaintAndForceChartUpdate(Structure structure, NMADataType dataType) {
        return Promises.from(CompletableFuture.runAsync(() -> {
            SwingUtilities.invokeLater(() -> {
                try {
                    IDataset dataset = getDataset(dataType);
                    if (dataset != null) {
                        dataset.repaintJFreeChart();
                        LOG_NMA.info(dataType + " Chart repainted for structure: " + structure.getName());
                    }
                    forceChartUpdate(structure);
                } catch (Exception e) {
                    LOG_NMA.error("Error repainting " + dataType + " Chart for structure: " + structure.getName(), e);
                }
            });
        }));
    }

    private Object handleProcessingError(Throwable ex, String processingType, String structureName) {
        if (ex != null) {
            LOG_NMA.error("Unhandled exception in " + processingType + " for structure: " + structureName, ex);
            return Promises.failure(ex);
        }
        return null;
    }

    private Tunnel findStoredActiveTunnel(StorableNMAChart storableNMAChart, Set<TunnelResult> tunnelResults) {
        return findStoredActiveTunnelImpl(storableNMAChart.activeTunnel, tunnelResults);
    }

    private Tunnel findStoredActiveTunnel(StorableCombineNMAChart storableCombineNMAChart, Set<TunnelResult> tunnelResults) {
        return findStoredActiveTunnelImpl(storableCombineNMAChart.activeTunnel, tunnelResults);
    }

    private Tunnel findStoredActiveTunnelImpl(Optional<StorableTunnel> activeTunnel, Set<TunnelResult> tunnelResults) {
        if (activeTunnel.isPresent()) {
            for (TunnelResult tunnelResult : tunnelResults) {
                for (Tunnel tunnel : tunnelResult.getTunnels()) {
                    if (tunnel.getId() == activeTunnel.get().id) {
                        return tunnel;
                    }
                }
            }
        }
        return null;
    }

    public Promise<Void> loadCombineNMAFileFromWsAsync(File file, Structure structure, Tunnel storedActiveTunnel, ModeExploration modeExpl,
            double amplitude, TunnelChartResult tunnelChartResultFromModeExpl) {

        return computeAsyncTask("Load Combine NMA file for " + structure.getName(), () -> {
            try {
                LOG_NMA.info(String.format("Starting to load Combine NMA file for structure: %s", structure.getName()));

                populateTunnelDataMaps(structure, storedActiveTunnel, modeExpl, selectionController, posInitTunnelMapByTunnel);

                NMACombinationDataset nmaDatasetLoaded = CombineNMAChartExport.loadCombineNMAChart(file.getAbsolutePath(),
                        structure, amplitude, Lookup.getDefault().lookup(NMAController.class
                        ));

                if (nmaDatasetLoaded == null || nmaDatasetLoaded.isEmpty()) {
                    throw new RuntimeException(String.format("Failed to load valid Combine NMA Chart for structure: %s", structure.getName()));
                }

                LOG_NMA.debug(String.format("Loaded Combine NMA dataset with %d items for structure: %s",
                        nmaDatasetLoaded.getDataItems().size(), structure.getName()));

                combinationPrecomputedDatasets.put(tunnelChartResultFromModeExpl, nmaDatasetLoaded);
                setDataset(NMADataType.COMBINE, nmaDatasetLoaded);

                LOG_NMA.debug(String.format("Successfully set Combine NMA dataset for structure: %s", structure.getName()));

                SwingUtilities.invokeLater(() -> {
                    try {
                        nmaDatasetLoaded.repaintJFreeChart();
                        LOG_NMA.info(String.format("Combine NMA Chart repainted for structure: %s", structure.getName()));
                    } catch (Exception e) {
                        LOG_NMA.error(String.format("Error repainting Combine NMA Chart for structure: %s", structure.getName()), e);
                    }
                });

                LOG_NMA.info(String.format("Combine NMA file loaded for structure: %s", structure.getName()));
                return null;
            } catch (Exception e) {
                LOG_NMA.error(String.format("Error in loadCombineNMAFileFromWsAsync for structure: %s", structure.getName()), e);
                throw new RuntimeException(e);
            }
        }).handle((result, ex) -> {
            if (ex != null) {
                LOG_NMA.error(String.format("Unhandled exception in loadCombineNMAFileFromWsAsync for structure: %s", structure.getName()), ex);
                return null;
            }
            LOG_NMA.info(String.format("Completed loading Combine NMA file for structure: %s", structure.getName()));
            return null;
        });
    }

    private <T> T retryOperation(Supplier<T> operation, int maxRetries, String operationName) {
        for (int i = 0; i < maxRetries; i++) {
            try {
                T result = operation.get();
                LOG_NMA.info("Successfully completed operation: " + operationName);
                return result;
            } catch (Exception e) {
                if (i == maxRetries - 1) {
                    LOG_NMA.error("Failed to " + operationName + " after " + maxRetries + " attempts", e);
                    throw new RuntimeException("Failed to " + operationName, e);
                }
                LOG_NMA.warn("Attempt " + (i + 1) + " to " + operationName + " failed. Retrying...");
                try {
                    Thread.sleep(100 * (i + 1)); // Exponential backoff
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Interrupted during retry", ie);
                }
            }
        }
        throw new RuntimeException("Unexpected error in retryOperation for " + operationName);
    }

    public Promise<NMADataset> loadSingleNMAFileFromWsAsync(File file, Structure structure, Tunnel storedActiveTunnel, ModeExploration modeExpl,
            double amplitude, TunnelChartResult tunnelChartResultFromModeExpl) {

        return computeAsyncTask("Load Single NMA file for " + structure.getName(), () -> {
            try {
                LOG_NMA.info(String.format("Starting to load Single NMA file for structure: %s", structure.getName()));

                posInitMapByStruct = getInitialPositionMapByStruct(structure, getActiveInitialStructureSnapshotIdByStruct(structure));

                populateTunnelDataMaps(structure, storedActiveTunnel, modeExpl, selectionController, posInitTunnelMapByTunnel);

                setBoolSR(true);

                NMADataset nmaDatasetLoaded = SingleNMAChartExport.loadSingleNMAChart(file.getAbsolutePath(),
                        structure, amplitude, Lookup.getDefault().lookup(NMAController.class
                        ));

                if (nmaDatasetLoaded == null || nmaDatasetLoaded.isEmpty()) {
                    throw new RuntimeException(String.format("Failed to load valid Single NMA Chart for structure: %s", structure.getName()));
                }
                LOG_NMA.debug(String.format("Loaded Single NMA dataset with %d items for structure: %s",
                        nmaDatasetLoaded.getDataItems().size(), structure.getName()));

                tunnelPrecomputedDatasets.put(tunnelChartResultFromModeExpl, nmaDatasetLoaded);
                setDataset(NMADataType.NMA, nmaDatasetLoaded);
                LOG_NMA.info(String.format("Single NMA dataset set for structure: %s, Item count: %d", structure.getName(), nmaDatasetLoaded.getDataItems().size()));

                LOG_NMA.info(String.format("Single NMA file loaded and dataset set for structure: %s", structure.getName()));

                verifyDatasetState(structure);

                return nmaDatasetLoaded;
            } catch (Exception e) {
                LOG_NMA.error(String.format("Error in loadSingleNMAFileFromWsAsync for structure: %s", structure.getName()), e);
                throw new RuntimeException(e);
            }
        }).handle((result, ex) -> {
            if (ex != null) {
                LOG_NMA.error(String.format("Unhandled exception in loadSingleNMAFileFromWsAsync for structure: %s", structure.getName()), ex);
                return null;
            }
            return result;
        });
    }

    public void setCorrelationStickStateForStructure(Structure structure, boolean newState) {
        Boolean currentState = getCorrelationStickBooleanStructMap().getOrDefault(structure, false);

        // Check if the structure has a correlation map
        boolean hasCorrMap = getCorrMapByStruct(structure) != null;

        if (hasCorrMap && currentState != newState) {
            setCorrelationStickBooleanStructMap(structure, newState);

            if (newState) {
                activateCorrelationStrategy(structure, renderManager)
                        .whenComplete((r, t) -> {
                        });
            } else {
                renderManager.deactivateStructureRenderingType(structure, NMARenderingType.NMA_CORRELATION);
            }

            // Notify listeners
            fireCorrelationSticksListeners(structure);
        }
    }

    public void loadCorrelationFileFromWs(File file, Structure structure) {

        CorrelationLoader loader = new CorrelationLoader();

        // Invoke the computation
        loader.loadCrossCorrelationAsync(structure, file, result -> {
            // Re-enable the GUI components regardless of the loading outcome
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                NMATopComponent nmatp2 = (NMATopComponent) WindowManager.getDefault().findTopComponent("NMATopComponent");
                if (nmatp2 != null) {
                    nmatp2.setGUIEnabled(true, false, false);
                }
            });
        }).whenComplete((r, t) -> {
            // Handle successful completion or non-interrupted failure
            if (t == null) { // No error occurred, or it wasn't an interruption
                setDatasetCorrelationNMAResultMap(r, getLatestCompletedNMAResultByStructureUnwrapped(structure));

                setCorrelationDataset(r);

                // Re-enable all GUI components
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    NMATopComponent nmatp2 = (NMATopComponent) WindowManager.getDefault().findTopComponent("NMATopComponent");
                    if (nmatp2 != null) {
                        nmatp2.setGUIEnabled(true, false, false);
                    }
                });
            } else {
                // Check if the exception is InterruptedException or wraps one
                Throwable rootCause = t;
                while (rootCause instanceof CompletionException && rootCause.getCause() != null) {
                    rootCause = rootCause.getCause();
                }
                if (rootCause instanceof InterruptedException) {
                    // Specific handling for InterruptedException
                    LOG_NMA.warn("Operation was interrupted.");
                } else {
                    // General error handling
                    LOG_NMA.error("An error occurred: " + t.getMessage());
                }
            }
        })
                .exceptionally(t -> {
                    // Here, you already handled all cases, including InterruptedException, in the whenComplete block.
                    // This block can be used for additional error logging or fallback operations if not handled in whenComplete.
                    // It's important to return a default value for exceptionally block to complete the future chain.
                    return null; // Adjust as necessary for your method return type
                })
                .thenRun(() -> {
                    // This will run after either successful completion or handling in exceptionally.
                    // Activate NMARenderingType if it's not dependent on the success of the previous operations
                    synchronized (datasetCorrelationNMAResultMap) {
                        boolean isStructurePresentInDatasetCorrelationNMAResultMap = datasetCorrelationNMAResultMap.keySet()
                                .stream().anyMatch(d -> !d.getDataItems().isEmpty() && d.getDataItems().get(0) != null
                                && d.getDataItems().get(0).getRowResidue().getElement().getStructure().equals(structure));
                        if (isStructurePresentInDatasetCorrelationNMAResultMap) {
                            renderManager.activateStructureRenderingType(structure, NMARenderingType.NMA_CORRELATION);
                        }
                    }
                });
    }

    private void clearFluctuationData(Structure structure) {
        LOG_NMA.debug("Clearing fluctuation data for structure: " + structure.getName());
        // Clear relevant data structures for fluctuations
        getFluctMapByStruct(structure).clear();
        getFluctMapAllByStruct(structure).clear();
        getFluctuationComputationFuture(structure).cancel(true);
    }

    public CompletableFuture<Void> getFluctuationComputationFuture(Structure structure) {
        return fluctuationComputationsByStruct.getOrDefault(structure, CompletableFuture.completedFuture(null));
    }

    private void resetNMAResultIdGenerator() {
        nmaResultIdCounter = MIN_NMA_RESULT_ID;
    }

    private void resetNMACorrelationResultIdGenerator() {
        nmaCorrelationResultIdCounter = MIN_NMA_CORRELATION_RESULT_ID;
    }

    private void resetSingleNMAChartResultIdGenerator() {
        singleNMAChartResultIdCounter = MIN_SINGLE_NMA_CHART_RESULT_ID;
    }

    private void resetCombineNMAChartResultIdGenerator() {
        combineNMAChartResultIdCounter = MIN_COMBINE_NMA_CHART_RESULT_ID;
    }

    private void resetNMAFluctuationResultIdGenerator() {
        nmaFluctuationResultIdCounter = MIN_NMA_FLUCTUATION_RESULT_ID;
    }

    private void resetNMAsIdGenerator() {
        NMAsIdCounter = MIN_NMAS_ID;
    }

    private void resetNMAIdGenerator() {
        NMAIdCounter = MIN_NMA_ID;
    }

    private void resetNMACombinationIdGenerator() {
        NMACombinationIdCounter = MIN_NMA_COMBINATION_ID;
    }

    public int getCorrelationFilterDistanceSelectionSlider() {
        return correlationFilterDistanceSelectionSlider;
    }

    public void setCorrelationFilterDistanceSelectionSlider(int correlationFilterDistanceSelectionSlider) {
        this.correlationFilterDistanceSelectionSlider = correlationFilterDistanceSelectionSlider;
    }

    public boolean isMatrixSelectionFilterJButtonState() {
        return matrixSelectionFilterJButtonState;
    }

    public void setMatrixSelectionFilterJButtonState(boolean matrixSelectionFilterJButtonState) {
        this.matrixSelectionFilterJButtonState = matrixSelectionFilterJButtonState;
    }

    public boolean isAlignStructuresToggleButtonState() {
        return alignStructuresToggleButtonState;
    }

    public void setAlignStructuresToggleButtonState(boolean alignStructuresToggleButtonState) {
        this.alignStructuresToggleButtonState = alignStructuresToggleButtonState;
    }

    public void storeSelectedStructuresForAlignment(List<Integer> indicesList, List<Structure> selectedStructureList) {
        this.selectedStructuresForAlignmentMapByIndex = zipToMap(indicesList, selectedStructureList);
    }

    public Map<Integer, Structure> getSelectedStructuresForAlignmentMapByIndex() {
        return selectedStructuresForAlignmentMapByIndex;
    }

    /**
     * Enhanced version of getResultFileFromType that handles cross-platform
     * path resolution.
     *
     * @param fileType The type of file to find (e.g., "nma", "corr")
     * @param directory The directory to search in
     * @param structureName The name of the structure for context
     * @return The found file, or null if not found
     * @throws IOException If an error occurs during file searching
     */
    private File getResultFileFromType(String fileType, File directory, String structureName) throws IOException {
        LOG_NMA.info("Searching for " + fileType + " file in directory: " + directory);

        // Check directory existence
        if (directory == null || !directory.exists() || !directory.isDirectory()) {
            LOG_NMA.warn("Directory does not exist or is not a directory: " + directory);
            return null;
        }

        // Use PathResolver if available
        PathResolver pathResolver = Lookup.getDefault().lookup(PathResolver.class);
        if (pathResolver != null) {
            // Try to use structured naming format first
            Optional<File> resolvedFile = pathResolver.resolveFilePath(
                    new File(directory, structureName + "_" + fileType + ".dat"),
                    null, // No relative path for direct file lookup
                    fileType,
                    structureName
            );

            if (resolvedFile.isPresent()) {
                LOG_NMA.info("Found " + fileType + " file using structured naming: " + resolvedFile.get().getAbsolutePath());
                return resolvedFile.get();
            }
        }

        // Try different naming patterns
        String[] patterns = {
            structureName + "_" + fileType + ".dat", // Standard format
            "*_" + fileType + ".dat", // Any prefix
            "*." + fileType, // Any filename with extension
            "*" + fileType + "*" // Any filename containing the type
        };

        // Attempt to find file using various patterns
        for (String pattern : patterns) {
            LOG_NMA.info("Searching with pattern: " + pattern);

            File[] files = directory.listFiles((dir, name) -> {
                if (pattern.startsWith("*") && pattern.endsWith("*")) {
                    // *type* pattern
                    String searchTerm = pattern.substring(1, pattern.length() - 1);
                    return name.contains(searchTerm);
                } else if (pattern.startsWith("*")) {
                    // *suffix pattern
                    String suffix = pattern.substring(1);
                    return name.endsWith(suffix);
                } else if (pattern.endsWith("*")) {
                    // prefix* pattern
                    String prefix = pattern.substring(0, pattern.length() - 1);
                    return name.startsWith(prefix);
                } else {
                    // exact match
                    return name.equals(pattern);
                }
            });

            if (files != null && files.length > 0) {
                LOG_NMA.info("Found " + files.length + " matching files with pattern: " + pattern);

                // Sort by last modified time (most recent first)
                Arrays.sort(files, (f1, f2) -> Long.compare(f2.lastModified(), f1.lastModified()));

                LOG_NMA.info("Using file: " + files[0].getAbsolutePath());
                return files[0];
            }
        }

        // Try recursively searching subdirectories
        File[] subdirs = directory.listFiles(File::isDirectory);
        if (subdirs != null) {
            for (File subdir : subdirs) {
                try {
                    File found = getResultFileFromType(fileType, subdir, structureName);
                    if (found != null) {
                        return found;
                    }
                } catch (IOException e) {
                    // Skip subdirectory on error
                    LOG_NMA.warn("Error searching subdirectory: " + subdir.getName() + " - " + e.getMessage());
                }
            }
        }

        LOG_NMA.warn("No " + fileType + " file found in directory: " + directory);
        return null;
    }

    // Get the first file in the directory
    public static File getResultFileFromType(String fileType, File directory) throws IOException {
        if (directory == null || !directory.exists()) {
            return null;
        }

        // First, check for malformed or concatenated paths
        if (PathSanitizer.containsConcatenatedPath(directory.getAbsolutePath())) {
            String cleanPath = PathSanitizer.extractDominantPath(directory.getAbsolutePath());
            directory = new File(cleanPath);
            LOG_NMA.info("Fixed concatenated path in getResultFileFromType: " + cleanPath);
        }

        if (!directory.isDirectory()) {
            // If it's not a directory but exists, check if it's directly the file we want
            if (directory.isFile()) {
                try (BufferedReader in = new BufferedReader(new FileReader(directory))) {
                    String firstLine = in.readLine();
                    switch (fileType) {
                        case "nma":
                            if (firstLine != null && firstLine.contains("Normal modes text file from")) {
                                return directory;
                            }
                            break;
                        case "corr":
                            if (firstLine != null && firstLine.contains("Cross-correlation")) {
                                return directory;
                            }
                            break;
                        case "single-nma":
                            if (firstLine != null && firstLine.contains("Single Normal Mode Chart")) {
                                return directory;
                            }
                            break;
                        case "combine-nma":
                            if (firstLine != null && firstLine.contains("Combine Normal Mode Chart")) {
                                return directory;
                            }
                            break;
                    }
                }
            }
            return null;
        }

        // Check for direct filename match first (more efficient)
        File[] directMatches = directory.listFiles(f
                -> f.isFile() && f.getName().endsWith("_" + fileType + ".dat")
        );

        if (directMatches != null && directMatches.length > 0) {
            for (File match : directMatches) {
                try (BufferedReader in = new BufferedReader(new FileReader(match))) {
                    String firstLine = in.readLine();
                    if (firstLine != null) {
                        boolean isMatch = false;
                        switch (fileType) {
                            case "nma":
                                isMatch = firstLine.contains("Normal modes text file from");
                                break;
                            case "corr":
                                isMatch = firstLine.contains("Cross-correlation");
                                break;
                            case "single-nma":
                                isMatch = firstLine.contains("Single Normal Mode Chart");
                                break;
                            case "combine-nma":
                                isMatch = firstLine.contains("Combine Normal Mode Chart");
                                break;
                        }
                        if (isMatch) {
                            return match;
                        }
                    }
                } catch (IOException e) {
                    // Just try the next file
                }
            }
        }

        // If no direct match, check all files
        File[] files = directory.listFiles(f -> f.isFile());
        if (files != null && files.length > 0) {
            for (File file : files) {
                try (BufferedReader in = new BufferedReader(new FileReader(file))) {
                    String firstLine = in.readLine();
                    if (firstLine != null) {
                        boolean isMatch = false;
                        switch (fileType) {
                            case "nma":
                                isMatch = firstLine.contains("Normal modes text file from");
                                break;
                            case "corr":
                                isMatch = firstLine.contains("Cross-correlation");
                                break;
                            case "single-nma":
                                isMatch = firstLine.contains("Single Normal Mode Chart");
                                break;
                            case "combine-nma":
                                isMatch = firstLine.contains("Combine Normal Mode Chart");
                                break;
                        }
                        if (isMatch) {
                            return file;
                        }
                    }
                } catch (IOException e) {
                    // Just try the next file
                }
            }
        }

        return null; // No file found that matches the criteria
    }

    public void setSorting(boolean selected) {
        setIsSingleMatrixPlotChanged(true);
        sorting = selected;
        if (getDataset(NMADataType.NMA) != null) {
            getDataset(NMADataType.NMA).repaintJFreeChart();
        }
    }

    public boolean getSorting() {
        return sorting;
    }

    public void setSortingByAverageOverlap(boolean selected) {
        setIsSingleMatrixPlotChanged(true);
        sortingByAverageOverlap = selected;
        if (getDataset(NMADataType.NMA) != null) {
            getDataset(NMADataType.NMA).repaintJFreeChart();
        }
    }

    public boolean getSortingByAverageOverlap() {
        return sortingByAverageOverlap;
    }

    public void setColoringByAverageOverlap(boolean selected) {
        coloringByAverageOveralp = selected;
        if (getDataset(NMADataType.NMA) != null) {
            getDataset(NMADataType.NMA).repaintJFreeChart();
        }
    }

    public Boolean getColoringByAverageOverlap() {
        return coloringByAverageOveralp;
    }

    public boolean isSorting() {
        return sorting;
    }

    public boolean isSortingByAverageOverlap() {
        return sortingByAverageOverlap;
    }

    public boolean isColoringByAverageOveralp() {
        return coloringByAverageOveralp;
    }

    public void storeSingleMatrixPlotSize(double height, double width) {
        this.singleBlockHeight = height;
        this.singleBlockWidth = width;
    }

    public void storeCombineMatrixPlotSize(double height, double width) {
        this.combineBlockHeight = height;
        this.combineBlockWidth = width;
    }

    public double getSingleStroredBlockHeight() {
        return singleBlockHeight;
    }

    public double getSingleStroredBlockWidth() {
        return singleBlockWidth;
    }

    public boolean getIsMatrixPlotChanged() {
        return isSingleMatrixPlotChanged;
    }

    public void setIsSingleMatrixPlotChanged(boolean isSingleMatrixPlotChanged) {
        this.isSingleMatrixPlotChanged = isSingleMatrixPlotChanged;
    }

    public boolean isIsCombineMatrixPlotChanged() {
        return isCombineMatrixPlotChanged;
    }

    public void setIsCombineMatrixPlotChanged(boolean isCombineMatrixPlotChanged) {
        this.isCombineMatrixPlotChanged = isCombineMatrixPlotChanged;
    }

    public double getCombineStroredBlockHeight() {
        return combineBlockHeight;
    }

    public double getCombineStroredBlockWidth() {
        return combineBlockWidth;
    }

    public boolean isIsAChainFilter() {
        return isAChainFilter;
    }

    public void setIsAChainFilter(boolean isAChainFilter) {
        this.isAChainFilter = isAChainFilter;
        getSpecificListeners(NMACorrelationListener.class
        ).stream().forEach((listener) -> {
            listener.onCorrelationThresholdChanged();
        });
    }

    public void setIsVectorField(boolean isVectorField) {
        this.isVectorField = isVectorField;
    }

    public boolean isIsVectorField() {
        return isVectorField;
    }

    public void setTrajToAllTunnels(boolean selected) {
        trajToAllTunnels = selected;
    }

    public void setTrajMinimized(boolean selected) {
        trajMinimized = selected;
    }

    public boolean isTrajToAllTunnels() {
        return trajToAllTunnels;
    }

    public boolean isTrajMinimized() {
        return trajMinimized;
    }

    public void setScRebuildRMS(boolean selected) {
        isScRebuildRMS = selected;
    }

    public boolean isScRebuildRMS() {
        return true;
    }

    public List<String> getTempComputedForChainListByStruct(Structure structure) {
        return tempComputedForChainListByStruct.get(structure);
    }

    public void setTempComputedForChainListByStruct(Structure structure, List<String> tempComputedForChainList) {
        List<Chain> listChain = new ArrayList<>(structure.getChains(new HashSet(tempComputedForChainList)));
        Map<Chain, List<Integer>> sequenceIdComputedForChainMap = null;
        if (getSequenceIdComputedForChainMapByStruct(structure) != null) {
            sequenceIdComputedForChainMap = getSequenceIdComputedForChainMapByStruct(structure);
        } else {
            sequenceIdComputedForChainMap = new HashMap<>();
        }
        for (Chain ch : listChain) {
            List<Residue> resList = ch.getResidues().stream().filter(res -> res.isAminoAcid() && !res.isSolvent()).collect(Collectors.toList());
            sequenceIdComputedForChainMap.put(ch, Arrays.asList(resList.get(0).getId() + 1, resList.get(resList.size() - 1).getId() + 1));
        }

        putSequenceIdComputedForChainMapByStruct(structure, sequenceIdComputedForChainMap);

        if (!listChain.isEmpty()) {
            resdiuesFromComputedForChainList = listChain.get(0).getResidues().stream().filter(res -> res.isAminoAcid() && !res.isSolvent()).collect(Collectors.toList());
        }

        this.tempComputedForChainListByStruct.put(structure, tempComputedForChainList);
    }

    public boolean isAlignmentButtonActivable() {
        return isAlignementButtonActivable;
    }

    public void setIsAlignmentButtonActivable(boolean isAlignmentButtonActivable) {
        this.isAlignementButtonActivable = isAlignmentButtonActivable;
    }

    public boolean isStructuralAlignmentToggle() {
        return isStructuralAlignmentToggle;
    }

    public void setIsStructuralAlignmentToggle(boolean isStructuralAlignmentToggle) {
        this.isStructuralAlignmentToggle = isStructuralAlignmentToggle;

        getSpecificListeners(NMAFluctuationListener.class
        ).stream().forEach((listener) -> {
            listener.onStructuralAlignmentModeActivated();
        });
    }

    public boolean isComparativeModeFlucts() {
        return isComparativeModeFlucts;
    }

    public void setIsComparativeModeFlucts(boolean isComparativeModeFlucts) {
        this.isComparativeModeFlucts = isComparativeModeFlucts;
        if (isComparativeModeFlucts) {
            getSpecificListeners(NMAFluctuationListener.class
            ).stream().forEach((listener) -> {
                listener.onComparativeModeActivated();
            });
        } else {
            getSpecificListeners(NMAFluctuationListener.class
            ).stream().forEach((listener) -> {
                listener.onComparativeModeDeactivated();
            });
        }
    }

    public HashMap<File, List<String>> getComputedForChainFileListMap() {
        return computedForChainFileListMap;
    }

    public void setComputedForChainFileListMap(HashMap<File, List<String>> computedForChainFileListMap) {
        this.computedForChainFileListMap = computedForChainFileListMap;
    }

    public Map<Structure, Tunnel> getSelTunnelChartMapByStruct() {
        return selTunnelChartMapByStruct;
    }

    public void setSelTunnelChartMapByStruct(Map<Structure, Tunnel> selTunnelChartMapByStruct) {
        this.selTunnelChartMapByStruct = selTunnelChartMapByStruct;
    }

    public void setIsColorStrategyFluctWanted(boolean isColorStrategyFluctWanted) {
        this.isColorStrategyFluctWanted = isColorStrategyFluctWanted;
    }

    public Map<Chain, List<Integer>> getSequenceIdComputedForChainMapByStruct(Structure structure) {
        return sequenceIdComputedForChainMapByStruct.get(structure);
    }

    public void putSequenceIdComputedForChainMapByStruct(Structure structure, Map<Chain, List<Integer>> inputMap) {
        sequenceIdComputedForChainMapByStruct.put(structure, inputMap);
    }

    public Map<Tunnel, Boolean> getTunnelsComputedByModeTrajMap() {
        return tunnelsComputedByModeTrajMap;
    }

    public Boolean getIsTunnelComputedByModeTraj(Tunnel tunnel) {
        return tunnelsComputedByModeTrajMap.get(tunnel);
    }

    public boolean getIsFromWorkspaceVolatile() {
        return isFromWorkspaceVolatile;
    }

    public void setIsFromWorkspaceVolatile(boolean value) {
        isFromWorkspaceVolatile = value;
    }

    public boolean isGlobalLoadingFromWorkspace() {
        return isGlobalLoadingFromWorkspace;
    }

    public void setGlobalLoadingFromWorkspace(boolean loading) {
        this.isGlobalLoadingFromWorkspace = loading;
    }

    public void setTunnelComputedByModeTraj(Tunnel tunnel, boolean isTunnelComputedByModeTraj) {
        this.tunnelsComputedByModeTrajMap.put(tunnel, isTunnelComputedByModeTraj);
    }

    public void toggleTunnelsComputedByModeTraj(Tunnel tunnel) {
        Boolean isTunnelComputedByModeTraj = this.tunnelsComputedByModeTrajMap.get(tunnel);
        this.tunnelsComputedByModeTrajMap.put(tunnel, !isTunnelComputedByModeTraj);
    }

    public Map<CorrelationDataset, NMAResult> getDatasetCorrelationNMAResultMap() {
        return datasetCorrelationNMAResultMap;
    }

    public void setDatasetCorrelationNMAResultMap(CorrelationDataset corrDat, NMAResult nmaRes) {
        this.datasetCorrelationNMAResultMap.put(corrDat, nmaRes);
    }

    public Map<Integer, Structure> getStructureIndicesFromWorkspace() {
        return structureIndicesFromWorkspace;
    }

    public HashMap<Structure, Integer> getInitialLowerSliderValueMapByStruct() {
        return initialLowerSliderValueMapByStruct;
    }

    public HashMap<Structure, Integer> getInitialUpperSliderValueMapByStruct() {
        return initialUpperSliderValueMapByStruct;
    }

    /**
     * Sets the flag indicating whether the main slider is currently driving the
     * mode/combination change.
     */
    public void setComingFromMainSlider(boolean val) {
        comingFromMainSlider = val;
    }

    /**
     * Returns true if the current combination or mode change is coming from the
     * main slider in NMATopComponent.
     */
    public boolean isComingFromMainSlider() {
        return comingFromMainSlider;
    }

    public boolean isIsComparativeToggleSyncing() {
        return isComparativeToggleSyncing;
    }

    public void setIsComparativeToggleSyncing(boolean isComparativeToggleSyncing) {
        this.isComparativeToggleSyncing = isComparativeToggleSyncing;
    }

}
