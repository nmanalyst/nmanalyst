package cz.visitlab.gui.molecule.tunnel;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.renderer.RenderingType;
import cz.caver.renderer.TunnelRenderingListener;
import cz.visitlab.gui.controls.ActivatableControlPanel;
import cz.visitlab.gui.molecule.AbstractRenderActionMenu;
import cz.visitlab.gui.molecule.structure.StructureRenderActionMenu;
import cz.visitlab.gui.utilities.GUIUtils;
import java.util.Collection;
import lombok.NonNull;

/**
 * Specialization of {@link AbstractRenderActionMenu} that provides functionality for activating and deactivating
 * {@link TunnelResult} rendering types.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelResultRenderActionMenu extends AbstractRenderActionMenu implements TunnelRenderingListener {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureRenderActionMenu}.
     *
     * @param panel the parent control panel
     */
    public TunnelResultRenderActionMenu(ActivatableControlPanel<TunnelResult> panel) {
        super(GUIUtils.getIcon("/resources/channel_subdivision.png"), panel);
        renderManager.addTunnelRenderingListener(this);
    }

//==============================================================================
// RenderActionMenu
//==============================================================================
    /**
     * {@inheritDoc}
     */
    protected void activateRenderingType(@NonNull Object item, @NonNull RenderingType type) {
        if (item instanceof TunnelResult) {
            renderManager.activateTunnelRenderingType(((TunnelResult) item).getTunnels(), type);
        }
    }

    /**
     * {@inheritDoc}
     */
    protected void deactivateRenderingType(@NonNull Object item, @NonNull RenderingType type) {
        if (item instanceof TunnelResult) {
            renderManager.deactivateTunnelRenderingType(((TunnelResult) item).getTunnels(), type);
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Deactivates all tunnel rendering menu items.
     */
    protected void deactivateAll() {
        for (RenderingType renderingType : renderingMenuItems.keySet()) {
            renderingMenuItems.get(renderingType).setSelected(false);
        }
    }

    /**
     * Updates the GUI for a specified rendering type.
     *
     * @param renderingType the rendering type for which this update was invoked
     */
    protected void updateUI(RenderingType renderingType) {
        if (renderingMenuItems.containsKey(renderingType)) {
            boolean allActive = true;
            for (Tunnel tunnel : ((TunnelResult) panel.getControlledDataItem()).getTunnels()) {
                if (!renderManager.getRenderableTunnel(tunnel).isRenderingStrategyActive(renderingType)) {
                    allActive = false;
                    break;
                }
            }
            renderingMenuItems.get(renderingType).setSelected(allActive);
        }
    }

//==============================================================================
// TunnelRenderingListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the rendering types that were activated.
     */
    @Override
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type) {
        updateUI(type);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the rendering types that were deactivated.
     */
    @Override
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type) {
        updateUI(type);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the rendering types that were set.
     */
    @Override
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type) {
        updateUI(type);
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelRenderingTypesChanged() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelRenderingStarted() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no action mapped to this event yet.
     */
    @Override
    public void tunnelRenderingFinished() {
    }
}
