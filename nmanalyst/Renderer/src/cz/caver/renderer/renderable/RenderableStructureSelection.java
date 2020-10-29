package cz.caver.renderer.renderable;

import com.caversoft.color.ColoringGlobalType;
import com.caversoft.core.gui.util.EventQueueUtils;
import com.caversoft.log.Log;
import cz.caver.controller.selection.StructureSelection;
import cz.caver.renderer.RenderStateManager;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.strategy.selection.SelectionRenderingStrategy;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL4;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.util.RenderingUtils;
import cz.caver.renderer.util.RenderingUtils.Rendering;
import java.util.List;
import org.openide.util.Lookup;

/**
 * Represents a structure selection, which can be rendered with currently active
 * rendering strategies.
 */
public class RenderableStructureSelection extends DefaultTransparentRenderable {

    private static final Log log = new Log(RenderableStructureSelection.class);
    
    private static RenderStateManager renderStateManager = Lookup.getDefault().lookup(RenderStateManager.class);
    
    /**
     * Related structure selection.
     */
    private StructureSelection structureSelection;
    /**
     * Map of currently used rendering types and their strategies.
     */
    private Map<RenderingType, SelectionRenderingStrategy> renderingStrategies;
    /**
     * Map of all used rendering strategies. The second parameter is used to
     * determine whether a rendering strategy will need recoloring in the
     * future. Note that the first use of a strategy sets the dirty to false,
     * since we can assume that the strategy will handle this itself.
     */
    private Map<SelectionRenderingStrategy, Map<ColoringGlobalType, Boolean>> renderingStrategyColoring;
    /**
     * Renderable structure of the selection.
     */
    private RenderableStructure renderableStructure;
    /**
     * Tunnel's transparency.
     *
     * @param tunnel
     */
    private float surfaceOpacity = 1f;

    public RenderableStructureSelection(StructureSelection structureSelection, RenderableStructure renderableStructure) {
        this.structureSelection = structureSelection;
        this.renderableStructure = renderableStructure;
        renderingStrategies = new LinkedHashMap<>();
        renderingStrategyColoring = new HashMap<>();
    }

    @Override
    public boolean isVisible() {
        return structureSelection.getGlobalSelection().isVisible();
    }

    @Override
    public void setVisible(boolean visible) {
        structureSelection.getGlobalSelection().setVisible(visible);
    }
    
    public StructureSelection getStructureSelection() {
        return structureSelection;
    }

    public RenderableStructure getRenderableStructure() {
        return renderableStructure;
    }

    public float getSurfaceOpacity() {
        return surfaceOpacity;
    }

    public void setSurfaceOpacity(float opacity) {
        this.surfaceOpacity = opacity;
    }
    
    public boolean isColorDirty(ColoringGlobalType eventType, SelectionRenderingStrategy strategy) {
        return renderingStrategyColoring.get(strategy).get(eventType);
    }

    public void setAllColorsDirty(ColoringGlobalType globalType) {
        for (SelectionRenderingStrategy strategy : renderingStrategyColoring.keySet()) {
            setColorDirty(globalType, strategy, true);
        }
    }

    public void setColorDirty(ColoringGlobalType globalType, SelectionRenderingStrategy strategy, boolean value) {
        if (!renderingStrategyColoring.containsKey(strategy)) {
            renderingStrategyColoring.put(strategy, new EnumMap<ColoringGlobalType, Boolean>(ColoringGlobalType.class));
        }
        renderingStrategyColoring.get(strategy).put(globalType, value);
    }

    /**
     * Returns the set of currently active rendering types for given structure
     * selection.
     *
     * @return set of current rendering types
     */
    public Set<RenderingType> getRenderingTypes() {
        return renderingStrategies.keySet();
    }

    /**
     * Adds a rendering strategy corresponding to given rendering type to active
     * rendering strategies.
     *
     * @param renderingType
     * @param renderingStrategy
     */
    public void addRenderingStrategy(RenderingType renderingType, SelectionRenderingStrategy renderingStrategy) {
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
    public void removeAllRenderingStrategies() {
        renderingStrategies.clear();
    }

    @Override
    public void render(GL2GL3 gl) {
        if (!isVisible()) {
            return;
        }
        
        for (Rendering<SelectionRenderingStrategy> r : getRenderings()) {
            renderStrategy(gl, r.getRendering(), r.getStrategy());
        }
    }
    
    @Override
    public void renderOpaque(GL2GL3 gl) {
        if (!isVisible()) {
            return;
        }
        
        for (Rendering<SelectionRenderingStrategy> r : getRenderings()) {
            if (r.hasTransparentStrategy()) {
                // render only opaque objects
                if (getSurfaceOpacity() < 1f) {
                    continue;
                }
            }
            renderStrategy(gl, r.getRendering(), r.getStrategy());
        }
    }
    
    @Override
    public void renderTransparent(GL4 gl, int backDepthTex) {
        if (!isVisible()) {
            return;
        }
        
        for (Rendering<SelectionRenderingStrategy> r : getRenderings()) {
            if (r.hasTransparentStrategy()) {
                // render only transparent objects
                if (getSurfaceOpacity() >= 1f) {
                    continue;
                }
                renderStateManager.beginRender(gl);
                try {
                    r.getStrategy().setRenderableStructureSelection(this);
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
        if (!isVisible()) {
            return;
        }
        
        for (Rendering<SelectionRenderingStrategy> r : getRenderings()) {
            if (r.hasTransparentStrategy()) {
                // render only transparent objects
                if (getSurfaceOpacity() >= 1f) {
                    continue;
                }
                renderStateManager.beginRender(gl);
                try {
                    r.getStrategy().setRenderableStructureSelection(this);
                    r.getTransparentStrategy().renderTransparent(gl, backDepthTex);
                } catch (Exception ex) {
                    deactivateRendering(r.getRendering(), ex);
                } finally {
                    renderStateManager.endRender(gl);
                }
            }
        }
    }
    
    private List<Rendering<SelectionRenderingStrategy>> getRenderings() {
        return RenderingUtils.sort(
                RenderingUtils.getRenderings(renderingStrategies));
    }
    
    private void renderStrategy(GL2GL3 gl, RenderingType rendering, SelectionRenderingStrategy strategy) {
        renderStateManager.beginRender(gl);
        try {
            strategy.setRenderableStructureSelection(this);
            strategy.render(gl);
        } catch (Exception ex) {
            deactivateRendering(rendering, ex);
        } finally {
            renderStateManager.endRender(gl);
        }
    }
    
    private void deactivateRendering(final RenderingType rendering, final Exception cause) {
        RenderManager rm = Lookup.getDefault().lookup(RenderManager.class);
        
        // deactivate rendering to suppress further exceptions
        GlobalSelection selection = structureSelection.getGlobalSelection();
        rm.deactivateSelectionRenderingType(selection, rendering);
        log.warn("Rendering " + rendering + " deactivated for selection " + selection.getName());
        
        // rethrow exception later, outside rendering
        EventQueueUtils.throwLater("Rendering " + rendering + " failed", cause);
        log.error("Rendering " + rendering + " failed", cause);
    }
    
}
