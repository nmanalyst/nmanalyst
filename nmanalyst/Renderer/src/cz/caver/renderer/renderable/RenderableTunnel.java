package cz.caver.renderer.renderable;

import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.gui.util.EventQueueUtils;
import com.caversoft.core.math.geometry.Mesh;
import com.caversoft.log.Log;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelColoringInfo;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL4;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.strategy.TransparentRenderingStrategy;
import cz.caver.renderer.strategy.tunnel.TunnelRenderingStrategy;
import cz.caver.renderer.util.RenderingUtils;
import cz.caver.renderer.util.RenderingUtils.Rendering;
import java.util.*;
import org.openide.util.Lookup;

/**
 * Represents a channel, which can be rendered with its currently active
 * rendering strategies.
 */
public class RenderableTunnel extends DefaultTransparentRenderable {

    private static final Log log = new Log(RenderableTunnel.class);
    
    private static RenderStateManager renderStateManager = Lookup.getDefault().lookup(RenderStateManager.class);
    
    /**
     * Related channel.
     */
    private Tunnel tunnel;
    /**
     * Channel's mesh.
     */
    private Mesh mesh;
    /**
     * Channel's coloring information
     */
    private TunnelColoringInfo channelColoringInfo;
    /**
     * Visibility flag (true, if renderable structure selection is visible).
     */
    private boolean visible;
    /**
     * Map of currently used rendering types and their strategies.
     */
    private Map<RenderingType, TunnelRenderingStrategy> renderingStrategies;
    /**
     * Map of all used rendering strategies. The second map is used to determine
     * whether a rendering strategy will need recoloring in the future. Note
     * that the first use of a strategy sets the dirty to false, since we can
     * assume that the strategy will handle this itself.
     */
    private Map<TunnelRenderingStrategy, Map<ColoringGlobalType, Boolean>> renderingStrategyColoring;
    /**
     * List of state listeners
     */
    private List<RenderableChannelStateListener> stateListeners = new ArrayList<>();
    /**
     * Tunnel's transparency.
     *
     * @param tunnel
     */
    private float surfaceOpacity = 1f;
    /**
     * Renderable structure of the selection.
     */
    private RenderableStructure renderableStructure;

    public RenderableTunnel(Tunnel tunnel, RenderableStructure renderableStructure) {
        this.tunnel = tunnel;
        this.renderableStructure = renderableStructure;
        visible = true;
        renderingStrategies = new LinkedHashMap<>();
        renderingStrategyColoring = new HashMap<>();
    }

    public Tunnel getTunnel() {
        return tunnel;
    }

    public RenderableStructure getRenderableStructure() {
        return renderableStructure;
    }

    public Mesh getMesh() {
        return mesh;
    }

    public void setMesh(Mesh mesh) {
        this.mesh = mesh;
    }

    public TunnelColoringInfo getChannelColoringInfo() {
        return channelColoringInfo;
    }

    public void setChannelColoringInfo(TunnelColoringInfo channelColoringInfo) {
        this.channelColoringInfo = channelColoringInfo;
    }

    @Override
    public boolean isVisible() {
        return visible;
    }

    @Override
    public void setVisible(boolean visible) {
        if (this.visible != visible) {
            this.visible = visible;
            fireVisibleChanged(visible);
        }
    }

    /**
     * Returns the set of currently active rendering types for given selection.
     *
     * @return set of current rendering types
     */
    public Set<RenderingType> getRenderingTypes() {
        return Collections.unmodifiableSet(renderingStrategies.keySet());
    }

    /**
     * Adds a rendering strategy corresponding to given rendering type to active
     * rendering strategies.
     *
     * @param renderingType
     * @param renderingStrategy
     */
    public void addRenderingStrategy(RenderingType renderingType, TunnelRenderingStrategy renderingStrategy) {
        if (!renderingStrategies.containsKey(renderingType)) {
            renderingStrategies.put(renderingType, renderingStrategy);
        }
        if (!renderingStrategyColoring.containsKey(renderingStrategy)) {
            for (ColoringGlobalType globalType : ColoringGlobalType.values()) {
                setColorDirty(globalType, renderingStrategy, false);
            }
        }
    }

    /**
     * Adds a rendering strategy corresponding to given rendering type to active
     * rendering strategies.
     *
     * @param renderingType
     */
    public void setRenderingStrategy(RenderingType renderingType, TunnelRenderingStrategy renderingStrategy) {
        //TODO optimize - don't reamove the strategy, if it is alerady active
//        if (renderingStrategies.containsKey(renderingType)) {
//            for (TunnelRenderingType type : renderingStrategies.keySet()) {
//                if (type != renderingType) {
//                    renderingStrategies.remove(type);
//                }
//            }
//        } else {
        removeAllStrategies();
        renderingStrategies.put(renderingType, renderingStrategy);
//        }
    }

    /**
     * Removes a rendering strategy corresponding to given rendering type from
     * active rendering strategies.
     *
     * @param renderingType
     */
    public void removeRenderingStrategy(RenderingType renderingType) {
        if (renderingStrategies.containsKey(renderingType)) {
            renderingStrategies.remove(renderingType);
        }
    }

