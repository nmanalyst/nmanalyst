package cz.caver.renderer.renderable;

import com.caversoft.clipplane.ClipPlane;
import com.caversoft.clipplane.ClipPlaneManager;
import com.caversoft.clipplane.NearPlane;
import com.caversoft.color.Color;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.gui.util.EventQueueUtils;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.strategy.SecondaryStructureColoringStrategy;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.model.Tunnel;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL4;
import cz.caver.controller.gizmo.Gizmo;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.controller.selection.color.SelectionColorController;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.StructureRenderingType;
import cz.caver.renderer.buffer.GeomBuffer;
import cz.caver.renderer.buffer.TexturedGeomBuffer;
import cz.caver.renderer.display.Camera;
import cz.caver.renderer.display.DisplayManager;
import cz.caver.renderer.display.DisplayType;
import cz.caver.renderer.display.background.BackgroundColorController;
import cz.caver.renderer.effect.Effect;
import cz.caver.renderer.effect.Technique;
import cz.caver.renderer.glsl.GLSLUniformManager;
import cz.caver.renderer.glsl.GLSLUsableProgram;
import cz.caver.renderer.gui.Functions;
import cz.caver.renderer.objects.GLObject;
import cz.caver.renderer.settings.RenderingOptionsPanelController;
import cz.caver.renderer.state.RenderState;
import cz.caver.renderer.strategy.selection.SelectionRenderingStrategy;
import cz.caver.renderer.strategy.structure.StructureRenderingStrategy;
import cz.caver.renderer.util.ClipPlaneImageManager;
import cz.caver.renderer.util.Polygon;
import cz.caver.renderer.util.PolygonTree;
import cz.caver.renderer.util.PolygonUtils;
import cz.caver.renderer.util.RenderingUtils;
import cz.caver.renderer.util.RenderingUtils.Rendering;
import cz.caver.renderer.util.StructureColorCache;
import cz.visitlab.core.math.geometry.Plane3f;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.vecmath.Matrix4f;
import javax.vecmath.Point2f;
import javax.vecmath.Point3f;
import javax.vecmath.Point4f;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.openide.util.Lookup;

/**
 * Represents a structure, whose structure selections can be rendered with their
 * currently active rendering strategies.
 */
public final class RenderableStructure extends Transformable implements TransparentRenderable {
    
    private static final Log log = new Log(RenderableStructure.class);
    
    private static final DisplayManager displayManager = Lookup.getDefault().lookup(DisplayManager.class);
    private static final StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private static final ClipPlaneManager clipPlaneManager = Lookup.getDefault().lookup(ClipPlaneManager.class);
    private static final RenderStateManager renderStateManager = Lookup.getDefault().lookup(RenderStateManager.class);
    private static final ClipPlaneImageManager clipPlaneTextureManager = Lookup.getDefault().lookup(ClipPlaneImageManager.class);
    
    /**
     * Related structure.
     */
    private Structure structure;
    /**
     * Visibility flag (true, if renderable structure is visible).
     */
    private boolean visible;
    /**
     * Map of currently used rendering types and their strategies.
     */
    private Map<RenderingType, StructureRenderingStrategy> renderingStrategies;
    /**
     * Map of all used rendering strategies. The second parameter is used to determine whether a rendering strategy will need
     * recoloring in the future. Note that the first use of a strategy sets the dirty to false, since we can assume that the
     * strategy will handle this itself.
     */
    private Map<StructureRenderingStrategy, Map<ColoringGlobalType, Boolean>> renderingStrategyColoring;
    /**
     * Map of related renderable channels by their id.
     */
    private Map<Tunnel, RenderableTunnel> renderableTunnels;
    /**
     * Map of related renderable structure selections by related selections.
     */
    private Map<Integer, RenderableStructureSelection> renderableStructureSelections;
    /**
     * Gizmo related attributes.
     */
    private Gizmo gizmo;
    private boolean gizmoActive;
    private Gizmo activeSiteGizmo;
    private boolean activeSiteGizmoActive;
    private boolean showASWithCentreConnection;
    /**
     * Structure surface opacity.
     */
    private float surfaceOpacity = 1f;
    /**
     * Clip plane attributes.
     * TODO extract clip plane rendering
     */
    private static final float DP_MIN_CLIP_PLANE_OPACITY = 0.6f;
    private static final float DP_MAX_CLIP_PLANE_OPACITY = 0.85f;
    
    private static final int CLIP_PLANE_BUFFER_CAPACITY = 64;
    
    private Effect clipPlaneEffect;
    private TexturedGeomBuffer clipPlaneBuffer;
    private float clipPlaneOpacity;
    
    public RenderableStructure(Structure structure) {
        this.structure = structure;
        visible = true;
        gizmoActive = false;
        activeSiteGizmoActive = false;
        showASWithCentreConnection = true;
        renderingStrategies = new LinkedHashMap<>();
        renderableTunnels = new LinkedHashMap<>();
        renderableStructureSelections = new LinkedHashMap<>();
        renderingStrategyColoring = new HashMap<>();

        calculateBoundingBoxAndCenteringTranslation(structure);
        Vector3f center = getBoundingBox().getCenter();
        gizmo = new Gizmo(center);
        activeSiteGizmo = new Gizmo(center);
    }

