package cz.visitlab.gui.molecule.tunnel;

import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.renderer.RenderingType;
import cz.visitlab.core.events.IDisposableListenerTarget;
import cz.visitlab.gui.controls.ActivatableControlPanel;
import cz.visitlab.gui.molecule.AbstractRenderActionMenu;
import cz.visitlab.gui.molecule.structure.StructureRenderActionMenu;
import cz.visitlab.gui.utilities.GUIUtils;
import cz.visitlab.renderer.events.IDisposableTunnelRenderingListener;
import java.util.Collection;
import lombok.NonNull;

/**
 * Specialization of {@link AbstractRenderActionMenu} that provides functionality for activating and deactivating
 * {@link Tunnel} and {@link TunnelResult} rendering types.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class TunnelRenderActionMenu extends AbstractRenderActionMenu implements IDisposableTunnelRenderingListener {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructureRenderActionMenu}.
     *
     * @param panel the parent control panel
     */
    public TunnelRenderActionMenu(ActivatableControlPanel<? extends IDisposableListenerTarget> panel) {
        super(GUIUtils.getIcon("/resources/channel_subdivision.png"), panel);
        renderManager.registerListener(this);
    }

//==============================================================================
// RenderActionMenu
//==============================================================================
    /**
     * {@inheritDoc}
     */
    protected void activateRenderingType(@NonNull Object item, @NonNull RenderingType type) {
        if (item instanceof Tunnel) {
            renderManager.activateTunnelRenderingType((Tunnel) item, type);
        } else if (item instanceof TunnelResult) {
            renderManager.activateTunnelRenderingType(((TunnelResult) item).getTunnels(), type);
        }
    }

    /**
     * {@inheritDoc}
     */
    protected void deactivateRenderingType(@NonNull Object item, @NonNull RenderingType type) {
        if (item instanceof Tunnel) {
            renderManager.deactivateTunnelRenderingType((Tunnel) item, type);
        } else if (item instanceof TunnelResult) {
            renderManager.deactivateTunnelRenderingType(((TunnelResult) item).getTunnels(), type);
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Updates the GUI for a specified rendering type.
     *
     * @param tunnels    the tunnels for which this update was invoked
     * @param type       the rendering type for which this update was invoked
     * @param state      the value that determines if the GUI should be activated or deactivated (meaningful only for
     *                   tunnels type)
     * @param deactivate if {@code true} the GUI for other rendering types will be deactivated; if {@code false} only
     *                   the GUI for the specified rendering type is updated (meaningful only for tunnels type)
     */
    protected void updateUI(Collection<Tunnel> tunnels, RenderingType type, boolean state, boolean deactivate) {
        if (renderingMenuItems.containsKey(type)) {
            // Tunnel
            if (panel.getControlledDataItem() instanceof Tunnel) {
                if (renderingMenuItems.containsKey(type) && tunnels.contains(panel.getControlledDataItem())) {
                    if (deactivate) {
                        deactivateAll();
                    }
                    renderingMenuItems.get(type).setSelected(state);
                }
            }
            // TunnelResult
            if (panel.getControlledDataItem() instanceof TunnelResult) {
                boolean allActive = true;
                for (Tunnel tunnel : ((TunnelResult) panel.getControlledDataItem()).getTunnels()) {
                    if (!renderManager.getRenderableTunnel(tunnel).isRenderingStrategyActive(type)) {
                        allActive = false;
                        break;
                    }
                }
                renderingMenuItems.get(type).setSelected(allActive);
            }
        }
    }

//==============================================================================
// IDisposableTunnelRenderingListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the rendering types that were activated.
     */
    @Override
    public void tunnelRenderingTypeActivated(Collection<Tunnel> tunnels, RenderingType type) {
        updateUI(tunnels, type, true, false);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the rendering types that were deactivated.
     */
    @Override
    public void tunnelRenderingTypeDeactivated(Collection<Tunnel> tunnels, RenderingType type) {
        updateUI(tunnels, type, false, false);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the UI will be updated based on the rendering types that were set.
     */
    @Override
    public void tunnelRenderingTypeSet(Collection<Tunnel> tunnels, RenderingType type) {
        updateUI(tunnels, type, true, true);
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

    /**
     * {@inheritDoc}
     */
    @Override
    public IDisposableListenerTarget getDisposableTarget() {
        return (IDisposableListenerTarget) panel.getControlledDataItem();
    }
}