    /**
     * Removes all rendering strategies.
     */
    private void removeAllStrategies() {
        renderingStrategies.clear();
    }

    public boolean isRenderingStrategyActive(RenderingType renderingType) {
        return renderingStrategies.containsKey(renderingType);
    }

    @Override
    public void render(GL2GL3 gl) {
        if (!visible) {
            return;
        }
        
        for (Map.Entry<RenderingType, TunnelRenderingStrategy> rs : renderingStrategies.entrySet()) {
            renderStrategy(gl, rs.getKey(), rs.getValue());
        }
    }

    @Override
    public void renderOpaque(GL2GL3 gl) {
        if (!visible) {
            return;
        }
        
        for (Map.Entry<RenderingType, TunnelRenderingStrategy> rs : renderingStrategies.entrySet()) {
            TunnelRenderingStrategy trs = rs.getValue();
            if (trs instanceof TransparentRenderingStrategy) {
                // render only opaque objects
                if (getSurfaceOpacity() < 1f) {
                    continue;
                }
            }
            renderStrategy(gl, rs.getKey(), trs);
        }
    }

    @Override
    public void renderTransparent(GL4 gl, int backDepthTex) {
        if (!visible) {
            return;
        }
        
        for (Rendering<TunnelRenderingStrategy> r : getRenderings()) {
            if (r.hasTransparentStrategy()) {
                // render only transparent objects
                if (getSurfaceOpacity() >= 1f) {
                    continue;
                }
                renderStateManager.beginRender(gl);
                try {
                    r.getStrategy().setTunnel(this);
                    r.getTransparentStrategy().renderTransparent(gl, backDepthTex);
                } catch (Exception ex) {
                    deactivateRendering(r.getRendering(), ex);
                } finally {
                    renderStateManager.endRender(gl);
                }
            }
        }
    }

    @Override
    public void renderTransparent(GL4 gl, int backDepthTex, int frontDepthTex) {
        if (!visible) {
            return;
        }
        
        for (Rendering<TunnelRenderingStrategy> r : getRenderings()) {
            if (r.hasTransparentStrategy()) {
                // render only transparent objects
                if (getSurfaceOpacity() >= 1f) {
                    continue;
                }
                renderStateManager.beginRender(gl);
                try {
                    r.getStrategy().setTunnel(this);
                    r.getTransparentStrategy().renderTransparent(gl, backDepthTex, frontDepthTex);
                } catch (Exception ex) {
                    deactivateRendering(r.getRendering(), ex);
                } finally {
                    renderStateManager.endRender(gl);
                }
            }
        }
    }

    private List<Rendering<TunnelRenderingStrategy>> getRenderings() {
        return RenderingUtils.getRenderings(renderingStrategies);
    }
    
    private void renderStrategy(GL2GL3 gl, RenderingType type, TunnelRenderingStrategy strategy) {
        renderStateManager.beginRender(gl);
        try {
            strategy.setTunnel(this);
            strategy.render(gl);
        } catch (Exception ex) {
            deactivateRendering(type, ex);
        } finally {
            renderStateManager.endRender(gl);
        }
    }
    
    private void deactivateRendering(RenderingType rendering, Exception cause) {
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        
        // deactivate rendering to suppress further exceptions
        rm.deactivateTunnelRenderingType(tunnel, rendering);
        log.warn("Rendering " + rendering + " deactivated for tunnel " + tunnel.getName());
        
        // re-throw exception later, outside rendering
        EventQueueUtils.throwLater("Rendering " + rendering + " failed", cause);
        log.error("Rendering " + rendering + " failed", cause);
    }
    
    public synchronized void addStateListener(RenderableChannelStateListener listener) {
        stateListeners.add(listener);
    }

    public synchronized void removeStateListener(RenderableChannelStateListener listener) {
        stateListeners.remove(listener);
    }

    protected synchronized void fireVisibleChanged(boolean visible) {
        for (RenderableChannelStateListener listener : stateListeners) {
            listener.visibleChanged(visible);
        }
    }

    public boolean isColorDirty(ColoringGlobalType globalType, TunnelRenderingStrategy strategy) {
        if (renderingStrategyColoring.containsKey(strategy)) {
            return renderingStrategyColoring.get(strategy).get(globalType);
        }
        return true;
    }

    public void setAllColorsDirty(ColoringGlobalType globalType) {
        for (TunnelRenderingStrategy strategy : renderingStrategyColoring.keySet()) {
            setColorDirty(globalType, strategy, true);
        }
    }

    public void setColorDirty(ColoringGlobalType globalType, TunnelRenderingStrategy strategy, boolean value) {
        if (!renderingStrategyColoring.containsKey(strategy)) {
            renderingStrategyColoring.put(strategy, new EnumMap<>(ColoringGlobalType.class));
        }
        renderingStrategyColoring.get(strategy).put(globalType, value);
    }

    public float getSurfaceOpacity() {
        return surfaceOpacity;
    }

    public void setSurfaceOpacity(float opacity) {
        this.surfaceOpacity = opacity;
    }

}
