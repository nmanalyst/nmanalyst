package cz.caver.renderer;

import com.caversoft.clipplane.ClipPlane;
import com.caversoft.clipplane.ClipPlaneListener;
import com.caversoft.clipplane.ClipPlaneManager;
import com.caversoft.color.Color;
import com.caversoft.color.ColorListener;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.configuration.Configuration;
import com.caversoft.configuration.ConfigurationListener;
import com.caversoft.core.gui.util.EventQueueUtils;
import com.caversoft.core.utilities.DebugUtils;
import com.caversoft.log.Log;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteListener;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.structure.controller.StructureActivityListener;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.dynamics.DynamicsListener;
import com.caversoft.tunnel.color.TunnelColorController;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.StorableTunnel;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GLAnimatorControl;
import com.jogamp.opengl.awt.GLJPanel;
import com.jogamp.opengl.util.awt.gl2es2.TextRenderer;
import cz.caver.controller.gizmo.GizmoController;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionChangeListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.controller.selection.StorableGlobalSelection;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.controller.settings.SettingsController;
import cz.caver.controller.settings.SettingsEvent;
import cz.caver.controller.settings.SettingsListener;
import cz.caver.controller.window.text.WindowTextController;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.pick.PickManager;
import cz.caver.renderer.pick.PickResult;
import cz.caver.renderer.pipeline.BasicPipeline;
import cz.caver.renderer.pipeline.DepthPeelingPipeline;
import cz.caver.renderer.pipeline.Framebuffer;
import cz.caver.renderer.pipeline.Pipeline;
import cz.caver.renderer.renderable.AxesRenderer;
import cz.caver.renderer.renderable.Renderable;
import cz.caver.renderer.renderable.RenderableChannelStateListener;
import cz.caver.renderer.renderable.RenderableStructure;
import cz.caver.renderer.renderable.RenderableStructureSelection;
import cz.caver.renderer.renderable.RenderableTunnel;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.state.RenderState;
import cz.caver.renderer.strategy.*;
import cz.caver.renderer.strategy.deprecated.AtomColorStrategy;
import cz.caver.renderer.strategy.selection.SelectionBallAndStickStrategy;
import cz.caver.renderer.strategy.selection.SelectionDotStrategy;
import cz.caver.renderer.strategy.selection.SelectionRenderingStrategy;
import cz.caver.renderer.strategy.selection.SelectionResidueLabelingStrategy;
import cz.caver.renderer.strategy.selection.SelectionSpherePatchStrategy;
import cz.caver.renderer.strategy.selection.SelectionSphereStrategy;
import cz.caver.renderer.strategy.selection.SelectionStickStrategy;
import cz.caver.renderer.strategy.selection.TransparentSelectionSurfaceStrategy;
import cz.caver.renderer.strategy.structure.AlphaTraceStrategy;
import cz.caver.renderer.strategy.structure.BallAndStickAOStrategy;
import cz.caver.renderer.strategy.structure.BallAndStickStrategy;
import cz.caver.renderer.strategy.structure.CartoonStrategy;
import cz.caver.renderer.strategy.structure.CustomLabelingStrategy;
import cz.caver.renderer.strategy.structure.DotStrategy;
import cz.caver.renderer.strategy.structure.HighlightStrategy;
import cz.caver.renderer.strategy.structure.NonBatchedLineStrategy;
import cz.caver.renderer.strategy.structure.PointStrategy;
import cz.caver.renderer.strategy.structure.SphereAOStrategy;
import cz.caver.renderer.strategy.structure.SphereIntersectionStrategy;
import cz.caver.renderer.strategy.structure.SpherePatchStrategy;
import cz.caver.renderer.strategy.structure.StickAOStrategy;
import cz.caver.renderer.strategy.structure.StickStrategy;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import cz.caver.renderer.strategy.structure.TransparentLevelSetSurfaceStrategy;
import cz.caver.renderer.strategy.tunnel.TransparentTunnelDetailedStrategy;
import cz.caver.renderer.strategy.tunnel.TunnelCenterlineStrategy;
import cz.caver.renderer.strategy.tunnel.TunnelDotStrategy;
import cz.caver.renderer.strategy.tunnel.TunnelHighlightStrategy;
import cz.caver.renderer.strategy.tunnel.TunnelRenderingStrategy;
import cz.caver.renderer.strategy.tunnel.TunnelSphereStrategy;
import cz.caver.renderer.util.CenteringUtils;
import cz.caver.renderer.util.RenderingUtils;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.WorkspaceStateListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.Point;
import java.io.File;
import java.util.*;
import java.util.concurrent.TimeUnit;
import javax.vecmath.Matrix3f;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Renders all renderables. Is responsible for listening to all kinds of events
 * that may affect what is displayed in the visualization window.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@ServiceProvider(service = RenderManager.class)