    public Gizmo getGizmo() {
        return gizmo;
    }

    public Gizmo getActiveSiteGizmo() {
        return activeSiteGizmo;
    }

    public void setShowASGizmoToStructureCentreConnection(boolean state) {
        this.showASWithCentreConnection = state;
    }

    public boolean getShowASGizmoToStructureCentreConnection() {
        return this.showASWithCentreConnection;
    }

    public boolean isRenderingStrategyActive(RenderingType renderingType) {
        return renderingStrategies.containsKey(renderingType);
    }

    public boolean isColorDirty(ColoringGlobalType globalType, StructureRenderingStrategy strategy) {
        return renderingStrategyColoring.get(strategy).get(globalType);
    }

    public void setAllColorsDirty(ColoringGlobalType globalType) {
        if (globalType == ColoringGlobalType.STRUCTURE) {
            // compute secondary structures if needed
            StructureColorController colorController = Lookup.getDefault().lookup(StructureColorController.class);
            for (ColorProfile profile : colorController.getActiveColorProfiles()) {
                if (profile.getColoringStrategy() instanceof SecondaryStructureColoringStrategy) {
                    boolean ssComputed = true;
                    for (Chain chain : structure.getChains()) {
                        if (!chain.hasNoAminoAcidResidue() && chain.getSecondaryStructure(structure.getNearestSnaphotId()) == null) {
                            ssComputed = false;
                            break;
                        }
                    }
                    // TODO do not wait as the EDT is blocked
                    if (!ssComputed && !structure.isSecondaryStructureFailed()) {
                        try {
                            Future<Void> future = Functions.computeSecondaryStructure(structure, structure.getNearestSnaphotId());
                            // wait for the computation to be finished
                            future.get();
                        } catch (InterruptedException | ExecutionException ex) {
                            // nothing
                        }
                    }
                    break;
                }
            }
            // set color dirty for all structure strategies
            for (StructureRenderingStrategy strategy : renderingStrategyColoring.keySet()) {
                setColorDirty(globalType, strategy, true);
            }
        }
        if (globalType == ColoringGlobalType.STRUCTURE || globalType == ColoringGlobalType.TUNNEL) {
            // requests renderable tunnel recoloring            
            for (RenderableTunnel tunnel : renderableTunnels.values()) {
                tunnel.setAllColorsDirty(globalType);
            }
        }
        if (globalType == ColoringGlobalType.SELECTION) {
            // request renderable selection recoloring
            for (RenderableStructureSelection selection : getRenderableStructureSelections().values()) {
                // compute secondary structures if needed
                SelectionColorController colorController = Lookup.getDefault().lookup(SelectionColorController.class);
                //if (colorController.getColorProfile(selection.getStructureSelection().getGlobalSelection()).getActiveStrategy() instanceof SecondaryStructureColoringStrategy) {
                for (Chain chain : structure.getChains()) {
                    if (chain.getSecondaryStructure(structure.getNearestSnaphotId()) == null) {
                        // !!! CANNOT COMPUTE SS HERE - very slow when loading a structure with a lot of chains!!!
                        //chain.computeSecondaryStructures(structure.getNearestSnaphotId());
                    }
                }
                //}
                selection.setAllColorsDirty(globalType);
            }
        }
    }

    public void setColorDirty(ColoringGlobalType globalType, StructureRenderingStrategy strategy, boolean value) {
        if (!renderingStrategyColoring.containsKey(strategy)) {
            renderingStrategyColoring.put(strategy, new EnumMap<>(ColoringGlobalType.class));
        }
        renderingStrategyColoring.get(strategy).put(globalType, value);
    }

    /**
     * Returns related structure.
     *
     * @return related structure
     */
    public Structure getStructure() {
        return structure;
    }

    public void updateBoundingBox() {
        calculateBoundingBoxAndCenteringTranslation(structure);
        gizmo.setCenter(getBoundingBox().getCenter());
        activeSiteGizmo.setCenter(getBoundingBox().getCenter());
    }

    /**
     * Gets visibility flag for the related structure.
     *
     * @return true if the structure is visible, false otherwise
     */
    @Override
    public boolean isVisible() {
        return visible;
    }

    @Override
    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    public boolean isGizmoActive() {
        return gizmoActive;
    }

    public boolean isActiveSiteGizmoActive() {
        return activeSiteGizmoActive;
    }

    public void setActiveSiteGizmoActive(boolean activeSiteGizmoActive) {
        this.activeSiteGizmoActive = activeSiteGizmoActive;
    }

    public void setActiveSiteGizmoCenter(Vector3f position) {
        if (this.activeSiteGizmo != null) {
            this.activeSiteGizmo.setCenter(position);
        }
    }

    public void setGizmoActive(boolean gizmoActive) {
        this.gizmoActive = gizmoActive;
    }

    public float getSurfaceOpacity() {
        return surfaceOpacity;
    }

    public void setSurfaceOpacity(float opacity) {
        this.surfaceOpacity = opacity;
    }