@WorkspaceMember(uuid = "db85e4b3-c56a-40cf-b612-de43535038e2", dependecies = {
    "com.caversoft.loader.LoaderController",
    "cz.caver.controller.selection.SelectionController",
    "com.caversoft.tunnel.controller.TunnelController",
    "cz.caver.controller.labeling.CustomLabelingController"
})
public class RenderManager implements StructureListener,
        StructureActivityListener, StructureModificationListener,
        SelectionListener, SelectionChangeListener,
        DynamicsListener, TunnelListener, SiteListener, ClipPlaneListener, SettingsListener,
        WorkspaceListener, WorkspaceStateListener, ConfigurationListener, ColorListener {

    /**
     * Log.
     */
    private Log log = new Log(RenderManager.class);
    /**
     * Controllers and managers.
     */
    private DisplayManager displayManager;
    private StructureController structureController;
    private SiteController siteController = Lookup.getDefault().lookup(SiteController.class);
    private WindowTextController windowTextController = Lookup.getDefault().lookup(WindowTextController.class);
    private TunnelController tunnelController;
    private SelectionController selectionController;
    private DynamicsController dynamicsController;
    private SettingsController settingsController;
    private GizmoController gizmoController;
    private PickManager pickManager;
    private ClipPlaneManager clipPlaneManager = Lookup.getDefault().lookup(ClipPlaneManager.class);
    private FogManager fogManager;
    private Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
    private TunnelColorController tunnelColorController;
    private StructureColorController structureColorController;
    private SelectionColorController selectionColorController;
    private ScreenshotManager screenshotManager;
    /**
     * Rendering pipelines.
     */
    private Pipeline basicPipeline = new BasicPipeline();
    private Pipeline depthPeelingPipeline = new DepthPeelingPipeline();
    private Set<Pipeline> initializedPipelines = new HashSet<>();
    private Pipeline activePipeline;
    /**
     * Framebuffer used for rendering.
     */
    private Framebuffer framebuffer;
    /**
     * Transparency on/off.
     */
    private boolean transparent = false;
    /**
     * Quality. Useful hint when producing ultra-high-res screenshots.
     */
    private RenderingQuality quality = RenderingQuality.NORMAL;
    /**
     * Registered rendering event listeners.
     */
    private Set<StructureRenderingListener> structureRenderingListeners;
    private Set<SelectionRenderingListener> selectionRenderingListeners;
    private Set<TunnelRenderingListener> tunnelRenderingListeners;
    /**
     * Rendering strategies.
     */
    private Map<RenderingType, RenderingStrategy> renderingStrategies;
    // For jogamp bug workaround
    private EmptyStructureRenderingStrategy emptyStructureRenderingStrategy;
//    // Custom labels - can label even arbitrary point in space
//    private CustomLabelingStrategy customLabelingStrategy;
    /**
     * Renderables. Can become out sync when something depending on the
     * renderable is removed and the manager is asked to refresh the image.
     */
    private Map<Structure, RenderableStructure> renderableStructures;
    private Map<Tunnel, RenderableTunnel> renderableTunnels;
    private Set<Renderable> renderables2d;
    /**
     * Pre processors.
     */
    private Set<RenderingPreProcessor> preProcessors = new HashSet<>();
    /**
     * Post processors.
     */
    private Set<RenderingPostProcessor> postProcessors = new HashSet<>();
    /**
     * Flag indicating, that an active structure is being rendered.
     */
    private boolean renderingStarted;
    /**
     * Gizmo was selected.
     */
    private boolean gizmoMovementMode;
    /**
     * Gizmo is highlighted.
     */
    private boolean gizmoHighlighted;
    /**
     * Axes renderer.
     */
    private AxesRenderer axesRenderer = new AxesRenderer();
    /**
     * Font used for performance reporting.
     */
    private Font performanceFont;
    /**
     * For rendering axis labels
     */
    private TextRenderer performanceTextRenderer;
    /**
     * Last frame time (nanoseconds).
     */
    private long lastFrameTime = -1;
    /**
     * Delta time of current frame to last frame (nanoseconds).
     */
    private long frameTimeDelta = 0;
    /**
     * For performance view smoothing.
     */
    private float lastPerformanceUpdateTimer = 0f;
    private String fpsText = "";
    private String msText = "";
    /**
     * Flag used when loading to disable screen refreshing. Volatile since it is
     * set from CA-Workspace thread.
     */
    private volatile boolean loading;
    /**
     * Flag indicating whether Ambient Occlusion is enabled for MDs.
     */
    private boolean aoInDynamicsEnabled = true;
    /**
     * Debug properties.
     */
    private boolean debugRenderWireframe = false;

    public RenderManager() {
        displayManager = Lookup.getDefault().lookup(DisplayManager.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        dynamicsController = Lookup.getDefault().lookup(DynamicsController.class);
        pickManager = Lookup.getDefault().lookup(PickManager.class);
        settingsController = Lookup.getDefault().lookup(SettingsController.class);
        fogManager = Lookup.getDefault().lookup(FogManager.class);
        gizmoController = Lookup.getDefault().lookup(GizmoController.class);
        tunnelColorController = Lookup.getDefault().lookup(TunnelColorController.class);
        structureColorController = Lookup.getDefault().lookup(StructureColorController.class);
        selectionColorController = Lookup.getDefault().lookup(SelectionColorController.class);
        screenshotManager = Lookup.getDefault().lookup(ScreenshotManager.class);

        init();

        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        camera.setOrtho(settingsController.isOrthographicProjectionEnabled());

        structureRenderingListeners = new HashSet<>();
        selectionRenderingListeners = new HashSet<>();
        tunnelRenderingListeners = new HashSet<>();

        renderingStrategies = new HashMap<>();

        renderableStructures = new LinkedHashMap<>();
        renderableTunnels = new LinkedHashMap<>();
        renderables2d = new LinkedHashSet<>();

        // structure rendering strategies are registered
        renderingStrategies.put(StructureRenderingType.STRUCTURE_POINTS, new PointStrategy(10, .25f, false));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_POINTS_NOBONDS, new PointStrategy(10, .25f, true));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_DOTS, new DotStrategy(2, 12));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_ATRACE, new AlphaTraceStrategy(20.0f, 24));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_LINES, new NonBatchedLineStrategy(40));

        int lodDistsSpheres[] = { 15, 80, 140 };
        int lodDistsSpheresHQ[] = { 30, 160, 280 };
        int lodDistsSticks[] = { 10, 20, 50 };
        int lodDistsSticksHQ[] = { 40, 80, 200 };
        renderingStrategies.put(StructureRenderingType.STRUCTURE_VDW, new TestingSphereStrategy(2, 25, false));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_VDW_AO, new SphereAOStrategy(4, lodDistsSpheres, lodDistsSpheresHQ, 25, false));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_VDW_PATCH, new SpherePatchStrategy(2, 25, false));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_STICKS, new StickStrategy(3, 2f, 25));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_STICKS_AO, new StickAOStrategy(4, lodDistsSticks, lodDistsSticksHQ, 2f, 25));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_BSTICKS, new BallAndStickStrategy(3, 25, 3, 25));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_BSTICKS_AO, new BallAndStickAOStrategy(4, lodDistsSpheres, lodDistsSpheresHQ, 5, 4, lodDistsSticks, lodDistsSticksHQ, 5));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_BSTICKS_PATCH, new SpherePatchStrategy(2, 25, true));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_CARTOON, new CartoonStrategy(10));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_SURFACE, new TransparentLevelSetSurfaceStrategy(200, 70, 1.4f, 3, true));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_LABELS, new LabelingStrategy(new Font(Font.DIALOG, Font.PLAIN, 9)));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_CUSTOM_LABELS, new CustomLabelingStrategy(Font.DIALOG, Font.BOLD));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_SPHERE_COLLISIONS, new SphereIntersectionStrategy());
        renderingStrategies.put(StructureRenderingType.STRUCTURE_PORE_AXIS, new PoreAxisStrategy(8)); // new TestingSphereStrategy(4, 10, false));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_GENERAL_GIZMO, new GeneralGizmoStrategy(10));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_GIZMO, new GizmoStrategy(30, 10));
        renderingStrategies.put(StructureRenderingType.STRUCTURE_HIGHLIGHTED, new HighlightStrategy(2, 25, 1.05f, 0.2f));

        // some test, old and probably deprecated strategies
        // TODO probably remove in release2, used from Bioprodict and Developement only
        renderingStrategies.put(StructureRenderingType.STRUCTURE_ATOM_COLOR, new AtomColorStrategy(2, 25, false));

        // selection rendering strategies are registered
        renderingStrategies.put(SelectionRenderingType.SELECTION_DOTS, new SelectionDotStrategy());
        renderingStrategies.put(SelectionRenderingType.SELECTION_VDW, new SelectionSphereStrategy(4, lodDistsSpheres, lodDistsSpheresHQ, 15, false));
        renderingStrategies.put(SelectionRenderingType.SELECTION_STICKS, new SelectionStickStrategy(4, lodDistsSticks, lodDistsSticksHQ, 2f, 15));
        renderingStrategies.put(SelectionRenderingType.SELECTION_BSTICKS, new SelectionBallAndStickStrategy(4, lodDistsSpheres, lodDistsSpheresHQ, 15, 4, lodDistsSticks, lodDistsSticksHQ, 15));
        renderingStrategies.put(SelectionRenderingType.SELECTION_VDW_PATCH, new SelectionSpherePatchStrategy(2, 15, false));
        renderingStrategies.put(SelectionRenderingType.SELECTION_BSTICKS_PATCH, new SelectionSpherePatchStrategy(2, 15, true));
        renderingStrategies.put(SelectionRenderingType.SELECTION_SURFACE, new TransparentSelectionSurfaceStrategy(200, 70, 1.0f, 3, true));
        renderingStrategies.put(SelectionRenderingType.SELECTION_RESIDUE_LABELS, new SelectionResidueLabelingStrategy(new Font(Font.DIALOG, Font.PLAIN, 14)));
        // tunnel rendering strategies are registered
        renderingStrategies.put(TunnelRenderingType.TUNNEL_DOTS, new TunnelDotStrategy());
        renderingStrategies.put(TunnelRenderingType.TUNNEL_CENTERLINE, new TunnelCenterlineStrategy(14, false));
        renderingStrategies.put(TunnelRenderingType.TUNNEL_CLUSTER_CENTERLINE, new TunnelCenterlineStrategy(200, true)); // batchSize originally 40
        renderingStrategies.put(TunnelRenderingType.TUNNEL_SPHERES, new TunnelSphereStrategy(2, 25, 0.2f));
        renderingStrategies.put(TunnelRenderingType.TUNNEL_DETAILED_SURFACE, new TransparentTunnelDetailedStrategy(180, 3, true));
        renderingStrategies.put(TunnelRenderingType.TUNNEL_HIGHLIGHT, new TunnelHighlightStrategy(2, 25));

        // info text on screen
        renderingStrategies.put(GeneralRenderingType.GENERAL_WINDOWTEXT, new WindowTextStrategy());
        // measurement strategy
        renderingStrategies.put(GeneralRenderingType.GENERAL_MEASUREMENT, new MeasurementsStrategy(new Font(Font.DIALOG, Font.BOLD, 11), this));

        /* No longer used strategies */
        //renderingStrategies.put(StructureRenderingType.STRUCTURE_BINDING_SITE, new BindingSiteStrategy(3.0f));
        //renderingStrategies.put(StructureRenderingType.STRUCTURE_POINTS, new SphereIntersectionStrategy());
        //renderingStrategies.put(StructureRenderingType.STRUCTURE_DOTS, new TriangulationStrategy());
        //renderingStrategies.put(StructureRenderingType.STRUCTURE_VALENCES, new ValencesStrategy(24));
        //renderingStrategies.put(TunnelRenderingType.TUNNEL_POINTS, new TunnelSimpleMeshStrategy(6, 2, 1, 2, false));
        //renderingStrategies.put(TunnelRenderingType.TUNNEL_SURFACE, new TunnelSimpleMeshStrategy(6, 2, 1, 2, true));
        //renderingStrategies.put(TunnelRenderingType.TUNNEL_REDUCED_SURFACE, new TunnelSurfaceStrategy(180, 4, 2f, true));
        //renderingStrategies.put(TunnelRenderingType.TUNNEL_SUBDIVISION_SURFACE, new TunnelSubdivisionStrategy(3, 2));
        //renderingStrategies.put(ChannelRenderingType.TUNNEL_REDUCED_SURFACE, new ChannelReducedSurfaceStrategy(2.0f, 0.4f, 4));
        //renderingStrategies.put(ChannelRenderingType.TUNNEL_SURFACE, new TunnelSurfaceStrategy(120, 4, 2f));
        //renderingStrategies.put(TunnelRenderingType.TUNNEL_TEST_SPHERES, new DynamicChannelSphereTestStrategy(2, 25));
        //renderingStrategies.put(TunnelRenderingType.TUNNEL_TEST_SPHERES, new DynamicChannelSphereTestStrategy(2, 25));
        //renderingStrategies.put(StructureRenderingType.STRUCTURE_CAVITIES, new LevelSetSurfaceStrategy(200, 70, 1.0f, 3, false));
        //renderingStrategies.put(StructureRenderingType.STRUCTURE_MEASUREMENT, new MeasurementStrategy(12));
        //renderingStrategies.put(StructureRenderingType.STRUCTURE_VOLUME_TEXTURE, new Volume3DTextureStrategy());
        //renderingStrategies.put(SelectionRenderingType.SELECTION_BOUNDING_BOX, new SelectionBoundingBoxStrategy());
        //renderingStrategies.put(StructureRenderingType.STRUCTURE_BINDING_SITE_VOLUME, new BindingSiteVolumeStrategy(2, 25));
        //renderingStrategies.put(StructureRenderingType.STRUCTURE_BINDING_SITE_SURFACE, new BindingSiteSurfaceStrategy(20, 3, 1.0f));
        //renderingStrategies.put(SelectionRenderingType.SELECTION_LABELS, new SelectionLabelingStrategy(new Font(Font.DIALOG, Font.PLAIN, 9)));
        //renderingStrategies.put(StructureRenderingType.STRUCTURE_CAVITIES, new CavitySphereStrategy(0.001f, 2, 25));
        //customLabelingStrategy = new CustomLabelingStrategy(Font.DIALOG, Font.PLAIN);
        emptyStructureRenderingStrategy = new EmptyStructureRenderingStrategy();

        renderingStarted = false;

        performanceFont = new Font(Font.MONOSPACED, Font.BOLD, 16);
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        structureController.addStructureModificationListener(this);
        selectionController.addSelectionListener(this);
        selectionController.addSelectionChangeListener(this);
        tunnelController.addTunnelEventListener(this);
        siteController.addSiteListener(this);
        dynamicsController.registerListener(this);
        clipPlaneManager.addClipPlaneListener(this);
        settingsController.addSettingsListener(this);
        configuration.addConfigurationListener(this);
        tunnelColorController.addColorListener(this);
        structureColorController.addColorListener(this);
        selectionColorController.addColorListener(this);

        // register screenshot manager as rendering postprocessor
        registerPreProcessor(screenshotManager);
        registerPostProcessor(screenshotManager);
    }

    public void registerRenderingStrategy(RenderingType type, AbstractRenderingStrategy strategy) {
        if (renderingStrategies.containsKey(type)) {
            throw new IllegalStateException("Strategy for given type already exists: " + type);
        }
        renderingStrategies.put(type, strategy);
    }

    public void registerPreProcessor(RenderingPreProcessor processor) {
        preProcessors.add(processor);
    }

    public void registerPostProcessor(RenderingPostProcessor processor) {
        postProcessors.add(processor);
    }

    private void initPipeline(GL2GL3 gl, Pipeline pipeline) {
        DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
        // TODO: How to do it?
        GLJPanel panel = dm.getGLPanel(DisplayType.DEFAULT);
        pipeline.init(gl, panel.getWidth(), panel.getHeight());
    }

    public void reshape(GL2GL3 gl, int width, int height) {
        if (activePipeline == null) {
            return;
        }
        if (!initializedPipelines.contains(activePipeline)) {
            initPipeline(gl, activePipeline);
            initializedPipelines.add(activePipeline);
        }
        activePipeline.reshape(gl, width, height);
    }

    public Framebuffer getFramebuffer() {
        return framebuffer;
    }

    public void setFramebuffer(Framebuffer framebuffer) {
        this.framebuffer = framebuffer;
    }

    public boolean isTransparent() {
        return transparent;
    }

    public void setTransparent(boolean transparent) {
        this.transparent = transparent;
    }

    public RenderingQuality getQuality() {
        return quality;
    }

    public void setQuality(RenderingQuality quality) {
        this.quality = quality;
    }

    public boolean debugIsRenderWireframeEnabled() {
        return RenderingOptionsPanelController.isWireframeRenderingEnabled();
    }

    public void debugSetRenderWireframeEnabled(boolean enabled) {
        debugRenderWireframe = enabled;
        //RenderingRefresher.requestRefresh();
    }

    /**
     * Returns structure rendering strategy corresponding to given structure rendering type.
     *
     * @param type
     * @return structure rendering strategy
     */
    public StructureRenderingStrategy getStructureRenderingStrategy(RenderingType type) {
        if (renderingStrategies.get(type) instanceof StructureRenderingStrategy) {
            return (StructureRenderingStrategy) renderingStrategies.get(type);
        }
        return null;
    }

    /**
     * Returns selection rendering strategy corresponding to given selection rendering type.
     *
     * @param type
     * @return selection rendering strategy
     */
    public SelectionRenderingStrategy getSelectionRenderingStrategy(RenderingType type) {
        if (renderingStrategies.get(type) instanceof SelectionRenderingStrategy) {
            return (SelectionRenderingStrategy) renderingStrategies.get(type);
        }
        return null;
    }

    /**
     * Returns channel rendering strategy corresponding to given channel rendering type.
     *
     * @param type
     * @return
     */
    public TunnelRenderingStrategy getTunnelRenderingStrategy(RenderingType type) {
        if (renderingStrategies.get(type) instanceof TunnelRenderingStrategy) {
            return (TunnelRenderingStrategy) renderingStrategies.get(type);
        }
        return null;
    }

    /**
     * Colors the detailed tunnel surface by a diffuse color.
     *
     * @param tunnel
     * @param diffuseColor
     */
//    public void recolorTunnelDetailedSurface(Tunnel tunnel, Color diffuseColor) {
//        TunnelDetailedStrategy tsd = (TunnelDetailedStrategy) this.getChannelRenderingStrategy(TunnelRenderingType.TUNNEL_DETAILED_SURFACE);
//
//        tsd.getSurfaceManager().recolor(this.getRenderableTunnel(tunnel), diffuseColor);
//    }
    /**
     * Returns renderable structure corresponding to given structure.
     *
     * @param structure
     * @return renderable structure
     */
    public RenderableStructure getRenderableStructure(Structure structure) {
        return renderableStructures.get(structure);
    }

    /**
     * Returns all renderable structures.
     *
     * @return
     */
    public Collection<RenderableStructure> getRenderableStructures() {
        return renderableStructures.values();
    }

    /**
     * Returns renderable channel corresponding to given channel id.
     *
     * @param tunnel
     * @return renderable channel
     */
    public RenderableTunnel getRenderableTunnel(Tunnel tunnel) {
        return renderableTunnels.get(tunnel);
    }

    /**
     * Creates and adds a new renderable structure.
     *
     * @param structure
     */
    private void addRenderableStructure(Structure structure) {
        RenderableStructure rs = new RenderableStructure(structure);

        if (!RenderingOptionsPanelController.getCenterWhenLoaded()) {
            Vector3f translation = new Vector3f(rs.getCenteringTranslation());
            translation.negate();
            rs.setTranslation(translation);
        }
        
        // apply centering if performed before
        RenderableStructure other = renderableStructures.values().stream()
                .findAny().orElse(null);
        if (other != null) {
            rs.setSceneCenter(other.getSceneCenter());
        }

        // if all structure's atoms are C-Alpha, structure is viewed as Alpha Trace by default
        if (structure.getCAlphaAtoms().size() == structure.getAtomCount()) {
            rs.addRenderingStrategy(StructureRenderingType.STRUCTURE_ATRACE, getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_ATRACE));
        } else {
            // else lines visualisation mode is set
            rs.addRenderingStrategy(StructureRenderingType.STRUCTURE_LINES, getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_LINES));
            rs.addRenderingStrategy(StructureRenderingType.STRUCTURE_POINTS_NOBONDS, getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_POINTS_NOBONDS));
            rs.addRenderingStrategy(StructureRenderingType.STRUCTURE_HIGHLIGHTED, getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_HIGHLIGHTED));
        }
        rs.addRenderingStrategy(StructureRenderingType.STRUCTURE_CUSTOM_LABELS, getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_CUSTOM_LABELS));

        // renderable structure selections are added
        for (int i : selectionController.getStructureSelections(structure).keySet()) {
            rs.addRenderableStructureSelection(i, selectionController.getStructureSelections(structure).get(i));
            //rs.addSelectionRenderingStrategy(i, SelectionRenderingType.SELECTION_DOTS, getSelectionRenderingStrategy(SelectionRenderingType.SELECTION_DOTS));

            // copy current selection renderig types from active selection
            for (GlobalSelection selection : selectionController.getActiveSelections()) {
                if (!selection.getSelectedElements().isEmpty()) {
                    // take the first element from selection and obtain its structure
                    Structure struct = selection.getSelectedElements().iterator().next().getStructure();

                    // find renderable structure
                    for (RenderableStructureSelection rss : getRenderableStructure(struct).getRenderableStructureSelections().values()) {
                        // and copy all rendering types
                        for (RenderingType rt : rss.getRenderingTypes()) {
                            if (rt instanceof SelectionRenderingType) {
                                rs.addSelectionRenderingStrategy(i, rt, getSelectionRenderingStrategy(rt));
                            }
                        }
                    }
                }
            }
        }
        rs.addRenderingStrategy(StructureRenderingType.STRUCTURE_VDW, getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_VDW));
        renderableStructures.put(structure, rs);
        //gizmo strategies always active
        rs.addRenderingStrategy(StructureRenderingType.STRUCTURE_GIZMO, getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_GIZMO));
        rs.addRenderingStrategy(StructureRenderingType.STRUCTURE_GENERAL_GIZMO, getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_GENERAL_GIZMO));
    }

    public void addRenderable2D(Renderable renderable) {
        renderables2d.add(renderable);
        RenderingRefresher.requestRefresh();
    }

    public void removeRenderable2D(Renderable renderable) {
        if (renderables2d.remove(renderable)) {
            RenderingRefresher.requestRefresh();
        }
    }

    /**
     * Removes a renderable structure corresponding to given structure.
     *
     * @param structure
     */
    private void removeRenderableStructure(Structure structure) {
        if (tunnelController.getTunnelResults(structure) != null) {
            // removes all structure's renderable tunnels
            for (TunnelResult result : tunnelController.getTunnelResults(structure)) {
                for (Tunnel tunnel : result.getTunnels()) {
                    removeRenderableTunnel(structure, tunnel);
                }
            }
        }
        RenderableStructure rs = getRenderableStructure(structure);

        for (RenderingStrategy strategy : renderingStrategies.values()) {
            if (strategy instanceof StructureRenderingStrategy) {
                ((StructureRenderingStrategy) strategy).removeStructure(rs);
            }
        }

        rs.removeRenderingStrategy(StructureRenderingType.STRUCTURE_GIZMO);
        renderableStructures.remove(structure);
    }

    /**
     * Adds renderable channel.
     *
     * @param structure
     * @param tunnel
     */
    private void addRenderableTunnel(Structure structure, Tunnel tunnel) {
        // record is added to corresponding renderable structure
        RenderableTunnel rt = getRenderableStructure(structure).addRenderableTunnel(tunnel);
        // record is added to render manager
        renderableTunnels.put(tunnel, rt);
        // default rendering strategy is set
        rt.addRenderingStrategy(TunnelRenderingType.TUNNEL_SPHERES, getTunnelRenderingStrategy(TunnelRenderingType.TUNNEL_SPHERES));
    }

    /**
     * Removes renderable channel.
     *
     * @param structure
     * @param tunnel
     */
    private void removeRenderableTunnel(Structure structure, Tunnel tunnel) {
        // structure could be removed already
        RenderableStructure rs = getRenderableStructure(structure);
        if (rs != null) {
            rs.removeRenderableTunnel(tunnel);
        }
        renderableTunnels.remove(tunnel);
    }

    /**
     * Removes renderable channels present in given channel set.
     *
     * @param structure
     * @param result
     */
    private void removeRenderableTunnels(Structure structure, TunnelResult result) {
        for (Tunnel tunnel : result.getTunnels()) {
            // structure could be removed already
            RenderableStructure rs = getRenderableStructure(structure);
            if (rs != null) {
                rs.removeRenderableTunnel(tunnel);
            }
            RenderableTunnel rc = renderableTunnels.get(tunnel);
            if (rc != null) {
                for (RenderingStrategy strategy : renderingStrategies.values()) {
                    if (strategy instanceof TunnelRenderingStrategy) {
                        ((TunnelRenderingStrategy) strategy).removeTunnel(rc);
                    }
                }
            }
            renderableTunnels.remove(tunnel);
        }
    }

    /**
     * Activates given rendering type for all active structures.
     *
     * @param renderingType
     */
    public void activateStructureRenderingType(RenderingType renderingType) {
        activateStructureRenderingType(renderingType, true);
    }
    
    /**
     * Activates given rendering type for either all or active only structures.
     *
     * @param renderingType
     * @param activeOnly
     */
    public void activateStructureRenderingType(RenderingType renderingType, boolean activeOnly) {
        Collection<Structure> structures;
        if (activeOnly) {
            structures = structureController.getActiveDataItems();
        } else {
            structures = structureController.getStructures();
        }
        for (Structure structure : structures) {
            activateStructureRenderingType(structure, renderingType);
        }
    }

    /**
     * Activates given rendering type for given structure.
     *
     * @param structure
     * @param renderingType
     */
    public void activateStructureRenderingType(Structure structure, RenderingType renderingType) {
        if (getRenderableStructure(structure) == null) {
            return;
        }
        getRenderableStructure(structure).addRenderingStrategy(renderingType, getStructureRenderingStrategy(renderingType));
        if (structureController.isActive(structure)) {
            fireStructureRenderingTypeActivated(structure, renderingType);
        }
        RenderingRefresher.requestRefresh();
    }

    /**
     * Deactivates given rendering type for all active structures.
     *
     * @param renderingType
     */
    public void deactivateStructureRenderingType(RenderingType renderingType) {
        deactivateStructureRenderingType(renderingType, true);
    }
    
    /**
     * Deactivates given rendering type for either all or active only structures.
     *
     * @param renderingType
     * @param activeOnly
     */
    public void deactivateStructureRenderingType(RenderingType renderingType, boolean activeOnly) {
        Collection<Structure> structures;
        if (activeOnly) {
            structures = structureController.getActiveDataItems();
        } else {
            structures = structureController.getStructures();
        }
        for (Structure structure : structures) {
            getRenderableStructure(structure).removeRenderingStrategy(renderingType);
        }
        fireStructureRenderingTypeDeactivated(null, renderingType);
        RenderingRefresher.requestRefresh();
    }

    /**
     * Deactivates given rendering type for given structure.
     *
     * @param structure
     * @param renderingType
     */
    public void deactivateStructureRenderingType(Structure structure, RenderingType renderingType) {
        if (getRenderableStructure(structure) != null) {
            getRenderableStructure(structure).removeRenderingStrategy(renderingType);
            fireStructureRenderingTypeDeactivated(structure, renderingType);
            RenderingRefresher.requestRefresh();
        }
    }

    private void deactivateAllStructureRenderingTypes(Structure structure) {
        RenderableStructure renderable = getRenderableStructure(structure);
        Set<RenderingType> activeRenderingTypes = new HashSet<>(renderable.getRenderingTypes());
        for (RenderingType renderingType : activeRenderingTypes) {
            deactivateStructureRenderingType(structure, renderingType);
        }
    }

    public void showBindingSite(Structure structure) {
//        for (RenderableStructure rs : renderableStructures.values()) {
//            rs.setActiveSiteGizmoActive(false);
//        }
        RenderableStructure rs = renderableStructures.get(structure);
        //if (rs != null) {
        rs.getActiveSiteGizmo().setCenter(new Vector3f(siteController.getCurrentSite().getPosition()));
        rs.setActiveSiteGizmoActive(true);
        //}
        activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_GIZMO);
        //activateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_BINDING_SITE);
    }

    public void hideBindingSite(Structure structure) {
        getRenderableStructure(structure).setActiveSiteGizmoActive(false);
        deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_GIZMO);
        //deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_BINDING_SITE);
    }

    public void updateBindingSiteGizmoPosition(Structure structure, Vector3f position) {
        if (getRenderableStructure(structure) != null) {
            getRenderableStructure(structure).setActiveSiteGizmoCenter(position);
        }
    }

    /**
     * Activates given rendering type for all active tunnels.
     *
     * @param renderingType rendering type to be activated
     */
    public void activateTunnelRenderingType(RenderingType renderingType) {
        for (Tunnel tunnel : tunnelController.getActiveDataItems()) {
            getRenderableTunnel(tunnel).addRenderingStrategy(renderingType, getTunnelRenderingStrategy(renderingType));
        }
        fireTunnelRenderingTypeActivated(tunnelController.getActiveDataItems(), renderingType);
        RenderingRefresher.requestRefresh();
    }