    /**
     * Returns the set of currently active rendering types. structure.
     *
     * @return set of current rendering types.
     */
    public Set<RenderingType> getRenderingTypes() {
        return Collections.unmodifiableSet(renderingStrategies.keySet());
    }

    /**
     * Adds a rendering strategy corresponding to given rendering type.
     *
     * @param renderingType
     * @param renderingStrategy
     */
    public void addRenderingStrategy(RenderingType renderingType, StructureRenderingStrategy renderingStrategy) {
        if (!renderingStrategies.containsKey(renderingType) && renderingStrategy != null) {
            renderingStrategies.put(renderingType, renderingStrategy);
            if (renderingType == StructureRenderingType.STRUCTURE_GIZMO) {
                //gizmoActive = true;
            }
        }
        if (!renderingStrategyColoring.containsKey(renderingStrategy)) {
            for (ColoringGlobalType globalType : ColoringGlobalType.values()) {
                setColorDirty(globalType, renderingStrategy, false);
            }
        }
    }

    /**
     * Removes a rendering strategy.
     *
     * @param renderingType
     */
    public void removeRenderingStrategy(RenderingType renderingType) {
        if (renderingStrategies.containsKey(renderingType)) {
            renderingStrategies.remove(renderingType);
            if (renderingType == StructureRenderingType.STRUCTURE_GIZMO) {
                gizmoActive = false;
            }
        }
    }

    public void addRenderableStructureSelection(int selectionId, StructureSelection selection) {
        RenderableStructureSelection rss = new RenderableStructureSelection(selection, this);
        renderableStructureSelections.put(selectionId, rss);
    }

    public void removeRenderableStructureSelection(int selectionId) {
        renderableStructureSelections.remove(selectionId);
    }

    public void setRenderableStructureSelections(Map<Integer, RenderableStructureSelection> renderableStructureSelections) {
        this.renderableStructureSelections = renderableStructureSelections;
    }

    public Map<Integer, RenderableStructureSelection> getRenderableStructureSelections() {
        return renderableStructureSelections;
    }

//    public void setRenderableStructureSelectionVisible(int selectionId, boolean visible) {
//        renderableStructureSelections.get(selectionId).setVisible(visible);
//    }
//    public Set<SelectionRenderingType> getStructureSelectionRenderingTypes(int selectionId) {
//        return renderableStructureSelections.get(selectionId).getRenderingTypes();
//    }
    public void addSelectionRenderingStrategy(int selectionId, RenderingType renderingType, SelectionRenderingStrategy renderingStrategy) {
        renderableStructureSelections.get(selectionId).addRenderingStrategy(renderingType, renderingStrategy);
    }

    public void removeSelectionRenderingStrategy(int selectionId, RenderingType renderingType) {
        if (renderableStructureSelections.get(selectionId) != null) {
            renderableStructureSelections.get(selectionId).removeRenderingStrategy(renderingType);
        }
    }

    public RenderableTunnel addRenderableTunnel(Tunnel tunnel) {
        RenderableTunnel rt = new RenderableTunnel(tunnel, this);
        renderableTunnels.put(tunnel, rt);
        return rt;
    }

    public void removeRenderableTunnel(Tunnel tunnel) {
        renderableTunnels.remove(tunnel);
    }

//    public Set<SelectionRenderingType> getStructureSelectionRenderingTypes(int selectionId) {
//        return renderableStructureSelections.get(selectionId).getRenderingTypes();
//    }
//    public void addChannelRenderingStrategy(int channelId, ChannelRenderingType renderingType, ChannelRenderingStrategy renderingStrategy) {
//        renderableChannels.get(channelId).addRenderingStrategy(renderingType, renderingStrategy);
//    }
//
//    public void removeChannelRenderingStrategy(int channelId, ChannelRenderingType renderingType) {
//        renderableChannels.get(channelId).removeRenderingStrategy(renderingType);
//    }
    
    /**
     * Renders the structure with all currently active rendering strategies. The
     * method does not support transparency.
     *
     * @param gl
     */
    @Override
    public void render(GL2GL3 gl) {
        if (!structureController.tryLockStructureRead(structure)) {
            // do not render structure that is being modified
            return;
        }
        try {
            renderStateManager.beginRender(gl);
            renderImpl(gl);
        } finally {
            renderStateManager.endRender(gl);
            structureController.unlockStructureRead(structure);
        }
    }
    