//    /**
//     * Activates given rendering type for all channels belonging to given
//     * structure.
//     *
//     * @param structure given structure
//     * @param renderingType rendering type to be activated
//     */
//    public void activateTunnelRenderingType(Structure structure, TunnelRenderingType renderingType) {
//        for (TunnelResult result : structure.getTunnelResults()) {
//            for (Tunnel tunnel : result.getTunnels()) {
//                getRenderableTunnel(tunnel).addRenderingStrategy(renderingType, getChannelRenderingStrategy(renderingType));
//            }
//        }
//        fireChannelRenderingTypeActivated(structure, renderingType);
//        refresh();
//    }
    /**
     * Activates given rendering type for all given channels. Deactivates all other rendering types.
     *
     * @param tunnels
     * @param renderingType
     */
    public void setTunnelRenderingType(Collection<Tunnel> tunnels, RenderingType renderingType) {
        for (Tunnel tunnel : tunnels) {
            getRenderableTunnel(tunnel).setRenderingStrategy(renderingType, getTunnelRenderingStrategy(renderingType));
        }
        fireTunnelRenderingTypeSet(tunnels, renderingType);
        RenderingRefresher.requestRefresh();
    }

    /**
     * Activates given rendering type for all given tunnels.
     *
     * @param tunnels related tunnels
     * @param renderingType rendering type to be activated
     */
    public void activateTunnelRenderingType(Collection<Tunnel> tunnels, RenderingType renderingType) {
        for (Tunnel tunnel : tunnels) {
            getRenderableTunnel(tunnel).addRenderingStrategy(renderingType, getTunnelRenderingStrategy(renderingType));
        }
        fireTunnelRenderingTypeActivated(tunnels, renderingType);
        RenderingRefresher.requestRefresh();
    }

    /**
     * Activates given rendering type for all channels belonging to given channel.
     *
     * @param tunnel given channel
     * @param renderingType rendering type to be activated
     */
    public void activateTunnelRenderingType(Tunnel tunnel, RenderingType renderingType) {
        getRenderableTunnel(tunnel).addRenderingStrategy(renderingType, getTunnelRenderingStrategy(renderingType));
        fireTunnelRenderingTypeActivated(Arrays.asList(tunnel), renderingType);
        RenderingRefresher.requestRefresh();
    }

    /**
     * Deactivates given rendering type for all active tunnels.
     *
     * @param renderingType rendering type to be deactivated
     */
    public void deactivateTunnelRenderingType(RenderingType renderingType) {
        //boolean changeFlag = false;
        for (Tunnel tunnel : tunnelController.getActiveDataItems()) {
            //RenderableTunnel rt = getRenderableTunnel(tunnel);
            //if (rt != null) {
            //rt.removeRenderingStrategy(renderingType);
            //changeFlag = true;
            //}
            if (renderableTunnels.containsKey(tunnel)) {
                getRenderableTunnel(tunnel).removeRenderingStrategy(renderingType);
            }
        }

        //if (changeFlag) {
        fireTunnelRenderingTypeDeactivated(tunnelController.getActiveDataItems(), renderingType);
        RenderingRefresher.requestRefresh();
        //}
    }

    public void deactivateTunnelRenderingType(Tunnel tunnel, RenderingType renderingType) {
        if (renderableTunnels.containsKey(tunnel)) {
            getRenderableTunnel(tunnel).removeRenderingStrategy(renderingType);
        }
        fireTunnelRenderingTypeDeactivated(Collections.singleton(tunnel), renderingType);
        RenderingRefresher.requestRefresh();
    }

    private void deactivateAllTunnelRenderingTypes(Tunnel tunnel) {
        RenderableTunnel renderable = getRenderableTunnel(tunnel);
        Set<RenderingType> activeRenderingTypes = new HashSet<>(renderable.getRenderingTypes());
        for (RenderingType renderingType : activeRenderingTypes) {
            deactivateTunnelRenderingType(tunnel, renderingType);
        }
        RenderingRefresher.requestRefresh();
    }

    public boolean isStructureRenderingTypePresent(RenderingType type) {
        for (Structure structure : structureController.getStructures()) {
            if (getRenderableStructure(structure).isRenderingStrategyActive(type)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Determines if given tunnel rendering type is present for at least one active tunnel.
     *
     * @param type
     * @return true if at least one active tunnel has given rendering type active, false otherwise.
     */
    public boolean isTunnelRenderingTypePresent(RenderingType type) {
        for (Tunnel tunnel : tunnelController.getActiveDataItems()) {
            if (renderableTunnels.containsKey(tunnel) && getRenderableTunnel(tunnel).isRenderingStrategyActive(type)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Determines if given tunnel rendering type is present for at least one tunnel (not only active).
     *
     * @param type
     * @return true if at least one active tunnel has given rendering type active, false otherwise.
     */
    public boolean isTunnelRenderingTypePresentAmongAll(Structure structure, TunnelRenderingType type) {
        List<TunnelResult> results = tunnelController.getTunnelResults(structure);
        for (TunnelResult tr : results) {
            for (Tunnel tunnel : tr.getTunnels()) {
                if (getRenderableTunnel(tunnel).isRenderingStrategyActive(type)) {
                    return true;
                }
            }
        }
        return false;
    }

//    /**
//     * Deactivates given rendering type for all channels belonging to given
//     * structure.
//     *
//     * @param structure given structure
//     * @param renderingType rendering type to be deactivated
//     */
//    public void deactivateTunnelRenderingType(Structure structure, TunnelRenderingType renderingType) {
//        for (TunnelResult result : structure.getTunnelResults()) {
//            for (Tunnel tunnel : result.getTunnels()) {
//                getRenderableTunnel(tunnel).removeRenderingStrategy(renderingType);
//            }
//        }
//        fireChannelRenderingTypeDeactivated(structure, renderingType);
//        refresh();
//    }
    /**
     * Deactivates given rendering type for all given tunnels.
     *
     * @param tunnels related tunnels
     * @param renderingType rendering type to be deactivated
     */
    public void deactivateTunnelRenderingType(Collection<Tunnel> tunnels, RenderingType renderingType) {
        for (Tunnel tunnel : tunnels) {
            getRenderableTunnel(tunnel).removeRenderingStrategy(renderingType);
        }
        fireTunnelRenderingTypeDeactivated(tunnels, renderingType);
        RenderingRefresher.requestRefresh();
    }

    public void activateSelectionRenderingType(GlobalSelection selection, RenderingType selectionRenderingType) {
        for (RenderableStructure rs : renderableStructures.values()) {
            if (rs != null) {
                rs.addSelectionRenderingStrategy(selection.getId(), selectionRenderingType, getSelectionRenderingStrategy(selectionRenderingType));
            }
        }
        RenderingRefresher.requestRefresh();
    }

    public void deactivateSelectionRenderingType(GlobalSelection selection, RenderingType selectionRenderingType) {
        // renderable structures can be out of sync
        synchronizeRenderableStructures();
        for (RenderableStructure rs : renderableStructures.values()) {
            rs.removeSelectionRenderingStrategy(selection.getId(), selectionRenderingType);
        }
        RenderingRefresher.requestRefresh();
    }

    /**
     * Sets given renderable structure given activity flag.
     *
     * @param structure
     * @param active
     */
    public void setRenderableStructureActive(Structure structure, boolean active) {
        if (renderableStructures.containsKey(structure)) {
            getRenderableStructure(structure).setActive(active);
        }
    }

    /**
     * Sets given renderable structure given visibility flag.
     *
     * @param structure
     * @param visible
     */
    public void setRenderableStructureVisible(Structure structure, boolean visible) {
        getRenderableStructure(structure).setVisible(visible);
        fireStructureVisibilityChanged(structure);
        RenderingRefresher.requestRefresh();
    }

    /**
     * Sets given selection given visibility flag.
     *
     * @param selection
     * @param visible
     */
    public void setRenderableSelectionVisible(GlobalSelection selection, boolean visible) {
        selection.setVisible(visible);
        fireSelectionVisibilityChanged(selection);
        RenderingRefresher.requestRefresh();
    }

    /**
     * Sets given selection given locked flag.
     *
     * @param selection
     * @param locked
     */
    public void setRenderableSelectionLocked(GlobalSelection selection, boolean locked) {
        selectionController.setSelectionLocked(selection, locked);
        fireSelectionStateChanged(selection);
        RenderingRefresher.requestRefresh();
    }

    /**
     * Sets given renderable channel given visibility flag.
     *
     * @param tunnel
     * @param visible
     */
    public void setRenderableTunnelVisible(Tunnel tunnel, boolean visible) {
        this.setRenderableTunnelVisibleWithoutRefreshing(tunnel, visible);
        RenderingRefresher.requestRefresh();
    }

    public void setRenderableTunnelVisibleWithoutRefreshing(Tunnel tunnel, boolean visible) {
        getRenderableTunnel(tunnel).setVisible(visible);
    }

    /**
     * Sets given renderable channel set given visibility flag.
     *
     * @param channelSet
     * @param visible
     */
    public void setRenderableTunnelResultVisible(TunnelResult channelSet, boolean visible) {
        for (Tunnel tunnel : channelSet.getTunnels()) {
            getRenderableTunnel(tunnel).setVisible(visible);
            //setRenderableTunnelVisible(tunnel, visible);
        }
        RenderingRefresher.requestRefresh();
    }

    /**
     * Sets given renderable structure given locked for transformation.
     *
     * @param structure
     * @param locked
     */
    public void setRenderableStructureTransformationLocked(Structure structure, boolean locked) {
        getRenderableStructure(structure).setLocked(locked);
        fireStructureStateChanged(structure);
        RenderingRefresher.requestRefresh();
    }

    /**
     * Locks/unlocks given renderable structure. It is essential to lock the
     * structure when adding/removing some elements.
     *
     * @param structure
     * @param locked
     * 
     * @deprecated Use {@link StructureController#lockStructureRead}/{@link StructureController#unlockStructureRead}
     * or {@link StructureController#lockStructureWrite}/{@link StructureController#unlockStructureWrite} instead.
     */
    @Deprecated
    public void setRenderableStructureLocked(Structure structure, boolean locked) {
        getRenderableStructure(structure).setVisible(!locked);

        if (!locked) {
            // TODO causes some double recomputations, e.g., LSMS
            ((NonBatchedLineStrategy) getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_LINES)).structureChanged(new StructureEvent(this, structure));
            ((SphereAOStrategy) getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_VDW_AO)).requestRecomputation(structure);
            ((StickAOStrategy) getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_STICKS_AO)).requestRecomputation(structure);
            ((BallAndStickAOStrategy) getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_BSTICKS_AO)).requestRecomputation(structure);
            StructureRenderingStrategy strategy = getStructureRenderingStrategy(StructureRenderingType.STRUCTURE_SURFACE);
            //if (strategy instanceof LevelSetSurfaceStrategy) {
            //    ((LevelSetSurfaceStrategy) strategy).refreshSurface(structure);
            //} else
            if (strategy instanceof TransparentLevelSetSurfaceStrategy) {
                ((TransparentLevelSetSurfaceStrategy) strategy).refreshSurface(structure);
            }
        }
    }

    /**
     * Sets all the renderable structures activity flag.
     *
     * @param active
     */
//    private void setAllRenderableStructuresActive(boolean active) {
//        for (RenderableStructure rs : renderableStructures.values()) {
//            rs.setActive(active);
//        }
//        //refresh();
//    }
    // <- cleaned, not cleaned->
    
    public void setRenderableStructureTransformation(Structure structure, Matrix4f rotation, Vector3f translation) {
        RenderableStructure renderable = getRenderableStructure(structure);
        renderable.setRotation(rotation);
        renderable.setTranslation(translation);
        RenderingRefresher.requestRefresh();
    }

    public boolean debugIsBasicPipelineSet() {
        return activePipeline == basicPipeline;
    }

    public boolean debugIsDepthPeelingPipelineSet() {
        return activePipeline == depthPeelingPipeline;
    }

    public void debugSetPipeline(Pipeline.Type pipeline) {
        if (pipeline == Pipeline.Type.BASIC) {
            activePipeline = basicPipeline;
        } else if (pipeline == Pipeline.Type.DEPTH_PEELING) {
            activePipeline = depthPeelingPipeline;
        }
        RenderingRefresher.requestRefresh();
    }

    public void init(GL2GL3 gl) {
        // Set framebuffer to OpenGL default framebuffer
        framebuffer = Framebuffer.getDefault(gl);
        // Choose rendering pipeline
        boolean depthPeeling = gl.isGL4();
        if (depthPeeling) {
            activePipeline = depthPeelingPipeline;
        } else {
            activePipeline = basicPipeline;
        }
    }

    public void render(GL2GL3 gl) {
        if (!initializedPipelines.contains(activePipeline)) {
            initPipeline(gl, activePipeline);
            initializedPipelines.add(activePipeline);
        }
        
        // set frame time delta, useful for processors and renderables
        long time = System.nanoTime();
        frameTimeDelta = time - lastFrameTime;
        
        // invoke rendering pre processors, e.g., ScreenshotManager
        for (RenderingPreProcessor processor : preProcessors) {
            processor.preProcess(gl);
        }

        fogManager.updateFog(gl);
        
        //Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        //gl.glTranslatef(camera.getGlobalTranslation().x, camera.getGlobalTranslation().y, camera.getGlobalTranslation().z);
        List<? extends Renderable> structures = new ArrayList<>(renderableStructures.values());
        activePipeline.render(gl, framebuffer, structures);
        
        RenderStateManager renderStateManager = Lookup.getDefault().lookup(RenderStateManager.class);
        for (GeneralRenderingType type : GeneralRenderingType.values()) {
            RenderingStrategy strategy = renderingStrategies.get(type);
            if (strategy != null) {
                renderStateManager.beginRender(gl);
                strategy.render(gl);
                renderStateManager.endRender(gl);
            }
        }

        if (!transparent) {
            // apply fog
            framebuffer.bind(gl);
            renderBackgroundAndFog(gl);
            framebuffer.unbind(gl);
        }

        // invoke rendering post processors, e.g., ScreenshotManager, VideoCapture
        for (RenderingPostProcessor processor : postProcessors) {
            processor.postProcess(gl);
        }
        
        if (DebugUtils.isDebugEnabled()) {
            renderPerformanceInfo();
        }
        
        // render axes and center
        boolean centerVisible = settingsController.isShowCenterEnabled();
        axesRenderer.render(gl, centerVisible);

        // be able to revert GL state
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.beginRender(gl);
        
        rs.getDepthTest().setEnabled(gl, false);
        rs.getBlend().setEnabled(gl, true);
        rs.getBlend().setFunc(gl, GL.GL_SRC_ALPHA, GL.GL_ONE_MINUS_SRC_ALPHA);
        
        for (Renderable renderable : renderables2d) {
            renderable.render(gl);
        }
        
        rsm.endRender(gl);
        
        lastFrameTime = time;
    }

    private void renderBackgroundAndFog(GL2GL3 gl) {
        // prepare OpenGL state
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.beginRender(gl);
        
        // set blending function and disable depth test
        rs.setBlendEnabled(gl, true);
        rs.getBlend().setFunc(gl, GL.GL_ONE_MINUS_DST_ALPHA, GL.GL_DST_ALPHA);
        rs.setDepthTestEnabled(gl, false);
        
        Color bgColor = (Color) configuration.getParameter("BACKGROUND_COLOR");
        RenderingUtils.renderFullscreenQuad(gl, bgColor);
        
        // restore OpenGL state
        rsm.endRender(gl);
    }

    private void renderPerformanceInfo() {
        if (frameTimeDelta == 0) {
            return;
        }
        
        if (performanceTextRenderer == null) {
            performanceTextRenderer = new TextRenderer(performanceFont, 0.25f);
        }
        
        GLJPanel panel = displayManager.getGLPanel(DisplayType.DEFAULT);
        
        lastPerformanceUpdateTimer -= frameTimeDelta / 1_000_000_000f;
        if (lastPerformanceUpdateTimer < 0f) {
            lastPerformanceUpdateTimer += settingsController.getPerformanceShowInterval();
            int fps = Math.round(1_000_000_000f / frameTimeDelta);
            int millis = (int) TimeUnit.NANOSECONDS.toMillis(frameTimeDelta);
            fpsText = fps + " fps ";
            msText = millis + "  ms ";
        }
        
        performanceTextRenderer.beginRendering(panel.getWidth(), panel.getHeight());
        performanceTextRenderer.setColor(0.0f, 0.0f, 0.0f, 1.0f);
        int rSpace = (int) performanceFont.getStringBounds(fpsText, performanceTextRenderer.getFontRenderContext()).getWidth();
        performanceTextRenderer.draw(fpsText, panel.getWidth() - rSpace, panel.getHeight() - performanceFont.getSize());
        rSpace = (int) performanceFont.getStringBounds(msText, performanceTextRenderer.getFontRenderContext()).getWidth();
        performanceTextRenderer.draw(msText, panel.getWidth() - rSpace, panel.getHeight() - 2 * performanceFont.getSize());
        performanceTextRenderer.endRendering();
    }
    
    /**
     * Applies the structural alignment on given structures. It aligns the
     * {@code s1} and {@code s2} structures, transformation is applied only to
     * {@code s2} structure.
     *
     * @param translationA translation vector of the first structure
     * @param translationB translation vector of the second structure
     * @param rotationB rotation matrix, it is applied to structure {@code s2}
     * @param s1 first structure
     * @param s2 second structure
     */
    public void applyAlignment(Vector3f translationA, Vector3f translationB, Matrix4f rotationB, Structure s1, Structure s2) {
        RenderableStructure rs1 = getRenderableStructure(s1);
        RenderableStructure rs2 = getRenderableStructure(s2);
        
        Vector3f centeringTranslation = new Vector3f(translationB);
        
        Matrix3f rotScale = new Matrix3f();
        rotationB.getRotationScale(rotScale);
        if (rotScale.determinant() < 0) {
            // fix improper rotation calculated by alignment
            rotScale.setScale(-1f);
        }
        Matrix4f rotation = new Matrix4f(rotationB);
        rotation.setRotationScale(rotScale);
        rotation.mul(rotation, rs1.getRotation());
        
        // translate from common center of mass (COM) to COM of rs1
        Vector3f comTranslation = new Vector3f();
        comTranslation.sub(rs1.getCenteringTranslation(), translationA);
        Matrix4f invRotation1 = new Matrix4f(rs1.getRotation());
        invRotation1.transpose();
        invRotation1.transform(comTranslation);
        
        Vector3f translation = new Vector3f(rs1.getTranslation());
        translation.add(comTranslation);
        
        rs2.setCenteringTranslation(centeringTranslation);
        rs2.setRotation(rotation);
        rs2.setTranslation(translation);

        RenderingRefresher.requestRefresh();
    }

    /**
     * Resets all transformations. Moves all loaded structures to their origin
     * and centers the camera on the largest structure.
     */
    public void resetScene() {
        resetScene(true);
    }

    /**
     * Resets all transformations. Moves all loaded structures to their origin
     * and centers the camera on the largest structure if requested.
     * 
     * @param centerLargest
     */
    public void resetScene(boolean centerLargest) {
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        camera.setRotationMatrixToIdentity();
        
        RenderableStructure largest = null;
        for (RenderableStructure rs : renderableStructures.values()) {
            // reset translation
            Vector3f translation = new Vector3f();
            if (!RenderingOptionsPanelController.getCenterWhenLoaded()) {
                translation.set(rs.getCenteringTranslation());
                translation.negate();
            }
            rs.setTranslation(translation);
            
            // reset rotation
            Matrix4f identity = new Matrix4f();
            identity.setIdentity();
            rs.setRotation(identity);
            
            // find largest structure
            if (rs.isVisible()) {
                if (largest == null || largest.getBoundingBox().getRadius() < rs.getBoundingBox().getRadius()) {
                    largest = rs;
                }
            }
        }

        if (centerLargest && largest != null) {
            CenteringUtils.center(largest.getStructure());
        }
    }

    /**
     * Perspective/orthographic projection.
     */
    public void setOrthoGraphicProjection(boolean ortho) {
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        if (camera.isOrtho() != ortho) {
            camera.setOrtho(ortho);
            RenderingRefresher.requestRefresh();
        }
    }

    /**
     * Requests display refresh.
     */
    public void refresh() {
        // refreshing is handled already when animating
        GLAnimatorControl animator = displayManager.getAnimator(DisplayType.DEFAULT);
        if (!loading && !animator.isAnimating()) {
            displayManager.display(DisplayType.DEFAULT);
        }
    }
    
    /**
     * Gets last frame time in nanoseconds.
     * 
     * @return last frame time
     */
    public long getLastFrameTime() {
        return lastFrameTime;
    }
    
    /**
     * Gets delta time between current frame and last frame in nanoseconds.
     * 
     * @return frame time delta
     */
    public long getFrameTimeDelta() {
        return frameTimeDelta;
    }

    /**
     * Invalidates all registered rendering strategies (e.g. when OpenGL gl is lost - when window is minimized etc).
     */
    public void invalidateAll() {
        // invalide initialized pipelines
        for (Pipeline pipeline : initializedPipelines) {
            pipeline.invalidate();
        }
        initializedPipelines.clear();
        // invalide rendering strategies
        for (RenderingStrategy strategy : renderingStrategies.values()) {
            strategy.invalidate();
        }
        // invalidate renderable structures, due to clip plane effect
        for (RenderableStructure rs : renderableStructures.values()) {
            rs.invalidate();
        }
        // invalidate other
        axesRenderer.invalidate();
        emptyStructureRenderingStrategy.invalidate();
        performanceTextRenderer = null;
    }

    //    @Override
//    public void selectionElementAdded(SelectionEvent e) {
//        Atom atom = (Atom) e.getElement();
//        System.out.println("Element: " + atom.getStructure() + " [" + atom + "] added to selection:" + e.getSelection());
//    }
//
//    @Override
//    public void selectionElementRemoved(SelectionEvent e) {
//        throw new UnsupportedOperationException("Not supported yet.");
//    }
    private void synchronizeRenderableStructures() {
        Set<Structure> structures = new HashSet<>(renderableStructures.keySet());
        for (Structure structure : structures) {
            if (!structureController.structureExists(structure)) {
                removeRenderableStructure(structure);
            }
        }
    }

    /* Not used nowadays because there is not anything renderable dependant on tunnels.
     *
     private void synchronizeRenderableTunnels() {
     Iterator<Tunnel> tunnelsIt = renderableTunnels.keySet().iterator();
     while (tunnelsIt.hasNext()) {
     Tunnel tunnel = tunnelsIt.next();
     if (!tunnelController.tunnelExists(tunnel)) {
     removeRenderableTunnel(tunnel.getStructure(), tunnel);
     }
     }
     }
     */
    @Override
    public void structureAdded(StructureEvent e) {
        addRenderableStructure(e.getStructure());

        // camera is fitted on added structure
        CenteringUtils.center(e.getStructure());

        // refresh() is on purpose here (NOT requestRefresh())! after every model is added
        // the rendering window is updated
        refresh(); // RenderingRefresher.requestRefresh();
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        // structure could be removed already
        if (renderableStructures.containsKey(e.getStructure())) {
            removeRenderableStructure(e.getStructure());
        }
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void structureChanged(StructureEvent e) {
        RenderingRefresher.requestRefresh();
    }
    
    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        // if structure rendering hasn't been started yet
        if (!renderingStarted) {
            fireStructureRenderingStarted();
        }
        // activate all added structures
        for (Structure structure : structures) {
            setRenderableStructureActive(structure, true);
        }
        // first activated structure's renderable types are activated
        for (RenderingType renderingType : getRenderableStructure(structures.get(0)).getRenderingTypes()) {
            fireStructureRenderingTypeActivated(null, renderingType);
        }
        //refresh();
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        fireStructureRenderingTypesChanged();
//        if (structures != null) {
        for (Structure structure : structures) {
            setRenderableStructureActive(structure, false);
        }
//        } else {
//            // all renderable structures are deactivated
//            for (RenderableStructure rs : renderableStructures.values()) {
//                rs.setActive(false);
//            }
//        }
        if (structureController.getActiveDataItems().isEmpty()) {
            if (renderingStarted) {
                fireStructureRenderingFinished();
                fireChannelRenderingFinished();
            }
        } else {
            // first found active structure's renderable types are activated
            for (RenderingType renderingType : getRenderableStructure(structureController.getFirstActiveDataItem()).getRenderingTypes()) {
                fireStructureRenderingTypeActivated(null, renderingType);
            }
        }
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void selectionAdded(GlobalSelection selection) {
        // renderable structure selections for newly added selection are added to proper renderable structures
        for (Structure cs : selection.getStructureSelections().keySet()) {
            getRenderableStructure(cs).addRenderableStructureSelection(selection.getId(), selection.getStructureSelections().get(cs));
            getRenderableStructure(cs).addSelectionRenderingStrategy(selection.getId(), SelectionRenderingType.SELECTION_BSTICKS, getSelectionRenderingStrategy(SelectionRenderingType.SELECTION_BSTICKS));
            getRenderableStructure(cs).addSelectionRenderingStrategy(selection.getId(), SelectionRenderingType.SELECTION_BSTICKS_PATCH, getSelectionRenderingStrategy(SelectionRenderingType.SELECTION_BSTICKS_PATCH));
            //getRenderableStructure(cs).addSelectionRenderingStrategy(e.getSelection().getId(), SelectionRenderingType.SELECTION_DOTS, getSelectionRenderingStrategy(SelectionRenderingType.SELECTION_DOTS));
        }
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        // renderable structures can be out of sync
        synchronizeRenderableStructures();
        // renderable structure selections of the removed selection are removed from proper renderable structures
        for (Structure cs : selection.getStructureSelections().keySet()) {
            RenderableStructure rs = getRenderableStructure(cs);
            if (rs != null) {
                rs.removeRenderableStructureSelection(selection.getId());
            }
        }
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
        // nothing
    }
    
    @Override
    public void selectionElementsAdded(GlobalSelection selection, Collection<StructureElement> elements) {
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void selectionElementsRemoved(GlobalSelection selection, Collection<StructureElement> elements) {
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void selectionChanged(GlobalSelection selection) {
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void onDynamicsStateChanged(Structure structure) {
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        for (Tunnel c : e.getTunnelResult().getTunnels()) {
            addRenderableTunnel(e.getStructure(), c);
        }
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        // renderable structures and tunnels can be out of sync
        synchronizeRenderableStructures();
        removeRenderableTunnel(e.getStructure(), e.getTunnel());
        if (!tunnelController.hasTunnels(e.getStructure())) {
            fireChannelRenderingFinished();
        }
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        // renderable structures and tunnels can be out of sync
        synchronizeRenderableStructures();
        removeRenderableTunnels(e.getStructure(), e.getTunnelResult());
        if (!tunnelController.hasTunnels(e.getStructure())) {
            fireChannelRenderingFinished();
        }
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        try {
            fireChannelRenderingTypesChangedEvent();
            if (tunnelController.hasActiveTunnels()) {
                fireChannelRenderingStarted();
                // if structure wasn't removed
                if (e.getTunnel() != null) {
                    // channel's renderable types are activated
                    for (RenderingType rt : getRenderableTunnel(e.getTunnel()).getRenderingTypes()) {
                        fireTunnelRenderingTypeActivated(Arrays.asList(e.getTunnel()), rt);
                    }
                } else {
                    if (e.getTunnelResult() != null) {
                        // channelset's first channel's renredable types are activated
                        for (Tunnel t : e.getTunnelResult().getTunnels()) {
                            for (RenderingType renderingType : getRenderableTunnel(t).getRenderingTypes()) {
                                fireTunnelRenderingTypeActivated(Arrays.asList(t), renderingType);
                            }
                        }
                    } else {
                        // first found active channel's renderable types are activated
                        for (Tunnel t : tunnelController.getActiveDataItems()) {
                            for (RenderingType renderingType : getRenderableTunnel(t).getRenderingTypes()) {
                                fireTunnelRenderingTypeActivated(Arrays.asList(t), renderingType);
                            }
                        }
                    }
                }
            } else {
                fireChannelRenderingFinished();
            }
            // selected channels highlight
            if (settingsController.isChannelSelectionHighlightEnabled()) {
                for (Tunnel tunnel : renderableTunnels.keySet()) {
                    if (tunnelController.isActive(tunnel)) {
                        getRenderableTunnel(tunnel).addRenderingStrategy(TunnelRenderingType.TUNNEL_DOTS, getTunnelRenderingStrategy(TunnelRenderingType.TUNNEL_DOTS));
                    } else {
                        getRenderableTunnel(tunnel).removeRenderingStrategy(TunnelRenderingType.TUNNEL_DOTS);
                    }
                }
            }
            RenderingRefresher.requestRefresh();
        } catch (Exception ex) {
            log.error(ex);
        }
    }

    // TODO move from RenderManager
    @Override
    public void siteAdded(Site site) {
        // nothing
    }

    // TODO move from RenderManager
    @Override
    public void siteRemoved(Site site) {
        // nothing
    }
    
    // TODO move from RenderManager
    @Override
    public void currentSiteChanged(Site site) {
        RenderingRefresher.requestRefresh();
    }

    // not used, only evidence of unwanted functionality
    // TODO remove
//    private void handleSelectionHighlighting(int x, int y) {
//        if (Boolean.TRUE.equals(configuration.getParameter(RendererSettings.DISPLAY_SCENE_CENTER_COORDS.name()))) {
//            this.windowTextController.updateTextObject("center", this.getCenterInfo());
//        }
//    }

//    private String getCenterInfo() {
//        Atom atm = pickManager.getCurrentlySelectedAtom();
//        if (atm == null) {
//            return "";
//        }
//
//        Vector3f center;
//        String itemInfo;
//        switch (pickManager.getPickMode()) {
//            default:
//            case ATOM:
//                itemInfo = atm.toString();
//                center = atm.getPosition();
//                break;
//            case RESIDUE:
//                itemInfo = atm.getResidue().toString();
//                center = StructureHelper.getCenter(atm.getResidue());
//                break;
//            case CHAIN:
//                itemInfo = atm.getChain().toString();
//                center = StructureHelper.getCenter(atm.getChain());
//                break;
//            case SECONDARY_STRUCTURE:
//                itemInfo = atm.getResidue().toString();
//                center = StructureHelper.getCenter(atm.getResidue());
//                break;
//        }
//
//        return String.format("center: %s [%3.3f,%3.3f,%3.3f]", itemInfo, center.x, center.y, center.z);
//    }

    /**
     * Requests render manager to take screenshot.
     *
     * @param file
     * @param width
     * @param height
     * @param transparent
     * @param background
     */
    public void requestScreenshot(File file, int width, int height, boolean transparent, Color background) {
        screenshotManager.requestScreenshot(file, width, height, transparent, background);
    }

    /**
     * Helper method. Adds renderable channel state listener to a renderable structure
     *
     * @param tunnel
     * @param listener
     */
    public void addTunnelStateListener(Tunnel tunnel, RenderableChannelStateListener listener) {
        if (getRenderableTunnel(tunnel) == null) {
            addRenderableTunnel(tunnel.getStructure(), tunnel);
        }
        getRenderableTunnel(tunnel).addStateListener(listener);
    }

    /* 
     * START ClipPlaneListener API
     */
    @Override
    public void clipPlaneAdded(ClipPlane cp) {
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void clipPlaneRemoved(ClipPlane cp) {
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void clipPlaneUpdated(ClipPlane cp) {
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void clipSliceAdded(ClipPlane cp1, ClipPlane cp2) {
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void clipSliceRemoved(ClipPlane cp1, ClipPlane cp2) {
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void clipSliceUpdated(ClipPlane cp1, ClipPlane cp2) {
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void clipPlaneSelectionChanged(ClipPlane cp, boolean selected) {
        // do nothing
    }
    /* 
     * END ClipPlaneListener API
     */
    @Override
    public void settingsChanged(SettingsEvent e) {
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        if (settingsController.isOrthographicProjectionEnabled() != camera.isOrtho()) {
            camera.setOrtho(settingsController.isOrthographicProjectionEnabled());
        }

        if (settingsController.isChannelSelectionHighlightEnabled()) {
            for (Tunnel channel : renderableTunnels.keySet()) {
                if (tunnelController.isActive(channel)) {
                    getRenderableTunnel(channel).addRenderingStrategy(TunnelRenderingType.TUNNEL_DOTS, getTunnelRenderingStrategy(TunnelRenderingType.TUNNEL_DOTS));
                }
            }
        } else {
            for (RenderableTunnel channel : renderableTunnels.values()) {
                channel.removeRenderingStrategy(TunnelRenderingType.TUNNEL_DOTS);
            }
        }
        
        RenderingRefresher.requestRefresh();
    }

    /*
     * **************************
     * Event Listeners Management
     * **************************
     */
    
    /**
     * Adds a structure rendering event listener to collection of listeners.
     *
     * @param listener given structure rendering event listener to be added
     */
    public void addStructureRenderingListener(StructureRenderingListener listener) {
        structureRenderingListeners.add(listener);
    }
    
    public void removeStructureRenderingListener(StructureRenderingListener listener) {
        structureRenderingListeners.remove(listener);
    }

    /**
     * Lets all the registered rendering listeners know, that some structure is being rendered.
     */
    private void fireStructureRenderingStarted() {
        renderingStarted = true;
        if (!structureRenderingListeners.isEmpty()) {
            for (StructureRenderingListener l : structureRenderingListeners) {
                l.structureRenderingStarted();
            }
        }
    }

    /**
     * Lets all the registered rendering listeners know, that no structure is being rendered.
     */
    private void fireStructureRenderingFinished() {
        renderingStarted = false;
        if (!structureRenderingListeners.isEmpty()) {
            for (StructureRenderingListener l : structureRenderingListeners) {
                l.structureRenderingFinished();
            }
        }
    }

    /**
     * Lets all the registered structure rendering event listeners know, that a rendering type has been activated.
     *
     * @param structure related structure, if only one
     * @param renderingType currently activated rendering type
     */
    private void fireStructureRenderingTypeActivated(final Structure structure, final RenderingType renderingType) {
        if (!structureRenderingListeners.isEmpty()) {
            EventQueue.invokeLater(new Runnable() {
                @Override
                public void run() {
                    StructureRenderingEvent event = new StructureRenderingEvent(this, structure, renderingType);
                    for (StructureRenderingListener l : structureRenderingListeners) {
                        l.structureRenderingTypeActivated(event);
                    }
                }
            });
//            for (int i = 0; i < structureRenderingEventListeners.size(); i++) {
//                structureRenderingEventListeners.get(i).structureRenderingTypeActivated(event);
//            }
        }
    }

    /**
     * Lets all the registered structure rendering event listeners know, that a rendering type has been deactivated.
     *
     * @param structure related structure, if only one
     * @param renderingType currently deactivated rendering type
     */
    private void fireStructureRenderingTypeDeactivated(Structure structure, RenderingType renderingType) {
        if (!structureRenderingListeners.isEmpty()) {
            StructureRenderingEvent event = new StructureRenderingEvent(this, structure, renderingType);
            for (StructureRenderingListener l : structureRenderingListeners) {
                l.structureRenderingTypeDeactivated(event);
            }
//            for (int i = 0; i < structureRenderingEventListeners.size(); i++) {
//                structureRenderingEventListeners.get(i).structureRenderingTypeDeactivated(event);
//            }
        }
    }

    /**
     * Lets all the registered structure rendering event listeners know, that all rendering types have changed.
     */
    private void fireStructureRenderingTypesChanged() {
        if (!structureRenderingListeners.isEmpty()) {
            for (StructureRenderingListener l : structureRenderingListeners) {
                l.structureRenderingTypesChanged();
            }
//            for (int i = 0; i < structureRenderingEventListeners.size(); i++) {
//                structureRenderingEventListeners.get(i).structureRenderingTypesChanged();
//            }
        }
    }

    /**
     * Lets all the registered structure rendering event listeners know, that a structure has been locked/unlocked.
     *
     * @param structure
     */
    private void fireStructureStateChanged(Structure structure) {
        if (!structureRenderingListeners.isEmpty()) {
            StructureRenderingEvent event = new StructureRenderingEvent(this, structure, null);
            for (StructureRenderingListener l : structureRenderingListeners) {
                l.structureStateChanged(event);
            }
//            for (int i = 0; i < structureRenderingEventListeners.size(); i++) {
//                structureRenderingEventListeners.get(i).structureStateChanged(event);
//            }
        }
    }

    /**
     * Lets all the registered structure rendering event listeners know, that a structure has been hiddens/shown.
     *
     * @param structure
     */
    protected synchronized void fireStructureVisibilityChanged(Structure structure) {
        if (!structureRenderingListeners.isEmpty()) {
            StructureRenderingEvent event = new StructureRenderingEvent(this, structure, null);
            for (StructureRenderingListener l : structureRenderingListeners) {
                l.structureVisibilityChanged(event);
            }
//            for (int i = 0; i < structureRenderingEventListeners.size(); i++) {
//                structureRenderingEventListeners.get(i).structureVisibilityChanged(event);
//            }
        }
    }

    /**
     * Adds a selection rendering event listener to collection of listeners.
     *
     * @param listener given selection rendering event listener to be added
     */
    public void addSelectionRenderingListener(SelectionRenderingListener listener) {
        selectionRenderingListeners.add(listener);
    }

    public void removeSelectionRenderingListener(SelectionRenderingListener listener) {
        selectionRenderingListeners.remove(listener);
    }
    
    /**
     * Lets all the registered selection rendering event listeners know, that a selection has been locked/unlocked.
     *
     * @param selection
     */
    private void fireSelectionStateChanged(GlobalSelection selection) {
        if (!selectionRenderingListeners.isEmpty()) {
            SelectionRenderingEvent event = new SelectionRenderingEvent(this, selection, null);
            for (SelectionRenderingListener l : selectionRenderingListeners) {
                l.stateChanged(event);
            }
//            for (int i = 0; i < selectionRenderingEventListeners.size(); i++) {
//                selectionRenderingEventListeners.get(i).stateChanged(event);
//            }
        }
    }

    /**
     * Lets all the registered selection rendering event listeners know, that a selection has been hidden/shown.
     *
     * @param selection
     */
    protected synchronized void fireSelectionVisibilityChanged(GlobalSelection selection) {
        if (!selectionRenderingListeners.isEmpty()) {
            SelectionRenderingEvent event = new SelectionRenderingEvent(this, selection, null);
            for (SelectionRenderingListener l : selectionRenderingListeners) {
                l.visibilityChanged(event);
            }
//            for (int i = 0; i < selectionRenderingEventListeners.size(); i++) {
//                selectionRenderingEventListeners.get(i).visibilityChanged(event);
//            }
        }
    }

    /**
     * Adds given tunnel rendering event listener to the render manager.
     *
     * @param listener tunnel rendering event listener to be added
     */
    public void addTunnelRenderingListener(TunnelRenderingListener listener) {
        tunnelRenderingListeners.add(listener);
    }

    /**
     * Removes given tunnel rendering event listener from the render manager.
     *
     * @param listener tunnel rendering event listener to be removed
     */
    public void removeTunnelRenderingListener(TunnelRenderingListener listener) {
        tunnelRenderingListeners.remove(listener);
    }

    /**
     * Lets all the registered channel rendering event listeners know, that a channel rendering type has been activated.
     *
     * @param relation
     * @param renderingType currently activated rendering type
     */
    private void fireTunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType renderingType) {
        for (TunnelRenderingListener trl : tunnelRenderingListeners) {
            trl.tunnelRenderingTypeActivated(tunnels, renderingType);
        }
    }

    private void fireTunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType renderingType) {
        for (TunnelRenderingListener trl : tunnelRenderingListeners) {
            trl.tunnelRenderingTypeSet(tunnels, renderingType);
        }
    }

    /**
     * Lets all the registered channel rendering event listeners know, that a channel rendering type has been deactivated
     *
     * @param relation null, related structure, channel set or channel expected
     * @param renderingType currently deactivated rendering type
     */
    private void fireTunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType renderingType) {
        for (TunnelRenderingListener trl : tunnelRenderingListeners) {
            trl.tunnelRenderingTypeDeactivated(tunnels, renderingType);
        }
    }

    /**
     * Lets all the registered channel rendering event listeners know, that all rendering types have changed.
     */
    private void fireChannelRenderingTypesChangedEvent() {
        if (!tunnelRenderingListeners.isEmpty()) {
            for (TunnelRenderingListener l : tunnelRenderingListeners) {
                l.tunnelRenderingTypesChanged();
            }
//            for (int i = 0; i < tunnelRenderingListeners.size(); i++) {
//                tunnelRenderingListeners.get(i).tunnelRenderingTypesChanged();
//            }
        }
    }

    /**
     * Lets all the registered channel rendering listeners know, that some channel is being rendered.
     */
    private void fireChannelRenderingStarted() {
        if (!tunnelRenderingListeners.isEmpty()) {
            for (TunnelRenderingListener l : tunnelRenderingListeners) {
                l.tunnelRenderingStarted();
            }
//            for (int i = 0; i < tunnelRenderingListeners.size(); i++) {
//                tunnelRenderingListeners.get(i).tunnelRenderingStarted();
//            }
        }
    }

    /**
     * Lets all the registered channel rendering listeners know, that no channel is being rendered.
     */
    private void fireChannelRenderingFinished() {
        if (!tunnelRenderingListeners.isEmpty()) {
            for (TunnelRenderingListener l : tunnelRenderingListeners) {
                l.tunnelRenderingFinished();
            }
//            for (int i = 0; i < tunnelRenderingListeners.size(); i++) {
//                tunnelRenderingListeners.get(i).tunnelRenderingFinished();
//            }
        }
    }

    @Override
    public Object save(SaveContext context) throws Exception {
        StorableRenderings renderings = new StorableRenderings();

        // save structure rendering information as storable transformation
        renderings.structureRenderings = new HashMap<>();
        renderings.selectionRenderings = new HashMap<>();
        for (RenderableStructure rs : renderableStructures.values()) {
            StorableStructureRendering structureRendering = new StorableStructureRendering();
            structureRendering.translation = rs.getTranslation();
            structureRendering.centeringTranslation = rs.getCenteringTranslation();
            structureRendering.rotation = rs.getRotation();
            structureRendering.visible = rs.isVisible();
            structureRendering.surfaceOpacity = rs.getSurfaceOpacity();
            structureRendering.structureRenderingTypes = new HashSet<>(rs.getRenderingTypes());
            // get storable structure from the save context previously saved by LoaderController
            StorableStructure structure = context.getStorable(rs.getStructure(), StorableStructure.class);
            renderings.structureRenderings.put(structure, structureRendering);

            // Save selelection rendering information
            for (Map.Entry<Integer, RenderableStructureSelection> rss
                    : rs.getRenderableStructureSelections().entrySet()) {
                RenderableStructureSelection renderableSelection = rss.getValue();
                GlobalSelection selection = renderableSelection.getStructureSelection().getGlobalSelection();
                // get storable global selection from the save context previously saved by SelectionController
                StorableGlobalSelection globalSelection = context.getStorable(selection, StorableGlobalSelection.class);
                StorableSelectionRendering selectionRendering = renderings.selectionRenderings.get(globalSelection);
                if (selectionRendering == null) {
                    selectionRendering = new StorableSelectionRendering();
                    selectionRendering.renderingTypes = new HashSet<>(renderableSelection.getRenderingTypes());
                    selectionRendering.surfaceOpacity = renderableSelection.getSurfaceOpacity();
                    selectionRendering.visible = renderableSelection.isVisible();
                    renderings.selectionRenderings.put(globalSelection, selectionRendering);
                }
            }
        }

        // save tunnel rendering information as storable tunnel
        renderings.tunnelRenderings = new HashMap<>();
        for (RenderableTunnel rt : renderableTunnels.values()) {
            StorableTunnelRendering tunnelRendering = new StorableTunnelRendering();
            tunnelRendering.channelRenderingTypes = new HashSet<>(rt.getRenderingTypes());
            tunnelRendering.visible = rt.isVisible();
            tunnelRendering.surfaceOpacity = rt.getSurfaceOpacity();
            // get storable tunnel from the save context previously saved by TunnelController
            StorableTunnel tunnel = context.getStorable(rt.getTunnel(), StorableTunnel.class);
            renderings.tunnelRenderings.put(tunnel, tunnelRendering);
        }

        return renderings;
    }

    @Override
    public void load(Object data, final LoadContext context) throws Exception {
        resetScene();
        final StorableRenderings renderings = (StorableRenderings) data;

        EventQueueUtils.invokeAndWait(() -> {
            // load structure rendering settings
            for (Map.Entry<StorableStructure, StorableStructureRendering> rendering : renderings.structureRenderings.entrySet()) {
                // get structure from the load context previously loaded by LoaderController
                Structure structure = context.getObject(rendering.getKey(), Structure.class);
                if (structure == null) {
                    // structure was not loaded, skipped or error
                    continue;
                }
                
                StorableStructureRendering ssr = rendering.getValue();
                
                // set structure transformation
                RenderableStructure renderable = getRenderableStructure(structure);
                renderable.setTranslation(ssr.translation);
                renderable.setCenteringTranslation(ssr.centeringTranslation);
                renderable.setRotation(ssr.rotation);
                renderable.setSurfaceOpacity(ssr.surfaceOpacity);
                
                // deactivate all active rendering types, some are automatically activated
                deactivateAllStructureRenderingTypes(structure);
                for (RenderingType type : ssr.structureRenderingTypes) {
                    activateStructureRenderingType(structure, type);
                }
                
                setRenderableStructureVisible(structure, ssr.visible);
            }
            
            // load selection rendering settings
            for (Map.Entry<StorableGlobalSelection, StorableSelectionRendering> selectionRendering
                    : renderings.selectionRenderings.entrySet()) {
                GlobalSelection selection = context.getObject(selectionRendering.getKey(), GlobalSelection.class);
                // activate saved selection redering types for all selections
                for (Structure structure : selection.getStructureSelections().keySet()) {
                    RenderableStructure rs = getRenderableStructure(structure);
                    RenderableStructureSelection rss = rs.getRenderableStructureSelections().get(selection.getId());
                    if (rss != null) {
                        StorableSelectionRendering rendering = selectionRendering.getValue();
                        rss.setSurfaceOpacity(rendering.surfaceOpacity);
                        rss.removeAllRenderingStrategies();
                        // activate saved selection rendering types
                        for (RenderingType type : rendering.renderingTypes) {
                            rss.addRenderingStrategy(type, getSelectionRenderingStrategy(type));
                        }
                        setRenderableSelectionVisible(selection, rendering.visible);
                    }
                }
            }
            
            // load tunnel rendering settings
            for (Map.Entry<StorableTunnel, StorableTunnelRendering> rendering : renderings.tunnelRenderings.entrySet()) {
                // get tunnel from the load context previously loaded by TunnelController
                Tunnel tunnel = context.getObject(rendering.getKey(), Tunnel.class);
                if (tunnel == null) {
                    // tunnel may not have been loaded due to missing structure
                    continue;
                }
                
                RenderableTunnel renderable = getRenderableTunnel(tunnel);
                
                // deactivate all active rendering types, some are automatically activated
                deactivateAllTunnelRenderingTypes(tunnel);
                // activate saved tunnel redering types
                StorableTunnelRendering str = rendering.getValue();
                
                renderable.setSurfaceOpacity(str.surfaceOpacity);
                for (RenderingType type : str.channelRenderingTypes) {
                    activateTunnelRenderingType(tunnel, type);
                }
                
                setRenderableTunnelVisible(tunnel, str.visible);
            }
        });
    }

    @Override
    public void onWorkspaceSaveStarted() {
    }

    @Override
    public void onWorkspaceSaveFinished() {
    }

    @Override
    public void onWorkspaceLoadStarted() {
        // invoked on CA-Workspace thread
        loading = true;
    }

    @Override
    public void onWorkspaceLoadFinished() {
        // invoked on CA-Workspace thread
        loading = false;
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void activeTunnelSetsChanged() {
        // no reaction
    }

    @Override
    public void configurationChanged(String parameterIdentifier) {
        if ("BACKGROUND_COLOR".equals(parameterIdentifier)) {
            RenderingRefresher.requestRefresh();
        }
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        // no reaction
    }

    @Override
    public void colorableAdded(Colorable colorable) {
        // nothing
    }

    @Override
    public void colorableRemoved(Colorable colorable) {
        // nothing
    }
    
    @Override
    public void activeColorableChanged(Colorable colorable) {
        // nothing
    }
    
    @Override
    public void coloringChanged(ColoringGlobalType globalType) {
        for (Structure structure : structureController.getStructures()) {
            if (renderableStructures.containsKey(structure)) {
                renderableStructures.get(structure).setAllColorsDirty(globalType);
            }
        }
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void coloringGroupRegistered() {
        // no reaction
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        // recompute bounding box, but keep old world position
        recomputeBoundingBox(structure);
        RenderingRefresher.requestRefresh(); // TODO extract to renderable structure manager
    }
    
    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        // recompute bounding box, but keep old world position
        recomputeBoundingBox(structure);
        RenderingRefresher.requestRefresh(); // TODO extract to renderable structure manager
    }
    
    private void recomputeBoundingBox(Structure structure) {
        RenderableStructure rs = renderableStructures.get(structure);
        
        // get old centering translation (CT) and update bounding box (recomputes CT)
        Vector3f diffCenteringTranslation = new Vector3f(rs.getCenteringTranslation());
        rs.updateBoundingBox();
        
        // compute diff between old and new CT
        diffCenteringTranslation.sub(rs.getCenteringTranslation());
        
        // transform diff CT to (user) translation space
        Matrix4f rotation = new Matrix4f(rs.getRotation());
        rotation.transpose();
        rotation.transform(diffCenteringTranslation);
        
        // combine diff CT with previous (user) translation
        Vector3f translation = new Vector3f(rs.getTranslation());
        translation.add(diffCenteringTranslation);
        rs.setTranslation(translation);
    }
    
    public Point projectPointToScreen(Structure structure, Vector3f p) {
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);
        GLJPanel glJPanel = displayManager.getGLPanel(DisplayType.DEFAULT);
        RenderableStructure rs = getRenderableStructure(structure);

        return camera.projectPointToScreen(p, glJPanel.getWidth(), glJPanel.getHeight(), rs);
    }

    public boolean isAoInDynamicsEnabled() {
        return aoInDynamicsEnabled;
    }

    public void setAoInDynamicsEnabled(boolean aoInDynamicsEnabled) {
        this.aoInDynamicsEnabled = aoInDynamicsEnabled;
        RenderingRefresher.requestRefresh();
    }

}