    /**
     * @see #render
     */
    private void renderImpl(GL2GL3 gl) {
        if (!visible) {
            return;
        }
        
        // FIXME making a private copy and modifying atomatically on EDT would
        // solve this, release3
        // AJ: check StructureColorCache consistency, since GLJPanel.display
        // can be called by Swing before StructureColorCache gets notified
        if (!StructureColorCache.getDefault().checkAtomColors(structure)) {
            return;
        }
        
        prepareClipPlanes();
        List<ClipPlane> clipPlanes = clipPlaneManager.getEnabledClipPlanes(structure);

        Camera camera = Lookup.getDefault().lookup(DisplayManager.class).getCamera(DisplayType.DEFAULT);
        Matrix4f view = new Matrix4f(camera.getMatrix());
        view.invert(); // transpose inverse of view (camera) matrix
        
        RenderState rs = renderStateManager.getRenderState();
        
        // enable clipping in OpenGL
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), true);
        }
        
        GLSLUniformManager.getInstance().setClipPlanes(view, clipPlanes);

        // render non-transparent rendering strategies
        for (Rendering<StructureRenderingStrategy> r : getRenderings()) {
            if (!r.getStrategy().isTransparent()) {
                renderStrategy(gl, r.getRendering(), r.getStrategy());
            }
        }

        // clip tunnels
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), cp.isClipTunnels());
        }
        for (RenderableTunnel rt : renderableTunnels.values()) {
            rt.render(gl);
        }

        // clip selections
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), cp.isClipSelections());
        }
        for (RenderableStructureSelection rss : renderableStructureSelections.values()) {
            rss.render(gl);
        }

        // render transparent rendering strategies
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), true);
        }
        for (Rendering<StructureRenderingStrategy> r : getRenderings()) {
            if (r.getStrategy().isTransparent()) {
                renderStrategy(gl, r.getRendering(), r.getStrategy());
            }
        }

        // disable clipping
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), false);
        }

        // render all visible & enabled structure clip planes & slices
        // use basic pipeline
        renderClipPlanes(gl);
    }

    /**
     * Renders the structure with all currently active rendering strategies. The
     * method supports transparency and it is used to render opaque background.
     *
     * @param gl
     */
    @Override
    public void renderOpaque(GL2GL3 gl) {
        if (!structureController.tryLockStructureRead(structure)) {
            // do not render structure that is being modified
            return;
        }
        try {
            renderStateManager.beginRender(gl);
            renderOpaqueImpl(gl);
        } finally {
            renderStateManager.endRender(gl);
            structureController.unlockStructureRead(structure);
        }
    }
    
    /**
     * @see #renderOpaque
     */
    private void renderOpaqueImpl(GL2GL3 gl) {
        if (!visible) {
            return;
        }

        // FIXME making a private copy and modifying atomatically on EDT would
        // solve this, release3
        // AJ: check StructureColorCache consistency, since GLJPanel.display
        // can be called by Swing before StructureColorCache gets notified
        if (!StructureColorCache.getDefault().checkAtomColors(structure)) {
            return;
        }
        
        prepareClipPlanes();
        List<ClipPlane> clipPlanes = clipPlaneManager.getEnabledClipPlanes(structure);

        Camera camera = Lookup.getDefault().lookup(DisplayManager.class).getCamera(DisplayType.DEFAULT);
        Matrix4f view = new Matrix4f(camera.getMatrix());
        view.invert(); // transpose inverse of view (camera) matrix
        
        RenderState rs = renderStateManager.getRenderState();
        
        // enable clipping in OpenGL
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), true);
        }
        
        GLSLUniformManager.getInstance().setClipPlanes(view, clipPlanes);

        /* render non-transparent rendering strategies */
        for (Rendering<StructureRenderingStrategy> r : getRenderings()) {
            if (r.hasTransparentStrategy()) {
                // Render only opaque objects
                if (surfaceOpacity < 1f) {
                    continue;
                }
            }
            renderStrategy(gl, r.getRendering(), r.getStrategy());
        }

        // clip tunnels
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), cp.isClipTunnels());
        }
        for (RenderableTunnel rt : renderableTunnels.values()) {
            rt.renderOpaque(gl);
        }

        // clip selections
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), cp.isClipSelections());
        }
        for (RenderableStructureSelection rss : renderableStructureSelections.values()) {
            rss.renderOpaque(gl);
        }

        /* DEBUG */
//        Vector3f centerTranslation = new Vector3f(getCenteringTranslation());
//        centerTranslation.negate();
//        Matrix4f centerMatrix = new Matrix4f();
//        centerMatrix.setIdentity();
//        centerMatrix.setTranslation(centerTranslation);
//        centerMatrix.transpose();
//        gl.glPushMatrix();
//        gl.glMultMatrixf(MatrixConverter.toFloatArray(centerMatrix), 0);
//        RenderingUtils.debugRenderAxes(gl, 5f);
//        gl.glPopMatrix();
        
//        gl.glPopMatrix();

//        GLSLUniformManager.getInstance().clearModelMatrix();
//        RenderingUtils.debugRenderAxes(gl, 8f);
        
        // clip planes are not rendered, because they are transparent
    }

    /**
     * Renders the structure with all currently active rendering strategies. The
     * method supports transparency and it is used to render first transparent
     * layer.
     *
     * @param gl
     */
    @Override
    public void renderTransparent(GL4 gl, int backDepthTex, boolean fogPass) {
        if (!structureController.tryLockStructureRead(structure)) {
            // do not render structure that is being modified
            return;
        }
        try {
            renderStateManager.beginRender(gl);
            renderTransparentImpl(gl, backDepthTex, fogPass);
        } finally {
            renderStateManager.endRender(gl);
            structureController.unlockStructureRead(structure);
        }
    }
    
    /**
     * @see #renderTransparent(GL4, int, boolean)
     */
    private void renderTransparentImpl(GL4 gl, int backDepthTex, boolean fogPass) {
        if (!visible) {
            return;
        }
        
        // FIXME making a private copy and modifying atomatically on EDT would
        // solve this, release3
        // AJ: check StructureColorCache consistency, since GLJPanel.display
        // can be called by Swing before StructureColorCache gets notified
        if (!StructureColorCache.getDefault().checkAtomColors(structure)) {
            return;
        }

        prepareClipPlanes();
        List<ClipPlane> clipPlanes = clipPlaneManager.getEnabledClipPlanes(structure);

        if (!fogPass) {
            // render only clip planes, since they should recieve no fog
            renderClipPlanesTransparent(gl, backDepthTex);
            return;
        }

        Camera camera = Lookup.getDefault().lookup(DisplayManager.class).getCamera(DisplayType.DEFAULT);
        Matrix4f view = new Matrix4f(camera.getMatrix());
        view.invert(); // transpose inverse of view (camera) matrix
        
        RenderState rs = renderStateManager.getRenderState();
        
        // enable clipping in OpenGL
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), true);
        }
        
        GLSLUniformManager.getInstance().setClipPlanes(view, clipPlanes);

        // render transparent rendering strategies
        for (Rendering<StructureRenderingStrategy> r : getRenderings()) {
            if (r.hasTransparentStrategy()) {
                // render only transparent objects
                if (surfaceOpacity >= 1f) {
                    continue;
                }
                renderStateManager.beginRender(gl);
                try {
                    r.getStrategy().setStructure(this);
                    r.getTransparentStrategy().renderTransparent(gl, backDepthTex);
                } catch (Exception ex) {
                    deactivateRendering(r.getRendering(), ex);
                    throw ex;
                } finally {
                    renderStateManager.endRender(gl);
                }
            }
        }

        // clip tunnels
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), cp.isClipTunnels());
        }
        for (RenderableTunnel rt : renderableTunnels.values()) {
            rt.renderTransparent(gl, backDepthTex);
        }

        // clip selections
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), cp.isClipSelections());
        }
        for (RenderableStructureSelection rss : renderableStructureSelections.values()) {
            rss.renderTransparent(gl, backDepthTex);
        }
    }

    /**
     * Renders the structure with all currently active rendering strategies. The
     * method supports transparency and it is used to render second and
     * subsequent transparent layers.
     *
     * @param gl
     */
    @Override
    public void renderTransparent(GL4 gl, int backDepthTex, int frontDepthTex) {
        if (!structureController.tryLockStructureRead(structure)) {
            // do not render structure that is being modified
            return;
        }
        try {
            renderStateManager.beginRender(gl);
            renderTransparentImpl(gl, backDepthTex, frontDepthTex);
        } finally {
            renderStateManager.endRender(gl);
            structureController.unlockStructureRead(structure);
        }
    }
    
    /**
     * @see #renderTransparent(GL4, int, int) 
     */
    private void renderTransparentImpl(GL4 gl, int backDepthTex, int frontDepthTex) {
        if (!visible) {
            return;
        }

        // FIXME making a private copy and modifying atomatically on EDT would
        // solve this, release3
        // AJ: check StructureColorCache consistency, since GLJPanel.display
        // can be called by Swing before StructureColorCache gets notified
        if (!StructureColorCache.getDefault().checkAtomColors(structure)) {
            return;
        }
        
        prepareClipPlanes();
        List<ClipPlane> clipPlanes = clipPlaneManager.getEnabledClipPlanes(structure);

        Camera camera = Lookup.getDefault().lookup(DisplayManager.class).getCamera(DisplayType.DEFAULT);
        Matrix4f view = new Matrix4f(camera.getMatrix());
        view.invert(); // transpose inverse of view (camera) matrix
        
        RenderState rs = renderStateManager.getRenderState();
        
        // enable clipping in OpenGL
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), true);
        }
        
        GLSLUniformManager.getInstance().setClipPlanes(view, clipPlanes);

        // render transparent rendering strategies
        for (Rendering<StructureRenderingStrategy> r : getRenderings()) {
            if (r.hasTransparentStrategy()) {
                // render only transparent objects
                if (surfaceOpacity >= 1f) {
                    continue;
                }
                renderStateManager.beginRender(gl);
                try {
                    r.getStrategy().setStructure(this);
                    r.getTransparentStrategy().renderTransparent(gl, backDepthTex, frontDepthTex);
                } catch (Exception ex) {
                    deactivateRendering(r.getRendering(), ex);
                } finally {
                    renderStateManager.endRender(gl);
                }
            }
        }

        // clip tunnels
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), cp.isClipTunnels());
        }
        for (RenderableTunnel rt : renderableTunnels.values()) {
            rt.renderTransparent(gl, backDepthTex, frontDepthTex);
        }

        // clip selections
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), cp.isClipSelections());
        }
        for (RenderableStructureSelection rss : renderableStructureSelections.values()) {
            rss.renderTransparent(gl, backDepthTex, frontDepthTex);
        }

        // disable clipping
        for (ClipPlane cp : clipPlanes) {
            rs.setClipDistanceEnabled(gl, cp.getId(), false);
        }
        
        // render all visible & enabled structure clip planes & slices
        // use depth peeling pipeline
        renderClipPlanesTransparent(gl, backDepthTex, frontDepthTex);
    }
    
    private List<Rendering<StructureRenderingStrategy>> getRenderings() {
        return RenderingUtils.getRenderings(renderingStrategies);
    }
    
    private void renderStrategy(GL2GL3 gl, RenderingType rendering, StructureRenderingStrategy strategy) {
        renderStateManager.beginRender(gl);
        try {
            strategy.setStructure(this);
            strategy.render(gl);
        } catch (Exception ex) {
            deactivateRendering(rendering, ex);
        } finally {
            renderStateManager.endRender(gl);
        }
    }

    private void deactivateRendering(RenderingType rendering, Exception cause) {
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        
        // deactivate rendering to suppress further exceptions
        rm.deactivateStructureRenderingType(structure, rendering);
        log.warn("Rendering " + rendering + " deactivated for structure " + structure.getName());
        
        // rethrow exception later, outside rendering
        EventQueueUtils.throwLater("Rendering " + rendering + " failed", cause);
        log.error("Rendering " + rendering + " failed", cause);
    }
    
    private void prepareClipPlanes() {
        Camera camera = displayManager.getCamera(DisplayType.DEFAULT);

        // update CP structure near plane
        NearPlane nearPlane = clipPlaneManager.getNearPlane(structure);
        Vector4f nearPlaneEq = new Vector4f(0f, 0f, 1f, camera.getNearPlane());
        Matrix4f m = new Matrix4f(camera.getMatrix());
        m.transform(nearPlaneEq);
        nearPlane.setEquation(nearPlaneEq);
        nearPlane.normalize();

        // update transformation of unlocked clip planes
        Matrix4f rotation = new Matrix4f(getRotation());
        Matrix4f translation = new Matrix4f();
        translation.setIdentity();
        translation.setTranslation(getTranslation());
        translation.transpose();
        m.setIdentity();
        m.mul(rotation);
        m.mul(translation);
        m.m30 -= sceneCenter.x;
        m.m31 -= sceneCenter.y;
        m.m32 -= sceneCenter.z;
        for (ClipPlane plane : clipPlaneManager.getStructureClipPlanes(structure)) {
            plane.setCameraRotation(camera.getRotationMatrix());
            plane.setStructureTransformation(m);
        }
    }

    private void renderClipPlanes(GL2GL3 gl) {
        prepareClipPlanesRendering(gl);
        
        // setup OpenGL state
        RenderStateManager rsm = RenderStateManager.getInstance();
        RenderState rs = rsm.beginRender(gl);
        
        rs.getBlend().setEnabled(gl, true);
        rs.getBlend().setFunc(gl, GL.GL_SRC_ALPHA, GL.GL_ONE_MINUS_SRC_ALPHA);
        
        renderClipPlanesImpl(gl, cp -> {
            // basic rendering pipeline
            getClipPlaneTechnique(cp, "Basic").getPass(0).prepareRendering(gl);
            return 0;
        });
        
        // restore OpenGL state
        rsm.endRender(gl);
    }
    
    private void renderClipPlanesTransparent(GL4 gl, int backDepthTex) {
        prepareClipPlanesRendering(gl);
        
        renderClipPlanesImpl(gl, cp -> {
            // first pass of depth peeling pipeline
            getClipPlaneTechnique(cp, "DepthPeeling").getPass(0).prepareRendering(gl);

            // employ back depth texture
            gl.glActiveTexture(GL.GL_TEXTURE0);
            gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, backDepthTex);

            // set depth texture
            GLSLUsableProgram program = GLSLUsableProgram.getCurrent();
            program.setUniform("backDepthTex", 0);

            return 1;
        });
    }
    
    private void renderClipPlanesTransparent(GL4 gl, int backDepthTex, int frontDepthTex) {
        prepareClipPlanesRendering(gl);
        
        renderClipPlanesImpl(gl, cp -> {
            // other passes of depth peeling pipeline
            getClipPlaneTechnique(cp, "DepthPeeling").getPass(1).prepareRendering(gl);

            // employ back and front depth textures
            gl.glActiveTexture(GL.GL_TEXTURE0);
            gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, backDepthTex);
            gl.glActiveTexture(GL.GL_TEXTURE1);
            gl.glBindTexture(GL4.GL_TEXTURE_2D_MULTISAMPLE, frontDepthTex);

            // pass textures and set alpha
            GLSLUsableProgram program = GLSLUsableProgram.getCurrent();
            program.setUniform("backDepthTex", 0);
            program.setUniform("frontDepthTex", 1);

            return 2;
        });
    }
    
    private Technique getClipPlaneTechnique(ClipPlane cp, String prefix) {
        String technique = prefix;
        if (clipPlaneTextureManager.hasClipPlaneTexture(cp)) {
            technique += "Textured";
        } else {
            technique += "Colored";
        }
        return clipPlaneEffect.getTechnique(technique);
    }
    
    private void prepareClipPlanesRendering(GL2GL3 gl) {
        // create effect
        if (clipPlaneEffect == null) {
            try {
                clipPlaneEffect = Effect.newEffectFromGLFX(gl, "/resources/effects/clipPlane.glfx");
            } catch (IOException ex) {
                log.error(ex);
            }
        }
        
        // create buffer
        if (clipPlaneBuffer == null) {
            clipPlaneBuffer = new TexturedGeomBuffer(CLIP_PLANE_BUFFER_CAPACITY, false);
            clipPlaneBuffer.generateGLBuffers(gl);
        }
        
        // compute transparency based on brightness of background
        BackgroundColorController bcc = Lookup.getDefault().lookup(BackgroundColorController.class);
        Color background = bcc.getColor();
        float luminance = (float) Math.sqrt(0.299 * background.getR() * background.getR()
                + 0.587 * background.getG() * background.getG()
                + 0.114 * background.getB() * background.getB());
        
        // let opacity depend on darkness, i.e., opposite of luminance
        clipPlaneOpacity = luminance * DP_MIN_CLIP_PLANE_OPACITY
                + (1f - luminance) * DP_MAX_CLIP_PLANE_OPACITY;
    }
    
    /**
     * Renders all visible & enabled structure clip planes & slices.
     * <p>
     * TODO extract cutting, colored rendering, and textured rendering
     *
     * @param gl
     */
    private void renderClipPlanesImpl(GL2GL3 gl, Function<ClipPlane, Integer> programFn) {
        // get visible clip planes
        List<ClipPlane> clipPlanes = clipPlaneManager.getEnabledClipPlanes(structure).stream()
                .filter(cp -> cp.isVisible())
                .collect(Collectors.toList());

        if (clipPlanes.isEmpty()) {
            // nothing to render
            return;
        }
        
        gl.glEnable(GL.GL_CULL_FACE);
        
        // get camera projection matrix
        DisplayManager dm = Lookup.getDefault().lookup(DisplayManager.class);
        Camera camera = dm.getCamera(DisplayType.DEFAULT);
        Matrix4f projection = new Matrix4f(camera.getProjectionMatrix());
        projection.transpose();
        
        // get structure and view matrices
        Matrix4f modelView = new Matrix4f();
        Matrix4f clipPlaneMatrix = new Matrix4f();
        
        // get near plane, normal is view direction
        Plane3f near = new Plane3f(0f, 0f, -1f, -camera.getNearPlane());
        
        // prepare clip planes for depth sorting
        Map<Polygon, ClipPlane> clipPlanesPolys = new HashMap<>();
        Map<ClipPlane, GLObject> clipPlaneTextures = new HashMap<>();
        for (ClipPlane cp : clipPlanes) {
            // get clip plane texture if present
            GLObject texture = null;
            if (clipPlaneTextureManager.hasClipPlaneTexture(cp)) {
                texture = clipPlaneTextureManager.getClipPlaneTexture(gl, cp);
            }
            
            // compute size of visible clip plane based on bounding box
            float radius = getBoundingBox().getRadius();
            float width;
            float height;
            if (texture != null) {
                float invScale = 0.5f / clipPlaneTextureManager.getClipPlaneImageScale(cp);
                width = invScale * clipPlaneTextureManager.getClipPlaneImageWidth(cp);
                height = invScale * clipPlaneTextureManager.getClipPlaneImageHeight(cp);
                clipPlaneTextures.put(cp, texture);
            } else {
                float size = RenderingOptionsPanelController.getClipPlaneSize() * radius;
                width = size;
                height = size;
            }
        
            // transform the plane vertices to eye space
            clipPlaneMatrix.set(cp.getTransformation());
//            clipPlaneMatrix.m30 -= sceneCenter.x;
//            clipPlaneMatrix.m31 -= sceneCenter.y;
//            clipPlaneMatrix.m32 -= sceneCenter.z;
            clipPlaneMatrix.transpose();
            modelView.set(camera.getMatrix());
            modelView.transpose(); // FIXME remove when Camera.getMatrix() returns non-transposed matrix
            modelView.mul(clipPlaneMatrix);
            clipPlaneMatrix.set(modelView);

            float dist = cp.getDistance();
            Point3f p0 = new Point3f(-width, -height, dist + 0.05f);
            Point3f p1 = new Point3f(-width,  height, dist + 0.05f);
            Point3f p2 = new Point3f( width,  height, dist + 0.05f);
            Point3f p3 = new Point3f( width, -height, dist + 0.05f);
            clipPlaneMatrix.transform(p0);
            clipPlaneMatrix.transform(p1);
            clipPlaneMatrix.transform(p2);
            clipPlaneMatrix.transform(p3);

            Polygon polygon = new Polygon();
            polygon.add(p0, new Point2f(0f, 0f));
            polygon.add(p1, new Point2f(0f, 1f));
            polygon.add(p2, new Point2f(1f, 1f));
            polygon.add(p3, new Point2f(1f, 0f));
            
            // make the plane facing always towards the eye:
            //   * clip the plane by near plane in order to prevent projection
            //     (relfection) of points "behind" the projection center
            //   * do the test after perspective projection since the projection
            //     changes direction of normals
            PolygonUtils.CutResult cr = PolygonUtils.cutPolygon(polygon, near);
            if (cr.getType() == PolygonUtils.CutResultType.BOTH
                    || cr.getType() == PolygonUtils.CutResultType.PLUS) {
                // ensure points are ahead of near plane
                p0 = cr.getPlus().getPosition(0);
                p1 = cr.getPlus().getPosition(1);
                p2 = cr.getPlus().getPosition(2);
                
                // project points using perspective
                Point4f pp0 = new Point4f(p0.x, p0.y, p0.z, 1f);
                Point4f pp1 = new Point4f(p1.x, p1.y, p1.z, 1f);
                Point4f pp2 = new Point4f(p2.x, p2.y, p2.z, 1f);
                projection.transform(pp0);
                projection.transform(pp1);
                projection.transform(pp2);
                pp0.scale(1f / pp0.w);
                pp1.scale(1f / pp1.w);
                pp2.scale(1f / pp2.w);
                
                // check and fix resulting point order
                Plane3f plane = new Plane3f(new Point3f(pp0.x, pp0.y, 0f),
                        new Point3f(pp1.x, pp1.y, 0f),
                        new Point3f(pp2.x, pp2.y, 0f));
                if (plane.n.z < 0) {
                    Polygon.Vertex v0 = polygon.getVertex(0);
                    Polygon.Vertex v2 = polygon.getVertex(2);
                    polygon.setVertex(0, v2);
                    polygon.setVertex(2, v0);
                }
            }

            clipPlanesPolys.put(polygon, cp);
        }

        // sort clip planes by depth using BSP tree
        PolygonTree<ClipPlane> tree = PolygonTree.build(clipPlanesPolys);
        Map<Polygon, ClipPlane> polygons = tree.getPolygons();
        
        // render depth sorted clip planes
        polygons.forEach((poly, cp) -> {
            // set GLSL program for pipeline
            int imageTexUnit = programFn.apply(cp);
            
            // set image texture
            GLObject texture = clipPlaneTextures.get(cp);
            
            GLSLUsableProgram program = GLSLUsableProgram.getCurrent();
            
            // bind GLSL attribute position manually
            Map<String, Integer> attributes = new HashMap<>();
            attributes.put(TexturedGeomBuffer.ATTRIBUTE_POSITION,
                    program.getAttributeLocation(GeomBuffer.Attribute.POSITION.getGLSLName()));
            if (texture != null) {
                attributes.put(TexturedGeomBuffer.ATTRIBUTE_TEX_COORD,
                        program.getAttributeLocation(GeomBuffer.Attribute.TEX_COORD.getGLSLName()));
            }

            // bind clip plane texture if set, set color and opacity otherwise
            if (texture != null) {
                gl.glActiveTexture(GL.GL_TEXTURE0 + imageTexUnit);
                gl.glBindTexture(GL.GL_TEXTURE_2D, texture.id());
                program.setUniform("imageTex", imageTexUnit);
            } else {
                program.setUniform("color",
                        cp.getColor().getR(), cp.getColor().getG(), cp.getColor().getB());
                program.setUniform("opacity", clipPlaneOpacity);
            }
            
            clipPlaneBuffer.clear();
            for (Polygon.Vertex v : poly.getVertices()) {
                clipPlaneBuffer.addTexturedVertex(v.getPosition(), v.getTexCoord());
            }
            
            // bind buffer
            clipPlaneBuffer.bind(attributes);
            
            // draw convex polygon as a triangle fan
            gl.glDrawArrays(GL.GL_TRIANGLE_FAN, 0, poly.getVertices().size());

            // unbind buffer
            clipPlaneBuffer.unbind();
        });
    }

    public List<ClipPlane> getClipPlanes() {
        return clipPlaneManager.getEnabledClipPlanes(structure);
    }

    public float getMaxAtomRadiusScale() {
        float scale = 0.2f;
        for (StructureRenderingStrategy rs : renderingStrategies.values()) {
            if (rs != null) {
                scale = Math.max(scale, rs.getAtomRadiusScale());
            }
        }
        return scale;
    }

    public boolean isHighlightingRequired() {
        boolean result = false;
        for (StructureRenderingStrategy rs : renderingStrategies.values()) {
            if (rs == null) {
                continue;
            }

            if (rs.getHighlightingRequirement() == StructureRenderingStrategy.HighlightingRequirement.ENABLE) {
                result = true;
            } else if (rs.getHighlightingRequirement() == StructureRenderingStrategy.HighlightingRequirement.FORCE_DISABLE) {
                return false;
            }
        }
        return result;
    }
    
    public void invalidate() {
        if (clipPlaneEffect != null) {
            clipPlaneEffect.invalidate();
            clipPlaneEffect = null;
        }
        if (clipPlaneBuffer != null) {
            clipPlaneBuffer.invalidateGLBuffers();
            clipPlaneBuffer = null;
        }
        // invalidate also clip plane texture manager
        clipPlaneTextureManager.invalidateTextures();
    }
    
}
